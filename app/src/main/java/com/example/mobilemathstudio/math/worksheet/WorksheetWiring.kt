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
     * Ports are always clamped inside the actual facing edge so wires never detach from a box.
     */
    fun orthogonalGridRoute(
        from: Rect,
        to: Rect,
        gridStep: Float = GRID_STEP,
    ): List<Offset> {
        fun snap(v: Float): Float = round(v / gridStep) * gridStep
        fun clampY(r: Rect, y: Float): Float {
            val pad = min(8f, r.height * 0.25f)
            return y.coerceIn(r.top + pad, r.bottom - pad)
        }
        fun clampX(r: Rect, x: Float): Float {
            val pad = min(8f, r.width * 0.25f)
            return x.coerceIn(r.left + pad, r.right - pad)
        }
        val dx = to.center.x - from.center.x
        val dy = to.center.y - from.center.y
        return if (abs(dx) >= abs(dy)) {
            // Horizontal exit/entry ports (Right -> Left or Left -> Right)
            val startX = if (dx >= 0f) from.right else from.left
            val endX = if (dx >= 0f) to.left else to.right
            val startY = clampY(from, snap(from.center.y))
            val endY = clampY(to, snap(to.center.y))
            val midX = if (startX < endX) {
                snap((startX + endX) * 0.5f).coerceIn(startX, endX)
            } else {
                snap((startX + endX) * 0.5f).coerceIn(endX, startX)
            }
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
            val startX = clampX(from, snap(from.center.x))
            val endX = clampX(to, snap(to.center.x))
            val midY = if (startY < endY) {
                snap((startY + endY) * 0.5f).coerceIn(startY, endY)
            } else {
                snap((startY + endY) * 0.5f).coerceIn(endY, startY)
            }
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

    /**
     * Obstacle-aware orthogonal wire router used for print/PDF export (and dense layouts):
     * prefers the direct [orthogonalGridRoute] when clear of every other block in [obstacles];
     * if any segment would cross an intermediate card, detours cleanly around the nearest
     * unobstructed side gutter so wires never overlap formula text.
     */
    fun obstacleAwareRoute(
        from: Rect,
        to: Rect,
        obstacles: List<Rect>,
        clearance: Float = 8f,
        pageWidth: Float = Float.POSITIVE_INFINITY,
        gridStep: Float = 16f,
    ): List<Offset> {
        val padded = obstacles.map { it.inflate(clearance) }
        val direct = orthogonalGridRoute(from, to, gridStep = gridStep)
        if (padded.isEmpty() || !polylineHitsAny(direct, padded)) {
            return direct
        }

        // Compute candidate left/right and top/bottom side-gutter detours outside every blocking rect.
        val spanTop = min(from.top, to.top) - clearance
        val spanBottom = max(from.bottom, to.bottom) + clearance
        val spanLeft = min(from.left, to.left) - clearance
        val spanRight = max(from.right, to.right) + clearance

        val verticalBlockers = padded.filter { it.bottom >= spanTop && it.top <= spanBottom }
        val horizontalBlockers = padded.filter { it.right >= spanLeft && it.left <= spanRight }

        val candidates = mutableListOf<List<Offset>>()

        // Right-side gutter detour (exit right edge -> gutter -> enter right edge)
        val rightEdge = max(max(from.right, to.right), verticalBlockers.maxOfOrNull { it.right } ?: 0f) + clearance * 1.5f
        if (rightEdge < pageWidth - clearance) {
            candidates += listOf(
                Offset(from.right, from.center.y),
                Offset(rightEdge, from.center.y),
                Offset(rightEdge, to.center.y),
                Offset(to.right, to.center.y),
            )
        }

        // Left-side gutter detour (exit left edge -> gutter -> enter left edge)
        val leftEdge = min(min(from.left, to.left), verticalBlockers.minOfOrNull { it.left } ?: Float.POSITIVE_INFINITY) - clearance * 1.5f
        if (leftEdge > clearance) {
            candidates += listOf(
                Offset(from.left, from.center.y),
                Offset(leftEdge, from.center.y),
                Offset(leftEdge, to.center.y),
                Offset(to.left, to.center.y),
            )
        }

        // Top gutter detour (exit top edge -> above -> enter top edge)
        val topEdge = min(min(from.top, to.top), horizontalBlockers.minOfOrNull { it.top } ?: Float.POSITIVE_INFINITY) - clearance * 1.5f
        if (topEdge > clearance) {
            candidates += listOf(
                Offset(from.center.x, from.top),
                Offset(from.center.x, topEdge),
                Offset(to.center.x, topEdge),
                Offset(to.center.x, to.top),
            )
        }

        // Bottom gutter detour (exit bottom edge -> below -> enter bottom edge)
        val bottomEdge = max(max(from.bottom, to.bottom), horizontalBlockers.maxOfOrNull { it.bottom } ?: 0f) + clearance * 1.5f
        candidates += listOf(
            Offset(from.center.x, from.bottom),
            Offset(from.center.x, bottomEdge),
            Offset(to.center.x, bottomEdge),
            Offset(to.center.x, to.bottom),
        )

        val clear = candidates.filter { !polylineHitsAny(it, padded) }
        val pool = if (clear.isNotEmpty()) clear else candidates
        return pool.minByOrNull { polylineLength(it) } ?: direct
    }

    internal fun polylineHitsAny(pts: List<Offset>, rects: List<Rect>): Boolean {
        for (i in 0 until pts.lastIndex) {
            val a = pts[i]
            val b = pts[i + 1]
            for (r in rects) {
                if (segmentIntersectsRect(a, b, r)) return true
            }
        }
        return false
    }

    private fun segmentIntersectsRect(a: Offset, b: Offset, r: Rect): Boolean {
        val minX = min(a.x, b.x)
        val maxX = max(a.x, b.x)
        val minY = min(a.y, b.y)
        val maxY = max(a.y, b.y)
        if (maxX <= r.left || minX >= r.right || maxY <= r.top || minY >= r.bottom) return false
        // Axis-aligned segments (our polylines are strictly orthogonal): bounding overlap == intersection.
        return true
    }

    private fun polylineLength(pts: List<Offset>): Float {
        var total = 0f
        for (i in 0 until pts.lastIndex) {
            total += hypot(pts[i + 1].x - pts[i].x, pts[i + 1].y - pts[i].y)
        }
        return total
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
