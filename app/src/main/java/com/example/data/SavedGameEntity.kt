package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_games")
data class SavedGameEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val aiLevel: Int,
  val playerColor: String, // "WHITE" or "BLACK"
  val initialFen: String,
  val movesUci: String, // Space-separated UCI moves
  val currentFen: String,
  val moveCount: Int,
  val statusName: String,
  val updatedAt: Long = System.currentTimeMillis(),
)
