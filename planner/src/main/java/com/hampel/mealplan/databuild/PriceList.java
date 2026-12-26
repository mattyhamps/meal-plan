package com.hampel.mealplan.databuild;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads prices_havertown.txt: `key|package size|unit|price|product`, where a price of NOT FOUND means the store doesn't sell it. */
final class PriceList {
    private PriceList() {}

    /** Products by price key, in the file's order. Things the store doesn't sell are left out. */
    static Map<String, Product> read(Path file) throws IOException {
        Map<String, Product> out = new LinkedHashMap<>();
        for (String line : Files.readAllLines(file)) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] f = line.split("\\|", -1);
            if (f.length != 5) throw new IllegalArgumentException("Expected key|size|unit|price|product but found: " + line);
            for (int i = 0; i < f.length; i++) f[i] = f[i].trim();
            if (f[3].equals("NOT FOUND")) continue;
            out.put(f[0], new Product(Double.parseDouble(f[1]), f[2], Double.parseDouble(f[3]), f[4]));
        }
        return out;
    }
}
