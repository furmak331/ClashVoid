package com.clashvoid.engine.sim

import com.clashvoid.engine.math.Vec

/**
 * A uniform grid that answers "who is near this point?" without checking every entity.
 *
 * The arena is cut into square cells, and each entity is filed under the cell that holds its
 * center. A search only opens the cells that overlap the search square.
 *
 * ```
 *  rebuild()         O(n)       clear and re-file all n entities (once per tick)
 *  candidatesNear()  O(c + k)   c cells overlapped + k entities found in them
 *  memory            O(cells + n)
 * ```
 *
 * It's a **broad phase**: it returns *candidates*, possibly a few too many. The caller then
 * does the exact distance check (the **narrow phase**).
 *
 * Why a grid and not a quadtree? Our units are similar sizes, spread over a small fixed
 * arena, and move every tick. That's exactly when a flat grid is simpler and at least as
 * fast; a quadtree pays off when objects bunch up unevenly across a huge world.
 */
internal class SpatialGrid(private val cellSize: Int, width: Int, height: Int) {

    private val columns = (width + cellSize - 1) / cellSize // division rounded up
    private val rows = (height + cellSize - 1) / cellSize

    // Kotlin note: Array(size) { ... } builds an array by running the lambda once per index.
    // Each cell is its own list, so cell i holds the entities filed under it.
    private val cells: Array<MutableList<Entity>> = Array(columns * rows) { mutableListOf() }

    /** Re-files every entity by its current position. Called once per tick, before any searches. */
    fun rebuild(entities: Collection<Entity>) {
        for (cell in cells) cell.clear()
        for (entity in entities) {
            cells[indexOf(columnOf(entity.position.x), rowOf(entity.position.y))].add(entity)
        }
    }

    /** Everyone filed in a cell that overlaps the square around [center] with half-size [radius]. */
    fun candidatesNear(center: Vec, radius: Int): List<Entity> {
        val found = mutableListOf<Entity>()
        for (row in rowOf(center.y - radius)..rowOf(center.y + radius)) {
            for (column in columnOf(center.x - radius)..columnOf(center.x + radius)) {
                found += cells[indexOf(column, row)] // `+=` on a list adds all of the cell's items
            }
        }
        return found
    }

    private fun columnOf(x: Int): Int = (x / cellSize).coerceIn(0, columns - 1)

    private fun rowOf(y: Int): Int = (y / cellSize).coerceIn(0, rows - 1)

    /** A 2D cell (column, row) stored in a 1D array, row by row. */
    private fun indexOf(column: Int, row: Int): Int = row * columns + column
}
