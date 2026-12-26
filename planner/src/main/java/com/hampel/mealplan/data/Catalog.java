package com.hampel.mealplan.data;

import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.Price;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The recipes and store prices the planner works from. */
public record Catalog(List<Meal> meals, Map<String, Price> prices, Map<String, Meal> byId) {
    public static Catalog of(List<Meal> meals, Map<String, Price> prices) {
        Map<String, Meal> byId = new LinkedHashMap<>();
        for (Meal m : meals) byId.put(m.id(), m);
        return new Catalog(List.copyOf(meals), prices, byId);
    }

    /** The same catalog with some package prices corrected. Keys it doesn't sell are ignored. */
    public Catalog withPrices(Map<String, Double> corrected) {
        Map<String, Price> all = new LinkedHashMap<>(prices);
        corrected.forEach((key, price) -> all.computeIfPresent(key, (k, p) ->
                new Price(p.size(), p.unit(), price, p.name(), p.aisle(), p.pantry())));
        return new Catalog(meals, all, byId);
    }

    public Meal meal(String id) { return id == null ? null : byId.get(id); }

    public Price price(String key) { return key == null ? null : prices.get(key); }
}
