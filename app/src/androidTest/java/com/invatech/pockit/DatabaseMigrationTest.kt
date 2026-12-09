package com.invatech.pockit

/*
 * Device instrumentation checks for supported Room migration paths and schema compatibility.
 */
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.invatech.pockit.data.local.database.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*

class DatabaseMigrationTest {
    @Test fun versionTwoUpgradeKeepsWalletEntries() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration_" + java.util.UUID.randomUUID().toString()
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val sqlite = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null)
        sqlite.execSQL("""CREATE TABLE IF NOT EXISTS `spaces` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `emoji` TEXT NOT NULL, `themeIndex` INTEGER NOT NULL, `inviteCode` TEXT NOT NULL, `members` TEXT NOT NULL, `createdBy` TEXT NOT NULL, `type` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))""")
        sqlite.execSQL("""CREATE TABLE IF NOT EXISTS `space_expenses` (`id` TEXT NOT NULL, `spaceId` TEXT NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `paidById` TEXT NOT NULL, `shares` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `isSettlement` INTEGER NOT NULL, `isConfirmed` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))""")
        sqlite.execSQL("""CREATE TABLE IF NOT EXISTS `wallet_transactions` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `type` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))""")
        sqlite.execSQL("""CREATE TABLE IF NOT EXISTS `friends` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `email` TEXT NOT NULL, `phone` TEXT NOT NULL, `avatarEmoji` TEXT NOT NULL, `note` TEXT NOT NULL, `friendshipId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))""")
        sqlite.execSQL("""CREATE TABLE IF NOT EXISTS `friend_transactions` (`id` TEXT NOT NULL, `friendId` TEXT NOT NULL, `amount` REAL NOT NULL, `direction` TEXT NOT NULL, `description` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `note` TEXT, `payerId` TEXT, `creatorId` TEXT NOT NULL, `status` TEXT NOT NULL, PRIMARY KEY(`id`))""")
        sqlite.execSQL("""CREATE TABLE IF NOT EXISTS `notifications` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `type` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `isRead` INTEGER NOT NULL, `targetId` TEXT, PRIMARY KEY(`id`))""")

        sqlite.execSQL("INSERT INTO wallet_transactions (id,title,amountPaise,type,category,createdAtMillis) VALUES ('kept','Lunch',29,'EXPENSE','Food',123456)")
        sqlite.version = 2
        sqlite.close()
        val db = Room.databaseBuilder(context, PockitDatabase::class.java, name).addMigrations(*PockitMigrations.ALL).build()
        try {
            assertEquals(29L, db.walletDao().getTransactionById("kept")?.amountPaise)
            assertTrue(db.budgetDao().getAllBudgets().isEmpty())
            assertTrue(db.pendingWalletDao().all().isEmpty())
            db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM subscriptions").use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals(0, cursor.getInt(0)) }
        } finally { db.close(); context.deleteDatabase(name) }
    }

    /** v5 -> v6 adds a nullable accountId to wallet rows and queued entries; existing rows stay Not assigned. */
    @Test fun versionFiveUpgradeAddsAccountIdAndKeepsRows() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration5_" + java.util.UUID.randomUUID().toString()
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        // Build a real v5 database from the exported schema's statements, then downgrade the version marker.
        val v5 = Room.databaseBuilder(context, PockitDatabase::class.java, name).addMigrations(*PockitMigrations.ALL).build()
        v5.openHelper.writableDatabase.apply {
            execSQL("DROP TABLE wallet_transactions")
            execSQL("CREATE TABLE wallet_transactions (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountPaise INTEGER NOT NULL, type TEXT NOT NULL, category TEXT NOT NULL, createdAtMillis INTEGER NOT NULL)")
            execSQL("DROP TABLE pending_wallet_entries")
            execSQL("CREATE TABLE pending_wallet_entries (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountPaise INTEGER NOT NULL, type TEXT NOT NULL, category TEXT NOT NULL, createdAtMillis INTEGER NOT NULL)")
            execSQL("DROP TABLE loan_payments")
            execSQL("CREATE TABLE loan_payments (id TEXT NOT NULL PRIMARY KEY, loanId TEXT NOT NULL, amountPaise INTEGER NOT NULL, principalPaise INTEGER NOT NULL, interestPaise INTEGER NOT NULL, paymentType TEXT NOT NULL, paidAtMillis INTEGER NOT NULL, linkedTransactionId TEXT, notes TEXT NOT NULL)")
            execSQL("CREATE INDEX IF NOT EXISTS index_loan_payments_loanId ON loan_payments(loanId)")
            execSQL("INSERT INTO loans VALUES ('loan-old','Old loan','Bank','Home',10000,5000,10,0,500,1,12,1,1,1,'REDUCING',0,'','','7,3,1,0','ACTIVE',1)")
            execSQL("INSERT INTO loan_payments VALUES ('payment-old','loan-old',1000,900,100,'FULL',2,'','old')")
            execSQL("INSERT INTO wallet_transactions VALUES ('old','Lunch',2900,'EXPENSE','Food',123456)")
            execSQL("INSERT INTO pending_wallet_entries VALUES ('queued','Tea',1500,'EXPENSE','Food',123457)")
            execSQL("DELETE FROM room_master_table")
            version = 5
        }
        v5.close()
        val db = Room.databaseBuilder(context, PockitDatabase::class.java, name).addMigrations(*PockitMigrations.ALL).build()
        try {
            val row = db.walletDao().getTransactionById("old")
            assertEquals(2900L, row?.amountPaise)
            assertNull(row?.accountId)
            assertNull(db.pendingWalletDao().all().single().accountId)
            val oldPayment = db.loanDao().getPayment("payment-old")
            assertEquals(1000L, oldPayment?.amountPaise)
            assertEquals(false, oldPayment?.walletSyncRequested)
            db.pendingWalletDao().insert(com.invatech.pockit.data.local.entity.PendingWalletEntry("new", "Bus", 500, com.invatech.pockit.ui.home.model.WalletTransactionType.EXPENSE, "Travel", 1L, "acct_1234567890abcdef"))
            assertEquals("acct_1234567890abcdef", db.pendingWalletDao().all().first { it.id == "new" }.accountId)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
