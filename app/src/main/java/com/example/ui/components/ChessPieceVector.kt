package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType

private val WhitePieceFill = Color(0xFFFAF6ED)
private val WhitePieceStroke = Color(0xFF1D232A)
private val BlackPieceFill = Color(0xFF20262E)
private val BlackPieceStroke = Color(0xFF0C0F13)
private val BlackPieceDetail = Color(0xFFD9D3C7)

@Composable
fun ChessPieceGraphic(
  piece: Piece,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val scale = minOf(size.width, size.height) / 100f
    val ox = (size.width - 100f * scale) / 2f
    val oy = (size.height - 100f * scale) / 2f

    fun px(x: Float) = ox + x * scale
    fun py(y: Float) = oy + y * scale

    val isWhite = piece.color == PieceColor.WHITE
    val fill = if (isWhite) WhitePieceFill else BlackPieceFill
    val outline = if (isWhite) WhitePieceStroke else BlackPieceStroke
    val detail = if (isWhite) WhitePieceStroke else BlackPieceDetail
    val strokeW = (3.4f * scale).coerceAtLeast(1.2f)
    val thinW = (2.4f * scale).coerceAtLeast(1.0f)

    when (piece.type) {
      PieceType.PAWN -> drawPawn(::px, ::py, scale, fill, outline, detail, strokeW, thinW)
      PieceType.ROOK -> drawRook(::px, ::py, scale, fill, outline, detail, strokeW, thinW)
      PieceType.KNIGHT -> drawKnight(::px, ::py, scale, fill, outline, detail, strokeW, thinW)
      PieceType.BISHOP -> drawBishop(::px, ::py, scale, fill, outline, detail, strokeW, thinW)
      PieceType.QUEEN -> drawQueen(::px, ::py, scale, fill, outline, detail, strokeW, thinW)
      PieceType.KING -> drawKing(::px, ::py, scale, fill, outline, detail, strokeW, thinW)
    }
  }
}

private inline fun DrawScope.drawPawn(
  px: (Float) -> Float,
  py: (Float) -> Float,
  scale: Float,
  fill: Color,
  outline: Color,
  detail: Color,
  strokeW: Float,
  thinW: Float,
) {
  val body =
    Path().apply {
      moveTo(px(26f), py(86f))
      lineTo(px(74f), py(86f))
      cubicTo(px(74f), py(75f), px(64f), py(71f), px(60f), py(66f))
      cubicTo(px(57f), py(58f), px(57f), py(48f), px(58f), py(44f))
      lineTo(px(63f), py(41f))
      lineTo(px(59f), py(38f))
      lineTo(px(41f), py(38f))
      lineTo(px(37f), py(41f))
      lineTo(px(42f), py(44f))
      cubicTo(px(43f), py(48f), px(43f), py(58f), px(40f), py(66f))
      cubicTo(px(36f), py(71f), px(26f), py(75f), px(26f), py(86f))
      close()
    }
  drawPath(body, color = fill)
  drawPath(body, color = outline, style = Stroke(strokeW, join = StrokeJoin.Round))

  // Head
  drawCircle(color = fill, radius = 12.5f * scale, center = Offset(px(50f), py(27f)))
  drawCircle(
    color = outline,
    radius = 12.5f * scale,
    center = Offset(px(50f), py(27f)),
    style = Stroke(strokeW),
  )
  // Base line
  drawLine(
    color = detail,
    start = Offset(px(33f), py(78f)),
    end = Offset(px(67f), py(78f)),
    strokeWidth = thinW,
    cap = StrokeCap.Round,
  )
}

