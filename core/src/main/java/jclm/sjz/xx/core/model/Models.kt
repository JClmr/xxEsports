package jclm.sjz.xx.core.model

import org.json.JSONArray
import org.json.JSONObject

fun JSONObject.optNullableString(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

fun JSONArray.strings(): List<String> = (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }

fun JSONObject.obj(key: String): JSONObject = optJSONObject(key) ?: JSONObject()

fun JSONObject.objects(key: String): List<JSONObject> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
}

fun JSONObject.strings(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optString(it).takeIf { s -> s.isNotBlank() } }
}

data class UserInfo(
    val id: String, val email: String, val nickname: String, val emailMasked: String = "",
    val ageConfirmed: Boolean = false, val staffRole: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = UserInfo(
            o.optString("id"), o.optString("email"), o.optString("nickname").ifBlank { "玩家" },
            o.optNullableString("emailMasked") ?: maskEmail(o.optString("email")),
            o.optBoolean("ageConfirmed"), o.optNullableString("staffRole"),
        )

        private fun maskEmail(email: String): String {
            val name = email.substringBefore("@")
            val domain = email.substringAfter("@", "")
            return if (name.length <= 2) "***@$domain" else "${name.take(2)}***@$domain"
        }
    }
}

data class AuthConfig(
    val companyName: String = "XX电竞", val tagline: String = "",
    val devOtpEnabled: Boolean = false, val devOtpHint: String? = null, val allowMockPay: Boolean = false,
) {
    companion object {
        fun parse(o: JSONObject) = AuthConfig(
            o.optString("companyName", "XX电竞"), o.optString("tagline"),
            o.optBoolean("devOtpEnabled"), o.optNullableString("devOtpHint"), o.optBoolean("allowMockPay"),
        )
    }
}

data class SessionInfo(
    val accessToken: String, val refreshToken: String, val user: UserInfo, val staffRole: String?,
)

data class StaffInfo(
    val role: String, val displayName: String, val bio: String = "", val tags: List<String> = emptyList(),
    val online: Boolean = false, val rating: Double = 5.0, val completedCount: Int = 0,
) {
    companion object {
        fun parse(o: JSONObject) = StaffInfo(
            o.optString("role"), o.optString("displayName"), o.optString("bio"), o.strings("tags"),
            o.optBoolean("online"), o.optDouble("rating", 5.0), o.optInt("completedCount"),
        )
    }
}

data class WalletInfo(val availableCents: Long = 0, val pendingCents: Long = 0, val mockRechargeEnabled: Boolean = false) {
    companion object {
        fun parse(o: JSONObject) = WalletInfo(o.optLong("availableCents"), o.optLong("pendingCents"), o.optBoolean("mockRechargeEnabled"))
    }
}

data class PrivacyInfo(val personalized: Boolean = true, val marketing: Boolean = false) {
    companion object { fun parse(o: JSONObject) = PrivacyInfo(o.optBoolean("personalized"), o.optBoolean("marketing")) }
}

data class MeInfo(val user: UserInfo, val staff: StaffInfo?, val wallet: WalletInfo, val privacy: PrivacyInfo) {
    companion object {
        fun parse(o: JSONObject) = MeInfo(
            UserInfo.parse(o.obj("user")), o.optJSONObject("staff")?.let(StaffInfo::parse),
            WalletInfo.parse(o.obj("wallet")), PrivacyInfo.parse(o.obj("privacy")),
        )
    }
}

data class CompanyInfo(
    val name: String, val tagline: String = "", val description: String = "", val logoUrl: String? = null,
    val hours: String = "", val servicePhone: String = "",
) {
    companion object {
        fun parse(o: JSONObject) = CompanyInfo(
            o.optString("name", "XX电竞"), o.optString("tagline"), o.optString("description"),
            o.optNullableString("logoUrl"), o.optString("hours"), o.optString("servicePhone"),
        )
    }
}

data class GameInfo(val id: String, val name: String, val shortName: String = "", val accent: String = "#FF5B35") {
    companion object {
        fun parse(o: JSONObject) = GameInfo(o.optString("id"), o.optString("name"), o.optString("shortName"), o.optString("accent", "#FF5B35"))
    }
}

