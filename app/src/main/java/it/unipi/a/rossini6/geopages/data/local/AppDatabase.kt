package it.unipi.a.rossini6.geopages.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import it.unipi.a.rossini6.geopages.data.local.dao.CommentDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryPageDao
import it.unipi.a.rossini6.geopages.data.local.dao.FavoriteDao
import it.unipi.a.rossini6.geopages.data.local.dao.UserProfileDao
import it.unipi.a.rossini6.geopages.data.local.entity.CommentEntity
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryEntity
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryPageEntity
import it.unipi.a.rossini6.geopages.data.local.entity.FavoriteEntity
import it.unipi.a.rossini6.geopages.data.local.entity.UserProfileEntity

@Database(
    entities = [
        UserProfileEntity::class,
        DiaryEntity::class,
        DiaryPageEntity::class,
        CommentEntity::class,
        FavoriteEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun diaryDao(): DiaryDao
    abstract fun diaryPageDao(): DiaryPageDao
    abstract fun commentDao(): CommentDao
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        private const val DATABASE_NAME = "geopages.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN fullName TEXT")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN birthDate TEXT")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_user_profiles_username " +
                        "ON user_profiles(username)",
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE diaries ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'",
                )
                db.execSQL(
                    "ALTER TABLE diary_pages ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'",
                )
                db.execSQL(
                    "ALTER TABLE comments ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'",
                )
                db.execSQL(
                    "ALTER TABLE favorites ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE favorites ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'",
                )
            }
        }
    }
}
