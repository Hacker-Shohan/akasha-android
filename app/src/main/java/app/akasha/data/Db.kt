package app.akasha.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries WHERE deleted = 0 ORDER BY createdAt DESC")
    fun observeVisible(): Flow<List<Entry>>

    @Query("SELECT * FROM entries")
    suspend fun all(): List<Entry>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun byId(id: String): Entry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: Entry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<Entry>)

}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journals WHERE date = :date")
    suspend fun byDate(date: String): Journal?

    @Query("SELECT * FROM journals")
    suspend fun all(): List<Journal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(journals: List<Journal>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(journal: Journal)

    @Query("DELETE FROM journals WHERE date = :date")
    suspend fun delete(date: String)
}

@Database(entities = [Entry::class, Journal::class], version = 1, exportSchema = false)
abstract class AkashaDb : RoomDatabase() {
    abstract fun entries(): EntryDao
    abstract fun journals(): JournalDao

    companion object {
        @Volatile private var instance: AkashaDb? = null

        fun get(context: Context): AkashaDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AkashaDb::class.java, "akasha.db"
            ).build().also { instance = it }
        }
    }
}
