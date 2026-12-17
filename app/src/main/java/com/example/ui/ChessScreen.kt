package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chess.AiLevels
import com.example.chess.GameStatus
import com.example.chess.MoveRecord
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPieceGraphic
import com.example.ui.components.LevelQuickSheet
import com.example.ui.components.LoadGameBottomSheet
import com.example.ui.components.NewGameBottomSheet
import com.example.ui.components.PromotionDialog
import com.example.ui.components.SaveGameDialog

@Composable
fun ChessScreen(viewModel: ChessViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val savedGames by viewModel.savedGames.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(Unit) {
    viewModel.snackbarMessages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val aiColor = uiState.playerColor.opposite()
  val levelInfo = AiLevels.forLevel(uiState.aiLevel)

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.navigationBarsPadding(),
      )
    },
    topBar = {
      TopStudioBar(
        aiLevel = uiState.aiLevel,
        levelTitle = levelInfo.title,
        activeSaveTitle = uiState.activeSaveTitle,
        onLevelClick = { viewModel.setShowLevelSheet(true) },
        onSettingsClick = { viewModel.setShowNewGameSheet(true) },
      )
    },
    bottomBar = {
      BottomActionBar(
        canUndo = uiState.canUndo,
        canHint = uiState.canHint,
        isHintLoading = uiState.isHintLoading,
        onUndo = viewModel::undoLastTurn,
        onHint = viewModel::requestHint,
        onSave = { viewModel.setShowSaveDialog(true) },
        onLoad = { viewModel.setShowLoadSheet(true) },
        onNewGame = { viewModel.setShowNewGameSheet(true) },
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.background,
                  MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f),
                  MaterialTheme.colorScheme.background,
                )
            )
          )
          .padding(innerPadding)
    ) {
      val isWide = maxWidth >= 700.dp

      if (isWide) {
        Row(
          modifier =
            Modifier.fillMaxSize()
              .padding(horizontal = 20.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(20.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.Center,
          ) {
            ChessBoardView(
              gameState = uiState.gameState,
              playerColor = uiState.playerColor,
              selectedSquare = uiState.selectedSquare,
              legalMoves = uiState.legalMovesForSelected,
              hint = uiState.hint,
              boardTheme = uiState.boardTheme,
              onSquareTapped = viewModel::onSquareTapped,
              modifier = Modifier.widthIn(max = 520.dp),
            )
          }

          Column(
            modifier =
              Modifier.weight(0.85f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            PlayerHudCard(
              name = "Komputer • Lv.${uiState.aiLevel}",
              subtitle = levelInfo.title,
              pieceColor = aiColor,
              isAi = true,
              isActiveTurn = !uiState.gameState.status.isGameOver && uiState.gameState.turn == aiColor,
              isThinking = uiState.isAiThinking,
              capturedPieces = uiState.gameState.capturedPiecesBy(aiColor),
              materialAdv = uiState.gameState.materialAdvantage(aiColor),
            )

            MoveHistoryStrip(moveHistory = uiState.gameState.moveHistory)

            StatusAndHintArea(
              uiState = uiState,
              onDismissHint = viewModel::dismissHint,
              onRestart = viewModel::restartCurrentGame,
              onUndo = viewModel::undoLastTurn,
              onChangeLevel = { viewModel.setShowLevelSheet(true) },
            )

            PlayerHudCard(
              name = "Anda",
              subtitle = if (uiState.playerColor == PieceColor.WHITE) "Bidak Putih" else "Bidak Hitam",
              pieceColor = uiState.playerColor,
              isAi = false,
              isActiveTurn = !uiState.gameState.status.isGameOver && uiState.gameState.turn == uiState.playerColor,
              isThinking = false,
              capturedPieces = uiState.gameState.capturedPiecesBy(uiState.playerColor),
              materialAdv = uiState.gameState.materialAdvantage(uiState.playerColor),
            )
          }
        }
      } else {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 14.dp, vertical = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(
            modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            MoveHistoryStrip(moveHistory = uiState.gameState.moveHistory)

            PlayerHudCard(
              name = "Komputer • Lv.${uiState.aiLevel}",
              subtitle = levelInfo.title,
              pieceColor = aiColor,
              isAi = true,
              isActiveTurn = !uiState.gameState.status.isGameOver && uiState.gameState.turn == aiColor,
              isThinking = uiState.isAiThinking,
              capturedPieces = uiState.gameState.capturedPiecesBy(aiColor),
              materialAdv = uiState.gameState.materialAdvantage(aiColor),
            )

            ChessBoardView(
              gameState = uiState.gameState,
              playerColor = uiState.playerColor,
              selectedSquare = uiState.selectedSquare,
              legalMoves = uiState.legalMovesForSelected,
              hint = uiState.hint,
              boardTheme = uiState.boardTheme,
              onSquareTapped = viewModel::onSquareTapped,
              modifier = Modifier.fillMaxWidth(),
            )

            PlayerHudCard(
              name = "Anda",
              subtitle = if (uiState.playerColor == PieceColor.WHITE) "Bidak Putih" else "Bidak Hitam",
              pieceColor = uiState.playerColor,
              isAi = false,
              isActiveTurn = !uiState.gameState.status.isGameOver && uiState.gameState.turn == uiState.playerColor,
              isThinking = false,
              capturedPieces = uiState.gameState.capturedPiecesBy(uiState.playerColor),
              materialAdv = uiState.gameState.materialAdvantage(uiState.playerColor),
            )

            StatusAndHintArea(
              uiState = uiState,
              onDismissHint = viewModel::dismissHint,
              onRestart = viewModel::restartCurrentGame,
              onUndo = viewModel::undoLastTurn,
              onChangeLevel = { viewModel.setShowLevelSheet(true) },
            )
          }
        }
      }
    }
  }

  // Dialogs & Bottom Sheets
  uiState.pendingPromotion?.let { prompt ->
    PromotionDialog(
      prompt = prompt,
      onSelect = viewModel::onPromotionSelected,
      onDismiss = viewModel::dismissPromotion,
    )
  }

  if (uiState.showNewGameSheet) {
    NewGameBottomSheet(
      currentLevel = uiState.aiLevel,
      currentColor = uiState.playerColor,
      currentBoardTheme = uiState.boardTheme,
      onStartNewGame = viewModel::startNewGame,
      onRestartCurrent = viewModel::restartCurrentGame,
      onSelectBoardTheme = viewModel::setBoardTheme,
      onDismiss = { viewModel.setShowNewGameSheet(false) },
    )
  }

  if (uiState.showLevelSheet) {
    LevelQuickSheet(
      currentLevel = uiState.aiLevel,
      onSelectLevel = viewModel::updateAiLevel,
      onDismiss = { viewModel.setShowLevelSheet(false) },
    )
  }

  if (uiState.showSaveDialog) {
    val fullMoves = (uiState.gameState.moveHistory.size + 1) / 2
    val defaultName =
      uiState.activeSaveTitle ?: "Catur Lv.${uiState.aiLevel} • Langkah $fullMoves"
    SaveGameDialog(
      defaultTitle = defaultName,
      hasActiveSave = uiState.activeSaveId != null,
      onSave = viewModel::saveCurrentGame,
      onDismiss = { viewModel.setShowSaveDialog(false) },
    )
  }

  if (uiState.showLoadSheet) {
    LoadGameBottomSheet(
      savedGames = savedGames,
      boardTheme = uiState.boardTheme,
      onLoadGame = viewModel::loadSavedGame,
      onDeleteGame = viewModel::deleteSavedGame,
      onDismiss = { viewModel.setShowLoadSheet(false) },
    )
  }
}

