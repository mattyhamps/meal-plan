package com.hampel.mealplan.databuild;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hampel.mealplan.TestData;
import com.hampel.mealplan.data.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DataBuilderTest {
    private static final Path SOURCE = Path.of("../data-source");

    /** Fails if someone edits a recipe or a price and forgets to rebuild the data. */
    @Test
    void savedDataIsUpToDate() throws IOException {
        Map<String, Object> built = DataBuilder.build(SOURCE);
        assertEquals(Set.of("meals.json", "prices.json", "blends.json", "meta.json"), built.keySet());
        for (Map.Entry<String, Object> f : built.entrySet()) {
            Object saved = Json.parse(Files.readString(TestData.DATA.resolve(f.getKey())));
            assertNull(TestData.firstDifference(f.getKey(), saved, f.getValue()),
                    "The saved data is out of date. Rebuild it with: ./mvnw -q compile exec:java");
        }
    }

    /** The name rules only matter for new recipes, so check them against all the recipes that name their own key. */
    @Test
    void nameRulesAgreeWithTheRecipeBank() throws IOException {
        IngredientKeys keys = new IngredientKeys(SOURCE.resolve("ingredient-keys.txt"));
        Map<?, ?> bank = (Map<?, ?>) Json.parse(Files.readString(SOURCE.resolve("recipe-bank.json")));
        int checked = 0;
        for (Object r : (List<?>) bank.get("recipes")) {
            for (String part : List.of("ingredients", "pantry")) {
                for (Object i : (List<?>) ((Map<?, ?>) r).get(part)) {
                    String key = (String) ((Map<?, ?>) i).get("priceKey"), item = (String) ((Map<?, ?>) i).get("item");
                    if (key == null || key.startsWith("blend:")) continue;
                    assertEquals(key, keys.find(item), item);
                    checked++;
                }
            }
        }
        assertTrue(checked > 500, "only checked " + checked);
    }

    @Test
    void convertsRecipeAmountsToPackageUnits() {
        Product beef = new Product(1, "lb", 6.99, "ground beef"), butter = new Product(16, "oz", 3.99, "butter");
        assertEquals(0.625, CostModel.inPackageUnits("ground beef", beef, 10, "oz"), 1e-9);
        assertEquals(1, CostModel.inPackageUnits("butter", butter, 2, "tbsp"), 1e-9);
        assertNull(CostModel.inPackageUnits("butter", butter, 2, "each"));
    }
}
