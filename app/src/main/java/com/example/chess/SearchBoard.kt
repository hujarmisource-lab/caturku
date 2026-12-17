package com.example.chess

import kotlin.math.abs

/**
 * High-speed primitive board representation for the Alpha-Beta chess AI.
 * Uses 0..63 indices (row * 8 + col, row 0 = rank 8) and make/unmake with zero heap allocations per node.
 */
internal class SearchBoard {
  val board = IntArray(64)
  var sideToMove: Int = WHITE // 0 = white, 8 = black
  var castlingMask: Int = 15 // bit0=WK, bit1=WQ, bit2=BK, bit3=BQ
  var epSquare: Int = -1
  var halfMoveClock: Int = 0
  var zobristHash: Long = 0L

  // Undo history stack (max depth 256)
  private val histCaptured = IntArray(256)
  private val histCastling = IntArray(256)
  private val histEp = IntArray(256)
  private val histHalfMove = IntArray(256)
  private val histHash = LongArray(256)
  private val histRepCount = IntArray(256)
  private var histPly = 0

  // Repetition tracking (hash history)
  private val repHashes = LongArray(512)
  private var repCount = 0

  fun loadFrom(state: ChessGameState) {
    board.fill(EMPTY)
    for (i in 0 until 64) {
      val p = state.board[i] ?: continue
      val colorBit = if (p.color == PieceColor.WHITE) WHITE else BLACK
      val typeCode =
        when (p.type) {
          PieceType.PAWN -> PAWN
          PieceType.KNIGHT -> KNIGHT
          PieceType.BISHOP -> BISHOP
          PieceType.ROOK -> ROOK
          PieceType.QUEEN -> QUEEN
          PieceType.KING -> KING
        }
      board[i] = colorBit or typeCode
    }
    sideToMove = if (state.turn == PieceColor.WHITE) WHITE else BLACK
    castlingMask =
      (if (state.castlingRights.whiteKingSide) 1 else 0) or
        (if (state.castlingRights.whiteQueenSide) 2 else 0) or
        (if (state.castlingRights.blackKingSide) 4 else 0) or
        (if (state.castlingRights.blackQueenSide) 8 else 0)
    epSquare = state.enPassantTarget?.let { it.row * 8 + it.col } ?: -1
    halfMoveClock = state.halfMoveClock
    histPly = 0
    repCount = 0
    zobristHash = computeFullHash()
    repHashes[repCount++] = zobristHash
  }

  private fun computeFullHash(): Long {
    var h = 0L
    for (sq in 0 until 64) {
      val p = board[sq]
      if (p != EMPTY) {
        h = h xor ZOBRIST_PIECE[pieceToZobristIdx(p)][sq]
      }
    }
    if (sideToMove == BLACK) h = h xor ZOBRIST_SIDE
    h = h xor ZOBRIST_CASTLING[castlingMask]
    if (epSquare != -1) h = h xor ZOBRIST_EP[epSquare and 7]
    return h
  }

  fun isThreefoldOrTwofoldInSearch(): Boolean {
    var matches = 0
    val start = maxOf(0, repCount - 1 - halfMoveClock)
    for (i in repCount - 2 downTo start step 2) {
      if (repHashes[i] == zobristHash) {
        matches++
        if (matches >= 1) return true
      }
    }
    return false
  }

