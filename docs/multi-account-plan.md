# Money accounts: design plan (draft, not implemented)

Status: **implemented 2026-12-09 (Phases 1 and 2)** with the recommended answers to §13 (reuse
Net worth list, negative allowed with a warning, credit cards later, hide per device with one eye,
transfers in v1, no forced setup). Not committed yet.

What changed from this plan while building it:
- No Room `money_accounts` table. Accounts already come from Firestore's offline cache; queued
  offline entries are applied on top (`AccountLedger.project`). Room v6 only adds `accountId`.
- `wallets/main.assignedPaise` (sum of tracked balances) is kept in every transaction, so Not
  assigned can be read atomically when an account is created.
- No separate setup screen: a new account's opening balance is funded first from Not assigned
  money, so existing users simply add ICICI/SBI/Cash and their total stays the same. The dialog says
  how much comes from Not assigned and how much is new.
- Kill switch, staged rollout and analytics events (§12b) are not built, sized for ~50 users.
- Pull-down opens a full-screen window that grows from the card (not a separate nav route).

## 1. Goal

The user creates offline "money accounts" by hand (for example ICICI, SBI, Cash, Paytm) with
their current balances. No real bank linking. Every expense and income records which account the
money left or entered. The Home "total money" card shows the total of all accounts, an
account-wise detail in a full-screen view opened by pulling an arrow (liquid expand animation), and an eye button to hide or show amounts.

## 2. What exists today (and what it means for the design)

| Piece | Today | Impact |
|---|---|---|
| `users/{uid}/wallets/main.balancePaise` | Single running balance, changed in the same Firestore transaction as each `transactions/{id}` write (`WalletRepository.add/update/delete/restoreTransaction`). | Stays as the **total**. Account balances change in the same transaction. |
| `users/{uid}/accounts/{id}` (`WealthAccount`, `WealthRepository`) | Manual Cash / Bank / Digital wallet / Investment / Credit card / Loan accounts for Net worth. Not linked to transactions. Online-only writes, rules require `balancePaise >= 0`. | **Reuse** this collection: liquid types (Cash, Bank, Wallet) become spendable money accounts. One list for the user, net worth becomes live. |
| `pending_wallet_entries` + `syncOfflineTransactions` (`functions/monetization/offline.js`) | Offline adds queue in Room and replay through an idempotent callable that updates `wallets/main`. | Entries gain an optional `accountId`; callable updates that account too. |
| `WalletRepository.getTransactions` | `WalletTransactionType.valueOf(typeName)` **without** `runCatching` (line ~176). | An old app version would crash on a new `TRANSFER` type, so transfers must **not** go in `transactions`. |
| `onWalletTransactionGamification` | Awards XP only for `type == "EXPENSE"` docs in `transactions`. | Unchanged. Transfers live elsewhere, so they never earn XP. |
| `balanceAdjustments` | Audited correction of the single total. | Becomes per-account correction. |
| Glance widget | Shows `balancePaise`. | Must respect "hide amounts". |

## 3. Data model (recommended)

Money stays in paise `Long` via `domain/Money` everywhere.

**`users/{uid}/accounts/{accountId}`** (extend, backward compatible; old fields untouched)

| Field | Type | Notes |
|---|---|---|
| name, type, balancePaise, reservedPaise, updatedAtMillis | existing | `balancePaise` may go **negative** for tracked accounts (overdraft or a wrong opening figure). |
| `tracked` | bool | true = appears in pickers and the Home total. Default true for CASH/BANK/WALLET, false for others. |
| `archived` | bool | Soft delete. Hidden from pickers, still resolves names in history. |
| `sortOrder` | int | User order in the breakup and picker. |
| `colorKey`, `icon` | string | Semantic palette key (no hex), bank/cash glyph. |
| `openingBalancePaise`, `createdAt` | long / timestamp | For "since you started" stats and audits. |

**`users/{uid}/transactions/{id}`**: add optional `accountId` (string). Missing = "Not assigned"
(all existing history, and anything written by an old app version).

**`users/{uid}/transfers/{id}`** (new): `fromAccountId`, `toAccountId`, `amountPaise`, `note`,
`createdAt`, `recordedAt`. Separate collection so budgets, insights, reports, CSV export,
gamification and old clients never see transfers as income or spending.

