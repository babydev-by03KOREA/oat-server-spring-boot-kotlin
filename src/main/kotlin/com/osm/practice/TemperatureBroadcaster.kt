package com.osm.practice

import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.concurrent.CopyOnWriteArrayList

// 연결된 앱들에게 새 온도를 바로 밀어 주는 방송국
@Component
class TemperatureBroadcaster {

    private val log = LoggerFactory.getLogger(javaClass)
    private val emitters = CopyOnWriteArrayList<SseEmitter>()   // 여러 스레드가 동시에 만져도 안전한 목록

    // 앱 하나가 연결할 때마다 호출. 연결 통로(SseEmitter)를 만들어 목록에 넣어요
    fun subscribe(latest: TemperatureReading?): SseEmitter {
        val emitter = SseEmitter(Long.MAX_VALUE)   // 시간 제한 없이 계속 연결
        emitters.add(emitter)
        emitter.onCompletion { emitters.remove(emitter) }
        emitter.onTimeout { emitters.remove(emitter) }
        emitter.onError { emitters.remove(emitter) }

        latest?.let { send(emitter, it) }          // 연결하자마자 현재 온도 한 번 보내기
        log.info("SSE 연결 +1 (현재 {}개)", emitters.size)
        return emitter
    }

    // 시리얼 쪽에서 새 온도 이벤트가 오면 자동으로 호출돼요
    @EventListener
    fun onMeasured(reading: TemperatureReading) {
        emitters.forEach { send(it, reading) }
    }

    private fun send(emitter: SseEmitter, reading: TemperatureReading) {
        try {
            emitter.send(SseEmitter.event().name("temperature").data(reading))
        } catch (e: Exception) {
            // 앱이 꺼졌거나 네트워크가 끊긴 연결은 목록에서 빼기
            emitters.remove(emitter)
            runCatching { emitter.complete() }
            log.info("SSE 연결 -1 (현재 {}개)", emitters.size)
        }
    }
}