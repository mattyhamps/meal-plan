package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.PlanTypes.Generated;
import com.hampel.mealplan.model.PlanTypes.SwapOption;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import com.hampel.mealplan.planner.Generator;
import com.hampel.mealplan.planner.Planner;
import com.hampel.mealplan.planner.Rules;
import com.hampel.mealplan.planner.Swaps;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FavoritesTest {
    private static final int SEEDS = 50;

    private final Planner planner = new Planner(TestData.catalog());
    private final Generator generator = new Generator(planner);
    private final Settings week = TestData.settings(2, 115);

    FavoritesTest() throws IOException {}

    /** In how many of 50 weeks these dinners turn up (counting each one), checking every week is still a good one. */
    private int timesPlanned(Set<String> dinners, Set<String> favorites) {
        int times = 0;
        for (int seed = 1; seed <= SEEDS; seed++) {
            Generated g = generator.generate(week, Set.of(), seed, favorites, Set.of(), List.of());
            assertTrue(g.plan().total() <= week.budget(), "over budget with seed " + seed);
            List<String> planned = Arrays.stream(g.choices().dinner()).filter(Objects::nonNull).toList();
            for (String id : planned) {
                String protein = planner.catalog().meal(id).proteinOrId();
                long same = planned.stream().filter(o -> planner.catalog().meal(o).proteinOrId().equals(protein)).count();
                assertTrue(same <= Rules.MAX_SAME_PROTEIN, "too much " + protein + " with seed " + seed);
                if (dinners.contains(id)) times++;
            }
        }
        return times;
    }

    @Test
    void favoritesShowUpMoreOften() {
        // every eighth dinner, so cheap and expensive ones are both in there
        List<Meal> pool = generator.pool(Slot.DINNER, week);
        Set<String> favorites = new HashSet<>();
        for (int i = 0; i < pool.size(); i += 8) favorites.add(pool.get(i).id());
        int without = timesPlanned(favorites, Set.of()), with = timesPlanned(favorites, favorites);
        assertTrue(with >= without * 1.5 && with >= without + 20, without + " times without favoriting, " + with + " with");
    }

    @Test
    void swapsOfferFavoritesFirst() {
        Settings week = TestData.settings(2, 130); // room for plenty of swaps to fit
        Choices choices = generator.generate(week, Set.of(), 7, Set.of(), Set.of(), List.of()).choices();
        Swaps swaps = new Swaps(planner, generator);
        // take favorites from what's offered anyway, so they're known to fit
        List<String> fit = new ArrayList<>();
        for (int seed = 1; seed <= 20; seed++) {
            for (SwapOption o : swaps.options(choices, 0, Slot.DINNER, week, Set.of(), seed, 3, Set.of())) {
                if (o.total() <= week.budget() && !fit.contains(o.recipeId())) fit.add(o.recipeId());
            }
        }
        Set<String> favorites = Set.copyOf(fit.subList(0, 4));
        for (int seed = 1; seed <= 20; seed++) {
            List<SwapOption> o = swaps.options(choices, 0, Slot.DINNER, week, Set.of(), seed, 3, favorites);
            assertEquals(3, o.size());
            assertTrue(favorites.contains(o.get(0).recipeId()) && favorites.contains(o.get(1).recipeId()));
            assertTrue(!favorites.contains(o.get(2).recipeId()), "always leave room for something else");
        }
    }
}
