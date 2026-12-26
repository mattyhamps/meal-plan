# Meal Plan: project plan

Plan for Claude Code to work through, one task at a time. Each task gets its own branch and pull request.
Matthew reviews and merges every pull request. Tick the boxes as tasks are done.

Repo: https://github.com/mattyhamps/meal-plan

---

## How to work in this repo

**Layout**
```
app/          Expo (React Native + web) app: screens only, in TypeScript. Read app/AGENTS.md before touching it.
planner/      The planner in Java 21, compiled to JavaScript for the app by TeaVM, and its tests. No server.
data-source/  Recipe bank and ACME Havertown price list. The planner's data files are built from these.
.github/      checks.yml (tests on every push/PR) and pages.yml (publishes the app to GitHub Pages).
```

**Commands**
- Planner tests: `cd planner && ./mvnw test`
- Compile the planner for the app (needed before the app checks): `cd planner && ./mvnw -DskipTests package`
- Check the compiled planner: `node planner/src/test/js/check-planner.js`
- Rebuild the planner's data after changing `data-source/`: `cd planner && ./mvnw -q compile exec:java`
- App checks: `cd app && npx tsc --noEmit && npx expo lint`
- Run the app: `cd app && npx expo start --web`
- Add app packages with `npx expo install <pkg>`, never `npm install <pkg>`.

**Rules**
1. **The planner is Java.** All planning and data logic goes in `planner/`. Screens stay in TypeScript.
2. **One branch and one pull request per task.** Name branches `task/<number>-<short-name>`, e.g. `task/2.1-favorites-planner`.
   Never push to `main` and never merge. Matthew reviews and merges.
3. **Commits:** plain messages that say what changed and why. **Don't add "Co-Authored-By" or "Generated with Claude Code"
   lines** to commits or PR descriptions.
4. **PR description:** what changed, why, how it was tested, anything Matthew must do by hand, and `Closes #N` when it
   finishes an issue.
5. **The planner's saved results ("golden tests") are a safety net.** `PlannerMatchesGoldenTest` compares the planner
   with a few hundred saved weeks. A task that isn't meant to change plans must leave every golden test passing
   *without* updating them. Only run `./mvnw test -Dgolden.update=true` when a task deliberately changes behavior,
   and list in the PR which kinds of cases changed and why.
6. **Tunable numbers go in `planner/.../planner/Rules.java`**, with a comment saying what each one does.
7. **Before finishing a task:** planner tests, the compiled planner check, `npx tsc --noEmit` and `npx expo lint` all pass, and the README is
   updated if commands or setup changed.
8. **Stop and ask Matthew before:** adding a dependency not named in the task, changing what the app and planner
   send each other in a way saved plans can't handle, or anything that needs an account, money, a password, or a website's permission.
9. Keep the code readable for someone who knows Java well but is new to this codebase: short comments on *why*,
   not on what.

---

## Task 0: Run the planner in the app, with no server

The first plan was to host the Java server on Render. Matthew chose to set this repo up like scare-a-mouse instead:
the planner stays in Java, and TeaVM compiles it to JavaScript that runs inside the app, all on GitHub Pages.

- [x] **0.1 Compile the planner to JavaScript and use it in the app.**
  - `com.hampel.mealplan.web.BrowserPlanner` is what the app calls; `app/src/planner/index.ts` is the app's side.
  - `planner/src/test/js/check-planner.js` checks the JavaScript against the same golden files as the Java tests.
  - **Done when:** the app makes a plan with no server, and after merging, so does https://mattyhamps.github.io/meal-plan/.

- [x] **0.2 Remove the server.**
  - Removed Spring Boot, the REST API and `ApiTest`, `render.yaml` and the Dockerfile, and renamed `server/` to `planner/`.
  - Codespaces stays: it's a way to work on the code from any browser. It now just serves the built app.

---

## Phase 1: Data scripts to Java

Before this phase, `data-source/cost.py` and `data-source/export_app_data.py` turned `recipe-bank.json` and `prices_havertown.txt` into
`planner/src/main/resources/data/{meals,prices,blends,meta}.json`. Now that's Java too, so everything but the screens is.

