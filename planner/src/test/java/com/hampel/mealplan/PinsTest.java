package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.data.Json;
import com.hampel.mealplan.model.Pin;
import com.hampel.mealplan.model.PlanTypes.Generated;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.planner.Generator;
import com.hampel.mealplan.planner.Planner;
import com.hampel.mealplan.web.BrowserPlanner;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class PinsTest {
    private static final int MON = 0, WED = 2, THU = 3, FRI = 4, SAT = 5;
    private static final String RICE = "fried-rice", TACOS = "mexican-chicken-rice-bowls", CURRY = "thai-red-curry-with-chicken";

    private final Planner planner = new Planner(TestData.catalog());
    private final Generator generator = new Generator(planner);
    private final Settings week = TestData.settings(2, 115);

    PinsTest() throws IOException {}

    private Generated make(Settings s, int seed, Pin... pins) {
        return generator.generate(s, Set.of(), seed, Set.of(), Set.of(), List.of(pins));
    }

    private static Settings turnOff(Settings s, Slot slot, int... days) {
        boolean[] on = s.slots().get(slot).clone();
        for (int d : days) on[d] = false;
        return s.withSlots(s.slots().with(slot, on));
    }

    @Test
    void pinnedDinnersAreAlwaysThereAndOnTheirDay() {
        Set<Integer> daysUsed = new TreeSet<>();
        for (int seed = 1; seed <= 12; seed++) {
            Generated g = make(week, seed, new Pin(CURRY, WED), new Pin(RICE, null));
            List<String> dinners = Arrays.asList(g.choices().dinner());
            assertEquals(CURRY, dinners.get(WED));
            assertTrue(dinners.contains(RICE));
            assertEquals(7, Set.copyOf(dinners).size(), "all different, none missing");
            daysUsed.add(dinners.indexOf(RICE));
        }
        assertTrue(daysUsed.size() > 1, "any day means the planner chooses, but it always chose " + daysUsed);
    }

    @Test
    void aPinnedBreakfastOrLunchIsTheWholeWeeksStaple() {
        Generated g = make(week, 3, new Pin("pb-j", null), new Pin("scrambled-eggs-toast", null));
        for (int d = 0; d < 7; d++) {
            assertEquals("pb-j", g.choices().lunch()[d]);
            assertEquals("scrambled-eggs-toast", g.choices().breakfast()[d]);
        }
    }

    @Test
    void aPinOnANightOffMovesToTheNearestDayAndSaysSo() {
        Generated g = make(turnOff(week, Slot.DINNER, FRI), 5, new Pin(CURRY, FRI));
        assertNull(g.choices().dinner()[FRI]);
        assertEquals(CURRY, g.choices().dinner()[SAT]);
        assertTrue(g.notices().contains("Fri has no dinner planned, so Thai Red Curry with Chicken is on Sat."), g.notices().toString());
    }

    @Test
    void twoPinsOnOneDayDontPushOutAThird() {
        Generated g = make(week, 5, new Pin(CURRY, WED), new Pin(TACOS, WED), new Pin(RICE, THU));
        assertEquals(CURRY, g.choices().dinner()[WED]);
        assertEquals(RICE, g.choices().dinner()[THU]);
        assertEquals(TACOS, g.choices().dinner()[1]);
        assertEquals(1, g.notices().stream().filter(n -> n.startsWith("Wed already has a pinned dinner")).count());
    }

    @Test
    void pinsThatDontFitAreReported() {
        Settings oneDinner = turnOff(week, Slot.DINNER, 1, 2, 3, 4, 5, 6);
        Generated g = make(oneDinner, 5, new Pin(CURRY, null), new Pin(RICE, null));
        assertEquals(CURRY, g.choices().dinner()[MON]);
        assertTrue(g.notices().contains("There was no free dinner for Fried Rice this week."), g.notices().toString());
    }

    @Test
    void pinsStayEvenOverBudgetAndSayHowMuch() {
        Settings tight = TestData.settings(2, 60);
        Generated g = make(tight, 5, new Pin(CURRY, null));
        assertTrue(Arrays.asList(g.choices().dinner()).contains(CURRY));
        String over = String.format("$%.2f over budget with Thai Red Curry with Chicken pinned.", g.plan().total() - 60);
        assertEquals(List.of(over), g.notices());
    }

    /** Leftovers can fill a lunch, so a pinned lunch needs the planner to leave room for it. */
    @Test
    void leftoversDontCrowdOutAPinnedLunch() {
        Settings oneLunch = turnOff(week, Slot.LUNCH, 0, 1, 2, 3, 5, 6);
        for (int seed = 1; seed <= 12; seed++) {
            Generated g = make(oneLunch, seed, new Pin("pb-j", null));
            assertTrue(g.plan().days().get(FRI).lunch().staple() != null, "no PB&J with seed " + seed);
        }
    }

    @Test
    void notesStillWorkAroundPins() {
        Generated g = make(week, 5, new Pin(TACOS, MON), new Pin(RICE, WED));
        assertTrue(g.plan().cookAhead().stream().anyMatch(c -> c.forRecipe().equals(RICE) && c.forDay() == WED),
                "fried rice should use something cooked earlier");
        assertEquals(planner.derive(g.choices(), week, Set.of()), g.plan());
    }

    @Test
    void theAppsRequestCarriesPinsAndNotices() throws IOException {
        TestData.loadPlanner();
        String on = "[true,true,true,true,false,true,true]";
        String request = "{\"settings\":{\"people\":2,\"budget\":115,\"easy\":false,\"slots\":{\"breakfast\":" + on
                + ",\"lunch\":" + on + ",\"dinner\":" + on + "}},\"have\":[],\"seed\":5,\"favorites\":[\"" + RICE + "\"]";
        Map<?, ?> pinned = (Map<?, ?>) Json.parse(BrowserPlanner.generate(
                request + ",\"pins\":[{\"recipeId\":\"" + CURRY + "\",\"day\":4},{\"recipeId\":\"gone\",\"day\":null}]}"));
        assertEquals(CURRY, ((List<?>) ((Map<?, ?>) pinned.get("choices")).get("dinner")).get(SAT));
        assertEquals(1, ((List<?>) pinned.get("notices")).size());
        assertNull(((Map<?, ?>) Json.parse(BrowserPlanner.generate(request + "}"))).get("notices"));
    }
}
