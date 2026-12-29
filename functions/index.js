const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");
const crypto = require("node:crypto");

admin.initializeApp();
setGlobalOptions({ region: "asia-south1", maxInstances: 5 });

// Configure these with Firebase Secret Manager. Never put the secret in the APK or source.
const razorpayKeyId = defineSecret("RAZORPAY_KEY_ID");
const razorpayKeySecret = defineSecret("RAZORPAY_KEY_SECRET");
const db = () => admin.firestore();

// Each authenticated installation can submit only one vote for a hashed number.
// The client cannot write the public aggregate; only this trusted trigger can.
exports.aggregateCommunitySpamVote = onDocumentCreated(
  "spam/{numberHash}/votes/{voterUid}",
  async (event) => {
    const { numberHash } = event.params;
    const aggregate = db().collection("spam").doc(numberHash);
    await db().runTransaction(async (tx) => {
      const snap = await tx.get(aggregate);
      const current = snap.exists ? Number(snap.get("count") || 0) : 0;
      tx.set(aggregate, {
        count: Math.min(current + 1, 1000000),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      }, { merge: true });
    });
  }
);

// ₹1 fixed-price unlock for Premium Live Location. Amount is controlled by the server.
exports.createLiveLocationOrder = onCall(
  { secrets: [razorpayKeyId, razorpayKeySecret], enforceAppCheck: false },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in before purchasing.");
    const uid = request.auth.uid;
    const keyId = razorpayKeyId.value();
    const keySecret = razorpayKeySecret.value();
    if (!keyId || !keySecret) throw new HttpsError("failed-precondition", "Payment service is not configured.");

    const receipt = "ploc_" + crypto.randomUUID().replace(/-/g, "").slice(0, 24);
    let response;
    try {
      response = await fetch("https://api.razorpay.com/v1/orders", {
        method: "POST",
        headers: {
          "Authorization": "Basic " + Buffer.from(keyId + ":" + keySecret).toString("base64"),
          "Content-Type": "application/json"
        },
        body: JSON.stringify({ amount: 100, currency: "INR", receipt, notes: { uid, feature: "premium_live_location" } })
      });
    } catch (_) {
      throw new HttpsError("unavailable", "Could not reach the payment service.");
    }
    const order = await response.json().catch(() => ({}));
    if (!response.ok || !order.id) {
      console.error("Razorpay order creation failed", response.status, order.error?.code || "unknown");
      throw new HttpsError("unavailable", "Could not create the payment order.");
    }
    await db().collection("razorpayOrders").doc(order.id).set({
      uid, amount: 100, currency: "INR", feature: "premium_live_location",
      status: "created", createdAt: admin.firestore.FieldValue.serverTimestamp()
    });
    return { orderId: order.id, amount: 100, currency: "INR", keyId };
  }
);

// Client success callbacks are not trusted. Verify signature AND fetch captured payment from Razorpay.
exports.verifyLiveLocationPayment = onCall(
  { secrets: [razorpayKeyId, razorpayKeySecret], enforceAppCheck: false },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in before verifying payment.");
    const uid = request.auth.uid;
    const orderId = String(request.data?.orderId || "");
    const paymentId = String(request.data?.paymentId || "");
    const signature = String(request.data?.signature || "");
    if (!/^order_[A-Za-z0-9]+$/.test(orderId) || !/^pay_[A-Za-z0-9]+$/.test(paymentId) || !/^[a-f0-9]{64}$/i.test(signature)) {
      throw new HttpsError("invalid-argument", "Invalid payment details.");
    }

    const orderRef = db().collection("razorpayOrders").doc(orderId);
    const orderSnap = await orderRef.get();
    if (!orderSnap.exists || orderSnap.get("uid") !== uid ||
        orderSnap.get("feature") !== "premium_live_location") {
      throw new HttpsError("permission-denied", "This order does not belong to this account.");
    }
    if (orderSnap.get("status") === "paid") return { verified: true, feature: "premium_live_location" };

    const expected = crypto.createHmac("sha256", razorpayKeySecret.value())
      .update(orderId + "|" + paymentId).digest("hex");
    const a = Buffer.from(expected, "hex");
    const b = Buffer.from(signature, "hex");
    if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
      throw new HttpsError("permission-denied", "Payment signature could not be verified.");
    }

    let response;
    try {
      response = await fetch("https://api.razorpay.com/v1/payments/" + encodeURIComponent(paymentId), {
        headers: { "Authorization": "Basic " + Buffer.from(razorpayKeyId.value() + ":" + razorpayKeySecret.value()).toString("base64") }
      });
    } catch (_) {
      throw new HttpsError("unavailable", "Could not verify payment with Razorpay.");
    }
    const payment = await response.json().catch(() => ({}));
    if (!response.ok || payment.id !== paymentId || payment.order_id !== orderId ||
        payment.status !== "captured" || payment.amount !== 100 || payment.currency !== "INR") {
      throw new HttpsError("failed-precondition", "Payment is not captured for this ₹1 order.");
    }

    await db().runTransaction(async (tx) => {
      const latest = await tx.get(orderRef);
      if (!latest.exists || latest.get("uid") !== uid) {
        throw new HttpsError("permission-denied", "Order ownership check failed.");
      }
      tx.set(orderRef, {
        status: "paid", paymentId,
        paidAt: admin.firestore.FieldValue.serverTimestamp()
      }, { merge: true });
      tx.set(db().collection("premiumEntitlements").doc(uid), {
        liveLocation: true,
        liveLocationPurchasedAt: admin.firestore.FieldValue.serverTimestamp(),
        paymentId, orderId
      }, { merge: true });
    });
    return { verified: true, feature: "premium_live_location" };
  }
);
