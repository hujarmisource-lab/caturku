package com.example.data

import com.example.chess.ChessEngine
import com.example.chess.ChessGameState
import com.example.chess.PieceColor
import kotlinx.coroutines.flow.Flow

class SavedGameRepository(private val dao: SavedGameDao) {
  val allSavedGames: Flow<List<SavedGameEntity>> = dao.getAllSavedGames()

  suspend fun saveGame(
    existingId: Long? = null,
    title: String,
    state: ChessGameState,
    aiLevel: Int,
    playerColor: PieceColor,
  ): Long {
    val movesStr = state.moveHistory.joinToString(" ") { it.move.toUci() }
    val entity =
      SavedGameEntity(
        id = existingId ?: 0L,
        title = title.trim().ifEmpty { "Permainan Level $aiLevel" },
        aiLevel = aiLevel,
        playerColor = playerColor.name,
        initialFen = ChessEngine.STANDARD_START_FEN,
        movesUci = movesStr,
        currentFen = state.toFen(),
        moveCount = state.moveHistory.size,
        statusName = state.status.name,
        updatedAt = System.currentTimeMillis(),
      )
    return dao.insertOrUpdate(entity)
  }

  suspend fun loadGame(id: Long): SavedGameEntity? = dao.getSavedGameById(id)

  suspend fun deleteGame(id: Long) = dao.deleteById(id)
}