- [x] **1.1 Port the data build to Java.**
  - New package `com.hampel.mealplan.databuild` in `planner/`:
    - `PriceList`: reads `prices_havertown.txt` (`key|size|unit|price|product`; "NOT FOUND" lines mean not sold).
    - `CostModel`: the unit conversions and rules from `cost.py`: matching ingredient names to price keys, volume
      conversions, oz per cup, spice oz per tsp, each-per mappings, homemade blend costs, and "amount needed in package
      units" (`need_in_pkg_units`) and ingredient cost.
    - `DataBuilder`: everything `export_app_data.py` does: aisles, which keys are pantry items, picking each meal's
      anchor protein, the "easy" flag, keeping only planner meals (`plannerRole == "meal"`), keeping only the blends those
      meals use, and writing the four JSON files.
  - Run it from `planner/` with `./mvnw -q compile exec:java`. It reads from `../data-source/` and writes to
    `src/main/resources/data/`.
  - **Test:** `DataBuilderTest` builds the data in memory and checks it equals the committed JSON files field by field,
    allowing tiny floating-point differences. The Python output is the reference, so it must match before Python is removed.
  - **Done when:** the builder reproduces the current data files exactly, and all existing tests still pass unchanged.

- [x] **1.2 Remove the Python and update docs.**
  - Delete `cost.py` and `export_app_data.py`. Keep the recipe bank and prices in `data-source/`.
  - Update the README's "Recipe and price data" section and any mention of the Python scripts.
  - Add `.gitattributes` with `app/** linguist-vendored` so GitHub labels the repo by its Java planner. After Matthew
    merges, check `https://api.github.com/repos/mattyhamps/meal-plan/languages` and mention the result.
  - **Done when:** no `.py` files remain and the README explains how to rebuild data with the Java command.

---

## Phase 2: Favorites and "I'm in the mood for…" (issues #3, #4)

Both change how weeks are picked. **With no favorites and no pins, plans must come out exactly as before**: the golden
tests pass without updating them. That means the new code paths make no extra random draws unless favorites or pins exist.

