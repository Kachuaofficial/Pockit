"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {dayDistance, unlockedAchievements} = require("../gamification-policy");

test("dayDistance handles consecutive calendar days", () => {
  assert.equal(dayDistance("2026-11-30", "2026-12-01"), 1);
  assert.equal(dayDistance("2026-12-01", "2026-12-01"), 0);
  assert.equal(dayDistance("2026-12-01", "2026-12-03"), 2);
});

test("achievements unlock only at their thresholds", () => {
  assert.deepEqual(unlockedAchievements({transactionCount: 0, goalContributionCount: 2, streak: 6, xp: 1499}), []);
  assert.deepEqual(
    unlockedAchievements({transactionCount: 1, goalContributionCount: 3, streak: 7, xp: 1500}),
    ["FIRST_STEP", "CONSISTENT_TRACKER", "GOAL_BUILDER", "MONEY_MASTER"],
  );
});
