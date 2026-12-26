package com.hampel.mealplan.planner;

import static com.hampel.mealplan.planner.Rules.*;

import com.hampel.mealplan.data.Catalog;
import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.Ing;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.PlanTypes.CookAhead;
import com.hampel.mealplan.model.PlanTypes.Cooked;
import com.hampel.mealplan.model.PlanTypes.DayPlan;
import com.hampel.mealplan.model.PlanTypes.DinnerPlan;
import com.hampel.mealplan.model.PlanTypes.FreezeNote;
import com.hampel.mealplan.model.PlanTypes.GroceryItem;
import com.hampel.mealplan.model.PlanTypes.LeftoverUse;
import com.hampel.mealplan.model.PlanTypes.LunchPlan;
import com.hampel.mealplan.model.PlanTypes.Plan;
import com.hampel.mealplan.model.PlanTypes.Serving;
import com.hampel.mealplan.model.Price;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Turns a week of chosen recipes into a full plan: how much to cook, where leftovers go,
 * what to buy, and the cook-ahead and freezer notes. Pure logic, no web or storage code.
 */
public final class Planner {
    private static final String CHICKEN = "chicken";

    private final Catalog catalog;
    /** Recipes by id, with everything the planner asks about them looked up once. */
    private final Map<String, Recipe> recipes = new HashMap<>();

    public Planner(Catalog catalog) {
        this.catalog = catalog;
        for (Meal m : catalog.meals()) recipes.put(m.id(), new Recipe(m, catalog));
    }

    public Catalog catalog() { return catalog; }

    public static boolean isBasic(String key, Price p) {
        return BASIC_KEYS.contains(key) || (p != null && BASIC_AISLES.contains(p.aisle()));
    }

    /** How many servings to cook so the anchor protein uses whole packages. */
    public int dinnerServings(Meal meal, int people) { return dinnerServings(recipes.get(meal.id()), people); }

    /** Dinners with the same group count as the same main protein. */
    String proteinGroup(Meal meal) { return recipes.get(meal.id()).proteinGroup; }

    static int maxDinners(String proteinGroup) { return proteinGroup.equals(CHICKEN) ? MAX_CHICKEN : MAX_SAME_PROTEIN; }

    private static int dinnerServings(Recipe r, int people) {
        if (r.anchorPerServing == 0) return people;
        int packs = (int) Math.max(1, Math.ceil(people * r.anchorPerServing / r.anchorPack - PKG_TOLERANCE));
        int fits = (int) Math.floor(packs * r.anchorPack / r.anchorPerServing + 1e-6);
        return Math.max(people, Math.min(people + MAX_EXTRA, fits));
    }

    /** A recipe and the answers to questions that come up for every week the search tries. */
    private static final class Recipe {
        final Meal meal;
        final List<Line> lines = new ArrayList<>();
        /** Pack units of the anchor protein per serving, and its pack size; 0 if there's nothing to round to. */
        final double anchorPerServing, anchorPack;
        /** The raw chicken or the rice this recipe cooks, or null. */
        final String rawChicken, rice;
        final LeftoverProtein leftoverProtein;
        final boolean wantsCookedChicken, wantsDayOldRice;
        /** Pack units of rice it needs, or 0. */
        final double riceAmount;
        /** What it counts as when limiting repeats: its main protein, "chicken" for any cut, or its id if it has none. */
        final String proteinGroup;
        /** Its anchor works as leftover protein in another recipe. */
        final boolean sparesProtein;

