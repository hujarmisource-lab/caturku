package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.AiLevels
import com.example.chess.GameStatus
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.data.SavedGameEntity
import com.example.ui.PromotionPrompt
import com.example.ui.theme.BoardTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun PromotionDialog(
  prompt: PromotionPrompt,
  onSelect: (PieceType) -> Unit,
  onDismiss: () -> Unit,
) {
  val choices =
    listOf(
      PieceType.QUEEN to "Menteri",
      PieceType.ROOK to "Benteng",
      PieceType.BISHOP to "Gajah",
      PieceType.KNIGHT to "Kuda",
    )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(text = "Promosi Pion", style = MaterialTheme.typography.titleLarge)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Pilih bidak pengganti pion Anda:",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          for ((type, label) in choices) {
            Surface(
              modifier =
                Modifier.weight(1f)
                  .testTag("promo_${type.symbol}")
                  .clickable { onSelect(type) },
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Column(
                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                ChessPieceGraphic(
                  piece = Piece(type, prompt.color),
                  modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameBottomSheet(
  currentLevel: Int,
  currentColor: PieceColor,
  currentBoardTheme: BoardTheme,
  onStartNewGame: (Int, PieceColor) -> Unit,
  onRestartCurrent: () -> Unit,
  onSelectBoardTheme: (BoardTheme) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedLevel by remember(currentLevel) { mutableFloatStateOf(currentLevel.toFloat()) }
  var colorChoice by remember(currentColor) { mutableStateOf(currentColor.name) } // WHITE, BLACK, RANDOM

  val levelInt = selectedLevel.roundToInt().coerceIn(1, 10)
  val levelInfo = AiLevels.forLevel(levelInt)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(text = "Pengaturan Permainan", style = MaterialTheme.typography.headlineMedium)

      // Level 1 - 10 Selector
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Level AI: $levelInt — ${levelInfo.title}",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = levelInfo.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = "~${levelInfo.estimatedElo} Elo",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Slider(
            value = selectedLevel,
            onValueChange = { selectedLevel = it },
            valueRange = 1f..10f,
            steps = 8,
            modifier = Modifier.fillMaxWidth().testTag("ai_level_slider"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            for (lv in 1..10) {
              val isChosen = lv == levelInt
              Surface(
                modifier =
                  Modifier.size(28.dp)
                    .clip(CircleShape)
                    .clickable { selectedLevel = lv.toFloat() },
                shape = CircleShape,
                color =
                  if (isChosen) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.surface,
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = lv.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                    color =
                      if (isChosen) MaterialTheme.colorScheme.onPrimary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      // Color Choice
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Pilih Warna Bidak", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val options =
            listOf(
              "WHITE" to "Putih",
              "BLACK" to "Hitam",
              "RANDOM" to "Acak",
            )
          for ((key, label) in options) {
            val active = colorChoice == key
            Surface(
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("color_choice_$key")
                  .clickable { colorChoice = key },
              shape = RoundedCornerShape(12.dp),
              color =
                if (active) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
              border =
                BorderStroke(
                  width = if (active) 1.5.dp else 1.dp,
                  color =
                    if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                ),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (active) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }

      // Board Theme Swatches
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Tema Papan", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          for (theme in BoardTheme.entries) {
            val active = theme == currentBoardTheme
            Surface(
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .clickable { onSelectBoardTheme(theme) },
              shape = RoundedCornerShape(12.dp),
              color =
                if (active) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
              border =
                BorderStroke(
                  width = if (active) 1.5.dp else 1.dp,
                  color =
                    if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Box(
                  modifier =
                    Modifier.size(18.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(theme.darkSquare)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = theme.label,
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onRestartCurrent,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("restart_game_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Ulangi")
        }

        Button(
          onClick = {
            val chosenColor =
              when (colorChoice) {
                "BLACK" -> PieceColor.BLACK
                "RANDOM" -> if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
                else -> PieceColor.WHITE
              }
            onStartNewGame(levelInt, chosenColor)
          },
          modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("start_new_game_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Mulai Baru")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelQuickSheet(
  currentLevel: Int,
  onSelectLevel: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 20.dp),
    ) {
      Text(text = "Pilih Level AI (1–10)", style = MaterialTheme.typography.headlineMedium)
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Atur tingkat kecerdasan komputer kapan saja.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(12.dp))
      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(AiLevels.all) { info ->
          val active = info.level == currentLevel
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .testTag("level_item_${info.level}")
                .clickable { onSelectLevel(info.level) },
            shape = RoundedCornerShape(14.dp),
            color =
              if (active) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                width = if (active) 1.5.dp else 1.dp,
                color =
                  if (active) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = CircleShape,
                color =
                  if (active) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(34.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = info.level.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (active) MaterialTheme.colorScheme.onPrimary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = info.title,
                  style = MaterialTheme.typography.titleMedium,
                  color =
                    if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = info.subtitle,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = "~${info.estimatedElo}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun SaveGameDialog(
  defaultTitle: String,
  hasActiveSave: Boolean,
  onSave: (title: String, overwriteExisting: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var titleText by remember(defaultTitle) { mutableStateOf(defaultTitle) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(imageVector = Icons.Rounded.Bookmark, contentDescription = null)
    },
    title = { Text("Simpan Permainan") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Simpan progres langkah catur ini ke perangkat secara offline.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = titleText,
          onValueChange = { titleText = it },
          label = { Text("Nama Simpanan") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("save_title_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(titleText, hasActiveSave) },
        modifier = Modifier.testTag("confirm_save_button"),
      ) {
        Text(if (hasActiveSave) "Perbarui" else "Simpan")
      }
    },
    dismissButton = {
      Row {
        if (hasActiveSave) {
          TextButton(onClick = { onSave(titleText, false) }) {
            Text("Simpan Baru")
          }
        }
        TextButton(onClick = onDismiss) { Text("Batal") }
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoadGameBottomSheet(
  savedGames: List<SavedGameEntity>,
  boardTheme: BoardTheme,
  onLoadGame: (SavedGameEntity) -> Unit,
  onDeleteGame: (SavedGameEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val dateFormatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID")) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 20.dp),
    ) {
      Text(text = "Muat Permainan Tersimpan", style = MaterialTheme.typography.headlineMedium)
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Lanjutkan pertandingan atau tinjau kembali posisi papan.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(14.dp))

      if (savedGames.isEmpty()) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.FolderOff,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(40.dp),
            )
            Text(
              text = "Belum ada permainan tersimpan",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Tekan tombol Simpan saat bermain untuk menyimpan progres Anda secara offline.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 8.dp),
        ) {
          items(savedGames, key = { it.id }) { item ->
            val levelInfo = AiLevels.forLevel(item.aiLevel)
            val colorText = if (item.playerColor == "BLACK") "Hitam" else "Putih"
            val statusText =
              when (item.statusName) {
                GameStatus.CHECKMATE_WHITE_WINS.name -> "Putih Menang"
                GameStatus.CHECKMATE_BLACK_WINS.name -> "Hitam Menang"
                GameStatus.STALEMATE.name,
                GameStatus.DRAW_INSUFFICIENT_MATERIAL.name,
                GameStatus.DRAW_FIFTY_MOVE.name,
                GameStatus.DRAW_THREEFOLD_REPETITION.name -> "Remis"
                else -> "Berlangsung"
              }

            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .testTag("saved_game_card_${item.id}")
                  .clickable { onLoadGame(item) },
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                MiniChessBoardPreview(
                  fen = item.currentFen,
                  boardTheme = boardTheme,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "Lv.${item.aiLevel} ${levelInfo.title} • $colorText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text =
                      "${(item.moveCount + 1) / 2} langkah • $statusText • ${
                        dateFormatter.format(Date(item.updatedAt))
                      }",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { onDeleteGame(item) },
                  modifier = Modifier.testTag("delete_saved_game_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Hapus simpanan ${item.title}",
                    tint = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        }
      }
      HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    }
  }
}
