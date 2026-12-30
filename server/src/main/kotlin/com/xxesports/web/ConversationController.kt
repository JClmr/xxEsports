package com.xxesports.web

import com.xxesports.common.badRequest
import com.xxesports.common.forbidden
import com.xxesports.common.maps
import com.xxesports.common.newId
import com.xxesports.common.notFound
import com.xxesports.common.ts
import com.xxesports.realtime.RealtimeService
import com.xxesports.security.AuthContext
import com.xxesports.security.AuthPrincipal
import com.xxesports.service.AuthService
import com.xxesports.service.StorageService
import com.xxesports.service.ViewService
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class SendMessageRequest(val content: String = "", val fileId: String? = null)

@RestController
@RequestMapping("/api/v1/conversations")
class ConversationController(
    private val jdbc: JdbcTemplate,
    private val named: NamedParameterJdbcTemplate,
    private val auth: AuthContext,
    private val views: ViewService,
    private val storage: StorageService,
    private val realtime: RealtimeService,
    private val authService: AuthService,
) {
    private data class OrderAccess(val id: UUID, val userId: UUID, val playerId: UUID?, val orderNo: String, val role: String)

    private fun access(orderId: UUID, principal: AuthPrincipal, forWrite: Boolean = false): OrderAccess {
        val rows = jdbc.query(
            "select id,user_id,player_user_id,order_no,status from orders where id=?",
            { rs, _ ->
                OrderAccess(
                    UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("user_id")),
                    rs.getString("player_user_id")?.let(UUID::fromString), rs.getString("order_no"), rs.getString("status"),
                )
            },
            orderId,
        )
        val order = rows.firstOrNull() ?: notFound("订单不存在")
        if (principal.userId == order.userId) return order.copy(role = "CUSTOMER")
        val role = principal.staffRole ?: notFound("订单不存在")
        if (role == "PLAYER") {
            val offer = jdbc.query("select 1 from order_offers where order_id=? and player_user_id=? and status in ('OFFERED','ACCEPTED')", { _, _ -> true }, orderId, principal.userId).isNotEmpty()
            if (order.playerId != principal.userId && !offer) notFound("订单不存在")
            if (forWrite && order.playerId != principal.userId) forbidden("接单后才能发送消息")
            return order.copy(role = "PLAYER")
        }
        if (role == "FINANCE" && forWrite) forbidden("财务角色只读，不能发送消息")
        return order.copy(role = "STAFF")
    }

    @GetMapping
    fun conversations(): List<Map<String, Any?>> {
        val principal = auth.requireUser()
        val role = principal.staffRole
        val ids: List<UUID> = when {
            role == null -> jdbc.query("select id from orders where user_id=? order by created_at desc limit 100", { rs, _ -> UUID.fromString(rs.getString("id")) }, principal.userId)
            role == "PLAYER" -> jdbc.query(
                "select distinct o.id from orders o left join order_offers f on f.order_id=o.id where o.player_user_id=? or (f.player_user_id=? and f.status in ('OFFERED','ACCEPTED')) order by o.created_at desc limit 100",
                { rs, _ -> UUID.fromString(rs.getString("id")) }, principal.userId, principal.userId,
            )
            role == "FINANCE" -> emptyList()
            else -> jdbc.query("select id from orders order by created_at desc limit 100", { rs, _ -> UUID.fromString(rs.getString("id")) })
        }
        return ids.mapNotNull { oid ->
            val summary = views.orderSummary(oid) ?: return@mapNotNull null
            val last = jdbc.query(
                "select m.content,m.file_id,m.created_at,m.sender_user_id,u.nickname from chat_messages m join users u on u.id=m.sender_user_id where m.order_id=? order by m.created_at desc limit 1",
                { rs, _ ->
                    mapOf(
                        "content" to (rs.getString("content").takeIf { it.isNotBlank() } ?: "[图片]"),
                        "fileId" to rs.getString("file_id"), "createdAt" to rs.ts("created_at"),
                        "senderUserId" to rs.getString("sender_user_id"), "senderNickname" to rs.getString("nickname"),
                    )
                },
                oid,
            ).firstOrNull()
            val unread = jdbc.queryForObject(
                """
                select count(*) from chat_messages m
                where m.order_id=? and m.sender_user_id<>? and m.created_at > coalesce((select last_read_at from chat_reads where order_id=? and user_id=?), to_timestamp(0))
                """.trimIndent(),
                Int::class.java, oid, principal.userId, oid, principal.userId,
            ) ?: 0
            summary + mapOf(
                "orderId" to oid.toString(), "lastMessage" to last, "unreadCount" to unread,
                "peerName" to if (role == null) "XX电竞客服" else "${summary["customer"].let { (it as Map<*, *>)["nickname"] }}",
            )
        }
    }

    @GetMapping("/{orderId}/messages")
    fun messages(@PathVariable orderId: String): List<Map<String, Any?>> {
        val oid = parse(orderId)
        access(oid, auth.requireUser())
        return jdbc.query(
            "select m.id,m.sender_user_id,m.sender_role,m.content,m.file_id,m.created_at,u.nickname,u.avatar_file_id from chat_messages m join users u on u.id=m.sender_user_id where m.order_id=? order by m.created_at asc limit 300",
            { rs, _ ->
                val fid = rs.getString("file_id")?.let(UUID::fromString)
                mapOf(
                    "id" to rs.getString("id"), "senderUserId" to rs.getString("sender_user_id"),
                    "senderRole" to rs.getString("sender_role"), "senderNickname" to rs.getString("nickname"),
                    "senderAvatarUrl" to storage.url(rs.getString("avatar_file_id")?.let(UUID::fromString), public = true),
                    "content" to rs.getString("content"), "fileId" to fid?.toString(),
                    "fileUrl" to storage.url(fid, ttlSeconds = 3600), "createdAt" to rs.ts("created_at"),
                )
            },
            oid,
        )
    }

    @PostMapping("/{orderId}/messages")
    fun send(@PathVariable orderId: String, @RequestBody req: SendMessageRequest): Map<String, Any?> {
        val oid = parse(orderId)
        val principal = auth.requireUser()
        val access = access(oid, principal, forWrite = true)
        val content = req.content.trim().take(1000)
        val fid = req.fileId?.takeIf { it.isNotBlank() }?.let { raw ->
            val parsed = try { UUID.fromString(raw) } catch (_: Exception) { badRequest("图片不存在") }
            storage.find(parsed) ?: badRequest("图片不存在")
            parsed
        }
        if (content.isEmpty() && fid == null) badRequest("消息内容不能为空")
        val messageId = newId()
        named.update(
            "insert into chat_messages(id,order_id,sender_user_id,sender_role,content,file_id) values(:id,:oid,:uid,:role,:content,:fid)",
            MapSqlParameterSource().addValue("id", messageId).addValue("oid", oid).addValue("uid", principal.userId)
                .addValue("role", access.role).addValue("content", content).addValue("fid", fid),
        )
        upsertRead(oid, principal.userId)
        notifyParticipants(access, principal, content.ifBlank { "[图片]" })
        return mapOf(
            "id" to messageId.toString(), "orderId" to oid.toString(), "senderUserId" to principal.userId.toString(),
            "senderRole" to access.role, "content" to content, "fileId" to fid?.toString(),
            "fileUrl" to storage.url(fid, ttlSeconds = 3600), "createdAt" to java.time.Instant.now().toString(),
        )
    }

    @PostMapping("/{orderId}/read")
    fun read(@PathVariable orderId: String): Map<String, Any?> {
        val oid = parse(orderId)
        val principal = auth.requireUser()
        access(oid, principal)
        upsertRead(oid, principal.userId)
        return mapOf("ok" to true)
    }

    private fun upsertRead(orderId: UUID, userId: UUID) {
        named.update(
            "insert into chat_reads(order_id,user_id,last_read_at) values(:oid,:uid,now()) on conflict (order_id,user_id) do update set last_read_at=now()",
            MapSqlParameterSource().addValue("oid", orderId).addValue("uid", userId),
        )
    }

    private fun notifyParticipants(access: OrderAccess, sender: AuthPrincipal, preview: String) {
        val recipients = mutableSetOf<UUID>()
        if (access.userId != sender.userId) recipients += access.userId
        access.playerId?.let { if (it != sender.userId) recipients += it }
        jdbc.query("select user_id from staff_members where role in ('DISPATCHER','MANAGER','OWNER')", { rs, _ -> UUID.fromString(rs.getString("user_id")) })
            .forEach { if (it != sender.userId) recipients += it }
        recipients.forEach { uid ->
            named.update(
                "insert into notifications(id,user_id,title,body,type,order_id) values(:id,:uid,'新消息',:body,'CHAT',:oid)",
                MapSqlParameterSource().addValue("id", newId()).addValue("uid", uid).addValue("body", preview.take(100)).addValue("oid", access.id),
            )
        }
        realtime.emit(recipients + sender.userId, "chat.message.created", mapOf("conversationId" to access.id.toString(), "orderId" to access.id.toString()))
        realtime.emit(recipients, "notification.created", mapOf("type" to "CHAT", "orderId" to access.id.toString()))
    }

    private fun parse(raw: String): UUID = try { UUID.fromString(raw) } catch (_: Exception) { notFound("订单不存在") }
}