data class Announcement(
    val id: String, val title: String, val body: String, val pinned: Boolean = false, val status: String = "PUBLISHED",
    val publishedAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = Announcement(
            o.optString("id"), o.optString("title"), o.optString("body"), o.optBoolean("pinned"),
            o.optString("status", "PUBLISHED"), o.optNullableString("publishedAt"),
        )
    }
}

data class CouponInfo(
    val id: String, val title: String, val description: String = "", val amountCents: Int = 0,
    val minSpendCents: Int = 0, val expiresAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = CouponInfo(
            o.optString("id"), o.optString("title"), o.optString("description"), o.optInt("amountCents"),
            o.optInt("minSpendCents"), o.optNullableString("expiresAt"),
        )
    }
}

data class Sku(
    val id: String, val name: String, val priceCents: Int, val originalPriceCents: Int? = null,
    val stock: Int = 0, val unlimitedStock: Boolean = true, val durationMinutes: Int? = null,
) {
    companion object {
        fun parse(o: JSONObject) = Sku(
            o.optString("id"), o.optString("name"), o.optInt("priceCents"),
            if (o.isNull("originalPriceCents")) null else o.optInt("originalPriceCents"),
            o.optInt("stock"), o.optBoolean("unlimitedStock", true),
            if (o.isNull("durationMinutes")) null else o.optInt("durationMinutes"),
        )
    }
}

data class ReviewInfo(
    val id: String, val rating: Int, val content: String, val anonymous: Boolean = false,
    val nickname: String = "玩家", val avatarUrl: String? = null, val createdAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = ReviewInfo(
            o.optString("id"), o.optInt("rating", 5), o.optString("content"), o.optBoolean("anonymous"),
            o.optString("nickname", "玩家"), o.optNullableString("avatarUrl"), o.optNullableString("createdAt"),
        )
    }
}

data class Product(
    val id: String, val gameId: String, val gameName: String, val category: String, val type: String,
    val title: String, val subtitle: String = "", val description: String = "", val coverUrl: String? = null,
    val priceCents: Int = 0, val originalPriceCents: Int? = null, val durationMinutes: Int? = null,
    val stock: Int = 0, val unlimitedStock: Boolean = true, val tags: List<String> = emptyList(),
    val targetAmount: Long? = null, val deliveryHours: Int? = null, val completionCriteria: String? = null,
    val compensationRule: String? = null, val status: String = "ACTIVE", val reviewStatus: String = "APPROVED",
    val salesCount: Int = 0, val rating: Double = 5.0, val ratingCount: Int = 0, val favorite: Boolean = false,
    val skus: List<Sku> = emptyList(), val reviews: List<ReviewInfo> = emptyList(),
) {
    val minPriceCents: Int get() = skus.minOfOrNull { it.priceCents } ?: priceCents
    val typeLabel: String get() = when (type) {
        "TARGET_DELIVERY" -> "保底交付"; "COMPANION" -> "陪玩"; "ESCORT_RUN" -> "护航陪练"; else -> "定制服务"
    }

    companion object {
        fun parse(o: JSONObject) = Product(
            o.optString("id"), o.optString("gameId"), o.optString("gameName"), o.optString("category"),
            o.optString("type", "COMPANION"), o.optString("title"), o.optString("subtitle"), o.optString("description"),
            o.optNullableString("coverUrl"), o.optInt("priceCents"),
            if (o.isNull("originalPriceCents")) null else o.optInt("originalPriceCents"),
            if (o.isNull("durationMinutes")) null else o.optInt("durationMinutes"),
            o.optInt("stock"), o.optBoolean("unlimitedStock", true), o.strings("tags"),
            if (o.isNull("targetAmount")) null else o.optLong("targetAmount"),
            if (o.isNull("deliveryHours")) null else o.optInt("deliveryHours"),
            o.optNullableString("completionCriteria"), o.optNullableString("compensationRule"),
            o.optString("status", "ACTIVE"), o.optString("reviewStatus", "APPROVED"), o.optInt("salesCount"),
            o.optDouble("rating", 5.0), o.optInt("ratingCount"), o.optBoolean("favorite"),
            o.objects("skus").map(Sku::parse), o.objects("reviews").map(ReviewInfo::parse),
        )
    }
}

