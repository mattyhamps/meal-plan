package com.hampel.mealplan.planner;

import static com.hampel.mealplan.planner.Rules.*;

import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.Pin;
import com.hampel.mealplan.model.PlanTypes.Cooked;
import com.hampel.mealplan.model.PlanTypes.Generated;
import com.hampel.mealplan.model.PlanTypes.GroceryItem;
import com.hampel.mealplan.model.PlanTypes.Plan;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Picks a week: tries many random weeks, polishes the most promising few one meal at a time,
 * then picks a varied one that fits the budget (or the cheapest if none does).
 */
public final class Generator {
    private final Planner planner;

    public Generator(Planner planner) { this.planner = planner; }

    /** Batch recipes (energy balls, banana bread, 8 burritos) don't fit a one-day slot yet. */
    public static boolean canPlan(Meal m) { return m.servings() <= MAX_RECIPE_SERVINGS; }

    /** Recipes that can fill a slot, honoring "keep it easy". */
    public List<Meal> pool(Slot slot, Settings s) {
        List<Meal> p = planner.catalog().meals().stream()
                .filter(m -> m.type().equals(slot.mealType()) && canPlan(m)).toList();
        if (s.easy()) {
            List<Meal> easy = p.stream().filter(Meal::easy).toList();
            int needed = 0;
            for (boolean on : s.slots().get(slot)) if (on) needed++;
            if (easy.size() >= Math.min(needed, 3)) p = easy;
        }
        return p;
    }

    /** The order to try recipes in: random, with favorites likely to come early. */
    private static List<Meal> tryOrder(List<Meal> pool, Set<String> favorites, Rng r) {
        // the plain shuffle keeps weeks without favorites exactly as they were
        if (favorites.isEmpty()) return r.shuffle(pool);
        return r.shuffle(pool, m -> favorites.contains(m.id()) ? FAVORITE_WEIGHT : 1);
    }

    private Choices randomChoices(Settings s, Set<String> favorites, PinPlan pins, Rng r) {
        String[] dinner = copy(pins.dinnerOn);
        if (!pins.anyDay.isEmpty()) placeAnywhere(pins.anyDay, dinner, s, r);
        // dinners: all different, limited repeats of the same protein
        List<Meal> dinners = tryOrder(pool(Slot.DINNER, s), favorites, r);
        Map<String, Integer> proteinCount = new HashMap<>();
        for (String id : dinner) if (id != null) proteinCount.merge(planner.catalog().meal(id).proteinOrId(), 1, Integer::sum);
        int k = 0;
        for (int d = 0; d < 7; d++) {
            if (!s.slots().dinner()[d] || dinner[d] != null) continue;
            while (k < dinners.size()) {
                Meal m = dinners.get(k++);
                if (pins.isPinned(m.id())) continue;
                String pr = m.proteinOrId();
                if (proteinCount.getOrDefault(pr, 0) >= MAX_SAME_PROTEIN) continue;
                proteinCount.merge(pr, 1, Integer::sum);
                dinner[d] = m.id();
                break;
            }
        }
        Choices out = Choices.empty().with(Slot.DINNER, dinner);
        // breakfasts and lunches: two staples that alternate, like a real week
        for (Slot slot : List.of(Slot.BREAKFAST, Slot.LUNCH)) {
            List<Meal> p = tryOrder(pool(slot, s), favorites, r);
            if (p.isEmpty() && pins.staples(slot).isEmpty()) continue;
            List<Meal> pinned = pins.staples(slot);
            List<Meal> pick = pinned.isEmpty() ? p.subList(0, Math.min(2, p.size())) : pinned;
            String[] days = new String[7];
            int i = 0;
            for (int d = 0; d < 7; d++) if (s.slots().get(slot)[d]) days[d] = pick.get(i++ % pick.size()).id();
            out = out.with(slot, days);
        }
        return out;
    }

    /** Put each pinned dinner on a random free day. The search then keeps the days that work out best. */
    private static void placeAnywhere(List<Meal> meals, String[] dinner, Settings s, Rng r) {
        List<Integer> free = new ArrayList<>();
        for (int d = 0; d < 7; d++) if (s.slots().dinner()[d] && dinner[d] == null) free.add(d);
        free = r.shuffle(free);
        for (int i = 0; i < meals.size(); i++) dinner[free.get(i)] = meals.get(i).id();
    }

    /** Lower is better: being over budget hurts most, then food bought but not eaten. Favorites help. */
    static double objective(Plan p, double budget, Set<String> favorites, PinPlan pins) {
        double missing = pins.isEmpty() ? 0 : pins.missingFrom(p).size() * MISSING_PIN_PENALTY;
        if (p.total() > budget) return missing + (p.total() - budget) * OVER_BUDGET_WEIGHT + wasteScore(p);
        return missing + wasteScore(p) - favoritesIn(p, favorites) * FAVORITE_BONUS;
    }

    /** How many different favorites the week cooks. */
    private static long favoritesIn(Plan p, Set<String> favorites) {
        if (favorites.isEmpty()) return 0;
        return p.cooked().stream().map(Cooked::recipeId).distinct().filter(favorites::contains).count();
    }

