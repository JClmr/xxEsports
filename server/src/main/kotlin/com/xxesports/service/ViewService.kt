package com.xxesports.service

import com.xxesports.common.csv
import com.xxesports.common.intN
import com.xxesports.common.longN
import com.xxesports.common.maps
import com.xxesports.common.ts
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ViewService(
    private val jdbc: JdbcTemplate,
    private val storage: StorageService,
) {
    fun productView(pid: UUID, userId: UUID? = null): Map<String, Any?>? {
        val base = jdbc.query(
            """
            select p.*, g.name as game_name from products p join games g on g.id=p.game_id where p.id=?
            """.trimIndent(),
            { rs, _ ->
                val coverId = rs.getString("cover_file_id")?.let(UUID::fromString)
                val productId = rs.getString("id")
                linkedMapOf<String, Any?>(
                    "id" to productId, "gameId" to rs.getString("game_id"), "gameName" to rs.getString("game_name"),
                    "category" to rs.getString("category"), "type" to rs.getString("type"),
                    "title" to rs.getString("title"), "subtitle" to rs.getString("subtitle"),
                    "description" to rs.getString("description"),
                    "coverUrl" to storage.url(coverId, public = true),
                    "priceCents" to rs.getInt("price_cents"),
                    "originalPriceCents" to rs.intN("original_price_cents"),
                    "durationMinutes" to rs.intN("duration_minutes"),
                    "stock" to rs.getInt("stock"), "unlimitedStock" to rs.getBoolean("unlimited_stock"),
                    "tags" to csv(rs.getString("tags")), "targetAmount" to rs.longN("target_amount"),
                    "deliveryHours" to rs.intN("delivery_hours"),
                    "completionCriteria" to rs.getString("completion_criteria"),
                    "compensationRule" to rs.getString("compensation_rule"),
                    "status" to rs.getString("status"), "reviewStatus" to rs.getString("review_status"),
                    "salesCount" to rs.getInt("sales_count"), "rating" to rs.getBigDecimal("rating").toDouble(),
                    "ratingCount" to rs.getInt("rating_count"), "createdAt" to rs.ts("created_at"),
                    "favorite" to false,
                )
            },
            pid,
        ).firstOrNull() ?: return null
        val skus = jdbc.query(
            "select id,name,price_cents,original_price_cents,stock,unlimited_stock,duration_minutes,enabled from product_skus where product_id=? and enabled=true order by sort_order,id",
            { rs, _ ->
                mapOf(
                    "id" to rs.getString("id"), "name" to rs.getString("name"), "priceCents" to rs.getInt("price_cents"),
                    "originalPriceCents" to rs.intN("original_price_cents"), "stock" to rs.getInt("stock"),
                    "unlimitedStock" to rs.getBoolean("unlimited_stock"), "durationMinutes" to rs.intN("duration_minutes"),
                )
            },
            pid,
        )
        val fav = if (userId == null) false else jdbc.query(
            "select 1 from favorites where user_id=? and product_id=?",
            { _, _ -> true }, userId, pid,
        ).isNotEmpty()
        return base + mapOf("skus" to skus, "favorite" to fav)
    }

    fun productReviews(pid: UUID): List<Map<String, Any?>> = jdbc.query(
        """
        select r.id,r.rating,r.content,r.anonymous,r.created_at,u.nickname,u.avatar_file_id
        from reviews r join orders o on o.id=r.order_id join users u on u.id=r.user_id
        where o.product_id=? order by r.created_at desc limit 50
        """.trimIndent(),
        { rs, _ ->
            val anon = rs.getBoolean("anonymous")
            mapOf(
                "id" to rs.getString("id"), "rating" to rs.getInt("rating"), "content" to rs.getString("content"),
                "anonymous" to anon, "nickname" to if (anon) "匿名用户" else rs.getString("nickname"),
                "avatarUrl" to if (anon) null else storage.url(rs.getString("avatar_file_id")?.let(UUID::fromString), public = true),
                "createdAt" to rs.ts("created_at"),
            )
        },
        pid,
    )

    fun orderSummary(orderId: UUID): Map<String, Any?>? = orderBase(orderId, withDetails = false)

    fun orderDetail(orderId: UUID): Map<String, Any?>? {
        val base = orderBase(orderId, withDetails = true) ?: return null
        val logs = jdbc.query(
            "select id,status,title,detail,actor_role,created_at from order_status_logs where order_id=? order by created_at asc, id asc",
            { rs, _ ->
                mapOf(
                    "id" to rs.getString("id"), "status" to rs.getString("status"), "title" to rs.getString("title"),
                    "detail" to rs.getString("detail"), "actorRole" to rs.getString("actor_role"),
                    "createdAt" to rs.ts("created_at"),
                )
            },
            orderId,
        )
        val evidence = jdbc.query(
            "select id,file_id,kind,note,uploaded_by,created_at from order_evidence where order_id=? order by created_at asc",
            { rs, _ ->
                val fid = rs.getString("file_id")?.let(UUID::fromString)
                mapOf(
                    "id" to rs.getString("id"), "fileId" to fid?.toString(), "url" to storage.url(fid, ttlSeconds = 3600),
                    "kind" to rs.getString("kind"), "note" to rs.getString("note"),
                    "uploadedBy" to rs.getString("uploaded_by"), "createdAt" to rs.ts("created_at"),
                )
            },
            orderId,
        )
        val review = jdbc.query(
            "select rating,content,anonymous,created_at from reviews where order_id=?",
            { rs, _ -> mapOf("rating" to rs.getInt("rating"), "content" to rs.getString("content"), "anonymous" to rs.getBoolean("anonymous"), "createdAt" to rs.ts("created_at")) },
            orderId,
        ).firstOrNull()
        return base + mapOf("logs" to logs, "evidence" to evidence, "review" to review)
    }

    private fun orderBase(orderId: UUID, withDetails: Boolean): Map<String, Any?>? {
        val rows = jdbc.query(
            """
            select o.*, u.nickname as customer_name, u.email as customer_email, u.avatar_file_id as customer_avatar,
                   pu.nickname as player_nickname
            from orders o join users u on u.id=o.user_id left join users pu on pu.id=o.player_user_id
            where o.id=?
            """.trimIndent(),
            { rs, _ ->
                val status = rs.getString("status")
                val (label, hint) = statusText(status)
                val customerId = rs.getString("user_id")
                val playerId = rs.getString("player_user_id")
                val coverId = rs.getString("cover_file_id")?.let(UUID::fromString)
                val hasReview = if (withDetails) {
                    jdbc.query("select 1 from reviews where order_id=?", { _, _ -> true }, orderId).isNotEmpty()
                } else false
                linkedMapOf<String, Any?>(
                    "id" to rs.getString("id"), "orderNo" to rs.getString("order_no"), "productId" to rs.getString("product_id"), "status" to status,
                    "statusLabel" to label, "statusHint" to hint, "title" to rs.getString("title_snapshot"),
                    "skuName" to rs.getString("sku_name_snapshot"), "coverUrl" to storage.url(coverId, public = true),
                    "unitPriceCents" to rs.getInt("unit_price_cents"), "quantity" to rs.getInt("quantity"),
                    "totalCents" to rs.getInt("total_cents"), "discountCents" to rs.getInt("discount_cents"),
                    "payableCents" to rs.getInt("payable_cents"), "payMethod" to rs.getString("pay_method"),
                    "gameAccount" to rs.getString("game_account"), "serverName" to rs.getString("server_name"),
                    "note" to rs.getString("note"), "scheduledAt" to rs.ts("scheduled_at"),
                    "playerUserId" to playerId, "playerNickname" to rs.getString("player_nickname"),
                    "assigneeName" to rs.getString("assignee_name"), "proofNote" to rs.getString("proof_note"),
                    "rejectReason" to rs.getString("reject_reason"), "refundReason" to rs.getString("refund_reason"),
                    "disputeReason" to rs.getString("dispute_reason"), "playerShareCents" to rs.getInt("player_share_cents"),
                    "createdAt" to rs.ts("created_at"), "updatedAt" to rs.ts("updated_at"), "paidAt" to rs.ts("paid_at"),
                    "acceptedAt" to rs.ts("accepted_at"), "startedAt" to rs.ts("started_at"),
                    "submittedAt" to rs.ts("submitted_at"), "completedAt" to rs.ts("completed_at"),
                    "expiresAt" to rs.ts("expires_at"),
                    "customer" to mapOf(
                        "id" to customerId, "nickname" to rs.getString("customer_name"),
                        "emailMasked" to maskEmail(rs.getString("customer_email")),
                        "avatarUrl" to storage.url(rs.getString("customer_avatar")?.let(UUID::fromString), public = true),
                    ),
                    "canReview" to (status == "COMPLETED" && !hasReview),
                )
            },
            orderId,
        )
        return rows.firstOrNull()
    }

    fun reviewsByProduct(productId: UUID): List<Map<String, Any?>> = productReviews(productId)

    private fun statusText(status: String): Pair<String, String> = when (status) {
        "PENDING_PAYMENT" -> "待付款" to "请在 15 分钟内完成支付"
        "PAID_WAITING_DISPATCH" -> "待派单" to "客服正在为你匹配合适的陪玩师"
        "WAITING_PLAYER_ACCEPT" -> "待接单" to "已指派陪玩师，等待确认接单"
        "WAITING_SERVICE" -> "待服务" to "陪玩师已接单，请按预约时间上线"
        "IN_SERVICE" -> "服务中" to "陪玩师正在为你服务"
        "PENDING_ACCEPTANCE" -> "待验收" to "请查看履约证据并确认验收"
        "COMPLETED" -> "已完成" to "感谢选择 XX电竞，欢迎评价本次服务"
        "CANCELLED" -> "已取消" to "订单已取消，可重新选择服务"
        "REFUNDED" -> "已退款" to "款项已退回你的账户钱包"
        "DISPUTED" -> "争议处理中" to "客服正在核实，请补充说明与证据"
        else -> status to ""
    }

    private fun maskEmail(email: String?): String {
        if (email.isNullOrBlank() || !email.contains("@")) return ""
        val name = email.substringBefore("@")
        val domain = email.substringAfter("@")
        return if (name.length <= 2) "***@$domain" else "${name.take(2)}***@$domain"
    }
}
