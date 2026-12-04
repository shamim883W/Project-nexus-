# Project Nexus

Project Nexus is a personal Android AI assistant and short-form content planning studio.

## Android app — v0.2.0

- Native Android app using Kotlin and Jetpack Compose.
- Personal AI chat interface with the last 60 messages saved locally.
- Recent conversation context is sent with each chat request.
- Local editable memory/preferences, saved on the phone.
- Creator flow for 15, 20, and 30-second faceless video packages.
- Creator output is saved locally and can be shared/exported through Android's share sheet.
- Backend health-check button in Settings.
- Chat history and local memory can be cleared by the user.
- The app does not contain an OpenAI API key.

## Backend

- Node.js 20+ HTTP service using the OpenAI Responses API.
- Private app token checked with a timing-safe comparison.
- Request size limit, basic per-IP rate limiting and upstream timeout.
- `/health` health endpoint and `/api/generate` generation endpoint.
- Default model: `gpt-6.2-sol`. Override with `OPENAI_MODEL` if needed.

## Deploy and connect AI

1. Deploy the `backend/` service to a trusted HTTPS host (the included `render.yaml` is a deployment blueprint).
2. Add `OPENAI_API_KEY` as a server-side secret in the hosting dashboard.
3. Create a long random `NEXUS_ACCESS_TOKEN` and save it as a server-side secret.
4. Keep `OPENAI_MODEL` as `gpt-6.2-sol` or set another model available to your API project.
5. In the Android app, open Settings and save the deployed HTTPS URL and the same private app token.

Never commit an API key or put it in the Android app. OpenAI API usage is billed separately from a ChatGPT subscription.

## Build APK

GitHub Actions builds a debug APK on pushes to `main`. Open the Actions tab, select the latest successful **Build Android APK** run, then download the `project-nexus-debug-apk` artifact ZIP. The APK is inside the ZIP.

## Current limitations — read before calling it finished

- Creator produces the script, timed storyboard, visual prompts, editing plan, captions and publishing copy. It does **not** yet generate finished video files, voice tracks, images or music.
- The backend is not live until it is deployed and the two required secrets are configured by the account owner.
- The current APK is a debug/testing build, not a signed Play Store release.
- The app still needs installation and real-device testing on the target phone.

## Next engineering stages

1. Complete the first on-device test and fix device-specific issues.
2. Add actual image/voice/video generation integrations with cost and licensing controls.
3. Add secure production token provisioning and a signed release build.
4. Complete privacy disclosures, testing and Play Store preparation.
