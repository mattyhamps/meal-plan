package com.hampel.mealplan.databuild;

/** One line of the price list: a package of `size` `unit`s for `price` dollars. */
record Product(double size, String unit, double price, String name) {}
