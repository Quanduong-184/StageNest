package com.cntn.concertseatmap.data

import com.cntn.concertseatmap.data.model.Venue

/**
 * Single source of the (immutable) venue layout. Generated once per process and shared,
 * so a configuration change never rebuilds the geometry.
 */
object VenueRepository {
    val venue: Venue by lazy { MockVenueFactory.create() }
}
