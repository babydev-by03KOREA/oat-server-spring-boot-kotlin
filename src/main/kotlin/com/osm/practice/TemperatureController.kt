package com.osm.practice

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/temperature")
class TemperatureController(private val store: TemperatureStore) {

    // 가장 최근 온도. 아직 한 번도 못 받았으면 204
    @GetMapping("/latest")
    fun latest(): ResponseEntity<TemperatureReading> =
        store.latest()?.let { ResponseEntity.ok(it) } ?: ResponseEntity.noContent().build()

    // 최근 N개 (오래된 것 → 최신 순)
    @GetMapping("/history")
    fun history(@RequestParam(defaultValue = "60") limit: Int): List<TemperatureReading> =
        store.recent(limit.coerceIn(1, 1000))
}