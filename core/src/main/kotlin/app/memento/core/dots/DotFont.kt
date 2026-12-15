package app.memento.core.dots

/**
 * MEMENTO's own dot-matrix type: a 5x7 grid font drawn as dots.
 *
 * It is original to this project (not traced from any existing font), so it carries no licence.
 * Glyphs are defined as rows of '#' (dot) and '.' (empty). Glyphs can be narrower than five
 * columns ('.', ':', ' '), which keeps numbers like "34.2" tight.
 *
 * The font is pure data: the app draws it with Compose on screen and with android.graphics into
 * bitmaps for the home-screen widget, so both surfaces look identical.
 */
object DotFont {

    const val ROWS = 7

    /** Empty columns between two glyphs. */
    const val TRACKING = 1

    private val glyphs: Map<Char, List<String>> = buildMap {
        put('0', listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."))
        put('1', listOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."))
        put('2', listOf(".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"))
        put('3', listOf(".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###."))
        put('4', listOf("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."))
        put('5', listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."))
        put('6', listOf("..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."))
        put('7', listOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."))
        put('8', listOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."))
        put('9', listOf(".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."))
        put('%', listOf("##..#", "##..#", "...#.", "..#..", ".#...", "#..##", "#..##"))
        put('.', listOf(".", ".", ".", ".", ".", ".", "#"))
        put(',', listOf("..", "..", "..", "..", "..", ".#", "#."))
        put(':', listOf(".", ".", "#", ".", "#", ".", "."))
        put('-', listOf("...", "...", "...", "###", "...", "...", "..."))
        put('/', listOf("....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#...."))
        put(' ', listOf("...", "...", "...", "...", "...", "...", "..."))
        put('A', listOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"))
        put('B', listOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."))
        put('C', listOf(".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."))
        put('D', listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."))
        put('E', listOf("#####", "#....", "#....", "####.", "#....", "#....", "#####"))
        put('F', listOf("#####", "#....", "#....", "####.", "#....", "#....", "#...."))
        put('G', listOf(".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###."))
        put('H', listOf("#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"))
        put('I', listOf("###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"))
        put('J', listOf("..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."))
        put('K', listOf("#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"))
        put('L', listOf("#....", "#....", "#....", "#....", "#....", "#....", "#####"))
        put('M', listOf("#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"))
        put('N', listOf("#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"))
        put('O', listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."))
        put('P', listOf("####.", "#...#", "#...#", "####.", "#....", "#....", "#...."))
        put('Q', listOf(".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"))
        put('R', listOf("####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"))
        put('S', listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####."))
        put('T', listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."))
        put('U', listOf("#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."))
        put('V', listOf("#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."))
        put('W', listOf("#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."))
        put('X', listOf("#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"))
        put('Y', listOf("#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."))
        put('Z', listOf("#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"))
    }

    fun supports(c: Char): Boolean = c.uppercaseChar() in glyphs

    fun glyph(c: Char): List<String> = glyphs[c.uppercaseChar()] ?: glyphs.getValue(' ')

    /** Lays out [text] into dot positions. Unknown characters render as a space. */
    fun layout(text: String): DotLayout {
        val dots = ArrayList<Dot>()
        var x = 0
        text.forEachIndexed { index, c ->
            val g = glyph(c)
            val width = g[0].length
            for (row in 0 until ROWS) {
                val line = g[row]
                for (col in 0 until width) if (line[col] == '#') dots += Dot(x + col, row)
            }
            x += width
            if (index != text.lastIndex) x += TRACKING
        }
        return DotLayout(columns = x, rows = ROWS, dots = dots)
    }
}

data class Dot(val column: Int, val row: Int)

/** A string laid out on the dot grid: [columns] x [rows] cells, with [dots] switched on. */
data class DotLayout(val columns: Int, val rows: Int, val dots: List<Dot>)
