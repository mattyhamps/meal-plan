package com.hampel.mealplan;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.data.Json;
import com.hampel.mealplan.web.BrowserPlanner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Checks the planner against saved results ("golden files") in src/test/resources/golden.
 * They were first made by the original TypeScript planner, so the Java port could be shown to
 * behave the same. It goes through BrowserPlanner, so it tests exactly what the app calls.
 *
 * <p>After you change the planner on purpose, these tests show which weeks changed. If the new
 * results are what you want, save them as the new golden files with:
 * <pre>./mvnw test -Dgolden.update=true</pre>
 */
class PlannerMatchesGoldenTest {
    private static final boolean UPDATE = Boolean.getBoolean("golden.update");
    private static final Path GOLDEN = Path.of("src/test/resources/golden");

    @BeforeAll
    static void load() throws IOException { TestData.loadPlanner(); }

    @Test
    void derive() throws IOException { check("derive", BrowserPlanner::derive); }

    @Test
    void generate() throws IOException { check("generate", BrowserPlanner::generate); }

    @Test
    void swaps() throws IOException { check("swaps", BrowserPlanner::swaps); }

    @Test
    void applySwap() throws IOException { check("apply-swap", BrowserPlanner::swap); }

    @Test
    void moveDinner() throws IOException { check("move", BrowserPlanner::move); }

    @SuppressWarnings("unchecked")
    private void check(String name, UnaryOperator<String> run) throws IOException {
        Path file = GOLDEN.resolve(name + ".json");
        List<Object> cases = (List<Object>) Json.parse(Files.readString(file));
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < cases.size(); i++) {
            Map<String, Object> c = (Map<String, Object>) cases.get(i);
            // the case holds the request's fields plus "expected", which the planner ignores
            Object actual = Json.parse(run.apply(Json.write(c)));
            if (UPDATE) {
                c.put("expected", actual);
                continue;
            }
            String diff = TestData.firstDifference("", c.get("expected"), actual);
            if (diff != null) failures.add("case " + i + ": " + diff);
        }
        if (UPDATE) {
            Files.writeString(file, Json.write(cases));
            return;
        }
        assertTrue(failures.isEmpty(), failures.size() + " of " + cases.size() + " " + name + " cases differ, e.g.\n"
                + String.join("\n", failures.subList(0, Math.min(5, failures.size()))));
    }
}
