<div align="center">
<img width="1200" height="475" alt="GHBanner" src="https://ai.google.dev/static/site-assets/images/share-ais-513315318.png" />
</div>

# Run and deploy your AI Studio app

This contains everything you need to run your app locally.

View your app in AI Studio: https://ai.studio/apps/501cb9a1-24ea-4353-b4cf-9903618b4486

## Run Locally

**Prerequisites:**  [Android Studio](https://developer.android.com/studio)


1. Open Android Studio
2. Select **Open** and choose the directory containing this project
3. Allow Android Studio to fix any incompatibilities as it imports the project.
4. Create a file named `.env` in the project directory and set `GEMINI_API_KEY` in that file to your Gemini API key (see `.env.example` for an example)
5. Remove this line from the app's `build.gradle.kts` file: `signingConfig = signingConfigs.getByName("debugConfig")`
6. Run the app on an emulator or physical device
7. If you have already published your app in AI Studio, please [request upload key reset](https://support.google.com/googleplay/android-developer/answer/9842756#zippy=%2Crequest-an-upload-key-reset) in Google Play Console.


## CinePulse Unified Movie API

The app now uses CinePulse for the primary home feed, movie/series/anime search, catalog loading, title details and stream resolution. The Retrofit client also defines the remaining supplied API endpoints (reels, categories, suggestions, 24-hour updates, captions, related titles, comments, staff, trending, ranking, hot search, filters, platform, upcoming, sports, bottom tabs, app info and status).

### Configure the API key

1. Copy `.env.example` to `.env` in the project root.
2. Set `CINEPULSE_API_KEY` to a valid, active key issued by the API provider.
3. Keep `.env` private; do not commit it or share APKs containing a long-lived production key.

The API key is read through the Secrets Gradle Plugin and sent in the `x-api-key` request header. A trial key is provided in the root .env file for immediate local testing. It is temporary, expires at 2026-12-16 14:46 UTC, and is embedded in this source archive; rotate it before distributing the project or any APK.

Base URL configured from the supplied access pack: `https://inepulse-edge.siamvai9474737.workers.dev/`.
