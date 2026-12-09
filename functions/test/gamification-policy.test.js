"use strict";

const {test} = require("node:test");
const assert = require("node:assert/strict");
const P = require("../gamification-policy");

test("legacy full-access profiles normalize to standard account entitlements", () => {
  assert.deepEqual(P.normalizeLegacyFullAccessProfile({fullAccess: true, xp: 999999, coins: 999999}), {
    xp: 0, coins: 0, unlockedThemes: ["SUNSHINE"], widgetUnlocked: false,
  });
  assert.equal(P.normalizeLegacyFullAccessProfile({coins: 42, unlockedThemes: ["SUNSHINE"]}), null);
});
