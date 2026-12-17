package com.example.chess

enum class PieceColor {
  WHITE,
  BLACK;

  fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val symbol: Char, val materialValue: Int) {
  PAWN('p', 100),
  KNIGHT('n', 320),
  BISHOP('b', 330),
  ROOK('r', 500),
  QUEEN('q', 900),
  KING('k', 20000);

  fun toFenChar(color: PieceColor): Char =
    if (color == PieceColor.WHITE) symbol.uppercaseChar() else symbol

  fun toSanPrefix(): String =
    when (this) {
      PAWN -> ""
      KNIGHT -> "N"
      BISHOP -> "B"
      ROOK -> "R"
      QUEEN -> "Q"
      KING -> "K"
    }

  companion object {
    fun fromChar(c: Char): PieceType? =
      when (c.lowercaseChar()) {
        'p' -> PAWN
        'n' -> KNIGHT
        'b' -> BISHOP
        'r' -> ROOK
        'q' -> QUEEN
        'k' -> KING
        else -> null
      }
  }
}

data class Piece(val type: PieceType, val color: PieceColor)

data class Square(val row: Int, val col: Int) {
  val isValid: Boolean
    get() = row in 0..7 && col in 0..7

  fun toAlgebraic(): String {
    val file = ('a' + col)
    val rank = (8 - row)
    return "$file$rank"
  }

  companion object {
    fun fromAlgebraic(str: String): Square? {
      if (str.length != 2) return null
      val col = str[0] - 'a'
      val row = 8 - (str[1] - '0')
      val sq = Square(row, col)
      return if (sq.isValid) sq else null
    }
  }
}

data class ChessMove(
  val from: Square,
  val to: Square,
  val promotion: PieceType? = null,
  val isEnPassant: Boolean = false,
  val isCastling: Boolean = false,
) {
  fun toUci(): String {
    val promo = promotion?.symbol?.toString().orEmpty()
    return "${from.toAlgebraic()}${to.toAlgebraic()}$promo"
  }

  companion object {
    fun fromUci(uci: String): ChessMove? {
      if (uci.length < 4) return null
      val from = Square.fromAlgebraic(uci.substring(0, 2)) ?: return null
      val to = Square.fromAlgebraic(uci.substring(2, 4)) ?: return null
      val promo = if (uci.length >= 5) PieceType.fromChar(uci[4]) else null
      return ChessMove(from = from, to = to, promotion = promo)
    }
  }
}

data class MoveRecord(
  val move: ChessMove,
  val san: String,
  val movedPiece: Piece,
  val capturedPiece: Piece?,
  val fenAfter: String,
)

data class CastlingRights(
  val whiteKingSide: Boolean = true,
  val whiteQueenSide: Boolean = true,
  val blackKingSide: Boolean = true,
  val blackQueenSide: Boolean = true,
) {
  fun toFenString(): String {
    val sb = StringBuilder()
    if (whiteKingSide) sb.append('K')
    if (whiteQueenSide) sb.append('Q')
    if (blackKingSide) sb.append('k')
    if (blackQueenSide) sb.append('q')
    return if (sb.isEmpty()) "-" else sb.toString()
  }

  companion object {
    fun fromFenString(s: String): CastlingRights =
      CastlingRights(
        whiteKingSide = 'K' in s,
        whiteQueenSide = 'Q' in s,
        blackKingSide = 'k' in s,
        blackQueenSide = 'q' in s,
      )
  }
}

enum class GameStatus {
  ONGOING,
  CHECKMATE_WHITE_WINS,
  CHECKMATE_BLACK_WINS,
  STALEMATE,
  DRAW_INSUFFICIENT_MATERIAL,
  DRAW_FIFTY_MOVE,
  DRAW_THREEFOLD_REPETITION;

  val isGameOver: Boolean
    get() = this != ONGOING
}

data class ChessGameState(
  val board: List<Piece?>, // 64 squares, index = row * 8 + col
  val turn: PieceColor,
  val castlingRights: CastlingRights,
  val enPassantTarget: Square?,
  val halfMoveClock: Int,
  val fullMoveNumber: Int,
  val moveHistory: List<MoveRecord>,
  val status: GameStatus,
  val inCheckColor: PieceColor?,
  val positionCounts: Map<String, Int>,
) {
  fun pieceAt(row: Int, col: Int): Piece? {
    if (row !in 0..7 || col !in 0..7) return null
    return board[row * 8 + col]
  }

  fun pieceAt(square: Square): Piece? = pieceAt(square.row, square.col)

  fun toPositionKey(): String {
    val sb = StringBuilder(80)
    for (r in 0..7) {
      var empty = 0
      for (c in 0..7) {
        val p = board[r * 8 + c]
        if (p == null) {
          empty++
        } else {
          if (empty > 0) {
            sb.append(empty)
            empty = 0
          }
          sb.append(p.type.toFenChar(p.color))
        }
      }
      if (empty > 0) sb.append(empty)
      if (r < 7) sb.append('/')
    }
    sb.append(' ')
    sb.append(if (turn == PieceColor.WHITE) 'w' else 'b')
    sb.append(' ')
    sb.append(castlingRights.toFenString())
    sb.append(' ')
    sb.append(enPassantTarget?.toAlgebraic() ?: "-")
    return sb.toString()
  }

  fun toFen(): String = "${toPositionKey()} $halfMoveClock $fullMoveNumber"

  fun capturedPiecesBy(capturerColor: PieceColor): List<Piece> =
    moveHistory
      .filter { it.movedPiece.color == capturerColor && it.capturedPiece != null }
      .mapNotNull { it.capturedPiece }
      .sortedByDescending { it.type.materialValue }

  fun materialAdvantage(forColor: PieceColor): Int {
    var whiteScore = 0
    var blackScore = 0
    for (p in board) {
      if (p != null && p.type != PieceType.KING) {
        val v = p.type.materialValue / 100
        if (p.color == PieceColor.WHITE) whiteScore += v else blackScore += v
      }
    }
    return if (forColor == PieceColor.WHITE) whiteScore - blackScore else blackScore - whiteScore
  }
}

data class HintSuggestion(
  val move: ChessMove,
  val san: String,
  val evalText: String,
)

data class AiLevelInfo(
  val level: Int,
  val title: String,
  val subtitle: String,
  val estimatedElo: Int,
)

object AiLevels {
  val all: List<AiLevelInfo> =
    listOf(
      AiLevelInfo(1, "Pemula", "Santai & mudah ditebak", 400),
      AiLevelInfo(2, "Kasual", "Cocok untuk pemanasan", 650),
      AiLevelInfo(3, "Dasar", "Mulai menjaga bidak", 850),
      AiLevelInfo(4, "Menengah", "Taktik dasar & pertukaran", 1100),
      AiLevelInfo(5, "Taktis", "Mencari kombinasi serangan", 1350),
      AiLevelInfo(6, "Strategis", "Teori pembukaan & posisi", 1550),
      AiLevelInfo(7, "Mahir", "Kalkulasi tajam 4 langkah", 1750),
      AiLevelInfo(8, "Ahli", "Kontrol papan & endgame kuat", 1950),
      AiLevelInfo(9, "Master", "Analisis mendalam & jebakan", 2150),
      AiLevelInfo(10, "Grandmaster", "Kekuatan maksimal mesin", 2350),
    )

  fun forLevel(level: Int): AiLevelInfo = all.getOrElse(level.coerceIn(1, 10) - 1) { all[4] }
}
