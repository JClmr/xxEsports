package com.xxesports.security

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import com.xxesports.config.AppProperties
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Service
class JwtService(private val props: AppProperties, private val mapper: ObjectMapper) {
    private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder: Base64.Decoder = Base64.getUrlDecoder()
    private val header = encoder.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())

    fun createAccessToken(userId: UUID): String {
        val now = Instant.now().epochSecond
        val payload = encoder.encodeToString(
            mapper.writeValueAsBytes(
                mapOf(
                    "sub" to userId.toString(),
                    "iat" to now,
                    "exp" to (now + props.accessTokenMinutes * 60),
                    "aud" to "xx-esports-app",
                ),
            ),
        )
        val body = "$header.$payload"
        return "$body.${sign(body)}"
    }

    fun parseUserId(token: String): UUID? {
        return try {
            val parts = token.split('.')
            if (parts.size != 3) return null
            val expected = sign("${parts[0]}.${parts[1]}")
            if (!constantTimeEquals(expected, parts[2])) return null
            val claims: Map<String, Any?> = mapper.readValue(decoder.decode(parts[1]), object : TypeReference<Map<String, Any?>>() {})
            val exp = (claims["exp"] as? Number)?.toLong() ?: return null
            if (exp < Instant.now().epochSecond) return null
            UUID.fromString(claims["sub"] as? String ?: return null)
        } catch (_: Exception) {
            null
        }
    }

    private fun sign(value: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(props.jwtSecret.toByteArray(), "HmacSHA256"))
        return encoder.encodeToString(mac.doFinal(value.toByteArray()))
    }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
}

private object MessageDigest {
    fun isEqual(vararg values: ByteArray): Boolean {
        if (values.isEmpty()) return true
        val first = values[0]
        for (i in 1 until values.size) {
            if (!java.security.MessageDigest.isEqual(first, values[i])) return false
        }
        return true
    }
}
