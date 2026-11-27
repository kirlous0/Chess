package com.example.chess.core

data class PgnGame(
    val headers: Map<String, String>,
    val initialFen: String,
    val moves: List<Move>,
    val sanMoves: List<String>,
    val result: String,
    val variant: ChessVariant
)

object PgnCodec {
    fun export(
        headers: Map<String, String>,
        initialPosition: ChessPosition,
        moves: List<Move>,
        sanMoves: List<String>,
        result: GameResult
    ): String {
        val sb = StringBuilder()
        val allHeaders = LinkedHashMap<String, String>()
        allHeaders["Event"] = headers["Event"] ?: "Rukn Chess Offline Game"
        allHeaders["Site"] = headers["Site"] ?: "Device Local"
        allHeaders["Date"] = headers["Date"] ?: "2026.11.27"
        allHeaders["White"] = headers["White"] ?: "Player"
        allHeaders["Black"] = headers["Black"] ?: "Engine"
        allHeaders["Result"] = result.pgnResult
        if (initialPosition.variant != ChessVariant.STANDARD) {
            allHeaders["Variant"] = initialPosition.variant.displayNameEn
        }
        val startFen = FenCodec.serialize(initialPosition)
        if (startFen != ChessPosition.INITIAL_FEN) {
            allHeaders["SetUp"] = "1"
            allHeaders["FEN"] = startFen
        }
        headers.forEach { (k, v) -> if (!allHeaders.containsKey(k)) allHeaders[k] = v }

        for ((k, v) in allHeaders) {
            sb.append('[').append(k).append(" \"").append(v.replace("\"", "'")).append("\"]\n")
        }
        sb.append('\n')

        var moveNumber = initialPosition.fullMoveNumber
        var isWhiteTurn = initialPosition.sideToMove == PieceColor.WHITE
        if (!isWhiteTurn && sanMoves.isNotEmpty()) {
            sb.append("$moveNumber... ")
        }
        sanMoves.forEachIndexed { idx, san ->
            if (isWhiteTurn) {
                sb.append("$moveNumber. ")
            }
            sb.append(san).append(' ')
            if (!isWhiteTurn) moveNumber++
            isWhiteTurn = !isWhiteTurn
            if ((idx + 1) % 10 == 0) sb.append('\n')
        }
        sb.append(result.pgnResult)
        return sb.toString().trim()
    }

    fun parse(pgn: String): PgnGame {
        val headers = LinkedHashMap<String, String>()
        val headerRegex = Regex("""\[(\w+)\s+"([^"]*)"\]""")
        for (match in headerRegex.findAll(pgn)) {
            headers[match.groupValues[1]] = match.groupValues[2]
        }

        val variantStr = headers["Variant"] ?: ""
        val variant = when {
            variantStr.contains("960", ignoreCase = true) -> ChessVariant.CHESS960
            variantStr.contains("Three", ignoreCase = true) -> ChessVariant.THREE_CHECK
            variantStr.contains("Hill", ignoreCase = true) -> ChessVariant.KING_OF_THE_HILL
            else -> ChessVariant.STANDARD
        }

        val initialFen = headers["FEN"] ?: ChessPosition.INITIAL_FEN
        var pos = FenCodec.parse(initialFen, variant)

        // Strip headers, comments {...}, variations (...), NAGs ($n), and move numbers
        var body = pgn.replace(headerRegex, " ")
        body = stripCommentsAndVariations(body)
        val tokens = body.split(Regex("\\s+")).filter { it.isNotBlank() }

        val moves = mutableListOf<Move>()
        val sans = mutableListOf<String>()
        var result = headers["Result"] ?: "*"

        for (tok in tokens) {
            if (tok in setOf("1-0", "0-1", "1/2-1/2", "*")) {
                result = tok
                break
            }
            if (tok.startsWith("$")) continue
            val cleanTok = tok.replace(Regex("^\\d+\\.+"), "")
            if (cleanTok.isBlank()) continue
            val move = SanCodec.parseSan(pos, cleanTok) ?: break
            val san = SanCodec.toSan(pos, move)
            moves.add(move)
            sans.add(san)
            pos = pos.applyMove(move)
        }

        return PgnGame(
            headers = headers,
            initialFen = initialFen,
            moves = moves,
            sanMoves = sans,
            result = result,
            variant = variant
        )
    }

    private fun stripCommentsAndVariations(input: String): String {
        val sb = StringBuilder(input.length)
        var inBrace = false
        var parenDepth = 0
        for (c in input) {
            when {
                c == '{' -> inBrace = true
                c == '}' -> inBrace = false
                inBrace -> Unit
                c == '(' -> parenDepth++
                c == ')' -> if (parenDepth > 0) parenDepth--
                parenDepth > 0 -> Unit
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }
}
