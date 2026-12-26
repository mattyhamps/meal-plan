package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.Pin;
import com.hampel.mealplan.model.PlanTypes.SwapOption;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.planner.Generator;
import com.hampel.mealplan.planner.Planner;
import com.hampel.mealplan.planner.Swaps;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Recipes someone said never to plan. */
class RuledOutTest {
    private final Planner planner = new Planner(TestData.catalog());
    private final Settings week = TestData.settings(2, 125);

    RuledOutTest() throws IOException {}

    private static Set<String> planned(Choices c) {
        Set<String> out = new HashSet<>();
        for (Slot s : Slot.values()) out.addAll(Arrays.asList(c.get(s)));
        return out;
    }

    @Test
    void theyAreNeverChosenOrSuggested() {
        // the ones it likes best, so leaving them out means something
        Set<String> no = Set.of("teriyaki-tofu", "fried-rice", "scrambled-eggs-toast", "rice-bean-bowl");
        Generator generator = new Generator(planner, no);
        Swaps swaps = new Swaps(planner, generator);
        for (int seed = 1; seed <= 30; seed++) {
            Choices c = generator.generate(week, Set.of(), seed, Set.of(), Set.of(), List.of()).choices();
            for (String id : no) assertFalse(planned(c).contains(id), id + " with seed " + seed);
            for (Slot slot : Slot.values()) {
                for (SwapOption o : swaps.options(c, 0, slot, week, Set.of(), seed, 3, Set.of())) assertFalse(no.contains(o.recipeId()));
            }
        }
    }

    @Test
    void aPinWins() {
        Generator generator = new Generator(planner, Set.of("fried-rice"));
        assertTrue(planned(generator.generate(week, Set.of(), 1, Set.of(), Set.of(), List.of(new Pin("fried-rice", 2))).choices())
                .contains("fried-rice"));
    }

    @Test
    void rulingOutNearlyEverythingStillGivesAFullWeek() {
        Set<String> all = new HashSet<>();
        for (Meal m : planner.catalog().meals()) all.add(m.id());
        Choices c = new Generator(planner, all).generate(week, Set.of(), 1, Set.of(), Set.of(), List.of()).choices();
        assertFalse(planned(c).contains(null));
        assertEquals(7, new HashSet<>(Arrays.asList(c.dinner())).size());
    }
}
