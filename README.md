# Project Nexus

Project Nexus is a personal Android AI assistant and short-form content studio.

## Current foundation (v0.1.0)
- Native Android app built with Kotlin and Jetpack Compose.
- Home chat screen.
- Local notes/memory stored on the device.
- Creator workflow for 15, 20, and 30 second faceless short-form video packages.
- Secure backend integration: the mobile app never stores an OpenAI API key.
- Node.js backend using the OpenAI Responses API.
- GitHub Actions workflow to build a debug APK.

## Architecture
- app/: Android client.
- backend/: private-key server proxy.
- render.yaml: optional Render deployment blueprint.
- .github/workflows/build-android.yml: APK build workflow.

## Build the Android app
Run gradle assembleDebug with JDK 17 and Android SDK platform 36 installed. GitHub Actions also builds the debug APK on pushes to main. Download it from the workflow run's Artifacts section.

## Connect AI
1. Deploy the backend/ service to a trusted HTTPS host.
2. Set OPENAI_API_KEY and NEXUS_ACCESS_TOKEN as server-side secrets in the hosting dashboard. Never commit the API key or paste it into the Android app.
3. Optionally set OPENAI_MODEL to a model enabled for your API project.
4. Open Nexus > Settings and save the backend HTTPS URL and the same NEXUS_ACCESS_TOKEN value.

The OpenAI API is usage-billed separately from a ChatGPT subscription.

## Planned next phases
1. Validate the first APK on the target Android phone.
2. Improve chat history and memory management.
3. Add structured script/storyboard exports and reusable content presets.
4. Add optional image/voice/video production integrations with clear cost and licensing controls.
5. Prepare a signed release build and Play Store checklist.

## Status
Early development scaffold. Not yet a finished or Play Store-ready application.
