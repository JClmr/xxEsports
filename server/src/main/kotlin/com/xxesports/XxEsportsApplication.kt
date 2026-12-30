package com.xxesports

import com.xxesports.config.AppProperties
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(AppProperties::class)
class XxEsportsApplication

fun main(args: Array<String>) {
    runApplication<XxEsportsApplication>(*args)
}
