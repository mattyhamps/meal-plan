package com.hampel.mealplan.databuild;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Where each product is in the store, which is how the grocery list is grouped. */
final class Aisles {
    private static final Map<String, String> AISLE = new HashMap<>();

    /** Aisles whose products keep for months. Peanut butter and jelly are the exceptions,
                bought like other groceries. */
    private static final Set<String> KEEPS = Set.of("Pasta, Rice & Grains", "Condiments & Sauces", "Baking & Oils",
            "Spices", "Breakfast & Cereal");

    static {
        put("Meat & Seafood", "ground beef", "ground turkey", "ground pork", "italian sausage", "chorizo",
                "breakfast sausage",
                "chicken breast", "chicken thighs boneless", "chicken thighs bone-in", "chicken cutlets",
                "chicken wings", "pork chops", "pork butt", "steak", "ribeye", "salmon", "shrimp");
        put("Deli", "rotisserie chicken", "deli turkey", "prosciutto", "pepperoni", "hummus", "guacamole",
                "pico de gallo");
        put("Dairy & Eggs", "eggs", "milk", "half and half", "heavy cream", "butter", "sour cream", "cream cheese",
                "greek yogurt", "yogurt", "cheddar shredded", "mexican cheese", "mozzarella shredded",
                "fresh mozzarella", "parmesan", "ricotta", "gouda", "american cheese", "monterey jack", "feta",
                "halloumi", "creme fraiche", "crescent dough", "biscuit dough", "tofu");
        put("Produce", "onion", "red onion", "shallot", "garlic", "ginger", "scallions", "potatoes", "sweet potatoes",
                "carrots", "shredded carrots", "celery", "bell pepper", "red bell pepper", "jalapeno",
                "cubanelle pepper", "zucchini", "cucumber", "mini cucumbers", "english cucumber", "broccoli",
                "broccoli florets", "green beans", "brussels sprouts", "cauliflower", "eggplant", "mushrooms",
                "spinach", "arugula", "lettuce", "coleslaw mix", "red cabbage", "tomato", "grape tomatoes", "avocado",
                "lemon", "lime", "banana", "apple", "granny smith", "pear", "cilantro", "parsley", "dill", "basil",
                "thyme", "rosemary", "mint", "thai basil", "pomegranate", "grapes", "lime leaves");
        put("Bakery & Bread", "sandwich bread", "sourdough bread", "brioche buns", "potato buns", "ciabatta",
                "baguette",
                "english muffins", "pitas", "flour tortillas", "large flour tortillas", "corn tortillas");
        put("Frozen", "frozen meatballs", "berries", "belgian waffles", "frozen mixed vegetables", "frozen peas",
                "frozen peas and carrots", "frozen corn", "frozen diced potatoes", "frozen cauliflower rice");
        put("Pasta, Rice & Grains", "jasmine rice", "white rice", "basmati rice", "arborio rice", "sushi rice",
                "quinoa", "red lentils",
                "pasta", "cavatappi", "rotini", "orzo", "egg noodles", "lasagna noodles", "ramen",
                "old fashioned oats", "quick oats");
        put("Fresh Pasta", "ravioli");
        put("Breakfast & Cereal", "cereal", "granola", "pancake mix", "peanut butter", "jelly", "fig jam",
                "red pepper jelly", "honey",
                "maple syrup");
        put("Canned & Jarred", "black beans", "chickpeas", "diced tomatoes", "fire roasted tomatoes",
                "crushed tomatoes",
                "tomato sauce", "tomato paste", "marinara", "pizza sauce", "coconut milk", "bamboo shoots",
                "roasted red peppers", "sun dried tomatoes", "cream of mushroom soup", "cream of chicken soup",
                "tomato soup", "chicken broth", "vegetable broth", "salsa", "salsa verde", "pineapple", "canned tuna",
                "chipotle in adobo");
        put("Snacks", "tortilla chips", "croutons", "crispy fried onions", "peanuts", "cashews", "pistachios",
                "sliced almonds", "dried cranberries", "pecans", "chocolate chips");
        put("Condiments & Sauces", "bouillon paste", "beef bouillon paste", "vegetable bouillon paste",
                "mushroom bouillon", "soy sauce",
                "sesame oil", "rice vinegar", "balsamic vinegar", "red wine vinegar", "white wine vinegar",
                "cider vinegar", "mirin", "fish sauce", "sriracha", "hot sauce", "buffalo sauce", "bbq sauce",
                "worcestershire", "sweet soy glaze", "ponzu", "sweet chili sauce", "red curry paste", "gochujang",
                "mayonnaise", "dijon mustard", "whole grain mustard", "yellow mustard", "honey dijon dressing",
                "ranch dressing", "caesar dressing", "italian dressing", "blue cheese dressing", "balsamic glaze",
                "liquid smoke", "white wine", "sherry");
        put("Baking & Oils", "flour", "panko", "breadcrumbs", "olive oil", "vegetable oil", "coconut oil",
                "cooking spray",
                "sugar", "brown sugar", "powdered sugar", "baking soda", "baking powder", "yeast", "cornstarch",
                "vanilla", "cocoa powder");
        put("Spices", "salt", "black pepper", "garlic powder", "onion powder", "paprika", "smoked paprika",
                "chili powder",
                "cumin", "coriander", "turmeric", "cinnamon", "ground ginger", "oregano", "basil dried",
                "thyme dried", "italian seasoning", "red pepper flakes", "cayenne", "celery salt",
                "poultry seasoning", "dry mustard", "allspice", "caraway", "sesame seeds", "nori");
    }

    private Aisles() {}

    private static void put(String aisle, String... keys) { for (String k : keys) AISLE.put(k, aisle); }

    static String of(String key) {
        String aisle = AISLE.get(key);
        if (aisle == null) throw new IllegalArgumentException("No aisle for \"" + key + "\". Add it to Aisles.");
        return aisle;
    }

    static boolean isPantry(String key) {
        return KEEPS.contains(of(key)) && !key.equals("peanut butter") && !key.equals("jelly");
    }
}