**The total and the "Not assigned" bucket.** `wallets/main.balancePaise` stays the source of truth
for the total. Not assigned = `main − sum(tracked, non-archived account balances)`. It is shown as a
row only when it is not zero, with an "Assign" action (a transfer from Not assigned into an
account). This one rule handles migration, old app versions on a second phone, and deleted accounts
without ever breaking the total.

## 4. Room migration v5 → v6

Explicit `PockitMigrations.FROM_5_TO_6`, registered in `PockitDatabase.getDatabase`, schema 6 exported:

```sql
ALTER TABLE wallet_transactions ADD COLUMN accountId TEXT;
ALTER TABLE pending_wallet_entries ADD COLUMN accountId TEXT;
CREATE TABLE IF NOT EXISTS money_accounts (
  id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, type TEXT NOT NULL,
  balancePaise INTEGER NOT NULL, tracked INTEGER NOT NULL, archived INTEGER NOT NULL,
  sortOrder INTEGER NOT NULL, colorKey TEXT, updatedAtMillis INTEGER NOT NULL);
CREATE INDEX IF NOT EXISTS index_wallet_transactions_accountId ON wallet_transactions(accountId);
```

`money_accounts` is a read cache so the card, picker and widget work offline. Account balance shown
offline = cached balance + deltas of pending entries for that account (same pattern as
`WalletRepository.currentBalance()`). `DatabaseMigrationTest` gets a 5→6 case that inserts v5 rows
and checks they survive with `accountId = NULL`.

## 5. Write paths (all inside the existing per-account Mutex + one Firestore transaction)

| Action | Firestore transaction |
|---|---|
| Add expense/income | read main, account, tx doc → write tx (`accountId`), main ± amount, account ± amount. Idempotent requestId kept. |
| Edit | reverse old effect on old account, apply new effect on new account (account can change), main by net delta. |
| Delete / Undo (restore) | reverse / re-apply on the stored `accountId`. If the account was archived, still adjust it (balance stays true). If the account doc is gone, only main changes (lands in Not assigned). |
| Transfer | read both accounts → write transfer doc, from −amount, to +amount. Main unchanged. Online only in v1. Edit/delete reverse it the same way. |
| Correct account balance | per-account "Edit balance": account set to new value, main by the delta, audit row in `balanceAdjustments` `{accountId, previousPaise, balancePaise}`. The old total-level "Edit recorded balance" is replaced by this. |
| Create account | opening balance raises main by the same amount (it is money the user already has but never recorded), audit row `reason: "OPENING"`. Exception: during first setup the user distributes the existing total, so main does not change (see §7). |
| Archive account | allowed only at zero balance, or after the app offers "Move ₹X to another account" (transfer). Hard delete is not offered for tracked accounts. |

Other `addTransaction` callers (Bills "log expense", Debt EMI, UPI review in `FinanceViewModel`)
pass the default account; UPI review can pre-select an account whose name matches the bank in the
notification (for example "ICICI").

## 6. Offline sync and server

- `PendingWalletEntry` gets `accountId`; `payload()` sends it.
- `offline.js validateEntries`: optional `accountId`, validated with `P.operationId`. Not in the
  fingerprint when absent, so old clients' retries keep the same fingerprint.
- `sync`: read the distinct account docs in the same transaction (max 100 entries, well under
  Firestore limits), apply each new entry to main and to its account. Unknown or missing account
  → apply to main only and mark the tx `accountMissing: true` (lands in Not assigned). Never fail
  the whole batch for that.
- Account creation, transfers and corrections need connectivity in v1 (same as other non-wallet
  mutations today).
- Rules (`firestore.rules`): accounts rule allows negative `balancePaise` when `tracked == true`,
  checks types of new fields; add owner-only `transfers/{id}`. Rules stay owner-scoped, so integrity
  is the same as today's client-written wallet.
- Deploy order: functions + rules first (backward compatible with the current app), then the app.

## 7. Existing users (migration of data)

1. App update ships; nothing breaks. All old history shows "Not assigned", the total is unchanged.
2. A one-time "Where is your money?" setup (Home card CTA, dismissible, reachable later from the
   accounts screen) shows the current total, prefilled Cash row plus any existing Bank/Wallet
   accounts from Net worth with their balances. User adds ICICI ₹40,000, SBI ₹12,000, Cash
   ₹3,000. If the sum differs from the recorded total, the app asks: "Update total to ₹55,000?"
   (audited correction) or "Keep the difference as Not assigned".
