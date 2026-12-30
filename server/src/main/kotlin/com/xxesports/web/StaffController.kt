package com.xxesports.web

import com.xxesports.common.badRequest
import com.xxesports.common.conflict
import com.xxesports.common.maps
import com.xxesports.common.newId
import com.xxesports.common.notFound
import com.xxesports.common.ts
import com.xxesports.security.AuthContext
import com.xxesports.service.AuthService
import com.xxesports.service.OrderService
import com.xxesports.service.StorageService
import com.xxesports.service.ViewService
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

data class AssignRequest(val playerUserId: String = "", val note: String = "")
data class CompleteOrderRequest(val note: String = "", val fileIds: List<String> = emptyList())
data class ResolveDisputeRequest(val refund: Boolean = false, val note: String = "")
data class InviteRequest(val role: String = "PLAYER")
data class AcceptInviteRequest(val code: String = "")
data class ProductRequest(
    val gameId: String? = null, val category: String? = null, val type: String? = null,
    val title: String? = null, val subtitle: String? = null, val description: String? = null,
    val priceCents: Int? = null, val originalPriceCents: Int? = null, val durationMinutes: Int? = null,
    val tags: List<String>? = null, val targetAmount: Long? = null, val deliveryHours: Int? = null,
    val completionCriteria: String? = null, val compensationRule: String? = null,
    val coverFileId: String? = null, val status: String? = null, val skuName: String? = null,
)
data class ProductStatusRequest(val status: String = "ACTIVE")
data class PlayerProfileRequest(val online: Boolean? = null, val bio: String? = null, val tags: List<String>? = null)
data class WithdrawRequest(val amountCents: Long = 0, val accountLabel: String = "默认结算账户")
data class WithdrawReviewRequest(val approve: Boolean = true)
data class AnnouncementRequest(val title: String = "", val body: String = "", val pinned: Boolean = false, val status: String = "PUBLISHED")

