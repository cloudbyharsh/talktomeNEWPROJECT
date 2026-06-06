package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// ─── Places DAO (Room — local Overpass cache) ────────────────────────────────

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places WHERE osmId = :osmId LIMIT 1")
    suspend fun getPlaceByOsmId(osmId: Long): PlaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlace(place: PlaceEntity): Long

    @Query("SELECT * FROM places WHERE id = :id LIMIT 1")
    suspend fun getPlaceById(id: Long): PlaceEntity?

    @Query("SELECT * FROM places WHERE name LIKE :query OR amenity LIKE :query")
    suspend fun searchPlaces(query: String): List<PlaceEntity>
}

// ─── Room database — places cache only ───────────────────────────────────────
// Auth, presence, requests and messages now live in Firebase / Firestore.

@Database(
    entities = [PlaceEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: android.content.Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "talktome_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
