package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedGameDao {
  @Query("SELECT * FROM saved_games ORDER BY updatedAt DESC")
  fun getAllSavedGames(): Flow<List<SavedGameEntity>>

  @Query("SELECT * FROM saved_games WHERE id = :id LIMIT 1")
  suspend fun getSavedGameById(id: Long): SavedGameEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOrUpdate(game: SavedGameEntity): Long

  @Query("DELETE FROM saved_games WHERE id = :id")
  suspend fun deleteById(id: Long)
}