@RestController
@RequestMapping("/api/v1/staff")
class StaffController(
    private val jdbc: JdbcTemplate,
    private val named: NamedParameterJdbcTemplate,
    private val auth: AuthContext,
    private val authService: AuthService,
    private val orders: OrderService,
    private val views: ViewService,
    private val storage: StorageService,
    private val meController: MeController,
) {
    private val managementRoles = arrayOf("OWNER", "MANAGER", "DISPATCHER")

    @GetMapping("/dashboard")
    fun dashboard(): Map<String, Any?> {
        val principal = auth.requireStaff("OWNER", "MANAGER", "DISPATCHER", "FINANCE")
        val metrics = jdbc.query(
            """
            select
              coalesce(sum(case when paid_at >= date_trunc('day', now()) and status not in ('PENDING_PAYMENT','CANCELLED','REFUNDED') then payable_cents else 0 end),0) as today_gmv,
              count(case when paid_at >= date_trunc('day', now()) and status not in ('PENDING_PAYMENT','CANCELLED','REFUNDED') then 1 end) as today_orders,
              count(case when status='PAID_WAITING_DISPATCH' then 1 end) as pending_dispatch,
              count(case when status='PENDING_ACCEPTANCE' then 1 end) as pending_acceptance,
              count(case when status='IN_SERVICE' then 1 end) as in_service,
              count(case when status='COMPLETED' and completed_at >= date_trunc('day', now()) then 1 end) as completed_today,
              count(distinct user_id) as customers
            from orders
            """.trimIndent(),
            { rs, _ ->
                mapOf(
                    "todayGmvCents" to rs.getLong("today_gmv"), "todayOrders" to rs.getInt("today_orders"),
                    "pendingDispatch" to rs.getInt("pending_dispatch"), "pendingAcceptance" to rs.getInt("pending_acceptance"),
                    "inService" to rs.getInt("in_service"), "completedToday" to rs.getInt("completed_today"),
                    "customers" to rs.getInt("customers"),
                )
            },
        ).firstOrNull() ?: emptyMap()
        val byDate = jdbc.query(
            """
            select ((paid_at at time zone 'Asia/Shanghai')::date) as d, coalesce(sum(payable_cents),0) as gmv, count(*) as cnt
            from orders where paid_at >= now() - interval '7 days' and status not in ('PENDING_PAYMENT','CANCELLED','REFUNDED')
            group by 1
            """.trimIndent(),
            { rs, _ -> rs.getTimestamp("d").toLocalDateTime().toLocalDate().toString() to (rs.getLong("gmv") to rs.getInt("cnt")) },
        ).associate { it.first to it.second }
        val today = LocalDate.now(ZoneId.of("Asia/Shanghai"))
        val trend = (6 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            val pair = byDate[d.toString()] ?: (0L to 0)
            mapOf("date" to d.toString(), "label" to d.format(DateTimeFormatter.ofPattern("MM/dd")), "gmvCents" to pair.first, "orders" to pair.second)
        }
        val recentIds = jdbc.query("select id from orders order by created_at desc limit 6", { rs, _ -> UUID.fromString(rs.getString("id")) })
        val staffName = jdbc.query("select display_name from staff_members where user_id=?", { rs, _ -> rs.getString("display_name") }, principal.userId).firstOrNull() ?: ""
        return mapOf(
            "role" to principal.staffRole, "staffName" to staffName, "metrics" to metrics, "trend" to trend,
            "recentOrders" to recentIds.mapNotNull { views.orderSummary(it) },
        )
    }

    @GetMapping("/orders")
    fun staffOrders(@RequestParam(required = false) status: String?): List<Map<String, Any?>> {
        auth.requireStaff("OWNER", "MANAGER", "DISPATCHER", "FINANCE")
        val ids = if (status.isNullOrBlank() || status == "ALL") {
            jdbc.query("select id from orders order by created_at desc limit 150", { rs, _ -> UUID.fromString(rs.getString("id")) })
        } else {
            jdbc.query("select id from orders where status=? order by created_at desc limit 150", { rs, _ -> UUID.fromString(rs.getString("id")) }, status)
        }
        return ids.mapNotNull { views.orderSummary(it) }
    }

    @GetMapping("/orders/{id}")
    fun staffOrder(@PathVariable id: String): Map<String, Any?> = orders.staffOrderDetail(auth.requireStaff(), parseOrder(id))

    @PostMapping("/orders/{id}/broadcast")
    fun broadcast(@PathVariable id: String): Map<String, Any?> = orders.broadcast(auth.requireStaff(*managementRoles), parseOrder(id))

    @PostMapping("/orders/{id}/assign")
    fun assign(@PathVariable id: String, @RequestBody req: AssignRequest): Map<String, Any?> {
        val actor = auth.requireStaff(*managementRoles)
        val playerId = try { UUID.fromString(req.playerUserId) } catch (_: Exception) { badRequest("请选择陪玩师") }
        return orders.assign(actor, parseOrder(id), playerId, req.note)
    }

    @PostMapping("/orders/{id}/start")
    fun start(@PathVariable id: String): Map<String, Any?> = orders.start(auth.requireStaff(*managementRoles, "PLAYER"), parseOrder(id))

    @PostMapping("/orders/{id}/complete")
    fun complete(@PathVariable id: String, @RequestBody req: CompleteOrderRequest): Map<String, Any?> =
        orders.complete(auth.requireStaff(*managementRoles, "PLAYER"), parseOrder(id), req.note, req.fileIds)

    @PostMapping("/orders/{id}/resolve-dispute")
    fun resolveDispute(@PathVariable id: String, @RequestBody req: ResolveDisputeRequest): Map<String, Any?> =
        orders.resolveDispute(auth.requireStaff(*managementRoles), parseOrder(id), req.refund, req.note)

    @GetMapping("/products")
    fun products(): List<Map<String, Any?>> {
        auth.requireStaff("OWNER", "MANAGER", "DISPATCHER", "FINANCE")
        return jdbc.query("select id from products order by created_at desc", { rs, _ -> UUID.fromString(rs.getString("id")) }).mapNotNull { views.productView(it) }
    }

    @PostMapping("/products")
    fun createProduct(@RequestBody req: ProductRequest): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "MANAGER")
        val title = req.title?.trim().orEmpty()
        if (title.length !in 2..40) badRequest("商品标题需为 2–40 个字")
        val gameId = req.gameId?.trim().orEmpty()
        val gameExists = jdbc.query("select 1 from games where id=?", { _, _ -> true }, gameId).isNotEmpty()
        if (!gameExists) badRequest("请选择有效的游戏")
        val price = req.priceCents ?: 0
        if (price !in 1..100_000_000) badRequest("价格需在 0.01 元到 100 万元之间")
        val pid = newId()
        val cover = req.coverFileId?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            val fid = try { UUID.fromString(raw) } catch (_: Exception) { badRequest("封面文件无效") }
            storage.find(fid) ?: badRequest("封面文件不存在")
            fid
        }
        named.update(
            """
            insert into products(id,game_id,category,type,title,subtitle,description,cover_file_id,price_cents,original_price_cents,
                duration_minutes,stock,unlimited_stock,tags,target_amount,delivery_hours,completion_criteria,compensation_rule,status,review_status,sort_weight,created_at,updated_at)
            values(:id,:game,:category,:type,:title,:subtitle,:description,:cover,:price,:original,:duration,99,true,:tags,:target,:hours,:criteria,:compensation,'ACTIVE','APPROVED',50,now(),now())
            """.trimIndent(),
            MapSqlParameterSource().addValue("id", pid).addValue("game", gameId).addValue("category", req.category?.take(40) ?: "陪玩")
                .addValue("type", req.type?.take(30) ?: "COMPANION").addValue("title", title).addValue("subtitle", req.subtitle.orEmpty().take(160))
                .addValue("description", req.description.orEmpty().take(5000)).addValue("cover", cover).addValue("price", price)
                .addValue("original", req.originalPriceCents?.takeIf { it >= price }).addValue("duration", req.durationMinutes)
                .addValue("tags", req.tags.orEmpty().take(8).joinToString(",") { it.trim().take(12) }).addValue("target", req.targetAmount)
                .addValue("hours", req.deliveryHours).addValue("criteria", req.completionCriteria?.take(1000))
                .addValue("compensation", req.compensationRule?.take(1000)),
        )
        val skuId = newId()
        named.update(
            "insert into product_skus(id,product_id,name,price_cents,original_price_cents,stock,unlimited_stock,duration_minutes,sort_order) values(:id,:pid,:name,:price,:original,99,true,:duration,0)",
            MapSqlParameterSource().addValue("id", skuId).addValue("pid", pid).addValue("name", req.skuName?.take(80) ?: title.take(80))
                .addValue("price", price).addValue("original", req.originalPriceCents?.takeIf { it >= price }).addValue("duration", req.durationMinutes),
        )
        authService.audit(actor.userId, "PRODUCT_CREATE", "products", pid.toString(), title)
        return views.productView(pid)!!
    }

    @PatchMapping("/products/{id}")
    fun updateProduct(@PathVariable id: String, @RequestBody req: ProductRequest): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "MANAGER")
        val pid = parseProduct(id)
        if (req.title != null && req.title.trim().length !in 2..40) badRequest("商品标题需为 2–40 个字")
        if (req.priceCents != null && req.priceCents !in 1..100_000_000) badRequest("价格需在 0.01 元到 100 万元之间")
        val cover = req.coverFileId?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            val fid = try { UUID.fromString(raw) } catch (_: Exception) { badRequest("封面文件无效") }
            storage.find(fid) ?: badRequest("封面文件不存在")
            fid
        }
        named.update(
            """
            update products set
              game_id=coalesce(:game,game_id), category=coalesce(:category,category), type=coalesce(:type,type),
              title=coalesce(:title,title), subtitle=coalesce(:subtitle,subtitle), description=coalesce(:description,description),
              cover_file_id=coalesce(:cover,cover_file_id), price_cents=coalesce(:price,price_cents),
              original_price_cents=coalesce(:original,original_price_cents), duration_minutes=coalesce(:duration,duration_minutes),
              tags=coalesce(:tags,tags), target_amount=coalesce(:target,target_amount), delivery_hours=coalesce(:hours,delivery_hours),
              completion_criteria=coalesce(:criteria,completion_criteria), compensation_rule=coalesce(:compensation,compensation_rule),
              updated_at=now()
            where id=:id
            """.trimIndent(),
            MapSqlParameterSource().addValue("id", pid).addValue("game", req.gameId?.takeIf { it.isNotBlank() })
                .addValue("category", req.category?.takeIf { it.isNotBlank() }).addValue("type", req.type?.takeIf { it.isNotBlank() })
                .addValue("title", req.title?.trim()).addValue("subtitle", req.subtitle).addValue("description", req.description)
                .addValue("cover", cover).addValue("price", req.priceCents).addValue("original", req.originalPriceCents)
                .addValue("duration", req.durationMinutes)
                .addValue("tags", req.tags?.takeIf { it.isNotEmpty() }?.joinToString(",") { it.trim().take(12) })
                .addValue("target", req.targetAmount).addValue("hours", req.deliveryHours)
                .addValue("criteria", req.completionCriteria).addValue("compensation", req.compensationRule),
        )
        if (req.priceCents != null || req.durationMinutes != null || req.skuName != null) {
            val firstSku = jdbc.query("select id from product_skus where product_id=? order by sort_order,id limit 1", { rs, _ -> UUID.fromString(rs.getString("id")) }, pid).firstOrNull()
            if (firstSku != null) {
                named.update(
                    "update product_skus set name=coalesce(:name,name),price_cents=coalesce(:price,price_cents),original_price_cents=coalesce(:original,original_price_cents),duration_minutes=coalesce(:duration,duration_minutes) where id=:id",
                    MapSqlParameterSource().addValue("id", firstSku).addValue("name", req.skuName?.takeIf { it.isNotBlank() })
                        .addValue("price", req.priceCents).addValue("original", req.originalPriceCents).addValue("duration", req.durationMinutes),
                )
            }
        }
        authService.audit(actor.userId, "PRODUCT_UPDATE", "products", pid.toString(), "title=${req.title ?: "unchanged"}")
        return views.productView(pid)!!
    }

    @PostMapping("/products/{id}/status")
    fun productStatus(@PathVariable id: String, @RequestBody req: ProductStatusRequest): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "MANAGER")
        val pid = parseProduct(id)
        if (req.status !in listOf("ACTIVE", "PAUSED", "ARCHIVED")) badRequest("不支持的上下架状态")
        jdbc.update("update products set status=?,updated_at=now() where id=?", req.status, pid)
        authService.audit(actor.userId, "PRODUCT_STATUS", "products", pid.toString(), req.status)
        return views.productView(pid)!!
    }

    @GetMapping("/players")
    fun players(): List<Map<String, Any?>> {
        auth.requireStaff("OWNER", "MANAGER", "DISPATCHER", "FINANCE")
        return jdbc.query(
            """
            select s.user_id,s.display_name,s.bio,s.tags,s.online,s.rating,s.completed_count,u.nickname,u.avatar_file_id,
                   coalesce(w.available_cents,0) as available_cents,coalesce(w.pending_cents,0) as pending_cents
            from staff_members s join users u on u.id=s.user_id left join wallet_accounts w on w.user_id=s.user_id
            where s.role='PLAYER' order by s.online desc,s.rating desc,s.display_name
            """.trimIndent(),
            { rs, _ ->
                val uid = rs.getString("user_id")
                mapOf(
                    "userId" to uid, "displayName" to rs.getString("display_name"), "nickname" to rs.getString("nickname"),
                    "bio" to rs.getString("bio"), "tags" to rs.getString("tags").split(',').map { it.trim() }.filter { it.isNotEmpty() },
                    "online" to rs.getBoolean("online"), "rating" to rs.getBigDecimal("rating").toDouble(),
                    "completedCount" to rs.getInt("completed_count"),
                    "avatarUrl" to storage.url(rs.getString("avatar_file_id")?.let(UUID::fromString), public = true),
                    "availableCents" to rs.getLong("available_cents"), "pendingCents" to rs.getLong("pending_cents"),
                )
            },
        )
    }

    @PatchMapping("/players/me")
    fun updatePlayerMe(@RequestBody req: PlayerProfileRequest): Map<String, Any?> {
        val principal = auth.requireStaff("PLAYER", "OWNER", "MANAGER", "DISPATCHER", "FINANCE")
        named.update(
            "update staff_members set online=coalesce(:online,online),bio=coalesce(:bio,bio),tags=coalesce(:tags,tags),updated_at=now() where user_id=:uid",
            MapSqlParameterSource().addValue("uid", principal.userId).addValue("online", req.online)
                .addValue("bio", req.bio?.take(500)).addValue("tags", req.tags?.joinToString(",") { it.trim().take(24) }),
        )
        return authService.meView(principal.userId)
    }

    @PostMapping("/invites")
    fun createInvite(@RequestBody req: InviteRequest): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER")
        return authService.createInvite(actor.userId, req.role.uppercase())
    }

    @GetMapping("/invites")
    fun invites(): List<Map<String, Any?>> {
        auth.requireStaff("OWNER")
        return jdbc.query(
            "select i.code,i.role,i.expires_at,i.used_at,i.used_by,u.nickname as used_name from staff_invites i left join users u on u.id=i.used_by order by i.created_at desc limit 50",
            { rs, _ ->
                mapOf("code" to rs.getString("code"), "role" to rs.getString("role"), "expiresAt" to rs.ts("expires_at"),
                    "usedAt" to rs.ts("used_at"), "usedByName" to rs.getString("used_name"))
            },
        )
    }

    @PostMapping("/accept-invite")
    fun acceptInvite(@RequestBody req: AcceptInviteRequest): Map<String, Any?> {
        val principal = auth.requireUser()
        val role = authService.acceptInvite(principal.userId, req.code)
        return mapOf("role" to role)
    }

    @GetMapping("/finance/overview")
    fun financeOverview(): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "FINANCE", "MANAGER")
        val summary = jdbc.query(
            """
            select
              coalesce((select sum(payable_cents) from orders where status='COMPLETED'),0) as revenue,
              coalesce((select sum(amount_cents) from withdrawals where status='SUCCEEDED'),0) as withdrawn,
              coalesce((select sum(w.pending_cents) from wallet_accounts w join staff_members s on s.user_id=w.user_id where s.role='PLAYER'),0) as pending_player,
              (select count(*) from orders where status='COMPLETED') as completed,
              (select count(*) from withdrawals where status='PENDING_REVIEW') as pending_withdrawals
            """.trimIndent(),
            { rs, _ ->
                mapOf(
                    "revenueCents" to rs.getLong("revenue"), "withdrawnCents" to rs.getLong("withdrawn"),
                    "pendingPlayerCents" to rs.getLong("pending_player"), "completedOrders" to rs.getInt("completed"),
                    "pendingWithdrawals" to rs.getInt("pending_withdrawals"),
                )
            },
        ).firstOrNull() ?: emptyMap()
        val orderLedger = jdbc.query(
            "select id,order_no,title_snapshot,payable_cents,player_share_cents,completed_at,refunded_at from (select o.*, null::timestamptz as refunded_at from orders o) x where status='COMPLETED' order by completed_at desc nulls last limit 30",
            { rs, _ ->
                mapOf(
                    "type" to "ORDER_INCOME", "orderId" to rs.getString("id"), "orderNo" to rs.getString("order_no"),
                    "title" to rs.getString("title_snapshot"), "amountCents" to rs.getLong("payable_cents"),
                    "playerShareCents" to rs.getLong("player_share_cents"), "createdAt" to rs.ts("completed_at"),
                )
            },
        )
        val withdrawals = jdbc.query(
            "select w.id,w.user_id,w.amount_cents,w.account_label,w.status,w.created_at,w.processed_at,u.nickname from withdrawals w join users u on u.id=w.user_id order by w.created_at desc limit 50",
            { rs, _ ->
                mapOf(
                    "id" to rs.getString("id"), "userId" to rs.getString("user_id"), "nickname" to rs.getString("nickname"),
                    "amountCents" to rs.getLong("amount_cents"), "accountLabel" to rs.getString("account_label"),
                    "status" to rs.getString("status"), "createdAt" to rs.ts("created_at"), "processedAt" to rs.ts("processed_at"),
                )
            },
        )
        return mapOf("role" to actor.staffRole, "summary" to summary, "orderLedger" to orderLedger, "withdrawals" to withdrawals)
    }

    @GetMapping("/earnings")
    fun earnings(): Map<String, Any?> {
        val principal = auth.requireStaff()
        val wallet = meController.walletView(principal.userId)
        val ledger = meController.ledgerFor(principal.userId)
        val withdrawals = jdbc.query(
            "select id,amount_cents,account_label,status,created_at,processed_at from withdrawals where user_id=? order by created_at desc limit 50",
            { rs, _ ->
                mapOf("id" to rs.getString("id"), "amountCents" to rs.getLong("amount_cents"), "accountLabel" to rs.getString("account_label"),
                    "status" to rs.getString("status"), "createdAt" to rs.ts("created_at"), "processedAt" to rs.ts("processed_at"))
            },
            principal.userId,
        )
        return mapOf("wallet" to wallet, "ledger" to ledger, "withdrawals" to withdrawals)
    }

    @PostMapping("/withdrawals")
    fun withdraw(@RequestBody req: WithdrawRequest): Map<String, Any?> {
        val principal = auth.requireStaff()
        if (req.amountCents <= 0) badRequest("提现金额必须大于 0")
        val balance = jdbc.query("select available_cents from wallet_accounts where user_id=? for update", { rs, _ -> rs.getLong("available_cents") }, principal.userId).firstOrNull() ?: 0L
        if (req.amountCents > balance) badRequest("可提现余额不足")
        val after = balance - req.amountCents
        jdbc.update("update wallet_accounts set available_cents=?,updated_at=now() where user_id=?", after, principal.userId)
        val wid = newId()
        named.update(
            "insert into withdrawals(id,user_id,amount_cents,account_label,status) values(:id,:uid,:amount,:label,'PENDING_REVIEW')",
            MapSqlParameterSource().addValue("id", wid).addValue("uid", principal.userId).addValue("amount", req.amountCents)
                .addValue("label", req.accountLabel.take(80)),
        )
        named.update(
            "insert into ledger_entries(user_id,type,amount_cents,balance_after,memo) values(:uid,'WITHDRAW',:amount,:after,'提现申请')",
            MapSqlParameterSource().addValue("uid", principal.userId).addValue("amount", -req.amountCents).addValue("after", after),
        )
        authService.audit(principal.userId, "WITHDRAW_REQUEST", "withdrawals", wid.toString(), req.amountCents.toString())
        return mapOf("id" to wid.toString(), "status" to "PENDING_REVIEW", "availableCents" to after)
    }

    @PostMapping("/withdrawals/{id}/review")
    fun reviewWithdrawal(@PathVariable id: String, @RequestBody req: WithdrawReviewRequest): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "FINANCE")
        val wid = try { UUID.fromString(id) } catch (_: Exception) { notFound("提现申请不存在") }
        val row = jdbc.query("select user_id,amount_cents,status from withdrawals where id=? for update", { rs, _ ->
            Triple(UUID.fromString(rs.getString("user_id")), rs.getLong("amount_cents"), rs.getString("status"))
        }, wid).firstOrNull() ?: notFound("提现申请不存在")
        if (row.third != "PENDING_REVIEW") conflict("该提现申请已处理")
        if (req.approve) {
            jdbc.update("update withdrawals set status='SUCCEEDED',processed_at=now() where id=?", wid)
            authService.audit(actor.userId, "WITHDRAW_APPROVE", "withdrawals", wid.toString(), row.second.toString())
        } else {
            jdbc.update("update withdrawals set status='REJECTED',processed_at=now() where id=?", wid)
            val balance = jdbc.query("select available_cents from wallet_accounts where user_id=? for update", { rs, _ -> rs.getLong("available_cents") }, row.first).firstOrNull() ?: 0L
            val after = balance + row.second
            jdbc.update("update wallet_accounts set available_cents=?,updated_at=now() where user_id=?", after, row.first)
            named.update(
                "insert into ledger_entries(user_id,type,amount_cents,balance_after,memo) values(:uid,'WITHDRAW_REFUND',:amount,:after,'提现被驳回，金额退回')",
                MapSqlParameterSource().addValue("uid", row.first).addValue("amount", row.second).addValue("after", after),
            )
            authService.audit(actor.userId, "WITHDRAW_REJECT", "withdrawals", wid.toString(), row.second.toString())
        }
        return mapOf("ok" to true)
    }

    @GetMapping("/announcements")
    fun announcements(): List<Map<String, Any?>> {
        auth.requireStaff("OWNER", "MANAGER")
        return jdbc.query("select * from announcements order by pinned desc,published_at desc", { rs, _ ->
            mapOf("id" to rs.getString("id"), "title" to rs.getString("title"), "body" to rs.getString("body"),
                "pinned" to rs.getBoolean("pinned"), "status" to rs.getString("status"), "publishedAt" to rs.ts("published_at"), "updatedAt" to rs.ts("updated_at"))
        })
    }

    @PostMapping("/announcements")
    fun createAnnouncement(@RequestBody req: AnnouncementRequest): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "MANAGER")
        if (req.title.trim().length !in 2..60) badRequest("公告标题需为 2–60 个字")
        if (req.body.trim().length !in 5..3000) badRequest("公告正文需为 5–3000 个字")
        val id = newId()
        named.update(
            "insert into announcements(id,title,body,pinned,status,published_at,updated_at) values(:id,:title,:body,:pinned,:status,now(),now())",
            MapSqlParameterSource().addValue("id", id).addValue("title", req.title.trim()).addValue("body", req.body.trim())
                .addValue("pinned", req.pinned).addValue("status", if (req.status == "DRAFT") "DRAFT" else "PUBLISHED"),
        )
        authService.audit(actor.userId, "ANNOUNCEMENT_CREATE", "announcements", id.toString(), req.title)
        return mapOf("id" to id.toString(), "ok" to true)
    }

    @PatchMapping("/announcements/{id}")
    fun updateAnnouncement(@PathVariable id: String, @RequestBody req: AnnouncementRequest): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "MANAGER")
        val aid = try { UUID.fromString(id) } catch (_: Exception) { notFound("公告不存在") }
        named.update(
            "update announcements set title=coalesce(nullif(:title,''),title),body=coalesce(nullif(:body,''),body),pinned=:pinned,status=:status,updated_at=now() where id=:id",
            MapSqlParameterSource().addValue("id", aid).addValue("title", req.title.trim()).addValue("body", req.body.trim())
                .addValue("pinned", req.pinned).addValue("status", if (req.status == "DRAFT") "DRAFT" else "PUBLISHED"),
        )
        authService.audit(actor.userId, "ANNOUNCEMENT_UPDATE", "announcements", id, req.title)
        return mapOf("ok" to true)
    }

    @DeleteMapping("/announcements/{id}")
    fun archiveAnnouncement(@PathVariable id: String): Map<String, Any?> {
        val actor = auth.requireStaff("OWNER", "MANAGER")
        val aid = try { UUID.fromString(id) } catch (_: Exception) { notFound("公告不存在") }
        jdbc.update("update announcements set status='ARCHIVED',updated_at=now() where id=?", aid)
        authService.audit(actor.userId, "ANNOUNCEMENT_ARCHIVE", "announcements", id, "")
        return mapOf("ok" to true)
    }

    private fun parseOrder(raw: String): UUID = try { UUID.fromString(raw) } catch (_: Exception) { notFound("订单不存在") }
    private fun parseProduct(raw: String): UUID = try { UUID.fromString(raw) } catch (_: Exception) { notFound("商品不存在") }
}