  fun makeMove(move: Int): Boolean {
    val from = move and 0x3F
    val to = (move ushr 6) and 0x3F
    val promo = (move ushr 12) and 0x7
    val isEp = (move and FLAG_EP) != 0
    val isCastle = (move and FLAG_CASTLE) != 0

    val moving = board[from]
    val captured = if (isEp) board[(from and 56) or (to and 7)] else board[to]

    histCaptured[histPly] = captured
    histCastling[histPly] = castlingMask
    histEp[histPly] = epSquare
    histHalfMove[histPly] = halfMoveClock
    histHash[histPly] = zobristHash
    histRepCount[histPly] = repCount
    histPly++

    var h = zobristHash
    if (epSquare != -1) h = h xor ZOBRIST_EP[epSquare and 7]
    h = h xor ZOBRIST_CASTLING[castlingMask]

    // Remove moving piece from source
    h = h xor ZOBRIST_PIECE[pieceToZobristIdx(moving)][from]
    board[from] = EMPTY

    // Remove captured piece
    if (isEp) {
      val capSq = (from and 56) or (to and 7)
      h = h xor ZOBRIST_PIECE[pieceToZobristIdx(captured)][capSq]
      board[capSq] = EMPTY
    } else if (captured != EMPTY) {
      h = h xor ZOBRIST_PIECE[pieceToZobristIdx(captured)][to]
    }

    // Place moving/promoted piece
    val placed = if (promo != 0) sideToMove or promo else moving
    board[to] = placed
    h = h xor ZOBRIST_PIECE[pieceToZobristIdx(placed)][to]

    // Castling rook move
    if (isCastle) {
      val rowBase = from and 56
      if ((to and 7) == 6) {
        val rook = board[rowBase + 7]
        h = h xor ZOBRIST_PIECE[pieceToZobristIdx(rook)][rowBase + 7]
        h = h xor ZOBRIST_PIECE[pieceToZobristIdx(rook)][rowBase + 5]
        board[rowBase + 5] = rook
        board[rowBase + 7] = EMPTY
      } else {
        val rook = board[rowBase]
        h = h xor ZOBRIST_PIECE[pieceToZobristIdx(rook)][rowBase]
        h = h xor ZOBRIST_PIECE[pieceToZobristIdx(rook)][rowBase + 3]
        board[rowBase + 3] = rook
        board[rowBase] = EMPTY
      }
    }

    // Castling mask update
    castlingMask = castlingMask and CASTLING_MASK_UPDATE[from] and CASTLING_MASK_UPDATE[to]
    h = h xor ZOBRIST_CASTLING[castlingMask]

    // En passant update
    epSquare =
      if ((moving and 7) == PAWN && abs((to ushr 3) - (from ushr 3)) == 2) {
        val ep = (from + to) ushr 1
        h = h xor ZOBRIST_EP[ep and 7]
        ep
      } else {
        -1
      }

    halfMoveClock =
      if ((moving and 7) == PAWN || captured != EMPTY) 0 else halfMoveClock + 1

    val movedColor = sideToMove
    sideToMove = sideToMove xor 8
    h = h xor ZOBRIST_SIDE
    zobristHash = h

    if (isKingInCheck(movedColor)) {
      unmakeMove(move)
      return false
    }

    if (repCount < repHashes.size) {
      repHashes[repCount++] = zobristHash
    }
    return true
  }

  fun unmakeMove(move: Int) {
    histPly--
    repCount = histRepCount[histPly]
    val captured = histCaptured[histPly]
    castlingMask = histCastling[histPly]
    epSquare = histEp[histPly]
    halfMoveClock = histHalfMove[histPly]
    zobristHash = histHash[histPly]
    sideToMove = sideToMove xor 8

    val from = move and 0x3F
    val to = (move ushr 6) and 0x3F
    val promo = (move ushr 12) and 0x7
    val isEp = (move and FLAG_EP) != 0
    val isCastle = (move and FLAG_CASTLE) != 0

    val movedBack = if (promo != 0) sideToMove or PAWN else board[to]
    board[from] = movedBack

    if (isEp) {
      board[to] = EMPTY
      val capSq = (from and 56) or (to and 7)
      board[capSq] = captured
    } else {
      board[to] = captured
    }

    if (isCastle) {
      val rowBase = from and 56
      if ((to and 7) == 6) {
        board[rowBase + 7] = board[rowBase + 5]
        board[rowBase + 5] = EMPTY
      } else {
        board[rowBase] = board[rowBase + 3]
        board[rowBase + 3] = EMPTY
      }
    }
  }

  fun makeNullMove(): Int {
    val prevEp = epSquare
    if (epSquare != -1) {
      zobristHash = zobristHash xor ZOBRIST_EP[epSquare and 7]
      epSquare = -1
    }
    sideToMove = sideToMove xor 8
    zobristHash = zobristHash xor ZOBRIST_SIDE
    return prevEp
  }

