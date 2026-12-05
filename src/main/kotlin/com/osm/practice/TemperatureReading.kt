package com.osm.practice

import java.time.Instant

data class TemperatureReading(
    val celsius: Double,
    val measuredAt: Instant,
)