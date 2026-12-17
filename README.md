# M.G STREAMING (MovieGhor)

Android streaming app for movies, series and anime, built with Kotlin and Jetpack Compose.

## Open and run locally

1. Open this repository in Android Studio.
2. Use JDK 17 and allow Gradle sync to finish.
3. Copy `.env.example` to `.env` in the project root.
4. Add valid API keys to `.env`:
   - `CINEPULSE_API_KEY`
   - `TMDB_API_KEY` (optional fallback catalog)
5. Generate the local debug signing key once from the project root:
   ```bash
   keytool -genkeypair -noprompt -keystore debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   ```
6. Run the `app` configuration on an emulator or Android device.

The app can show AniList anime catalog data without a TMDB key. CinePulse is used as the primary catalog and stream provider when a valid CinePulse key is configured.

## GitHub Actions APK build

The workflow at `.github/workflows/build-apk-from-zip.yml` builds a debug APK on pushes to `main` and on manual runs. To enable live CinePulse and TMDB data in the APK, add repository Actions secrets named `CINEPULSE_API_KEY` and `TMDB_API_KEY`. Without them, the workflow uses non-working placeholders so the APK can still compile; the app will fall back to cached content and the public AniList catalog.

You can also run the workflow manually (`Actions → Build MovieGhor APK → Run workflow`) and paste a temporary CinePulse key in the `cinepulse_api_key` input for that build only. That input overrides the repository secret and is not stored, which is handy for short-lived trial keys.

The generated APK is a debug build signed with a temporary debug key. It is intended for testing and is not a Play Store release build.

## CinePulse integration notes

- `source=moviebox` and `source=movielinkbd` items are kept separate: MovieBox ids start with `mb_`, MovieLinkBD ids start with `_movie_`, `_series_`, `_anime_` or `_drama_`.
- `/api/v1/details` already returns every season, episode and stream URL, so the app renders episodes from that single response. `/api/v1/stream` is only used for TMDB/AniList titles and as a fallback.
- Provider stream URLs require their own `Referer`/`User-Agent` headers; these are passed to Media3 for both the inline and full-screen players.


## API key security

Keys placed in an Android APK can be extracted by anyone who receives the APK. Do not embed a long-lived production secret in a distributed app. For a public release, put privileged provider credentials behind a server-side proxy and restrict any client-side keys with provider-side controls.

Keep `.env`, signing keys, `google-services.json`, local Gradle settings and build outputs out of version control.

## Firebase Community setup (including anonymous Posts without Cloud Functions)

1. Create or open a Firebase project at https://console.firebase.google.com/.
2. Add an Android app with package name `com.mg.streaming`.
3. Download `google-services.json` and place it in the repository's `app/` directory (next to `app/build.gradle.kts`).
4. In Firebase Authentication, enable **Anonymous** sign-in.
5. Create a **Cloud Firestore** database.
6. Open Firestore Rules and publish the rules from this repository's `firestore.rules` file.
7. Rebuild the APK. The app creates a stable anonymous Firebase user per installation; users do not need to register.

Community counts are calculated from individual reaction and view documents. A device can react once per title and change its reaction; its first view is counted once per anonymous installation. Comments are limited to 500 characters and the app displays the latest 50 comments.\n\nThe Posts feature uses Cloud Firestore directly: anonymous users can publish text posts, and each user can select Like, Care, Love, Haha or Angry on a post. Reaction totals are calculated from reaction documents. No Firebase Cloud Functions, Gemini API key, Gemini moderation or IP-blocking service is required. Enable Anonymous Authentication and publish the repository Firestore rules before using Posts. Because posts are not AI-moderated, users should report or avoid unsuitable content; Firestore rules enforce authentication and basic post-length limits.

Without `app/google-services.json`, the Community panel remains safely disabled and explains that Firebase setup is required.
