package com.hampel.mealplan.planner;

import java.util.HashMap;
import java.util.Map;

/**
 * How long things keep in the fridge (or on the counter, for bread), and how to freeze what's left.
 * Only ingredients that freeze reasonably well are listed. The times for raw meat, poultry and fish follow the
 * cold storage chart at foodsafety.gov: 1 to 2 days, or 3 to 5 for steaks and chops.
 */
public final class Freezer {
    private Freezer() {}

    enum Kind {
        /** Raw meat and fish: the days count from shopping, opened or not. */
        RAW,
        /** Cans and cartons: an unopened one keeps, so only an opened one has to be frozen. */
        SHELF,
        /** Anything else: the days count from the first time it's used. */
        OPENED
    }

    /** @param thaw whether it has to thaw in the fridge the night before, rather than being used frozen */
    record Info(int days, Kind kind, boolean thaw, String how) {}

    private static Info opened(int days, String how) { return new Info(days, Kind.OPENED, true, how); }

    private static Info useFrozen(int days, String how) { return new Info(days, Kind.OPENED, false, how); }

    private static final Info MEAT = new Info(2, Kind.RAW, true, "Split it by meal and wrap it tightly or bag it flat. Keeps 3 months.");
    private static final Info CUTS = new Info(4, Kind.RAW, true, "Wrap each piece tightly. Keeps 4 months.");
    private static final Info SEAFOOD = new Info(2, Kind.RAW, true, "Bag it airtight. Keeps 3 months.");
    private static final Info BREAD = useFrozen(7, "Bag it; keeps 3 months. Toast or warm straight from frozen.");
    private static final Info TORTILLA = useFrozen(7, "Bag with parchment between them; keeps 3 months.");
    private static final Info SHRED = useFrozen(7, "Bag it; keeps 3 months. Best melted, not raw.");
    private static final Info CAN = new Info(4, Kind.SHELF, true, "Freeze in a container or ice-cube tray; keeps 3 months.");

    private static final Map<String, Info> TABLE = new HashMap<>();
    private static void put(Info info, String... keys) { for (String k : keys) TABLE.put(k, info); }

    static {
        put(MEAT, "ground beef", "ground turkey", "ground pork", "italian sausage", "chorizo", "breakfast sausage",
                "chicken breast", "chicken thighs boneless", "chicken thighs bone-in", "chicken cutlets", "chicken wings");
        put(CUTS, "pork chops", "pork butt", "steak", "ribeye");
        put(SEAFOOD, "salmon", "shrimp");
        put(opened(3, "Pull the meat off and bag it; keeps 3 months."), "rotisserie chicken");
        put(opened(4, "Bag slices flat; keeps 2 months. Best in hot sandwiches after."), "deli turkey");
        put(opened(5, "Bag slices flat with parchment between; keeps 2 months."), "prosciutto");
        put(opened(3, "Freeze in water in a container; texture gets chewier, great for stir-fries."), "tofu");
        put(opened(7, "Freeze in an ice-cube tray; use in cooking, not whipping."), "heavy cream");
        put(opened(7, "Freeze in an ice-cube tray for cooking."), "half and half");
        put(opened(5, "Freeze in a container; use in baked dishes after."), "ricotta");
        put(SHRED, "cheddar shredded", "mexican cheese", "mozzarella shredded", "monterey jack");
        put(BREAD, "sandwich bread", "sourdough bread", "brioche buns", "potato buns", "ciabatta", "english muffins", "pitas");
        put(opened(2, "Slice and bag it; keeps 3 months. Warm in the oven from frozen."), "baguette");
        put(TORTILLA, "flour tortillas", "large flour tortillas", "corn tortillas");
        put(useFrozen(3, "Freeze on a tray, then bag; cook straight from frozen."), "ravioli");
        put(CAN, "chicken broth", "vegetable broth", "coconut milk", "diced tomatoes", "fire roasted tomatoes",
                "crushed tomatoes", "tomato sauce", "marinara", "pizza sauce", "black beans", "chickpeas");
        put(new Info(5, Kind.SHELF, false, "Freeze in tablespoon blobs on parchment, then bag."), "tomato paste");
        put(new Info(7, Kind.SHELF, false, "Freeze each pepper with a little sauce in an ice-cube tray."), "chipotle in adobo");
        put(useFrozen(4, "Bag it; use frozen in cooking or smoothies, not salads."), "spinach");
        put(useFrozen(7, "Peel, slice and bag; great for smoothies or banana bread."), "banana");
        put(useFrozen(5, "Dice and bag; use in cooked dishes."), "bell pepper", "red bell pepper");
        put(useFrozen(14, "Freeze whole; grate it straight from frozen."), "ginger");
    }

    /** Freezing info, or null if it doesn't freeze well. */
    static Info info(String key) { return TABLE.get(key); }
}
