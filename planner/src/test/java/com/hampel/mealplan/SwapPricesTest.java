package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.PlanTypes.SwapOption;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.planner.Edits;
import com.hampel.mealplan.planner.Generator;
import com.hampel.mealplan.planner.Planner;
import com.hampel.mealplan.planner.Swaps;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SwapPricesTest {
    /** The price on a suggestion has to be what the total really does when you tap it. */
    @Test
    void suggestionsShowTheTotalYouGet() throws IOException {
        Planner planner = new Planner(TestData.catalog());
        Generator generator = new Generator(planner);
        Swaps swaps = new Swaps(planner, generator);
        Settings week = TestData.settings(2, 115);
        for (int seed = 1; seed <= 5; seed++) {
            Choices choices = generator.generate(week, Set.of(), seed, Set.of(), Set.of(), List.of()).choices();
            for (Slot slot : Slot.values()) {
                for (SwapOption o : swaps.options(choices, 0, slot, week, Set.of(), seed, 3, Set.of())) {
                    Choices after = Edits.applySwap(choices, 0, slot, o.recipeId());
                    assertEquals(planner.derive(after, week, Set.of()).total(), o.total(), 0.001, slot + " " + o.recipeId());
                }
            }
        }
    }
}