    /** Money spent on food that doesn't get eaten this week, plus a penalty for orphan portions. */
    public static double wasteScore(Plan p) {
        double bought = 0, used = 0;
        for (GroceryItem g : p.groceries()) if (!g.basic()) bought += g.cost();
        for (GroceryItem g : p.groceries()) if (!g.basic()) used += g.needed() * g.price() / g.size();
        return bought - used + p.unusedPortions() * UNUSED_PORTION_PENALTY;
    }

    private boolean dinnerAllowed(Choices choices, int day, Meal m, Settings s) {
        int same = 0;
        for (int d = 0; d < 7; d++) {
            if (d == day || !s.slots().dinner()[d] || choices.dinner()[d] == null) continue;
            Meal o = planner.catalog().meal(choices.dinner()[d]);
            if (o.id().equals(m.id())) return false;
            if (o.proteinOrId().equals(m.proteinOrId())) same++;
        }
        return same < MAX_SAME_PROTEIN;
    }

    private record Week(Choices choices, Plan plan) {}

    private record Move(Slot slot, int day) {}

    /** Improve a week one meal at a time until no single change helps. */
    private Week improve(Choices start, Settings s, Set<String> have, Set<String> favorites, PinPlan pins, Rng r) {
        Choices choices = start;
        Plan plan = planner.derive(choices, s, have);
        double score = objective(plan, s.budget(), favorites, pins);
        Map<Slot, List<Meal>> pools = new EnumMap<>(Slot.class);
        for (Slot slot : Slot.values()) pools.put(slot, pool(slot, s));
        for (int pass = 0; pass < MAX_PASSES; pass++) {
            boolean improved = false;
            List<Move> moves = new ArrayList<>();
            for (Slot slot : Slot.values())
                for (int d = 0; d < 7; d++) if (s.slots().get(slot)[d] && choices.get(slot)[d] != null) moves.add(new Move(slot, d));
            for (Move mv : r.shuffle(moves)) {
                Slot slot = mv.slot();
                int d = mv.day();
                if (pins.isPinned(choices.get(slot)[d])) continue;
                // staples change as a group, so only try the first day of each group
                if (slot != Slot.DINNER && indexOf(choices.get(slot), choices.get(slot)[d]) != d) continue;
                for (Meal m : r.shuffle(pools.get(slot))) {
                    if (m.id().equals(choices.get(slot)[d])) continue;
                    if (slot == Slot.DINNER && !dinnerAllowed(choices, d, m, s)) continue;
                    if (slot != Slot.DINNER && indexOf(choices.get(slot), m.id()) >= 0) continue;
                    Choices next = Edits.applySwap(choices, d, slot, m.id());
                    Plan p = planner.derive(next, s, have);
                    double sc = objective(p, s.budget(), favorites, pins);
                    if (sc < score - 0.01) {
                        choices = next;
                        plan = p;
                        score = sc;
                        improved = true;
                    }
                }
            }
            if (!improved) break;
        }
        return new Week(choices, plan);
    }

    private static int indexOf(String[] a, String v) {
        for (int i = 0; i < a.length; i++) if (v == null ? a[i] == null : v.equals(a[i])) return i;
        return -1;
    }

    private record Candidate(Choices choices, Plan plan, double score) {}

    /**
     * Make a week.
     *
     * @param favorites recipe ids to plan more often
     * @param pinned    meals that have to be in it, even if that breaks the budget
     */
    public Generated generate(Settings s, Set<String> have, long seed, Set<String> favorites, List<Pin> pinned) {
        PinPlan pins = new PinPlan(pinned, s, planner.catalog());
        Week week = search(s, have, seed, favorites, pins);
        return new Generated(week.choices(), week.plan(), pins.noticesFor(week.plan(), s.budget()));
    }

    private Week search(Settings s, Set<String> have, long seed, Set<String> favorites, PinPlan pins) {
        Rng r = new Rng(seed);
        List<Candidate> cands = new ArrayList<>();
        for (int t = 0; t < SAMPLES; t++) {
            Choices choices = randomChoices(s, favorites, pins, r);
            Plan plan = planner.derive(choices, s, have);
            cands.add(new Candidate(choices, plan, objective(plan, s.budget(), favorites, pins)));
        }
        cands.sort(Comparator.comparingDouble(Candidate::score));
        // polish a mix of the best and some random ones so results don't all look alike
        List<Candidate> starts = new ArrayList<>();
        starts.add(cands.get(0));
        List<Candidate> others = r.shuffle(cands.subList(1, Math.min(30, cands.size())));
        starts.addAll(others.subList(0, Math.min(POLISH - 1, others.size())));
        List<Week> done = new ArrayList<>();
        for (Candidate c : starts) done.add(improve(c.choices(), s, have, favorites, pins, r));
        if (!pins.isEmpty()) {
            List<Week> complete = done.stream().filter(w -> pins.missingFrom(w.plan()).isEmpty()).toList();
            if (!complete.isEmpty()) done = complete;
        }
        List<Week> under = done.stream().filter(w -> w.plan().total() <= s.budget()).toList();
        if (!under.isEmpty()) return under.get((int) Math.floor(r.next() * under.size()));
        return done.stream().min(Comparator.comparingDouble(w -> w.plan().total())).orElseThrow();
    }

    static String[] copy(String[] a) { return Arrays.copyOf(a, a.length); }
}