3. Old transactions are **not** back-assigned (balances are running totals, not recomputed). An
   optional "Assign" on a single old transaction can come later.

New users go through the same setup during onboarding with the "Make Pockit yours" flow.

## 8. UI

**Home balance card: pull-down "liquid" expand** (Shivam, 2026-12-09; reuse the charcoal card and
`PockitColors` roles; motion per `docs/cards-and-motion.md`)
- Card (collapsed): total balance, month income/spent (unchanged), eye button, and a small
  down-arrow handle centred at the bottom edge.
- Gesture: the user drags the arrow down. Drag progress `p` (0→1, `Animatable` driven by
  `Modifier.draggable` on the handle) drives one transform: the card turns on its X axis
  (`rotationX` up to ~12° then back to 0 as it opens, `cameraDistance = 12 * density`), its bottom
  edge stretches ahead of the top (a liquid "drip" made with a `GenericShape` whose bottom curve
  bulges by `p`), corners go from 28 dp to 0, and the card grows to fill the screen.
- Release: past 35% or a fast fling, it springs open (`spring(dampingRatio = 0.75)`, a small
  overshoot gives the liquid wobble); otherwise it springs back. Tapping the arrow opens it too.
- Opened: a full-screen "Your money" view on the same charcoal surface, as a separate route with a
  shared-element transition from the card (`SharedTransitionLayout`), so Back and predictive back
  close it with the reverse animation. Content: total and eye button at top, every account (icon,
  name, balance, month in/out, negative in the danger role), Not assigned row if non-zero, quick
  actions Transfer / Add account / Edit balance, recent activity per account, and a short
  "where money came from / went" split for the month.
- Close: drag the up-arrow at the bottom (or the top) upward, system back, or predictive back.
- Accessibility and performance: the arrow is a button with a content description, so TalkBack and
  switch users never need the drag. With system animations off, it becomes a plain fade. Only
  `graphicsLayer` and shape change per frame (no recomposition of the content per frame); test on
  a low-end phone for 60 fps.
- This replaces the earlier flip-to-back-side idea.

**Eye button (hide amounts)**
- One device-local setting (`pockit_appearance` prefs), default "show". Masks every amount on the
  card, the full-screen money view, and the accounts screen as `₹ ••••`. Not synced, because privacy is a per-device
  choice (an open question below).
- Widget: follows the same setting by default; a separate "Hide amounts on widget" toggle.
- Haptic tick on toggle; state survives process death.