data class HomeData(
    val company: CompanyInfo, val announcements: List<Announcement>, val games: List<GameInfo>,
    val categories: List<String>, val featured: List<Product>, val coupons: List<CouponInfo>,
    val activeProducts: Int = 0, val onlinePlayers: Int = 0, val completedOrders: Int = 0,
) {
    companion object {
        fun parse(o: JSONObject): HomeData {
            val stats = o.obj("stats")
            return HomeData(
                CompanyInfo.parse(o.obj("company")), o.objects("announcements").map(Announcement::parse),
                o.objects("games").map(GameInfo::parse), o.strings("categories"),
                o.objects("featured").map(Product::parse), o.objects("coupons").map(CouponInfo::parse),
                stats.optInt("activeProducts"), stats.optInt("onlinePlayers"), stats.optInt("completedOrders"),
            )
        }
    }
}

data class OrderLog(
    val id: String, val status: String, val title: String, val detail: String, val actorRole: String, val createdAt: String?,
) {
    companion object {
        fun parse(o: JSONObject) = OrderLog(
            o.optString("id"), o.optString("status"), o.optString("title"), o.optString("detail"),
            o.optString("actorRole"), o.optNullableString("createdAt"),
        )
    }
}

data class EvidenceItem(
    val id: String, val fileId: String? = null, val url: String? = null, val kind: String = "COMPLETION",
    val note: String = "", val createdAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = EvidenceItem(
            o.optString("id"), o.optNullableString("fileId"), o.optNullableString("url"),
            o.optString("kind", "COMPLETION"), o.optString("note"), o.optNullableString("createdAt"),
        )
    }
}

data class OrderInfo(
    val id: String, val orderNo: String, val productId: String? = null, val status: String, val statusLabel: String, val statusHint: String,
    val title: String, val skuName: String, val coverUrl: String? = null, val unitPriceCents: Int = 0,
    val quantity: Int = 1, val totalCents: Int = 0, val discountCents: Int = 0, val payableCents: Int = 0,
    val payMethod: String? = null, val gameAccount: String = "", val serverName: String = "", val note: String = "",
    val scheduledAt: String? = null, val playerUserId: String? = null, val playerNickname: String? = null,
    val assigneeName: String? = null, val proofNote: String? = null, val rejectReason: String? = null,
    val refundReason: String? = null, val disputeReason: String? = null, val playerShareCents: Int = 0,
    val createdAt: String? = null, val paidAt: String? = null, val startedAt: String? = null,
    val submittedAt: String? = null, val completedAt: String? = null, val expiresAt: String? = null,
    val customer: UserInfo? = null, val logs: List<OrderLog> = emptyList(), val evidence: List<EvidenceItem> = emptyList(),
    val review: ReviewInfo? = null, val canReview: Boolean = false,
) {
    val isActive: Boolean get() = status in listOf("PENDING_PAYMENT", "PAID_WAITING_DISPATCH", "WAITING_PLAYER_ACCEPT", "WAITING_SERVICE", "IN_SERVICE", "PENDING_ACCEPTANCE", "DISPUTED")
    val coverSeed: String get() = if (title.contains("哈弗")) "delta" else if (title.contains("萝莉") || title.contains("无畏")) "valorant" else "lumen"

    companion object {
        fun parse(o: JSONObject): OrderInfo {
            val customerObj = o.optJSONObject("customer")
            return OrderInfo(
                o.optString("id"), o.optString("orderNo"), o.optNullableString("productId"), o.optString("status"), o.optString("statusLabel"),
                o.optString("statusHint"), o.optString("title"), o.optString("skuName"), o.optNullableString("coverUrl"),
                o.optInt("unitPriceCents"), o.optInt("quantity", 1), o.optInt("totalCents"), o.optInt("discountCents"),
                o.optInt("payableCents"), o.optNullableString("payMethod"), o.optString("gameAccount"),
                o.optString("serverName"), o.optString("note"), o.optNullableString("scheduledAt"),
                o.optNullableString("playerUserId"), o.optNullableString("playerNickname"), o.optNullableString("assigneeName"),
                o.optNullableString("proofNote"), o.optNullableString("rejectReason"), o.optNullableString("refundReason"),
                o.optNullableString("disputeReason"), o.optInt("playerShareCents"), o.optNullableString("createdAt"),
                o.optNullableString("paidAt"), o.optNullableString("startedAt"), o.optNullableString("submittedAt"),
                o.optNullableString("completedAt"), o.optNullableString("expiresAt"),
                customerObj?.let {
                    UserInfo(
                        it.optString("id"), it.optString("email"), it.optString("nickname", "客户"),
                        it.optNullableString("emailMasked") ?: "", true, null,
                    )
                },
                o.objects("logs").map(OrderLog::parse), o.objects("evidence").map(EvidenceItem::parse),
                o.optJSONObject("review")?.let { ReviewInfo.parse(it) }, o.optBoolean("canReview"),
            )
        }
    }
}

