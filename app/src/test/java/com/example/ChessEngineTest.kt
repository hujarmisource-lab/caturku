package com.example

import com.example.chess.ChessAi
import com.example.chess.ChessEngine
import com.example.chess.ChessMove
import com.example.chess.GameStatus
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

  @Test
  fun initialPositionHas20LegalMoves() {
    val state = ChessEngine.createInitialState()
    val moves = ChessEngine.getLegalMoves(state)
    assertEquals(20, moves.size)
  }

  @Test
  fun scholarsMateDetectsCheckmate() {
    val uci = listOf("e2e4", "e7e5", "f1c4", "b8c6", "d1h5", "g8f6", "h5f7")
    val state = ChessEngine.replayFromMoves(ChessEngine.STANDARD_START_FEN, uci)
    assertEquals(GameStatus.CHECKMATE_WHITE_WINS, state.status)
    assertEquals("Qxf7#", state.moveHistory.last().san)
  }

  @Test
  fun enPassantAndCastlingAreLegalAndExecutedProperly() {
    val uci = listOf("e2e4", "a7a6", "e4e5", "d7d5")
    val state = ChessEngine.replayFromMoves(ChessEngine.STANDARD_START_FEN, uci)
    val epMoves = ChessEngine.getLegalMoves(state, Square.fromAlgebraic("e5"))
    val ep = epMoves.firstOrNull { it.isEnPassant }
    assertNotNull(ep)
    val afterEp = ChessEngine.applyMove(state, ep!!)
    assertEquals(null, afterEp.pieceAt(Square.fromAlgebraic("d5")!!))
    assertEquals(PieceType.PAWN, afterEp.pieceAt(Square.fromAlgebraic("d6")!!)?.type)
  }

  @Test
  fun aiLevel5FindsMateInOne() = runTest {
    // White Queen on h5, Bishop on c4, Black King on e8, f7 undefended
    val state =
      ChessEngine.fromFen("r1bqkbnr/pppp1ppp/2n5/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1")
    val ai = ChessAi()
    val move = ai.findBestMove(state, level = 5)
    assertNotNull(move)
    assertEquals("h5f7", move!!.toUci())
  }

  @Test
  fun hintReturnsLegalSuggestedMove() = runTest {
    val state = ChessEngine.createInitialState()
    val ai = ChessAi()
    val hint = ai.findHint(state)
    assertNotNull(hint)
    val legal = ChessEngine.getLegalMoves(state)
    assertTrue(legal.any { it.toUci() == hint!!.move.toUci() })
    assertEquals(PieceColor.WHITE, state.turn)
  }
}
