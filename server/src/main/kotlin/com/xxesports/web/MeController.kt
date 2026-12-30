package com.xxesports.web

import com.xxesports.common.badRequest
import com.xxesports.common.newId
import com.xxesports.common.notFound
import com.xxesports.common.ts
import com.xxesports.config.AppProperties
import com.xxesports.security.AuthContext
import com.xxesports.service.AuthService
import com.xxesports.service.StorageService
import com.xxesports.service.ViewService
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class UpdateMeRequest(val nickname: String? = null)
data class PrivacyRequest(val personalized: Boolean? = null, val marketing: Boolean? = null)
data class RechargeRequest(val amountCents: Int = 0)

@RestController
@RequestMapping("/api/v1")
class MeController(
    private val jdbc: JdbcTemplate,
    private val named: NamedParameterJdbcTemplate,
    private val auth: AuthContext,
    private val authService: AuthService,
    private val views: ViewService,
    private val storage: StorageService,
    private val props: AppProperties,
) {
    @GetMapping("/me")
    fun me(): Map<String, Any?> = authService.meView(auth.requireUser().userId)

    @PatchMapping("/me")
    fun updateMe(@RequestBody req: UpdateMeRequest): Map<String, Any?> {
        val userId = auth.requireUser().userId
        val nickname = req.nickname?.trim()?.takeIf { it.isNotEmpty() }
        if (nickname != null) {
            if (nickname.length > 20) badRequest("昵称不能超过 20 个字")
            jdbc.update("update users set nickname=?,updated_at=now() where id=?", nickname, userId)
            jdbc.update("update staff_members set display_name=?,updated_at=now() where user_id=?", nickname, userId)
        }
        return authService.meView(userId)
    }

    @PostMapping("/me/age-confirm")
    fun confirmAge(): Map<String, Any?> {
        val userId = auth.requireUser().userId
        jdbc.update("update users set age_confirmed=true,updated_at=now() where id=?", userId)
        return mapOf("ok" to true)
    }

    @GetMapping("/me/privacy")
    fun privacy(): Map<String, Any?> {
        val userId = auth.requireUser().userId
        return jdbc.query("select personalized,marketing from users where id=?", { rs, _ ->
            mapOf("personalized" to rs.getBoolean("personalized"), "marketing" to rs.getBoolean("marketing"))
        }, userId).firstOrNull() ?: emptyMap()
    }

    @PatchMapping("/me/privacy")
    fun updatePrivacy(@RequestBody req: PrivacyRequest): Map<String, Any?> {
        val userId = auth.requireUser().userId
        if (req.personalized != null) jdbc.update("update users set personalized=?,updated_at=now() where id=?", req.personalized, userId)
        if (req.marketing != null) jdbc.update("update users set marketing=?,updated_at=now() where id=?", req.marketing, userId)
        return privacy()
    }

    @DeleteMapping("/me")
    fun deleteMe(): Map<String, Any?> {
        val userId = auth.requireUser().userId
        val active = jdbc.query("select 1 from orders where user_id=? and status in ('PENDING_PAYMENT','PAID_WAITING_DISPATCH','WAITING_PLAYER_ACCEPT','WAITING_SERVICE','IN_SERVICE','PENDING_ACCEPTANCE','DISPUTED') limit 1", { _, _ -> true }, userId).isNotEmpty()
        if (active) badRequest("你有进行中的订单，请等待订单结束后再注销账号")
        jdbc.update(
            "update users set email=?,nickname='已注销用户',status='DELETED',marketing=false,updated_at=now() where id=?",
            "deleted-$userId@deleted.local", userId,
        )
        jdbc.update("update refresh_tokens set revoked_at=now() where user_id=? and revoked_at is null", userId)
        authService.audit(userId, "ACCOUNT_DELETE", "users", userId.toString(), "用户主动注销")
        return mapOf("ok" to true)
    }

    @GetMapping("/favorites")
    fun favorites(): List<Map<String, Any?>> {
        val userId = auth.requireUser().userId
        val ids = jdbc.query("select product_id from favorites where user_id=? order by created_at desc", { rs, _ -> UUID.fromString(rs.getString("product_id")) }, userId)
        return ids.mapNotNull { views.productView(it, userId) }
    }

    @PutMapping("/favorites/{productId}")
    fun addFavorite(@PathVariable productId: String): Map<String, Any?> {
        val userId = auth.requireUser().userId
        val pid = parseUuid(productId, "商品不存在")
        views.productView(pid, userId) ?: notFound("商品不存在")
        named.update(
            "insert into favorites(user_id,product_id) values(:uid,:pid) on conflict (user_id,product_id) do nothing",
            MapSqlParameterSource().addValue("uid", userId).addValue("pid", pid),
        )
        return mapOf("favorite" to true)
    }

    @DeleteMapping("/favorites/{productId}")
    fun removeFavorite(@PathVariable productId: String): Map<String, Any?> {
        val userId = auth.requireUser().userId
        val pid = parseUuid(productId, "商品不存在")
        jdbc.update("delete from favorites where user_id=? and product_id=?", userId, pid)
        return mapOf("favorite" to false)
    }

    @GetMapping("/wallet")
    fun wallet(): Map<String, Any?> = walletView(auth.requireUser().userId)

    @GetMapping("/wallet/ledger")
    fun ledger(): List<Map<String, Any?>> = ledgerFor(auth.requireUser().userId)

    @PostMapping("/wallet/recharge")
    @Transactional
    fun recharge(@RequestBody req: RechargeRequest): Map<String, Any?> {
        if (!props.allowMockPay) badRequest("当前环境未开启模拟充值")
        if (req.amountCents !in 100..5_000_000) badRequest("充值金额需在 1 元到 50000 元之间")
        val userId = auth.requireUser().userId
        named.update(
            "insert into wallet_accounts(user_id,available_cents,pending_cents) values(:id,0,0) on conflict (user_id) do nothing",
            MapSqlParameterSource("id", userId),
        )
        val rows = jdbc.query("select available_cents from wallet_accounts where user_id=? for update", { rs, _ -> rs.getLong("available_cents") }, userId)
        val after = (rows.firstOrNull() ?: 0L) + req.amountCents
        jdbc.update("update wallet_accounts set available_cents=?,updated_at=now() where user_id=?", after, userId)
        named.update(
            "insert into ledger_entries(user_id,type,amount_cents,balance_after,memo) values(:uid,'RECHARGE',:amount,:after,'模拟充值')",
            MapSqlParameterSource().addValue("uid", userId).addValue("amount", req.amountCents.toLong()).addValue("after", after),
        )
        return walletView(userId)
    }

    @GetMapping("/notifications")
    fun notifications(): List<Map<String, Any?>> = jdbc.query(
        "select id,title,body,type,order_id,read,created_at from notifications where user_id=? order by created_at desc limit 100",
        { rs, _ ->
            mapOf(
                "id" to rs.getString("id"), "title" to rs.getString("title"), "body" to rs.getString("body"),
                "type" to rs.getString("type"), "orderId" to rs.getString("order_id"),
                "read" to rs.getBoolean("read"), "createdAt" to rs.ts("created_at"),
            )
        },
        auth.requireUser().userId,
    )

    @PostMapping("/notifications/read")
    fun readNotifications(): Map<String, Any?> {
        jdbc.update("update notifications set read=true where user_id=? and read=false", auth.requireUser().userId)
        return mapOf("ok" to true)
    }

    fun walletView(userId: UUID): Map<String, Any?> {
        val wallet = jdbc.query(
            "select available_cents,pending_cents from wallet_accounts where user_id=?",
            { rs, _ -> mapOf("availableCents" to rs.getLong("available_cents"), "pendingCents" to rs.getLong("pending_cents")) },
            userId,
        ).firstOrNull() ?: mapOf("availableCents" to 0L, "pendingCents" to 0L)
        return wallet + mapOf("mockRechargeEnabled" to props.allowMockPay)
    }

    fun ledgerFor(userId: UUID): List<Map<String, Any?>> = jdbc.query(
        "select id,order_id,type,amount_cents,balance_after,memo,created_at from ledger_entries where user_id=? order by created_at desc,id desc limit 100",
        { rs, _ ->
            mapOf(
                "id" to rs.getLong("id"), "orderId" to rs.getString("order_id"), "type" to rs.getString("type"),
                "amountCents" to rs.getLong("amount_cents"), "balanceAfterCents" to rs.getLong("balance_after"),
                "memo" to rs.getString("memo"), "createdAt" to rs.ts("created_at"),
            )
        },
        userId,
    )

    private fun parseUuid(raw: String, message: String): UUID = try { UUID.fromString(raw) } catch (_: Exception) { notFound(message) }
}
