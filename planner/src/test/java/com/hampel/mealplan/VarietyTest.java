package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.PlanTypes.Cooked;
import com.hampel.mealplan.model.PlanTypes.Generated;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.planner.Generator;
import com.hampel.mealplan.planner.Planner;
import com.hampel.mealplan.planner.Rules;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A new plan should be new, and a week shouldn't be the same thing every night. */
class VarietyTest {
    private static final int WEEKS = 40;

    private final Planner planner = new Planner(TestData.catalog());
    private final Generator generator = new Generator(planner);

    VarietyTest() throws IOException {}

    private boolean usesChicken(String recipeId) {
        Meal m = planner.catalog().meal(recipeId);
        return m.ingredients().stream().anyMatch(i -> i.key() != null
                && (Rules.CHICKEN_GROUP.contains(i.key()) || i.key().equals(Rules.COOKED_CHICKEN)));
    }

    @Test
    void anyCutOfChickenCountsAsChicken() {
        for (int people = 1; people <= 4; people++) {
            Settings s = TestData.settings(people, 60.0 + people * 32);
            for (int seed = 1; seed <= WEEKS; seed++) {
                String[] dinner = generator.generate(s, Set.of(), seed, Set.of(), Set.of(), List.of()).choices().dinner();
                long nights = Arrays.stream(dinner).filter(id -> id != null && usesChicken(id)).count();
                assertTrue(nights <= Rules.MAX_CHICKEN, nights + " chicken nights for " + people + " people with seed " + seed);
            }
        }
    }

    @Test
    void theNextPlanIsMostlyDifferent() {
        Settings s = TestData.settings(2, 125);
        Set<String> last = Set.of(), ever = new HashSet<>();
        int repeats = 0;
        for (int seed = 1; seed <= WEEKS; seed++) {
            Generated g = generator.generate(s, Set.of(), seed, Set.of(), last, List.of());
            assertTrue(g.plan().total() <= s.budget(), "over budget with seed " + seed);
            Set<String> dinners = new HashSet<>();
            for (Cooked c : g.plan().cooked()) if (c.slot() == Slot.DINNER) dinners.add(c.recipeId());
            for (String id : dinners) if (last.contains(id)) repeats++;
            ever.addAll(dinners);
            last = dinners;
        }
        assertTrue(repeats <= 2 * WEEKS, "repeats " + repeats + " dinners over " + WEEKS + " plans");
        assertTrue(ever.size() >= 28, "only ever plans " + ever.size() + " different dinners");
    }
}
