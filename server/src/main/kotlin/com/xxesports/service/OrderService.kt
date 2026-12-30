package com.xxesports.service

import com.xxesports.common.badRequest
import com.xxesports.common.conflict
import com.xxesports.common.forbidden
import com.xxesports.common.intN
import com.xxesports.common.maps
import com.xxesports.common.newId
import com.xxesports.common.notFound
import com.xxesports.common.ts
import com.xxesports.config.AppProperties
import com.xxesports.realtime.RealtimeService
import com.xxesports.security.AuthPrincipal
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Service
class OrderService(
    private val jdbc: JdbcTemplate,
    private val named: NamedParameterJdbcTemplate,
    private val props: AppProperties,
    private val views: ViewService,
    private val authService: AuthService,
    private val realtime: RealtimeService,
) {
    private fun orderCore(rs: ResultSet): MutableMap<String, Any?> = linkedMapOf(
        "id" to rs.getString("id"), "orderNo" to rs.getString("order_no"),
        "userId" to rs.getString("user_id"), "productId" to rs.getString("product_id"),
        "skuId" to rs.getString("sku_id"), "status" to rs.getString("status"),
        "payMethod" to rs.getString("pay_method"), "payableCents" to rs.getInt("payable_cents"),
        "quantity" to rs.getInt("quantity"),
        "playerUserId" to rs.getString("player_user_id"), "playerShareBps" to rs.getInt("player_share_bps"),
        "expiresAt" to rs.getTimestamp("expires_at")?.toInstant(), "title" to rs.getString("title_snapshot"),
    )

    private fun lockOrder(orderId: UUID): MutableMap<String, Any?> =
        jdbc.query("select * from orders where id=? for update", { rs, _ -> orderCore(rs) }, orderId).firstOrNull() ?: notFound("订单不存在")

    private fun log(orderId: UUID, status: String, title: String, detail: String, actorRole: String) {
        named.update(
            "insert into order_status_logs(id,order_id,status,title,detail,actor_role) values(:id,:oid,:status,:title,:detail,:role)",
            MapSqlParameterSource().addValue("id", newId()).addValue("oid", orderId).addValue("status", status)
                .addValue("title", title).addValue("detail", detail.take(280)).addValue("role", actorRole),
        )
    }

    private fun notifyUser(userId: UUID, title: String, body: String, type: String, orderId: UUID?) {
        named.update(
            "insert into notifications(id,user_id,title,body,type,order_id) values(:id,:uid,:title,:body,:type,:oid)",
            MapSqlParameterSource().addValue("id", newId()).addValue("uid", userId).addValue("title", title.take(80))
                .addValue("body", body.take(280)).addValue("type", type).addValue("oid", orderId),
        )
        realtime.emit(
            listOf(userId), "notification.created",
            mapOf("title" to title, "body" to body, "type" to type, "orderId" to orderId?.toString()),
        )
    }

    private fun emitOrder(orderId: UUID, status: String, userIds: Collection<UUID>, actorRole: String = "SYSTEM") {
        val targets = userIds.filterNotNull().distinct()
        realtime.emit(targets, "order.updated", mapOf("orderId" to orderId.toString(), "status" to status))
    }

    private fun staffIds(vararg roles: String): List<UUID> {
        val placeholders = roles.joinToString(",") { "?" }
        return jdbc.query("select user_id from staff_members where role in ($placeholders)", { rs, _ -> UUID.fromString(rs.getString("user_id")) }, *roles.toList().toTypedArray())
    }

    private fun creditWallet(userId: UUID, amountCents: Long, orderId: UUID?, type: String, memo: String): Long {
        if (amountCents <= 0) return walletBalance(userId)
        named.update(
            "insert into wallet_accounts(user_id,available_cents,pending_cents) values(:id,0,0) on conflict (user_id) do nothing",
            MapSqlParameterSource("id", userId),
        )
        val rows = jdbc.query("select available_cents from wallet_accounts where user_id=? for update", { rs, _ -> rs.getLong("available_cents") }, userId)
        val balance = (rows.firstOrNull() ?: 0L) + amountCents
        jdbc.update("update wallet_accounts set available_cents=?,updated_at=now() where user_id=?", balance, userId)
        named.update(
            "insert into ledger_entries(user_id,order_id,type,amount_cents,balance_after,memo) values(:uid,:oid,:type,:amount,:balance,:memo)",
            MapSqlParameterSource().addValue("uid", userId).addValue("oid", orderId).addValue("type", type)
                .addValue("amount", amountCents).addValue("balance", balance).addValue("memo", memo.take(150)),
        )
        return balance
    }

    private fun walletBalance(userId: UUID): Long =
        jdbc.query("select available_cents from wallet_accounts where user_id=?", { rs, _ -> rs.getLong("available_cents") }, userId).firstOrNull() ?: 0L

    private fun restoreStock(order: Map<String, Any?>) {
        val skuId = order["skuId"] as? String ?: return
        val productId = order["productId"] as? String ?: return
        val qty = (order["quantity"] as? Number)?.toInt() ?: 1
        val skuUnlimited = jdbc.query("select unlimited_stock from product_skus where id=?", { rs, _ -> rs.getBoolean("unlimited_stock") }, UUID.fromString(skuId)).firstOrNull()
        if (skuUnlimited == false) {
            jdbc.update("update product_skus set stock=stock+? where id=?", qty, UUID.fromString(skuId))
            val prodUnlimited = jdbc.query("select unlimited_stock from products where id=?", { rs, _ -> rs.getBoolean("unlimited_stock") }, UUID.fromString(productId)).firstOrNull()
            if (prodUnlimited == false) jdbc.update("update products set stock=stock+? where id=?", qty, UUID.fromString(productId))
        }
    }

    private fun settlePlayer(order: Map<String, Any?>, orderId: UUID) {
        val playerId = order["playerUserId"] as? String ?: return
        val already = jdbc.query("select 1 from ledger_entries where order_id=? and type='PLAYER_INCOME'", { _, _ -> true }, orderId).isNotEmpty()
        if (already) return
        val share = ((order["payableCents"] as Number).toInt() * (order["playerShareBps"] as Number).toInt()) / 10000
        jdbc.update("update orders set player_share_cents=?,updated_at=now() where id=?", share, orderId)
        creditWallet(UUID.fromString(playerId), share.toLong(), orderId, "PLAYER_INCOME", "订单 #${order["orderNo"]} 陪玩师收益")
        jdbc.update("update staff_members set completed_count=completed_count+1,updated_at=now() where user_id=?", UUID.fromString(playerId))
        val productId = order["productId"] as? String
        if (productId != null) jdbc.update("update products set sales_count=sales_count+1 where id=?", UUID.fromString(productId))
    }

    @Transactional
    fun createOrder(userId: UUID, productId: UUID, skuId: UUID, quantity: Int, gameAccount: String, serverName: String, note: String, scheduledAt: String?): Map<String, Any?> {
        val qty = quantity.coerceIn(1, 9)
        val age = jdbc.query("select age_confirmed from users where id=?", { rs, _ -> rs.getBoolean("age_confirmed") }, userId).firstOrNull() ?: false
        if (!age) badRequest("请先确认已满 18 周岁并同意服务协议")
        val product = jdbc.query(
            "select p.*, s.id as sku_id, s.name as sku_name, s.price_cents as sku_price, s.original_price_cents as sku_original, s.stock as sku_stock, s.unlimited_stock as sku_unlimited, s.enabled as sku_enabled, s.duration_minutes as sku_duration from products p join product_skus s on s.product_id=p.id where p.id=? and s.id=?",
            { rs, _ ->
                mapOf(
                    "title" to rs.getString("title"), "coverFileId" to rs.getString("cover_file_id"),
                    "status" to rs.getString("status"), "reviewStatus" to rs.getString("review_status"),
                    "skuId" to rs.getString("sku_id"), "skuName" to rs.getString("sku_name"), "price" to rs.getInt("sku_price"),
                    "skuStock" to rs.getInt("sku_stock"), "skuUnlimited" to rs.getBoolean("sku_unlimited"), "skuEnabled" to rs.getBoolean("sku_enabled"),
                )
            },
            productId, skuId,
        ).firstOrNull() ?: notFound("商品或规格不存在")
        if (product["status"] != "ACTIVE" || product["reviewStatus"] != "APPROVED") badRequest("该商品暂不可下单")
        if (product["skuEnabled"] != true) badRequest("该规格已下架")
        if (product["skuUnlimited"] != true && (product["skuStock"] as Int) < qty) badRequest("库存不足，请选择其它规格")
        val unitPrice = product["price"] as Int
        val total = unitPrice * qty
        val orderId = newId()
        val orderNo = "ES" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(java.time.ZoneId.of("Asia/Shanghai")).format(Instant.now()) + (100 + java.security.SecureRandom().nextInt(900))
        val scheduled = scheduledAt?.takeIf { it.isNotBlank() }?.let {
            try { OffsetDateTime.parse(it).toInstant() } catch (_: Exception) { badRequest("预约时间格式不正确") }
        }
        named.update(
            """
            insert into orders(id,order_no,user_id,product_id,sku_id,title_snapshot,sku_name_snapshot,cover_file_id,
                unit_price_cents,quantity,total_cents,discount_cents,payable_cents,status,game_account,server_name,note,scheduled_at,
                player_share_bps,expires_at,created_at,updated_at)
            values(:id,:no,:uid,:pid,:sid,:title,:sku,:cover,:unit,:qty,:total,0,:payable,'PENDING_PAYMENT',:game,:server,:note,:scheduled,:bps,now() + interval '15 minutes',now(),now())
            """.trimIndent(),
            MapSqlParameterSource().addValue("id", orderId).addValue("no", orderNo).addValue("uid", userId).addValue("pid", productId)
                .addValue("sid", skuId).addValue("title", product["title"]).addValue("sku", product["skuName"])
                .addValue("cover", product["coverFileId"]?.let { UUID.fromString(it.toString()) }).addValue("unit", unitPrice)
                .addValue("qty", qty).addValue("total", total).addValue("payable", total).addValue("game", gameAccount.take(100))
                .addValue("server", serverName.take(80)).addValue("note", note.take(300)).addValue("scheduled", scheduled)
                .addValue("bps", props.playerShareBps),
        )
        log(orderId, "PENDING_PAYMENT", "订单已创建", "请在 15 分钟内完成支付", "CUSTOMER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun pay(userId: UUID, orderId: UUID, method: String): Map<String, Any?> {
        val order = lockOrder(orderId)
        if (order["userId"] != userId.toString()) notFound("订单不存在")
        if (order["status"] != "PENDING_PAYMENT") conflict("订单当前状态不可支付")
        val expires = order["expiresAt"] as? Instant
        if (expires != null && expires.isBefore(Instant.now())) conflict("订单已超过支付时间，请重新下单")
        val amount = (order["payableCents"] as Number).toInt()
        val payMethod = method.uppercase()
        if (payMethod == "WALLET") {
            val rows = jdbc.query("select available_cents from wallet_accounts where user_id=? for update", { rs, _ -> rs.getLong("available_cents") }, userId)
            val balance = rows.firstOrNull() ?: 0L
            if (balance < amount) badRequest("钱包余额不足，请先充值或选择其它支付方式")
            val after = balance - amount
            jdbc.update("update wallet_accounts set available_cents=?,updated_at=now() where user_id=?", after, userId)
            named.update(
                "insert into ledger_entries(user_id,order_id,type,amount_cents,balance_after,memo) values(:uid,:oid,'ORDER_PAYMENT',:amount,:after,:memo)",
                MapSqlParameterSource().addValue("uid", userId).addValue("oid", orderId).addValue("amount", -amount.toLong())
                    .addValue("after", after).addValue("memo", "支付订单 #${order["orderNo"]}"),
            )
        } else if (payMethod == "MOCK") {
            if (!props.allowMockPay) badRequest("当前环境未开启模拟支付，请选择钱包或真实支付")
        } else {
            badRequest("不支持的支付方式")
        }
        val skuId = order["skuId"] as? String
        val productId = order["productId"] as? String
        if (skuId != null) {
            val qty = (order["quantity"] as? Number)?.toInt() ?: 1
            val unlimited = jdbc.query("select unlimited_stock from product_skus where id=? for update", { rs, _ -> rs.getBoolean("unlimited_stock") }, UUID.fromString(skuId)).firstOrNull()
            if (unlimited == false) {
                val updated = jdbc.update("update product_skus set stock=stock-? where id=? and stock>=?", qty, UUID.fromString(skuId), qty)
                if (updated == 0) conflict("库存刚刚被抢完，请取消后重新下单")
            }
        }
        jdbc.update(
            "update orders set status='PAID_WAITING_DISPATCH',pay_method=?,paid_at=now(),expires_at=null,updated_at=now(),version=version+1 where id=?",
            payMethod, orderId,
        )
        log(orderId, "PAID_WAITING_DISPATCH", "支付成功，等待派单", if (payMethod == "MOCK") "已使用模拟支付，等待客服派单" else "已使用钱包余额支付", "CUSTOMER")
        val staff = staffIds("DISPATCHER", "MANAGER", "OWNER")
        staff.forEach { notifyUser(it, "新订单待派单", "订单 #${order["orderNo"]} 已支付，请及时派单", "ORDER", orderId) }
        emitOrder(orderId, "PAID_WAITING_DISPATCH", listOf(userId) + staff, "CUSTOMER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun cancel(userId: UUID, orderId: UUID, reason: String): Map<String, Any?> {
        val order = lockOrder(orderId)
        if (order["userId"] != userId.toString()) notFound("订单不存在")
        val status = order["status"] as String
        if (status !in listOf("PENDING_PAYMENT", "PAID_WAITING_DISPATCH", "WAITING_PLAYER_ACCEPT", "WAITING_SERVICE")) conflict("订单当前状态不可取消，请申请售后")
        if (status == "PENDING_PAYMENT") {
            jdbc.update("update orders set status='CANCELLED',cancelled_at=now(),updated_at=now(),version=version+1 where id=?", orderId)
            log(orderId, "CANCELLED", "订单已取消", reason.ifBlank { "客户主动取消" }, "CUSTOMER")
        } else {
            refundPaidOrder(order, reason.ifBlank { "客户在服务开始前取消" })
            log(orderId, "REFUNDED", "订单已退款", reason.ifBlank { "客户在服务开始前取消" }, "CUSTOMER")
        }
        jdbc.update("update order_offers set status='CANCELLED',responded_at=now() where order_id=? and status='OFFERED'", orderId)
        val targets = listOf(userId) + staffIds("DISPATCHER", "MANAGER", "OWNER")
        targets.forEach { if (it != userId) notifyUser(it, "订单已取消", "订单 #${order["orderNo"]} 已取消", "ORDER", orderId) }
        emitOrder(orderId, if (status == "PENDING_PAYMENT") "CANCELLED" else "REFUNDED", targets, "CUSTOMER")
        return views.orderDetail(orderId)!!
    }

    private fun refundPaidOrder(order: Map<String, Any?>, reason: String) {
        val orderId = UUID.fromString(order["id"] as String)
        val already = jdbc.query("select 1 from ledger_entries where order_id=? and type='REFUND'", { _, _ -> true }, orderId).isNotEmpty()
        if (!already) {
            creditWallet(UUID.fromString(order["userId"] as String), (order["payableCents"] as Number).toLong(), orderId, "REFUND", "订单 #${order["orderNo"]} 退款")
            restoreStock(order)
        }
        jdbc.update("update orders set status='REFUNDED',refund_reason=?,cancelled_at=coalesce(cancelled_at,now()),updated_at=now(),version=version+1 where id=?", reason.take(280), orderId)
    }

    fun listCustomerOrders(userId: UUID): List<Map<String, Any?>> {
        val ids = jdbc.query("select id from orders where user_id=? order by created_at desc limit 100", { rs, _ -> UUID.fromString(rs.getString("id")) }, userId)
        return ids.mapNotNull { views.orderSummary(it) }
    }

    @Transactional
    fun accept(userId: UUID, orderId: UUID): Map<String, Any?> {
        val order = lockOrder(orderId)
        if (order["userId"] != userId.toString()) notFound("订单不存在")
        if (order["status"] != "PENDING_ACCEPTANCE") conflict("订单当前状态不可验收")
        jdbc.update("update orders set status='COMPLETED',completed_at=now(),updated_at=now(),version=version+1 where id=?", orderId)
        settlePlayer(order, orderId)
        log(orderId, "COMPLETED", "客户已验收", "订单完成，收益已进入陪玩师钱包", "CUSTOMER")
        val targets = listOf(userId) + staffIds("DISPATCHER", "MANAGER", "OWNER") + listOfNotNull((order["playerUserId"] as? String)?.let(UUID::fromString))
        targets.forEach { if (it != userId) notifyUser(it, "订单已完成", "订单 #${order["orderNo"]} 已验收完成", "ORDER", orderId) }
        emitOrder(orderId, "COMPLETED", targets, "CUSTOMER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun rejectCompletion(userId: UUID, orderId: UUID, reason: String): Map<String, Any?> {
        val order = lockOrder(orderId)
        if (order["userId"] != userId.toString()) notFound("订单不存在")
        if (order["status"] != "PENDING_ACCEPTANCE") conflict("订单当前状态不可退回")
        if (reason.isBlank()) badRequest("请说明不认可的原因")
        jdbc.update("update orders set status='IN_SERVICE',reject_reason=?,updated_at=now(),version=version+1 where id=?", reason.take(280), orderId)
        log(orderId, "IN_SERVICE", "客户暂不认可完成结果", reason.take(280), "CUSTOMER")
        val targets = staffIds("DISPATCHER", "MANAGER", "OWNER") + listOfNotNull((order["playerUserId"] as? String)?.let(UUID::fromString))
        targets.forEach { notifyUser(it, "客户暂未验收", "订单 #${order["orderNo"]}：${reason.take(80)}", "ORDER", orderId) }
        emitOrder(orderId, "IN_SERVICE", listOf(userId) + targets, "CUSTOMER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun openDispute(userId: UUID, orderId: UUID, reason: String, description: String): Map<String, Any?> {
        val order = lockOrder(orderId)
        if (order["userId"] != userId.toString()) notFound("订单不存在")
        if (order["status"] !in listOf("IN_SERVICE", "PENDING_ACCEPTANCE")) conflict("当前状态不能发起售后")
        if (reason.isBlank() || description.isBlank()) badRequest("请选择原因并填写说明")
        jdbc.update("update orders set status='DISPUTED',dispute_reason=?,updated_at=now(),version=version+1 where id=?", "${reason.take(50)}：${description.take(220)}", orderId)
        log(orderId, "DISPUTED", "客户发起售后", "${reason.take(50)}：${description.take(220)}", "CUSTOMER")
        val targets = staffIds("DISPATCHER", "MANAGER", "OWNER")
        targets.forEach { notifyUser(it, "订单进入售后", "订单 #${order["orderNo"]} 客户发起售后，请及时处理", "ORDER", orderId) }
        emitOrder(orderId, "DISPUTED", listOf(userId) + targets, "CUSTOMER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun resolveDispute(actor: AuthPrincipal, orderId: UUID, refund: Boolean, note: String): Map<String, Any?> {
        if (actor.staffRole !in listOf("OWNER", "MANAGER", "DISPATCHER")) forbidden()
        val order = lockOrder(orderId)
        if (order["status"] != "DISPUTED") conflict("订单不在售后处理中")
        if (refund) {
            refundPaidOrder(order, note.ifBlank { "客服核实后同意退款" })
            log(orderId, "REFUNDED", "售后已处理：退款", note.ifBlank { "客服核实后同意退款" }, "STAFF")
        } else {
            jdbc.update("update orders set status='COMPLETED',updated_at=now(),version=version+1 where id=?", orderId)
            settlePlayer(order, orderId)
            log(orderId, "COMPLETED", "售后已处理：完成订单", note.ifBlank { "客服核实后驳回售后" }, "STAFF")
        }
        val finalStatus = if (refund) "REFUNDED" else "COMPLETED"
        val targets = listOf(UUID.fromString(order["userId"] as String)) + staffIds("DISPATCHER", "MANAGER", "OWNER") + listOfNotNull((order["playerUserId"] as? String)?.let(UUID::fromString))
        targets.forEach { if (it != actor.userId) notifyUser(it, "售后处理完成", "订单 #${order["orderNo"]} 的售后已处理", "ORDER", orderId) }
        emitOrder(orderId, finalStatus, targets, "STAFF")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun broadcast(actor: AuthPrincipal, orderId: UUID): Map<String, Any?> {
        if (actor.staffRole !in listOf("OWNER", "MANAGER", "DISPATCHER")) forbidden()
        val order = lockOrder(orderId)
        if (order["status"] != "PAID_WAITING_DISPATCH") conflict("该订单当前不需要广播")
        var players = jdbc.query("select user_id from staff_members where role='PLAYER' and online=true", { rs, _ -> UUID.fromString(rs.getString("user_id")) })
        if (players.isEmpty()) players = jdbc.query("select user_id from staff_members where role='PLAYER'", { rs, _ -> UUID.fromString(rs.getString("user_id")) })
        if (players.isEmpty()) conflict("暂无可接单的陪玩师")
        players.forEach { pid ->
            named.update(
                """
                insert into order_offers(order_id,player_user_id,status,created_at) values(:oid,:pid,'OFFERED',now())
                on conflict (order_id,player_user_id) do update set status='OFFERED',created_at=now(),responded_at=null
                where order_offers.status <> 'ACCEPTED'
                """.trimIndent(),
                MapSqlParameterSource().addValue("oid", orderId).addValue("pid", pid),
            )
        }
        log(orderId, "PAID_WAITING_DISPATCH", "已广播抢单", "已向 ${players.size} 位陪玩师发出接单邀请", actor.staffRole ?: "STAFF")
        players.forEach { notifyUser(it, "新的接单邀请", "订单 #${order["orderNo"]} 正在广播，先到先得", "OFFER", orderId) }
        emitOrder(orderId, "PAID_WAITING_DISPATCH", listOf(UUID.fromString(order["userId"] as String)) + players, "STAFF")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun assign(actor: AuthPrincipal, orderId: UUID, playerUserId: UUID, note: String): Map<String, Any?> {
        if (actor.staffRole !in listOf("OWNER", "MANAGER", "DISPATCHER")) forbidden()
        val order = lockOrder(orderId)
        if (order["status"] != "PAID_WAITING_DISPATCH") conflict("订单当前状态不可派单")
        val player = jdbc.query(
            "select s.user_id,s.display_name,u.status from staff_members s join users u on u.id=s.user_id where s.user_id=? and s.role='PLAYER'",
            { rs, _ -> Triple(UUID.fromString(rs.getString("user_id")), rs.getString("display_name"), rs.getString("status")) },
            playerUserId,
        ).firstOrNull() ?: badRequest("陪玩师不存在")
        if (player.third != "ACTIVE") badRequest("陪玩师账号不可用")
        jdbc.update("update order_offers set status='CANCELLED',responded_at=now() where order_id=? and status='OFFERED' and player_user_id<>?", orderId, playerUserId)
        named.update(
            """
            insert into order_offers(order_id,player_user_id,status,created_at) values(:oid,:pid,'OFFERED',now())
            on conflict (order_id,player_user_id) do update set status='OFFERED',created_at=now(),responded_at=null
            """.trimIndent(),
            MapSqlParameterSource().addValue("oid", orderId).addValue("pid", playerUserId),
        )
        jdbc.update(
            "update orders set status='WAITING_PLAYER_ACCEPT',player_user_id=?,assignee_name=?,updated_at=now(),version=version+1 where id=?",
            playerUserId, player.second, orderId,
        )
        log(orderId, "WAITING_PLAYER_ACCEPT", "已指派陪玩师", "${player.second} 待接单${if (note.isNotBlank()) " · ${note.take(120)}" else ""}", actor.staffRole ?: "STAFF")
        notifyUser(playerUserId, "新订单指派给你", "订单 #${order["orderNo"]} 等待确认接单", "OFFER", orderId)
        val targets = listOf(UUID.fromString(order["userId"] as String), playerUserId) + staffIds("DISPATCHER", "MANAGER", "OWNER")
        emitOrder(orderId, "WAITING_PLAYER_ACCEPT", targets, "STAFF")
        return views.orderDetail(orderId)!!
    }

    fun playerOffers(playerId: UUID): List<Map<String, Any?>> {
        val ids = jdbc.query(
            """
            select o.id from orders o join order_offers f on f.order_id=o.id
            where f.player_user_id=? and f.status='OFFERED' and o.status in ('PAID_WAITING_DISPATCH','WAITING_PLAYER_ACCEPT')
              and (o.player_user_id is null or o.player_user_id=?)
            order by o.created_at desc
            """.trimIndent(),
            { rs, _ -> UUID.fromString(rs.getString("id")) }, playerId, playerId,
        )
        return ids.mapNotNull { views.orderDetail(it) }
    }

    fun playerOrders(playerId: UUID): List<Map<String, Any?>> {
        val ids = jdbc.query("select id from orders where player_user_id=? order by created_at desc limit 100", { rs, _ -> UUID.fromString(rs.getString("id")) }, playerId)
        return ids.mapNotNull { views.orderSummary(it) }
    }

    @Transactional
    fun playerAccept(playerId: UUID, orderId: UUID): Map<String, Any?> {
        val order = lockOrder(orderId)
        val currentStatus = order["status"] as String
        val offer = jdbc.query("select status from order_offers where order_id=? and player_user_id=? for update", { rs, _ -> rs.getString("status") }, orderId, playerId).firstOrNull()
        val allowed = (currentStatus == "PAID_WAITING_DISPATCH" && offer == "OFFERED") ||
            (currentStatus == "WAITING_PLAYER_ACCEPT" && order["playerUserId"] == playerId.toString())
        if (!allowed) conflict("该订单已被其他陪玩师接走或指派已变更")
        val name = jdbc.query("select display_name from staff_members where user_id=?", { rs, _ -> rs.getString("display_name") }, playerId).firstOrNull() ?: "陪玩师"
        jdbc.update(
            "update orders set status='WAITING_SERVICE',player_user_id=?,assignee_name=?,accepted_at=now(),updated_at=now(),version=version+1 where id=?",
            playerId, name, orderId,
        )
        jdbc.update("update order_offers set status='ACCEPTED',responded_at=now() where order_id=? and player_user_id=?", orderId, playerId)
        jdbc.update("update order_offers set status='SUPERSEDED',responded_at=now() where order_id=? and player_user_id<>? and status='OFFERED'", orderId, playerId)
        log(orderId, "WAITING_SERVICE", "陪玩师已接单", "$name 已接单，等待开始服务", "PLAYER")
        val targets = listOf(UUID.fromString(order["userId"] as String), playerId) + staffIds("DISPATCHER", "MANAGER", "OWNER")
        notifyUser(UUID.fromString(order["userId"] as String), "陪玩师已接单", "订单 #${order["orderNo"]} 已由 $name 接单", "ORDER", orderId)
        emitOrder(orderId, "WAITING_SERVICE", targets, "PLAYER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun playerDecline(playerId: UUID, orderId: UUID): Map<String, Any?> {
        val order = lockOrder(orderId)
        jdbc.update("update order_offers set status='DECLINED',responded_at=now() where order_id=? and player_user_id=?", orderId, playerId)
        if (order["status"] == "WAITING_PLAYER_ACCEPT" && order["playerUserId"] == playerId.toString()) {
            jdbc.update("update orders set status='PAID_WAITING_DISPATCH',player_user_id=null,assignee_name=null,updated_at=now(),version=version+1 where id=?", orderId)
            log(orderId, "PAID_WAITING_DISPATCH", "陪玩师婉拒，重新派单", "客服将重新安排陪玩师", "PLAYER")
            val targets = staffIds("DISPATCHER", "MANAGER", "OWNER") + listOf(UUID.fromString(order["userId"] as String))
            targets.forEach { notifyUser(it, "陪玩师暂无法接单", "订单 #${order["orderNo"]} 已回到待派单", "ORDER", orderId) }
            emitOrder(orderId, "PAID_WAITING_DISPATCH", targets, "PLAYER")
        }
        return views.orderDetail(orderId)!!
    }

    private fun ensureCanOperate(actor: AuthPrincipal, order: Map<String, Any?>) {
        val role = actor.staffRole
        val allowed = role in listOf("OWNER", "MANAGER", "DISPATCHER") || (role == "PLAYER" && order["playerUserId"] == actor.userId.toString())
        if (!allowed) forbidden()
    }

    fun staffOrderDetail(actor: AuthPrincipal, orderId: UUID): Map<String, Any?> {
        val order = jdbc.query("select * from orders where id=?", { rs, _ -> orderCore(rs) }, orderId).firstOrNull() ?: notFound("订单不存在")
        val allowed = actor.staffRole in listOf("OWNER", "MANAGER", "DISPATCHER", "FINANCE") ||
            (actor.staffRole == "PLAYER" && (order["playerUserId"] == actor.userId.toString() || jdbc.query(
                "select 1 from order_offers where order_id=? and player_user_id=? and status='OFFERED'", { _, _ -> true }, orderId, actor.userId,
            ).isNotEmpty()))
        if (!allowed) notFound("订单不存在")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun start(actor: AuthPrincipal, orderId: UUID): Map<String, Any?> {
        val order = lockOrder(orderId)
        ensureCanOperate(actor, order)
        if (order["status"] != "WAITING_SERVICE") conflict("订单当前状态不可开始服务")
        jdbc.update("update orders set status='IN_SERVICE',started_at=now(),updated_at=now(),version=version+1 where id=?", orderId)
        log(orderId, "IN_SERVICE", "服务已开始", "陪玩师已开始服务，请按约定进行", if (actor.staffRole == "PLAYER") "PLAYER" else "STAFF")
        val customerId = UUID.fromString(order["userId"] as String)
        val targets = listOf(customerId) + staffIds("DISPATCHER", "MANAGER", "OWNER") + listOfNotNull((order["playerUserId"] as? String)?.let(UUID::fromString))
        notifyUser(customerId, "服务已开始", "订单 #${order["orderNo"]} 陪玩师已开始服务", "ORDER", orderId)
        emitOrder(orderId, "IN_SERVICE", targets, "PLAYER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun complete(actor: AuthPrincipal, orderId: UUID, note: String, fileIds: List<String>): Map<String, Any?> {
        val order = lockOrder(orderId)
        ensureCanOperate(actor, order)
        if (order["status"] != "IN_SERVICE") conflict("订单当前状态不可提交完成")
        if (note.isBlank() && fileIds.isEmpty()) badRequest("请填写完成说明或上传履约凭证")
        fileIds.take(6).forEach { raw ->
            val fid = try { UUID.fromString(raw) } catch (_: Exception) { badRequest("凭证文件格式不正确") }
            val file = jdbc.query("select owner_user_id from files where id=?", { rs, _ -> rs.getString("owner_user_id") }, fid).firstOrNull() ?: badRequest("凭证文件不存在")
            if ((actor.staffRole == "PLAYER" || actor.staffRole == "DISPATCHER") && file != actor.userId.toString()) badRequest("只能使用自己上传的凭证")
            named.update(
                "insert into order_evidence(id,order_id,file_id,kind,note,uploaded_by) values(:id,:oid,:fid,'COMPLETION',:note,:uid)",
                MapSqlParameterSource().addValue("id", newId()).addValue("oid", orderId).addValue("fid", fid)
                    .addValue("note", note.take(250)).addValue("uid", actor.userId),
            )
        }
        jdbc.update("update orders set status='PENDING_ACCEPTANCE',proof_note=?,submitted_at=now(),updated_at=now(),version=version+1 where id=?", note.take(500), orderId)
        log(orderId, "PENDING_ACCEPTANCE", "陪玩师提交完成", note.ifBlank { "已上传履约凭证，等待客户验收" }, if (actor.staffRole == "PLAYER") "PLAYER" else "STAFF")
        val customerId = UUID.fromString(order["userId"] as String)
        notifyUser(customerId, "订单待验收", "订单 #${order["orderNo"]} 已提交完成，请查看凭证并验收", "ORDER", orderId)
        val targets = listOf(customerId) + staffIds("DISPATCHER", "MANAGER", "OWNER") + listOfNotNull((order["playerUserId"] as? String)?.let(UUID::fromString))
        emitOrder(orderId, "PENDING_ACCEPTANCE", targets, "PLAYER")
        return views.orderDetail(orderId)!!
    }

    @Transactional
    fun review(userId: UUID, orderId: UUID, rating: Int, content: String, anonymous: Boolean): Map<String, Any?> {
        if (rating !in 1..5) badRequest("评分需在 1–5 星之间")
        val order = lockOrder(orderId)
        if (order["userId"] != userId.toString()) notFound("订单不存在")
        if (order["status"] != "COMPLETED") conflict("订单完成后才能评价")
        val exists = jdbc.query("select 1 from reviews where order_id=?", { _, _ -> true }, orderId).isNotEmpty()
        if (exists) conflict("该订单已经评价过")
        named.update(
            "insert into reviews(id,order_id,user_id,rating,content,anonymous) values(:id,:oid,:uid,:rating,:content,:anonymous)",
            MapSqlParameterSource().addValue("id", newId()).addValue("oid", orderId).addValue("uid", userId)
                .addValue("rating", rating).addValue("content", content.take(500)).addValue("anonymous", anonymous),
        )
        val productId = order["productId"] as? String
        if (productId != null) {
            jdbc.update(
                """
                update products set rating=(select coalesce(avg(r.rating),5.0) from reviews r join orders o on o.id=r.order_id where o.product_id=products.id),
                    rating_count=(select count(*) from reviews r join orders o on o.id=r.order_id where o.product_id=products.id)
                where id=?
                """.trimIndent(),
                UUID.fromString(productId),
            )
        }
        return mapOf("ok" to true)
    }

    @Scheduled(fixedDelay = 60_000)
    fun cancelExpiredPendingOrders() {
        val ids = jdbc.query(
            "select id from orders where status='PENDING_PAYMENT' and expires_at < now() limit 50",
            { rs, _ -> UUID.fromString(rs.getString("id")) },
        )
        ids.forEach { id ->
            val changed = jdbc.update("update orders set status='CANCELLED',cancelled_at=now(),updated_at=now(),version=version+1 where id=? and status='PENDING_PAYMENT'", id)
            if (changed > 0) log(id, "CANCELLED", "支付超时，订单自动取消", "超过 15 分钟未支付", "SYSTEM")
        }
    }
}
