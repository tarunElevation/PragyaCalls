// Run from the repository root after placing a Firebase service-account JSON
// outside the repository. Never commit or share that JSON key.
const fs = require("fs");
const path = require("path");
const admin = require("firebase-admin");

async function main() {
  const [uid, keyPath, action = "grant"] = process.argv.slice(2);
  if (!uid || !keyPath || !["grant", "revoke"].includes(action)) {
    throw new Error("Usage: node functions/grant-admin.js <firebase-auth-uid> <service-account.json> [grant|revoke]");
  }
  const key = JSON.parse(fs.readFileSync(path.resolve(keyPath), "utf8"));
  admin.initializeApp({ credential: admin.credential.cert(key) });
  const user = await admin.auth().getUser(uid);
  const claims = { ...(user.customClaims || {}) };
  if (action === "grant") claims.admin = true;
  else delete claims.admin;
  await admin.auth().setCustomUserClaims(uid, claims);
  console.log(action === "grant" ? "Admin claim granted." : "Admin claim revoked.");
  console.log("The account must sign in again or refresh its ID token before the app shows Admin moderation.");
  await admin.app().delete();
}
main().catch((error) => { console.error(error.message); process.exit(1); });