data class ChatMessage(
    val id: String, val senderUserId: String, val senderRole: String, val senderNickname: String,
    val senderAvatarUrl: String? = null, val content: String, val fileId: String? = null, val fileUrl: String? = null,
    val createdAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = ChatMessage(
            o.optString("id"), o.optString("senderUserId"), o.optString("senderRole"), o.optString("senderNickname", "用户"),
            o.optNullableString("senderAvatarUrl"), o.optString("content"), o.optNullableString("fileId"),
            o.optNullableString("fileUrl"), o.optNullableString("createdAt"),
        )
    }
}

data class ConversationInfo(
    val orderId: String, val orderNo: String, val title: String, val status: String, val statusLabel: String,
    val customerName: String, val lastMessage: String, val lastMessageAt: String?, val unreadCount: Int, val order: OrderInfo,
) {
    companion object {
        fun parse(o: JSONObject): ConversationInfo {
            val order = OrderInfo.parse(o)
            val last = o.optJSONObject("lastMessage")
            return ConversationInfo(
                o.optString("orderId"), o.optString("orderNo"), o.optString("title"), o.optString("status"),
                o.optString("statusLabel"), order.customer?.nickname ?: "客户", last?.optString("content") ?: "还没有消息",
                last?.optNullableString("createdAt"), o.optInt("unreadCount"), order,
            )
        }
    }
}

data class AppNotification(
    val id: String, val title: String, val body: String, val type: String, val orderId: String? = null,
    val read: Boolean = false, val createdAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = AppNotification(
            o.optString("id"), o.optString("title"), o.optString("body"), o.optString("type", "ORDER"),
            o.optNullableString("orderId"), o.optBoolean("read"), o.optNullableString("createdAt"),
        )
    }
}

data class LedgerEntry(
    val id: Long, val orderId: String? = null, val type: String, val amountCents: Long,
    val balanceAfterCents: Long = 0, val memo: String = "", val createdAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = LedgerEntry(
            o.optLong("id"), o.optNullableString("orderId"), o.optString("type"), o.optLong("amountCents"),
            o.optLong("balanceAfterCents"), o.optString("memo"), o.optNullableString("createdAt"),
        )
    }
}

data class WithdrawalInfo(
    val id: String, val userId: String? = null, val nickname: String? = null, val amountCents: Long,
    val accountLabel: String = "", val status: String, val createdAt: String? = null, val processedAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = WithdrawalInfo(
            o.optString("id"), o.optNullableString("userId"), o.optNullableString("nickname"), o.optLong("amountCents"),
            o.optString("accountLabel", "默认结算账户"), o.optString("status"), o.optNullableString("createdAt"),
            o.optNullableString("processedAt"),
        )
    }
}

data class EarningsData(
    val wallet: WalletInfo, val ledger: List<LedgerEntry>, val withdrawals: List<WithdrawalInfo>,
) {
    companion object {
        fun parse(o: JSONObject) = EarningsData(
            WalletInfo.parse(o.obj("wallet")), o.objects("ledger").map(LedgerEntry::parse),
            o.objects("withdrawals").map(WithdrawalInfo::parse),
        )
    }
}

