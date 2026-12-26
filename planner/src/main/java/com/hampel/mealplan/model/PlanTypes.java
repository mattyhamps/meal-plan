package com.hampel.mealplan.model;

import java.util.List;
import java.util.Map;

/** Everything a planned week contains. Field names match what the app reads. */
public final class PlanTypes {
    private PlanTypes() {}

    public record LeftoverUse(int fromDay, String recipeId, int portions) {}

    public record Cooked(int day, Slot slot, String recipeId, int servings) {}

    public record Serving(String recipeId, int servings) {}

    public record LunchPlan(List<LeftoverUse> leftovers, Serving staple) {}

    /** @param extraTo days whose lunch gets the extra portions; unused = portions with no lunch to go to */
    public record DinnerPlan(String recipeId, int servings, int extra, List<Integer> extraTo, int unused) {}

    public record DayPlan(Serving breakfast, LunchPlan lunch, DinnerPlan dinner) {}

    public record GroceryItem(String key, String name, String aisle, boolean basic, double needed, String unit,
                              int packages, double size, double price, double cost, List<String> usedBy) {}

    /**
     * Something to freeze.
     *
     * @param day      freeze it after cooking this day's meal (in `slot`); null means as soon as you're home from the store
     * @param neededOn days later in the week that need it; empty if it's just extra
     * @param thaw     whether it has to move to the fridge the night before it's needed
     */
    public record FreezeNote(Integer day, Slot slot, String key, double amount, String unit, List<Integer> neededOn,
                             boolean thaw, String how) {}

    /**
     * Cook extra with an earlier meal for a later one.
     *
     * @param kind "chicken" (replaces a rotisserie chicken), "protein" (leftover protein) or "rice" (day-old rice)
     */
    public record CookAhead(String kind, int day, Slot slot, String fromRecipe, int forDay, Slot forSlot,
                            String forRecipe, String rawKey, double rawOz, double cookedOz, boolean freeze) {}

    /**
     * @param subs  recipe ingredient key -> what we're buying instead this week
     * @param total cost of the packages to buy (not pantry basics or things you have)
     */
    public record Plan(List<DayPlan> days, List<Cooked> cooked, List<GroceryItem> groceries,
                       List<FreezeNote> freezeNotes, List<CookAhead> cookAhead, Map<String, String> subs,
                       double total, double usedValue, int unusedPortions) {}

    /** @param notices things to tell the person about their pinned meals; usually empty */
    public record Generated(Choices choices, Plan plan, List<String> notices) {}

    public record SwapOption(String recipeId, double total, double delta) {}

    public record Moved(Choices choices, Settings settings) {}
}
