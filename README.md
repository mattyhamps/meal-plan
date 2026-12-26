# Meal Plan

Plans a week of meals on a budget, using ACME Havertown prices. The planner is written in Java and
compiled to JavaScript, so it runs inside the app: there's no server to host.

```
app/          Expo (React Native + web) app: screens, display formatting, saved settings
planner/      The Java 21 planner, and its tests
data-source/  recipe bank and store prices, which the planner's data is built from
```

## Use it online

**App:** https://mattyhamps.github.io/meal-plan/. Works on your phone, too; use Share › Add to Home Screen for an app icon.

It's all on GitHub Pages. Your settings and plan are saved in the browser you use it in.

### How it's published
- **App:** `.github/workflows/pages.yml` compiles the planner with [TeaVM](https://teavm.org), builds the web app and
  publishes both to GitHub Pages whenever `app/` or `planner/` changes on `main` (or run it by hand from the **Actions** tab).
- **Checks:** `.github/workflows/checks.yml` runs the planner tests and the app's type check, lint and web build on
  every push and pull request.

One-time setup: in the repo, **Settings › Pages › Build and deployment › Source: GitHub Actions**.

## Run it on GitHub (Codespaces)

[![Open in GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/mattyhamps/meal-plan)

1. Click the button above (or **Code › Codespaces › Create codespace on main** on the repo page).
2. Wait for setup. The first time takes a few minutes while it installs packages and builds the app.
3. The app opens in a new tab on port 8080. If it doesn't, open the **Ports** tab and click the globe next to "Meal Plan".

While the codespace is running:
- **After changing Java or app code:** run `bash scripts/build-web.sh` in the terminal, then reload the page.
- **On your phone:** open the same port 8080 address. You'll need to be signed in to GitHub there, or set the port to Public in the Ports tab (right-click › Port Visibility) to share it with someone else.
- The codespace stops after a while idle. Reopen it from **Code › Codespaces**; it starts serving the app again on its own.

## Run it on your computer

You need Java 21 and Node 20+.

1. Compile the planner for the app (first run downloads dependencies). Repeat this after changing Java code:
   ```
   cd planner
   ./mvnw -DskipTests package      # Windows: .\mvnw.cmd -DskipTests package
   ```
   This makes `app/src/planner/generated/`, which isn't committed.

2. Start the app:
   ```
   cd app
   npm ci
   npx expo start --web            # in a browser
   npx expo start                  # scan the QR code with Expo Go on your iPhone
   ```

## Where things are

**Planner (`planner/src/main/java/com/hampel/mealplan/`)**
- `planner/Rules.java`: the knobs. Leftover days, extra portions, budget weight, which recipes take leftover protein, and so on.
- `planner/Planner.java`: turns chosen recipes into a plan: servings, leftovers, groceries, cook-ahead and freezer notes.
- `planner/Generator.java`: picks a week that fits the budget and differs from the last ones (random weeks, then polishes the best few).
- `planner/PinPlan.java`: where pinned meals go, and what to say when they don't fit.
- `planner/Swaps.java`, `planner/Edits.java`: swap suggestions, swapping a recipe in, and moving dinners.
- `planner/Freezer.java`: what freezes well and how long things keep.
- `web/BrowserPlanner.java`: what the app can call. `web/PlanJson.java` turns the planner's records into JSON and back;
  add new fields there too.
- `src/main/resources/data/`: meals, prices and blends (built by `databuild/`).
- `databuild/DataBuilder.java`: builds those from `data-source/`. `CostModel.java` has the unit conversions, `Aisles.java` the aisles.

**App (`app/src/`)**
- `screens/`: Week setup, Plan, Groceries, Recipe.
- `pins.tsx`: hearts, pinned meals and the meal list.
- `state.ts`: saved settings and plan; calls the planner.
- `planner/index.ts`: the app's side of `BrowserPlanner.java`.
- `format.ts`: amounts and wording ("1½ tbsp", "about 2 breasts").

## Tests

```
cd planner && ./mvnw test
```
`PlannerMatchesGoldenTest` checks the planner against saved results for a few hundred sample weeks
(first made by the original TypeScript planner). When you change the planner on purpose, it lists the
weeks that changed. If the new results are what you want, save them:
```
./mvnw test -Dgolden.update=true
```

The app runs the planner as JavaScript, so check that build against the same saved results:
```
./mvnw -DskipTests package && node src/test/js/check-planner.js
```

App checks (compile the planner first): `cd app && npx tsc --noEmit && npx expo lint`.

## Recipe and price data

- `data-source/recipe-bank.json`: the full recipe bank (Notion recipes, HelloFresh cards rewritten in our own words, staples, spice blends).
  In steps, put amounts that depend on servings in braces: `Simmer rice with {3/4 cup} water`, `roll {10-12} meatballs`.
  The app scales those. Leave temperatures and times alone.
- `data-source/prices_havertown.txt`: ACME Havertown prices (`key|size|unit|price|product`), checked 2026-11-19.
  Prices you correct in the app stay on your device and don't change this file.
- `data-source/ingredient-keys.txt`: finds the price for an ingredient by its name, for recipes that don't give a `priceKey`.

After changing any of these, rebuild the planner's data. The tests fail if you forget:
```
cd planner && ./mvnw -q compile exec:java
```

What's next is tracked in [GitHub Issues](https://github.com/mattyhamps/meal-plan/issues).
