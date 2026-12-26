package com.hampel.mealplan.web;

import static com.hampel.mealplan.web.PlanJson.*;

import com.hampel.mealplan.data.Catalog;
import com.hampel.mealplan.data.Json;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.PlanTypes.Generated;
import com.hampel.mealplan.model.PlanTypes.Moved;
import com.hampel.mealplan.planner.Edits;
import com.hampel.mealplan.planner.Generator;
import com.hampel.mealplan.planner.Planner;
import com.hampel.mealplan.planner.Swaps;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.teavm.jso.JSExport;

/**
 * What the app can call. TeaVM compiles this and the planner to JavaScript (planner.js), where each
 * method below becomes a plain function, so the app plans on the device and needs no server.
 * Everything goes in and out as JSON text. The app's side is app/src/planner/index.ts.
 */
public final class BrowserPlanner {
    private static Catalog catalog;

    private BrowserPlanner() {}

    /**
     * Hand over the recipes and prices. Call once, first. Returns what the app needs to know
     * about them: `basics`, the price keys that are pantry basics, and `plannable`, the recipes it can put in a week.
     */
    @JSExport
    public static String load(String mealsJson, String pricesJson) {
        catalog = catalog(mealsJson, pricesJson);
        Set<String> basics = new TreeSet<>();
        catalog.prices().forEach((key, p) -> { if (Planner.isBasic(key, p)) basics.add(key); });
        List<String> plannable = catalog.meals().stream().filter(Generator::canPlan).map(Meal::id).toList();
        return Json.write(obj("basics", List.copyOf(basics), "plannable", plannable));
    }

    /**
     * A planner for this request. `prices` is optional in generate, derive and swaps: package prices the person
     * corrected, by price key, used instead of the ones we loaded.
     */
    private static Planner planner(Map<String, Object> request) {
        Map<String, Double> corrected = correctedPrices(request.get("prices"));
        return new Planner(corrected.isEmpty() ? catalog : catalog.withPrices(corrected));
    }

    /**
     * Make a new week. `favorites` (recipe ids, also in swaps), `recent` (recipe ids from the last plans) `pins`
     * (recipeId, day) and `ruledOut` (recipe ids never to plan, also in swaps) are optional. The answer
     * has `notices`, sentences to show the person, only when there's something to say about their pins.
     */
    @JSExport
    public static String generate(String request) {
        Map<String, Object> r = map(Json.parse(request));
        Generated g = new Generator(planner(r), ids(r.get("ruledOut"))).generate(settings(r.get("settings")), ids(r.get("have")), integer(r.get("seed")),
                ids(r.get("favorites")), ids(r.get("recent")), pins(r.get("pins")));
        Map<String, Object> out = obj("choices", choicesOut(g.choices()), "plan", plan(g.plan()));
        if (!g.notices().isEmpty()) out.put("notices", g.notices());
        return Json.write(out);
    }

    /** The full plan (servings, leftovers, groceries, notes) for a week of chosen recipes. */
    @JSExport
    public static String derive(String request) {
        Map<String, Object> r = map(Json.parse(request));
        return Json.write(plan(planner(r).derive(choices(r.get("choices")), settings(r.get("settings")), ids(r.get("have")))));
    }

    /** Three alternatives for one meal, with how each changes the total. */
    @JSExport
    public static String swaps(String request) {
        Map<String, Object> r = map(Json.parse(request));
        Planner planner = planner(r);
        Swaps swaps = new Swaps(planner, new Generator(planner, ids(r.get("ruledOut"))));
        return Json.write(each(swaps.options(choices(r.get("choices")), integer(r.get("day")), slot(r.get("slot")),
                settings(r.get("settings")), ids(r.get("have")), integer(r.get("seed")), 3, ids(r.get("favorites"))), PlanJson::swapOption));
    }

    /** Put a recipe in a slot. */
    @JSExport
    public static String swap(String request) {
        Map<String, Object> r = map(Json.parse(request));
        return Json.write(choicesOut(Edits.applySwap(choices(r.get("choices")), integer(r.get("day")),
                slot(r.get("slot")), str(r.get("recipeId")))));
    }

    /** Move a dinner to another day (trading places with what's there). */
    @JSExport
    public static String move(String request) {
        Map<String, Object> r = map(Json.parse(request));
        Moved m = Edits.moveDinner(choices(r.get("choices")), settings(r.get("settings")), integer(r.get("from")),
                integer(r.get("to")));
        return Json.write(obj("choices", choicesOut(m.choices()), "settings", settingsOut(m.settings())));
    }
}
