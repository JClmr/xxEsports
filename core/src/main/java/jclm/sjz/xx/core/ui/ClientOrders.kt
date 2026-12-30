package jclm.sjz.xx.core.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import jclm.sjz.xx.core.model.AppNotification
import jclm.sjz.xx.core.model.ChatMessage
import jclm.sjz.xx.core.model.ConversationInfo
import jclm.sjz.xx.core.model.OrderInfo
import jclm.sjz.xx.core.model.Product
import jclm.sjz.xx.core.model.WalletInfo
import jclm.sjz.xx.core.model.objects
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun CheckoutScreen(controller: ClientController, productId: String, skuId: String) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var product by remember { mutableStateOf<Product?>(null) }
    var wallet by remember { mutableStateOf(WalletInfo()) }
    var gameAccount by remember { mutableStateOf("") }
    var serverName by remember { mutableStateOf("") }
    var preferredTime by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var useMock by remember { mutableStateOf(controller.config.allowMockPay) }
    var agreed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(productId, reload) {
        try {
            product = Product.parse(controller.api.get("/api/v1/products/$productId"))
            wallet = WalletInfo.parse(controller.api.get("/api/v1/wallet"))
            error = null
        } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    val pr = product
    val sku = pr?.skus?.firstOrNull { it.id == skuId } ?: pr?.skus?.firstOrNull()
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("确认订单", onBack = { controller.back() }, subtitle = "XX电竞 · 担保交易")
        when {
            loading -> LoadingBox()
            error != null || pr == null || sku == null -> ErrorBox(error ?: "商品信息不存在") { reload++ }
            else -> {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 18.dp)) {
                    XxCard(Modifier.padding(top = 4.dp), padding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtCover(pr.gameId, pr.gameName, Modifier.size(78.dp), pr.coverUrl, radius = 16.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(pr.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(sku.name, color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                                    PriceTag(sku.priceCents.toLong(), large = false)
                                    Spacer(Modifier.weight(1f))
                                    Text("× 1", color = p.muted, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    SectionHeader("填写服务信息", "信息只用于本次订单履约", modifier = Modifier.padding(top = 18.dp, bottom = 9.dp))
                    XxCard(padding = 14.dp) {
                        XxTextField(value = gameAccount, onValueChange = { gameAccount = it }, label = "游戏 ID / 角色名（选填）", placeholder = "方便陪玩师提前确认账号")
                        Spacer(Modifier.height(10.dp))
                        XxTextField(value = serverName, onValueChange = { serverName = it }, label = "区服 / 模式（选填）", placeholder = "例如：国服 · 绝密行动")
                        Spacer(Modifier.height(10.dp))
                        XxTextField(value = preferredTime, onValueChange = { preferredTime = it }, label = "期望开始时间（选填）", placeholder = "例如：今晚 20:30 或 明天下午")
                        Spacer(Modifier.height(10.dp))
                        XxTextField(value = note, onValueChange = { note = it }, label = "订单备注（选填）", placeholder = "想玩的地图、位置、节奏，或其它约定", singleLine = false, minLines = 2)
                    }
                    SectionHeader("支付方式", if (useMock) "演示环境：模拟支付不产生真实扣款" else "钱包余额支付", modifier = Modifier.padding(top = 18.dp, bottom = 9.dp))
                    XxCard(padding = 14.dp) {
                        if (controller.config.allowMockPay) {
                            PaymentOption(
                                title = "模拟支付", subtitle = "局域网试运行专用 · 立即到账为演示效果",
                                selected = useMock, onClick = { useMock = true },
                            )
                            if (!useMock) Spacer(Modifier.height(8.dp))
                        }
                        PaymentOption(
                            title = "钱包余额", subtitle = "当前可用 ${money(wallet.availableCents)}",
                            selected = !useMock, onClick = { useMock = false },
                        )
                    }
                    XxCard(Modifier.padding(top = 14.dp), padding = 14.dp, color = p.surfaceAlt) {
                        Row(Modifier.fillMaxWidth()) {
                            Text("商品金额", color = p.muted, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(money(sku.priceCents), color = p.text, fontSize = 13.sp)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 7.dp)) {
                            Text("优惠", color = p.muted, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text("¥0", color = p.text, fontSize = 13.sp)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                            Text("应付合计", color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            PriceTag(sku.priceCents.toLong(), large = true)
                        }
                        Text("最终金额以服务端计算为准；如价格或库存变化会先提示你确认。", color = p.muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 7.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).clickable { agreed = !agreed }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (agreed) p.primary else p.surface).border(1.dp, if (agreed) p.primary else p.line, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                            if (agreed) Text("✓", color = p.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(9.dp))
                        Text("我已确认服务内容与规则，同意《服务交易规则》和《退款与售后规则》", color = p.text, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                    if (error != null) Text(error!!, color = p.danger, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(16.dp))
                    XxButton(
                        text = if (useMock) "提交订单并模拟支付" else "提交订单并钱包支付",
                        onClick = {
                            if (!agreed) { error = "请先确认服务规则与退款规则"; return@XxButton }
                            if (!useMock && wallet.availableCents < sku.priceCents) { error = "钱包余额不足，请切换模拟支付或先到钱包充值"; return@XxButton }
                            submitting = true; error = null
                            scope.launch {
                                var orderId: String? = null
                                try {
                                    try { controller.api.post("/api/v1/me/age-confirm") } catch (_: Exception) { }
                                    val fullNote = listOfNotNull(
                                        preferredTime.trim().takeIf { it.isNotBlank() }?.let { "期望开始：$it" },
                                        note.trim().takeIf { it.isNotBlank() },
                                    ).joinToString("；")
                                    val body = JSONObject().put("productId", pr.id).put("skuId", sku.id).put("quantity", 1)
                                        .put("gameAccount", gameAccount.trim()).put("serverName", serverName.trim()).put("note", fullNote)
                                    val order = controller.api.post("/api/v1/orders", body)
                                    orderId = order.optString("id")
                                    controller.api.post("/api/v1/orders/$orderId/pay", JSONObject().put("method", if (useMock) "MOCK" else "WALLET"))
                                    controller.toast("支付成功，等待客服派单")
                                    controller.resetTo(ClientRoute("orders"))
                                    controller.navigate(ClientRoute("order", orderId))
                                    controller.refreshTick++
                                } catch (e: Exception) {
                                    error = e.message ?: "下单失败"
                                    if (orderId != null) {
                                        controller.toast("订单已创建，支付未完成：${e.message ?: "请稍后重试"}")
                                        controller.resetTo(ClientRoute("orders"))
                                        controller.navigate(ClientRoute("order", orderId))
                                        controller.refreshTick++
                                    }
                                } finally { submitting = false }
                            }
                        },
                        loading = submitting, modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun PaymentOption(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (selected) p.primary.copy(alpha = 0.10f) else p.surfaceAlt)
            .border(1.dp, if (selected) p.primary else Color.Transparent, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(18.dp).clip(CircleShape).border(1.5.dp, if (selected) p.primary else p.muted, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(9.dp).clip(CircleShape).background(p.primary))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
fun OrdersScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    var orders by remember { mutableStateOf<List<OrderInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { orders = controller.api.getArray("/api/v1/orders").objects().map(OrderInfo::parse); error = null }
        catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    val tabs = listOf("全部", "待付款", "待服务", "服务中", "待验收", "已完成", "售后")
    val filtered = when (tab) {
        1 -> orders.filter { it.status == "PENDING_PAYMENT" }
        2 -> orders.filter { it.status in listOf("PAID_WAITING_DISPATCH", "WAITING_PLAYER_ACCEPT", "WAITING_SERVICE") }
        3 -> orders.filter { it.status == "IN_SERVICE" }
        4 -> orders.filter { it.status == "PENDING_ACCEPTANCE" }
        5 -> orders.filter { it.status == "COMPLETED" }
        6 -> orders.filter { it.status in listOf("DISPUTED", "REFUNDED", "CANCELLED") }
        else -> orders
    }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("订单", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text)
                Text("每一单都有迹可循", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        Segmented(tabs, tab, { tab = it }, Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                filtered.isEmpty() -> EmptyState(
                    if (orders.isEmpty()) "还没有订单" else "这个状态下没有订单",
                    "选一项喜欢的服务，让今晚不再只是路人局。", "去逛逛", { controller.resetTo(ClientRoute("home")) },
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    filtered.forEach { order -> OrderCard(order) { controller.navigate(ClientRoute("order", order.id)) } }
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
    }
}

@Composable
private fun OrderCard(order: OrderInfo, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.surface).clickable(onClick = onClick).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("订单 ${order.orderNo}", color = p.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            StatusChip(order.status, order.statusLabel)
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtCover(order.coverSeed, coverLabel(order.coverSeed), Modifier.size(76.dp), order.coverUrl, radius = 16.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(order.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(order.skuName, color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                Text(order.statusHint, color = p.text.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
            }
            PriceTag(order.payableCents.toLong(), large = false)
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(formatDateTime(order.createdAt), color = p.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            when (order.status) {
                "PENDING_PAYMENT" -> Pill("去支付", background = p.primary, foreground = p.onPrimary)
                "PENDING_ACCEPTANCE" -> Pill("去验收", background = p.primary, foreground = p.onPrimary)
                "COMPLETED" -> if (order.canReview) Pill("去评价", background = p.secondary.copy(alpha = 0.22f), foreground = p.text) else Pill("已完成", background = p.surfaceAlt, foreground = p.muted)
                else -> Pill("查看详情", background = p.surfaceAlt, foreground = p.text)
            }
        }
    }
}

@Composable
fun OrderDetailScreen(controller: ClientController, orderId: String) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var order by remember { mutableStateOf<OrderInfo?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var showReject by remember { mutableStateOf(false) }
    var rejectReason by remember { mutableStateOf("") }
    var showDispute by remember { mutableStateOf(false) }
    var disputeReason by remember { mutableStateOf("保底未达成") }
    var disputeDesc by remember { mutableStateOf("") }
    var showReview by remember { mutableStateOf(false) }
    var rating by remember { mutableIntStateOf(5) }
    var reviewText by remember { mutableStateOf("") }
    var anonymous by remember { mutableStateOf(false) }
    LaunchedEffect(orderId, reload, controller.refreshTick) {
        try { order = OrderInfo.parse(controller.api.get("/api/v1/orders/$orderId")); error = null }
        catch (e: Exception) { error = e.message ?: "订单加载失败" } finally { loading = false }
    }
    fun refreshOrder() { reload++; controller.refreshTick++ }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("订单详情", onBack = { controller.back() }, subtitle = "XX电竞 · 订单全程留痕")
        when {
            loading && order == null -> LoadingBox()
            error != null && order == null -> ErrorBox(error!!) { reload++ }
            order != null -> {
                val o = order!!
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary.copy(alpha = 0.85f)))).padding(18.dp)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(o.statusLabel, color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 25.sp, modifier = Modifier.weight(1f))
                                CountdownPill(o.expiresAt, prefix = "剩余")
                            }
                            Text(o.statusHint, color = Color.White.copy(alpha = 0.78f), fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 5.dp))
                            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
                                Text("订单 ${o.orderNo}", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, modifier = Modifier.weight(1f))
                                PriceTag(o.payableCents.toLong(), color = Color.White, large = true)
                            }
                        }
                    }
                    XxCard(Modifier.padding(top = 12.dp), padding = 13.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtCover(o.coverSeed, coverLabel(o.coverSeed), Modifier.size(74.dp), o.coverUrl, radius = 16.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(o.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(o.skuName, color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                                Text("${money(o.unitPriceCents)} × ${o.quantity}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                    SectionHeader("服务信息", "仅用于本次订单履约", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                    XxCard(padding = 15.dp) {
                        if (o.gameAccount.isNotBlank()) DetailLine("游戏 ID", o.gameAccount)
                        if (o.serverName.isNotBlank()) DetailLine("区服 / 模式", o.serverName)
                        if (o.note.isNotBlank()) DetailLine("订单备注", o.note)
                        DetailLine("下单时间", formatDateTime(o.createdAt))
                        if (o.paidAt != null) DetailLine("支付时间", formatDateTime(o.paidAt))
                        DetailLine("支付方式", if (o.payMethod == "MOCK") "模拟支付" else if (o.payMethod == "WALLET") "钱包余额" else "待支付")
                    }
                    if (o.assigneeName != null || o.playerNickname != null) {
                        val name = o.assigneeName ?: o.playerNickname ?: "陪玩师"
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Avatar(name, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("你的专属陪玩师 · 已实名", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                                XxButton("发消息", { controller.navigate(ClientRoute("chat", o.id)) }, style = XxButtonStyle.Soft, compact = true)
                            }
                        }
                    } else if (o.status in listOf("PAID_WAITING_DISPATCH", "WAITING_PLAYER_ACCEPT")) {
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp, color = p.secondary.copy(alpha = 0.14f)) {
                            Text("正在为你匹配合适的陪玩师", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("客服会尽快安排，指派结果会同步到这里和消息中心。", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (o.evidence.isNotEmpty() || (o.status == "PENDING_ACCEPTANCE" && !o.proofNote.isNullOrBlank())) {
                        SectionHeader("履约凭证", "商家与陪玩师上传的服务记录", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                        XxCard(padding = 14.dp) {
                            if (!o.proofNote.isNullOrBlank()) {
                                Text("完成说明", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(o.proofNote, color = p.text, fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                            if (o.evidence.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                o.evidence.chunked(3).forEach { row ->
                                    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { e ->
                                            if (!e.url.isNullOrBlank()) AsyncImage(model = e.url, contentDescription = "履约凭证", contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)).background(p.surfaceAlt))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (o.rejectReason != null && o.status == "IN_SERVICE") {
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp, color = p.warning.copy(alpha = 0.13f)) {
                            Text("你暂未认可完成结果", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(o.rejectReason, color = p.text.copy(alpha = 0.78f), fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
                            Text("陪玩师正在补充或整改，完成后会再次提交验收。", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (o.disputeReason != null) {
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp, color = p.danger.copy(alpha = 0.10f)) {
                            Text("售后说明", color = p.danger, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(o.disputeReason, color = p.text, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
                            if (o.status == "DISPUTED") Text("客服正在核实，处理结果会同步到这里。", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (o.logs.isNotEmpty()) {
                        SectionHeader("订单时间线", "每一次状态变化都有记录", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                        XxCard(padding = 15.dp) {
                            o.logs.forEachIndexed { index, log ->
                                Row(Modifier.fillMaxWidth()) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(22.dp)) {
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(if (index == o.logs.lastIndex) p.primary else p.line))
                                        if (index != o.logs.lastIndex) Box(Modifier.width(1.dp).height(48.dp).background(p.line))
                                    }
                                    Column(Modifier.weight(1f).padding(bottom = if (index == o.logs.lastIndex) 0.dp else 12.dp)) {
                                        Row {
                                            Text(log.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                            Text(formatDateTime(log.createdAt), color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                                        }
                                        if (log.detail.isNotBlank()) Text(log.detail, color = p.muted, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    when (o.status) {
                        "PENDING_PAYMENT" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (controller.config.allowMockPay) XxButton("模拟支付", {
                                    if (busy) return@XxButton; busy = true
                                    scope.launch { try { controller.api.post("/api/v1/orders/${o.id}/pay", JSONObject().put("method", "MOCK")); controller.toast("支付成功，等待客服派单"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "支付失败") } finally { busy = false } }
                                }, loading = busy, modifier = Modifier.weight(1f))
                                XxButton("钱包支付", {
                                    if (busy) return@XxButton; busy = true
                                    scope.launch { try { controller.api.post("/api/v1/orders/${o.id}/pay", JSONObject().put("method", "WALLET")); controller.toast("钱包支付成功"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "支付失败") } finally { busy = false } }
                                }, style = if (controller.config.allowMockPay) XxButtonStyle.Secondary else XxButtonStyle.Primary, enabled = !busy, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            XxButton("取消订单", {
                                if (busy) return@XxButton; busy = true
                                scope.launch { try { controller.api.post("/api/v1/orders/${o.id}/cancel", JSONObject().put("reason", "客户主动取消")); controller.toast("订单已取消"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "取消失败") } finally { busy = false } }
                            }, style = XxButtonStyle.Text, enabled = !busy, modifier = Modifier.fillMaxWidth())
                        }
                        "PENDING_ACCEPTANCE" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                XxButton("确认验收", {
                                    if (busy) return@XxButton; busy = true
                                    scope.launch { try { controller.api.post("/api/v1/orders/${o.id}/accept"); controller.toast("已验收，感谢选择 XX电竞"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "验收失败") } finally { busy = false } }
                                }, loading = busy, modifier = Modifier.weight(1f))
                                XxButton("暂不认可", { showReject = !showReject; showDispute = false }, style = XxButtonStyle.Secondary, enabled = !busy, modifier = Modifier.weight(1f))
                            }
                            if (showReject) {
                                Spacer(Modifier.height(10.dp))
                                XxCard(padding = 14.dp, color = p.surfaceAlt) {
                                    XxTextField(value = rejectReason, onValueChange = { rejectReason = it }, label = "哪里没有达到预期？", placeholder = "例如：保底数量还没完成 / 约定内容没有做完", singleLine = false, minLines = 2)
                                    Spacer(Modifier.height(10.dp))
                                    XxButton("提交并请陪玩师整改", {
                                        if (rejectReason.isBlank()) { controller.toast("请填写不认可的原因"); return@XxButton }
                                        busy = true
                                        scope.launch { try { controller.api.post("/api/v1/orders/${o.id}/reject-completion", JSONObject().put("reason", rejectReason)); controller.toast("已反馈，陪玩师会继续处理"); showReject = false; refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "提交失败") } finally { busy = false } }
                                    }, loading = busy, style = XxButtonStyle.Soft, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        "COMPLETED" -> {
                            if (o.canReview) {
                                if (!showReview) XxButton("评价本次服务", { showReview = true }, style = XxButtonStyle.Soft, modifier = Modifier.fillMaxWidth())
                                else XxCard(padding = 14.dp, color = p.surfaceAlt) {
                                    Text("这次体验怎么样？", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Row(Modifier.padding(top = 8.dp, bottom = 6.dp)) {
                                        repeat(5) { index ->
                                            Text(if (index < rating) "★" else "☆", color = if (index < rating) p.secondary else p.muted, fontSize = 28.sp, modifier = Modifier.clickable { rating = index + 1 }.padding(end = 6.dp))
                                        }
                                    }
                                    XxTextField(value = reviewText, onValueChange = { reviewText = it }, label = "写几句真实感受（选填）", singleLine = false, minLines = 2)
                                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("匿名评价", color = p.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        XxSwitch(checked = anonymous, onCheckedChange = { anonymous = it })
                                    }
                                    XxButton("提交评价", {
                                        busy = true
                                        scope.launch { try { controller.api.post("/api/v1/orders/${o.id}/reviews", JSONObject().put("rating", rating).put("content", reviewText).put("anonymous", anonymous)); controller.toast("评价已提交，谢谢你"); showReview = false; refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "评价失败") } finally { busy = false } }
                                    }, loading = busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                                }
                            } else if (o.review != null) {
                                XxCard(padding = 14.dp, color = p.surfaceAlt) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Stars(o.review.rating.toDouble(), size = 15)
                                        Spacer(Modifier.width(8.dp))
                                        Text("已评价", color = p.muted, fontSize = 12.sp)
                                    }
                                    if (o.review.content.isNotBlank()) Text(o.review.content, color = p.text, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 5.dp))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            XxButton("再次预约", {
                                if (o.productId != null) controller.navigate(ClientRoute("product", o.productId))
                                else controller.toast("该订单对应的商品已下架，请到全部服务中重新选择")
                            }, style = XxButtonStyle.Secondary, modifier = Modifier.fillMaxWidth())
                        }
                        "DISPUTED" -> {
                            Text("售后处理中，你可以在订单沟通中补充说明或图片，客服会尽快核实。", color = p.muted, fontSize = 12.sp, lineHeight = 19.sp)
                            Spacer(Modifier.height(10.dp))
                            XxButton("查看沟通记录", { controller.navigate(ClientRoute("chat", o.id)) }, style = XxButtonStyle.Secondary, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (o.status in listOf("IN_SERVICE", "PENDING_ACCEPTANCE")) {
                        Spacer(Modifier.height(10.dp))
                        if (!showDispute) XxButton("申请售后", { showDispute = true; showReject = false }, style = XxButtonStyle.Text, modifier = Modifier.fillMaxWidth())
                        else XxCard(padding = 14.dp, color = p.danger.copy(alpha = 0.07f)) {
                            Text("申请售后", color = p.danger, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Spacer(Modifier.height(8.dp))
                            XxTextField(value = disputeReason, onValueChange = { disputeReason = it }, label = "原因", placeholder = "保底未达成 / 服务与描述不符 / 其它")
                            Spacer(Modifier.height(8.dp))
                            XxTextField(value = disputeDesc, onValueChange = { disputeDesc = it }, label = "请描述具体情况", singleLine = false, minLines = 3)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                XxButton("提交售后", {
                                    if (disputeReason.isBlank() || disputeDesc.isBlank()) { controller.toast("请填写原因和具体情况"); return@XxButton }
                                    busy = true
                                    scope.launch { try { controller.api.post("/api/v1/orders/${o.id}/dispute", JSONObject().put("reason", disputeReason).put("description", disputeDesc)); controller.toast("售后已提交，客服会尽快处理"); showDispute = false; refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "提交失败") } finally { busy = false } }
                                }, loading = busy, style = XxButtonStyle.Danger, compact = true, modifier = Modifier.weight(1f))
                                XxButton("暂不申请", { showDispute = false }, style = XxButtonStyle.Secondary, compact = true, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (o.playerUserId != null || o.status != "PENDING_PAYMENT") {
                        Spacer(Modifier.height(12.dp))
                        XxButton("联系客服 / 陪玩师", { controller.navigate(ClientRoute("chat", o.id)) }, style = XxButtonStyle.Secondary, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val p = LocalXxPalette.current
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = p.muted, fontSize = 12.sp, modifier = Modifier.width(78.dp))
        Text(value, color = p.text, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun ChatScreen(controller: ClientController, orderId: String) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var order by remember { mutableStateOf<OrderInfo?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            uploading = true
            scope.launch {
                try {
                    val bytes = controller.api.readBytes(uri)
                    val file = controller.api.uploadImage("CHAT", bytes, "chat.jpg", "image/jpeg")
                    controller.api.post("/api/v1/conversations/$orderId/messages", JSONObject().put("content", "").put("fileId", file.id))
                    reload++
                } catch (e: Exception) { controller.toast(e.message ?: "图片发送失败") } finally { uploading = false }
            }
        }
    }
    fun load() {
        scope.launch {
            try {
                order = OrderInfo.parse(controller.api.get("/api/v1/orders/$orderId"))
                messages = controller.api.getArray("/api/v1/conversations/$orderId/messages").objects().map(ChatMessage::parse)
                try { controller.api.post("/api/v1/conversations/$orderId/read") } catch (_: Exception) { }
                error = null
            } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
        }
    }
    LaunchedEffect(orderId, reload, controller.refreshTick) { load() }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }
    val myId = controller.me?.user?.id
    fun sendText() {
        val text = input.trim()
        if (text.isBlank() || sending) return
        sending = true
        scope.launch {
            try {
                controller.api.post("/api/v1/conversations/$orderId/messages", JSONObject().put("content", text))
                input = ""; reload++; controller.refreshTick++
            } catch (e: Exception) { controller.toast(e.message ?: "发送失败") } finally { sending = false }
        }
    }
    Column(Modifier.fillMaxSize().background(p.background).imePadding()) {
        XxTopBar(
            if (controller.me?.staff == null) (order?.assigneeName ?: "XX电竞客服") else "订单沟通",
            onBack = { controller.back() },
            subtitle = order?.let { "${it.orderNo} · ${it.statusLabel} · ${it.title}" } ?: "订单沟通",
            actions = {
                if (order != null) {
                    XxTextButton("订单", { controller.navigate(ClientRoute("order", orderId)) })
                }
            },
        )
        if (order != null) {
            Row(Modifier.fillMaxWidth().background(p.surfaceAlt).clickable { controller.navigate(ClientRoute("order", orderId)) }.padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(order!!.title, color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(order!!.statusLabel, color = p.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        when {
            loading && messages.isEmpty() -> LoadingBox(Modifier.weight(1f))
            error != null && messages.isEmpty() -> ErrorBox(error!!, { reload++ }, Modifier.weight(1f))
            messages.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("有问题可以直接在这里说，XX电竞客服会跟进。", color = p.muted, fontSize = 13.sp)
            }
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 8.dp)) {
                items(messages, key = { it.id }) { m ->
                    val mine = m.senderUserId == myId
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Column(Modifier.widthIn(max = 286.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                            if (!mine) {
                                Text(
                                    when (m.senderRole) { "PLAYER" -> order?.assigneeName ?: "陪玩师"; "STAFF" -> "XX电竞客服"; "CUSTOMER" -> order?.customer?.nickname ?: "客户"; else -> "系统" },
                                    color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(start = 5.dp, bottom = 3.dp),
                                )
                            }
                            Column(Modifier.clip(RoundedCornerShape(18.dp)).background(if (mine) p.primary else p.surface).padding(if (!m.fileUrl.isNullOrBlank()) 5.dp else 11.dp)) {
                                if (!m.fileUrl.isNullOrBlank()) AsyncImage(model = m.fileUrl, contentDescription = "聊天图片", contentScale = ContentScale.Crop, modifier = Modifier.widthIn(max = 250.dp).height(180.dp).clip(RoundedCornerShape(14.dp)).background(p.surfaceAlt))
                                if (m.content.isNotBlank()) Text(m.content, color = if (mine) p.onPrimary else p.text, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = if (!m.fileUrl.isNullOrBlank()) 7.dp else 0.dp, vertical = if (!m.fileUrl.isNullOrBlank()) 6.dp else 0.dp))
                            }
                            Text(formatShortTime(m.createdAt), color = p.muted, fontSize = 9.sp, modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp))
                        }
                    }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("什么时候开始？", "请帮我安排", "已经完成了吗？").forEach { quick ->
                Pill(quick, Modifier.clip(RoundedCornerShape(50)).clickable { input = quick }, p.surfaceAlt, p.text)
            }
        }
        Row(Modifier.fillMaxWidth().background(p.surface).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (!uploading) picker.launch("image/*") }, enabled = !uploading) {
                if (uploading) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = p.primary, strokeWidth = 2.dp)
                else Icon(Icons.Default.Add, contentDescription = "发送图片", tint = p.muted)
            }
            XxTextField(value = input, onValueChange = { input = it.take(1000) }, label = "说点什么…", modifier = Modifier.weight(1f), singleLine = false, minLines = 1)
            IconButton(onClick = { sendText() }, enabled = input.isNotBlank() && !sending) {
                Icon(Icons.Default.Send, contentDescription = "发送", tint = if (input.isNotBlank() && !sending) p.primary else p.muted)
            }
        }
    }
}

@Composable
fun MessagesScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    var tab by remember { mutableIntStateOf(0) }
    var conversations by remember { mutableStateOf<List<ConversationInfo>>(emptyList()) }
    var notifications by remember { mutableStateOf<List<AppNotification>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick, tab) {
        loading = true
        try {
            if (tab == 0) conversations = controller.api.getArray("/api/v1/conversations").objects().map(ConversationInfo::parse)
            else {
                notifications = controller.api.getArray("/api/v1/notifications").objects().map(AppNotification::parse)
                try { controller.api.post("/api/v1/notifications/read") } catch (_: Exception) { }
            }
            error = null
        } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("消息", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text)
                Text("客服、陪玩师与订单提醒都在这里", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        Segmented(listOf("订单会话", "系统通知"), tab, { tab = it }, Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                tab == 0 && conversations.isEmpty() -> EmptyState("还没有订单会话", "下单后，客服和陪玩师会在这里与你沟通。", "去逛逛", { controller.resetTo(ClientRoute("home")) })
                tab == 1 && notifications.isEmpty() -> EmptyState("还没有系统通知", "订单状态、售后与派单提醒会出现在这里。")
                tab == 0 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    conversations.forEach { c ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).clickable { controller.navigate(ClientRoute("chat", c.orderId)) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(if (controller.me?.staff == null) "XX" else c.customerName, size = 44.dp)
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (controller.me?.staff == null) "XX电竞客服" else c.customerName, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Text(relativeTime(c.lastMessageAt), color = p.muted, fontSize = 10.sp)
                                }
                                Text("${c.statusLabel} · ${c.title}", color = p.primary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                                    Text(c.lastMessage, color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (c.unreadCount > 0) Pill(c.unreadCount.toString(), background = p.danger, foreground = Color.White)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    notifications.forEach { n ->
                        XxCard(onClick = { n.orderId?.let { controller.navigate(ClientRoute("order", it)) } }, padding = 14.dp, color = if (n.read) p.surface else p.primary.copy(alpha = 0.07f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp).clip(CircleShape).background(p.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                                    Text(if (n.type == "CHAT") "聊" else "单", color = p.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(n.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(n.body, color = p.muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                                Text(relativeTime(n.createdAt), color = p.muted, fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
