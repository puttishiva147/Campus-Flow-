# Campus Flow

**One campus. One connected experience.**

Campus Flow is an open-source Android application for campus life, student workflows, communication and academic organisation.

## What you can do

- Use Campus Flow as a starting point for your own campus application.
- Modify the source code and build your own version.
- Replace branding, features, package ID and backend for your institution or client.
- Distribute or sell your customised version, subject to the MIT License and third-party component licences.
- Offer hosting, setup, maintenance, support, integrations and custom development as paid services.

## Licence

Campus Flow is released under the **MIT License**. Commercial use, modification, redistribution and sale of modified versions are permitted. Keep the original copyright and licence notice with copies or substantial portions of the software.

The MIT License does not grant rights to the Campus Flow name, logo or other trademarks. Do not present your fork as the official Campus Flow release or imply endorsement.

## Getting started

### Requirements

- Android Studio with a compatible Android SDK
- JDK version supported by the Gradle wrapper
- Your own Firebase project
- Node.js and Firebase CLI for Cloud Functions deployment

### 1. Configure Firebase

1. Create a Firebase project that you own or are authorised to use.
2. Register the Android application using the application ID in `app/build.gradle.kts`.
3. Download your own `google-services.json` and place it at `app/google-services.json`.
4. Copy `firebase-applet-config.example.json` to `firebase-applet-config.json` and fill it with your own project configuration if required by your tooling.
5. Enable only the Firebase products required by the features you use.
6. Review and deploy the included Firestore, Realtime Database and Storage rules before onboarding users.

Real Firebase configuration files are intentionally excluded. Firebase client identifiers/API keys are not server-side secrets by themselves, but this project does not ship with or depend on the original maintainer's Firebase project. Secure your own project with restrictive Security Rules, API restrictions and appropriate authentication.

### 2. Configure Cloud Functions

Copy `functions/.env.example` to `functions/.env` and set your own values:

- `CAMPUS_FLOW_OWNER_EMAIL`: verified email authorised to bootstrap the administrator account in your Firebase project.
- `GEMINI_API_KEY`: optional server-side Gemini key if you enable the Gemini proxy.

Keep `functions/.env` private. Never put server secrets in Android source code or client-side configuration.

Install dependencies in `functions/` and deploy only after reviewing the functions and Firebase security rules.

### 3. Build

Open the project in Android Studio, sync Gradle, provide your own Firebase configuration, then build the required application variant. Release builds require your own signing key and signing credentials supplied through environment variables. Never reuse another developer's signing key.

## Customisation and commercial use

You may create a college-branded fork, add features, build APKs, host backend services, provide implementation/support, or sell your customised product. Under MIT, you do not have to publish your modifications. You must retain the original copyright and licence notice in copies or substantial portions of the software.

You are responsible for your Firebase project, billing, privacy policy, data protection, security rules, applicable laws, app-store policies and third-party asset/library licences. Clearly distinguish your fork from the official Campus Flow project.

## Security

Do not publish credentials in issues or pull requests. Before making a repository public, review the complete Git history and rotate any credentials that were ever committed. Deleting a file in a new commit does not remove it from earlier commits, forks, clones, release assets or caches.

## Project status

Campus Flow is maintained as an open-source project. Features and setup requirements may change. Contributions and issue reports are welcome.

## Credits

Created by the Campus Flow project contributors.
