package com.hampel.mealplan.databuild;

import static java.util.Map.entry;

import java.util.Map;
import java.util.Set;

/**
 * Works out how much of a store package a recipe amount uses: 2 tbsp of butter is 1 oz of a 16 oz box.
 * The numbers are kitchen estimates. A wrong one shows up as an odd "Uses ..." line on the grocery list.
 */
final class CostModel {
    private static Map.Entry<String, Double> e(String key, double value) { return entry(key, value); }

    /** Fluid ounces in each volume unit. */
    private static final Map<String, Double> FL_OZ = Map.of("tsp", 1.0 / 6, "tbsp", 0.5, "cup", 8.0);

    private static final Map<String, Double> WEIGHT_OZ = Map.of("oz", 1.0, "lb", 16.0);

    /** Things sold by weight but measured by volume: ounces in a cup. */
    private static final Map<String, Double> OZ_PER_CUP = Map.ofEntries(
            e("jasmine rice", 6.5), e("white rice", 6.5), e("basmati rice", 6.5), e("arborio rice", 7),
            e("sushi rice", 7), e("quinoa", 6), e("red lentils", 7), e("orzo", 6), e("old fashioned oats", 3.2),
            e("quick oats", 3.2), e("cereal", 1), e("granola", 4), e("pancake mix", 4.5), e("flour", 4.5),
            e("panko", 2), e("breadcrumbs", 4), e("sugar", 7), e("brown sugar", 7.5), e("powdered sugar", 4),
            e("cornstarch", 4.5), e("baking soda", 8), e("baking powder", 8), e("salt", 10), e("cheddar shredded", 4),
            e("mexican cheese", 4), e("mozzarella shredded", 4), e("monterey jack", 4), e("parmesan", 3),
            e("feta", 4.5), e("ricotta", 8.5), e("sour cream", 8.5), e("cream cheese", 8), e("greek yogurt", 8.5),
            e("yogurt", 8.5), e("butter", 8), e("mayonnaise", 8), e("peanut butter", 9), e("jelly", 11),
            e("fig jam", 11), e("red pepper jelly", 11), e("honey", 12), e("guacamole", 8.5), e("pico de gallo", 8),
            e("salsa", 9), e("salsa verde", 9), e("hummus", 8.5), e("creme fraiche", 8), e("pizza sauce", 8.5),
            e("marinara", 8.5), e("tomato paste", 9), e("sriracha", 9.5), e("bbq sauce", 10),
            e("sweet soy glaze", 10), e("dijon mustard", 9), e("whole grain mustard", 9), e("yellow mustard", 9),
            e("red curry paste", 9), e("bouillon paste", 9.6), e("beef bouillon paste", 9.6),
            e("vegetable bouillon paste", 9.6), e("chocolate chips", 6), e("pecans", 4), e("peanuts", 5),
            e("cashews", 5), e("pistachios", 4.3), e("sliced almonds", 3), e("dried cranberries", 4.2),
            e("sesame seeds", 5), e("crispy fried onions", 2), e("croutons", 1.5), e("tortilla chips", 1),
            e("sun dried tomatoes", 4), e("frozen peas", 5), e("frozen mixed vegetables", 5), e("frozen corn", 5),
            e("frozen peas and carrots", 5), e("frozen diced potatoes", 5), e("shredded carrots", 3.5),
            e("red cabbage", 3), e("spinach", 1), e("arugula", 1), e("grape tomatoes", 6), e("mushrooms", 3),
            e("pineapple", 6), e("berries", 5), e("pomegranate", 6), e("black beans", 6), e("chickpeas", 6),
            e("diced tomatoes", 8), e("fire roasted tomatoes", 8), e("crushed tomatoes", 8.5), e("tomato sauce", 8.5),
            e("cream of mushroom soup", 8.5), e("cream of chicken soup", 8.5), e("tomato soup", 8.5),
            e("roasted red peppers", 6), e("ravioli", 4), e("frozen cauliflower rice", 4.5), e("broccoli florets", 3),
            e("coleslaw mix", 3));

    /** Anything sold by weight that isn't listed above is a spice: about 2.8 g a teaspoon. */
    private static final double SPICE_OZ_PER_CUP = 0.1 * 48;

