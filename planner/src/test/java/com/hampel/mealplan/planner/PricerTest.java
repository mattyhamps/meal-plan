package com.hampel.mealplan.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.hampel.mealplan.TestData;
import com.hampel.mealplan.model.Choices;
import com.hampel.mealplan.model.Meal;
import com.hampel.mealplan.model.PlanTypes.GroceryItem;
import com.hampel.mealplan.model.PlanTypes.Plan;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.Slot;
import java.io.IOException;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The search compares weeks with Pricer, which has to agree with the full plan people end up seeing. */
class PricerTest {
    @Test
    void agreesWithTheFullPlan() throws IOException {
        Planner planner = new Planner(TestData.catalog());
        Random random = new Random(7);
        for (int people = 1; people <= 4; people++) {
            Settings s = TestData.settings(people, 115);
            Set<String> have = people % 2 == 0 ? Set.of() : Set.of("jasmine rice", "eggs", "chicken breast", "!soy sauce", "!honey");
            Planner.Pricer pricer = planner.new Pricer(s, have);
            for (int i = 0; i < 1500; i++) {
                Choices week = randomWeek(planner, random);
                Plan plan = planner.derive(week, s, have);
                Planner.Cost cost = pricer.price(week);
                String which = people + " people, week " + i;
                assertEquals(plan.total(), cost.total(), which);
                assertEquals(uneaten(plan), cost.uneaten(), 1e-9, which);
                assertEquals(plan.unusedPortions(), cost.unusedPortions(), which);
                assertEquals(plan.cooked(), cost.cooked(), which);
            }
        }
    }

    private static double uneaten(Plan p) {
        double out = 0;
        for (GroceryItem g : p.groceries()) if (!g.basic()) out += g.cost() - g.needed() * g.price() / g.size();
        return out;
    }

    /** Any recipe on any day, with some days left empty. */
    private static Choices randomWeek(Planner planner, Random random) {
        Choices week = Choices.empty();
        for (Slot slot : Slot.values()) {
            List<Meal> pool = planner.catalog().meals().stream().filter(m -> m.type().equals(slot.mealType()) && Generator.canPlan(m)).toList();
            String[] days = new String[7];
            for (int d = 0; d < 7; d++) if (random.nextInt(6) > 0) days[d] = pool.get(random.nextInt(pool.size())).id();
            week = week.with(slot, days);
        }
        return week;
    }
}
