package com.invatech.pockit.data.local.database

/*
 * Explicit Room upgrade paths from version 1 through 7.
 * Creates subscription/budget tables without destructive recreation of the existing ledger tables.
 */

object PockitMigrations {
    val FROM_1_TO_2 = object : androidx.room.migration.Migration(1, 2) {
                        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS subscriptions (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountPaise INTEGER NOT NULL, billingCycle TEXT NOT NULL, dueDayOfMonth INTEGER NOT NULL, category TEXT NOT NULL, reminderDaysBefore INTEGER NOT NULL, paymentMethod TEXT NOT NULL, notes TEXT NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, nextDueMillis INTEGER NOT NULL)")
                        }
                    }
    val FROM_2_TO_3 = object : androidx.room.migration.Migration(2, 3) {
                        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS subscriptions (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountPaise INTEGER NOT NULL, billingCycle TEXT NOT NULL, dueDayOfMonth INTEGER NOT NULL, category TEXT NOT NULL, reminderDaysBefore INTEGER NOT NULL, paymentMethod TEXT NOT NULL, notes TEXT NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, nextDueMillis INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS category_budgets (category TEXT NOT NULL PRIMARY KEY, monthlyLimitPaise INTEGER NOT NULL, warningThresholdPercent INTEGER NOT NULL, updatedAtMillis INTEGER NOT NULL)")
                        }
                    }
    val FROM_3_TO_4 = object : androidx.room.migration.Migration(3, 4) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS pending_wallet_entries (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountPaise INTEGER NOT NULL, type TEXT NOT NULL, category TEXT NOT NULL, createdAtMillis INTEGER NOT NULL)")
        }
    }
    val FROM_4_TO_5 = object : androidx.room.migration.Migration(4, 5) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS loans (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, lenderName TEXT NOT NULL, category TEXT NOT NULL, originalAmountPaise INTEGER NOT NULL, outstandingAmountPaise INTEGER NOT NULL, annualInterestRate REAL NOT NULL, processingFeesPaise INTEGER NOT NULL, monthlyEmiPaise INTEGER NOT NULL, startDateMillis INTEGER NOT NULL, tenureMonths INTEGER NOT NULL, firstEmiDateMillis INTEGER NOT NULL, dueDayOfMonth INTEGER NOT NULL, emisPaid INTEGER NOT NULL, interestType TEXT NOT NULL, autoDebitEnabled INTEGER NOT NULL, agreementUri TEXT NOT NULL, notes TEXT NOT NULL, reminderDaysCsv TEXT NOT NULL, status TEXT NOT NULL, createdAtMillis INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS loan_payments (id TEXT NOT NULL PRIMARY KEY, loanId TEXT NOT NULL, amountPaise INTEGER NOT NULL, principalPaise INTEGER NOT NULL, interestPaise INTEGER NOT NULL, paymentType TEXT NOT NULL, paidAtMillis INTEGER NOT NULL, linkedTransactionId TEXT, notes TEXT NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_loan_payments_loanId ON loan_payments(loanId)")
        }
    }
    /** Money accounts: each wallet entry may name the account it used (NULL = Not assigned). */
    val FROM_5_TO_6 = object : androidx.room.migration.Migration(5, 6) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN accountId TEXT")
            db.execSQL("ALTER TABLE pending_wallet_entries ADD COLUMN accountId TEXT")
        }
    }
    val FROM_6_TO_7 = object : androidx.room.migration.Migration(6, 7) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE loan_payments ADD COLUMN walletSyncRequested INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE loan_payments ADD COLUMN walletAccountId TEXT")
        }
    }
    val ALL = arrayOf(FROM_1_TO_2, FROM_2_TO_3, FROM_3_TO_4, FROM_4_TO_5, FROM_5_TO_6, FROM_6_TO_7)
}
