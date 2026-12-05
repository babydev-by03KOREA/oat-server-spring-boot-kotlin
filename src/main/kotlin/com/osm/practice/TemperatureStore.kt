package com.osm.practice

import org.springframework.stereotype.Component

// 최근 기록을 메모리에 보관 (나중에 DB로 바꿀 자리)
@Component
class TemperatureStore {
    private val readings = ArrayDeque<TemperatureReading>()
    private val maxSize = 4500 // 0.8초마다 1개 → 약 1시간

    @Synchronized
    fun add(reading: TemperatureReading) {
        readings.addLast(reading)
        if (readings.size > maxSize) readings.removeFirst()
    }

    @Synchronized
    fun latest(): TemperatureReading? = readings.lastOrNull()

    @Synchronized
    fun recent(limit: Int): List<TemperatureReading> = readings.takeLast(limit)
}