**Add / edit transaction page**: horizontal account chips under the amount ("Paid from" / "Received
in"), with the account's live balance. Default = last used account for that type (local pref),
else the first account, else Cash. If the expense makes the account negative, show an inline
warning, do not block.

**Accounts screen**: extend `WealthScreen` rather than adding a new screen. Tracked accounts on top
with balances and month in/out, then investments and liabilities (Net worth). Actions: add, edit,
reorder, edit balance, transfer, archive. Transactions screen gets an account filter chip.

## 9. Edge cases

- Negative balance: allowed and shown in red; total still sums correctly.
- Archived account: hidden in pickers, history still shows its name with "(archived)".
- Two devices, one on an old app: its writes have no `accountId`, so they land in Not assigned;
  the total stays correct.
- Two devices editing the same account at once: Firestore transactions serialize; the per-process
  Mutex covers same-device races.
- Offline entry for an account deleted on another device: lands in Not assigned (§6).
- Account switch (multi-user phone): `money_accounts` lives in the per-UID Room file, the hide
  setting is per device.
- Reserved amount (`reservedPaise`): kept for safe-to-spend; clamp to `max(0, balance)` once
  balances can go negative.
- Credit cards: out of scope for v1 (see questions).

## 10. Tests

- Unit: apply/reverse/move maths for add, edit (same and different account), delete, restore,
  transfer; Not assigned computation; mask formatter; default-account picker logic.
- `DatabaseMigrationTest`: 5→6.
- `functions/test/offline.test.js`: entries with and without `accountId`, missing account,
  replay idempotency, fingerprint stable for old clients.
- Rules emulator: negative tracked balance allowed, untracked still `>= 0`, transfers owner-only.
- Manual on device: pull-down expand (drag, fling, cancel, predictive back) with large font, dark mode, animations off, TalkBack, offline add then
  sync, widget masked, two accounts on one phone.

## 11. Rollout

| Phase | Scope |
|---|---|
| 1. Foundation | Model fields, Room v6, account-aware `WalletRepository` paths, `offline.js` + rules + tests. No visible UI change except account chips defaulting silently. |
| 2. Core UI | Setup flow, account chips on add/edit, Home pull-down expand + full-screen money view + eye, extended accounts screen, per-account balance edit, transfers. |
| 3. Polish | Widget masking, UPI account suggestion, Transactions account filter, monthly per-account insights. |
| Later | Credit card spending, offline transfers, assigning old transactions. |

Each phase is one release with its own versionCode; functions and rules ship before the app phase
that needs them.

## 12. Risks

- **Two balances that can drift** (account sums vs main). Mitigated by the Not assigned rule and
  by always writing both in one transaction.
- **Many callers of `addTransaction`** (Home, Bills, Debt, UPI). Missing one means a silent Not
  assigned entry, not wrong totals. A required parameter makes the compiler find them all.
- **Users who never set up accounts** see no change; the feature must stay optional.
- **Merging Net worth accounts with spending accounts** changes an existing screen; users with
  manual bank balances will see them start moving.

## 12b. Production and scale (millions of users)

- **Firestore cost per user stays flat.** One extra small listener (`accounts`, usually under 10
  docs) and one extra doc write per transaction (the account). No fan-out, no collection-group
  queries, no per-account history queries on Home: the full-screen view filters the already-cached
  history in memory. Monthly per-account totals are computed on device.
- **Write contention.** All writes of one user hit `wallets/main` and one account doc; Firestore
  allows about 1 sustained write per second per doc, far above human entry speed. Client
  transactions retry automatically; the existing per-process Mutex prevents self-contention.
- **Integrity by construction.** Every balance change is one Firestore transaction (total, account,
  record together), and every offline batch is one server transaction with a receipt
  (`offlineSyncReceipts`), so retries never double count. The Not assigned rule means a bug or an
  old client can never make the total wrong, only unassigned, which the user can see and fix.
- **Backward compatibility matrix.** New fields are optional and ignored by old clients; no
  existing field changes meaning; transfers are invisible to old clients (separate collection);
  the server accepts entries with and without `accountId`. Tested both ways before release.
- **Safe rollout.** Functions and rules first (no client change needed), then the app through Play
  staged rollout (5% → 20% → 50% → 100%) watching crash-free rate and sync error rate. A kill switch
  doc `config/features.moneyAccounts` (server-readable, client read-only) hides the account UI
  without touching data if something goes wrong; writes keep working because they are optional.
- **Validation everywhere.** Amount and balance ranges via `Money.MAX_AMOUNT` on client, rules and
  server; account name 1 to 40 chars; at most 20 tracked accounts per user (rule + UI) to bound
  reads inside the offline sync transaction.
- **Privacy.** Hide-amounts also masks the widget and the app-switcher preview (existing App Lock
  path); no account numbers are ever asked for, only a name the user types.
- **Performance budget.** The pull-down animation only touches `graphicsLayer` and the card shape
  per frame; the full-screen view is a lazy list. Target 60 fps on a 4 GB RAM phone, checked with
  a Macrobenchmark frame-timing run and the existing baseline profile if present. No new
  dependencies, so APK size grows only by the new screens (estimated under 100 KB).
- **Observability.** Log non-PII events for setup completed, account count bucket, transfer
  created, sync failures by code, so drift or sync issues show up early in production.
- **Accessibility and locale.** All new strings in resources, amounts through the shared ₹
  formatter, TalkBack labels on the arrow, eye and every account row, large-font layouts tested.

## 13. Questions for Shivam

1. Reuse the Net worth accounts list (recommended) or keep spending accounts separate from it?
2. Allow an account to go negative with a warning (recommended), or block the expense?
3. Credit cards in v1? Recommended later: spending on a card raises the card due instead of
   lowering money, and paying the bill is a transfer.
4. Hide amounts: per device (recommended) or synced across devices? And one eye for everything
   (recommended) or per account?
5. Transfers between accounts in v1 (recommended yes, needed for ATM withdrawals Bank → Cash)?
6. Should setup be forced once for existing users, or only a dismissible card (recommended)?
