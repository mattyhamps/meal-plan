package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.hampel.mealplan.data.Json;
import com.hampel.mealplan.web.BrowserPlanner;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Prices someone corrected in the app, through the same functions the app calls. */
class CorrectedPricesTest {
    private static final String ON = "[true,true,true,true,true,true,true]";
    private static final String OFF = "[false,false,false,false,false,false,false]";
    private static final String SETTINGS = "\"settings\":{\"people\":2,\"budget\":115,\"easy\":false,\"slots\":{\"breakfast\":"
            + OFF + ",\"lunch\":" + OFF + ",\"dinner\":" + ON + "}},\"have\":[]";
    /** Ground pork stir-fry on Monday, nothing else. */
    private static final String WEEK = SETTINGS + ",\"choices\":{\"breakfast\":[null,null,null,null,null,null,null],"
            + "\"lunch\":[null,null,null,null,null,null,null],"
            + "\"dinner\":[\"sweet-chili-pork-cabbage-stir-fry\",null,null,null,null,null,null]}";

    @BeforeAll
    static void load() throws IOException { TestData.loadPlanner(); }

    private static Map<?, ?> json(String s) { return (Map<?, ?>) Json.parse(s); }

    private static Map<?, ?> pork(Map<?, ?> plan) {
        return (Map<?, ?>) ((List<?>) plan.get("groceries")).stream()
                .filter(g -> ((Map<?, ?>) g).get("key").equals("ground pork")).findFirst().orElseThrow();
    }

    @Test
    void aCorrectionChangesThatItemAndTheTotalByTheSameAmount() {
        Map<?, ?> before = json(BrowserPlanner.derive("{" + WEEK + "}"));
        double was = (Double) pork(before).get("price"), packs = (Double) pork(before).get("packages");
        Map<?, ?> after = json(BrowserPlanner.derive("{" + WEEK + ",\"prices\":{\"ground pork\":" + (was + 2) + "}}"));
        assertEquals(was + 2, pork(after).get("price"));
        assertEquals((Double) before.get("total") + 2 * packs, (Double) after.get("total"), 0.001);
        // and it isn't remembered: the app sends its corrections every time
        assertEquals(before, json(BrowserPlanner.derive("{" + WEEK + "}")));
    }

    @Test
    void uselessCorrectionsAreIgnored() {
        Map<?, ?> before = json(BrowserPlanner.derive("{" + WEEK + "}"));
        assertEquals(before, json(BrowserPlanner.derive("{" + WEEK + ",\"prices\":{\"unicorn\":5,\"ground pork\":0}}")));
    }

    @Test
    void newPlansAndSwapsUseThemToo() {
        // make every protein but tofu very expensive, and plans should notice
        Map<String, Object> prices = new LinkedHashMap<>();
        for (String k : List.of("ground beef", "ground pork", "ground turkey", "chicken breast", "chicken thighs boneless")) prices.put(k, 60.0);
        String extra = ",\"prices\":" + Json.write(prices) + "}";
        String generate = "{" + SETTINGS + ",\"seed\":5";
        assertNotEquals(json(BrowserPlanner.generate(generate + "}")).get("choices"), json(BrowserPlanner.generate(generate + extra)).get("choices"));
        String swaps = "{" + WEEK + ",\"day\":1,\"slot\":\"dinner\",\"seed\":5";
        assertNotEquals(Json.parse(BrowserPlanner.swaps(swaps + "}")), Json.parse(BrowserPlanner.swaps(swaps + extra)));
    }
}
