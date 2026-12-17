package com.example.chess

import kotlin.math.abs

object ChessEngine {

  const val STANDARD_START_FEN =
    "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

  fun createInitialState(): ChessGameState = fromFen(STANDARD_START_FEN)

  fun fromFen(fen: String): ChessGameState {
    val parts = fen.trim().split(Regex("\\s+"))
    val board = MutableList<Piece?>(64) { null }
    val rows = parts.getOrElse(0) { "" }.split('/')
    for (r in 0 until minOf(8, rows.size)) {
      var c = 0
      for (ch in rows[r]) {
        if (ch.isDigit()) {
          c += ch.digitToInt()
        } else {
          val type = PieceType.fromChar(ch)
          if (type != null && c in 0..7) {
            val color = if (ch.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            board[r * 8 + c] = Piece(type, color)
          }
          c++
        }
      }
    }

    val turn = if (parts.getOrNull(1) == "b") PieceColor.BLACK else PieceColor.WHITE
    val castling = CastlingRights.fromFenString(parts.getOrNull(2) ?: "-")
    val epStr = parts.getOrNull(3) ?: "-"
    val ep = if (epStr == "-") null else Square.fromAlgebraic(epStr)
    val halfMove = parts.getOrNull(4)?.toIntOrNull() ?: 0
    val fullMove = parts.getOrNull(5)?.toIntOrNull() ?: 1

    val baseState =
      ChessGameState(
        board = board,
        turn = turn,
        castlingRights = castling,
        enPassantTarget = ep,
        halfMoveClock = halfMove,
        fullMoveNumber = fullMove,
        moveHistory = emptyList(),
        status = GameStatus.ONGOING,
        inCheckColor = null,
        positionCounts = emptyMap(),
      )
    val posKey = baseState.toPositionKey()
    val counts = mapOf(posKey to 1)
    val inCheck = if (isKingInCheck(board, turn)) turn else null
    val status = computeStatus(baseState.copy(positionCounts = counts), inCheck != null)
    return baseState.copy(inCheckColor = inCheck, status = status, positionCounts = counts)
  }

  fun replayFromMoves(
    initialFen: String = STANDARD_START_FEN,
    uciMoves: List<String>,
  ): ChessGameState {
    var state = fromFen(initialFen)
    for (uci in uciMoves) {
      val parsed = ChessMove.fromUci(uci) ?: break
      val legal = getLegalMoves(state).firstOrNull {
        it.from == parsed.from &&
          it.to == parsed.to &&
          it.promotion == parsed.promotion
      } ?: break
      state = applyMove(state, legal)
    }
    return state
  }

  fun getLegalMoves(state: ChessGameState, fromSquare: Square? = null): List<ChessMove> {
    if (state.status.isGameOver) return emptyList()
    val pseudo = generatePseudoMoves(state, state.turn, fromSquare)
    val legal = ArrayList<ChessMove>(pseudo.size)
    for (move in pseudo) {
      val nextBoard = simulateBoard(state.board, move, state.turn)
      if (!isKingInCheck(nextBoard, state.turn)) {
        legal.add(move)
      }
    }
    return legal
  }

  fun applyMove(state: ChessGameState, requestedMove: ChessMove): ChessGameState {
    val legalMoves = getLegalMoves(state, requestedMove.from)
    val move =
      legalMoves.firstOrNull {
        it.from == requestedMove.from &&
          it.to == requestedMove.to &&
          it.promotion == requestedMove.promotion
      } ?: return state

    val movedPiece = state.pieceAt(move.from) ?: return state
    val nextBoard = simulateBoard(state.board, move, state.turn)
    val capturedPiece =
      if (move.isEnPassant) {
        val capRow = if (state.turn == PieceColor.WHITE) move.to.row + 1 else move.to.row - 1
        state.pieceAt(capRow, move.to.col)
      } else {
        state.pieceAt(move.to)
      }

    // Update castling rights
    var cr = state.castlingRights
    if (movedPiece.type == PieceType.KING) {
      cr =
        if (state.turn == PieceColor.WHITE) cr.copy(whiteKingSide = false, whiteQueenSide = false)
        else cr.copy(blackKingSide = false, blackQueenSide = false)
    } else if (movedPiece.type == PieceType.ROOK) {
      cr = revokeRookCastling(cr, move.from)
    }
    if (capturedPiece?.type == PieceType.ROOK) {
      cr = revokeRookCastling(cr, move.to)
    }

    // Update en passant target
    val newEp =
      if (movedPiece.type == PieceType.PAWN && abs(move.to.row - move.from.row) == 2) {
        Square((move.from.row + move.to.row) / 2, move.from.col)
      } else {
        null
      }

    val newHalfMove =
      if (movedPiece.type == PieceType.PAWN || capturedPiece != null) 0 else state.halfMoveClock + 1
    val nextTurn = state.turn.opposite()
    val newFullMove =
      if (state.turn == PieceColor.BLACK) state.fullMoveNumber + 1 else state.fullMoveNumber

    val nextInCheck = isKingInCheck(nextBoard, nextTurn)

    val tempNext =
      ChessGameState(
        board = nextBoard,
        turn = nextTurn,
        castlingRights = cr,
        enPassantTarget = newEp,
        halfMoveClock = newHalfMove,
        fullMoveNumber = newFullMove,
        moveHistory = state.moveHistory,
        status = GameStatus.ONGOING,
        inCheckColor = if (nextInCheck) nextTurn else null,
        positionCounts = state.positionCounts,
      )

    val posKey = tempNext.toPositionKey()
    val newCounts = state.positionCounts.toMutableMap()
    newCounts[posKey] = (newCounts[posKey] ?: 0) + 1

    val tempWithCounts = tempNext.copy(positionCounts = newCounts)
    val finalStatus = computeStatus(tempWithCounts, nextInCheck)

    val san = buildSan(state, move, movedPiece, capturedPiece != null, nextInCheck, finalStatus)
    val fenAfter = tempWithCounts.toFen()
    val record =
      MoveRecord(
        move = move,
        san = san,
        movedPiece = movedPiece,
        capturedPiece = capturedPiece,
        fenAfter = fenAfter,
      )

    return tempWithCounts.copy(
      moveHistory = state.moveHistory + record,
      status = finalStatus,
    )
  }

  private fun computeStatus(state: ChessGameState, inCheck: Boolean): GameStatus {
    val hasLegalMove = hasAnyLegalMove(state)
    if (!hasLegalMove) {
      return if (inCheck) {
        if (state.turn == PieceColor.WHITE) GameStatus.CHECKMATE_BLACK_WINS
        else GameStatus.CHECKMATE_WHITE_WINS
      } else {
        GameStatus.STALEMATE
      }
    }
    if (state.halfMoveClock >= 100) return GameStatus.DRAW_FIFTY_MOVE
    val currentKey = state.toPositionKey()
    if ((state.positionCounts[currentKey] ?: 0) >= 3) return GameStatus.DRAW_THREEFOLD_REPETITION
    if (isInsufficientMaterial(state.board)) return GameStatus.DRAW_INSUFFICIENT_MATERIAL
    return GameStatus.ONGOING
  }

  private fun hasAnyLegalMove(state: ChessGameState): Boolean {
    val pseudo = generatePseudoMoves(state, state.turn, null)
    for (move in pseudo) {
      val nextBoard = simulateBoard(state.board, move, state.turn)
      if (!isKingInCheck(nextBoard, state.turn)) return true
    }
    return false
  }

  private fun isInsufficientMaterial(board: List<Piece?>): Boolean {
    val whiteMinors = mutableListOf<Pair<PieceType, Int>>()
    val blackMinors = mutableListOf<Pair<PieceType, Int>>()
    for (idx in 0 until 64) {
      val p = board[idx] ?: continue
      when (p.type) {
        PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN -> return false
        PieceType.KNIGHT, PieceType.BISHOP -> {
          val squareColor = ((idx / 8) + (idx % 8)) % 2
          if (p.color == PieceColor.WHITE) whiteMinors.add(p.type to squareColor)
          else blackMinors.add(p.type to squareColor)
        }
        PieceType.KING -> {}
      }
    }
    if (whiteMinors.isEmpty() && blackMinors.isEmpty()) return true
    if (whiteMinors.size == 1 && blackMinors.isEmpty()) return true
    if (blackMinors.size == 1 && whiteMinors.isEmpty()) return true
    if (whiteMinors.size == 1 && blackMinors.size == 1) {
      val (wType, wSq) = whiteMinors[0]
      val (bType, bSq) = blackMinors[0]
      if (wType == PieceType.BISHOP && bType == PieceType.BISHOP && wSq == bSq) return true
    }
    return false
  }

  private fun revokeRookCastling(cr: CastlingRights, sq: Square): CastlingRights =
    when {
      sq.row == 7 && sq.col == 7 -> cr.copy(whiteKingSide = false)
      sq.row == 7 && sq.col == 0 -> cr.copy(whiteQueenSide = false)
      sq.row == 0 && sq.col == 7 -> cr.copy(blackKingSide = false)
      sq.row == 0 && sq.col == 0 -> cr.copy(blackQueenSide = false)
      else -> cr
    }

  private fun buildSan(
    prevState: ChessGameState,
    move: ChessMove,
    movedPiece: Piece,
    isCapture: Boolean,
    isCheck: Boolean,
    statusAfter: GameStatus,
  ): String {
    val suffix =
      when {
        statusAfter == GameStatus.CHECKMATE_WHITE_WINS ||
          statusAfter == GameStatus.CHECKMATE_BLACK_WINS -> "#"
        isCheck -> "+"
        else -> ""
      }

    if (move.isCastling) {
      return (if (move.to.col == 6) "O-O" else "O-O-O") + suffix
    }

    val sb = StringBuilder()
    if (movedPiece.type == PieceType.PAWN) {
      if (isCapture) {
        sb.append(('a' + move.from.col))
        sb.append('x')
      }
      sb.append(move.to.toAlgebraic())
      if (move.promotion != null) {
        sb.append('=')
        sb.append(move.promotion.toSanPrefix())
      }
    } else {
      sb.append(movedPiece.type.toSanPrefix())
      // Disambiguation among same-type pieces
      val peers =
        getLegalMoves(prevState).filter {
          it.to == move.to &&
            it.from != move.from &&
            prevState.pieceAt(it.from) == movedPiece
        }
      if (peers.isNotEmpty()) {
        val sameFile = peers.any { it.from.col == move.from.col }
        val sameRank = peers.any { it.from.row == move.from.row }
        if (!sameFile) {
          sb.append(('a' + move.from.col))
        } else if (!sameRank) {
          sb.append((8 - move.from.row))
        } else {
          sb.append(move.from.toAlgebraic())
        }
      }
      if (isCapture) sb.append('x')
      sb.append(move.to.toAlgebraic())
    }
    sb.append(suffix)
    return sb.toString()
  }

  private fun simulateBoard(board: List<Piece?>, move: ChessMove, turn: PieceColor): List<Piece?> {
    val next = board.toMutableList()
    val moving = next[move.from.row * 8 + move.from.col] ?: return next
    next[move.from.row * 8 + move.from.col] = null

    if (move.isEnPassant) {
      val capRow = if (turn == PieceColor.WHITE) move.to.row + 1 else move.to.row - 1
      next[capRow * 8 + move.to.col] = null
    }

    if (move.isCastling) {
      val row = move.from.row
      if (move.to.col == 6) {
        next[row * 8 + 5] = next[row * 8 + 7]
        next[row * 8 + 7] = null
      } else if (move.to.col == 2) {
        next[row * 8 + 3] = next[row * 8 + 0]
        next[row * 8 + 0] = null
      }
    }

    val placed = if (move.promotion != null) Piece(move.promotion, moving.color) else moving
    next[move.to.row * 8 + move.to.col] = placed
    return next
  }

  fun isKingInCheck(board: List<Piece?>, kingColor: PieceColor): Boolean {
    var kingRow = -1
    var kingCol = -1
    for (i in 0 until 64) {
      val p = board[i]
      if (p != null && p.color == kingColor && p.type == PieceType.KING) {
        kingRow = i / 8
        kingCol = i % 8
        break
      }
    }
    if (kingRow == -1) return false
    return isSquareAttacked(board, kingRow, kingCol, kingColor.opposite())
  }

  fun isSquareAttacked(
    board: List<Piece?>,
    row: Int,
    col: Int,
    byColor: PieceColor,
  ): Boolean {
    // Pawns
    val pawnSourceRow = if (byColor == PieceColor.WHITE) row + 1 else row - 1
    if (pawnSourceRow in 0..7) {
      for (dc in intArrayOf(-1, 1)) {
        val pc = col + dc
        if (pc in 0..7) {
          val p = board[pawnSourceRow * 8 + pc]
          if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
        }
      }
    }

    // Knights
    for (d in KNIGHT_DELTAS) {
      val nr = row + d[0]
      val nc = col + d[1]
      if (nr in 0..7 && nc in 0..7) {
        val p = board[nr * 8 + nc]
        if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
      }
    }

    // King
    for (dr in -1..1) {
      for (dc in -1..1) {
        if (dr == 0 && dc == 0) continue
        val nr = row + dr
        val nc = col + dc
        if (nr in 0..7 && nc in 0..7) {
          val p = board[nr * 8 + nc]
          if (p != null && p.color == byColor && p.type == PieceType.KING) return true
        }
      }
    }

    // Orthogonal (Rook / Queen)
    for (d in ORTHO_DIRS) {
      var nr = row + d[0]
      var nc = col + d[1]
      while (nr in 0..7 && nc in 0..7) {
        val p = board[nr * 8 + nc]
        if (p != null) {
          if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
            return true
          }
          break
        }
        nr += d[0]
        nc += d[1]
      }
    }

    // Diagonal (Bishop / Queen)
    for (d in DIAG_DIRS) {
      var nr = row + d[0]
      var nc = col + d[1]
      while (nr in 0..7 && nc in 0..7) {
        val p = board[nr * 8 + nc]
        if (p != null) {
          if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
            return true
          }
          break
        }
        nr += d[0]
        nc += d[1]
      }
    }

