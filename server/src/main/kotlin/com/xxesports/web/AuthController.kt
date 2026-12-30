package com.xxesports.web

import com.xxesports.config.AppProperties
import com.xxesports.service.AuthService
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class SendCodeRequest(val email: String = "")
data class RefreshRequest(val refreshToken: String = "")

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authService: AuthService,
    private val jdbc: JdbcTemplate,
    private val props: AppProperties,
) {
    @GetMapping("/config")
    fun config(): Map<String, Any?> {
        val company = jdbc.query(
            "select name,tagline from company_profile where id=?",
            { rs, _ -> mapOf("name" to rs.getString("name"), "tagline" to rs.getString("tagline")) },
            props.companyId,
        ).firstOrNull() ?: mapOf("name" to "XX电竞", "tagline" to "")
        return mapOf(
            "companyName" to company["name"], "tagline" to company["tagline"],
            "devOtpEnabled" to props.devOtpEnabled, "devOtpHint" to if (props.devOtpEnabled) props.devOtpCode else null,
            "allowMockPay" to props.allowMockPay, "apiVersion" to "v1",
        )
    }

    @PostMapping("/send-code")
    fun sendCode(@RequestBody req: SendCodeRequest): Map<String, Any?> = authService.sendCode(req.email)

    @PostMapping("/verify")
    fun verify(@RequestBody req: AuthService.VerifyRequest): Map<String, Any?> = authService.verify(req)

    @PostMapping("/refresh")
    fun refresh(@RequestBody req: RefreshRequest): Map<String, Any?> = authService.refresh(req.refreshToken)

    @PostMapping("/logout")
    fun logout(@RequestBody req: RefreshRequest): Map<String, Any?> {
        authService.logout(req.refreshToken)
        return mapOf("ok" to true)
    }
}
