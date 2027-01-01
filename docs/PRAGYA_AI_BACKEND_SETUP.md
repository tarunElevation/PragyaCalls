# Pragya AI backend setup

The Android client calls the Firebase callable function `pragyaAi` in `asia-south1`.
The provider key is read only by Cloud Functions from Firebase Secret Manager.

## One-time project setup
1. Confirm Firebase project `pyagyacalls` is on the Blaze plan (Cloud Functions deployment requires billing enabled; usage may incur charges).
2. From a trusted local terminal with Firebase CLI access, select the project:
   `firebase use pyagyacalls`
3. Set the secret without committing it or pasting it into chat:
   `firebase functions:secrets:set GEMINI_API_KEY`
4. Deploy only the callable:
   `firebase deploy --only functions:pragyaAi`

The CLI prompts for the secret value. Never put it in GitHub source, Gradle files, APK resources, or a public issue.

## Current behavior
- Callable requires Firebase Authentication.
- Callable rejects requests unless `cloudConsent: true` is explicitly sent.
- Input is limited to 12,000 characters.
- Per-user throttling: 30 requests per hour and a short minimum interval.
- Region: `asia-south1`; model: `gemini-2.5-flash`.
- No SMS, contact, call-log, or location data is collected automatically by this endpoint.
- The chat screen currently sends only the text typed into its input after the user checks the cloud-consent box.

## Important limitations
- A source-code commit does not deploy Cloud Functions. Deployment must be run in the Firebase project by an authorized project operator.
- Cloud AI use may incur Gemini and Firebase charges. Check current quotas and pricing before enabling it for users.
- The callable exposes task prompts for the planned AI operations, but only the chat screen is currently wired in the Android UI. The other eleven user-facing workflows still require implementation, permission/consent screens, tests, and device validation.
- Do not treat generated suggestions as verified facts. Require user confirmation before calling, sending, editing, deleting, or merging anything.
- The Android package remains `com.pragya.calls`. No signing key was changed.
