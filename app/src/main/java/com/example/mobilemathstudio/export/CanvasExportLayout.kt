package com.example.mobilemathstudio.export

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.example.mobilemathstudio.math.worksheet.CellWire
import com.example.mobilemathstudio.math.worksheet.WorksheetWiring
import com.example.mobilemathstudio.ui.canvas.CellKind
import com.example.mobilemathstudio.ui.canvas.InputCell

/** A separately removable piece of a block. */
sealed interface BlockPart {
    /** The expression of a plain formula. */
    data object Body : BlockPart

    /** One row of a system of equations. */
    data class Equation(val index: Int) : BlockPart

    /** The answer line printed under the block. */
    data object Result : BlockPart
}

/** One formula placed on a page, in page-space units (see [CanvasExportLayout.PAGE_WIDTH]). */
data class PageItem(
    val cellId: String,
    val page: Int,
    val offset: Offset,
    val scale: Float,
    /** Pieces the user removed from this block; the rest stays intact. */
    val hiddenParts: Set<BlockPart> = emptySet(),
)

/** Full editable state of the composer: how many pages, and what sits on them. */
data class ExportLayout(
    val pageCount: Int,
    val items: List<PageItem>,
) {
    fun itemsOn(page: Int): List<PageItem> = items.filter { it.page == page }

    fun itemFor(cellId: String?): PageItem? = items.firstOrNull { it.cellId == cellId }
}

/** Pieces a block is made of, in the order they are printed. */
fun blockPartsOf(cell: InputCell): List<BlockPart> = buildList {
    when (cell.kind) {
        CellKind.Formula -> add(BlockPart.Body)
        CellKind.System -> cell.equations.indices.forEach { add(BlockPart.Equation(it)) }
        CellKind.Graph, CellKind.Image, CellKind.Note -> add(BlockPart.Body)
    }
    if (!cell.resultText.isNullOrBlank()) add(BlockPart.Result)
}

/**
 * Fits the canvas onto printable pages.
 *
 * Everything goes on one page while it stays legible; once the required
 * shrink passes [MIN_READABLE_SCALE] the formulas reflow onto further pages
 * instead of turning into unreadable dust.
 *
 * Each cell yields exactly one [PageItem], so a block is never split across
 * pages by the layout itself. Removing single pieces of a block afterwards is
 * the editor's job (see [PageItem.hiddenParts]).
 */
object CanvasExportLayout {
    /** A4 portrait, in arbitrary page units. */
    const val PAGE_WIDTH = 1000f
    const val PAGE_HEIGHT = PAGE_WIDTH * 297f / 210f

    private const val MARGIN = 0.06f * PAGE_WIDTH
    private const val GAP = 0.02f * PAGE_WIDTH
    private const val MIN_READABLE_SCALE = 0.55f
    private const val MAX_SCALE = 1.6f