        Recipe(Meal m, Catalog catalog) {
            meal = m;
            boolean cookedChicken = false;
            for (Ing i : m.allIngredients()) {
                lines.add(new Line(i, i.isBlend() || i.pkg() == null ? null : catalog.price(i.key())));
                if (COOKED_CHICKEN.equals(i.key()) && i.pkg() != null && i.pkg() > 0) cookedChicken = true;
            }
            Ing anchor = m.anchor() == null ? null : firstIn(m, List.of(m.anchor()));
            Price p = catalog.price(m.anchor());
            boolean rounds = anchor != null && anchor.pkg() != null && anchor.pkg() != 0 && p != null;
            anchorPerServing = rounds ? anchor.pkg() / m.servings() : 0;
            anchorPack = rounds ? p.size() : 0;
            Ing chickenIng = firstIn(m, RAW_CHICKEN), riceIng = firstIn(m, RICE);
            rawChicken = chickenIng == null ? null : chickenIng.key();
            rice = riceIng == null ? null : riceIng.key();
            riceAmount = riceIng == null || riceIng.pkg() == null ? 0 : riceIng.pkg();
            wantsCookedChicken = cookedChicken;
            boolean chicken = cookedChicken || rawChicken != null || m.proteinOrId().startsWith("chicken");
            proteinGroup = chicken ? CHICKEN : m.proteinOrId();
            wantsDayOldRice = DAY_OLD_RICE.contains(m.id());
            leftoverProtein = LEFTOVER_PROTEIN.get(m.id());
            sparesProtein = m.anchor() != null && PROTEIN_OK.contains(m.anchor()) && p != null;
        }

        private static Ing firstIn(Meal m, List<String> keys) {
            for (Ing i : m.ingredients()) if (i.key() != null && keys.contains(i.key())) return i;
            return null;
        }

        boolean usesEarlierMeals() { return wantsCookedChicken || leftoverProtein != null || wantsDayOldRice; }
    }

    /** One ingredient of a recipe. Price is null if there's nothing to buy for it. */
    private static final class Line {
        final String key;
        final Price price;
        final double pkg, blendCost;
        final boolean cookedChicken, rice;

        Line(Ing i, Price price) {
            this.key = i.key();
            this.price = price;
            this.pkg = i.pkg() == null ? 0 : i.pkg();
            this.blendCost = i.cost() == null ? 0 : i.cost();
            this.cookedChicken = COOKED_CHICKEN.equals(key);
            this.rice = key != null && RICE.contains(key);
        }
    }

    // ------------------------------------------------------------------ derive

    /** One use of an ingredient on a given meal, used for freezer notes. */
    record Use(int day, Slot slot, double amt) {}

    private static final class Need {
        double amt;
        final Set<String> usedBy = new LinkedHashSet<>();
    }

    private static int order(int day, Slot slot) { return day * 3 + slot.ordinal(); }

    /** Which meals get cooked, how much, and where the extra portions go. */
    private record Layout(Serving[] breakfasts, LunchPlan[] lunches, DinnerPlan[] dinners, List<Cooked> cooked, int unused) {}

