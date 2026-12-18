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
import com.example.data.model.FoodDatabaseItem
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_foods")
data class CachedFoodEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val name: String,
    val category: String,
    val origin: String,
    val caloriesPer100g: Int,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double,
    val defaultServingG: Int,
    val servingDescription: String,
    val estimated: Boolean,
    val custom: Boolean
) {
    fun toDomain(): FoodDatabaseItem = FoodDatabaseItem(
        id = id,
        ownerId = ownerId,
        name = name,
        category = category,
        origin = origin,
        caloriesPer100g = caloriesPer100g,
        proteinPer100g = proteinPer100g,
        carbsPer100g = carbsPer100g,
        fatPer100g = fatPer100g,
        fiberPer100g = fiberPer100g,
        defaultServingG = defaultServingG,
        servingDescription = servingDescription,
        estimated = estimated,
        custom = custom
    )

    companion object {
        fun fromDomain(item: FoodDatabaseItem): CachedFoodEntity = CachedFoodEntity(
            id = item.id,
            ownerId = item.ownerId,
            name = item.name,
            category = item.category,
            origin = item.origin,
            caloriesPer100g = item.caloriesPer100g,
            proteinPer100g = item.proteinPer100g,
            carbsPer100g = item.carbsPer100g,
            fatPer100g = item.fatPer100g,
            fiberPer100g = item.fiberPer100g,
            defaultServingG = item.defaultServingG,
            servingDescription = item.servingDescription,
            estimated = item.estimated,
            custom = item.custom
        )
    }
}

@Dao
interface CachedFoodDao {
    @Query("SELECT * FROM cached_foods ORDER BY custom DESC, name ASC")
    fun observeAll(): Flow<List<CachedFoodEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedFoodEntity>)

    @Query("DELETE FROM cached_foods WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM cached_foods WHERE custom = 1")
    suspend fun clearCustomFoods()
}

@Database(entities = [CachedFoodEntity::class], version = 1, exportSchema = false)
abstract class AnalystFoodRoomDatabase : RoomDatabase() {
    abstract fun cachedFoodDao(): CachedFoodDao

    companion object {
        @Volatile
        private var INSTANCE: AnalystFoodRoomDatabase? = null

        fun getInstance(context: Context): AnalystFoodRoomDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AnalystFoodRoomDatabase::class.java,
                    "analyst_food_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
