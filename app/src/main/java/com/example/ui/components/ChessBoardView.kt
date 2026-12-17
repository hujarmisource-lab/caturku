package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.ChessEngine
import com.example.chess.ChessGameState
import com.example.chess.ChessMove
import com.example.chess.HintSuggestion
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.ui.theme.BoardTheme
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChessBoardView(
  gameState: ChessGameState,
  playerColor: PieceColor,
  selectedSquare: Square?,
  legalMoves: List<ChessMove>,
  hint: HintSuggestion?,
  boardTheme: BoardTheme,
  onSquareTapped: (Square) -> Unit,
  modifier: Modifier = Modifier,
) {
  val flipped = playerColor == PieceColor.BLACK
  val lastMove = gameState.moveHistory.lastOrNull()?.move
  val legalTargetMap = remember(legalMoves) { legalMoves.associateBy { it.to } }

  Surface(
    modifier = modifier.aspectRatio(1f),
    shape = RoundedCornerShape(12.dp),
    shadowElevation = 6.dp,
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))) {
      Column(modifier = Modifier.fillMaxSize()) {
        for (visualRow in 0 until 8) {
          val boardRow = if (flipped) 7 - visualRow else visualRow
          Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            for (visualCol in 0 until 8) {
              val boardCol = if (flipped) 7 - visualCol else visualCol
              val square = Square(boardRow, boardCol)
              val piece = gameState.pieceAt(square)
              val isLight = (boardRow + boardCol) % 2 == 0

              val isSelected = selectedSquare == square
              val isLastMove = lastMove != null && (lastMove.from == square || lastMove.to == square)
              val isHintSquare =
                hint != null && (hint.move.from == square || hint.move.to == square)
              val isKingInCheck =
                piece != null &&
                  piece.type == PieceType.KING &&
                  piece.color == gameState.inCheckColor

              val baseColor =
                when {
                  isSelected -> boardTheme.selectedSquare
                  isLastMove ->
                    if (isLight) boardTheme.lastMoveLight else boardTheme.lastMoveDark
                  else -> if (isLight) boardTheme.lightSquare else boardTheme.darkSquare
                }

              val animatedBg by animateColorAsState(
                targetValue = baseColor,
                animationSpec = tween(160),
                label = "squareColor",
              )

              val legalMove = legalTargetMap[square]
              val isCaptureTarget =
                legalMove != null && (piece != null || legalMove.isEnPassant)

              val coordColor = if (isLight) boardTheme.coordOnLight else boardTheme.coordOnDark
              val pieceDesc =
                if (piece != null) {
                  "${colorLabel(piece.color)} ${pieceLabel(piece.type)} di ${square.toAlgebraic()}"
                } else {
                  "Petak ${square.toAlgebraic()}"
                }

              Box(
                modifier =
                  Modifier.weight(1f)
                    .fillMaxHeight()
                    .background(animatedBg)
                    .then(
                      if (isHintSquare) {
                        Modifier.border(2.5.dp, boardTheme.hintHighlight)
                      } else Modifier
                    )
                    .testTag("board_square_${square.toAlgebraic()}")
                    .semantics { contentDescription = pieceDesc }
                    .clickable { onSquareTapped(square) },
                contentAlignment = Alignment.Center,
              ) {
                // King in check radial glow
                if (isKingInCheck) {
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                      brush =
                        Brush.radialGradient(
                          colors =
                            listOf(
                              boardTheme.checkGlow.copy(alpha = 0.85f),
                              boardTheme.checkGlow.copy(alpha = 0.0f),
                            )
                        )
                    )
                  }
                }

                // Rank label on left edge
                if (visualCol == 0) {
                  Text(
                    text = (8 - boardRow).toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = coordColor.copy(alpha = 0.85f),
                    modifier =
                      Modifier.align(Alignment.TopStart).padding(start = 3.dp, top = 1.dp),
                  )
                }

                // File label on bottom edge
                if (visualRow == 7) {
                  Text(
                    text = ('a' + boardCol).toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = coordColor.copy(alpha = 0.85f),
                    modifier =
                      Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
                  )
                }

                // Piece graphic
                if (piece != null) {
                  ChessPieceGraphic(
                    piece = piece,
                    modifier = Modifier.fillMaxSize(0.84f),
                  )
                }

                // Legal move indicator
                if (legalMove != null) {
                  val indicatorColor = Color(0xFF14191F).copy(alpha = 0.24f)
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    if (isCaptureTarget) {
                      drawCircle(
                        color = indicatorColor,
                        radius = size.minDimension * 0.43f,
                        style =
                          androidx.compose.ui.graphics.drawscope.Stroke(
                            width = size.minDimension * 0.085f
                          ),
                      )
                    } else {
                      drawCircle(
                        color = indicatorColor,
                        radius = size.minDimension * 0.16f,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Hint arrow overlay
      if (hint != null) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cellSize = size.width / 8f
          fun centerOf(sq: Square): Offset {
            val vr = if (flipped) 7 - sq.row else sq.row
            val vc = if (flipped) 7 - sq.col else sq.col
            return Offset((vc + 0.5f) * cellSize, (vr + 0.5f) * cellSize)
          }

          val start = centerOf(hint.move.from)
          val end = centerOf(hint.move.to)
          val dx = end.x - start.x
          val dy = end.y - start.y
          val angle = atan2(dy, dx)
          val headLen = cellSize * 0.34f
          val lineEnd =
            Offset(
              end.x - cos(angle) * (headLen * 0.65f),
              end.y - sin(angle) * (headLen * 0.65f),
            )

          val arrowColor = boardTheme.hintHighlight.copy(alpha = 0.88f)
          drawLine(
            color = arrowColor,
            start = start,
            end = lineEnd,
            strokeWidth = cellSize * 0.16f,
            cap = StrokeCap.Round,
          )

          val leftWing =
            Offset(
              end.x - headLen * cos(angle - 0.52f),
              end.y - headLen * sin(angle - 0.52f),
            )
          val rightWing =
            Offset(
              end.x - headLen * cos(angle + 0.52f),
              end.y - headLen * sin(angle + 0.52f),
            )
          val arrowHead =
            Path().apply {
              moveTo(end.x, end.y)
              lineTo(leftWing.x, leftWing.y)
              lineTo(rightWing.x, rightWing.y)
              close()
            }
          drawPath(arrowHead, color = arrowColor)
        }
      }
    }
  }
}

@Composable
fun MiniChessBoardPreview(
  fen: String,
  boardTheme: BoardTheme,
  modifier: Modifier = Modifier,
) {
  val board = remember(fen) { ChessEngine.fromFen(fen).board }
  Surface(
    modifier = modifier.size(64.dp),
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cell = size.width / 8f
      for (r in 0 until 8) {
        for (c in 0 until 8) {
          val isLight = (r + c) % 2 == 0
          drawRect(
            color = if (isLight) boardTheme.lightSquare else boardTheme.darkSquare,
            topLeft = Offset(c * cell, r * cell),
            size = androidx.compose.ui.geometry.Size(cell, cell),
          )
          val p: Piece? = board[r * 8 + c]
          if (p != null) {
            val dotColor =
              if (p.color == PieceColor.WHITE) Color(0xFFFAF6ED) else Color(0xFF1A2026)
            val borderDot =
              if (p.color == PieceColor.WHITE) Color(0xFF1A2026) else Color(0xFFD9D3C7)
            val center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
            drawCircle(color = dotColor, radius = cell * 0.34f, center = center)
            drawCircle(
              color = borderDot,
              radius = cell * 0.34f,
              center = center,
              style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8f),
            )
          }
        }
      }
    }
  }
}

private fun colorLabel(color: PieceColor): String =
  if (color == PieceColor.WHITE) "Putih" else "Hitam"

private fun pieceLabel(type: PieceType): String =
  when (type) {
    PieceType.PAWN -> "Pion"
    PieceType.KNIGHT -> "Kuda"
    PieceType.BISHOP -> "Gajah"
    PieceType.ROOK -> "Benteng"
    PieceType.QUEEN -> "Menteri"
    PieceType.KING -> "Raja"
  }