@Composable
private fun TopStudioBar(
  aiLevel: Int,
  levelTitle: String,
  activeSaveTitle: String?,
  onLevelClick: () -> Unit,
  onSettingsClick: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
    tonalElevation = 2.dp,
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Catur Pro",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (!activeSaveTitle.isNullOrBlank()) {
          Text(
            text = activeSaveTitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Surface(
        modifier =
          Modifier.heightIn(min = 40.dp)
            .clip(RoundedCornerShape(20.dp))
            .testTag("level_badge_button")
            .clickable(onClick = onLevelClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Lv.$aiLevel • $levelTitle",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      Spacer(modifier = Modifier.width(4.dp))

      IconButton(
        onClick = onSettingsClick,
        modifier = Modifier.testTag("top_settings_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Tune,
          contentDescription = "Pengaturan permainan",
          tint = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun PlayerHudCard(
  name: String,
  subtitle: String,
  pieceColor: PieceColor,
  isAi: Boolean,
  isActiveTurn: Boolean,
  isThinking: Boolean,
  capturedPieces: List<Piece>,
  materialAdv: Int,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color =
      if (isActiveTurn) MaterialTheme.colorScheme.surface
      else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f),
    border =
      BorderStroke(
        width = if (isActiveTurn) 1.5.dp else 1.dp,
        color =
          if (isActiveTurn) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Avatar badge
      Surface(
        modifier = Modifier.size(36.dp),
        shape = RoundedCornerShape(10.dp),
        color =
          if (pieceColor == PieceColor.WHITE) Color(0xFFFAF6ED)
          else Color(0xFF20262E),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Box(contentAlignment = Alignment.Center) {
          if (isAi) {
            Icon(
              imageVector = Icons.Rounded.SmartToy,
              contentDescription = null,
              tint = if (pieceColor == PieceColor.WHITE) Color(0xFF1D232A) else Color(0xFFFAF6ED),
              modifier = Modifier.size(20.dp),
            )
          } else {
            Box(
              modifier =
                Modifier.size(16.dp)
                  .clip(CircleShape)
                  .background(
                    if (pieceColor == PieceColor.WHITE) Color(0xFF1D232A)
                    else Color(0xFFFAF6ED)
                  )
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (isActiveTurn) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
              modifier =
                Modifier.size(8.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary)
            )
          }
        }
        Text(
          text = if (isThinking) "Komputer sedang berpikir..." else subtitle,
          style = MaterialTheme.typography.labelSmall,
          color =
            if (isThinking) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (isThinking) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = MaterialTheme.colorScheme.primary,
        )
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy((-4).dp),
        ) {
          capturedPieces.take(8).forEach { cap ->
            ChessPieceGraphic(piece = cap, modifier = Modifier.size(20.dp))
          }
          if (capturedPieces.size > 8) {
            Text(
              text = "+${capturedPieces.size - 8}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(start = 6.dp),
            )
          }
          if (materialAdv > 0) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Text(
                text = "+$materialAdv",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MoveHistoryStrip(moveHistory: List<MoveRecord>) {
  val listState = rememberLazyListState()
  val movePairs =
    remember(moveHistory) {
      moveHistory.chunked(2).mapIndexed { index, pair ->
        val moveNum = index + 1
        val whiteSan = pair[0].san
        val blackSan = pair.getOrNull(1)?.san
        Triple(moveNum, whiteSan, blackSan)
      }
    }

  LaunchedEffect(movePairs.size) {
    if (movePairs.isNotEmpty()) {
      listState.animateScrollToItem(movePairs.lastIndex)
    }
  }

  Surface(
    modifier = Modifier.fillMaxWidth().height(38.dp),
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    if (movePairs.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        Text(
          text = "Ketuk bidak untuk memulai langkah pertama",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      LazyRow(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        itemsIndexed(movePairs) { idx, (num, wSan, bSan) ->
          val isLatest = idx == movePairs.lastIndex
          Surface(
            shape = RoundedCornerShape(6.dp),
            color =
              if (isLatest) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
              else Color.Transparent,
          ) {
            Text(
              text = if (bSan != null) "$num. $wSan $bSan" else "$num. $wSan",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (isLatest) FontWeight.Bold else FontWeight.Medium,
              color =
                if (isLatest) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StatusAndHintArea(
  uiState: ChessUiState,
  onDismissHint: () -> Unit,
  onRestart: () -> Unit,
  onUndo: () -> Unit,
  onChangeLevel: () -> Unit,
) {
  val status = uiState.gameState.status

  // Game Over Card
  AnimatedVisibility(visible = status.isGameOver, enter = fadeIn(), exit = fadeOut()) {
    val (title, desc) =
      when (status) {
        GameStatus.CHECKMATE_WHITE_WINS ->
          if (uiState.playerColor == PieceColor.WHITE) {
            "Skakmat! Anda Menang" to "Selamat, Anda menaklukkan AI Level ${uiState.aiLevel}."
          } else {
            "Skakmat! Komputer Menang" to "AI Level ${uiState.aiLevel} memenangkan pertandingan ini."
          }
        GameStatus.CHECKMATE_BLACK_WINS ->
          if (uiState.playerColor == PieceColor.BLACK) {
            "Skakmat! Anda Menang" to "Selamat, Anda menaklukkan AI Level ${uiState.aiLevel}."
          } else {
            "Skakmat! Komputer Menang" to "AI Level ${uiState.aiLevel} memenangkan pertandingan ini."
          }
        GameStatus.STALEMATE -> "Pat! Permainan Remis" to "Tidak ada langkah legal tersisa."
        GameStatus.DRAW_INSUFFICIENT_MATERIAL ->
          "Remis" to "Bidak di papan tidak cukup untuk melakukan skakmat."
        GameStatus.DRAW_FIFTY_MOVE ->
          "Remis" to "Aturan 50 langkah tanpa gerakan pion atau pemakanan."
        GameStatus.DRAW_THREEFOLD_REPETITION ->
          "Remis" to "Posisi papan yang sama terulang tiga kali."
        GameStatus.ONGOING -> "" to ""
      }

    Surface(
      modifier = Modifier.fillMaxWidth().testTag("game_over_card"),
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.tertiaryContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.EmojiEvents,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
              text = desc,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onRestart,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("play_again_button"),
          ) {
            Text("Main Lagi")
          }
          OutlinedButton(
            onClick = onUndo,
            enabled = uiState.canUndo,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Undo")
          }
          OutlinedButton(
            onClick = onChangeLevel,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Level")
          }
        }
      }
    }
  }

  // Active Hint Banner
  AnimatedVisibility(visible = uiState.hint != null && !status.isGameOver, enter = fadeIn(), exit = fadeOut()) {
    uiState.hint?.let { suggestion ->
      Surface(
        modifier = Modifier.fillMaxWidth().testTag("hint_banner"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      ) {
        Row(
          modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Lightbulb,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                "Saran: ${suggestion.san} (${suggestion.move.from.toAlgebraic()} → ${suggestion.move.to.toAlgebraic()})",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text = suggestion.evalText,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
          }
          IconButton(onClick = onDismissHint) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Tutup petunjuk",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }
    }
  }

  // In-check alert pill
  AnimatedVisibility(
    visible = !status.isGameOver && uiState.gameState.inCheckColor != null && uiState.hint == null,
    enter = fadeIn(),
    exit = fadeOut(),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
    ) {
      val checkedWho =
        if (uiState.gameState.inCheckColor == uiState.playerColor) "Raja Anda sedang dalam posisi Skak!"
        else "Raja Komputer dalam posisi Skak!"
      Text(
        text = checkedWho,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      )
    }
  }
}

@Composable
private fun BottomActionBar(
  canUndo: Boolean,
  canHint: Boolean,
  isHintLoading: Boolean,
  onUndo: () -> Unit,
  onHint: () -> Unit,
  onSave: () -> Unit,
  onLoad: () -> Unit,
  onNewGame: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 4.dp,
    shadowElevation = 6.dp,
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 6.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BottomActionButton(
        icon = Icons.AutoMirrored.Rounded.Undo,
        label = "Undo",
        enabled = canUndo,
        testTag = "action_undo",
        onClick = onUndo,
        modifier = Modifier.weight(1f),
      )
      BottomActionButton(
        icon = Icons.Rounded.Lightbulb,
        label = if (isHintLoading) "Analisis" else "Petunjuk",
        enabled = canHint,
        isLoading = isHintLoading,
        testTag = "action_hint",
        onClick = onHint,
        modifier = Modifier.weight(1f),
      )
      BottomActionButton(
        icon = Icons.Rounded.Save,
        label = "Simpan",
        enabled = true,
        testTag = "action_save",
        onClick = onSave,
        modifier = Modifier.weight(1f),
      )
      BottomActionButton(
        icon = Icons.Rounded.FolderOpen,
        label = "Muat",
        enabled = true,
        testTag = "action_load",
        onClick = onLoad,
        modifier = Modifier.weight(1f),
      )
      BottomActionButton(
        icon = Icons.Rounded.Add,
        label = "Baru",
        enabled = true,
        testTag = "action_new_game",
        onClick = onNewGame,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun BottomActionButton(
  icon: ImageVector,
  label: String,
  enabled: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isLoading: Boolean = false,
) {
  Column(
    modifier =
      modifier
        .heightIn(min = 52.dp)
        .clip(RoundedCornerShape(12.dp))
        .testTag(testTag)
        .clickable(enabled = enabled, onClick = onClick)
        .alpha(if (enabled || isLoading) 1f else 0.38f)
        .padding(vertical = 6.dp, horizontal = 2.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(22.dp),
        strokeWidth = 2.2.dp,
        color = MaterialTheme.colorScheme.primary,
      )
    } else {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp),
      )
    }
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
