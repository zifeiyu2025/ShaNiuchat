package com.shaniuchat.android.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.shaniuchat.android.data.local.dao.MessageDao
import com.shaniuchat.android.data.local.dao.SessionDao
import com.shaniuchat.android.data.local.entity.AttachmentEntity
import com.shaniuchat.android.data.local.entity.MessageEntity
import com.shaniuchat.android.data.local.entity.SessionEntity

@Database(
    entities = [
        SessionEntity::class,
        MessageEntity::class,
        AttachmentEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ChatDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao
    abstract fun messageDao(): MessageDao

    companion object {
        fun build(context: Context): ChatDatabase =
            Room.databaseBuilder(context, ChatDatabase::class.java, "chat.db").build()
    }
}
