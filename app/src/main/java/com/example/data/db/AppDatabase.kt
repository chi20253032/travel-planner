package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.TravelDao
import com.example.data.models.AiAgentMemory
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.models.GroupShareInvite
import com.example.data.models.Member
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TaxiBooking
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.UserAccount
import com.example.data.models.WishPlace

@Database(
    entities = [
        Member::class,
        UserAccount::class,
        TravelPlan::class,
        OnsenPlan::class,
        ChecklistItem::class,
        TravelBudget::class,
        TravelPhoto::class,
        TimelineItem::class,
        GroupChatMessage::class,
        StickyNote::class,
        RoomAllocation::class,
        FoodPlan::class,
        GroupShareInvite::class,
        WishPlace::class,
        TravelStamp::class,
        ExpenseRecord::class,
        AiAgentMemory::class,
        TaxiBooking::class
    ],
    version = 17,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun travelDao(): TravelDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("bookingNo", "checkIn", "ticketCode", "rainPlan").forEach {
                    db.addColumn("timeline_items", it, "TEXT NOT NULL DEFAULT ''")
                }
                db.addColumn("checklist_items", "assignee", "TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.addColumn("travel_photos", "takenAt", "TEXT NOT NULL DEFAULT ''")
                db.addColumn("travel_photos", "latitude", "REAL")
                db.addColumn("travel_photos", "longitude", "REAL")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.addColumn("timeline_items", "isDone", "INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** A database upgraded from version 1 was already created with the later columns. */
        private fun SupportSQLiteDatabase.addColumn(table: String, name: String, definition: String) {
            val exists = query("PRAGMA table_info(`$table`)").use { rows ->
                val column = rows.getColumnIndexOrThrow("name")
                generateSequence { if (rows.moveToNext()) rows.getString(column) else null }.any { it == name }
            }
            if (!exists) execSQL("ALTER TABLE `$table` ADD COLUMN `$name` $definition")
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.addColumn("timeline_items", "sortOrder", "INTEGER NOT NULL DEFAULT 0")
                db.addColumn("timeline_items", "latitude", "REAL")
                db.addColumn("timeline_items", "longitude", "REAL")
                db.addColumn("timeline_items", "transitNote", "TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.addColumn("travel_plans", "syncId", "TEXT NOT NULL DEFAULT ''")
                db.addColumn("travel_plans", "updatedAt", "INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `travel_plans` SET `syncId` = 'plan_' || `id` || '_' || `timestamp` WHERE `syncId` = ''")
                db.execSQL("UPDATE `travel_plans` SET `updatedAt` = `timestamp` WHERE `updatedAt` = 0")
                db.addColumn("onsen_plans", "bathCountsJson", "TEXT NOT NULL DEFAULT '{}'")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_agent_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `memoryKey` TEXT NOT NULL,
                        `memoryValue` TEXT NOT NULL,
                        `importance` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `taxi_bookings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `travelId` INTEGER NOT NULL,
                        `provider` TEXT NOT NULL,
                        `origin` TEXT NOT NULL,
                        `destination` TEXT NOT NULL,
                        `estimatedFareJpy` INTEGER NOT NULL,
                        `estimatedMinutes` INTEGER NOT NULL,
                        `vehicleType` TEXT NOT NULL,
                        `hasChildSeat` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `deepLinkUrl` TEXT NOT NULL,
                        `webFallbackUrl` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_1_11 = object : Migration(1, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureAllTables(db)
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `travel_stamps` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `travelId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `spotCategory` TEXT NOT NULL,
                        `stampIcon` TEXT NOT NULL,
                        `stampedByName` TEXT NOT NULL,
                        `stampedAtTimestamp` INTEGER NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `memo` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expense_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `travelId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `paidByMember` TEXT NOT NULL,
                        `splitForMembers` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `date` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private fun ensureAllTables(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `members` (`code` TEXT PRIMARY KEY NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `avatar` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `isOnline` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `user_accounts` (`id` TEXT PRIMARY KEY NOT NULL, `username` TEXT NOT NULL, `activeRole` TEXT NOT NULL, `pinCode` TEXT NOT NULL, `avatarEmoji` TEXT NOT NULL, `email` TEXT NOT NULL, `isLoggedIn` INTEGER NOT NULL, `phoneNumber` TEXT NOT NULL, `familyRole` TEXT NOT NULL, `preferences` TEXT NOT NULL, `themeColorHex` TEXT NOT NULL, `isAdmin` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `travel_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `destinations` TEXT NOT NULL, `year` TEXT NOT NULL, `days` TEXT NOT NULL, `transport` TEXT NOT NULL, `accommodation` TEXT NOT NULL, `reservationStatus` TEXT NOT NULL, `memo` TEXT NOT NULL, `startDateString` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `routeJson` TEXT NOT NULL, `homeLocation` TEXT NOT NULL, `syncId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `onsen_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `memberCode` TEXT NOT NULL, `totalTimes` INTEGER NOT NULL, `typeATimes` INTEGER NOT NULL, `typeBTimes` INTEGER NOT NULL, `note` TEXT NOT NULL, `bathCountsJson` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `checklist_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `name` TEXT NOT NULL, `isChecked` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `travel_budgets` (`travelId` INTEGER PRIMARY KEY NOT NULL, `transportCost` INTEGER NOT NULL, `accommodationCost` INTEGER NOT NULL, `foodCost` INTEGER NOT NULL, `souvenirCost` INTEGER NOT NULL, `otherCost` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `travel_photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `photoUri` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `timeline_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `time` TEXT NOT NULL, `activity` TEXT NOT NULL, `note` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL, `transitNote` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `group_chat_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `sender` TEXT NOT NULL, `messageText` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `sticky_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `author` TEXT NOT NULL, `content` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `stickerEmoji` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `room_allocations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `roomNumber` TEXT NOT NULL, `roomName` TEXT NOT NULL, `members` TEXT NOT NULL, `note` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `food_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `mealType` TEXT NOT NULL, `restaurantName` TEXT NOT NULL, `time` TEXT NOT NULL, `isReserved` INTEGER NOT NULL, `note` TEXT NOT NULL, `addressOrLink` TEXT NOT NULL, `cost` INTEGER NOT NULL, `rating` REAL NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `group_share_invites` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `contactEmailOrPhone` TEXT NOT NULL, `invitedRole` TEXT NOT NULL, `permission` TEXT NOT NULL, `status` TEXT NOT NULL, `inviteCode` TEXT NOT NULL, `createdAtTimestamp` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `wish_places` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `area` TEXT NOT NULL, `priority` INTEGER NOT NULL, `isVisited` INTEGER NOT NULL, `note` TEXT NOT NULL, `webUrl` TEXT NOT NULL, `mapUrl` TEXT NOT NULL, `estimatedCost` INTEGER NOT NULL, `createdTimestamp` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `travel_stamps` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `title` TEXT NOT NULL, `spotCategory` TEXT NOT NULL, `stampIcon` TEXT NOT NULL, `stampedByName` TEXT NOT NULL, `stampedAtTimestamp` INTEGER NOT NULL, `colorHex` TEXT NOT NULL, `memo` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `expense_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `title` TEXT NOT NULL, `amount` INTEGER NOT NULL, `paidByMember` TEXT NOT NULL, `splitForMembers` TEXT NOT NULL, `category` TEXT NOT NULL, `date` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `ai_agent_memories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT NOT NULL, `memoryKey` TEXT NOT NULL, `memoryValue` TEXT NOT NULL, `importance` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `taxi_bookings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `provider` TEXT NOT NULL, `origin` TEXT NOT NULL, `destination` TEXT NOT NULL, `estimatedFareJpy` INTEGER NOT NULL, `estimatedMinutes` INTEGER NOT NULL, `vehicleType` TEXT NOT NULL, `hasChildSeat` INTEGER NOT NULL, `status` TEXT NOT NULL, `deepLinkUrl` TEXT NOT NULL, `webFallbackUrl` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "travel_planner_database"
                )
                    .addMigrations(MIGRATION_1_11, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
