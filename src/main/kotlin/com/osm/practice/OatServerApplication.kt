package com.osm.practice

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class OatServerApplication

fun main(args: Array<String>) {
    runApplication<OatServerApplication>(*args)
}
