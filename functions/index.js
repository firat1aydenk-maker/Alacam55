"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

if (getApps().length === 0) {
  initializeApp();
}

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-alaam55-8b7e2d3c-0c35-4726-8457-2f55e305d5d1";
const REGION = process.env.FUNCTIONS_REGION || "europe-west2";
const MAX_WALLET_BALANCE = 10_000_000;
const DAILY_PAYOUT_CAP = 50_000;

const MATCH_ID_RE = /^[a-zA-Z0-9-]{4,48}$/;
const NONCE_RE = /^[a-zA-Z0-9_-]{8,64}$/;

const GAME_ECONOMY = Object.freeze({
  OKEY: { buyIn: 500, maxPayout: 1400, label: "Okey" },
  OKEY_101: { buyIn: 1000, maxPayout: 3000, label: "101 Okey" },
  BATAK: { buyIn: 750, maxPayout: 2100, label: "Batak" },
  BILLIARDS: { buyIn: 600, maxPayout: 1140, label: "Bilardo" },
});

function getDb() {
  return getFirestore(DATABASE_ID);
}

function todayKeyUtc(date = new Date()) {
  return date.toISOString().slice(0, 10);
}

/**
 * Pure payload validator exported for local unit tests.
 */
function validateMiniGamePayload(data) {
  if (!data || typeof data !== "object") {
    return { ok: false, reason: "INVALID_PAYLOAD", code: "invalid-argument", msg: "Geçersiz istek gövdesi." };
  }
  const matchId = typeof data.matchId === "string" ? data.matchId.trim() : "";
  const gameType = typeof data.gameType === "string" ? data.gameType.trim() : "";
  const clientNonce = typeof data.clientNonce === "string" ? data.clientNonce.trim() : "";
  const buyIn = Number(data.buyIn);
  const payout = Number(data.payout);

  if (!MATCH_ID_RE.test(matchId)) {
    return { ok: false, reason: "INVALID_MATCH_ID", code: "invalid-argument", msg: "Geçersiz matchId formatı." };
  }
  if (!Object.prototype.hasOwnProperty.call(GAME_ECONOMY, gameType)) {
    return { ok: false, reason: "INVALID_GAME_TYPE", code: "invalid-argument", msg: "Desteklenmeyen oyun tipi." };
  }
  if (!NONCE_RE.test(clientNonce)) {
    return { ok: false, reason: "INVALID_NONCE", code: "invalid-argument", msg: "Geçersiz clientNonce." };
  }
  const cfg = GAME_ECONOMY[gameType];
  if (!Number.isInteger(buyIn) || buyIn !== cfg.buyIn) {
    return { ok: false, reason: "BUYIN_TAMPER", code: "permission-denied", msg: "Masa giriş tutarı sunucu tablosuyla uyuşmuyor." };
  }
  if (!Number.isInteger(payout) || payout < 0 || payout > cfg.maxPayout) {
    return { ok: false, reason: "PAYOUT_CAP_EXCEEDED", code: "permission-denied", msg: "Ödül tutarı maç başı üst sınırını aşıyor." };
  }

  return {
    ok: true,
    matchId,
    gameType,
    buyIn,
    payout,
    clientNonce,
    label: cfg.label,
    maxPayout: cfg.maxPayout,
  };
}

async function logFraudAlert(db, uid, rawData, reason, severity = "HIGH") {
  try {
    await db.collection("fraudAlerts").add({
      uid: String(uid || "anonymous").slice(0, 128),
      matchId: String(rawData?.matchId || "").slice(0, 64),
      gameType: String(rawData?.gameType || "").slice(0, 32),
      buyIn: Number.isFinite(Number(rawData?.buyIn)) ? Number(rawData.buyIn) : -1,
      payout: Number.isFinite(Number(rawData?.payout)) ? Number(rawData.payout) : -1,
      clientNonce: String(rawData?.clientNonce || "").slice(0, 64),
      reason: String(reason).slice(0, 64),
      severity,
      createdAt: FieldValue.serverTimestamp(),
    });
  } catch (err) {
    console.error("Failed to write fraudAlert:", err);
  }
}

/**
 * Callable Cloud Function: authoritative mini-game result verification & payout settlement.
 * Rejects tampered payouts, invalid matchIds, daily cap breaches, and replay attacks (mgb_ / mg_ / nonce),
 * logging suspicious attempts to /fraudAlerts instead of /users/{uid}/ledger.
 */