    /** "key unit" -> how much of the package's own unit that is: a clove is a tenth of a head of garlic. */
    private static final Map<String, Double> PER_UNIT = Map.ofEntries(
            e("garlic clove", 0.1), e("ginger thumb", 0.25), e("ginger inch", 0.25), e("ginger tsp", 0.08),
            e("ginger tbsp", 0.25), e("scallions each", 1.0 / 6), e("scallions cup", 0.75), e("celery stalk", 0.1),
            e("celery oz", 0.05), e("cilantro oz", 0.5), e("cilantro cup", 0.5), e("parsley oz", 0.5),
            e("parsley tbsp", 0.05), e("parsley tsp", 0.02), e("garlic tsp", 0.1), e("garlic tbsp", 0.3),
            e("onion cup", 1), e("lime tbsp", 0.5), e("lemon tbsp", 0.33), e("cauliflower head", 1),
            e("lettuce head", 1), e("lettuce leaf", 0.08), e("bell pepper cup", 1), e("carrots each", 0.15),
            e("broccoli oz", 1.0 / 12), e("zucchini each", 1), e("rotisserie chicken cup", 0.33),
            e("rotisserie chicken oz", 1.0 / 24), e("rotisserie chicken lb", 0.67), e("cucumber each", 1),
            e("banana each", 1), e("carrots cup", 0.3), e("potatoes each", 0.5), e("bell pepper each", 1),
            e("onion each", 1), e("eggplant each", 1), e("avocado each", 1), e("apple oz", 1.0 / 6),
            e("apple cup", 0.5), e("avocado tbsp", 1.0 / 8), e("gouda slice", 0.75), e("sweet potatoes each", 0.6),
            e("nori each", 0.077), e("chicken thighs bone-in each", 0.4), e("lasagna noodles each", 0.8),
            e("roasted red peppers each", 1.5), e("sour cream each", 4));

    /** Ounces in one HelloFresh packet, for things sold by weight. Anything else counts as 1 oz. */
    private static final Map<String, Double> OZ_PER_PACKET = Map.of("bouillon paste", 0.17, "beef bouillon paste", 0.17,
            "vegetable bouillon paste", 0.17, "red pepper jelly", 1.5, "fig jam", 1.5);

    /** Sold one at a time but sometimes given by weight. They come to about 8 oz each. */
    private static final Set<String> ABOUT_8_OZ = Set.of("onion", "red onion", "shallot", "bell pepper", "zucchini", "tomato");

    /** Homemade blends and sauces: what one packet (or tablespoon) costs, from the spice prices. */
    private static final Map<String, Double> BLEND_COST = Map.ofEntries(
            e("southwest spice blend", 0.3), e("shawarma spice blend", 0.4), e("mexican spice blend", 0.3),
            e("tunisian spice blend", 0.45), e("fry seasoning", 0.25), e("sweet & smoky bbq seasoning", 0.3),
            e("tex-mex paste", 0.25), e("smoky red pepper crema", 0.3), e("umami ginger sauce", 0.35),
            e("pork rub", 0.35));

    private CostModel() {}

    /** A recipe amount in the package's unit, or null if there's no way to convert it. */
    static Double inPackageUnits(String key, Product p, double qty, String unit) {
        Double per = PER_UNIT.get(key + " " + unit);
        if (per != null) return qty * per;
        if (unit.equals("pinch") || unit.equals("spray")) return 0.0; // too little to count
        String sold = p.unit();
        if (sold.equals(unit)) return qty;
        Double weight = WEIGHT_OZ.get(unit), volume = FL_OZ.get(unit), soldWeight = WEIGHT_OZ.get(sold);
        if (soldWeight != null) {
            if (weight != null) return qty * weight / soldWeight;
            if (volume != null) return qty * volume / 8 * OZ_PER_CUP.getOrDefault(key, SPICE_OZ_PER_CUP) / soldWeight;
            if (unit.equals("packet")) return qty * OZ_PER_PACKET.getOrDefault(key, 1.0) / soldWeight;
            if (unit.equals("can (15 oz)")) return qty * 15 / soldWeight;
            return unit.equals("bag") && sold.equals("oz") ? Double.valueOf(qty * p.size()) : null;
        }
        return switch (sold) {
            case "fl oz" -> volume != null ? Double.valueOf(qty * volume)
                    : unit.equals("oz") ? Double.valueOf(qty)
                    : unit.equals("ml") ? Double.valueOf(qty / 29.6) : null;
            case "each" -> switch (unit) {
                case "packet", "head", "can (15 oz)" -> qty;
                default -> weight != null && ABOUT_8_OZ.contains(key) ? Double.valueOf(qty * weight / 8) : null;
            };
            case "bunch", "slice" -> unit.equals("each") ? Double.valueOf(qty) : null;
            default -> null;
        };
    }

    /** What a homemade blend costs for this amount. */
    static double blendCost(String blend, double qty, String unit) {
        if (!unit.equals("tbsp") && !unit.equals("packet")) {
            throw new IllegalArgumentException("Give \"" + blend + "\" in tbsp or packets, not " + unit);
        }
        Double each = BLEND_COST.get(blend);
        if (each == null) throw new IllegalArgumentException("No cost for the blend \"" + blend + "\". Add it to CostModel.");
        return each * qty;
    }
}
