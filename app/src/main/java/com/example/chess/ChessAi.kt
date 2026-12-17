package com.example.chess

import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.ensureActive

class ChessAi {

  private data class AiConfig(
    val maxDepth: Int,
    val timeBudgetMs: Long,
    val useQuiescence: Boolean,
    val useBook: Boolean,
    val useNullMove: Boolean,
    val useLmr: Boolean,
    val richEval: Boolean,
    val noiseCp: Int,
    val blunderChance: Double,
  )

  private fun configForLevel(level: Int): AiConfig =
    when (level.coerceIn(1, 10)) {
      1 -> AiConfig(1, 120L, false, false, false, false, false, 240, 0.38)
      2 -> AiConfig(1, 150L, false, false, false, false, false, 120, 0.16)
      3 -> AiConfig(2, 200L, false, false, false, false, false, 65, 0.05)
      4 -> AiConfig(2, 260L, true, false, false, false, false, 25, 0.0)
      5 -> AiConfig(3, 380L, true, true, false, false, true, 10, 0.0)
      6 -> AiConfig(3, 550L, true, true, false, false, true, 0, 0.0)
      7 -> AiConfig(4, 750L, true, true, true, false, true, 0, 0.0)
      8 -> AiConfig(5, 1100L, true, true, true, true, true, 0, 0.0)
      9 -> AiConfig(6, 1650L, true, true, true, true, true, 0, 0.0)
      else -> AiConfig(8, 2400L, true, true, true, true, true, 0, 0.0)
    }

  suspend fun findBestMove(state: ChessGameState, level: Int): ChessMove? {
    val legalMoves = ChessEngine.getLegalMoves(state)
    if (legalMoves.isEmpty()) return null
    if (legalMoves.size == 1) return legalMoves.first()

    val cfg = configForLevel(level)

    // Opening book for levels 5-10
    if (cfg.useBook && state.moveHistory.size < 8) {
      val bookMove = pickBookMove(state, legalMoves)
      if (bookMove != null) return bookMove
    }

    // Level 1/2 occasional beginner mistake
    if (cfg.blunderChance > 0.0 && Random.nextDouble() < cfg.blunderChance) {
      val nonCatastrophic = legalMoves.shuffled().first()
      return nonCatastrophic
    }

    val searchResult = runSearch(state, cfg)
    return searchResult.first ?: legalMoves.first()
  }

  suspend fun findHint(state: ChessGameState): HintSuggestion? {
    val legalMoves = ChessEngine.getLegalMoves(state)
    if (legalMoves.isEmpty()) return null

    // Use strong Level 8 search for reliable move hints
    val hintCfg = AiConfig(6, 850L, true, true, true, true, true, 0, 0.0)
    val bookMove = if (state.moveHistory.size < 8) pickBookMove(state, legalMoves) else null
    val (bestMove, scoreCp) =
      if (bookMove != null) bookMove to 25 else runSearch(state, hintCfg)

    val chosen = bestMove ?: legalMoves.first()
    val nextState = ChessEngine.applyMove(state, chosen)
    val san = nextState.moveHistory.lastOrNull()?.san ?: chosen.toUci()

    val whiteCp = if (state.turn == PieceColor.WHITE) scoreCp else -scoreCp
    val evalText =
      when {
        abs(scoreCp) > MATE_THRESHOLD -> {
          val plies = (MATE_SCORE - abs(scoreCp)).coerceAtLeast(1)
          val movesToMate = (plies + 1) / 2
          if (scoreCp > 0) "Skakmat dalam $movesToMate langkah" else "Bertahan dari skakmat"
        }
        else -> {
          val pawns = whiteCp / 100.0
          val sign = if (pawns > 0.05) "+" else ""
          "Evaluasi $sign${"%.1f".format(pawns)}"
        }
      }

    return HintSuggestion(move = chosen, san = san, evalText = evalText)
  }

