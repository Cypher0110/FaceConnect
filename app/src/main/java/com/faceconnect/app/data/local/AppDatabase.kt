package com.faceconnect.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [UserEntity::class, FaceTemplateEntity::class, LikeEntity::class],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
}

/** v5 → v6: new profile fields and likes. Keeps all existing accounts and face templates. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf("status", "workplace", "languages", "interests", "website", "linkedin", "twitter", "youtube")
            .forEach { column -> db.execSQL("ALTER TABLE `users` ADD COLUMN `$column` TEXT") }
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `likes` (`likerId` TEXT NOT NULL, `likedId` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`likerId`, `likedId`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_likes_likedId` ON `likes` (`likedId`)")
    }
}