    private Layout layout(Choices choices, Settings s) {
        int n = s.people();
        Serving[] breakfasts = new Serving[7];
        LunchPlan[] lunches = new LunchPlan[7];
        DinnerPlan[] dinners = new DinnerPlan[7];
        List<Cooked> cooked = new ArrayList<>();
        int unused = 0;
        int[] lunchNeed = new int[7];
        List<List<LeftoverUse>> lunchLeft = new ArrayList<>();
        for (int d = 0; d < 7; d++) {
            lunchNeed[d] = s.slots().lunch()[d] ? n : 0;
            lunchLeft.add(new ArrayList<>());
        }

        // dinners first, so their extra portions can fill lunches later in the week
        for (int d = 0; d < 7; d++) {
            Recipe r = s.slots().dinner()[d] && choices.dinner()[d] != null ? recipes.get(choices.dinner()[d]) : null;
            if (r == null) continue;
            Meal m = r.meal;
            int servings = dinnerServings(r, n);
            int extra = servings - n;
            List<Integer> extraTo = new ArrayList<>();
            for (int d2 = d + 1; d2 <= Math.min(6, d + LEFTOVER_DAYS) && extra > 0; d2++) {
                int take = Math.min(extra, lunchNeed[d2]);
                if (take > 0) {
                    lunchNeed[d2] -= take;
                    extra -= take;
                    lunchLeft.get(d2).add(new LeftoverUse(d, m.id(), take));
                    extraTo.add(d2);
                }
            }
            dinners[d] = new DinnerPlan(m.id(), servings, servings - n, extraTo, extra);
            unused += extra;
            cooked.add(new Cooked(d, Slot.DINNER, m.id(), servings));
        }
        for (int d = 0; d < 7; d++) {
            String b = s.slots().breakfast()[d] ? choices.breakfast()[d] : null;
            if (b != null && catalog.meal(b) != null) {
                breakfasts[d] = new Serving(b, n);
                cooked.add(new Cooked(d, Slot.BREAKFAST, b, n));
            }
            if (s.slots().lunch()[d]) {
                String l = choices.lunch()[d];
                Serving staple = null;
                if (lunchNeed[d] > 0 && l != null && catalog.meal(l) != null) {
                    staple = new Serving(l, lunchNeed[d]);
                    cooked.add(new Cooked(d, Slot.LUNCH, l, lunchNeed[d]));
                }
                lunches[d] = new LunchPlan(lunchLeft.get(d), staple);
            }
        }

        return new Layout(breakfasts, lunches, dinners, cooked, unused);
    }

    /** Told about every ingredient a week uses. */
    interface Tally {
        void add(String key, Price p, double amt, String who, int day, Slot slot);
    }

    /** Go through everything the week's meals use. Returns what the homemade blends cost. */
    private double tally(List<Cooked> cooked, List<CookAhead> cookAhead, Tally to) {
        double blends = 0;
        for (Cooked c : cooked) {
            Recipe r = recipes.get(c.recipeId());
            double f = (double) c.servings() / r.meal.servings();
            boolean chickenAhead = false, riceAhead = false;
            for (CookAhead a : cookAhead) {
                if (a.forDay() != c.day() || a.forSlot() != c.slot()) continue;
                if (a.kind().equals("chicken")) chickenAhead = true;
                if (a.kind().equals("rice")) riceAhead = true;
            }
            for (Line i : r.lines) {
                blends += i.blendCost * f;
                if (i.price == null) continue;
                // these come from an earlier meal instead
                if (i.cookedChicken && chickenAhead || i.rice && riceAhead) continue;
                to.add(i.key, i.price, i.pkg * f, r.meal.name(), c.day(), c.slot());
            }
        }
        // extras are bought and cooked with the earlier meal
        for (CookAhead a : cookAhead) {
            Price p = catalog.price(a.rawKey());
            if (p == null) continue;
            double amt = "lb".equals(p.unit()) ? a.rawOz() / 16 : a.rawOz();
            to.add(a.rawKey(), p, amt, catalog.meal(a.forRecipe()).name(), a.day(), a.slot());
        }
        return blends;
    }

    /** Whole packages that cover an amount. */
    private static int packages(double amt, Price p) {
        return (int) Math.max(1, Math.ceil(amt / p.size() - PKG_TOLERANCE));
    }

    /** Whether an item counts toward the total: basics only if marked as needed, the rest unless you have it. */
    private static boolean counts(String key, boolean basic, Set<String> have) {
        return basic ? have.contains("!" + key) : !have.contains(key);
    }

