package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.AiLevels
import com.example.chess.ChessAi
import com.example.chess.ChessEngine
import com.example.chess.ChessGameState
import com.example.chess.ChessMove
import com.example.chess.HintSuggestion
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.data.ChessDatabase
import com.example.data.SavedGameEntity
import com.example.data.SavedGameRepository
import com.example.ui.theme.BoardTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PromotionPrompt(
  val from: Square,
  val to: Square,
  val color: PieceColor,
)

data class ChessUiState(
  val gameState: ChessGameState = ChessEngine.createInitialState(),
  val aiLevel: Int = 4,
  val playerColor: PieceColor = PieceColor.WHITE,
  val selectedSquare: Square? = null,
  val legalMovesForSelected: List<ChessMove> = emptyList(),
  val pendingPromotion: PromotionPrompt? = null,
  val isAiThinking: Boolean = false,
  val isHintLoading: Boolean = false,
  val hint: HintSuggestion? = null,
  val boardTheme: BoardTheme = BoardTheme.EMERALD,
  val activeSaveId: Long? = null,
  val activeSaveTitle: String? = null,
  val showNewGameSheet: Boolean = false,
  val showSaveDialog: Boolean = false,
  val showLoadSheet: Boolean = false,
  val showLevelSheet: Boolean = false,
) {
  val isPlayerTurn: Boolean
    get() = !gameState.status.isGameOver && gameState.turn == playerColor && !isAiThinking

  val canUndo: Boolean
    get() {
      val history = gameState.moveHistory
      if (history.isEmpty()) return false
      if (isAiThinking) return true
      if (playerColor == PieceColor.BLACK && history.size == 1 && history.last().movedPiece.color == PieceColor.WHITE) {
        return false
      }
      return true
    }

  val canHint: Boolean
    get() = isPlayerTurn && !isHintLoading
}

class ChessViewModel(application: Application) : AndroidViewModel(application) {

  private val repository: SavedGameRepository
  private val ai = ChessAi()

  private var aiJob: Job? = null
  private var hintJob: Job? = null

  private val _uiState = MutableStateFlow(ChessUiState())
  val uiState: StateFlow<ChessUiState> = _uiState.asStateFlow()

  val savedGames: StateFlow<List<SavedGameEntity>>

  private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

