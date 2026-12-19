package com.example.mobilemathstudio.math.worksheet

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Undirected connection between two blocks in Experimental MathCAD mode.
 * Connected blocks form a shared variable/function scope group isolated from the rest of the sheet.
 */
data class CellWire(
    val fromId: String,
    val toId: String,
) {
    fun normalized(): CellWire = if (fromId <= toId) this else CellWire(toId, fromId)
    fun touches(id: String): Boolean = fromId == id || toId == id
    fun other(id: String): String? = when (id) {
        fromId -> toId
        toId -> fromId
        else -> null
    }
}

object WorksheetWiring {

    const val GRID_STEP = 24f

    /** Computes all connected components of size >= 2 in deterministic order. */
    fun connectedGroups(wires: List<CellWire>): List<Set<String>> {
        if (wires.isEmpty()) return emptyList()
        val adj = linkedMapOf<String, MutableSet<String>>()
        for (w in wires) {
            if (w.fromId == w.toId) continue
            adj.getOrPut(w.fromId) { linkedSetOf() }.add(w.toId)
            adj.getOrPut(w.toId) { linkedSetOf() }.add(w.fromId)
        }
        val visited = HashSet<String>()
        val groups = mutableListOf<Set<String>>()
        for (start in adj.keys) {
            if (!visited.add(start)) continue
            val group = linkedSetOf<String>()
            val queue = ArrayDeque<String>()
            queue.add(start)
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                group += cur
                for (next in adj[cur].orEmpty()) {
                    if (visited.add(next)) queue.add(next)
                }
            }
            if (group.size >= 2) groups += group
        }
        return groups
    }

    /** Returns every cell ID belonging to [cellId]'s connected group (or just `{cellId}` if unwired). */
    fun groupMembersOf(cellId: String, wires: List<CellWire>): Set<String> {
        val group = connectedGroups(wires).firstOrNull { cellId in it }
        return group ?: setOf(cellId)
    }

    /** Returns all cell IDs that participate in at least one wire. */
    fun allWiredCellIds(wires: List<CellWire>): Set<String> = buildSet {
        for (w in wires) {
            if (w.fromId != w.toId) {
                add(w.fromId)
                add(w.toId)
            }
        }
    }

    /** Deterministic color index (`0..paletteSize-1`) for [cellId]'s wired group, or null if unwired. */
    fun groupColorIndex(cellId: String, wires: List<CellWire>, paletteSize: Int = 6): Int? {
        val groups = connectedGroups(wires)
        val idx = groups.indexOfFirst { cellId in it }
        return if (idx < 0 || paletteSize <= 0) null else idx % paletteSize
    }

    /**
     * Finds the nearest block whose bounding rectangle edge is within [thresholdPx] of [draggedRect]
     * (without requiring full overlap, so pulling one card close to another arms the connection).
     */
    fun findSnapWireCandidate(
        draggedId: String,
        draggedRect: Rect,
        otherRects: Map<String, Rect>,
        existingWires: List<CellWire>,
        thresholdPx: Float = 38f,
    ): String? {
        var bestId: String? = null
        var bestDist = thresholdPx
        for ((id, rect) in otherRects) {
            if (id == draggedId) continue
            if (existingWires.any { it.touches(draggedId) && it.touches(id) }) continue
            val d = rectEdgeDistance(draggedRect, rect)
            if (d <= bestDist) {
                bestDist = d
                bestId = id
            }
        }
        return bestId
    }

    /** Shortest Euclidean gap between two axis-aligned rectangles (0 if touching/overlapping). */
    fun rectEdgeDistance(a: Rect, b: Rect): Float {
        val dx = max(0f, max(b.left - a.right, a.left - b.right))
        val dy = max(0f, max(b.top - a.bottom, a.top - b.bottom))
        return hypot(dx, dy)
    }

    /**
     * Computes a clean orthogonal Manhattan polyline snapped to the [gridStep] canvas grid
     * between the closest facing edges of [from] and [to].
     */
    fun orthogonalGridRoute(
        from: Rect,
        to: Rect,
        gridStep: Float = GRID_STEP,
    ): List<Offset> {
        fun snap(v: Float): Float = round(v / gridStep) * gridStep
        val dx = to.center.x - from.center.x
        val dy = to.center.y - from.center.y
        return if (abs(dx) >= abs(dy)) {
            // Horizontal exit/entry ports (Right -> Left or Left -> Right)
            val startX = if (dx >= 0f) from.right else from.left
            val endX = if (dx >= 0f) to.left else to.right
            val startY = snap(from.center.y)
            val endY = snap(to.center.y)
            val midX = snap((startX + endX) * 0.5f)
            if (abs(startY - endY) < 1f) {
                listOf(Offset(startX, startY), Offset(endX, endY))
            } else {
                listOf(
                    Offset(startX, startY),
                    Offset(midX, startY),
                    Offset(midX, endY),
                    Offset(endX, endY),
                )
            }
        } else {
            // Vertical exit/entry ports (Bottom -> Top or Top -> Bottom)
            val startY = if (dy >= 0f) from.bottom else from.top
            val endY = if (dy >= 0f) to.top else to.bottom
            val startX = snap(from.center.x)
            val endX = snap(to.center.x)
            val midY = snap((startY + endY) * 0.5f)
            if (abs(startX - endX) < 1f) {
                listOf(Offset(startX, startY), Offset(endX, endY))
            } else {
                listOf(
                    Offset(startX, startY),
                    Offset(startX, midY),
                    Offset(endX, midY),
                    Offset(endX, endY),
                )
            }
        }
    }

    /** Returns the first wire whose routed polyline lies within [hitRadius] of [worldPoint]. */
    fun hitTestWire(
        worldPoint: Offset,
        wires: List<CellWire>,
        worldRects: Map<String, Rect>,
        hitRadius: Float = 18f,
    ): CellWire? {
        for (wire in wires) {
            val a = worldRects[wire.fromId] ?: continue
            val b = worldRects[wire.toId] ?: continue
            val pts = orthogonalGridRoute(a, b)
            for (i in 0 until pts.lastIndex) {
                if (pointToSegmentDistance(worldPoint, pts[i], pts[i + 1]) <= hitRadius) {
                    return wire
                }
            }
        }
        return null
    }

    private fun pointToSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val lenSq = vx * vx + vy * vy
        if (lenSq < 1e-4f) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * vx + (p.y - a.y) * vy) / lenSq).coerceIn(0f, 1f)
        val projX = a.x + t * vx
        val projY = a.y + t * vy
        return hypot(p.x - projX, p.y - projY)
    }
}