    /**
     * Build the plan for a week.
     *
     * @param have price keys you already have; "!key" marks a pantry basic you need to buy
     */
    public Plan derive(Choices choices, Settings s, Set<String> have) {
        Layout week = layout(choices, s);
        // groceries: add up every ingredient, then round to whole packages
        Map<String, Need> need = new LinkedHashMap<>();
        Map<String, List<Use>> uses = new LinkedHashMap<>();
        double[] usedValue = {0};
        List<CookAhead> cookAhead = planCookAhead(week.cooked());
        double blends = tally(week.cooked(), cookAhead, (key, p, amt, who, day, slot) -> {
            Need e = need.computeIfAbsent(key, k -> new Need());
            e.amt += amt;
            e.usedBy.add(who);
            uses.computeIfAbsent(key, k -> new ArrayList<>()).add(new Use(day, slot, amt));
            usedValue[0] += amt * p.price() / p.size();
        });
        Map<String, String> subs = mergeChicken(need, uses);

        List<GroceryItem> groceries = new ArrayList<>();
        double total = 0;
        for (Map.Entry<String, Need> en : need.entrySet()) {
            String key = en.getKey();
            Need e = en.getValue();
            if (e.amt <= 0) continue;
            Price p = catalog.price(key);
            int packages = packages(e.amt, p);
            boolean basic = isBasic(key, p);
            double cost = packages * p.price();
            if (counts(key, basic, have)) total += cost;
            groceries.add(new GroceryItem(key, p.name(), p.aisle(), basic, e.amt, p.unit(), packages, p.size(),
                    p.price(), cost, List.copyOf(e.usedBy)));
        }
        groceries.sort(Comparator.comparing(GroceryItem::aisle, TextOrder.INSTANCE)
                .thenComparing(GroceryItem::name, TextOrder.INSTANCE));

        List<FreezeNote> freezeNotes = new ArrayList<>();
        for (GroceryItem g : groceries) freezeNotes.addAll(freezePlan(g, uses.getOrDefault(g.key(), List.of())));

        List<DayPlan> days = new ArrayList<>();
        for (int d = 0; d < 7; d++) days.add(new DayPlan(week.breakfasts()[d], week.lunches()[d], week.dinners()[d]));
        return new Plan(days, week.cooked(), groceries, freezeNotes, cookAhead, subs, round2(total), round2(usedValue[0] + blends), week.unused());
    }

    // ------------------------------------------------------------------ comparing weeks

    /**
     * What the search needs to know about a week.
     *
     * @param total  same as Plan.total
     * @param uneaten dollars of food bought (not counting basics) that the week's meals don't use
     */
    record Cost(double total, double uneaten, int unusedPortions, List<Cooked> cooked) {}

    /**
     * Prices week after week for the same settings. Same rules as `derive`, without building the grocery list and
     * notes, because the search looks at thousands of weeks and shows one.
     */
    final class Pricer {
        private final Settings s;
        /** Everything the store sells, in the order the grocery list shows it. */
        private final List<Item> items = new ArrayList<>();
        private final Map<String, Item> byKey = new HashMap<>();
        private final List<Item> chicken = new ArrayList<>();

        Pricer(Settings s, Set<String> have) {
            this.s = s;
            catalog.prices().forEach((key, p) -> items.add(new Item(key, p, have)));
            items.sort(Comparator.comparing((Item i) -> i.price.aisle(), TextOrder.INSTANCE)
                    .thenComparing(i -> i.price.name(), TextOrder.INSTANCE));
            for (Item i : items) byKey.put(i.key, i);
            for (String k : CHICKEN_GROUP) if (byKey.containsKey(k)) chicken.add(byKey.get(k));
        }

        Cost price(Choices choices) {
            Layout week = layout(choices, s);
            for (Item i : items) i.amt = 0;
            tally(week.cooked(), planCookAhead(week.cooked()), (key, p, amt, who, day, slot) -> byKey.get(key).amt += amt);
            mergeChicken();
            double total = 0, bought = 0, used = 0;
            for (Item i : items) {
                if (i.amt <= 0) continue;
                double cost = packages(i.amt, i.price) * i.price.price();
                if (i.counts) total += cost;
                if (i.basic) continue;
                bought += cost;
                used += i.amt * i.price.price() / i.price.size();
            }
            return new Cost(round2(total), bought - used, week.unused(), week.cooked());
        }

