package com.xxesports.service

import com.xxesports.common.newId
import com.xxesports.config.AppProperties
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class SeedService(
    private val named: NamedParameterJdbcTemplate,
    private val props: AppProperties,
) {
    private val log = LoggerFactory.getLogger(SeedService::class.java)

    private fun id(key: String): UUID = UUID.nameUUIDFromBytes("xx-esports:$key".toByteArray())

    @EventListener(ApplicationReadyEvent::class)
    fun seed() {
        seedCompanyAndGames()
        seedProducts()
        seedAnnouncementsAndCoupons()
        if (props.seedDemo) seedDemoUsers()
        log.info("Seed check complete. Company={}, demoUsers={}", props.companyId, props.seedDemo)
    }

    private fun seedCompanyAndGames() {
        named.update(
            """
            insert into company_profile(id,name,tagline,description,hours,service_phone)
            values(:id,'XX电竞','把每一局，打成值得回味的主场','XX电竞是一支专注三角洲行动、无畏契约等项目的自营陪玩与护航团队。实名陪玩师、过程留证、客服全程跟进，让每一次下单都有据可查。','每天 10:00 – 次日 02:00','客服请通过站内消息联系')
            on conflict (id) do nothing
            """.trimIndent(),
            MapSqlParameterSource("id", props.companyId),
        )
        val games = listOf(
            listOf("delta", "三角洲行动", "三角洲", "#D8FF6A", 1),
            listOf("valorant", "无畏契约", "瓦", "#FF6B5E", 2),
            listOf("honor", "王者荣耀", "王者", "#F4C45A", 3),
            listOf("peace", "和平精英", "和平", "#57C7FF", 4),
            listOf("naraka", "永劫无间", "永劫", "#B58CFF", 5),
            listOf("lol", "英雄联盟", "LOL", "#5AC8FA", 6),
        )
        games.forEach { g ->
            named.update(
                "insert into games(id,name,short_name,accent,sort_order) values(:id,:name,:short,:accent,:sort) on conflict (id) do nothing",
                MapSqlParameterSource().addValue("id", g[0]).addValue("name", g[1]).addValue("short", g[2])
                    .addValue("accent", g[3]).addValue("sort", g[4]),
            )
        }
    }

    private fun seedProducts() {
        data class SeedProduct(
            val key: String, val game: String, val category: String, val type: String, val title: String,
            val subtitle: String, val description: String, val price: Int, val original: Int, val duration: Int,
            val tags: String, val target: Long?, val hours: Int?, val criteria: String?, val compensation: String?,
            val weight: Int, val skuName: String, val secondSkuName: String? = null, val secondSkuPrice: Int? = null,
        )
        val seeds = listOf(
            SeedProduct(
                "p1", "delta", "护航", "TARGET_DELIVERY", "99元保1800万哈弗币",
                "24 小时保底交付 · 进度可查 · 未达按规则补偿",
                "专为想稳一点推进度的干员准备。下单后由客服确认账号与区服，安排熟悉撤离路线的护航陪玩师全程跟进。交付进度在订单内上传截图凭证，完成后由你确认验收。",
                9900, 12900, 1440, "保底交付,过程留证,未达补偿", 18000000, 24,
                "以订单开始与结束的仓库截图对比为准，累计新增哈弗币达到 18,000,000 即视为达成；截图须包含角色信息、时间与仓库数量。",
                "未达到保底数量的，按差额比例补足或退还相应款项；因账号封禁、异地登录等非服务原因导致无法继续的，双方协商处理。",
                100, "24小时保底 · 1800万",
            ),
            SeedProduct(
                "p2", "valorant", "陪玩", "COMPANION", "萝莉陪",
                "60 分钟语音陪玩 · 成年实名 · 仅线上",
                "想找个人一起打游戏、聊聊阵容和节奏？由通过成年实名审核的陪玩师提供线上语音陪玩或组队陪伴。下单后可备注想玩的模式与时间段，客服会协助匹配。",
                3900, 5200, 60, "语音陪玩,成年实名,仅线上", null, null, null, null, 95,
                "60分钟语音陪玩", "3局组队陪玩", 9900,
            ),
            SeedProduct(
                "p3", "delta", "护航", "ESCORT_RUN", "三角洲 · 绝密护航三局",
                "熟悉地图的老队员带队，三局连续护航",
                "适合刚接触绝密行动、想熟悉资源点与撤离路线的小伙伴。下单后预约时段，由陪玩师带队完成三局护航，过程中可语音沟通路线与装备。",
                12900, 16800, 180, "绝密行动,三局护航,可语音", null, null, null, null, 90, "三局护航",
            ),
            SeedProduct(
                "p4", "valorant", "陪练", "ESCORT_RUN", "无畏契约 · 上分双排两小时",
                "位置互补的双排陪练，两小时起约",
                "按当前段位与常用英雄匹配陪练，双排上分的同时复盘关键回合。客服会在开局前确认区服、段位和可开始时间。",
                6800, 8800, 120, "双排上分,位置互补,可复盘", null, null, null, null, 85, "双排两小时",
            ),
            SeedProduct(
                "p5", "honor", "陪练", "ESCORT_RUN", "王者荣耀 · 星耀冲分陪练",
                "90 分钟陪练，节奏与意识一起练",
                "适合星耀到王者段位的召唤师。陪玩师会按你的分路和熟练英雄给出对线、支援和团战思路，不承诺必胜，只认真打好每一局。",
                4800, 6000, 90, "星耀段位,节奏教学,不承诺胜负", null, null, null, null, 80, "90分钟陪练",
            ),
            SeedProduct(
                "p6", "peace", "陪玩", "COMPANION", "和平精英 · 四排护航一小时",
                "四人小队语音组队，轻松吃鸡不压力",
                "下班后想轻松打两把？四排小队语音陪玩，可刚枪可运营，按你喜欢的节奏来。仅提供线上组队服务。",
                3600, 4800, 60, "四排组队,语音陪玩,轻松局", null, null, null, null, 75, "四排一小时",
            ),
        )
        seeds.forEach { p ->
            val pid = id(p.key)
            named.update(
                """
                insert into products(id,game_id,category,type,title,subtitle,description,price_cents,original_price_cents,
                    duration_minutes,stock,unlimited_stock,tags,target_amount,delivery_hours,completion_criteria,compensation_rule,
                    status,review_status,sort_weight,rating,rating_count)
                values(:id,:game,:category,:type,:title,:subtitle,:description,:price,:original,:duration,30,true,:tags,:target,:hours,:criteria,:compensation,
                    'ACTIVE','APPROVED',:weight,4.90,12)
                on conflict (id) do nothing
                """.trimIndent(),
                MapSqlParameterSource().addValue("id", pid).addValue("game", p.game).addValue("category", p.category)
                    .addValue("type", p.type).addValue("title", p.title).addValue("subtitle", p.subtitle)
                    .addValue("description", p.description).addValue("price", p.price).addValue("original", p.original)
                    .addValue("duration", p.duration).addValue("tags", p.tags).addValue("target", p.target)
                    .addValue("hours", p.hours).addValue("criteria", p.criteria).addValue("compensation", p.compensation)
                    .addValue("weight", p.weight),
            )
            val sku1 = id("${p.key}-sku1")
            named.update(
                """
                insert into product_skus(id,product_id,name,price_cents,original_price_cents,stock,unlimited_stock,duration_minutes,sort_order)
                values(:id,:pid,:name,:price,:original,30,true,:duration,0) on conflict (id) do nothing
                """.trimIndent(),
                MapSqlParameterSource().addValue("id", sku1).addValue("pid", pid).addValue("name", p.skuName)
                    .addValue("price", p.price).addValue("original", p.original).addValue("duration", p.duration),
            )
            if (p.secondSkuName != null && p.secondSkuPrice != null) {
                named.update(
                    """
                    insert into product_skus(id,product_id,name,price_cents,original_price_cents,stock,unlimited_stock,duration_minutes,sort_order)
                    values(:id,:pid,:name,:price,NULL,30,true,180,1) on conflict (id) do nothing
                    """.trimIndent(),
                    MapSqlParameterSource().addValue("id", id("${p.key}-sku2")).addValue("pid", pid)
                        .addValue("name", p.secondSkuName).addValue("price", p.secondSkuPrice),
                )
            }
        }
    }

    private fun seedAnnouncementsAndCoupons() {
        val announcements = listOf(
            "新客首单保障计划" to "第一次来 XX电竞？从下单到验收，客服全程在线。所有陪玩师均完成成年实名审核，订单履约证据保留在订单时间线中，验收前可以随时查看。",
            "三角洲护航预约提醒" to "周末晚间为高峰期，建议提前 2–4 小时下单预约。保底类订单请在下单备注中填写游戏 ID 与区服，方便护航陪玩师提前确认路线。",
            "关于服务时间的说明" to "客服在线时间为每天 10:00 至次日 02:00。非在线时间可以正常下单与支付，客服上线后会第一时间处理派单。",
        )
        announcements.forEachIndexed { index, (title, body) ->
            named.update(
                "insert into announcements(id,title,body,pinned,status,published_at) values(:id,:title,:body,:pinned,'PUBLISHED',now() - (:minutes || ' minutes')::interval) on conflict (id) do nothing",
                MapSqlParameterSource().addValue("id", id("announce-${index + 1}")).addValue("title", title).addValue("body", body)
                    .addValue("pinned", index == 0).addValue("minutes", index * 45),
            )
        }
        val coupons = listOf(
            listOf("新客立减 10 元", "首单满 50 元可用，不与其它优惠叠加", 1000, 5000),
            listOf("陪玩满 100 减 15", "陪玩类服务可用，单笔订单限用一张", 1500, 10000),
        )
        coupons.forEachIndexed { index, c ->
            named.update(
                "insert into coupons(id,title,description,amount_cents,min_spend_cents,expires_at,active) values(:id,:title,:desc,:amount,:min,now() + interval '30 days',true) on conflict (id) do nothing",
                MapSqlParameterSource().addValue("id", id("coupon-${index + 1}")).addValue("title", c[0]).addValue("desc", c[1])
                    .addValue("amount", c[2]).addValue("min", c[3]),
            )
        }
    }

    private fun seedDemoUsers() {
        data class DemoUser(val email: String, val nickname: String, val role: String?, val displayName: String = "", val tags: String = "", val online: Boolean = false, val walletCents: Long = 0)
        val demos = listOf(
            DemoUser("owner@qq.com", "沈老板", "OWNER", "沈老板", "", true),
            DemoUser("manager@qq.com", "阿澈店长", "MANAGER", "阿澈店长", "", true),
            DemoUser("service@qq.com", "小满客服", "DISPATCHER", "小满客服", "", true),
            DemoUser("finance@qq.com", "林财务", "FINANCE", "林财务", "", false),
            DemoUser("player1@qq.com", "北栀", "PLAYER", "北栀", "三角洲行动·护航,无畏契约·决斗", true),
            DemoUser("player2@qq.com", "阿凌", "PLAYER", "阿凌", "无畏契约·控场,和平精英,王者荣耀", true),
            DemoUser("demo@qq.com", "晚风", null, "", "", false, 500000),
        )
        demos.forEach { d ->
            val existing = named.query(
                "select id from users where email=:email",
                MapSqlParameterSource("email", d.email),
            ) { rs, _ -> UUID.fromString(rs.getString("id")) }.firstOrNull()
            val uid = existing ?: newId()
            if (existing == null) {
                named.update(
                    "insert into users(id,email,nickname,age_confirmed,created_at,updated_at) values(:id,:email,:nickname,true,now(),now())",
                    MapSqlParameterSource().addValue("id", uid).addValue("email", d.email).addValue("nickname", d.nickname),
                )
                named.update(
                    "insert into wallet_accounts(user_id,available_cents,pending_cents) values(:id,:cents,0)",
                    MapSqlParameterSource().addValue("id", uid).addValue("cents", d.walletCents),
                )
            }
            if (d.role != null) {
                val hasStaff = named.query(
                    "select 1 from staff_members where user_id=:id",
                    MapSqlParameterSource("id", uid),
                ) { _, _ -> true }.isNotEmpty()
                if (!hasStaff) {
                    named.update(
                        "insert into staff_members(user_id,role,display_name,online,tags,rating,completed_count) values(:id,:role,:name,:online,:tags,:rating,:done)",
                        MapSqlParameterSource().addValue("id", uid).addValue("role", d.role).addValue("name", d.displayName)
                            .addValue("online", d.online).addValue("tags", d.tags)
                            .addValue("rating", if (d.role == "PLAYER") 4.9 else 5.0)
                            .addValue("done", if (d.role == "PLAYER") 36 else 0),
                    )
                }
            }
        }
    }
}
