package com.xxesports.web

import com.xxesports.common.notFound
import com.xxesports.common.ts
import com.xxesports.config.AppProperties
import com.xxesports.security.AuthContext
import com.xxesports.service.StorageService
import com.xxesports.service.ViewService
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class CatalogController(
    private val jdbc: JdbcTemplate,
    private val views: ViewService,
    private val storage: StorageService,
    private val props: AppProperties,
    private val auth: AuthContext,
) {
    private fun announcementView(rs: java.sql.ResultSet): Map<String, Any?> = mapOf(
        "id" to rs.getString("id"), "title" to rs.getString("title"), "body" to rs.getString("body"),
        "pinned" to rs.getBoolean("pinned"), "status" to rs.getString("status"),
        "publishedAt" to rs.ts("published_at"), "updatedAt" to rs.ts("updated_at"),
    )

    @GetMapping("/home")
    fun home(): Map<String, Any?> {
        val company = jdbc.query(
            "select * from company_profile where id=?",
            { rs, _ ->
                mapOf(
                    "id" to rs.getString("id"), "name" to rs.getString("name"), "tagline" to rs.getString("tagline"),
                    "description" to rs.getString("description"),
                    "logoUrl" to storage.url(rs.getString("logo_file_id")?.let(UUID::fromString), public = true),
                    "hours" to rs.getString("hours"), "servicePhone" to rs.getString("service_phone"),
                )
            },
            props.companyId,
        ).firstOrNull() ?: mapOf("name" to "XX电竞", "tagline" to "")
        val announcements = jdbc.query(
            "select * from announcements where status='PUBLISHED' order by pinned desc,published_at desc limit 3",
            { rs, _ -> announcementView(rs) },
        )
        val games = jdbc.query("select * from games order by sort_order,id", { rs, _ ->
            mapOf("id" to rs.getString("id"), "name" to rs.getString("name"), "shortName" to rs.getString("short_name"), "accent" to rs.getString("accent"))
        })
        val featuredIds = jdbc.query(
            "select id from products where status='ACTIVE' and review_status='APPROVED' order by sort_weight desc,sales_count desc limit 10",
            { rs, _ -> UUID.fromString(rs.getString("id")) },
        )
        val featured = featuredIds.mapNotNull { views.productView(it) }
        val categories = jdbc.query("select distinct category from products where status='ACTIVE' order by category", { rs, _ -> rs.getString("category") })
        val coupons = jdbc.query("select id,title,description,amount_cents,min_spend_cents,expires_at from coupons where active=true and (expires_at is null or expires_at>now()) order by amount_cents desc limit 5", { rs, _ ->
            mapOf(
                "id" to rs.getString("id"), "title" to rs.getString("title"), "description" to rs.getString("description"),
                "amountCents" to rs.getInt("amount_cents"), "minSpendCents" to rs.getInt("min_spend_cents"), "expiresAt" to rs.ts("expires_at"),
            )
        })
        val stats = jdbc.query(
            "select (select count(*) from products where status='ACTIVE') as products, (select count(*) from staff_members where role='PLAYER' and online=true) as online_players, (select count(*) from orders where status='COMPLETED') as completed",
            { rs, _ -> mapOf("activeProducts" to rs.getInt("products"), "onlinePlayers" to rs.getInt("online_players"), "completedOrders" to rs.getInt("completed")) },
        ).firstOrNull() ?: emptyMap()
        return mapOf("company" to company, "announcements" to announcements, "games" to games, "categories" to categories, "featured" to featured, "coupons" to coupons, "stats" to stats)
    }

    @GetMapping("/games")
    fun games(): List<Map<String, Any?>> = jdbc.query("select * from games order by sort_order,id", { rs, _ ->
        mapOf("id" to rs.getString("id"), "name" to rs.getString("name"), "shortName" to rs.getString("short_name"), "accent" to rs.getString("accent"))
    })

    @GetMapping("/categories")
    fun categories(@RequestParam(required = false) gameId: String?): List<Map<String, Any?>> {
        val sql = if (gameId.isNullOrBlank()) "select distinct category from products where status='ACTIVE' order by category"
        else "select distinct category from products where status='ACTIVE' and game_id=? order by category"
        return if (gameId.isNullOrBlank()) jdbc.query(sql, { rs, _ -> mapOf("name" to rs.getString("category")) })
        else jdbc.query(sql, { rs, _ -> mapOf("name" to rs.getString("category")) }, gameId)
    }

    @GetMapping("/products")
    fun products(
        @RequestParam(required = false) gameId: String?,
        @RequestParam(required = false) category: String?,
        @RequestParam(required = false) type: String?,
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false, defaultValue = "recommend") sort: String,
    ): List<Map<String, Any?>> {
        val where = StringBuilder("p.status='ACTIVE' and p.review_status='APPROVED'")
        val args = mutableListOf<Any?>()
        if (!gameId.isNullOrBlank()) { where.append(" and p.game_id=?"); args += gameId }
        if (!category.isNullOrBlank()) { where.append(" and p.category=?"); args += category }
        if (!type.isNullOrBlank()) { where.append(" and p.type=?"); args += type }
        if (!q.isNullOrBlank()) { where.append(" and (p.title ilike ? or p.subtitle ilike ? or p.tags ilike ?)"); val like = "%${q.trim().take(30)}%"; args += like; args += like; args += like }
        val orderBy = when (sort) {
            "sales" -> "p.sales_count desc,p.sort_weight desc"
            "price_asc" -> "p.price_cents asc,p.sort_weight desc"
            "price_desc" -> "p.price_cents desc,p.sort_weight desc"
            "new" -> "p.created_at desc"
            else -> "p.sort_weight desc,p.sales_count desc,p.created_at desc"
        }
        val sql = "select p.id from products p where $where order by $orderBy limit 60"
        val ids = jdbc.query(sql, { rs, _ -> UUID.fromString(rs.getString("id")) }, *args.toTypedArray())
        val userId = auth.currentOrNull()?.userId
        return ids.mapNotNull { views.productView(it, userId) }
    }

    @GetMapping("/products/{id}")
    fun product(@PathVariable id: String): Map<String, Any?> {
        val pid = try { UUID.fromString(id) } catch (_: Exception) { notFound("商品不存在") }
        val product = views.productView(pid, auth.currentOrNull()?.userId) ?: notFound("商品不存在或已下架")
        return product + mapOf("reviews" to views.productReviews(pid))
    }

    @GetMapping("/announcements")
    fun announcements(): List<Map<String, Any?>> = jdbc.query(
        "select * from announcements where status='PUBLISHED' order by pinned desc,published_at desc limit 50",
        { rs, _ -> announcementView(rs) },
    )

    @GetMapping("/announcements/{id}")
    fun announcement(@PathVariable id: String): Map<String, Any?> {
        val aid = try { UUID.fromString(id) } catch (_: Exception) { notFound("公告不存在") }
        return jdbc.query("select * from announcements where id=? and status='PUBLISHED'", { rs, _ -> announcementView(rs) }, aid).firstOrNull() ?: notFound("公告不存在")
    }

    @GetMapping("/coupons")
    fun coupons(): List<Map<String, Any?>> = jdbc.query(
        "select id,title,description,amount_cents,min_spend_cents,expires_at from coupons where active=true and (expires_at is null or expires_at>now()) order by amount_cents desc",
        { rs, _ ->
            mapOf("id" to rs.getString("id"), "title" to rs.getString("title"), "description" to rs.getString("description"),
                "amountCents" to rs.getInt("amount_cents"), "minSpendCents" to rs.getInt("min_spend_cents"), "expiresAt" to rs.ts("expires_at"))
        },
    )
}
