package com.ping.sms.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class, MessageEntity::class, ContactEntity::class, PictureEntity::class,
        SpamSenderEntity::class, SpamLearnedEntity::class, LoadedYearEntity::class, OutboxEntity::class,
        TrashEntity::class, ReminderHiddenEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class PingDatabase : RoomDatabase() {
    abstract fun conversations(): ConversationDao
    abstract fun messages(): MessageDao
    abstract fun contacts(): ContactDao
    abstract fun pictures(): PictureDao
    abstract fun spam(): SpamDao
    abstract fun loadedYears(): LoadedYearDao
    abstract fun outbox(): OutboxDao
    abstract fun trash(): TrashDao
    abstract fun reminders(): ReminderDao

    companion object {
        const val FILE_NAME = "ping.db"

        fun open(context: Context): PingDatabase =
            Room.databaseBuilder(context.applicationContext, PingDatabase::class.java, FILE_NAME)
                // Migrations are added here, one per schema version, and tested against the exported schemas (schemas/).
                .addMigrations(MIGRATION_1_2)
                .build()

        /** v2: the recycle bin and the hidden reminders. Both are new tables, so nothing existing changes. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `trash_message` (`id` TEXT NOT NULL, `address` TEXT NOT NULL, `body` TEXT NOT NULL, `date` INTEGER NOT NULL, `isSent` INTEGER NOT NULL, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `reminder_hidden` (`key` TEXT NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`key`))")
            }
        }
    }
}
