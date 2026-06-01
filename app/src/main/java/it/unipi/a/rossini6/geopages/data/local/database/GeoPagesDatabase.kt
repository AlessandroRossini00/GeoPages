package it.unipi.a.rossini6.geopages.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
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
    version = 1,
    exportSchema = false,
)
abstract class GeoPagesDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun diaryDao(): DiaryDao
    abstract fun diaryPageDao(): DiaryPageDao
    abstract fun commentDao(): CommentDao
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        private const val DATABASE_NAME = "geopages.db"

        @Volatile
        private var instance: GeoPagesDatabase? = null

        fun getInstance(context: Context): GeoPagesDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GeoPagesDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
