package com.osm.practice

import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@RestController
@RequestMapping("/api/temperature")
class TemperatureController(
    private val store: TemperatureStore,
    private val broadcaster: TemperatureBroadcaster,   // 추가
) {

    @GetMapping("/latest")
    fun latest(): ResponseEntity<TemperatureReading> =
        store.latest()?.let { ResponseEntity.ok(it) } ?: ResponseEntity.noContent().build()

    @GetMapping("/history")
    fun history(@RequestParam(defaultValue = "60") limit: Int): List<TemperatureReading> =
        store.recent(limit.coerceIn(1, 1000))

    // 추가: 연결해 두면 새 온도가 생길 때마다 서버가 밀어 줘요
    @GetMapping("/stream", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun stream(): SseEmitter = broadcaster.subscribe(store.latest())
}