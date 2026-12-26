package com.hampel.mealplan.planner;

import static com.hampel.mealplan.planner.Rules.*;

import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.Pin;
import com.hampel.mealplan.model.PlanTypes.Cooked;
import com.hampel.mealplan.model.PlanTypes.Generated;
import com.hampel.mealplan.model.PlanTypes.Plan;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.planner.Planner.Cost;
import com.hampel.mealplan.planner.Planner.Pricer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Picks a week: tries many random weeks, polishes the most promising few one meal at a time,
 * then picks a varied one that fits the budget (or the cheapest if none does).
 */
public final class Generator {
    private final Planner planner;
    private final Set<String> ruledOut;

    public Generator(Planner planner) { this(planner, Set.of()); }

    /** @param ruledOut recipe ids never to choose or suggest. A pinned meal is still planned. */
    public Generator(Planner planner, Set<String> ruledOut) {
        this.planner = planner;
        this.ruledOut = ruledOut;
    }

    /** Batch recipes (energy balls, banana bread, 8 burritos) don't fit a one-day slot yet. */
    public static boolean canPlan(Meal m) { return m.servings() <= MAX_RECIPE_SERVINGS; }

    /**
     * Recipes that can fill a slot, honoring "keep it easy" and what's been ruled out. If either leaves too few
     * for the week, it's ignored: a full week is better than empty days.
     */
    public List<Meal> pool(Slot slot, Settings s) {
        List<Meal> p = planner.catalog().meals().stream()
                .filter(m -> m.type().equals(slot.mealType()) && canPlan(m)).toList();
        int days = 0;
        for (boolean on : s.slots().get(slot)) if (on) days++;
        int needed = slot == Slot.DINNER ? days : Math.min(days, 1); // breakfasts and lunches repeat
        List<Meal> allowed = p.stream().filter(m -> !ruledOut.contains(m.id())).toList();
        if (allowed.size() >= needed) p = allowed;
        if (s.easy()) {
            List<Meal> easy = p.stream().filter(Meal::easy).toList();
            if (easy.size() >= (slot == Slot.DINNER ? days : Math.min(days, 3))) p = easy;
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
        for (String id : dinner) if (id != null) proteinCount.merge(planner.proteinGroup(planner.catalog().meal(id)), 1, Integer::sum);
        int k = 0;
        for (int d = 0; d < 7; d++) {
            if (!s.slots().dinner()[d] || dinner[d] != null) continue;
            while (k < dinners.size()) {
                Meal m = dinners.get(k++);
                if (pins.isPinned(m.id())) continue;
                String pr = planner.proteinGroup(m);
                if (proteinCount.getOrDefault(pr, 0) >= Planner.maxDinners(pr)) continue;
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

    /** What this plan would like, besides being cheap and using everything up. */
    private record Taste(Set<String> favorites, Set<String> recent, Map<String, Double> mood, PinPlan pins) {}

    /** Lower is better: being over budget hurts most, then food bought but not eaten. Variety and favorites help. */
    private double objective(Cost c, double budget, Taste taste) {
        double score = wasteScore(c) + backToBack(c) * BACK_TO_BACK_PENALTY;
        if (!taste.pins().isEmpty()) score += taste.pins().missingFrom(c.cooked()).size() * MISSING_PIN_PENALTY;
        Set<String> meals = new HashSet<>();
        for (Cooked k : c.cooked()) meals.add(k.recipeId());
        for (String id : meals) if (taste.recent().contains(id) && !taste.favorites().contains(id)) score += REPEAT_PENALTY;
        if (c.total() > budget) return score + OVER_BUDGET_PENALTY + (c.total() - budget) * OVER_BUDGET_WEIGHT;
        // wanting something is never a reason to go over
        score += c.total() * SPENDING_WEIGHT;
        for (String id : meals) score -= taste.mood().get(id) + (taste.favorites().contains(id) ? FAVORITE_BONUS : 0);
        return score;
    }

    /** How many nights have the same main protein as the night before. */
    private int backToBack(Cost c) {
        String[] nights = new String[7];
        for (Cooked k : c.cooked()) if (k.slot() == Slot.DINNER) nights[k.day()] = planner.proteinGroup(planner.catalog().meal(k.recipeId()));
        int same = 0;
        for (int d = 1; d < 7; d++) if (nights[d] != null && nights[d].equals(nights[d - 1])) same++;
        return same;
    }

    /** How much each recipe appeals this time. */
    private Map<String, Double> mood(long seed) {
        Rng r = new Rng(seed * 31 + 7); // its own dice, so changing MOOD doesn't change everything else
        Map<String, Double> out = new HashMap<>();
        for (Meal m : planner.catalog().meals()) out.put(m.id(), r.next() * MOOD);
        return out;
    }

    /** Money spent on food that doesn't get eaten this week, plus a penalty for orphan portions. */
    private static double wasteScore(Cost c) { return c.uneaten() + c.unusedPortions() * UNUSED_PORTION_PENALTY; }

    private boolean dinnerAllowed(Choices choices, int day, Meal m, Settings s) {
        int same = 0;
        for (int d = 0; d < 7; d++) {
            if (d == day || !s.slots().dinner()[d] || choices.dinner()[d] == null) continue;
            Meal o = planner.catalog().meal(choices.dinner()[d]);
            if (o.id().equals(m.id())) return false;
            if (planner.proteinGroup(o).equals(planner.proteinGroup(m))) same++;
        }
        return same < Planner.maxDinners(planner.proteinGroup(m));
    }

    private record Week(Choices choices, Cost cost) {}

    private record Move(Slot slot, int day) {}

    /** Improve a week one meal at a time until no single change helps. */
    private Week improve(Choices start, Settings s, Pricer pricer, Taste taste, Rng r) {
        Choices choices = start;
        Cost cost = pricer.price(choices);
        double score = objective(cost, s.budget(), taste);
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
                if (taste.pins().isPinned(choices.get(slot)[d])) continue;
                // staples change as a group, so only try the first day of each group
                if (slot != Slot.DINNER && indexOf(choices.get(slot), choices.get(slot)[d]) != d) continue;
                for (Meal m : r.shuffle(pools.get(slot))) {
                    if (m.id().equals(choices.get(slot)[d])) continue;
                    if (slot == Slot.DINNER && !dinnerAllowed(choices, d, m, s)) continue;
                    if (slot != Slot.DINNER && indexOf(choices.get(slot), m.id()) >= 0) continue;
                    Choices next = Edits.applySwap(choices, d, slot, m.id());
                    Cost c = pricer.price(next);
                    double sc = objective(c, s.budget(), taste);
                    if (sc < score - 0.01) {
                        choices = next;
                        cost = c;
                        score = sc;
                        improved = true;
                    }
                }
            }
            if (!improved) break;
        }
        return new Week(choices, cost);
    }

    private static int indexOf(String[] a, String v) {
        for (int i = 0; i < a.length; i++) if (v == null ? a[i] == null : v.equals(a[i])) return i;
        return -1;
    }

    private record Candidate(Choices choices, double score) {}

    /**
     * Make a week.
     *
     * @param favorites recipe ids to plan more often
     * @param recent    recipe ids from the last plans, to have something else this time
     * @param pinned    meals that have to be in it, even if that breaks the budget
     */
    public Generated generate(Settings s, Set<String> have, long seed, Set<String> favorites, Set<String> recent, List<Pin> pinned) {
        PinPlan pins = new PinPlan(pinned, s, planner.catalog());
        Choices week = search(s, planner.new Pricer(s, have), seed, new Taste(favorites, recent, mood(seed), pins)).choices();
        Plan plan = planner.derive(week, s, have);
        return new Generated(week, plan, pins.noticesFor(plan, s.budget()));
    }

    private Week search(Settings s, Pricer pricer, long seed, Taste taste) {
        PinPlan pins = taste.pins();
        Rng r = new Rng(seed);
        List<Candidate> cands = new ArrayList<>();
        for (int t = 0; t < SAMPLES; t++) {
            Choices choices = randomChoices(s, taste.favorites(), pins, r);
            cands.add(new Candidate(choices, objective(pricer.price(choices), s.budget(), taste)));
        }
        cands.sort(Comparator.comparingDouble(Candidate::score));
        // polish a mix of the best and some random ones so results don't all look alike
        List<Candidate> starts = new ArrayList<>();
        starts.add(cands.get(0));
        List<Candidate> others = r.shuffle(cands.subList(1, Math.min(30, cands.size())));
        starts.addAll(others.subList(0, Math.min(POLISH - 1, others.size())));
        List<Week> done = new ArrayList<>();
        for (Candidate c : starts) done.add(improve(c.choices(), s, pricer, taste, r));
        if (!pins.isEmpty()) {
            List<Week> complete = done.stream().filter(w -> pins.missingFrom(w.cost().cooked()).isEmpty()).toList();
            if (!complete.isEmpty()) done = complete;
        }
        List<Week> under = done.stream().filter(w -> w.cost().total() <= s.budget()).toList();
        if (!under.isEmpty()) return under.get((int) Math.floor(r.next() * under.size()));
        return done.stream().min(Comparator.comparingDouble(w -> w.cost().total())).orElseThrow();
    }

    static String[] copy(String[] a) { return Arrays.copyOf(a, a.length); }
}