  init {
    val db = ChessDatabase.getInstance(application)
    repository = SavedGameRepository(db.savedGameDao())
    savedGames =
      repository.allSavedGames.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )
  }

  fun onSquareTapped(square: Square) {
    val current = _uiState.value
    if (!current.isPlayerTurn || current.pendingPromotion != null) return

    val selected = current.selectedSquare
    if (selected == square) {
      _uiState.update { it.copy(selectedSquare = null, legalMovesForSelected = emptyList()) }
      return
    }

    // Check if tapping a legal target square
    val matchingMoves = current.legalMovesForSelected.filter { it.to == square }
    if (matchingMoves.isNotEmpty()) {
      val hasPromotion = matchingMoves.any { it.promotion != null }
      if (hasPromotion) {
        _uiState.update {
          it.copy(
            pendingPromotion = PromotionPrompt(selected!!, square, current.playerColor),
            selectedSquare = null,
            legalMovesForSelected = emptyList(),
          )
        }
      } else {
        executePlayerMove(matchingMoves.first())
      }
      return
    }

    // Otherwise select own piece if present
    val tappedPiece = current.gameState.pieceAt(square)
    if (tappedPiece != null && tappedPiece.color == current.playerColor) {
      val legal = ChessEngine.getLegalMoves(current.gameState, square)
      _uiState.update { it.copy(selectedSquare = square, legalMovesForSelected = legal) }
    } else {
      _uiState.update { it.copy(selectedSquare = null, legalMovesForSelected = emptyList()) }
    }
  }

  fun onPromotionSelected(pieceType: PieceType) {
    val prompt = _uiState.value.pendingPromotion ?: return
    val legal =
      ChessEngine.getLegalMoves(_uiState.value.gameState, prompt.from).firstOrNull {
        it.to == prompt.to && it.promotion == pieceType
      }
    _uiState.update { it.copy(pendingPromotion = null) }
    if (legal != null) {
      executePlayerMove(legal)
    }
  }

  fun dismissPromotion() {
    _uiState.update { it.copy(pendingPromotion = null) }
  }

  private fun executePlayerMove(move: ChessMove) {
    hintJob?.cancel()
    val nextState = ChessEngine.applyMove(_uiState.value.gameState, move)
    _uiState.update {
      it.copy(
        gameState = nextState,
        selectedSquare = null,
        legalMovesForSelected = emptyList(),
        hint = null,
        isHintLoading = false,
      )
    }
    maybeTriggerAiMove()
  }

  private fun maybeTriggerAiMove() {
    val current = _uiState.value
    if (current.gameState.status.isGameOver) return
    if (current.gameState.turn == current.playerColor) return

    aiJob?.cancel()
    aiJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isAiThinking = true) }
        val startMs = System.currentTimeMillis()
        val stateSnapshot = _uiState.value.gameState
        val level = _uiState.value.aiLevel

        val aiMove = withContext(Dispatchers.Default) { ai.findBestMove(stateSnapshot, level) }
        // Brief natural delay on fast shallow moves so moves feel legible
        val elapsed = System.currentTimeMillis() - startMs
        if (elapsed < 280L) delay(280L - elapsed)

        if (aiMove != null) {
          val updated = ChessEngine.applyMove(stateSnapshot, aiMove)
          _uiState.update {
            it.copy(
              gameState = updated,
              isAiThinking = false,
              selectedSquare = null,
              legalMovesForSelected = emptyList(),
              hint = null,
            )
          }
        } else {
          _uiState.update { it.copy(isAiThinking = false) }
        }
      }
  }

  fun undoLastTurn() {
    val current = _uiState.value
    if (!current.canUndo) return

    aiJob?.cancel()
    hintJob?.cancel()

    val history = current.gameState.moveHistory
    val pops =
      when {
        current.isAiThinking -> 1
        history.lastOrNull()?.movedPiece?.color == current.playerColor -> 1
        history.size >= 2 -> 2
        else -> 0
      }

    if (pops <= 0) {
      _uiState.update { it.copy(isAiThinking = false) }
      return
    }

    val remainingUci = history.dropLast(pops).map { it.move.toUci() }
    val restored = ChessEngine.replayFromMoves(ChessEngine.STANDARD_START_FEN, remainingUci)

    _uiState.update {
      it.copy(
        gameState = restored,
        isAiThinking = false,
        isHintLoading = false,
        selectedSquare = null,
        legalMovesForSelected = emptyList(),
        pendingPromotion = null,
        hint = null,
      )
    }
  }

  fun requestHint() {
    val current = _uiState.value
    if (!current.canHint) return

    hintJob?.cancel()
    hintJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isHintLoading = true, hint = null) }
        val stateSnapshot = _uiState.value.gameState
        val suggestion = withContext(Dispatchers.Default) { ai.findHint(stateSnapshot) }
        _uiState.update {
          it.copy(
            isHintLoading = false,
            hint = suggestion,
            selectedSquare = suggestion?.move?.from,
            legalMovesForSelected =
              suggestion?.move?.from?.let { sq -> ChessEngine.getLegalMoves(stateSnapshot, sq) }
                ?: emptyList(),
          )
        }
      }
  }

  fun dismissHint() {
    _uiState.update { it.copy(hint = null) }
  }

  fun startNewGame(aiLevel: Int, playerColor: PieceColor) {
    aiJob?.cancel()
    hintJob?.cancel()
    _uiState.update {
      it.copy(
        gameState = ChessEngine.createInitialState(),
        aiLevel = aiLevel.coerceIn(1, 10),
        playerColor = playerColor,
        selectedSquare = null,
        legalMovesForSelected = emptyList(),
        pendingPromotion = null,
        isAiThinking = false,
        isHintLoading = false,
        hint = null,
        activeSaveId = null,
        activeSaveTitle = null,
        showNewGameSheet = false,
      )
    }
    maybeTriggerAiMove()
  }

  fun restartCurrentGame() {
    val current = _uiState.value
    startNewGame(current.aiLevel, current.playerColor)
  }

  fun updateAiLevel(level: Int) {
    val clamped = level.coerceIn(1, 10)
    _uiState.update { it.copy(aiLevel = clamped, showLevelSheet = false) }
    val info = AiLevels.forLevel(clamped)
    _snackbarMessages.tryEmit("Level AI diubah ke Level $clamped (${info.title})")
  }

  fun setBoardTheme(theme: BoardTheme) {
    _uiState.update { it.copy(boardTheme = theme) }
  }

  fun setShowNewGameSheet(show: Boolean) {
    _uiState.update { it.copy(showNewGameSheet = show) }
  }

  fun setShowLevelSheet(show: Boolean) {
    _uiState.update { it.copy(showLevelSheet = show) }
  }

  fun setShowSaveDialog(show: Boolean) {
    _uiState.update { it.copy(showSaveDialog = show) }
  }

  fun setShowLoadSheet(show: Boolean) {
    _uiState.update { it.copy(showLoadSheet = show) }
  }

  fun saveCurrentGame(title: String, overwriteExisting: Boolean) {
    val current = _uiState.value
    viewModelScope.launch {
      val saveId =
        repository.saveGame(
          existingId = if (overwriteExisting) current.activeSaveId else null,
          title = title,
          state = current.gameState,
          aiLevel = current.aiLevel,
          playerColor = current.playerColor,
        )
      _uiState.update {
        it.copy(
          activeSaveId = saveId,
          activeSaveTitle = title.trim().ifEmpty { "Permainan Level ${current.aiLevel}" },
          showSaveDialog = false,
        )
      }
      _snackbarMessages.tryEmit("Permainan berhasil disimpan")
    }
  }

  fun loadSavedGame(entity: SavedGameEntity) {
    aiJob?.cancel()
    hintJob?.cancel()
    val uciList =
      if (entity.movesUci.isBlank()) emptyList()
      else entity.movesUci.trim().split(Regex("\\s+"))
    val restoredState = ChessEngine.replayFromMoves(entity.initialFen, uciList)
    val loadedColor =
      if (entity.playerColor == PieceColor.BLACK.name) PieceColor.BLACK else PieceColor.WHITE

    _uiState.update {
      it.copy(
        gameState = restoredState,
        aiLevel = entity.aiLevel.coerceIn(1, 10),
        playerColor = loadedColor,
        selectedSquare = null,
        legalMovesForSelected = emptyList(),
        pendingPromotion = null,
        isAiThinking = false,
        isHintLoading = false,
        hint = null,
        activeSaveId = entity.id,
        activeSaveTitle = entity.title,
        showLoadSheet = false,
      )
    }
    _snackbarMessages.tryEmit("Dimuat: ${entity.title}")
    maybeTriggerAiMove()
  }

  fun deleteSavedGame(entity: SavedGameEntity) {
    viewModelScope.launch {
      repository.deleteGame(entity.id)
      if (_uiState.value.activeSaveId == entity.id) {
        _uiState.update { it.copy(activeSaveId = null, activeSaveTitle = null) }
      }
      _snackbarMessages.tryEmit("Simpanan dihapus")
    }
  }
}
