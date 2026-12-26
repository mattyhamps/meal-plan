package com.hampel.mealplan.planner;

import com.hampel.mealplan.data.Catalog;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.Pin;
import com.hampel.mealplan.model.PlanTypes.Cooked;
import com.hampel.mealplan.model.PlanTypes.Plan;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Where the pinned meals go, worked out before a week is made. Dinners pinned to a day get it, or the nearest
 * day that's free. Dinners for any day are left for the search to place. Anything the person should know
 * becomes a notice.
 */
final class PinPlan {
    /** Recipe id for each day with a dinner pinned to it; null elsewhere. */
    final String[] dinnerOn = new String[7];
    /** Pinned dinners that can go on any free day. */
    final List<Meal> anyDay = new ArrayList<>();
    final List<Meal> breakfasts = new ArrayList<>();
    final List<Meal> lunches = new ArrayList<>();
    /** Every meal that found a place, by id. */
    private final Map<String, Meal> placed = new LinkedHashMap<>();
    private final List<String> notices = new ArrayList<>();

    PinPlan(List<Pin> pins, Settings s, Catalog catalog) {
        Map<String, Pin> dinners = new LinkedHashMap<>(); // by id, so pinning a recipe twice counts once
        for (Pin p : pins) {
            Meal m = catalog.meal(p.recipeId());
            if (m == null) continue; // a recipe that's gone from the bank
            if (m.type().equals(Slot.DINNER.mealType())) dinners.put(m.id(), p);
            else staple(m, m.type().equals(Slot.LUNCH.mealType()) ? Slot.LUNCH : Slot.BREAKFAST, s);
        }
        boolean[] on = s.slots().dinner();
        // pinned days first, so a dinner that has to move can't take a day someone else asked for
        for (Pin p : dinners.values()) {
            if (p.day() != null && on[p.day()] && dinnerOn[p.day()] == null) place(catalog.meal(p.recipeId()), p.day());
        }
        for (Pin p : dinners.values()) {
            Meal m = catalog.meal(p.recipeId());
            if (p.day() == null || placed.containsKey(m.id())) continue;
            int day = nearestFree(p.day(), on);
            if (day < 0) {
                noRoom(m, "dinner");
                continue;
            }
            place(m, day);
            String why = on[p.day()] ? " already has a pinned dinner" : " has no dinner planned";
            notices.add(Rules.DAYS[p.day()] + why + ", so " + m.name() + " is on " + Rules.DAYS[day] + ".");
        }
        int free = 0;
        for (int d = 0; d < 7; d++) if (on[d] && dinnerOn[d] == null) free++;
        for (Pin p : dinners.values()) {
            Meal m = catalog.meal(p.recipeId());
            if (p.day() != null) continue;
            if (anyDay.size() < free) {
                anyDay.add(m);
                placed.put(m.id(), m);
            } else {
                noRoom(m, "dinner");
            }
        }
    }

    private void staple(Meal m, Slot slot, Settings s) {
        List<Meal> list = staples(slot);
        if (list.contains(m)) return;
        int days = 0;
        for (boolean on : s.slots().get(slot)) if (on) days++;
        if (list.size() >= days) {
            noRoom(m, slot.json());
            return;
        }
        list.add(m);
        placed.put(m.id(), m);
    }

    private void place(Meal m, int day) {
        dinnerOn[day] = m.id();
        placed.put(m.id(), m);
    }

    private int nearestFree(int day, boolean[] on) {
        for (int away = 1; away < 7; away++) {
            for (int d : new int[] {day + away, day - away}) if (d >= 0 && d < 7 && on[d] && dinnerOn[d] == null) return d;
        }
        return -1;
    }

    private void noRoom(Meal m, String slot) {
        notices.add("There was no free " + slot + " for " + m.name() + " this week.");
    }

    boolean isEmpty() { return placed.isEmpty(); }

    boolean isPinned(String recipeId) { return placed.containsKey(recipeId); }

    /** The pinned breakfasts or lunches. */
    List<Meal> staples(Slot slot) { return slot == Slot.BREAKFAST ? breakfasts : lunches; }

    /** Pinned meals the week never cooks. Only happens to a lunch, when leftovers cover every day it's on. */
    List<Meal> missingFrom(List<Cooked> cooked) {
        List<Meal> out = new ArrayList<>(placed.values());
        for (Cooked c : cooked) out.removeIf(m -> m.id().equals(c.recipeId()));
        return out;
    }

    /** What to tell the person about the finished week. */
    List<String> noticesFor(Plan p, double budget) {
        List<String> out = new ArrayList<>(notices);
        for (Meal m : missingFrom(p.cooked())) out.add("Leftovers cover every lunch this week, so you won't need " + m.name() + ".");
        if (!isEmpty() && p.total() > budget) {
            out.add(String.format(Locale.US, "$%.2f over budget with ", p.total() - budget) + names() + " pinned.");
        }
        return out;
    }

    private String names() {
        List<String> names = placed.values().stream().map(Meal::name).toList();
        int last = names.size() - 1;
        return last == 0 ? names.get(0) : String.join(", ", names.subList(0, last)) + " and " + names.get(last);
    }
}
