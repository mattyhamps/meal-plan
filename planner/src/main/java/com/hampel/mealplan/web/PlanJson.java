package com.hampel.mealplan.web;

import com.hampel.mealplan.data.Catalog;
import com.hampel.mealplan.data.Json;
import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.Ing;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.Pin;
import com.hampel.mealplan.model.PlanTypes.CookAhead;
import com.hampel.mealplan.model.PlanTypes.Cooked;
import com.hampel.mealplan.model.PlanTypes.DayPlan;
import com.hampel.mealplan.model.PlanTypes.DinnerPlan;
import com.hampel.mealplan.model.PlanTypes.FreezeNote;
import com.hampel.mealplan.model.PlanTypes.GroceryItem;
import com.hampel.mealplan.model.PlanTypes.LeftoverUse;
import com.hampel.mealplan.model.PlanTypes.LunchPlan;
import com.hampel.mealplan.model.PlanTypes.Plan;
import com.hampel.mealplan.model.PlanTypes.Serving;
import com.hampel.mealplan.model.PlanTypes.SwapOption;
import com.hampel.mealplan.model.Price;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.model.SlotFlags;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Turns parsed JSON into the planner's records and back. Spelled out by hand because the browser
 * build has no reflection. When a record in model/ gains a field the app needs, add it here too.
 * Field names match app/src/types.ts.
 */
public final class PlanJson {
    private PlanJson() {}

