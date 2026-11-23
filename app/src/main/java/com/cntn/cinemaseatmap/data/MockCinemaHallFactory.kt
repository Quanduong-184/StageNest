package com.cntn.cinemaseatmap.data

import com.cntn.cinemaseatmap.data.model.CinemaHall
import com.cntn.cinemaseatmap.data.model.LabelKind
import com.cntn.cinemaseatmap.data.model.MapLabel
import com.cntn.cinemaseatmap.data.model.Seat
import com.cntn.cinemaseatmap.data.model.SeatBlock
import com.cntn.cinemaseatmap.data.model.SeatStatus
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.data.model.WorldRect
import com.cntn.cinemaseatmap.data.model.Zone
import kotlin.random.Random

/**
 * Builds the mock cinema hall: 198 seats in 3 zones, 3 horizontal blocks separated by 2 aisles.
 *
 * ```
 *                    [        MÀN HÌNH        ]
 *   A  [4 seats] | [      10 seats      ] | [4 seats]  A    \
 *   ...                                                     > Standard  A–E (5 x 18 = 90)
 *   F  [4 seats] | [      10 seats      ] | [4 seats]  F    \
 *   ...                                                     > VIP       F–J (5 x 18 = 90)
 *   K  [2 pairs] | [      5 pairs       ] | [2 pairs]  K    \
 *   L                                                       > Couple    K–L (2 x 9  = 18)
 *   LỐI VÀO ================= back walkway ============ LỐI VÀO
 * ```
 *
 * All values are world units (roughly "dp at zoom 1"). The generation is deterministic
 * (fixed random seed), so the same seats are booked on every launch and in unit tests.
 */
object MockCinemaHallFactory {

    const val SEAT_SIZE = 32f
    const val SEAT_GAP = 6f
    const val SEAT_PITCH = SEAT_SIZE + SEAT_GAP
    private const val AISLE_WIDTH = 48f
    private const val ROW_LABEL_WIDTH = 40f
    private const val MARGIN = 24f
    private const val ZONE_HEADER_HEIGHT = 30f
    private const val CROSS_AISLE_HEIGHT = 30f

    /** Number of single-seat columns in the LEFT, CENTER and RIGHT blocks. */
    private val BLOCK_COLUMNS = intArrayOf(4, 10, 4)
    private val BLOCKS = SeatBlock.entries

    private val ALWAYS_LOCKED = setOf("A1", "A18", "D9", "D10", "H1", "L9")

    private data class ZoneSpec(
        val id: String,
        val name: String,
        val type: SeatType,
        val rows: String,
        val bookedRatio: Float,
    )

    private val ZONE_SPECS = listOf(
        ZoneSpec("standard", "Ghế thường", SeatType.STANDARD, "ABCDE", bookedRatio = 0.25f),
        ZoneSpec("vip", "Ghế VIP", SeatType.VIP, "FGHIJ", bookedRatio = 0.35f),
        ZoneSpec("couple", "Ghế đôi Sweetbox", SeatType.COUPLE, "KL", bookedRatio = 0.30f),
    )