  fun unmakeNullMove(prevEp: Int) {
    sideToMove = sideToMove xor 8
    zobristHash = zobristHash xor ZOBRIST_SIDE
    if (prevEp != -1) {
      epSquare = prevEp
      zobristHash = zobristHash xor ZOBRIST_EP[prevEp and 7]
    }
  }

  fun isKingInCheck(color: Int): Boolean {
    val targetKing = color or KING
    var kingSq = -1
    for (sq in 0 until 64) {
      if (board[sq] == targetKing) {
        kingSq = sq
        break
      }
    }
    if (kingSq == -1) return false
    return isSquareAttacked(kingSq ushr 3, kingSq and 7, color xor 8)
  }

  fun isSquareAttacked(row: Int, col: Int, byColor: Int): Boolean {
    val pawnDir = if (byColor == WHITE) 1 else -1
    val pRow = row + pawnDir
    if (pRow in 0..7) {
      val pawn = byColor or PAWN
      if (col - 1 >= 0 && board[(pRow shl 3) or (col - 1)] == pawn) return true
      if (col + 1 <= 7 && board[(pRow shl 3) or (col + 1)] == pawn) return true
    }

    val knight = byColor or KNIGHT
    for (i in 0 until 8) {
      val nr = row + KNIGHT_DR[i]
      val nc = col + KNIGHT_DC[i]
      if (nr in 0..7 && nc in 0..7 && board[(nr shl 3) or nc] == knight) return true
    }

    val king = byColor or KING
    for (dr in -1..1) {
      for (dc in -1..1) {
        if (dr == 0 && dc == 0) continue
        val nr = row + dr
        val nc = col + dc
        if (nr in 0..7 && nc in 0..7 && board[(nr shl 3) or nc] == king) return true
      }
    }

    val rook = byColor or ROOK
    val queen = byColor or QUEEN
    for (d in 0 until 4) {
      var nr = row + ORTHO_DR[d]
      var nc = col + ORTHO_DC[d]
      while (nr in 0..7 && nc in 0..7) {
        val p = board[(nr shl 3) or nc]
        if (p != EMPTY) {
          if (p == rook || p == queen) return true
          break
        }
        nr += ORTHO_DR[d]
        nc += ORTHO_DC[d]
      }
    }

    val bishop = byColor or BISHOP
    for (d in 0 until 4) {
      var nr = row + DIAG_DR[d]
      var nc = col + DIAG_DC[d]
      while (nr in 0..7 && nc in 0..7) {
        val p = board[(nr shl 3) or nc]
        if (p != EMPTY) {
          if (p == bishop || p == queen) return true
          break
        }
        nr += DIAG_DR[d]
        nc += DIAG_DC[d]
      }
    }

    return false
  }

