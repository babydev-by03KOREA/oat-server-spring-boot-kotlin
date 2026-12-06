package com.osm.practice

import com.fazecast.jSerialComm.SerialPort
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.SmartLifecycle
import org.springframework.stereotype.Component
import java.time.Instant

// 서버가 켜지면 별도 스레드에서 시리얼을 계속 읽어요. 선이 빠지면 3초 뒤 다시 연결해요.
@Component
class SerialTemperatureReader(
    private val store: TemperatureStore,
    private val events: ApplicationEventPublisher,
    @Value("\${serial.port}") private val portName: String,
) : SmartLifecycle {

    private val log = LoggerFactory.getLogger(javaClass)
    private val pattern = Regex("""OAT (-?\d+\.\d) C""")   // "[FDR] 5230 ms  OAT 29.7 C" 에서 29.7만 뽑기

    @Volatile private var running = false
    private var thread: Thread? = null

    override fun start() {
        running = true
        thread = Thread(::readLoop, "serial-reader").apply {
            isDaemon = true
            start()
        }
    }

    override fun stop() {
        running = false
        thread?.interrupt()
    }

    override fun isRunning() = running

    private fun readLoop() {
        while (running) {
            var port: SerialPort? = null
            try {
                // 포트가 아직 안 생겼으면 여기서 예외 → 아래 catch가 받아서 3초 뒤 재시도
                port = SerialPort.getCommPort(portName)
                port.setComPortParameters(115200, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY)
                // 5초 동안 아무것도 안 오면 예외 → 끊긴 걸로 보고 재연결 (STM32는 0.8초마다 보내요)
                port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 5000, 0)

                if (!port.openPort()) {
                    log.warn("시리얼 포트를 열 수 없어요: {} (screen이 켜져 있거나 선이 빠졌는지 확인)", portName)
                } else {
                    log.info("시리얼 연결됨: {}", portName)
                    port.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            pattern.find(line)?.let { match ->
                                val celsius = match.groupValues[1].toDouble()
                                val reading = TemperatureReading(celsius, Instant.now())
                                store.add(reading)
                                events.publishEvent(reading)
                            }
                        }
                    }
                    log.warn("시리얼 데이터가 끝났어요. 다시 연결할게요")
                }
            } catch (e: Exception) {
                log.warn("시리얼 오류: {} — 3초 뒤 다시 연결", e.javaClass.simpleName)
            } finally {
                port?.closePort()
            }
            sleepQuietly(3000)
        }
    }

    private fun sleepQuietly(ms: Long) {
        try { Thread.sleep(ms) } catch (_: InterruptedException) { }
    }
}