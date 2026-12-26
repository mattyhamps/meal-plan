package com.hampel.mealplan.model;

/**
 * A recipe that has to be in the next week.
 *
 * @param day 0-6 for Mon-Sun, or null for any day. Only matters for dinners: a pinned breakfast or lunch is
 *            that week's staple, so it's on every day.
 */
public record Pin(String recipeId, Integer day) {}