  fun generatePseudoMoves(out: IntArray, capturesOnly: Boolean = false): Int {
    var count = 0
    val us = sideToMove
    val them = us xor 8

    for (sq in 0 until 64) {
      val piece = board[sq]
      if (piece == EMPTY || (piece and 8) != us) continue
      val r = sq ushr 3
      val c = sq and 7
      when (piece and 7) {
        PAWN -> {
          val dir = if (us == WHITE) -1 else 1
          val startRow = if (us == WHITE) 6 else 1
          val promoRow = if (us == WHITE) 0 else 7
          val nr = r + dir
          if (!capturesOnly && nr in 0..7) {
            val fwd = (nr shl 3) or c
            if (board[fwd] == EMPTY) {
              if (nr == promoRow) {
                out[count++] = packMove(sq, fwd, QUEEN)
                out[count++] = packMove(sq, fwd, KNIGHT)
                out[count++] = packMove(sq, fwd, ROOK)
                out[count++] = packMove(sq, fwd, BISHOP)
              } else {
                out[count++] = packMove(sq, fwd)
                if (r == startRow) {
                  val twoSq = ((r + dir * 2) shl 3) or c
                  if (board[twoSq] == EMPTY) {
                    out[count++] = packMove(sq, twoSq)
                  }
                }
              }
            }
          } else if (capturesOnly && nr == promoRow) {
            // Also include quiet queen promotions in quiescence
            val fwd = (nr shl 3) or c
            if (board[fwd] == EMPTY) {
              out[count++] = packMove(sq, fwd, QUEEN)
            }
          }
          if (nr in 0..7) {
            for (dc in intArrayOf(-1, 1)) {
              val nc = c + dc
              if (nc in 0..7) {
                val toSq = (nr shl 3) or nc
                val target = board[toSq]
                if (target != EMPTY && (target and 8) == them) {
                  if (nr == promoRow) {
                    out[count++] = packMove(sq, toSq, QUEEN)
                    out[count++] = packMove(sq, toSq, KNIGHT)
                    out[count++] = packMove(sq, toSq, ROOK)
                    out[count++] = packMove(sq, toSq, BISHOP)
                  } else {
                    out[count++] = packMove(sq, toSq)
                  }
                } else if (toSq == epSquare) {
                  out[count++] = packMove(sq, toSq, flags = FLAG_EP)
                }
              }
            }
          }
        }
        KNIGHT -> {
          for (i in 0 until 8) {
            val nr = r + KNIGHT_DR[i]
            val nc = c + KNIGHT_DC[i]
            if (nr in 0..7 && nc in 0..7) {
              val toSq = (nr shl 3) or nc
              val target = board[toSq]
              if (target == EMPTY) {
                if (!capturesOnly) out[count++] = packMove(sq, toSq)
              } else if ((target and 8) == them) {
                out[count++] = packMove(sq, toSq)
              }
            }
          }
        }
        BISHOP -> count = addSliding(sq, r, c, DIAG_DR, DIAG_DC, them, capturesOnly, out, count)
        ROOK -> count = addSliding(sq, r, c, ORTHO_DR, ORTHO_DC, them, capturesOnly, out, count)
        QUEEN -> {
          count = addSliding(sq, r, c, DIAG_DR, DIAG_DC, them, capturesOnly, out, count)
          count = addSliding(sq, r, c, ORTHO_DR, ORTHO_DC, them, capturesOnly, out, count)
        }
        KING -> {
          for (dr in -1..1) {
            for (dc in -1..1) {
              if (dr == 0 && dc == 0) continue
              val nr = r + dr
              val nc = c + dc
              if (nr in 0..7 && nc in 0..7) {
                val toSq = (nr shl 3) or nc
                val target = board[toSq]
                if (target == EMPTY) {
                  if (!capturesOnly) out[count++] = packMove(sq, toSq)
                } else if ((target and 8) == them) {
                  out[count++] = packMove(sq, toSq)
                }
              }
            }
          }
          if (!capturesOnly) {
            val homeRow = if (us == WHITE) 7 else 0
            if (r == homeRow && c == 4 && !isSquareAttacked(homeRow, 4, them)) {
              val ksBit = if (us == WHITE) 1 else 4
              val qsBit = if (us == WHITE) 2 else 8
              val rowBase = homeRow shl 3
              if ((castlingMask and ksBit) != 0 &&
                board[rowBase + 7] == (us or ROOK) &&
                board[rowBase + 5] == EMPTY &&
                board[rowBase + 6] == EMPTY &&
                !isSquareAttacked(homeRow, 5, them) &&
                !isSquareAttacked(homeRow, 6, them)
              ) {
                out[count++] = packMove(sq, rowBase + 6, flags = FLAG_CASTLE)
              }
              if ((castlingMask and qsBit) != 0 &&
                board[rowBase] == (us or ROOK) &&
                board[rowBase + 3] == EMPTY &&
                board[rowBase + 2] == EMPTY &&
                board[rowBase + 1] == EMPTY &&
                !isSquareAttacked(homeRow, 3, them) &&
                !isSquareAttacked(homeRow, 2, them)
              ) {
                out[count++] = packMove(sq, rowBase + 2, flags = FLAG_CASTLE)
              }
            }
          }
        }
      }
    }
    return count
  }

