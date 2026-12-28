const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");

admin.initializeApp();
setGlobalOptions({ region: "asia-south1", maxInstances: 5 });

// Each authenticated installation can submit only one vote for a hashed number.
// The client cannot write the public aggregate; only this trusted trigger can.
exports.aggregateCommunitySpamVote = onDocumentCreated(
  "spam/{numberHash}/votes/{voterUid}",
  async (event) => {
    const { numberHash } = event.params;
    const db = admin.firestore();
    const aggregate = db.collection("spam").doc(numberHash);
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(aggregate);
      const current = snap.exists ? Number(snap.get("count") || 0) : 0;
      tx.set(aggregate, {
        count: Math.min(current + 1, 1000000),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      }, { merge: true });
    });
  }
);