    fun create(seed: Long = 2024L): CinemaHall {
        val random = Random(seed)

        // ---- Horizontal geometry -----------------------------------------------------------
        val blockWidths = FloatArray(BLOCK_COLUMNS.size) { BLOCK_COLUMNS[it] * SEAT_PITCH - SEAT_GAP }
        val blockLefts = FloatArray(BLOCK_COLUMNS.size)
        var x = MARGIN + ROW_LABEL_WIDTH
        for (i in BLOCK_COLUMNS.indices) {
            blockLefts[i] = x
            x += blockWidths[i] + AISLE_WIDTH
        }
        val seatAreaLeft = blockLefts.first()
        val seatAreaRight = blockLefts.last() + blockWidths.last()
        val worldRight = seatAreaRight + ROW_LABEL_WIDTH + MARGIN
        val centerX = worldRight / 2f

        val labels = mutableListOf<MapLabel>()
        val zones = mutableListOf<Zone>()
        val seats = mutableListOf<Seat>()
        val exits = mutableListOf<WorldRect>()

        // ---- Screen + front exit -------------------------------------------------------------
        val screen = WorldRect(blockLefts[0] + 40f, MARGIN + 8f, seatAreaRight - 40f, MARGIN + 26f)
        labels += MapLabel("MÀN HÌNH", centerX, screen.bottom + 22f, LabelKind.SCREEN)
        val frontExit = WorldRect(MARGIN, MARGIN, MARGIN + 60f, MARGIN + 22f)
        exits += frontExit
        labels += MapLabel("EXIT", frontExit.centerX, frontExit.centerY, LabelKind.EXIT)

        // ---- Zones and seats -------------------------------------------------------------------
        var y = screen.bottom + 64f
        val firstRowTop = y + ZONE_HEADER_HEIGHT
        var lastRowBottom = y

        for (spec in ZONE_SPECS) {
            val zoneTop = y
            labels += MapLabel(
                "${spec.name.uppercase()}  ·  ${formatPrice(spec.type.price)}",
                centerX,
                y + ZONE_HEADER_HEIGHT / 2f - 2f,
                LabelKind.ZONE,
            )
            y += ZONE_HEADER_HEIGHT

            for (row in spec.rows) {
                val rowCenterY = y + SEAT_SIZE / 2f
                labels += MapLabel(row.toString(), MARGIN + ROW_LABEL_WIDTH / 2f, rowCenterY, LabelKind.ROW)
                labels += MapLabel(row.toString(), worldRight - MARGIN - ROW_LABEL_WIDTH / 2f, rowCenterY, LabelKind.ROW)

                var number = 1
                for ((blockIndex, block) in BLOCKS.withIndex()) {
                    val isCouple = spec.type == SeatType.COUPLE
                    val seatsInBlock = if (isCouple) BLOCK_COLUMNS[blockIndex] / 2 else BLOCK_COLUMNS[blockIndex]
                    val seatWidth = if (isCouple) SEAT_SIZE * 2 + SEAT_GAP else SEAT_SIZE
                    val step = seatWidth + SEAT_GAP
                    for (i in 0 until seatsInBlock) {
                        val left = blockLefts[blockIndex] + i * step
                        val id = "$row$number"
                        seats += Seat(
                            id = id,
                            row = row,
                            number = number,
                            type = spec.type,
                            status = mockStatus(id, spec.bookedRatio, random),
                            block = block,
                            zoneId = spec.id,
                            bounds = WorldRect(left, y, left + seatWidth, y + SEAT_SIZE),
                        )
                        number++
                    }
                }
                y += SEAT_PITCH
            }
            lastRowBottom = y - SEAT_GAP
            zones += Zone(
                id = spec.id,
                name = spec.name,
                type = spec.type,
                bounds = WorldRect(seatAreaLeft - 10f, zoneTop, seatAreaRight + 10f, lastRowBottom + 8f),
            )
            y += CROSS_AISLE_HEIGHT
        }

        // ---- Aisles: two vertical aisles + back walkway ---------------------------------------
        val aisles = mutableListOf<WorldRect>()
        for (i in 0 until BLOCK_COLUMNS.size - 1) {
            val aisleLeft = blockLefts[i] + blockWidths[i] + 8f
            val aisleRight = blockLefts[i + 1] - 8f
            aisles += WorldRect(aisleLeft, firstRowTop - 6f, aisleRight, lastRowBottom + 18f)
        }
        val walkwayTop = lastRowBottom + 18f
        val walkway = WorldRect(MARGIN, walkwayTop, worldRight - MARGIN, walkwayTop + 30f)
        aisles += walkway

        // ---- Entrances at the back ------------------------------------------------------------
        val entranceLeft = WorldRect(MARGIN, walkway.bottom + 6f, MARGIN + 80f, walkway.bottom + 28f)
        val entranceRight = WorldRect(worldRight - MARGIN - 80f, entranceLeft.top, worldRight - MARGIN, entranceLeft.bottom)
        exits += entranceLeft
        exits += entranceRight
        labels += MapLabel("LỐI VÀO", entranceLeft.centerX, entranceLeft.centerY, LabelKind.EXIT)
        labels += MapLabel("LỐI VÀO", entranceRight.centerX, entranceRight.centerY, LabelKind.EXIT)

        return CinemaHall(
            name = "Phòng chiếu 03",
            movieTitle = "Hành Tinh Cát (Mock)",
            showtime = "19:30 · 23/11",
            bounds = WorldRect(0f, 0f, worldRight, entranceLeft.bottom + MARGIN),
            screen = screen,
            aisles = aisles,
            exits = exits,
            zones = zones,
            labels = labels,
            seats = seats,
        )
    }

    private fun mockStatus(id: String, bookedRatio: Float, random: Random): SeatStatus {
        // Always draw from the generator so every seat consumes exactly one value (stable data).
        val roll = random.nextFloat()
        return when {
            id in ALWAYS_LOCKED -> SeatStatus.LOCKED
            roll < bookedRatio -> SeatStatus.BOOKED
            roll > 0.98f -> SeatStatus.LOCKED
            else -> SeatStatus.AVAILABLE
        }
    }

    private fun formatPrice(price: Long): String {
        val thousands = price / 1000
        return "${thousands}.000đ"
    }
}