  private fun addSliding(
    fromSq: Int,
    r: Int,
    c: Int,
    drs: IntArray,
    dcs: IntArray,
    them: Int,
    capturesOnly: Boolean,
    out: IntArray,
    startCount: Int,
  ): Int {
    var count = startCount
    for (d in 0 until 4) {
      var nr = r + drs[d]
      var nc = c + dcs[d]
      while (nr in 0..7 && nc in 0..7) {
        val toSq = (nr shl 3) or nc
        val target = board[toSq]
        if (target == EMPTY) {
          if (!capturesOnly) out[count++] = packMove(fromSq, toSq)
        } else {
          if ((target and 8) == them) out[count++] = packMove(fromSq, toSq)
          break
        }
        nr += drs[d]
        nc += dcs[d]
      }
    }
    return count
  }

  fun hasNonPawnMaterial(color: Int): Boolean {
    for (sq in 0 until 64) {
      val p = board[sq]
      if (p != EMPTY && (p and 8) == color) {
        val t = p and 7
        if (t == KNIGHT || t == BISHOP || t == ROOK || t == QUEEN) return true
      }
    }
    return false
  }

  /**
   * Tapered PeSTO evaluation + pawn structure, bishop pair, and open files.
   * Returns score from the perspective of [sideToMove] in centipawns.
   */
  fun evaluate(richPositional: Boolean): Int {
    var mgWhite = 0
    var egWhite = 0
    var mgBlack = 0
    var egBlack = 0
    var phase = 0
    var whiteBishops = 0
    var blackBishops = 0

    val whitePawnFiles = IntArray(8)
    val blackPawnFiles = IntArray(8)

    for (sq in 0 until 64) {
      val p = board[sq]
      if (p == EMPTY) continue
      val color = p and 8
      val type = p and 7
      val isWhite = color == WHITE
      val pstSq = if (isWhite) sq else (sq xor 56)

      phase += PHASE_WEIGHTS[type]
      if (type == PAWN) {
        val file = sq and 7
        if (isWhite) whitePawnFiles[file]++ else blackPawnFiles[file]++
      } else if (type == BISHOP) {
        if (isWhite) whiteBishops++ else blackBishops++
      }

      val mgVal = MG_VALUE[type] + MG_PST[type][pstSq]
      val egVal = EG_VALUE[type] + EG_PST[type][pstSq]
      if (isWhite) {
        mgWhite += mgVal
        egWhite += egVal
      } else {
        mgBlack += mgVal
        egBlack += egVal
      }
    }

    if (whiteBishops >= 2) {
      mgWhite += 30
      egWhite += 45
    }
    if (blackBishops >= 2) {
      mgBlack += 30
      egBlack += 45
    }

    if (richPositional) {
      // Doubled, isolated pawns & rook open-file / passed pawn bonuses
      for (f in 0 until 8) {
        if (whitePawnFiles[f] > 1) {
          mgWhite -= 12 * (whitePawnFiles[f] - 1)
          egWhite -= 18 * (whitePawnFiles[f] - 1)
        }
        if (blackPawnFiles[f] > 1) {
          mgBlack -= 12 * (blackPawnFiles[f] - 1)
          egBlack -= 18 * (blackPawnFiles[f] - 1)
        }
        val wIso =
          whitePawnFiles[f] > 0 &&
            (f == 0 || whitePawnFiles[f - 1] == 0) &&
            (f == 7 || whitePawnFiles[f + 1] == 0)
        if (wIso) {
          mgWhite -= 14
          egWhite -= 16
        }
        val bIso =
          blackPawnFiles[f] > 0 &&
            (f == 0 || blackPawnFiles[f - 1] == 0) &&
            (f == 7 || blackPawnFiles[f + 1] == 0)
        if (bIso) {
          mgBlack -= 14
          egBlack -= 16
        }
      }

      // Passed pawns & rooks on open/semi-open files
      for (sq in 0 until 64) {
        val p = board[sq]
        if (p == EMPTY) continue
        val type = p and 7
        val r = sq ushr 3
        val c = sq and 7
        if (type == PAWN) {
          if ((p and 8) == WHITE) {
            if (isPassedWhitePawn(r, c)) {
              val bonus = PASSED_PAWN_BONUS[7 - r]
              mgWhite += bonus / 2
              egWhite += bonus
            }
          } else {
            if (isPassedBlackPawn(r, c)) {
              val bonus = PASSED_PAWN_BONUS[r]
              mgBlack += bonus / 2
              egBlack += bonus
            }
          }
        } else if (type == ROOK) {
          if ((p and 8) == WHITE) {
            if (whitePawnFiles[c] == 0) {
              val b = if (blackPawnFiles[c] == 0) 24 else 12
              mgWhite += b
              egWhite += b / 2
            }
          } else {
            if (blackPawnFiles[c] == 0) {
              val b = if (whitePawnFiles[c] == 0) 24 else 12
              mgBlack += b
              egBlack += b / 2
            }
          }
        }
      }
    }

    val clampedPhase = phase.coerceIn(0, 24)
    val mgScore = mgWhite - mgBlack
    val egScore = egWhite - egBlack
    val tapered = (mgScore * clampedPhase + egScore * (24 - clampedPhase)) / 24
    val tempo = if (sideToMove == WHITE) 10 else -10
    val finalWhitePerspective = tapered + tempo
    return if (sideToMove == WHITE) finalWhitePerspective else -finalWhitePerspective
  }