data class TrendPoint(val label: String, val date: String, val gmvCents: Long, val orders: Int) {
    companion object {
        fun parse(o: JSONObject) = TrendPoint(o.optString("label"), o.optString("date"), o.optLong("gmvCents"), o.optInt("orders"))
    }
}

data class DashboardMetrics(
    val todayGmvCents: Long = 0, val todayOrders: Int = 0, val pendingDispatch: Int = 0,
    val pendingAcceptance: Int = 0, val inService: Int = 0, val completedToday: Int = 0, val customers: Int = 0,
) {
    companion object {
        fun parse(o: JSONObject) = DashboardMetrics(
            o.optLong("todayGmvCents"), o.optInt("todayOrders"), o.optInt("pendingDispatch"), o.optInt("pendingAcceptance"),
            o.optInt("inService"), o.optInt("completedToday"), o.optInt("customers"),
        )
    }
}

data class DashboardData(
    val role: String, val staffName: String, val metrics: DashboardMetrics, val trend: List<TrendPoint>,
    val recentOrders: List<OrderInfo>,
) {
    companion object {
        fun parse(o: JSONObject) = DashboardData(
            o.optString("role"), o.optString("staffName"), DashboardMetrics.parse(o.obj("metrics")),
            o.objects("trend").map(TrendPoint::parse), o.objects("recentOrders").map(OrderInfo::parse),
        )
    }
}

data class StaffPlayer(
    val userId: String, val displayName: String, val nickname: String = "", val bio: String = "",
    val tags: List<String> = emptyList(), val online: Boolean = false, val rating: Double = 5.0,
    val completedCount: Int = 0, val avatarUrl: String? = null, val availableCents: Long = 0, val pendingCents: Long = 0,
) {
    companion object {
        fun parse(o: JSONObject) = StaffPlayer(
            o.optString("userId"), o.optString("displayName"), o.optString("nickname"), o.optString("bio"),
            o.strings("tags"), o.optBoolean("online"), o.optDouble("rating", 5.0), o.optInt("completedCount"),
            o.optNullableString("avatarUrl"), o.optLong("availableCents"), o.optLong("pendingCents"),
        )
    }
}

data class InviteInfo(val code: String, val role: String, val expiresAt: String? = null, val usedAt: String? = null, val usedByName: String? = null) {
    companion object {
        fun parse(o: JSONObject) = InviteInfo(
            o.optString("code"), o.optString("role"), o.optNullableString("expiresAt"),
            o.optNullableString("usedAt"), o.optNullableString("usedByName"),
        )
    }
}

data class FinanceSummary(
    val revenueCents: Long = 0, val withdrawnCents: Long = 0, val pendingPlayerCents: Long = 0,
    val completedOrders: Int = 0, val pendingWithdrawals: Int = 0,
) {
    companion object {
        fun parse(o: JSONObject) = FinanceSummary(
            o.optLong("revenueCents"), o.optLong("withdrawnCents"), o.optLong("pendingPlayerCents"),
            o.optInt("completedOrders"), o.optInt("pendingWithdrawals"),
        )
    }
}

data class FinanceOrderEntry(
    val orderId: String, val orderNo: String, val title: String, val amountCents: Long,
    val playerShareCents: Long, val createdAt: String? = null,
) {
    companion object {
        fun parse(o: JSONObject) = FinanceOrderEntry(
            o.optString("orderId"), o.optString("orderNo"), o.optString("title"), o.optLong("amountCents"),
            o.optLong("playerShareCents"), o.optNullableString("createdAt"),
        )
    }
}

data class FinanceOverview(
    val role: String, val summary: FinanceSummary, val orderLedger: List<FinanceOrderEntry>, val withdrawals: List<WithdrawalInfo>,
) {
    companion object {
        fun parse(o: JSONObject) = FinanceOverview(
            o.optString("role"), FinanceSummary.parse(o.obj("summary")), o.objects("orderLedger").map(FinanceOrderEntry::parse),
            o.objects("withdrawals").map(WithdrawalInfo::parse),
        )
    }
}

data class UploadedFile(val id: String, val kind: String, val url: String?)
