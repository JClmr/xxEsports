package com.xxesports.service

import com.xxesports.common.badRequest
import com.xxesports.common.conflict
import com.xxesports.common.maps
import com.xxesports.common.newId
import com.xxesports.common.randomToken
import com.xxesports.common.sha256Hex
import com.xxesports.common.tooMany
import com.xxesports.common.trimToNull
import com.xxesports.common.ts
import com.xxesports.config.AppProperties
import com.xxesports.security.AuthPrincipal
import com.xxesports.security.JwtService
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Service
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Service
class AuthService(
    private val jdbc: JdbcTemplate,
    private val named: NamedParameterJdbcTemplate,
    private val redis: StringRedisTemplate,
    private val mailSender: JavaMailSender,
    private val props: AppProperties,
    private val jwtService: JwtService,
) {
    private data class Cached(val value: String, val expiresAt: Long)
    private val memory = ConcurrentHashMap<String, Cached>()
    private val random = SecureRandom()
    private val emailRegex = Regex("^[a-z0-9._%+-]+@(qq\\.com|foxmail\\.com)$")

    private fun cooldownKey(email: String) = "xx:otp:cooldown:$email"
    private fun codeKey(email: String) = "xx:otp:code:$email"
    private fun attemptsKey(email: String) = "xx:otp:attempts:$email"

    fun normalizeEmail(raw: String): String {
        val email = raw.trim().lowercase()
        if (email.length > 254 || !emailRegex.matches(email)) badRequest("仅支持 QQ 邮箱（@qq.com）和 Foxmail 邮箱（@foxmail.com）")
        return email
    }

    fun sendCode(rawEmail: String): Map<String, Any?> {
        val email = normalizeEmail(rawEmail)
        val cooldown = cacheGet(cooldownKey(email))
        if (cooldown != null) {
            val left = ((cooldown.toLongOrNull() ?: 0L) / 1000L).coerceAtLeast(1L)
            tooMany("请稍后再试，约 ${left} 秒后可重新发送")
        }
        val code = if (props.devOtpEnabled) props.devOtpCode else (100000 + random.nextInt(900000)).toString()
        cacheSet(codeKey(email), code, Duration.ofMinutes(10))
        cacheSet(attemptsKey(email), "0", Duration.ofMinutes(10))
        cacheSet(cooldownKey(email), "60000", Duration.ofSeconds(60))
        if (!props.devOtpEnabled) {
            val from = System.getenv("MAIL_USERNAME").orEmpty().trim()
            if (from.isEmpty()) badRequest("邮件服务尚未配置，请联系管理员")
            val message = SimpleMailMessage()
            message.setFrom("${props.mailFromName} <$from>")
            message.setTo(email)
            message.setSubject("XX电竞登录验证码")
            message.text = "你的 XX电竞登录验证码是：$code\n\n验证码 10 分钟内有效，仅用于本次登录，请勿转发给他人。如非本人操作请忽略本邮件。"
            mailSender.send(message)
        }
        return mapOf(
            "cooldownSeconds" to 60,
            "expiresInSeconds" to 600,
            "devCode" to if (props.devOtpEnabled) code else null,
            "delivery" to if (props.devOtpEnabled) "DEV" else "QQ_MAIL",
        )
    }

    data class VerifyRequest(
        val email: String,
        val code: String,
        val inviteCode: String? = null,
        val bootstrapCode: String? = null,
    )

    fun verify(req: VerifyRequest): Map<String, Any?> {
        val email = normalizeEmail(req.email)
        val stored = cacheGet(codeKey(email)) ?: badRequest("验证码已过期，请重新获取")
        val attempts = cacheGet(attemptsKey(email))?.toIntOrNull() ?: 0
        if (attempts >= 5) badRequest("验证码尝试次数过多，请重新获取")
        if (stored != req.code.trim()) {
            cacheSet(attemptsKey(email), (attempts + 1).toString(), Duration.ofMinutes(10))
            badRequest("验证码不正确或已过期")
        }
        cacheDelete(codeKey(email))
        cacheDelete(attemptsKey(email))
        cacheDelete(cooldownKey(email))

        val now = Instant.now()
        var userId: UUID
        val existing = findUserByEmail(email)
        var isNewUser = false
        if (existing == null) {
            userId = newId()
            isNewUser = true
            val nickname = "玩家${(1000 + random.nextInt(9000))}"
            val params = MapSqlParameterSource()
                .addValue("id", userId).addValue("email", email).addValue("nickname", nickname)
            named.update(
                "insert into users(id,email,nickname,created_at,updated_at) values(:id,:email,:nickname,now(),now())",
                params,
            )
            named.update(
                "insert into wallet_accounts(user_id,available_cents,pending_cents) values(:id,0,0)",
                MapSqlParameterSource("id", userId),
            )
        } else {
            userId = UUID.fromString(existing["id"] as String)
        }

        var staffRole = staffRole(userId)
        val invite = req.inviteCode?.trimToNull()
        if (staffRole == null && invite != null) {
            staffRole = acceptInvite(userId, invite)
        }
        if (staffRole == null && props.bootstrapOwnerEmail.isNotBlank() && email == props.bootstrapOwnerEmail.trim().lowercase()) {
            val ownerExists = jdbc.queryForObject("select count(*) from staff_members where role='OWNER'", Int::class.java) ?: 0
            if (ownerExists == 0 && req.bootstrapCode == props.bootstrapOwnerCode && props.bootstrapOwnerCode.isNotBlank()) {
                named.update(
                    "insert into staff_members(user_id,role,display_name,online) values(:id,'OWNER',:name,true)",
                    MapSqlParameterSource().addValue("id", userId).addValue("name", "老板"),
                )
                audit(userId, "OWNER_BOOTSTRAP", "staff_members", userId.toString(), email)
                staffRole = "OWNER"
            }
        }

        val refresh = randomToken(42)
        named.update(
            "insert into refresh_tokens(id,user_id,token_hash,expires_at) values(:id,:uid,:hash,now() + (:days || ' days')::interval)",
            MapSqlParameterSource()
                .addValue("id", newId()).addValue("uid", userId)
                .addValue("hash", sha256Hex(refresh)).addValue("days", props.refreshTokenDays),
        )
        return mapOf(
            "accessToken" to jwtService.createAccessToken(userId),
            "refreshToken" to refresh,
            "staffRole" to staffRole,
            "isNewUser" to isNewUser,
            "user" to userView(userId),
        )
    }

    fun refresh(rawToken: String): Map<String, Any?> {
        val hash = sha256Hex(rawToken)
        val rows = jdbc.query(
            "select id,user_id from refresh_tokens where token_hash=? and revoked_at is null and expires_at > now()",
            { rs, _ -> rs.getString("id") to UUID.fromString(rs.getString("user_id")) },
            hash,
        )
        val found = rows.firstOrNull() ?: badRequest("登录已过期，请重新登录")
        named.update(
            "update refresh_tokens set revoked_at=now() where id=:id",
            MapSqlParameterSource("id", UUID.fromString(found.first)),
        )
        val newRefresh = randomToken(42)
        named.update(
            "insert into refresh_tokens(id,user_id,token_hash,expires_at) values(:id,:uid,:hash,now() + (:days || ' days')::interval)",
            MapSqlParameterSource()
                .addValue("id", newId()).addValue("uid", found.second)
                .addValue("hash", sha256Hex(newRefresh)).addValue("days", props.refreshTokenDays),
        )
        return mapOf(
            "accessToken" to jwtService.createAccessToken(found.second),
            "refreshToken" to newRefresh,
            "staffRole" to staffRole(found.second),
            "user" to userView(found.second),
        )
    }

    fun logout(rawToken: String) {
        named.update(
            "update refresh_tokens set revoked_at=now() where token_hash=:hash and revoked_at is null",
            MapSqlParameterSource("hash", sha256Hex(rawToken)),
        )
    }

    fun findUserByEmail(email: String): Map<String, Any?>? =
        jdbc.query(
            "select id,email,nickname,avatar_file_id,status,age_confirmed,personalized,marketing,created_at from users where email=?",
            { rs, _ ->
                mapOf(
                    "id" to rs.getString("id"), "email" to rs.getString("email"), "nickname" to rs.getString("nickname"),
                    "avatarFileId" to rs.getString("avatar_file_id"), "status" to rs.getString("status"),
                    "ageConfirmed" to rs.getBoolean("age_confirmed"), "personalized" to rs.getBoolean("personalized"),
                    "marketing" to rs.getBoolean("marketing"), "createdAt" to rs.ts("created_at"),
                )
            },
            email,
        ).firstOrNull()

    fun userView(userId: UUID): Map<String, Any?> {
        val rows = jdbc.query(
            "select id,email,nickname,avatar_file_id,status,age_confirmed,created_at from users where id=?",
            { rs, _ ->
                mapOf(
                    "id" to rs.getString("id"), "email" to rs.getString("email"), "nickname" to rs.getString("nickname"),
                    "avatarFileId" to rs.getString("avatar_file_id"), "status" to rs.getString("status"),
                    "ageConfirmed" to rs.getBoolean("age_confirmed"), "createdAt" to rs.ts("created_at"),
                    "staffRole" to null,
                )
            },
            userId,
        )
        val user = rows.firstOrNull() ?: badRequest("用户不存在")
        return user + mapOf("staffRole" to staffRole(userId))
    }

    fun staffRole(userId: UUID): String? =
        jdbc.query(
            "select role from staff_members where user_id=?",
            { rs, _ -> rs.getString("role") },
            userId,
        ).firstOrNull()

    fun meView(userId: UUID): Map<String, Any?> {
        val user = userView(userId)
        val staff = jdbc.query(
            "select role,display_name,bio,tags,online,rating,completed_count from staff_members where user_id=?",
            { rs, _ ->
                mapOf(
                    "role" to rs.getString("role"), "displayName" to rs.getString("display_name"), "bio" to rs.getString("bio"),
                    "tags" to rs.getString("tags").split(',').map { it.trim() }.filter { it.isNotEmpty() },
                    "online" to rs.getBoolean("online"), "rating" to rs.getBigDecimal("rating").toDouble(),
                    "completedCount" to rs.getInt("completed_count"),
                )
            },
            userId,
        ).firstOrNull()
        val wallet = jdbc.query(
            "select available_cents,pending_cents from wallet_accounts where user_id=?",
            { rs, _ -> mapOf("availableCents" to rs.getLong("available_cents"), "pendingCents" to rs.getLong("pending_cents")) },
            userId,
        ).firstOrNull() ?: mapOf("availableCents" to 0L, "pendingCents" to 0L)
        val privacy = jdbc.query(
            "select personalized,marketing from users where id=?",
            { rs, _ -> mapOf("personalized" to rs.getBoolean("personalized"), "marketing" to rs.getBoolean("marketing")) },
            userId,
        ).firstOrNull() ?: mapOf("personalized" to true, "marketing" to false)
        return mapOf("user" to user, "staff" to staff, "wallet" to wallet, "privacy" to privacy)
    }

    fun createInvite(createdBy: UUID, role: String): Map<String, Any?> {
        if (role !in listOf("OWNER", "MANAGER", "DISPATCHER", "FINANCE", "PLAYER")) badRequest("不支持的角色")
        val code = (1..8).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[random.nextInt(32)] }.joinToString("")
        named.update(
            "insert into staff_invites(code,role,created_by,expires_at) values(:code,:role,:by,now() + interval '24 hours')",
            MapSqlParameterSource().addValue("code", code).addValue("role", role).addValue("by", createdBy),
        )
        audit(createdBy, "STAFF_INVITE_CREATE", "staff_invites", code, role)
        return mapOf("code" to code, "role" to role, "expiresInHours" to 24)
    }

    fun acceptInvite(userId: UUID, code: String): String {
        val existingRole = staffRole(userId)
        if (existingRole != null) return existingRole
        val invites = jdbc.query(
            "select role from staff_invites where code=? and used_by is null and expires_at > now()",
            { rs, _ -> rs.getString("role") },
            code.trim().uppercase(),
        )
        val role = invites.firstOrNull() ?: badRequest("邀请码无效或已过期")
        val updated = named.update(
            "update staff_invites set used_by=:uid, used_at=now() where code=:code and used_by is null and expires_at > now()",
            MapSqlParameterSource().addValue("uid", userId).addValue("code", code.trim().uppercase()),
        )
        if (updated == 0) conflict("邀请码已被使用")
        val displayName = jdbc.queryForObject("select nickname from users where id=?", String::class.java, userId) ?: "新成员"
        named.update(
            "insert into staff_members(user_id,role,display_name,online) values(:id,:role,:name,:online)",
            MapSqlParameterSource().addValue("id", userId).addValue("role", role).addValue("name", displayName)
                .addValue("online", role == "PLAYER"),
        )
        audit(userId, "STAFF_INVITE_ACCEPT", "staff_members", userId.toString(), role)
        return role
    }

    fun audit(actor: UUID?, action: String, resourceType: String, resourceId: String?, detail: String = "") {
        named.update(
            "insert into audit_logs(actor_user_id,action,resource_type,resource_id,detail) values(:actor,:action,:type,:rid,:detail)",
            MapSqlParameterSource().addValue("actor", actor).addValue("action", action).addValue("type", resourceType)
                .addValue("rid", resourceId).addValue("detail", detail.take(480)),
        )
    }

    private fun cacheGet(key: String): String? {
        return try {
            redis.opsForValue().get(key)
        } catch (_: Exception) {
            val cached = memory[key]
            if (cached != null && cached.expiresAt > System.currentTimeMillis()) cached.value else {
                memory.remove(key); null
            }
        }
    }

    private fun cacheSet(key: String, value: String, ttl: Duration) {
        try {
            redis.opsForValue().set(key, value, ttl)
        } catch (_: Exception) {
            memory[key] = Cached(value, System.currentTimeMillis() + ttl.toMillis())
        }
    }

    private fun cacheDelete(key: String) {
        try { redis.delete(key) } catch (_: Exception) { }
        memory.remove(key)
    }
}
