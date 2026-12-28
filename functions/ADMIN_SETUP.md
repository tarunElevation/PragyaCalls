# PragyaCalls Firebase admin setup

1. Deploy Firestore rules and the community spam aggregation function from GitHub Actions using the repository secret `FIREBASE_SERVICE_ACCOUNT_JSON`.
2. To grant moderation access, obtain the Firebase Auth UID for the trusted owner account from Firebase Console > Authentication > Users.
3. Keep a Firebase service-account JSON key outside this repository. From the repository root, run:

   `cd functions && npm install`

   `node grant-admin.js FIREBASE_AUTH_UID /absolute/path/to/service-account.json grant`

4. Revoke access by replacing `grant` with `revoke`.

The service-account key is privileged. Never upload it to GitHub, paste it into chat, or include it in the APK. Admin moderation is protected by the Firebase custom claim `admin: true`; client-side UI visibility alone grants no access.
