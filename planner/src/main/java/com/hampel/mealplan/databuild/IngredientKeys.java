package com.hampel.mealplan.databuild;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Finds the price key for an ingredient by its name, using the rules in ingredient-keys.txt. */
final class IngredientKeys {
    private record Rule(Pattern pattern, String key) {}

    private final List<Rule> rules = new ArrayList<>();

    IngredientKeys(Path file) throws IOException {
        for (String line : Files.readAllLines(file)) {
            if (line.isBlank() || line.startsWith("#")) continue;
            int arrow = line.lastIndexOf(" => ");
            rules.add(new Rule(Pattern.compile(line.substring(0, arrow)), line.substring(arrow + 4).trim()));
        }
    }

    /** The key, or null if no rule matches. Notes in brackets are ignored: "salt (optional)" is salt. */
    String find(String ingredient) {
        String name = ingredient.toLowerCase().replaceAll("\\s*\\(.*?\\)", "").trim();
        for (Rule r : rules) if (r.pattern().matcher(name).find()) return r.key();
        return null;
    }
}
