package com.hampel.mealplan.databuild;

import com.hampel.mealplan.data.Json;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the data the planner and app use (src/main/resources/data) from data-source/: the recipe bank and
 * the store prices. Run it from planner/ after changing either one:
 * <pre>./mvnw -q compile exec:java</pre>
 */
public final class DataBuilder {
    /** Main ingredients whose package size can decide how many servings to cook. */
    private static final Set<String> PROTEINS = Set.of(
            "ground beef", "ground turkey", "ground pork", "italian sausage", "chorizo", "chicken breast",
            "chicken thighs boneless", "chicken thighs bone-in", "chicken cutlets", "pork chops", "pork butt",
            "steak", "ribeye", "salmon", "shrimp", "tofu", "halloumi", "breakfast sausage", "frozen meatballs",
            "ravioli");

    /** A recipe that takes this long or less counts as easy. */
    private static final int EASY_MINUTES = 30;

    private final Map<String, Product> products;
    private final IngredientKeys keys;
    private final Map<String, Object> bank;

    private DataBuilder(Path source) throws IOException {
        products = PriceList.read(source.resolve("prices_havertown.txt"));
        keys = new IngredientKeys(source.resolve("ingredient-keys.txt"));
        bank = map(Json.parse(Files.readString(source.resolve("recipe-bank.json"))));
    }

    public static void main(String[] args) throws IOException {
        Map<String, Object> files = build(Path.of("../data-source"));
        for (Map.Entry<String, Object> f : files.entrySet()) {
            Files.writeString(Path.of("src/main/resources/data", f.getKey()), Json.write(f.getValue()) + "\n");
        }
        System.out.println(((List<?>) files.get("meals.json")).size() + " meals, "
                + ((Map<?, ?>) files.get("prices.json")).size() + " prices");
    }

    /** The contents of each data file, by file name. */
    static Map<String, Object> build(Path source) throws IOException {
        DataBuilder b = new DataBuilder(source);
        List<Object> meals = b.meals();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("meals.json", meals);
        out.put("prices.json", b.prices());
        out.put("blends.json", b.blendsIn(meals));
        out.put("meta.json", b.meta());
        return out;
    }

    private Map<String, Object> prices() {
        Map<String, Object> out = new LinkedHashMap<>();
        products.forEach((key, p) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("size", p.size());
            row.put("unit", p.unit());
            row.put("price", p.price());
            row.put("name", p.name());
            row.put("aisle", Aisles.of(key));
            row.put("pantry", Aisles.isPantry(key));
            out.put(key, row);
        });
        return out;
    }

    /** The recipes the planner can use. The bank also holds desserts, sides and others it doesn't plan yet. */
    private List<Object> meals() {
        List<Object> out = new ArrayList<>();
        for (Object o : list(bank.get("recipes"))) {
            Map<String, Object> r = map(o);
            if ("meal".equals(r.get("plannerRole"))) out.add(meal(r));
        }
        return out;
    }

    private Map<String, Object> meal(Map<String, Object> r) {
        List<Object> ingredients = ingredients(r.get("ingredients"));
        List<Object> tags = r.get("tags") == null ? List.of() : list(r.get("tags"));
        String anchor = anchor(ingredients);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.get("id"));
        m.put("name", r.get("name"));
        m.put("type", r.get("mealType"));
        m.put("servings", r.get("servings"));
        m.put("prep", r.get("prepMin"));
        m.put("cook", r.get("cookMin"));
        m.put("inactive", r.get("inactiveMin"));
        m.put("calories", r.get("calories"));
        m.put("tags", tags);
        m.put("easy", tags.contains("Easy") || minutes(r, "prepMin") + minutes(r, "cookMin") <= EASY_MINUTES
                || "Staple".equals(r.get("source")));
        m.put("source", r.get("source"));
        m.put("anchor", anchor);
        m.put("protein", anchor != null ? anchor : firstProtein(ingredients));
        m.put("freezer", r.get("freezer"));
        m.put("ingredients", ingredients);
        m.put("pantry", ingredients(r.get("pantry")));
        m.put("steps", r.get("steps"));
        m.put("blends", r.get("blends") == null ? List.of() : r.get("blends"));
        m.put("note", r.get("needsReview"));
        return m;
    }

    private static double minutes(Map<String, Object> r, String field) {
        return r.get(field) == null ? 0 : (Double) r.get(field);
    }

    private List<Object> ingredients(Object recipeLines) {
        List<Object> out = new ArrayList<>();
        for (Object o : list(recipeLines)) out.add(ingredient(map(o)));
        return out;
    }

    private Map<String, Object> ingredient(Map<String, Object> line) {
        String item = (String) line.get("item"), unit = (String) line.get("unit");
        double qty = (Double) line.get("qty");
        // a priceKey of null is deliberate (leftovers aren't bought), so only look up one that's missing
        String key = line.containsKey("priceKey") ? (String) line.get("priceKey") : keys.find(item);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", item);
        out.put("qty", qty);
        out.put("unit", unit);
        if (key != null && key.startsWith("blend:")) {
            out.put("key", key);
            out.put("cost", round(CostModel.blendCost(key.substring("blend:".length()), qty, unit), 3));
        } else if (key != null && products.containsKey(key)) {
            out.put("key", key);
            Double amount = CostModel.inPackageUnits(key, products.get(key), qty, unit);
            if (amount != null) out.put("pkg", round(amount, 4));
        }
        return out;
    }

    /** The protein that costs the most in this recipe, if it's sold by weight. */
    private String anchor(List<Object> ingredients) {
        String anchor = null;
        double most = 0;
        for (Object o : ingredients) {
            Map<String, Object> i = map(o);
            String key = (String) i.get("key");
            Double amount = (Double) i.get("pkg");
            if (key == null || !PROTEINS.contains(key) || amount == null) continue;
            Product p = products.get(key);
            if (!p.unit().equals("lb") && !p.unit().equals("oz")) continue;
            double cost = amount * p.price() / p.size();
            if (cost > most) {
                most = cost;
                anchor = key;
            }
        }
        return anchor;
    }

    private static String firstProtein(List<Object> ingredients) {
        for (Object o : ingredients) {
            String key = (String) map(o).get("key");
            if (key != null && PROTEINS.contains(key)) return key;
        }
        return null;
    }

    /** Only the homemade blends these meals use. */
    private List<Object> blendsIn(List<Object> meals) {
        Set<Object> used = new HashSet<>();
        for (Object m : meals) used.addAll(list(map(m).get("blends")));
        List<Object> out = new ArrayList<>();
        for (Object b : list(bank.get("blends"))) if (used.contains(map(b).get("id"))) out.add(b);
        return out;
    }

    private Map<String, Object> meta() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("store", map(bank.get("stores")).get("havertown"));
        out.put("asOf", map(bank.get("prices")).get("asOf"));
        out.put("budgets", map(bank.get("suggestedWeeklyBudget")).get("byHouseholdSize"));
        return out;
    }

    private static double round(double v, int places) {
        return new BigDecimal(v).setScale(places, RoundingMode.HALF_EVEN).doubleValue();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object v) { return (Map<String, Object>) v; }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object v) { return (List<Object>) v; }
}
