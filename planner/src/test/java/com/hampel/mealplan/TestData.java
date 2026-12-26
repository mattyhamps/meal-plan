package com.hampel.mealplan;

import com.hampel.mealplan.data.Catalog;
import com.hampel.mealplan.model.Settings;
import com.hampel.mealplan.model.SlotFlags;
import com.hampel.mealplan.web.BrowserPlanner;
import com.hampel.mealplan.web.PlanJson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/** Shared by the tests: the app's real data, and comparing JSON. */
public final class TestData {
    public static final Path DATA = Path.of("src/main/resources/data");

    private TestData() {}

    /** Load the planner with the same recipes and prices the app ships with. */
    static void loadPlanner() throws IOException {
        BrowserPlanner.load(Files.readString(DATA.resolve("meals.json")), Files.readString(DATA.resolve("prices.json")));
    }

    /** The recipes and prices the app ships with, for tests that call the planner's classes directly. */
    public static Catalog catalog() throws IOException {
        return PlanJson.catalog(Files.readString(DATA.resolve("meals.json")), Files.readString(DATA.resolve("prices.json")));
    }

    /** Every meal of the week on. */
    public static Settings settings(int people, double budget) {
        return new Settings(people, budget, false, new SlotFlags(allWeek(), allWeek(), allWeek()));
    }

    private static boolean[] allWeek() { return new boolean[] {true, true, true, true, true, true, true}; }

    /** Where two parsed JSON values differ, or null. Numbers match within rounding; a missing field equals null. */
    public static String firstDifference(String path, Object want, Object got) {
        if (want instanceof Double a && got instanceof Double b) {
            return Math.abs(a - b) <= 1e-9 * Math.max(1, Math.abs(a)) ? null : path + ": expected " + a + " but got " + b;
        }
        if (want instanceof List<?> a && got instanceof List<?> b) {
            if (a.size() != b.size()) return path + ": expected " + a.size() + " items but got " + b.size();
            for (int i = 0; i < a.size(); i++) {
                String d = firstDifference(path + "[" + i + "]", a.get(i), b.get(i));
                if (d != null) return d;
            }
            return null;
        }
        if (want instanceof Map<?, ?> a && got instanceof Map<?, ?> b) {
            TreeSet<Object> keys = new TreeSet<>(a.keySet());
            keys.addAll(b.keySet());
            for (Object k : keys) {
                String d = firstDifference(path + "." + k, a.get(k), b.get(k));
                if (d != null) return d;
            }
            return null;
        }
        return Objects.equals(want, got) ? null : path + ": expected " + want + " but got " + got;
    }
}
