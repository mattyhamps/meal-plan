package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.PlanTypes.FreezeNote;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.planner.Generator;
import com.hampel.mealplan.planner.Planner;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FreezeNotesTest {
    private static final int MON = 0, THU = 3, FRI = 4, SUN = 6;
    private final Planner planner = new Planner(TestData.catalog());
    private final Settings week = TestData.settings(2, 125);

    FreezeNotesTest() throws IOException {}

    /** The note about one ingredient when these dinners are on these days, or null. */
    private FreezeNote note(String key, Object... dayThenDinner) {
        String[] dinner = new String[7];
        for (int i = 0; i < dayThenDinner.length; i += 2) dinner[(int) dayThenDinner[i]] = (String) dayThenDinner[i + 1];
        List<FreezeNote> notes = planner.derive(Choices.empty().with(Slot.DINNER, dinner), week, Set.of()).freezeNotes();
        return notes.stream().filter(n -> n.key().equals(key)).findFirst().orElse(null);
    }

    @Test
    void groundMeatForLaterInTheWeekIsFrozenAfterShopping() {
        assertNull(note("ground beef", MON, "firecracker-meatballs"), "fresh on Monday");
        FreezeNote later = note("ground beef", FRI, "firecracker-meatballs");
        assertNull(later.day());
        assertEquals(List.of(FRI), later.neededOn());
        assertTrue(later.thaw());
    }

    @Test
    void steakKeepsLongerThanGroundMeat() {
        assertNull(note("steak", THU, "steak-with-mushroom-cream-sauce"));
        assertEquals(List.of(FRI), note("steak", FRI, "steak-with-mushroom-cream-sauce").neededOn());
    }

    @Test
    void onlyTheMeatForLaterIsFrozen() {
        FreezeNote n = note("ground beef", MON, "firecracker-meatballs", SUN, "ginger-soy-beef-bowls");
        assertEquals(1, n.amount(), 0.1); // a pack for each meal, so one of them
        assertEquals(List.of(SUN), n.neededOn());
    }

    @Test
    void nothingRawIsLeftInTheFridgeTooLongInAnyPlan() {
        Generator generator = new Generator(planner);
        for (int seed = 1; seed <= 60; seed++) {
            for (FreezeNote n : generator.generate(week, Set.of(), seed, Set.of(), Set.of(), List.of()).plan().freezeNotes()) {
                assertTrue(n.amount() > 0);
                if (n.day() == null) continue;
                assertNotNull(n.slot());
                // the old notes could say "freeze it Thursday, thaw it Thursday night"
                for (int day : n.neededOn()) assertTrue(day - n.day() > 1, n + " with seed " + seed);
                assertFalse(Set.of("ground beef", "ground pork", "ground turkey", "chicken breast", "steak").contains(n.key()));
            }
        }
    }
}