exports.submitMiniGameResult = onCall(
  { region: REGION, enforceAppCheck: false },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Bu işlem için Google ile giriş yapmalısınız.");
    }

    const db = getDb();
    const rawData = request.data || {};
    const v = validateMiniGamePayload(rawData);
    if (!v.ok) {
      await logFraudAlert(db, uid, rawData, v.reason, v.code === "permission-denied" ? "HIGH" : "MEDIUM");
      throw new HttpsError(v.code, v.msg);
    }

    const { matchId, gameType, buyIn, payout, clientNonce, label } = v;
    const buyInDocId = `mgb_${matchId}_${uid}`;
    const payoutDocId = `mg_${matchId}_${uid}`;
    const nonceDocId = `${uid}_${clientNonce}`;
    const dayKey = todayKeyUtc();

    const userRef = db.collection("users").document(uid);
    const buyInRef = userRef.collection("ledger").document(buyInDocId);
    const payoutRef = userRef.collection("ledger").document(payoutDocId);
    const dailyRef = userRef.collection("dailyStats").document(dayKey);
    const nonceRef = db.collection("serverNonces").document(nonceDocId);

    try {
      const result = await db.runTransaction(async (tx) => {
        // All reads first
        const [userSnap, buyInSnap, payoutSnap, dailySnap, nonceSnap] = await Promise.all([
          tx.get(userRef),
          tx.get(buyInRef),
          tx.get(payoutRef),
          tx.get(dailyRef),
          tx.get(nonceRef),
        ]);

        if (!userSnap.exists) {
          throw { fraud: "MISSING_PROFILE", code: "not-found", msg: "Oyuncu profili bulunamadı." };
        }
        if (nonceSnap.exists) {
          throw { fraud: "REPLAY_NONCE", code: "already-exists", msg: "Bu işlem anahtarı (nonce) daha önce kullanıldı." };
        }
        if (payoutSnap.exists) {
          throw { fraud: "REPLAY_PAYOUT", code: "already-exists", msg: "Bu maçın ödülü zaten işlendi (çift ödeme engellendi)." };
        }

        const currentBal = Number(userSnap.get("walletBalance") ?? userSnap.get("balance") ?? 0);
        const currentEarned = Number(userSnap.get("totalEarned") ?? 0);
        const dailyTotal = Number(dailySnap.exists ? (dailySnap.get("miniGamePayoutTotal") ?? 0) : 0);

        if (dailyTotal + payout > DAILY_PAYOUT_CAP) {
          throw { fraud: "DAILY_CAP_EXCEEDED", code: "resource-exhausted", msg: "Günlük mini oyun ödül tavanına ulaşıldı." };
        }

        // If client did not pre-charge buy-in, atomically deduct buy-in now.
        let buyInDeducted = 0;
        if (!buyInSnap.exists) {
          if (currentBal < buyIn) {
            throw { fraud: "INSUFFICIENT_BUYIN_BALANCE", code: "failed-precondition", msg: "Masa girişi için yetersiz bakiye." };
          }
          buyInDeducted = buyIn;
        } else {
          const existingBuyInDelta = Number(buyInSnap.get("deltaAmount") ?? 0);
          if (existingBuyInDelta !== -buyIn) {
            throw { fraud: "BUYIN_LEDGER_MISMATCH", code: "permission-denied", msg: "Kayıtlı masa giriş tutarı uyuşmuyor." };
          }
        }

        const nextBal = currentBal - buyInDeducted + payout;
        if (nextBal < 0 || nextBal > MAX_WALLET_BALANCE) {
          throw { fraud: "WALLET_BOUNDS_EXCEEDED", code: "failed-precondition", msg: "Cüzdan limit sınırı aşıldı." };
        }

        // Writes
        tx.set(nonceRef, {
          uid,
          matchId,
          gameType,
          createdAt: FieldValue.serverTimestamp(),
        });

        if (buyInDeducted > 0) {
          tx.set(buyInRef, {
            userId: uid,
            deltaAmount: -buyInDeducted,
            txType: "MINIGAME_BUYIN",
            description: `${label} masa girişi (sunucu)`.slice(0, 75),
            createdAt: FieldValue.serverTimestamp(),
          });
        }

        if (payout > 0) {
          tx.set(payoutRef, {
            userId: uid,
            deltaAmount: payout,
            txType: "MINIGAME_PAYOUT",
            description: `${label} doğrulanmış kazanç`.slice(0, 75),
            createdAt: FieldValue.serverTimestamp(),
          });
          tx.set(
            dailyRef,
            {
              miniGamePayoutTotal: dailyTotal + payout,
              matchCount: Number(dailySnap.exists ? (dailySnap.get("matchCount") ?? 0) : 0) + 1,
              updatedAt: FieldValue.serverTimestamp(),
            },
            { merge: true }
          );
        }

        tx.update(userRef, {
          walletBalance: nextBal,
          balance: nextBal,
          totalEarned: currentEarned + payout,
          updatedAt: FieldValue.serverTimestamp(),
        });

        return {
          ok: true,
          matchId,
          paid: payout,
          buyInDeducted,
          newBalance: nextBal,
          dailyTotal: dailyTotal + payout,
          dailyCap: DAILY_PAYOUT_CAP,
        };
      });

      return result;
    } catch (err) {
      if (err && err.fraud) {
        await logFraudAlert(db, uid, rawData, err.fraud, "HIGH");
        throw new HttpsError(err.code || "permission-denied", err.msg || "İşlem reddedildi.");
      }
      if (err instanceof HttpsError) throw err;
      console.error("submitMiniGameResult internal error:", err);
      throw new HttpsError("internal", "Sunucu doğrulama hatası.");
    }
  }
);

exports._internal = {
  GAME_ECONOMY,
  DAILY_PAYOUT_CAP,
  validateMiniGamePayload,
};