- [x] **2.1 Planner: favorites** (#3)
  - `BrowserPlanner.generate` takes an optional `favorites: string[]` (recipe ids). Missing or empty means "as before".
  - In `Generator.randomChoices`, favorites are more likely to be picked (`Rules.FAVORITE_WEIGHT`, 3×). In
    `Generator.objective`, give favorites a small bonus (`Rules.FAVORITE_BONUS`, in dollars per favorite planned) so they
    win close calls but never beat the budget.
  - Swap suggestions (`BrowserPlanner.swaps`) take optional `favorites` too and list favorites first among options that fit.
  - **Tests:** across 50 seeds, a favorited dinner shows up clearly more often than without favoriting; plans still respect
    the budget and the max-two-same-protein rule; golden tests unchanged.

- [x] **2.2 Planner: pins** (#4)
  - `generate` takes optional `pins: [{ "recipeId": "...", "day": 0-6 or null }]`.
  - Pinned meals are placed first: on their day if given, otherwise on the best free day for that slot. A pinned breakfast
    or lunch becomes that week's staple for the slot. `Generator.improve` never changes a pinned slot.
  - If a pinned day has that meal turned off, place it on the nearest day that's on, and say so.
  - If pins push the week over budget, keep them and return an explanation, e.g. `"notices": ["$4.20 over budget because of
    the pinned Ribeye"]`. Add `notices: string[]` to the generate response; it's empty when there's nothing to say.
  - **Tests:** pins always appear, on their day when given; leftovers, cook-ahead and freezer notes still work around them;
    the over-budget notice appears; golden tests unchanged.

- [x] **2.3 App: hearts and pins**
  - Saved on the device with the other settings (`app/src/state.ts`): `favorites: string[]`, `pins`.
  - Recipe screen: a heart to favorite, and "Include in next plan" with an optional day.
  - Swap sheet: a small heart on each option, with favorites marked.
  - Week screen: a "Pinned for next plan" list with a remove button for each.
  - A searchable list of every meal, since recipes otherwise only open from the current week.
  - Send favorites and pins with every generate call; send favorites with swap calls. After a successful new plan,
    clear the pins and show any `notices` in the plan's banner area.
  - **Done when:** type check and lint pass, and the flow works in the browser: favorite, pin,
    make a plan, see the pin on its day and the notice when over budget.

---

## Phase 3: Refresh ACME prices (issue #6)

Prices in `data-source/prices_havertown.txt` were checked on 2026-11-19. The goal is one command that re-checks them and
produces a reviewable change.

- [x] **3.1 Investigate and propose (no code merged yet).**
  - First read acmemarkets.com's terms of use and robots.txt. If automated price checks aren't allowed, **stop and tell
    Matthew**, and propose the manual fallback below instead.
  - Find out how a product's current price for store 773 (Havertown) can be read: page structure, whether the store is
    chosen by a cookie or URL parameter, and whether pages need JavaScript to render. The first version of this data was
    collected by reading the search results grid in a real browser.
  - Write the proposal as a comment on issue #6: the approach, the Java libraries it would need (e.g. Playwright for Java,
    if pages need a browser), how fast it would go (slowly; a few seconds between requests), and what can break.
    **Wait for Matthew's OK before 3.2.**
  - **Result:** ACME's terms rule out automated price checks. The options are in a comment on issue #6.

- [ ] **3.2 Build the price refresh tool** (waiting for Matthew to pick an option on issue #6; the steps below assumed
  automation was allowed)
  - `com.hampel.mealplan.databuild.PriceRefresh`, run by hand with one command. It re-checks each product, updates
    `prices_havertown.txt`, sets the new "prices as of" date, and runs the data builder from task 1.1.
  - Write a report (`data-source/price-report.md`): price changes with the biggest moves first, products not found, and
    products whose size changed. **Don't guess** a replacement for a missing or resized product; list it for Matthew.
  - Never run it automatically on a schedule. The PR shows the price changes for review.
  - **Manual fallback** if automation isn't allowed or doesn't work: the tool prints a checklist of products to look up,
    and reads back a simple CSV Matthew fills in.

- [x] **3.3 Show price freshness in the app.**
  - The Week screen already shows "checked <date>". If prices are more than 45 days old, also show a gentle note on the
    Groceries screen that totals may be off.

---

## Phase 4: App Store prep (issue #7)

Needs Matthew for the paid and signed-in parts: an Apple Developer account ($99/year) and an Expo account (free).
Claude Code prepares everything else and writes down the manual steps.

- [ ] **4.1 Move screens to Expo Router.**
  - `app/AGENTS.md` asks for Expo Router. Move the Plan, Groceries and Week tabs and the Recipe screen to routes in
    `app/src/app/`, keeping the same look and behavior (including the GitHub Pages build at `/meal-plan`).
  - Check the Expo SDK version in `app/package.json` and follow the matching docs, as AGENTS.md says.
  - **Done when:** every flow works as before on web, and the Pages build still works.

- [ ] **4.2 App identity and builds.**
  - In `app.json`: display name (check it's free on the App Store; "Meal Plan" probably isn't, so propose 2–3 names),
    bundle ID `com.hampel.mealplan`, version and build number.
  - Icon and splash screen: placeholders are fine. Note in the PR that Matthew should supply final art.
  - `eas.json` with `development`, `preview` (TestFlight) and `production` profiles. Try a real
    native build: the compiled planner has only been run on the web so far.
  - **Still to do:** the name and icon (Matthew), and a real build, which needs his accounts. The bundle ID and `eas.json` are in.
    There's one build profile, `production`: TestFlight only takes store builds, so `preview` would be a copy of it.
  - Privacy answers for App Store Connect: the app stores settings and plans on the device and sends nothing anywhere. Write these up for Matthew to enter.

- [x] **4.3 Release checklist** (a document, no code)
  - `docs/app-store.md`: step by step for Matthew: enroll in the Apple Developer Program, `npx eas-cli@latest login`,
    `eas build -p ios --profile preview`, TestFlight for friends, then `eas submit`.
  - The app needs no server, so there's nothing to host or keep awake for App Review.

---

## Order

1. Task 0 first.
2. Phase 1 (1.1 → 1.2).
3. Phase 2 (2.1 → 2.2 → 2.3).
4. Phase 3 needs Phase 1, since the refresh tool feeds the Java data builder.
5. Phase 4 last.

Each task is one PR. Don't start the next task in the same phase until Matthew has merged the previous one, unless he says otherwise.
