package com.example

import androidx.compose.ui.geometry.Offset
import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.MoveGenerator
import com.example.chess.core.Square
import com.example.chess.ui.components.computePieceSlideTransition
import com.example.chess.ui.components.squareToColRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun pieceSlideComputesNormalFlippedAndCastlingCoordinates() {
        val start = ChessPosition.standardStart()
        val e4 = MoveGenerator.findLegalMove(start, "e2e4")!!
        val afterE4 = start.applyMove(e4)

        val slide = computePieceSlideTransition(start, afterE4, e4, isFlipped = false, animationSpeed = 1.0f)
        assertNotNull(slide)
        assertEquals(Square.fromAlgebraic("e4"), slide!!.destSquare)
        assertEquals(Offset(4f, 6f), slide.startColRow)
        assertEquals(Offset(4f, 4f), slide.endColRow)

        val flippedSlide = computePieceSlideTransition(start, afterE4, null, isFlipped = true, animationSpeed = 1.0f)
        assertNotNull(flippedSlide)
        assertEquals(Offset(3f, 1f), flippedSlide!!.startColRow)
        assertEquals(Offset(3f, 3f), flippedSlide.endColRow)

        // Castling animates both King and Rook
        val castlePos = FenCodec.parse("4k3/8/8/8/8/8/8/4K2R w K - 0 1")
        val castleMove = MoveGenerator.findLegalMove(castlePos, "e1g1")!!
        val afterCastle = castlePos.applyMove(castleMove)
        val castleSlide = computePieceSlideTransition(castlePos, afterCastle, null, isFlipped = false, animationSpeed = 1.0f)
        assertNotNull(castleSlide)
        assertEquals(Square.fromAlgebraic("g1"), castleSlide!!.destSquare)
        assertEquals(Square.fromAlgebraic("f1"), castleSlide.rookDestSquare)
        assertEquals(squareToColRow(Square.fromAlgebraic("h1")!!, false), castleSlide.rookStartColRow)
        assertEquals(squareToColRow(Square.fromAlgebraic("f1")!!, false), castleSlide.rookEndColRow)

        // Full board reset does not trigger spurious animation
        assertNull(computePieceSlideTransition(afterCastle, start, null, isFlipped = false, animationSpeed = 1.0f))
    }
}
