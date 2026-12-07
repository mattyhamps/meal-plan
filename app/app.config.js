// Adds settings to app.json that depend on where the app is built.
// EXPO_BASE_URL: the folder the web app lives in. GitHub Pages serves this repo at /meal-plan.
module.exports = ({ config }) => ({
  ...config,
  experiments: {
    ...config.experiments,
    ...(process.env.EXPO_BASE_URL ? { baseUrl: process.env.EXPO_BASE_URL } : {}),
  },
});
