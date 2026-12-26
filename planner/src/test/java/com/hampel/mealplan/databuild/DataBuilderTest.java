package com.hampel.mealplan.databuild;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.TestData;
import com.hampel.mealplan.data.Json;
import com.hampel.mealplan.model.Ing;
import com.hampel.mealplan.model.Meal;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DataBuilderTest {
    private static final Path SOURCE = Path.of("../data-source");

    /** Fails if someone edits a recipe or a price and forgets to rebuild the data. */
    @Test
    void savedDataIsUpToDate() throws IOException {
        Map<String, Object> built = DataBuilder.build(SOURCE);
        assertEquals(Set.of("meals.json", "prices.json", "blends.json", "meta.json"), built.keySet());
        for (Map.Entry<String, Object> f : built.entrySet()) {
            Object saved = Json.parse(Files.readString(TestData.DATA.resolve(f.getKey())));
            assertNull(TestData.firstDifference(f.getKey(), saved, f.getValue()),
                    "The saved data is out of date. Rebuild it with: ./mvnw -q compile exec:java");
        }
    }

    /** The name rules only matter for new recipes, so check them against all the recipes that name their own key. */
    @Test
    void nameRulesAgreeWithTheRecipeBank() throws IOException {
        IngredientKeys keys = new IngredientKeys(SOURCE.resolve("ingredient-keys.txt"));
        Map<?, ?> bank = (Map<?, ?>) Json.parse(Files.readString(SOURCE.resolve("recipe-bank.json")));
        int checked = 0;
        for (Object r : (List<?>) bank.get("recipes")) {
            for (String part : List.of("ingredients", "pantry")) {
                for (Object i : (List<?>) ((Map<?, ?>) r).get(part)) {
                    String key = (String) ((Map<?, ?>) i).get("priceKey"), item = (String) ((Map<?, ?>) i).get("item");
                    if (key == null || key.startsWith("blend:")) continue;
                    assertEquals(key, keys.find(item), item);
                    checked++;
                }
            }
        }
        assertTrue(checked > 500, "only checked " + checked);
    }

    /**
     * "Peanut butter" used to be bought as butter and "chickpeas" as frozen peas, because a shorter name matched first.
     * If something on the price list has the ingredient's whole name, that's what has to be bought.
     */
    @Test
    void ingredientsAreBoughtAsThemselves() throws IOException {
        Set<String> sold = TestData.catalog().prices().keySet();
        for (Meal m : TestData.catalog().meals()) {
            if (m.anchor() != null) assertTrue(m.ingredients().stream().anyMatch(i -> m.anchor().equals(i.key())), m.id() + " doesn't buy its " + m.anchor());
            for (Ing i : m.allIngredients()) {
                if (i.key() == null || i.isBlend()) continue;
                String name = i.item().toLowerCase().replaceAll("\\s*\\(.*?\\)", "").trim();
                if (sold.contains(name)) assertEquals(name, i.key(), m.id());
            }
        }
        IngredientKeys keys = new IngredientKeys(SOURCE.resolve("ingredient-keys.txt"));
        Map.of("creamy peanut butter", "peanut butter", "buttermilk biscuit dough", "biscuit dough",
                "buttermilk ranch dressing", "ranch dressing", "chickpeas", "chickpeas", "pineapple", "pineapple",
                "chicken broth or apple juice", "chicken broth", "olive or avocado oil", "olive oil")
                .forEach((item, key) -> assertEquals(key, keys.find(item), item));
    }

    /**
     * The app only scales amounts in braces, so "3/4 cup water" would be wrong for a double batch. The exceptions are
     * amounts that stay the same however much you make, like "1/2 cup at a time".
     */
    @Test
    void amountsInStepsAreMarkedSoTheyScale() {
        for (Meal m : assertDoesNotThrow(TestData::catalog).meals()) {
            for (String step : m.steps()) {
                String plain = step.replaceAll("\\{([\\d/ -]+)( (cups?|tbsp|tsp))?\\}", "");
                assertFalse(plain.matches(".*[{}].*"), "can't read the braces in " + m.id() + ": " + step);
                assertFalse(plain.matches(".*\\d (cups?|tbsp|tsp)\\b(?! at a time| filling| stock, stirring).*"), "put braces in " + m.id() + ": " + step);
            }
        }
    }

    @Test
    void convertsRecipeAmountsToPackageUnits() {
        Product beef = new Product(1, "lb", 6.99, "ground beef"), butter = new Product(16, "oz", 3.99, "butter");
        assertEquals(0.625, CostModel.inPackageUnits("ground beef", beef, 10, "oz"), 1e-9);
        assertEquals(1, CostModel.inPackageUnits("butter", butter, 2, "tbsp"), 1e-9);
        assertNull(CostModel.inPackageUnits("butter", butter, 2, "each"));
    }
}