    return false
  }

  private fun generatePseudoMoves(
    state: ChessGameState,
    color: PieceColor,
    onlyFrom: Square?,
  ): List<ChessMove> {
    val moves = ArrayList<ChessMove>(48)
    val startIdx = if (onlyFrom != null) onlyFrom.row * 8 + onlyFrom.col else 0
    val endIdx = if (onlyFrom != null) startIdx + 1 else 64

    for (idx in startIdx until endIdx) {
      val piece = state.board[idx] ?: continue
      if (piece.color != color) continue
      val r = idx / 8
      val c = idx % 8
      val from = Square(r, c)

      when (piece.type) {
        PieceType.PAWN -> addPawnMoves(state, from, color, moves)
        PieceType.KNIGHT -> addJumpMoves(state.board, from, color, KNIGHT_DELTAS, moves)
        PieceType.BISHOP -> addSlidingMoves(state.board, from, color, DIAG_DIRS, moves)
        PieceType.ROOK -> addSlidingMoves(state.board, from, color, ORTHO_DIRS, moves)
        PieceType.QUEEN -> {
          addSlidingMoves(state.board, from, color, DIAG_DIRS, moves)
          addSlidingMoves(state.board, from, color, ORTHO_DIRS, moves)
        }
        PieceType.KING -> addKingMoves(state, from, color, moves)
      }
    }
    return moves
  }

  private fun addPawnMoves(
    state: ChessGameState,
    from: Square,
    color: PieceColor,
    out: MutableList<ChessMove>,
  ) {
    val dir = if (color == PieceColor.WHITE) -1 else 1
    val startRow = if (color == PieceColor.WHITE) 6 else 1
    val promoRow = if (color == PieceColor.WHITE) 0 else 7
    val nextRow = from.row + dir

    if (nextRow in 0..7 && state.board[nextRow * 8 + from.col] == null) {
      val to = Square(nextRow, from.col)
      if (nextRow == promoRow) {
        for (promo in PROMO_TYPES) out.add(ChessMove(from, to, promotion = promo))
      } else {
        out.add(ChessMove(from, to))
        val twoRow = from.row + dir * 2
        if (from.row == startRow && state.board[twoRow * 8 + from.col] == null) {
          out.add(ChessMove(from, Square(twoRow, from.col)))
        }
      }
    }

    for (dc in intArrayOf(-1, 1)) {
      val nc = from.col + dc
      if (nextRow in 0..7 && nc in 0..7) {
        val target = state.board[nextRow * 8 + nc]
        val to = Square(nextRow, nc)
        if (target != null && target.color != color) {
          if (nextRow == promoRow) {
            for (promo in PROMO_TYPES) out.add(ChessMove(from, to, promotion = promo))
          } else {
            out.add(ChessMove(from, to))
          }
        } else if (state.enPassantTarget == to) {
          out.add(ChessMove(from, to, isEnPassant = true))
        }
      }
    }
  }

  private fun addJumpMoves(
    board: List<Piece?>,
    from: Square,
    color: PieceColor,
    deltas: Array<IntArray>,
    out: MutableList<ChessMove>,
  ) {
    for (d in deltas) {
      val nr = from.row + d[0]
      val nc = from.col + d[1]
      if (nr in 0..7 && nc in 0..7) {
        val target = board[nr * 8 + nc]
        if (target == null || target.color != color) {
          out.add(ChessMove(from, Square(nr, nc)))
        }
      }
    }
  }

  private fun addSlidingMoves(
    board: List<Piece?>,
    from: Square,
    color: PieceColor,
    dirs: Array<IntArray>,
    out: MutableList<ChessMove>,
  ) {
    for (d in dirs) {
      var nr = from.row + d[0]
      var nc = from.col + d[1]
      while (nr in 0..7 && nc in 0..7) {
        val target = board[nr * 8 + nc]
        if (target == null) {
          out.add(ChessMove(from, Square(nr, nc)))
        } else {
          if (target.color != color) out.add(ChessMove(from, Square(nr, nc)))
          break
        }
        nr += d[0]
        nc += d[1]
      }
    }
  }

  private fun addKingMoves(
    state: ChessGameState,
    from: Square,
    color: PieceColor,
    out: MutableList<ChessMove>,
  ) {
    for (dr in -1..1) {
      for (dc in -1..1) {
        if (dr == 0 && dc == 0) continue
        val nr = from.row + dr
        val nc = from.col + dc
        if (nr in 0..7 && nc in 0..7) {
          val target = state.board[nr * 8 + nc]
          if (target == null || target.color != color) {
            out.add(ChessMove(from, Square(nr, nc)))
          }
        }
      }
    }

    // Castling
    val enemy = color.opposite()
    val homeRow = if (color == PieceColor.WHITE) 7 else 0
    if (from.row == homeRow && from.col == 4 && !isSquareAttacked(state.board, homeRow, 4, enemy)) {
      val canKingSide =
        if (color == PieceColor.WHITE) state.castlingRights.whiteKingSide
        else state.castlingRights.blackKingSide
      val canQueenSide =
        if (color == PieceColor.WHITE) state.castlingRights.whiteQueenSide
        else state.castlingRights.blackQueenSide

      if (canKingSide) {
        val rook = state.board[homeRow * 8 + 7]
        if (
          rook?.type == PieceType.ROOK &&
          rook.color == color &&
          state.board[homeRow * 8 + 5] == null &&
          state.board[homeRow * 8 + 6] == null &&
          !isSquareAttacked(state.board, homeRow, 5, enemy) &&
          !isSquareAttacked(state.board, homeRow, 6, enemy)
        ) {
          out.add(ChessMove(from, Square(homeRow, 6), isCastling = true))
        }
      }

      if (canQueenSide) {
        val rook = state.board[homeRow * 8 + 0]
        if (
          rook?.type == PieceType.ROOK &&
          rook.color == color &&
          state.board[homeRow * 8 + 3] == null &&
          state.board[homeRow * 8 + 2] == null &&
          state.board[homeRow * 8 + 1] == null &&
          !isSquareAttacked(state.board, homeRow, 3, enemy) &&
          !isSquareAttacked(state.board, homeRow, 2, enemy)
        ) {
          out.add(ChessMove(from, Square(homeRow, 2), isCastling = true))
        }
      }
    }
  }

  private val PROMO_TYPES =
    arrayOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

  private val KNIGHT_DELTAS =
    arrayOf(
      intArrayOf(-2, -1), intArrayOf(-2, 1),
      intArrayOf(-1, -2), intArrayOf(-1, 2),
      intArrayOf(1, -2), intArrayOf(1, 2),
      intArrayOf(2, -1), intArrayOf(2, 1),
    )

  private val ORTHO_DIRS =
    arrayOf(intArrayOf(-1, 0), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(0, 1))

  private val DIAG_DIRS =
    arrayOf(intArrayOf(-1, -1), intArrayOf(-1, 1), intArrayOf(1, -1), intArrayOf(1, 1))
}