private inline fun DrawScope.drawRook(
  px: (Float) -> Float,
  py: (Float) -> Float,
  scale: Float,
  fill: Color,
  outline: Color,
  detail: Color,
  strokeW: Float,
  thinW: Float,
) {
  val path =
    Path().apply {
      moveTo(px(22f), py(86f))
      lineTo(px(78f), py(86f))
      lineTo(px(76f), py(77f))
      lineTo(px(69f), py(72f))
      lineTo(px(67f), py(38f))
      lineTo(px(74f), py(31f))
      lineTo(px(74f), py(16f))
      lineTo(px(63f), py(16f))
      lineTo(px(63f), py(24f))
      lineTo(px(55f), py(24f))
      lineTo(px(55f), py(16f))
      lineTo(px(45f), py(16f))
      lineTo(px(45f), py(24f))
      lineTo(px(37f), py(24f))
      lineTo(px(37f), py(16f))
      lineTo(px(26f), py(16f))
      lineTo(px(26f), py(31f))
      lineTo(px(33f), py(38f))
      lineTo(px(31f), py(72f))
      lineTo(px(24f), py(77f))
      close()
    }
  drawPath(path, color = fill)
  drawPath(path, color = outline, style = Stroke(strokeW, join = StrokeJoin.Round))

  drawLine(detail, Offset(px(33f), py(38f)), Offset(px(67f), py(38f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(31f), py(72f)), Offset(px(69f), py(72f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(25f), py(79f)), Offset(px(75f), py(79f)), thinW, StrokeCap.Round)
}

private inline fun DrawScope.drawKnight(
  px: (Float) -> Float,
  py: (Float) -> Float,
  scale: Float,
  fill: Color,
  outline: Color,
  detail: Color,
  strokeW: Float,
  thinW: Float,
) {
  val path =
    Path().apply {
      moveTo(px(24f), py(86f))
      lineTo(px(76f), py(86f))
      lineTo(px(75f), py(76f))
      cubicTo(px(76f), py(52f), px(72f), py(30f), px(57f), py(21f))
      lineTo(px(55f), py(12f))
      lineTo(px(46f), py(19f))
      lineTo(px(39f), py(15f))
      lineTo(px(39f), py(23f))
      cubicTo(px(29f), py(30f), px(22f), py(42f), px(20f), py(50f))
      cubicTo(px(20f), py(56f), px(26f), py(59f), px(31f), py(57f))
      lineTo(px(41f), py(50f))
      cubicTo(px(44f), py(48f), px(48f), py(50f), px(44f), py(57f))
      cubicTo(px(38f), py(66f), px(30f), py(70f), px(26f), py(76f))
      close()
    }
  drawPath(path, color = fill)
  drawPath(path, color = outline, style = Stroke(strokeW, join = StrokeJoin.Round))

  // Eye & mane detail
  drawCircle(color = detail, radius = 2.6f * scale, center = Offset(px(36f), py(35f)))
  val mane =
    Path().apply {
      moveTo(px(56f), py(29f))
      cubicTo(px(66f), py(40f), px(68f), py(57f), px(67f), py(71f))
    }
  drawPath(mane, color = detail, style = Stroke(thinW, cap = StrokeCap.Round))
  drawLine(detail, Offset(px(26f), py(78f)), Offset(px(74f), py(78f)), thinW, StrokeCap.Round)
}

private inline fun DrawScope.drawBishop(
  px: (Float) -> Float,
  py: (Float) -> Float,
  scale: Float,
  fill: Color,
  outline: Color,
  detail: Color,
  strokeW: Float,
  thinW: Float,
) {
  // Top finial
  drawCircle(color = fill, radius = 5.5f * scale, center = Offset(px(50f), py(15f)))
  drawCircle(color = outline, radius = 5.5f * scale, center = Offset(px(50f), py(15f)), style = Stroke(strokeW))

  val body =
    Path().apply {
      moveTo(px(23f), py(86f))
      lineTo(px(77f), py(86f))
      lineTo(px(73f), py(76f))
      lineTo(px(62f), py(69f))
      cubicTo(px(68f), py(55f), px(69f), py(34f), px(50f), py(21f))
      cubicTo(px(31f), py(34f), px(32f), py(55f), px(38f), py(69f))
      lineTo(px(27f), py(76f))
      close()
    }
  drawPath(body, color = fill)
  drawPath(body, color = outline, style = Stroke(strokeW, join = StrokeJoin.Round))

  // Mitre cross & collar
  drawLine(detail, Offset(px(50f), py(36f)), Offset(px(50f), py(52f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(43f), py(44f)), Offset(px(57f), py(44f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(38f), py(69f)), Offset(px(62f), py(69f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(28f), py(78f)), Offset(px(72f), py(78f)), thinW, StrokeCap.Round)
}

private inline fun DrawScope.drawQueen(
  px: (Float) -> Float,
  py: (Float) -> Float,
  scale: Float,
  fill: Color,
  outline: Color,
  detail: Color,
  strokeW: Float,
  thinW: Float,
) {
  val crown =
    Path().apply {
      moveTo(px(23f), py(86f))
      lineTo(px(77f), py(86f))
      lineTo(px(73f), py(74f))
      lineTo(px(83f), py(30f))
      lineTo(px(69f), py(52f))
      lineTo(px(65f), py(22f))
      lineTo(px(56f), py(50f))
      lineTo(px(50f), py(18f))
      lineTo(px(44f), py(50f))
      lineTo(px(35f), py(22f))
      lineTo(px(31f), py(52f))
      lineTo(px(17f), py(30f))
      lineTo(px(27f), py(74f))
      close()
    }
  drawPath(crown, color = fill)
  drawPath(crown, color = outline, style = Stroke(strokeW, join = StrokeJoin.Round))

  // Crown pearls
  val pearls = listOf(17f to 27f, 35f to 19f, 50f to 15f, 65f to 19f, 83f to 27f)
  for ((cx, cy) in pearls) {
    drawCircle(color = fill, radius = 3.6f * scale, center = Offset(px(cx), py(cy)))
    drawCircle(
      color = outline,
      radius = 3.6f * scale,
      center = Offset(px(cx), py(cy)),
      style = Stroke(thinW),
    )
  }

  drawLine(detail, Offset(px(28f), py(73f)), Offset(px(72f), py(73f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(25f), py(80f)), Offset(px(75f), py(80f)), thinW, StrokeCap.Round)
}

private inline fun DrawScope.drawKing(
  px: (Float) -> Float,
  py: (Float) -> Float,
  scale: Float,
  fill: Color,
  outline: Color,
  detail: Color,
  strokeW: Float,
  thinW: Float,
) {
  // Top Cross
  drawLine(outline, Offset(px(50f), py(9f)), Offset(px(50f), py(28f)), strokeW * 1.25f, StrokeCap.Round)
  drawLine(outline, Offset(px(41f), py(16f)), Offset(px(59f), py(16f)), strokeW * 1.25f, StrokeCap.Round)

  val body =
    Path().apply {
      moveTo(px(24f), py(86f))
      lineTo(px(76f), py(86f))
      lineTo(px(73f), py(74f))
      cubicTo(px(85f), py(58f), px(87f), py(37f), px(69f), py(34f))
      cubicTo(px(61f), py(33f), px(55f), py(37f), px(50f), py(43f))
      cubicTo(px(45f), py(37f), px(39f), py(33f), px(31f), py(34f))
      cubicTo(px(13f), py(37f), px(15f), py(58f), px(27f), py(74f))
      close()
    }
  drawPath(body, color = fill)
  drawPath(body, color = outline, style = Stroke(strokeW, join = StrokeJoin.Round))

  // Center crown arch & base rings
  drawLine(detail, Offset(px(50f), py(43f)), Offset(px(50f), py(72f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(28f), py(73f)), Offset(px(72f), py(73f)), thinW, StrokeCap.Round)
  drawLine(detail, Offset(px(25f), py(80f)), Offset(px(75f), py(80f)), thinW, StrokeCap.Round)
}