  private suspend fun runSearch(
    state: ChessGameState,
    cfg: AiConfig,
  ): Pair<ChessMove?, Int> {
    val sb = SearchBoard()
    sb.loadFrom(state)

    val ttSize = 1 shl 16 // 65536 entries
    val ttMask = ttSize - 1
    val ttKeys = LongArray(ttSize)
    val ttScores = IntArray(ttSize)
    val ttDepths = IntArray(ttSize)
    val ttFlags = ByteArray(ttSize)
    val ttMoves = IntArray(ttSize)

    val killers = Array(MAX_PLY) { IntArray(2) }
    val history = Array(64) { IntArray(64) }
    val moveBufs = Array(MAX_PLY) { IntArray(256) }

    val startTime = System.currentTimeMillis()
    var bestRootMove = 0
    var bestRootScore = 0
    var nodes = 0
    var timeUp = false

    suspend fun checkTimeAndCancel() {
      if ((nodes and 1023) == 0) {
        coroutineContext.ensureActive()
        if (System.currentTimeMillis() - startTime >= cfg.timeBudgetMs) {
          timeUp = true
        }
      }
    }

    fun scoreMove(move: Int, ttMove: Int, ply: Int): Int {
      if (move == ttMove) return 2_000_000
      val from = move and 0x3F
      val to = (move ushr 6) and 0x3F
      val promo = (move ushr 12) and 0x7
      val target = sb.board[to]
      val isEp = (move and SearchBoard.FLAG_EP) != 0

      if (target != SearchBoard.EMPTY || isEp) {
        val victimType = if (isEp) SearchBoard.PAWN else (target and 7)
        val attackerType = sb.board[from] and 7
        return 1_000_000 + victimType * 100 - attackerType
      }
      if (promo != 0) return 950_000 + promo * 50
      if (ply < MAX_PLY) {
        if (move == killers[ply][0]) return 800_000
        if (move == killers[ply][1]) return 750_000
      }
      return history[from][to]
    }

    fun sortMoves(moves: IntArray, count: Int, ttMove: Int, ply: Int) {
      val scores = IntArray(count)
      for (i in 0 until count) scores[i] = scoreMove(moves[i], ttMove, ply)
      for (i in 1 until count) {
        val m = moves[i]
        val s = scores[i]
        var j = i - 1
        while (j >= 0 && scores[j] < s) {
          moves[j + 1] = moves[j]
          scores[j + 1] = scores[j]
          j--
        }
        moves[j + 1] = m
        scores[j + 1] = s
      }
    }

    suspend fun quiescence(alphaInit: Int, beta: Int, ply: Int): Int {
      nodes++
      checkTimeAndCancel()
      if (timeUp || ply >= MAX_PLY - 1) return sb.evaluate(cfg.richEval)

      val standPat = sb.evaluate(cfg.richEval)
      if (standPat >= beta) return beta
      var alpha = if (standPat > alphaInit) standPat else alphaInit

      val moves = moveBufs[ply]
      val count = sb.generatePseudoMoves(moves, capturesOnly = true)
      sortMoves(moves, count, 0, ply)

      for (i in 0 until count) {
        val move = moves[i]
        if (!sb.makeMove(move)) continue
        val score = -quiescence(-beta, -alpha, ply + 1)
        sb.unmakeMove(move)
        if (timeUp) return alpha
        if (score >= beta) return beta
        if (score > alpha) alpha = score
      }
      return alpha
    }

    suspend fun alphaBeta(
      depth: Int,
      alphaInit: Int,
      betaInit: Int,
      ply: Int,
      allowNull: Boolean,
    ): Int {
      nodes++
      checkTimeAndCancel()
      if (timeUp) return 0

      if (ply > 0) {
        if (sb.halfMoveClock >= 100 || sb.isThreefoldOrTwofoldInSearch()) return 0
      }

      if (depth <= 0) {
        return if (cfg.useQuiescence) quiescence(alphaInit, betaInit, ply)
        else sb.evaluate(cfg.richEval)
      }
      if (ply >= MAX_PLY - 1) return sb.evaluate(cfg.richEval)

      var alpha = alphaInit
      val beta = betaInit

      val hash = sb.zobristHash
      val ttIdx = (hash and ttMask.toLong()).toInt()
      var ttMove = 0
      if (ttKeys[ttIdx] == hash) {
        ttMove = ttMoves[ttIdx]
        if (ttDepths[ttIdx] >= depth && ply > 0) {
          val ttScore = decodeTtScore(ttScores[ttIdx], ply)
          when (ttFlags[ttIdx]) {
            TT_EXACT -> return ttScore
            TT_LOWER -> if (ttScore >= beta) return ttScore
            TT_UPPER -> if (ttScore <= alpha) return ttScore
          }
        }
      }

      val inCheck = sb.isKingInCheck(sb.sideToMove)
      val effectiveDepth = if (inCheck) depth + 1 else depth

      // Null-move pruning
      if (cfg.useNullMove &&
        allowNull &&
        !inCheck &&
        ply > 0 &&
        effectiveDepth >= 3 &&
        sb.hasNonPawnMaterial(sb.sideToMove)
      ) {
        val prevEp = sb.makeNullMove()
        val r = if (effectiveDepth >= 6) 3 else 2
        val nullScore = -alphaBeta(effectiveDepth - 1 - r, -beta, -beta + 1, ply + 1, false)
        sb.unmakeNullMove(prevEp)
        if (timeUp) return 0
        if (nullScore >= beta) return beta
      }

      val moves = moveBufs[ply]
      val count = sb.generatePseudoMoves(moves, capturesOnly = false)
      sortMoves(moves, count, ttMove, ply)

      var legalCount = 0
      var bestMove = 0
      var bestScore = -INF
      val origAlpha = alpha

      for (i in 0 until count) {
        val move = moves[i]
        val to = (move ushr 6) and 0x3F
        val isCapture = sb.board[to] != SearchBoard.EMPTY || (move and SearchBoard.FLAG_EP) != 0
        val isPromo = ((move ushr 12) and 0x7) != 0

        if (!sb.makeMove(move)) continue
        legalCount++

        var score: Int
        if (legalCount == 1) {
          score = -alphaBeta(effectiveDepth - 1, -beta, -alpha, ply + 1, true)
        } else {
          // Late Move Reductions (LMR) for quiet late moves
          var reduction = 0
          if (cfg.useLmr &&
            effectiveDepth >= 3 &&
            legalCount >= 4 &&
            !inCheck &&
            !isCapture &&
            !isPromo
          ) {
            reduction = if (legalCount >= 10 && effectiveDepth >= 5) 2 else 1
          }

          score = -alphaBeta(effectiveDepth - 1 - reduction, -alpha - 1, -alpha, ply + 1, true)
          if (!timeUp && score > alpha && reduction > 0) {
            score = -alphaBeta(effectiveDepth - 1, -alpha - 1, -alpha, ply + 1, true)
          }
          if (!timeUp && score > alpha && score < beta) {
            score = -alphaBeta(effectiveDepth - 1, -beta, -alpha, ply + 1, true)
          }
        }

        sb.unmakeMove(move)
        if (timeUp) return 0

        if (score > bestScore) {
          bestScore = score
          bestMove = move
        }
        if (score > alpha) {
          alpha = score
          if (alpha >= beta) {
            if (!isCapture && ply < MAX_PLY) {
              if (killers[ply][0] != move) {
                killers[ply][1] = killers[ply][0]
                killers[ply][0] = move
              }
              val from = move and 0x3F
              history[from][to] = (history[from][to] + effectiveDepth * effectiveDepth).coerceAtMost(500_000)
            }
            break
          }
        }
      }

      if (legalCount == 0) {
        return if (inCheck) -MATE_SCORE + ply else 0
      }

      // Store in TT
      ttKeys[ttIdx] = hash
      ttMoves[ttIdx] = bestMove
      ttDepths[ttIdx] = effectiveDepth
      ttScores[ttIdx] = encodeTtScore(bestScore, ply)
      ttFlags[ttIdx] =
        when {
          bestScore <= origAlpha -> TT_UPPER
          bestScore >= beta -> TT_LOWER
          else -> TT_EXACT
        }

      return bestScore
    }

    // Root moves list (filtered for noise on lower levels)
    val rootMovesBuf = IntArray(256)
    val pseudoCount = sb.generatePseudoMoves(rootMovesBuf, capturesOnly = false)
    val legalRootMoves = mutableListOf<Int>()
    for (i in 0 until pseudoCount) {
      if (sb.makeMove(rootMovesBuf[i])) {
        legalRootMoves.add(rootMovesBuf[i])
        sb.unmakeMove(rootMovesBuf[i])
      }
    }
    if (legalRootMoves.isEmpty()) return null to 0

    // Iterative deepening
    for (d in 1..cfg.maxDepth) {
      if (timeUp) break
      val scoredRoot = ArrayList<Pair<Int, Int>>(legalRootMoves.size)
      var alpha = -INF
      val beta = INF
      var localBestMove = legalRootMoves[0]
      var localBestScore = -INF

      // Put previous best move first
      if (bestRootMove != 0) {
        val idx = legalRootMoves.indexOf(bestRootMove)
        if (idx > 0) {
          legalRootMoves[idx] = legalRootMoves[0]
          legalRootMoves[0] = bestRootMove
        }
      }

      for (move in legalRootMoves) {
        sb.makeMove(move)
        val score = -alphaBeta(d - 1, -beta, -alpha, 1, true)
        sb.unmakeMove(move)
        if (timeUp) break
        scoredRoot.add(move to score)
        if (score > localBestScore) {
          localBestScore = score
          localBestMove = move
        }
        if (score > alpha) alpha = score
      }

      if (!timeUp && scoredRoot.isNotEmpty()) {
        if (cfg.noiseCp > 0 && d == cfg.maxDepth) {
          val noisyPick =
            scoredRoot.maxByOrNull { (_, sc) ->
              sc + Random.nextInt(-cfg.noiseCp, cfg.noiseCp + 1)
            }
          if (noisyPick != null) {
            bestRootMove = noisyPick.first
            bestRootScore = noisyPick.second
          }
        } else {
          bestRootMove = localBestMove
          bestRootScore = localBestScore
        }
        if (abs(bestRootScore) > MATE_THRESHOLD) break
      }
    }

    val finalMoveInt = if (bestRootMove != 0) bestRootMove else legalRootMoves.first()
    val rawChessMove = SearchBoard.toChessMove(finalMoveInt)
    val matchedLegal =
      ChessEngine.getLegalMoves(state).firstOrNull {
        it.from == rawChessMove.from &&
          it.to == rawChessMove.to &&
          it.promotion == rawChessMove.promotion
      }
    return matchedLegal to bestRootScore
  }

