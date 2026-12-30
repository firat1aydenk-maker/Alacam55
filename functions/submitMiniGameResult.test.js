"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const { _internal } = require("./index.js");

const { validateMiniGamePayload } = _internal;

test("Valid OKEY payload passes server validation", () => {
  const res = validateMiniGamePayload({
    matchId: "okey-abc123",
    gameType: "OKEY",
    buyIn: 500,
    payout: 1400,
    clientNonce: "nonce_12345678",
  });
  assert.equal(res.ok, true);
  assert.equal(res.payout, 1400);
});

test("Tampered high payout above per-match cap is rejected with PAYOUT_CAP_EXCEEDED", () => {
  const res = validateMiniGamePayload({
    matchId: "okey-abc123",
    gameType: "OKEY",
    buyIn: 500,
    payout: 99999,
    clientNonce: "nonce_12345678",
  });
  assert.equal(res.ok, false);
  assert.equal(res.reason, "PAYOUT_CAP_EXCEEDED");
});

test("Tampered buyIn value is rejected with BUYIN_TAMPER", () => {
  const res = validateMiniGamePayload({
    matchId: "batak-1024",
    gameType: "BATAK",
    buyIn: 1,
    payout: 2100,
    clientNonce: "nonce_87654321",
  });
  assert.equal(res.ok, false);
  assert.equal(res.reason, "BUYIN_TAMPER");
});

test("Invalid matchId or missing clientNonce is rejected", () => {
  assert.equal(
    validateMiniGamePayload({
      matchId: "a_b",
      gameType: "BILLIARDS",
      buyIn: 600,
      payout: 1140,
      clientNonce: "nonce_12345678",
    }).reason,
    "INVALID_MATCH_ID"
  );
  assert.equal(
    validateMiniGamePayload({
      matchId: "pool-1234",
      gameType: "BILLIARDS",
      buyIn: 600,
      payout: 1140,
      clientNonce: "short",
    }).reason,
    "INVALID_NONCE"
  );
});

// CI / Local Emulator Verification Commands:
// 1) Pure unit test: cd functions && npm test
// 2) Full Firestore + Functions emulator:
//    firebase emulators:exec --only firestore,functions --project demo-no-project "node --test firestore.test.js && npm --prefix functions test"