    // ------------------------------------------------------------------ reading

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object v) { return (Map<String, Object>) v; }

    private static <T> List<T> list(Object v, Function<Object, T> each) {
        List<T> out = new ArrayList<>();
        if (v != null) for (Object o : (List<?>) v) out.add(each.apply(o));
        return out;
    }

    static String str(Object v) { return (String) v; }

    static int integer(Object v) { return ((Double) v).intValue(); }

    private static Integer integerOrNull(Object v) { return v == null ? null : integer(v); }

    private static double num(Object v) { return (Double) v; }

    static Slot slot(Object v) { return Slot.fromJson(str(v)); }

    static Settings settings(Object v) {
        Map<String, Object> m = map(v), slots = map(m.get("slots"));
        return new Settings(integer(m.get("people")), num(m.get("budget")), (Boolean) m.get("easy"),
                new SlotFlags(flags(slots.get("breakfast")), flags(slots.get("lunch")), flags(slots.get("dinner"))));
    }

    private static boolean[] flags(Object v) {
        List<?> l = (List<?>) v;
        boolean[] out = new boolean[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = (Boolean) l.get(i);
        return out;
    }

    static Choices choices(Object v) {
        Map<String, Object> m = map(v);
        return new Choices(week(m.get("breakfast")), week(m.get("lunch")), week(m.get("dinner")));
    }

    private static String[] week(Object v) { return list(v, PlanJson::str).toArray(new String[0]); }

    /** A set of ids or price keys; empty if the field is missing. */
    static Set<String> ids(Object v) { return new HashSet<>(list(v, PlanJson::str)); }

    /** Corrected package prices by price key; empty if the field is missing. */
    static Map<String, Double> correctedPrices(Object v) {
        Map<String, Double> out = new LinkedHashMap<>();
        if (v != null) map(v).forEach((key, price) -> { if (num(price) > 0) out.put(key, num(price)); });
        return out;
    }

    /** Meals the next week has to include; none if the field is missing. */
    static List<Pin> pins(Object v) {
        return list(v, o -> new Pin(str(map(o).get("recipeId")), integerOrNull(map(o).get("day"))));
    }

    /** The recipes and prices, from the text of the two data files. */
    public static Catalog catalog(String mealsJson, String pricesJson) {
        return Catalog.of(meals(Json.parse(mealsJson)), prices(Json.parse(pricesJson)));
    }

    private static List<Meal> meals(Object v) { return list(v, PlanJson::meal); }

    private static Meal meal(Object v) {
        Map<String, Object> m = map(v);
        return new Meal(str(m.get("id")), str(m.get("name")), str(m.get("type")), integer(m.get("servings")),
                integerOrNull(m.get("prep")), integerOrNull(m.get("cook")), integerOrNull(m.get("inactive")),
                integerOrNull(m.get("calories")), list(m.get("tags"), PlanJson::str), (Boolean) m.get("easy"),
                str(m.get("source")), str(m.get("anchor")), str(m.get("protein")), map(m.get("freezer")),
                list(m.get("ingredients"), PlanJson::ing), list(m.get("pantry"), PlanJson::ing),
                list(m.get("steps"), PlanJson::str), list(m.get("blends"), PlanJson::str), str(m.get("note")));
    }

    private static Ing ing(Object v) {
        Map<String, Object> m = map(v);
        return new Ing(str(m.get("item")), num(m.get("qty")), str(m.get("unit")), str(m.get("key")),
                (Double) m.get("pkg"), (Double) m.get("cost"));
    }

    private static Map<String, Price> prices(Object v) {
        Map<String, Price> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : map(v).entrySet()) {
            Map<String, Object> m = map(e.getValue());
            out.put(e.getKey(), new Price(num(m.get("size")), str(m.get("unit")), num(m.get("price")),
                    str(m.get("name")), str(m.get("aisle")), (Boolean) m.get("pantry")));
        }
        return out;
    }

    // ------------------------------------------------------------------ writing

    /** An object from name, value, name, value... */
    static Map<String, Object> obj(Object... pairs) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) out.put((String) pairs[i], pairs[i + 1]);
        return out;
    }

    /** Like obj, but leaves out nulls: the app checks whether a day has a breakfast, a lunch or a dinner at all. */
    private static Map<String, Object> objWithoutNulls(Object... pairs) {
        Map<String, Object> out = obj(pairs);
        out.values().removeIf(v -> v == null);
        return out;
    }

    static <T> List<Object> each(List<T> items, Function<T, Object> write) {
        List<Object> out = new ArrayList<>();
        for (T t : items) out.add(write.apply(t));
        return out;
    }

    static Object choicesOut(Choices c) {
        return obj("breakfast", Arrays.asList(c.breakfast()), "lunch", Arrays.asList(c.lunch()),
                "dinner", Arrays.asList(c.dinner()));
    }

    static Object settingsOut(Settings s) {
        return obj("people", s.people(), "budget", s.budget(), "easy", s.easy(), "slots",
                obj("breakfast", flagsOut(s.slots().breakfast()), "lunch", flagsOut(s.slots().lunch()),
                        "dinner", flagsOut(s.slots().dinner())));
    }

    private static List<Object> flagsOut(boolean[] flags) {
        List<Object> out = new ArrayList<>();
        for (boolean b : flags) out.add(b);
        return out;
    }

    static Object swapOption(SwapOption o) {
        return obj("recipeId", o.recipeId(), "total", o.total(), "delta", o.delta());
    }

    static Object plan(Plan p) {
        return obj("days", each(p.days(), PlanJson::day), "cooked", each(p.cooked(), PlanJson::cooked),
                "groceries", each(p.groceries(), PlanJson::grocery),
                "freezeNotes", each(p.freezeNotes(), PlanJson::freezeNote),
                "cookAhead", each(p.cookAhead(), PlanJson::cookAhead), "subs", p.subs(), "total", p.total(),
                "usedValue", p.usedValue(), "unusedPortions", p.unusedPortions());
    }

    private static Object day(DayPlan d) {
        return objWithoutNulls("breakfast", serving(d.breakfast()), "lunch", lunch(d.lunch()), "dinner", dinner(d.dinner()));
    }

    private static Object serving(Serving s) {
        return s == null ? null : obj("recipeId", s.recipeId(), "servings", s.servings());
    }

    private static Object lunch(LunchPlan l) {
        return l == null ? null
                : objWithoutNulls("leftovers", each(l.leftovers(), PlanJson::leftover), "staple", serving(l.staple()));
    }

    private static Object leftover(LeftoverUse u) {
        return obj("fromDay", u.fromDay(), "recipeId", u.recipeId(), "portions", u.portions());
    }

    private static Object dinner(DinnerPlan d) {
        return d == null ? null : obj("recipeId", d.recipeId(), "servings", d.servings(), "extra", d.extra(),
                "extraTo", d.extraTo(), "unused", d.unused());
    }

    private static Object cooked(Cooked c) {
        return obj("day", c.day(), "slot", c.slot().json(), "recipeId", c.recipeId(), "servings", c.servings());
    }

    private static Object grocery(GroceryItem g) {
        return obj("key", g.key(), "name", g.name(), "aisle", g.aisle(), "basic", g.basic(), "needed", g.needed(),
                "unit", g.unit(), "packages", g.packages(), "size", g.size(), "price", g.price(), "cost", g.cost(),
                "usedBy", g.usedBy());
    }

    private static Object freezeNote(FreezeNote f) {
        return objWithoutNulls("day", f.day(), "slot", f.slot() == null ? null : f.slot().json(), "key", f.key(), "amount", f.amount(),
                "unit", f.unit(), "neededOn", f.neededOn(), "thaw", f.thaw(), "how", f.how());
    }

    private static Object cookAhead(CookAhead c) {
        return obj("kind", c.kind(), "day", c.day(), "slot", c.slot().json(), "fromRecipe", c.fromRecipe(),
                "forDay", c.forDay(), "forSlot", c.forSlot().json(), "forRecipe", c.forRecipe(), "rawKey", c.rawKey(),
                "rawOz", c.rawOz(), "cookedOz", c.cookedOz(), "freeze", c.freeze());
    }
}