        private void mergeChicken() {
            double lb = 0;
            for (Item i : chicken) lb += i.amt * lbPerUnit(i.key);
            if (lb == 0) return;
            Item buy = byKey.get(chickenToBuy(lb));
            double merged = 0;
            for (Item i : chicken) {
                merged += i.amt * (lbPerUnit(i.key) / lbPerUnit(buy.key));
                i.amt = 0;
            }
            buy.amt = merged;
        }
    }

    private static final class Item {
        final String key;
        final Price price;
        final boolean basic, counts;
        double amt;

        Item(String key, Price price, Set<String> have) {
            this.key = key;
            this.price = price;
            this.basic = isBasic(key, price);
            this.counts = Planner.counts(key, basic, have);
        }
    }

    static double round2(double x) { return Math.round(x * 100) / 100.0; }

    // ------------------------------------------------------------------ one kind of chicken

    /** Buy one kind of chicken for the whole week, whichever pack covers it for less. */
    private Map<String, String> mergeChicken(Map<String, Need> need, Map<String, List<Use>> uses) {
        List<String> present = CHICKEN_GROUP.stream().filter(need::containsKey).toList();
        Map<String, String> subs = new LinkedHashMap<>();
        if (present.isEmpty()) return subs;
        double totalLb = 0;
        for (String k : present) totalLb += need.get(k).amt * lbPerUnit(k);
        String buy = chickenToBuy(totalLb);
        Need merged = new Need();
        List<Use> mergedUses = new ArrayList<>();
        for (String k : present) {
            Need e = need.get(k);
            double f = lbPerUnit(k) / lbPerUnit(buy);
            merged.amt += e.amt * f;
            merged.usedBy.addAll(e.usedBy);
            for (Use u : uses.getOrDefault(k, List.of())) mergedUses.add(new Use(u.day(), u.slot(), u.amt() * f));
            need.remove(k);
            uses.remove(k);
            if (!k.equals(buy)) subs.put(k, buy);
        }
        need.put(buy, merged);
        uses.put(buy, mergedUses);
        return subs;
    }

    /** The pack that covers this much chicken for less. */
    private String chickenToBuy(double totalLb) {
        String best = null;
        for (String k : CHICKEN_BUY) {
            if (catalog.price(k) != null && (best == null || chickenCost(k, totalLb) < chickenCost(best, totalLb))) best = k;
        }
        return best;
    }

    private double lbPerUnit(String key) { return "lb".equals(catalog.price(key).unit()) ? 1 : 1.0 / 16; }

    private double chickenCost(String key, double totalLb) {
        Price p = catalog.price(key);
        return Math.max(1, Math.ceil(totalLb / (p.size() * lbPerUnit(key)) - PKG_TOLERANCE)) * p.price();
    }

    // ------------------------------------------------------------------ cook once, use twice

    /**
     * Meals that can use something cooked earlier: cooked chicken instead of a rotisserie chicken,
     * leftover protein (fried rice, ramen), and day-old rice. Each takes it from the nearest earlier meal.
     */
    private List<CookAhead> planCookAhead(List<Cooked> cooked) {
        List<CookAhead> out = new ArrayList<>();
        if (cooked.stream().noneMatch(c -> recipes.get(c.recipeId()).usesEarlierMeals())) return out;
        Cooked[] byTime = new Cooked[21]; // the week in eating order; null where nothing is cooked
        for (Cooked c : cooked) byTime[order(c.day(), c.slot())] = c;
        for (int at = 0; at < byTime.length; at++) {
            Cooked c = byTime[at];
            if (c == null) continue;
            Recipe r = recipes.get(c.recipeId());
            double f = (double) c.servings() / r.meal.servings();
            if (r.wantsCookedChicken) {
                double want = 0;
                for (Line i : r.lines) if (i.cookedChicken) want += i.pkg * f;
                Cooked src = lastBefore(byTime, at, (o, from) -> from.rawChicken != null);
                if (src == null) continue;
                double cookedOz = want * COOKED_OZ_PER_CHICKEN;
                out.add(cookAhead("chicken", src, c, recipes.get(src.recipeId()).rawChicken, cookedOz / RAW_TO_COOKED, cookedOz));
            } else if (r.leftoverProtein != null) {
                LeftoverProtein rule = r.leftoverProtein;
                Cooked src = lastBefore(byTime, at, (o, from) ->
                        o.slot() == Slot.DINNER && c.day() - o.day() <= rule.maxDays() && from.sparesProtein);
                if (src != null) {
                    String rawKey = catalog.meal(src.recipeId()).anchor();
                    double cookedOz = rule.oz() * f;
                    double ratio = rawKey.equals("tofu") ? 1 : RAW_TO_COOKED; // tofu barely shrinks
                    out.add(cookAhead("protein", src, c, rawKey, cookedOz / ratio, cookedOz));
                }
            }
            if (r.wantsDayOldRice && r.riceAmount != 0) {
                // an earlier day's meal that already cooks rice
                Cooked src = lastBefore(byTime, at, (o, from) -> o.day() < c.day() && from.rice != null);
                if (src != null) {
                    double dryOz = r.riceAmount * f; // rice prices are per oz of dry rice
                    out.add(cookAhead("rice", src, c, recipes.get(src.recipeId()).rice, dryOz, dryOz * 3));
                }
            }
        }
        return out;
    }

