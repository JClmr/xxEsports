package com.xxesports.service

import com.xxesports.common.badRequest
import com.xxesports.common.maps
import com.xxesports.common.newId
import com.xxesports.config.AppProperties
import jakarta.annotation.PostConstruct
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.time.LocalDate
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Service
class StorageService(
    private val props: AppProperties,
    private val jdbc: JdbcTemplate,
    private val named: NamedParameterJdbcTemplate,
) {
    private val root: Path = Paths.get(props.storageDir).toAbsolutePath().normalize()
    private val publicKinds = setOf("PRODUCT", "AVATAR", "ANNOUNCEMENT")
    private val allowedKinds = setOf("PRODUCT", "EVIDENCE", "CHAT", "AVATAR", "REVIEW", "ANNOUNCEMENT")

    @PostConstruct
    fun init() {
        Files.createDirectories(root)
    }

    fun store(ownerId: UUID?, originalName: String?, declaredMime: String?, kind: String, bytes: ByteArray): Map<String, Any?> {
        val safeKind = kind.uppercase()
        if (safeKind !in allowedKinds) badRequest("不支持的文件用途")
        if (bytes.isEmpty() || bytes.size > 10 * 1024 * 1024) badRequest("图片大小需在 1B–10MB 之间")
        val mime = detectMime(bytes) ?: badRequest("仅支持真实的 JPG、PNG 或 WebP 图片")
        val ext = when (mime) { "image/jpeg" -> "jpg"; "image/png" -> "png"; else -> "webp" }
        val id = newId()
        val now = LocalDate.now()
        val relative = "${now.year}/${"%02d".format(now.monthValue)}/$id.$ext"
        val target = root.resolve(relative).normalize()
        if (!target.startsWith(root)) badRequest("非法文件路径")
        Files.createDirectories(target.parent)
        Files.write(target, bytes)
        val params = MapSqlParameterSource()
            .addValue("id", id).addValue("owner", ownerId).addValue("name", originalName?.take(200))
            .addValue("mime", mime).addValue("size", bytes.size.toLong()).addValue("path", relative)
            .addValue("kind", safeKind)
        named.update(
            "insert into files(id,owner_user_id,original_name,mime,size_bytes,storage_path,kind) values(:id,:owner,:name,:mime,:size,:path,:kind)",
            params,
        )
        return mapOf(
            "id" to id.toString(), "kind" to safeKind, "mime" to mime,
            "url" to url(id, public = safeKind in publicKinds), "sizeBytes" to bytes.size,
        )
    }

    fun find(id: UUID): Map<String, Any?>? = jdbc.query(
        "select id,owner_user_id,original_name,mime,size_bytes,storage_path,kind from files where id=?",
        { rs, _ ->
            mapOf(
                "id" to rs.getString("id"), "ownerUserId" to rs.getString("owner_user_id"),
                "originalName" to rs.getString("original_name"), "mime" to rs.getString("mime"),
                "sizeBytes" to rs.getLong("size_bytes"), "storagePath" to rs.getString("storage_path"),
                "kind" to rs.getString("kind"), "public" to (rs.getString("kind") in publicKinds),
            )
        },
        id,
    ).firstOrNull()

    fun pathOf(record: Map<String, Any?>): Path = root.resolve(record["storagePath"] as String).normalize()

    fun publicUrl(id: UUID): String = "${props.publicBaseUrl.trimEnd('/')}/api/v1/files/$id/content"

    fun url(id: UUID?, public: Boolean = false, ttlSeconds: Long = 3600): String? {
        if (id == null) return null
        val record = find(id) ?: return null
        val isPublic = public || record["public"] == true
        return if (isPublic) publicUrl(id) else signedUrl(id, ttlSeconds)
    }

    fun signedUrl(id: UUID, ttlSeconds: Long = 3600): String {
        val exp = System.currentTimeMillis() / 1000 + ttlSeconds
        val sig = sign("$id:$exp")
        return "${props.publicBaseUrl.trimEnd('/')}/api/v1/files/$id/content?exp=$exp&sig=$sig"
    }

    fun verifySignature(id: String, exp: String?, sig: String?): Boolean {
        val expLong = exp?.toLongOrNull() ?: return false
        if (expLong < System.currentTimeMillis() / 1000) return false
        return sig != null && java.security.MessageDigest.isEqual(sign("$id:$expLong").toByteArray(), sig.toByteArray())
    }

    fun isPublicKind(kind: String?): Boolean = kind in publicKinds

    private fun sign(value: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(props.mediaSecret.toByteArray(), "HmacSHA256"))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(value.toByteArray()))
    }

    private fun detectMime(bytes: ByteArray): String? {
        if (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) return "image/jpeg"
        if (bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()) return "image/png"
        if (bytes.size >= 12 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte()
            && bytes[3] == 'F'.code.toByte() && bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte()
            && bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()) return "image/webp"
        return null
    }
}
