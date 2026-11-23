package com.cntn.cinemaseatmap.data

import com.cntn.cinemaseatmap.data.model.CinemaHall

/**
 * Single source of the (immutable) hall layout. The layout is generated once per process and
 * shared, so a configuration change never rebuilds the geometry.
 */
object CinemaRepository {
    val hall: CinemaHall by lazy { MockCinemaHallFactory.create() }
}
