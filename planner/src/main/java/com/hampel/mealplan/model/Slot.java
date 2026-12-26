package com.hampel.mealplan.model;

/** The three meals of a day, in the order they're eaten. */
public enum Slot {
    BREAKFAST("Breakfast"), LUNCH("Lunch"), DINNER("Dinner");

    private final String mealType;

    Slot(String mealType) { this.mealType = mealType; }

    /** The recipe type that fills this slot ("Breakfast", "Lunch" or "Dinner"). */
    public String mealType() { return mealType; }

    public String json() { return name().toLowerCase(); }

    public static Slot fromJson(String s) { return valueOf(s.toUpperCase()); }
}
