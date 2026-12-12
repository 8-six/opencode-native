package dev.eightsix.opencode.core.datastore.cache

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

/** One cached JSON document, keyed like `sessions/<server>` or `messages/<server>/<session>`. */
@Entity(tableName = "cache")
data class CacheEntry(
    @PrimaryKey val cacheKey: String,
    val json: String,
    val updatedAt: Long,
)

@Dao
interface CacheDao {
    @Query("SELECT json FROM cache WHERE cacheKey = :key")
    suspend fun get(key: String): String?

    @Upsert
    suspend fun put(entry: CacheEntry)

    @Query("DELETE FROM cache WHERE cacheKey LIKE :prefix || '%'")
    suspend fun deletePrefix(prefix: String)
}

@Database(entities = [CacheEntry::class], version = 1, exportSchema = false)
abstract class CacheDb : RoomDatabase() {
    abstract fun dao(): CacheDao
}
