package app.memento.core.life

/**
 * Fitting a life grid into a box. A grid of 80 rows of 52 weeks is very tall; in a short, wide
 * box (a home-screen widget) it reads better folded so each row holds several years. This picks
 * the fold that gives the largest dots.
 */
data class GridFit(val columns: Int, val rows: Int, val pitch: Float) {
    companion object {
        /**
         * @param totalCells cells to place
         * @param baseColumns cells per natural row (52 for weeks)
         * @param width box width in any unit
         * @param height box height in the same unit
         * @param maxFold the most natural rows to put on one line
         */
        fun best(totalCells: Int, baseColumns: Int, width: Float, height: Float, maxFold: Int = 4): GridFit {
            require(totalCells > 0 && baseColumns > 0) { "empty grid" }
            require(width > 0f && height > 0f) { "empty box" }
            var best: GridFit? = null
            for (fold in 1..maxFold) {
                val cols = baseColumns * fold
                val rows = (totalCells + cols - 1) / cols
                val pitch = minOf(width / cols, height / rows)
                if (best == null || pitch > best.pitch + 1e-4f) best = GridFit(cols, rows, pitch)
            }
            return best!!
        }
    }
}
