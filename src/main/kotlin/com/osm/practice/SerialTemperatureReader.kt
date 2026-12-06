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
            val port = SerialPort.getCommPort(portName)
            port.setComPortParameters(115200, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY)
            port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 0, 0)

            if (!port.openPort()) {
                log.warn("시리얼 포트를 열 수 없어요: {} (screen이 켜져 있거나 선이 빠졌는지 확인)", portName)
                sleepQuietly(3000)
                continue
            }
            log.info("시리얼 연결됨: {}", portName)

            try {
                port.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        pattern.find(line)?.let { match ->
                            val celsius = match.groupValues[1].toDouble()
                            val reading = TemperatureReading(celsius, Instant.now())
                            store.add(reading)
                            events.publishEvent(reading)   // 새 온도 이벤트 → 방송국이 앱들에 밀어 줌
                        }
                    }
                }
            } catch (e: Exception) {
                log.warn("시리얼 연결 끊김: {}", e.message)
            } finally {
                port.closePort()
            }
            sleepQuietly(3000)
        }
    }

    private fun sleepQuietly(ms: Long) {
        try { Thread.sleep(ms) } catch (_: InterruptedException) { }
    }
}