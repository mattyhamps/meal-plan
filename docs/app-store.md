# Getting Meal Plan onto iPhones

You don't need a Mac: Expo's servers build the app. TestFlight is the way to share it with friends, and the App Store
comes after that. Steps marked **you** need your accounts, passwords or money, so nobody else can do them.

## Decide first

- **A name.** App Store names have to be unique, and "Meal Plan" is very likely taken. The name under the icon can
  still be short. You only find out for sure when you create the app in App Store Connect.
- **Prices (before the public App Store, not before TestFlight).** The built-in prices were read from ACME's website,
  and its terms don't allow that kind of collection. Before a public release, replace them with prices you've noted
  yourself, or ask for permission. See issue #6.
- **An icon.** `app/assets/icon.png` is a placeholder. The real one should be 1024 x 1024 with no transparency.

## Set up once

1. **You:** join the [Apple Developer Program](https://developer.apple.com/programs/enroll/) as an individual. It's $99 a
   year and needs an Apple Account with two-factor authentication. Your legal name is shown as the seller.
2. **You:** make a free account at [expo.dev](https://expo.dev/signup).
3. On your laptop, from the `app` folder:

       npx eas-cli@latest login
       npx eas-cli@latest init

   `init` connects this project to your Expo account. We have an `app.config.js`, so it may print an ID and ask you to add
   it by hand. If so, add it to `app.json` inside `"expo"`, then commit it:

       "extra": { "eas": { "projectId": "the ID it printed" } }

## Send a version to TestFlight

1. Build the planner. Expo's servers use the copy on your laptop, so do this every time:

       cd planner
       ./mvnw package

2. Build the app and send it to Apple:

       cd ../app
       npx eas-cli@latest build --platform ios --profile production --auto-submit

   **You:** sign in to Apple when it asks, and let it create the certificates. The free Expo plan includes 15 iPhone
   builds (check [expo.dev/pricing](https://expo.dev/pricing) for the current limit).
3. Wait for Apple's email saying the build has been processed, usually within 10 minutes.
4. In [App Store Connect](https://appstoreconnect.apple.com), open the app, then **TestFlight**. Create an internal group
   and add yourself. Install the TestFlight app on your iPhone and accept the invitation.
5. For friends, create an external group, add the build and submit it for beta review. Once it's approved, share the
   public link. Apple reviews the first build of each version.

Builds stop working 90 days after you upload them, so send a new one before then.

## Check on a real iPhone

The app has only been run in browsers so far, so try all of this on the first TestFlight build:

- [ ] Set up, make a plan, and tap "New plan" a few times. Each should take a second or two at most.
- [ ] Swap a meal, move a dinner, pin a recipe, mark a favorite.
- [ ] Check off groceries, close the app completely, and reopen it. Everything should still be there.
- [ ] Turn on airplane mode. Everything should still work.
- [ ] Turn text size up in the iPhone's settings and look for cut-off text.

## Release on the App Store

In App Store Connect, **you** fill in:

- **Category:** Food & Drink.
- **Privacy:** "Data Not Collected". Settings and plans stay on the phone and the app sends nothing anywhere. Change
  this answer if that ever changes.
- **Privacy policy link:** Apple requires one even if you collect nothing. A short page in this repo's GitHub Pages site
  would do.
- **Support link:** the GitHub issues page works.
- **Screenshots:** take them on your iPhone from the TestFlight build. App Store Connect shows the sizes it accepts.
- **Notes for the reviewer:** "No account needed. Everything runs on the device. Prices are estimates for one store in
  Havertown, PA."

Then pick the build and submit it for review.

## Already done in this repo

- `app/app.json`: the bundle ID `com.hampel.mealplan`, iPhone only, and the encryption answer (the app has none of its own).
- `app/eas.json`: build settings. Expo raises the build number each time.
- `.easignore`: makes sure the compiled planner is uploaded.
