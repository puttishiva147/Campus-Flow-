# Campus Flow

**One campus. One connected experience.**

Campus Flow is a source-available Android application for campus life, student workflows, communication, and academic organisation.

## What you can do

- Download and study the source code.
- Build and customise your own non-commercial version.
- Configure your own Firebase project, Google OAuth client, API keys, and hosting.
- Keep your deployment and data entirely within infrastructure that you control.
- Request a separate commercial licence before selling, hosting, or implementing Campus Flow for a paying college or client.

## Licence

Campus Flow is provided under the **Campus Flow Source-Available Community Licence (SACL) v1.0** in the `LICENSE` file.

Non-commercial personal, educational, research, and evaluation use is permitted under that licence. **Commercial use requires a separate written commercial licence from the copyright holder.**

This is a source-available licence, not an OSI-approved open-source licence. Do not describe the project as OSI-approved open source.

The licence does not grant rights to the Campus Flow name, logo, or other trademarks. Do not present a fork as the official Campus Flow release or imply endorsement.

## Independent deployment — no upstream infrastructure

Campus Flow does not provide a shared backend for forks. The upstream maintainer's Firebase project, database, Cloud Functions, API keys, OAuth clients, hosting, and billing are not included or intended for use.

Every developer or institution must:

1. Create and own a separate Firebase project.
2. Register their own Android application ID and download their own `google-services.json` into `app/google-services.json`.
3. Copy `firebase-applet-config.example.json` to `firebase-applet-config.json` and replace every placeholder with their own Firebase values if their build tooling requires it.
4. Deploy the Firebase Realtime Database, Firestore, Storage rules, and Cloud Functions to their own project after reviewing them.
5. Set their own `CAMPUS_FLOW_OWNER_EMAIL` and, if using the Gemini Cloud Function, their own server-side `GEMINI_API_KEY` in `functions/.env`.
6. Configure their own Google OAuth client ID through the `GOOGLE_OAUTH_CLIENT_ID` Gradle property or environment variable.
7. Use their own Android release signing key and credentials.

No upstream credentials or shared services are supplied. Never copy another developer's Firebase configuration, OAuth credentials, API keys, or signing key.

## Build

Requirements:

- Android Studio and a compatible Android SDK
- JDK and Gradle versions supported by the project wrapper
- Your own Firebase project and local configuration
- Node.js and Firebase CLI if you deploy Cloud Functions

Open the project in Android Studio, sync Gradle, configure your own Firebase and OAuth values, review the security rules, and build the required variant.

For Google OAuth, set `GOOGLE_OAUTH_CLIENT_ID` in your environment or Gradle user properties. Do not commit local credentials or private configuration files.

Release signing requires your own keystore and the environment variables `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. Never reuse another developer's signing key.

## Security and privacy

- Keep `.env`, `.env.*` (except committed example templates), Firebase config files, OAuth secrets, service-account files, signing keys, local properties, debug logs, and generated APKs out of Git.
- Firebase Android API keys and project identifiers are client configuration, not substitutes for Firebase Security Rules. Restrict API keys where appropriate and secure every database and storage rule.
- Never place Gemini or other server-side API keys in Android code, resources, or BuildConfig.
- Review the complete Git history, branches, tags, releases, workflow artifacts, and forks before public release. Deleting a file from the latest commit does not remove it from older commits.
- See [SECURITY.md](SECURITY.md) for responsible vulnerability reporting.


### Gmail OAuth warning

The current Gmail connection UI still uses an embedded WebView and the legacy OAuth implicit-token flow. Do not enable this integration in a production deployment until it is replaced with a supported native/external-browser OAuth Authorization Code + PKCE flow and reviewed against Google's current OAuth policies. The access token is now memory-only and is no longer written to Firebase or SharedPreferences.

## Contact and support

- General questions and bug reports: use [GitHub Issues](https://github.com/puttishiva147/Campus-Flow-/issues).
- Commercial licensing: open an issue titled **Commercial Licence Enquiry**.
- Security reports: follow [SECURITY.md](SECURITY.md). Do not publish vulnerabilities or credentials in public issues.

## Build verification

The repository's GitHub Actions workflow builds the personal debug variant. A green run is required before treating a change as build-verified. Configure your own Firebase and OAuth credentials before expecting sign-in or cloud-backed features to work.

## Project status

Campus Flow is provided as source code. Features, setup requirements, and third-party integrations may change. Review the code and all third-party terms before deploying it to real students or institutions.