    private Cooked lastBefore(Cooked[] byTime, int at, BiPredicate<Cooked, Recipe> fits) {
        for (int i = at - 1; i >= 0; i--) {
            if (byTime[i] != null && fits.test(byTime[i], recipes.get(byTime[i].recipeId()))) return byTime[i];
        }
        return null;
    }

    private static CookAhead cookAhead(String kind, Cooked from, Cooked to, String rawKey, double rawOz, double cookedOz) {
        return new CookAhead(kind, from.day(), from.slot(), from.recipeId(), to.day(), to.slot(), to.recipeId(),
                rawKey, rawOz, cookedOz, to.day() - from.day() > COOKED_FRIDGE_DAYS);
    }

    // ------------------------------------------------------------------ freezer notes

    /**
     * Walk through the week's uses of one ingredient. Once opened it keeps for `days`. If the
     * next use is further out than that, freeze what's left; if nothing uses it later and a
     * meaningful amount is left, freeze the extra.
     */
    private static List<FreezeNote> freezePlan(GroceryItem g, List<Use> list) {
        Freezer.Info info = Freezer.info(g.key());
        List<FreezeNote> notes = new ArrayList<>();
        if (info == null || g.basic() || list.isEmpty()) return notes;
        List<Use> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingInt(u -> order(u.day(), u.slot())));
        // merge uses of the same meal (an ingredient can appear twice in one recipe)
        List<double[]> merged = new ArrayList<>(); // {day, slotOrdinal, amt}
        for (Use u : sorted) {
            double[] last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && last[0] == u.day() && last[1] == u.slot().ordinal()) last[2] += u.amt();
            else merged.add(new double[] {u.day(), u.slot().ordinal(), u.amt()});
        }
        double remaining = g.packages() * g.size();
        int opened = (int) merged.get(0)[0];
        for (int k = 0; k < merged.size(); k++) {
            double[] u = merged.get(k);
            remaining -= u[2];
            if (remaining <= 0) break;
            double[] next = k + 1 < merged.size() ? merged.get(k + 1) : null;
            if (next != null && next[0] - opened <= info.days()) continue;
            boolean worthIt = remaining >= g.size() * 0.15 && remaining * g.price() / g.size() >= 0.5;
            if (next == null && !worthIt) continue;
            if (next != null && remaining < g.size() * 0.03) continue;
            notes.add(new FreezeNote((int) u[0], Slot.values()[(int) u[1]], g.key(), remaining, g.unit(),
                    next != null ? (int) next[0] : null, info.how()));
            if (next != null) opened = (int) next[0]; // thawed for that meal, so the clock restarts
        }
        return notes;
    }
}
