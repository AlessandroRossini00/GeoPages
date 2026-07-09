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

/**
 * Database Room locale dell'app.
 *
 * Room è la sorgente immediata della UI nel flusso offline-first: l'app legge prima da
 * SQLite e lascia ai repository il compito di sincronizzare con Supabase quando possibile.
 * Per questo lo schema locale contiene anche metadati operativi, come `syncStatus`, che non
 * appartengono ai modelli di dominio.
 *
 * @sideEffects crea e migra il database SQLite quando Room apre la connessione
 * @threadSafety gestita da Room; i DAO generati sono sicuri per l'uso da coroutine
 */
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
    /**
     * Espone le operazioni locali sui profili utente.
     *
     * @return DAO generato da Room per leggere e scrivere la tabella `user_profiles`
     * @sideEffects nessuno; l'accesso al DAO non esegue query
     * @threadSafety sicura; Room fornisce implementazioni condivisibili tra coroutine
     */
    abstract fun userProfileDao(): UserProfileDao

    /**
     * Espone le operazioni locali sui diari geolocalizzati.
     *
     * @return DAO generato da Room per leggere, osservare e sincronizzare la tabella `diaries`
     * @sideEffects nessuno; l'accesso al DAO non esegue query
     * @threadSafety sicura; Room fornisce implementazioni condivisibili tra coroutine
     */
    abstract fun diaryDao(): DiaryDao

    /**
     * Espone le operazioni locali sulle pagine dei diari.
     *
     * @return DAO generato da Room per leggere, osservare e sincronizzare la tabella `diary_pages`
     * @sideEffects nessuno; l'accesso al DAO non esegue query
     * @threadSafety sicura; Room fornisce implementazioni condivisibili tra coroutine
     */
    abstract fun diaryPageDao(): DiaryPageDao

    /**
     * Espone le operazioni locali sui commenti delle pagine.
     *
     * @return DAO generato da Room per leggere, osservare e sincronizzare la tabella `comments`
     * @sideEffects nessuno; l'accesso al DAO non esegue query
     * @threadSafety sicura; Room fornisce implementazioni condivisibili tra coroutine
     */
    abstract fun commentDao(): CommentDao

    /**
     * Espone le operazioni locali sui preferiti.
     *
     * @return DAO generato da Room per leggere, osservare e sincronizzare la tabella `favorites`
     * @sideEffects nessuno; l'accesso al DAO non esegue query
     * @threadSafety sicura; Room fornisce implementazioni condivisibili tra coroutine
     */
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        /**
         * Nome del file SQLite locale creato da Room.
         *
         * Deve restare stabile tra versioni dell'app: cambiarlo farebbe creare un database
         * nuovo sul dispositivo, lasciando i dati esistenti nel vecchio file.
         */
        private const val DATABASE_NAME = "geopages.db"

        /**
         * Istanza singleton del database Room.
         *
         * `@Volatile` garantisce che i thread vedano l'istanza pubblicata dopo la creazione,
         * rendendo corretto il double-check usato in `getInstance`.
         */
        @Volatile
        private var instance: AppDatabase? = null

        /**
         * Restituisce l'unica istanza Room usata dall'app.
         *
         * Il doppio controllo con `@Volatile` evita di costruire più database in caso di
         * accessi concorrenti durante l'avvio, mantenendo però il percorso veloce senza lock
         * dopo la prima inizializzazione.
         *
         * @param context contesto Android usato tramite `applicationContext` per evitare leak
         * @return istanza singleton del database Room
         * @sideEffects può creare il file SQLite e applicare le migration registrate
         * @threadSafety sicura; la sezione `synchronized` protegge la creazione dell'istanza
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

        /**
         * Migration dalla prima versione locale allo schema con profilo utente esteso.
         *
         * Resta come oggetto esplicito perché Room deve poter ricostruire il percorso di
         * aggiornamento per installazioni che saltano più versioni dell'app.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            /**
             * Aggiunge i campi profilo introdotti dopo la prima versione locale.
             *
             * L'indice unico su username protegge la coerenza locale prima ancora della
             * futura sincronizzazione remota.
             *
             * @param db database SQLite aperto da Room durante la migration
             * @sideEffects modifica schema e indici del database locale
             */
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN fullName TEXT")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN birthDate TEXT")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_user_profiles_username " +
                        "ON user_profiles(username)",
                )
            }
        }

        /**
         * Migration che introduce i metadati operativi necessari alla sincronizzazione.
         *
         * I dati già presenti vengono marcati `SYNCED` per non trattarli come nuove modifiche
         * locali quando l'utente aggiorna l'app.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            /**
             * Introduce i metadati necessari alla sincronizzazione offline-first.
             *
             * I default `SYNCED` preservano i dati esistenti: i record creati prima della
             * sync vengono considerati già allineati, evitando upload retroattivi non voluti.
             *
             * @param db database SQLite aperto da Room durante la migration
             * @sideEffects aggiunge colonne operative alle tabelle locali
             */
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

        /**
         * Migration che riallinea lo schema locale con relazioni più esplicite.
         *
         * Le tabelle figlie vengono ricostruite per aggiungere foreign key e indici senza
         * perdere i record ancora coerenti con le relazioni padre.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            /**
             * Ricostruisce le tabelle figlie per introdurre foreign key e indici.
             *
             * SQLite non permette di aggiungere foreign key complete con un semplice
             * `ALTER TABLE`, quindi la migration crea nuove tabelle, copia solo righe
             * ancora coerenti e poi sostituisce le vecchie strutture.
             *
             * @param db database SQLite aperto da Room durante la migration
             * @sideEffects ricrea tabelle e indici preservando solo dati con relazioni valide
             */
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
