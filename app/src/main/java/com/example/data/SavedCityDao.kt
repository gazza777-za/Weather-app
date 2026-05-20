package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedCityDao {
    @Query("SELECT * FROM saved_cities ORDER BY name ASC")
    fun getAllCities(): Flow<List<SavedCity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCity(city: SavedCity)

    @Delete
    suspend fun deleteCity(city: SavedCity)

    @Query("DELETE FROM saved_cities WHERE latitude = :lat AND longitude = :lng")
    suspend fun deleteCityByCoordinates(lat: Double, lng: Double)

    @Query("SELECT COUNT(*) FROM saved_cities WHERE latitude = :lat AND longitude = :lng")
    suspend fun isCitySaved(lat: Double, lng: Double): Int
}