    fun auto(
        cells: List<InputCell>,
        sizeOf: (String) -> Size,
        allowMultiplePages: Boolean,
        wires: List<CellWire> = emptyList(),
    ): ExportLayout {
        if (cells.isEmpty()) return ExportLayout(1, emptyList())

        val boxes = cells.associate { cell ->
            val size = sizeOf(cell.id)
            cell.id to Size(size.width * cell.scale, size.height * cell.scale)
        }
        val bounds = cells.fold(null as Rect?) { acc, cell ->
            val rect = Rect(cell.position, boxes.getValue(cell.id))
            acc?.expandToInclude(rect) ?: rect
        } ?: return ExportLayout(1, emptyList())

        val usableW = PAGE_WIDTH - 2 * MARGIN
        val usableH = PAGE_HEIGHT - 2 * MARGIN
        val fit = minOf(
            usableW / bounds.width.coerceAtLeast(1f),
            usableH / bounds.height.coerceAtLeast(1f),
        )

        if (fit >= MIN_READABLE_SCALE || !allowMultiplePages) {
            val scale = fit.coerceIn(0.08f, MAX_SCALE)
            val items = cells.map { cell ->
                PageItem(
                    cellId = cell.id,
                    page = 0,
                    offset = Offset(
                        MARGIN + (cell.position.x - bounds.left) * scale,
                        MARGIN + (cell.position.y - bounds.top) * scale,
                    ),
                    scale = scale * cell.scale,
                )
            }
            return ExportLayout(1, items)
        }

        // Overflow: reading-order reflow keeping each connected Node-Wiring group
        // as an indivisible 2D cluster so wired blocks are never split across pages
        // when the cluster fits on a single A4 page.
        val cellById = cells.associateBy { it.id }
        val connectedGroups = WorksheetWiring.connectedGroups(wires)
            .map { ids -> ids.mapNotNull { cellById[it] } }
            .filter { it.size >= 2 }
        val groupedIds = connectedGroups.flatMapTo(HashSet()) { group -> group.map { it.id } }

        data class Cluster(val members: List<InputCell>, val rect: Rect)

        val clusters = buildList {
            for (group in connectedGroups) {
                val r = group.fold(null as Rect?) { acc, c ->
                    val cr = Rect(c.position, boxes.getValue(c.id))
                    acc?.expandToInclude(cr) ?: cr
                }!!
                add(Cluster(group, r))
            }
            for (cell in cells) {
                if (cell.id !in groupedIds) {
                    add(Cluster(listOf(cell), Rect(cell.position, boxes.getValue(cell.id))))
                }
            }
        }.sortedWith(compareBy({ it.rect.top }, { it.rect.left }))

        val items = mutableListOf<PageItem>()
        var page = 0
        var cursorY = MARGIN

        for (cluster in clusters) {
            if (cluster.members.size == 1) {
                val cell = cluster.members.single()
                val size = boxes.getValue(cell.id)
                val scale = minOf(MIN_READABLE_SCALE, usableW / size.width.coerceAtLeast(1f))
                val height = size.height * scale
                if (cursorY > MARGIN && cursorY + height > PAGE_HEIGHT - MARGIN) {
                    page++
                    cursorY = MARGIN
                }
                items += PageItem(
                    cellId = cell.id,
                    page = page,
                    offset = Offset(MARGIN, cursorY),
                    scale = scale * cell.scale,
                )
                cursorY += height + GAP
            } else {
                // Multi-cell Node-Wiring cluster: preserve relative 2D positions and keep
                // all members together on one page whenever the cluster fits on an A4 page.
                val cRect = cluster.rect
                val widthFit = usableW / cRect.width.coerceAtLeast(1f)
                val heightFit = usableH / cRect.height.coerceAtLeast(1f)
                val clusterScale = minOf(MIN_READABLE_SCALE, widthFit, heightFit).coerceAtLeast(0.22f)
                val clusterHeight = cRect.height * clusterScale

                if (clusterHeight <= usableH + 1f) {
                    if (cursorY > MARGIN && cursorY + clusterHeight > PAGE_HEIGHT - MARGIN) {
                        page++
                        cursorY = MARGIN
                    }
                    val clusterBaseY = cursorY
                    for (cell in cluster.members.sortedWith(compareBy({ it.position.y }, { it.position.x }))) {
                        items += PageItem(
                            cellId = cell.id,
                            page = page,
                            offset = Offset(
                                MARGIN + (cell.position.x - cRect.left) * clusterScale,
                                clusterBaseY + (cell.position.y - cRect.top) * clusterScale,
                            ),
                            scale = clusterScale * cell.scale,
                        )
                    }
                    cursorY += clusterHeight + GAP * 1.4f
                } else {
                    // Extremely tall cluster that cannot physically fit on one page even scaled:
                    // fall back gracefully to reading-order reflow.
                    val ordered = cluster.members.sortedWith(compareBy({ it.position.y }, { it.position.x }))
                    for (cell in ordered) {
                        val size = boxes.getValue(cell.id)
                        val scale = minOf(MIN_READABLE_SCALE, usableW / size.width.coerceAtLeast(1f))
                        val height = size.height * scale
                        if (cursorY > MARGIN && cursorY + height > PAGE_HEIGHT - MARGIN) {
                            page++
                            cursorY = MARGIN
                        }
                        items += PageItem(
                            cellId = cell.id,
                            page = page,
                            offset = Offset(MARGIN, cursorY),
                            scale = scale * cell.scale,
                        )
                        cursorY += height + GAP
                    }
                }
            }
        }
        return ExportLayout(page + 1, items)
    }

    private fun Rect.expandToInclude(other: Rect) = Rect(
        left = minOf(left, other.left),
        top = minOf(top, other.top),
        right = maxOf(right, other.right),
        bottom = maxOf(bottom, other.bottom),
    )
}
