package com.hampel.mealplan.planner;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The knobs that shape a plan. Change these to change how the planner behaves;
 * the tests in PlannerMatchesTypeScriptTest will show what a change affected.
 */
public final class Rules {
    private Rules() {}

    public static final String[] DAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

    // ---- scaling and leftovers ----
    /** Extra dinner portions cooked so a protein uses whole packages. */
    public static final int MAX_EXTRA = 2;
    /** Leftovers are eaten as lunch within this many days. */
    public static final int LEFTOVER_DAYS = 3;
    /** At most this many dinners a week with the same main protein. */
    public static final int MAX_SAME_PROTEIN = 2;
    /** All chicken counts as one protein, whatever the cut. It gets one more night because one big pack covers it all. */
    public static final int MAX_CHICKEN = 3;
    /** 16.4 oz of a 16 oz pack still counts as one pack. */
    public static final double PKG_TOLERANCE = 0.03;
    /** Recipes making more than this many servings (batch recipes) aren't planned yet. */
    public static final int MAX_RECIPE_SERVINGS = 4;

    // ---- pantry basics: listed, but not counted toward the total unless marked as needed ----
    public static final Set<String> BASIC_AISLES = Set.of("Spices", "Baking & Oils");
    public static final Set<String> BASIC_KEYS = Set.of(
            "soy sauce", "rice vinegar", "balsamic vinegar", "red wine vinegar", "white wine vinegar", "cider vinegar",
            "worcestershire", "hot sauce", "sriracha", "mayonnaise", "dijon mustard", "yellow mustard", "honey",
            "maple syrup", "sesame oil", "bouillon paste", "beef bouillon paste", "vegetable bouillon paste");

    // ---- one kind of chicken per week ----
    /** Breasts, boneless thighs and cutlets swap freely in these recipes. */
    public static final List<String> CHICKEN_GROUP = List.of("chicken breast", "chicken thighs boneless", "chicken cutlets");
    /** Packs we'd actually buy for the group (whichever covers the week for less). */
    public static final List<String> CHICKEN_BUY = List.of("chicken breast", "chicken thighs boneless");

    // ---- freezing ----
    /** Shopping happens the day before the week starts, so on Wednesday the groceries are 3 days old. */
    public static final int SHOPPING_DAY = -1;

    // ---- cook once, use twice ----
    public static final String COOKED_CHICKEN = "rotisserie chicken";
    /** Meat from one rotisserie chicken, matching how recipes were priced. */
    public static final double COOKED_OZ_PER_CHICKEN = 24;
    /** Boneless meat loses about a quarter of its weight cooking. */
    public static final double RAW_TO_COOKED = 0.75;
    public static final List<String> RAW_CHICKEN = CHICKEN_GROUP;
    /** Cooked extras keep this long in the fridge; longer gaps get a freeze note. */
    public static final int COOKED_FRIDGE_DAYS = 3;

    /** Recipes that take leftover protein: cooked oz for the base servings, and how many days back it can come from. */
    public record LeftoverProtein(double oz, int maxDays) {}
    public static final Map<String, LeftoverProtein> LEFTOVER_PROTEIN = Map.of(
            "fried-rice", new LeftoverProtein(8, 7),
            "upgraded-ramen", new LeftoverProtein(3, 2)); // a quick lunch: only from a recent dinner

    /** Recipes that want rice cooked a day or more ahead. */
    public static final Set<String> DAY_OLD_RICE = Set.of("fried-rice");
    public static final List<String> RICE = List.of("jasmine rice", "white rice", "basmati rice");
    /** Proteins that work as leftovers in fried rice or ramen. */
    public static final Set<String> PROTEIN_OK = Set.of("chicken breast", "chicken thighs boneless", "chicken cutlets",
            "ground beef", "ground pork", "ground turkey", "pork chops", "pork butt", "steak", "ribeye", "shrimp", "tofu");

    // ---- choosing a week ----
    /** Random weeks tried before polishing. */
    public static final int SAMPLES = 150;
    /** How many of those get polished one meal at a time. */
    public static final int POLISH = 4;
    /** Polishing passes over the week. */
    public static final int MAX_PASSES = 3;
    /** Each dollar over budget counts this much against a plan. */
    public static final double OVER_BUDGET_WEIGHT = 4;
    /** A favorite is this many times as likely as another recipe to be tried first in a random week. */
    public static final double FAVORITE_WEIGHT = 3;
    /**
     * Each favorite in a week makes up for this many dollars of wasted food, so favorites win close calls.
     * It only counts for weeks within the budget, so a favorite is never a reason to go over.
     */
    public static final double FAVORITE_BONUS = 6;
    /** Among weeks within the budget, each dollar spent counts this much, so a roomy budget isn't used up for its own sake. */
    public static final double SPENDING_WEIGHT = 0.5;
    /** Any week within the budget beats any week over it, unless a pinned meal would be left out. */
    public static final double OVER_BUDGET_PENALTY = 200;
    /**
     * Each new plan is in the mood for different recipes: every recipe gets a random bonus of up to this many dollars.
     * Without it the search finds the same few low-waste dinners every time.
     */
    public static final double MOOD = 8;
    /** Repeating a meal from the last plans counts like wasting this many dollars. Favorites are welcome back. */
    public static final double REPEAT_PENALTY = 10;
    /** So does having the same main protein two nights in a row. */
    public static final double BACK_TO_BACK_PENALTY = 4;
    /** Leaving out a pinned meal is worse than anything else a week can do. */
    public static final double MISSING_PIN_PENALTY = 1000;
    /** At most this many of the swap suggestions are favorites, so there's always something else to see. */
    public static final int FAVORITE_SWAPS = 2;
    /** Penalty per dinner portion with no lunch to go to. */
    public static final double UNUSED_PORTION_PENALTY = 2;
}
