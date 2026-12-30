package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val symbol: String,
    val targetBuyPrice: Double? = null,
    val targetSellPrice: Double? = null,
    val note: String = "",
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_candles")
data class CachedCandleEntity(
    @PrimaryKey val cacheKey: String, // e.g., "STOCK_FPT_1D" or "INDEX_VNINDEX_1D"
    val symbol: String,
    val isIndex: Boolean,
    val resolution: String,
    val payloadCsv: String, // lines of t,o,h,l,c,v
    val savedAtMs: Long
)

@Entity(tableName = "saved_reports")
data class SavedReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val symbol: String,
    val companyName: String,
    val headline: String,
    val recommendationName: String,
    val confidenceScore: Int,
    val summary: String,
    val timingAdvice: String,
    val riskLevel: String,
    val entryRange: String,
    val takeProfitRange: String,
    val stopLoss: String,
    val keyFactorsJoined: String,
    val cautionNote: String,
    val generatedAtMs: Long,
    val isPlaceholder: Boolean = true
)

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM watchlist ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlist ORDER BY addedAtMs DESC")
    suspend fun getAll(): List<WatchlistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WatchlistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<WatchlistEntity>)

    @Query("DELETE FROM watchlist WHERE symbol = :symbol")
    suspend fun deleteBySymbol(symbol: String)
}

@Dao
interface CandleCacheDao {
    @Query("SELECT * FROM cached_candles WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun get(cacheKey: String): CachedCandleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedCandleEntity)
}

@Dao
interface SavedReportDao {
    @Query("SELECT * FROM saved_reports ORDER BY generatedAtMs DESC")
    fun observeAll(): Flow<List<SavedReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SavedReportEntity): Long

    @Query("DELETE FROM saved_reports WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [WatchlistEntity::class, CachedCandleEntity::class, SavedReportEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun candleCacheDao(): CandleCacheDao
    abstract fun savedReportDao(): SavedReportDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "entrade_ai.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
