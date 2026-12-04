# Campus Flow

<p align="center">
  <img src="assets/campus-flow-logo.svg" alt="Official Campus Flow logo" width="360">
</p>

<p align="center">
  <strong>One campus. One connected experience.</strong><br>
  Open-source Android application for campus life, student workflows, communication, and academic organisation.
</p>

<p align="center">
  <a href="https://github.com/puttishiva147/Campus-Flow-"><img src="https://img.shields.io/badge/Source-Open%20Source-informational?style=flat-square" alt="Open source"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-green?style=flat-square" alt="MIT License"></a>
  <a href="https://campus-flow-licensing.vercel.app/"><img src="https://img.shields.io/badge/Licensing-View%20Plans-blue?style=flat-square" alt="Licensing and plans"></a>
</p>

> **Created by EZflexz** — Campus Flow is a product developed under the EZflexz company.

- **Project:** Campus Flow
- **Developer / company:** EZflexz
- **Project creator and maintainer:** Putti Shiva Mallaya
- **Source code:** [GitHub repository](https://github.com/puttishiva147/Campus-Flow-)
- **Licence and partnership details:** [Campus Flow Licensing](https://campus-flow-licensing.vercel.app/)

## Download the preview APK

[**Download Campus Flow v1.3.6 Preview APK**](https://github.com/puttishiva147/Campus-Flow-/actions/runs/47365986501) — open the successful GitHub Actions run and download the `Campus-Flow-Personal-v1.3.6` file from **Artifacts**.

This is a **debug/preview build**, not a production-signed release. Android may show a debug-app warning, and this build is intended for testing. A permanent public APK download will be added to the official download page when the release package is published.

## About Campus Flow

Campus Flow is shared with the global developer community as an open-source project. Developers, students, institutions, and organisations can inspect the code, learn from it, adapt it, and build their own versions in accordance with the MIT License.

The project is intended to support independent development and deployment. Each adopter remains in control of their own infrastructure, data, integrations, and release process.

## What you can do

- Download, inspect, study, and learn from the source code.
- Build, customise, modify, and distribute your own version.
- Use the software for personal, educational, institutional, or commercial purposes.
- Create open-source or closed-source forks and offer commercial hosting, implementation, customisation, and support.
- Configure and operate your own Firebase project, Google OAuth client, API keys, and hosting.
- Keep your deployment and data within infrastructure that you control.
- Contribute improvements through issues and pull requests.

## Licence and commercial use

Campus Flow is licensed under the **MIT License**. See the [LICENSE](LICENSE) file for the complete licence text.

The MIT License permits worldwide use, study, modification, customisation, distribution, sublicensing, and commercial use of the software, including use in commercial products and closed-source forks, provided the required copyright and licence notice is retained.

You do **not** need to pay EZflexz or request separate commercial permission to use or commercially adapt the MIT-licensed source code. This permission comes from the MIT License and is subject to its terms.

For additional licensing information, partnership options, and other plans or details, visit:

**[Campus Flow — Licensing, Plans & Partnerships](https://campus-flow-licensing.vercel.app/)**

The MIT License does not grant rights to the Campus Flow or EZflexz names, logos, or other trademarks. Do not imply that a fork is the official Campus Flow release or is endorsed by EZflexz.

## Credits and acknowledgements

- **Product and company credit:** EZflexz — the company behind the development of Campus Flow.
- **Project creator and maintainer:** Putti Shiva Mallaya.
- **Open-source community:** Thanks to everyone who reports issues, contributes code, tests changes, improves documentation, or helps other developers use the project. See the [GitHub contributors page](https://github.com/puttishiva147/Campus-Flow-/graphs/contributors).
- **Third-party projects:** Campus Flow uses third-party libraries, tools, and services. Their respective authors retain their rights; their licence terms and notices continue to apply. Review the dependency manifests and upstream notices before redistributing a build.

Please retain all existing third-party copyright and licence notices when using or redistributing the project.

## Independent deployment — no upstream infrastructure

Campus Flow does not provide a shared backend for forks. EZflexz's or the upstream maintainer's Firebase project, database, Cloud Functions, API keys, OAuth clients, hosting, and billing are not included or intended for use.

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
- Before a public release, audit every branch, tag, release, workflow artifact, and the complete Git history. Removing a file from a later commit does not erase it from older commits.
- See [SECURITY.md](SECURITY.md) for responsible vulnerability reporting.

### Gmail OAuth warning

The current Gmail connection UI still uses an embedded WebView and the legacy OAuth implicit-token flow. Do not enable this integration in a production deployment until it is replaced with a supported native/external-browser OAuth Authorization Code + PKCE flow and reviewed against Google's current OAuth policies. The access token is kept in memory and is not intentionally persisted to Firebase or SharedPreferences.

## Contact and support

- General questions and bug reports: use [GitHub Issues](https://github.com/puttishiva147/Campus-Flow-/issues).
- Contributions: submit a pull request with a clear description and test notes.
- Security reports: follow [SECURITY.md](SECURITY.md). Do not publish vulnerabilities or credentials in public issues.
- Licensing and plan information: [Campus Flow Licensing](https://campus-flow-licensing.vercel.app/).

## Build verification

The repository's GitHub Actions workflow builds the debug variant. A green run confirms that the configured CI build completed; it does not certify production readiness or replace your own Firebase, OAuth, and release-signing configuration.

## Project status

Campus Flow is provided as source code under the MIT License. Features, setup requirements, and third-party integrations may change. Review the code and all third-party terms before deploying it to real students or institutions.

---

**Campus Flow is developed by EZflexz and shared with the world under the MIT License.**


## Institutional Network

Campus Flow's Institutional Network backend supports separate workspaces for colleges, universities, schools, institutes, and tutorial organisations. Each institution can create its own dynamic departments/branches, assign HODs and department admins, invite faculty and students, and use institution-scoped channels. See [Institutional Network setup guide](docs/INSTITUTIONAL_NETWORK.md).

### Roles
- **Institution Admin:** manages the institution, creates departments, and assigns HODs and department admins.
- **HOD:** manages their department's communication and can invite faculty/students into that department.
- **Department Admin:** supports department operations within the assigned department.
- **Faculty and Student:** access the institution and department they were invited to.

### Deploy the backend changes
Every institution must use its own Firebase project. After configuring Firebase CLI for that project, deploy the updated backend with:
```bash
firebase deploy --only firestore:rules,functions
```
GitHub source changes do not automatically deploy Firebase rules or Cloud Functions. The initial Android Institutional Network screen is connected to app navigation and supports institution creation, department creation, invitations, and joining. End-to-end APK validation, department channel messaging UI, and deployment to the institution's Firebase project remain necessary before production rollout.
