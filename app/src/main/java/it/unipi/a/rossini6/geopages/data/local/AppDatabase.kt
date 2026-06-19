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
    version = 4,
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
/**
 * Funzione di supporto usata da gestisce persistenza locale e stato necessario all uso offline.
 */

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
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

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_diaries_createdBy ON diaries(createdBy)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS diary_pages_new (
                        id TEXT NOT NULL,
                        diaryId TEXT NOT NULL,
                        authorId TEXT NOT NULL,
                        pageDate TEXT NOT NULL,
                        text TEXT NOT NULL,
                        imageUri TEXT,
                        audioUri TEXT,
                        createdAt INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        PRIMARY KEY(id),
                        FOREIGN KEY(diaryId) REFERENCES diaries(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO diary_pages_new (
                        id, diaryId, authorId, pageDate, text, imageUri, audioUri, createdAt, syncStatus
                    )
                    SELECT id, diaryId, authorId, pageDate, text, imageUri, audioUri, createdAt, syncStatus
                    FROM diary_pages
                    WHERE diaryId IN (SELECT id FROM diaries)
                    """.trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TEMP TABLE comments_backup AS
                    SELECT *
                    FROM comments
                    WHERE pageId IN (SELECT id FROM diary_pages_new)
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TEMP TABLE favorites_backup AS
                    SELECT *
                    FROM favorites
                    WHERE pageId IN (SELECT id FROM diary_pages_new)
                    """.trimIndent(),
                )

                db.execSQL("DROP TABLE favorites")
                db.execSQL("DROP TABLE comments")
                db.execSQL("DROP TABLE diary_pages")
                db.execSQL("ALTER TABLE diary_pages_new RENAME TO diary_pages")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_diary_pages_diaryId ON diary_pages(diaryId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_diary_pages_authorId ON diary_pages(authorId)")
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_diary_pages_diaryId_authorId_pageDate
                    ON diary_pages(diaryId, authorId, pageDate)
                    """.trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS comments (
                        id TEXT NOT NULL,
                        pageId TEXT NOT NULL,
                        authorId TEXT NOT NULL,
                        text TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        PRIMARY KEY(id),
                        FOREIGN KEY(pageId) REFERENCES diary_pages(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO comments (
                        id, pageId, authorId, text, createdAt, syncStatus
                    )
                    SELECT id, pageId, authorId, text, createdAt, syncStatus
                    FROM comments_backup
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE comments_backup")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_comments_pageId ON comments(pageId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_comments_authorId ON comments(authorId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS favorites (
                        id TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        pageId TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        PRIMARY KEY(id),
                        FOREIGN KEY(pageId) REFERENCES diary_pages(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO favorites (
                        id, userId, pageId, createdAt, isDeleted, syncStatus
                    )
                    SELECT id, userId, pageId, createdAt, isDeleted, syncStatus
                    FROM favorites_backup
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE favorites_backup")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_favorites_userId ON favorites(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_favorites_pageId ON favorites(pageId)")
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_favorites_userId_pageId
                    ON favorites(userId, pageId)
                    """.trimIndent(),
                )
            }
        }
    }
}