  private fun isPassedWhitePawn(r: Int, c: Int): Boolean {
    for (rr in r - 1 downTo 0) {
      for (cc in maxOf(0, c - 1)..minOf(7, c + 1)) {
        if (board[(rr shl 3) or cc] == (BLACK or PAWN)) return false
      }
    }
    return true
  }

  private fun isPassedBlackPawn(r: Int, c: Int): Boolean {
    for (rr in r + 1..7) {
      for (cc in maxOf(0, c - 1)..minOf(7, c + 1)) {
        if (board[(rr shl 3) or cc] == (WHITE or PAWN)) return false
      }
    }
    return true
  }

  companion object {
    const val EMPTY = 0
    const val WHITE = 0
    const val BLACK = 8
    const val PAWN = 1
    const val KNIGHT = 2
    const val BISHOP = 3
    const val ROOK = 4
    const val QUEEN = 5
    const val KING = 6

    const val FLAG_EP = 1 shl 15
    const val FLAG_CASTLE = 1 shl 16

    fun packMove(from: Int, to: Int, promo: Int = 0, flags: Int = 0): Int =
      from or (to shl 6) or (promo shl 12) or flags

    fun toChessMove(move: Int): ChessMove {
      val from = move and 0x3F
      val to = (move ushr 6) and 0x3F
      val promoCode = (move ushr 12) and 0x7
      val promo =
        when (promoCode) {
          KNIGHT -> PieceType.KNIGHT
          BISHOP -> PieceType.BISHOP
          ROOK -> PieceType.ROOK
          QUEEN -> PieceType.QUEEN
          else -> null
        }
      return ChessMove(
        from = Square(from ushr 3, from and 7),
        to = Square(to ushr 3, to and 7),
        promotion = promo,
        isEnPassant = (move and FLAG_EP) != 0,
        isCastling = (move and FLAG_CASTLE) != 0,
      )
    }

    private fun pieceToZobristIdx(piece: Int): Int {
      val type = (piece and 7) - 1
      val colorOffset = if ((piece and 8) != 0) 6 else 0
      return colorOffset + type
    }

    private val KNIGHT_DR = intArrayOf(-2, -2, -1, -1, 1, 1, 2, 2)
    private val KNIGHT_DC = intArrayOf(-1, 1, -2, 2, -2, 2, -1, 1)
    private val ORTHO_DR = intArrayOf(-1, 1, 0, 0)
    private val ORTHO_DC = intArrayOf(0, 0, -1, 1)
    private val DIAG_DR = intArrayOf(-1, -1, 1, 1)
    private val DIAG_DC = intArrayOf(-1, 1, -1, 1)

    private val PHASE_WEIGHTS = intArrayOf(0, 0, 1, 1, 2, 4, 0)
    val MG_VALUE = intArrayOf(0, 82, 337, 365, 477, 1025, 0)
    val EG_VALUE = intArrayOf(0, 94, 281, 297, 512, 936, 0)
    private val PASSED_PAWN_BONUS = intArrayOf(0, 8, 14, 24, 42, 70, 110, 0)

    private val CASTLING_MASK_UPDATE =
      IntArray(64) { sq ->
        when (sq) {
          0 -> 15 xor 8 // a8 -> black queenside
          4 -> 15 xor 12 // e8 -> black both
          7 -> 15 xor 4 // h8 -> black kingside
          56 -> 15 xor 2 // a1 -> white queenside
          60 -> 15 xor 3 // e1 -> white both
          63 -> 15 xor 1 // h1 -> white kingside
          else -> 15
        }
      }

    private val ZOBRIST_PIECE = Array(12) { LongArray(64) }
    private val ZOBRIST_CASTLING = LongArray(16)
    private val ZOBRIST_EP = LongArray(8)
    private val ZOBRIST_SIDE: Long

    init {
      var seed = 0x9E3779B97F4A7C15UL.toLong()
      fun nextRand(): Long {
        seed = seed xor (seed shl 13)
        seed = seed xor (seed ushr 7)
        seed = seed xor (seed shl 17)
        return seed
      }
      for (p in 0 until 12) {
        for (sq in 0 until 64) {
          ZOBRIST_PIECE[p][sq] = nextRand()
        }
      }
      for (i in 0 until 16) ZOBRIST_CASTLING[i] = nextRand()
      for (i in 0 until 8) ZOBRIST_EP[i] = nextRand()
      ZOBRIST_SIDE = nextRand()
    }

    // PeSTO Piece-Square Tables (row 0 = rank 8 from white perspective)
    private val MG_PST: Array<IntArray> =
      arrayOf(
        IntArray(64),
        // Pawn MG
        intArrayOf(
          0, 0, 0, 0, 0, 0, 0, 0,
          98, 134, 61, 95, 68, 126, 34, -11,
          -6, 7, 26, 31, 65, 56, 25, -20,
          -14, 13, 6, 21, 23, 12, 17, -23,
          -27, -2, -5, 12, 17, 6, 10, -25,
          -26, -4, -4, -10, 3, 3, 33, -12,
          -35, -1, -20, -23, -15, 24, 38, -22,
          0, 0, 0, 0, 0, 0, 0, 0,
        ),
        // Knight MG
        intArrayOf(
          -167, -89, -34, -49, 61, -97, -15, -107,
          -73, -41, 72, 36, 23, 62, 7, -17,
          -47, 60, 37, 65, 84, 129, 73, 44,
          -9, 17, 19, 53, 37, 69, 18, 22,
          -13, 4, 16, 13, 28, 19, 21, -8,
          -23, -9, 12, 10, 19, 17, 25, -16,
          -29, -53, -12, -3, -1, 18, -14, -19,
          -105, -21, -58, -33, -17, -28, -19, -23,
        ),
        // Bishop MG
        intArrayOf(
          -29, 4, -82, -37, -25, -42, 7, -8,
          -26, 16, -18, -13, 30, 59, 18, -47,
          -16, 37, 43, 40, 35, 50, 37, -2,
          -4, 5, 19, 50, 37, 37, 7, -2,
          -6, 13, 13, 26, 34, 12, 10, 4,
          0, 15, 15, 15, 14, 27, 18, 10,
          4, 15, 16, 0, 7, 21, 33, 1,
          -33, -3, -14, -21, -13, -12, -39, -21,
        ),
        // Rook MG
        intArrayOf(
          32, 42, 32, 51, 63, 9, 31, 43,
          27, 32, 58, 62, 80, 67, 26, 44,
          -5, 19, 26, 36, 17, 45, 61, 16,
          -24, -11, 7, 26, 24, 35, -8, -20,
          -36, -26, -12, -1, 9, -7, 6, -23,
          -45, -25, -16, -17, 3, 0, -5, -33,
          -44, -16, -20, -9, -1, 11, -6, -71,
          -19, -13, 1, 17, 16, 7, -37, -26,
        ),
        // Queen MG
        intArrayOf(
          -28, 0, 29, 12, 59, 44, 43, 45,
          -24, -39, -5, 1, -16, 57, 28, 54,
          -13, -17, 7, 8, 29, 56, 47, 57,
          -27, -27, -16, -16, -1, 17, -2, 1,
          -9, -26, -9, -10, -2, -4, 3, -3,
          -14, 2, -11, -2, -5, 2, 14, 5,
          -35, -8, 11, 2, 8, 15, -3, 1,
          -1, -18, -9, 10, -15, -25, -31, -50,
        ),
        // King MG
        intArrayOf(
          -65, 23, 16, -15, -56, -34, 2, 13,
          29, -1, -20, -7, -8, -4, -38, -29,
          -9, 24, 2, -16, -20, 6, 22, -22,
          -17, -20, -12, -27, -30, -25, -14, -36,
          -49, -1, -27, -39, -46, -44, -33, -51,
          -14, -14, -22, -46, -44, -30, -15, -27,
          1, 7, -8, -64, -43, -16, 9, 8,
          -15, 36, 12, -54, 8, -28, 24, 14,
        ),
      )

    private val EG_PST: Array<IntArray> =
      arrayOf(
        IntArray(64),
        // Pawn EG
        intArrayOf(
          0, 0, 0, 0, 0, 0, 0, 0,
          178, 173, 158, 134, 147, 132, 165, 187,
          94, 100, 85, 67, 56, 53, 82, 84,
          32, 24, 13, 5, -2, 4, 17, 17,
          13, 9, -3, -7, -7, -8, 3, -1,
          4, 7, -6, 1, 0, -5, -1, -8,
          13, 8, 8, 10, 13, 0, 2, -7,
          0, 0, 0, 0, 0, 0, 0, 0,
        ),
        // Knight EG
        intArrayOf(
          -58, -38, -13, -28, -31, -27, -63, -99,
          -25, -8, -25, -2, -9, -25, -24, -52,
          -24, -20, 10, 9, -1, -9, -19, -41,
          -17, 3, 22, 22, 22, 11, 8, -18,
          -18, -6, 16, 25, 16, 17, 4, -18,
          -23, -3, -1, 15, 10, -3, -20, -22,
          -42, -20, -10, -5, -2, -20, -23, -44,
          -29, -51, -23, -15, -22, -18, -50, -64,
        ),
        // Bishop EG
        intArrayOf(
          -14, -21, -11, -8, -7, -9, -17, -24,
          -8, -4, 7, -12, -3, -13, -4, -14,
          2, -8, 0, -1, -2, 6, 0, 4,
          -3, 9, 12, 9, 14, 10, 3, 2,
          -6, 3, 13, 19, 7, 10, -3, -9,
          -12, -3, 8, 10, 13, 3, -7, -15,
          -14, -18, -7, -1, 4, -9, -15, -27,
          -23, -9, -23, -5, -9, -16, -5, -17,
        ),
        // Rook EG
        intArrayOf(
          13, 10, 18, 15, 12, 12, 8, 5,
          11, 13, 13, 11, -3, 3, 8, 3,
          7, 7, 7, 5, 4, -3, -5, -3,
          4, 3, 13, 1, 2, 1, -1, 2,
          3, 5, 8, 4, -5, -6, -8, -11,
          -4, 0, -5, -1, -7, -12, -8, -16,
          -6, -6, 0, 2, -9, -9, -11, -3,
          -9, 2, 3, -1, -5, -13, 4, -20,
        ),
        // Queen EG
        intArrayOf(
          -9, 22, 22, 27, 27, 19, 10, 20,
          -17, 20, 32, 41, 58, 25, 30, 0,
          -20, 6, 9, 49, 47, 35, 19, 9,
          3, 22, 24, 45, 57, 40, 57, 36,
          -18, 28, 19, 47, 31, 34, 39, 23,
          -16, -27, 15, 6, 9, 17, 10, 5,
          -22, -23, -30, -16, -16, -23, -36, -32,
          -33, -28, -22, -43, -5, -32, -20, -41,
        ),
        // King EG
        intArrayOf(
          -74, -35, -18, -18, -11, 15, 4, -17,
          -12, 17, 14, 17, 17, 38, 23, 11,
          10, 17, 23, 15, 20, 45, 44, 13,
          -8, 22, 24, 27, 26, 33, 26, 3,
          -18, -4, 21, 24, 27, 23, 9, -11,
          -19, -3, 11, 21, 23, 16, 7, -9,
          -27, -11, 4, 13, 14, 4, -5, -17,
          -53, -34, -21, -11, -28, -14, -24, -43,
        ),
      )
  }
}
