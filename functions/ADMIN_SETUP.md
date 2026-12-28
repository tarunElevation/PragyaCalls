# PragyaCalls Firebase backend and admin setup

## Deploy spam aggregation and moderation rules

1. In GitHub repository Settings > Secrets and variables > Actions, add repository secret `FIREBASE_SERVICE_ACCOUNT_JSON` containing a Firebase service-account JSON key for project `pyagyacalls`. Never paste the key into chat or commit it.
2. Open Actions > **Deploy Firebase Backend** > Run workflow. This deploys the Firestore rules and the community-spam aggregation Cloud Function.
3. Cloud Functions deployment may require the Firebase project to use the Blaze billing plan. Review expected usage and billing in Firebase before deploying.

## Give the owner account moderation access

1. In Firebase Console > Authentication > Users, copy the Firebase Auth UID for the trusted owner account. Use the same account that signs into PragyaCalls.
2. Open Actions > **Grant PragyaCalls Admin** > Run workflow.
3. Enter that UID and choose `grant`. Choose `revoke` later to remove access.
4. In PragyaCalls, sign in again or refresh the ID token. The Admin moderation row appears under Settings only for an account with the Firebase custom claim `admin: true`.

The service-account key is privileged. It is read only from the GitHub Actions secret and is never included in the APK. Admin access is enforced by Firestore custom claims and rules; hiding or showing the app screen is not the security boundary.

## What the moderation queue does

- Lists pending caller-name suggestions and caller-profile reports.
- Allows an administrator to approve or reject each item.
- Stores the reviewer UID and server timestamp.
- Does not automatically overwrite an owner's caller profile with a community suggestion. Approval means the submission passed moderation; it is not proof of legal identity.
