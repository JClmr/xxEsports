package com.xxesports.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app")
data class AppProperties(
    var publicBaseUrl: String = "http://127.0.0.1:8080",
    var companyId: String = "xx-esports",
    var jwtSecret: String = "",
    var mediaSecret: String = "",
    var accessTokenMinutes: Long = 720,
    var refreshTokenDays: Long = 30,
    var devOtpEnabled: Boolean = true,
    var devOtpCode: String = "123456",
    var allowMockPay: Boolean = true,
    var seedDemo: Boolean = true,
    var bootstrapOwnerEmail: String = "",
    var bootstrapOwnerCode: String = "",
    var storageDir: String = "./data/uploads",
    var playerShareBps: Int = 6000,
    var settlementDelayDays: Int = 7,
    var mailFromName: String = "XX电竞",
)