  private fun pickBookMove(state: ChessGameState, legalMoves: List<ChessMove>): ChessMove? {
    if (state.moveHistory.isEmpty() &&
      state.toPositionKey() != "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -"
    ) {
      return null
    }
    val uciHistory = state.moveHistory.joinToString(" ") { it.move.toUci() }
    val candidates = OPENING_BOOK[uciHistory] ?: return null
    val valid = candidates.mapNotNull { bookUci ->
      legalMoves.firstOrNull { it.toUci() == bookUci }
    }
    return if (valid.isNotEmpty()) valid.random() else null
  }

  private fun encodeTtScore(score: Int, ply: Int): Int =
    when {
      score > MATE_THRESHOLD -> score + ply
      score < -MATE_THRESHOLD -> score - ply
      else -> score
    }

  private fun decodeTtScore(score: Int, ply: Int): Int =
    when {
      score > MATE_THRESHOLD -> score - ply
      score < -MATE_THRESHOLD -> score + ply
      else -> score
    }

  companion object {
    private const val INF = 1_000_000
    private const val MATE_SCORE = 500_000
    private const val MATE_THRESHOLD = 450_000
    private const val MAX_PLY = 64

    private const val TT_EXACT: Byte = 0
    private const val TT_LOWER: Byte = 1
    private const val TT_UPPER: Byte = 2

    private val OPENING_BOOK: Map<String, List<String>> =
      mapOf(
        "" to listOf("e2e4", "d2d4", "c2c4", "g1f3"),
        "e2e4" to listOf("e7e5", "c7c5", "e7e6", "c7c6"),
        "d2d4" to listOf("d7d5", "g8f6", "e7e6"),
        "c2c4" to listOf("e7e5", "g8f6", "c7c5"),
        "g1f3" to listOf("d7d5", "g8f6", "c7c5"),
        "e2e4 e7e5" to listOf("g1f3", "f1c4"),
        "e2e4 e7e5 g1f3" to listOf("b8c6", "g8f6"),
        "e2e4 e7e5 g1f3 b8c6" to listOf("f1b5", "f1c4", "d2d4"),
        "e2e4 e7e5 g1f3 b8c6 f1b5" to listOf("a7a6", "g8f6"),
        "e2e4 e7e5 g1f3 b8c6 f1c4" to listOf("f1c5", "g8f6"),
        "e2e4 c7c5" to listOf("g1f3", "b1c3"),
        "e2e4 c7c5 g1f3" to listOf("d7d6", "b8c6", "e7e6"),
        "e2e4 c7c5 g1f3 d7d6" to listOf("d2d4"),
        "e2e4 e7e6" to listOf("d2d4"),
        "e2e4 e7e6 d2d4" to listOf("d7d5"),
        "e2e4 c7c6" to listOf("d2d4"),
        "e2e4 c7c6 d2d4" to listOf("d7d5"),
        "d2d4 d7d5" to listOf("c2c4", "g1f3", "c1f4"),
        "d2d4 d7d5 c2c4" to listOf("e7e6", "c7c6"),
        "d2d4 g8f6" to listOf("c2c4", "g1f3"),
        "d2d4 g8f6 c2c4" to listOf("e7e6", "g7g6"),
      )
  }
}
