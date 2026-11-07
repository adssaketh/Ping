package com.ping.sms.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class, MessageEntity::class, ContactEntity::class, PictureEntity::class,
        SpamSenderEntity::class, SpamLearnedEntity::class, LoadedYearEntity::class, OutboxEntity::class,
    ],
    version = 1,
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

    companion object {
        const val FILE_NAME = "ping.db"

        fun open(context: Context): PingDatabase =
            Room.databaseBuilder(context.applicationContext, PingDatabase::class.java, FILE_NAME)
                // Migrations are added here, one per schema version, and tested against the exported schemas (schemas/).
                .build()
    }
}
