package jclm.sjz.xx.core.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import jclm.sjz.xx.core.model.DashboardData
import jclm.sjz.xx.core.model.EarningsData
import jclm.sjz.xx.core.model.OrderInfo
import jclm.sjz.xx.core.model.StaffPlayer
import jclm.sjz.xx.core.model.WithdrawalInfo
import jclm.sjz.xx.core.model.objects
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun DashboardScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<DashboardData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = data == null
        try { data = DashboardData.parse(controller.api.get("/api/v1/staff/dashboard")); error = null } catch (e: Exception) { if (data == null) error = e.message ?: "加载失败" } finally { loading = false }
    }
    val role = controller.role
    val d = data
    Column(Modifier.fillMaxSize().background(p.background).verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("工作台", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text)
                Text("${d?.staffName ?: controller.me?.staff?.displayName.orEmpty()} · ${roleLabel(role)} · 今天也稳稳接住每一单", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
            IconButton(onClick = { controller.navigate(MerchantRoute("messages")) }) { Icon(Icons.Default.Notifications, contentDescription = "消息", tint = p.text) }
        }
        when {
            loading -> LoadingBox()
            error != null && d == null -> ErrorBox(error!!) { reload++ }
            d != null -> {
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary.copy(alpha = 0.40f)))).padding(19.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("今日成交额", color = p.text.copy(alpha = 0.64f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Pill("实时经营", background = Color.Black.copy(alpha = 0.22f), foreground = p.primary)
                        }
                        Text(money(d.metrics.todayGmvCents), color = p.primary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 38.sp, modifier = Modifier.padding(top = 6.dp))
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("今日订单 ${d.metrics.todayOrders}", color = p.text.copy(alpha = 0.78f), fontSize = 12.sp)
                            Text("今日完成 ${d.metrics.completedToday}", color = p.text.copy(alpha = 0.78f), fontSize = 12.sp)
                            Text("客户 ${d.metrics.customers}", color = p.text.copy(alpha = 0.78f), fontSize = 12.sp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile("待派单", d.metrics.pendingDispatch.toString(), if (d.metrics.pendingDispatch > 0) p.primary else p.text, Modifier.weight(1f)) { controller.navigate(MerchantRoute("orders", "PAID_WAITING_DISPATCH")) }
                    MetricTile("待验收", d.metrics.pendingAcceptance.toString(), if (d.metrics.pendingAcceptance > 0) p.secondary else p.text, Modifier.weight(1f)) { controller.navigate(MerchantRoute("orders", "PENDING_ACCEPTANCE")) }
                    MetricTile("服务中", d.metrics.inService.toString(), p.text, Modifier.weight(1f)) { controller.navigate(MerchantRoute("orders", "IN_SERVICE")) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    QuickAction("订单", "派单与履约", "单") { controller.navigate(MerchantRoute("orders")) }
                    if (role in listOf("OWNER", "MANAGER", "DISPATCHER", "FINANCE")) QuickAction("商品", "上架与定价", "品") { controller.resetTo(MerchantRoute("products")) }
                    if (role in listOf("OWNER", "FINANCE", "MANAGER")) QuickAction("财务", "收入与提现", "账") { controller.navigate(MerchantRoute("finance")) }
                    if (role in listOf("OWNER", "MANAGER", "DISPATCHER", "FINANCE")) QuickAction("员工", "陪玩师与邀请", "人") { controller.navigate(MerchantRoute("staff")) }
                    if (role in listOf("OWNER", "MANAGER")) QuickAction("公告", "发布公司公告", "告") { controller.navigate(MerchantRoute("announcements-manage")) }
                    QuickAction("消息", "会话与系统提醒", "讯") { controller.navigate(MerchantRoute("messages")) }
                }
                SectionHeader("近 7 天成交", "已支付且未全额退款的订单口径", modifier = Modifier.padding(horizontal = 18.dp).padding(top = 20.dp, bottom = 8.dp))
                XxCard(Modifier.padding(horizontal = 18.dp), padding = 15.dp) {
                    TrendBars(d.trend)
                }
                SectionHeader("最近订单", "新订单会实时刷新", "全部订单", { controller.navigate(MerchantRoute("orders")) }, Modifier.padding(horizontal = 18.dp).padding(top = 20.dp, bottom = 8.dp))
                Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (d.recentOrders.isEmpty()) {
                        XxCard(padding = 16.dp) { Text("还没有订单。客户下单后会出现在这里，可以先把商品和服务说明完善好。", color = p.muted, fontSize = 13.sp, lineHeight = 20.sp) }
                    } else d.recentOrders.forEach { o -> MerchantOrderCard(o) { controller.navigate(MerchantRoute("order", o.id)) } }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(p.surface).clickable(onClick = onClick).padding(13.dp)) {
        Text(label, color = p.muted, fontSize = 11.sp)
        Text(value, color = valueColor, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 25.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun QuickAction(title: String, subtitle: String, glyph: String, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Row(Modifier.clip(RoundedCornerShape(16.dp)).background(p.surfaceAlt).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(p.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) { Text(glyph, color = p.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        Spacer(Modifier.width(8.dp))
        Column { Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp); Text(subtitle, color = p.muted, fontSize = 10.sp) }
    }
}

@Composable
fun MerchantOrderCard(order: OrderInfo, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).clickable(onClick = onClick).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(order.orderNo, color = p.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            StatusChip(order.status, order.statusLabel)
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtCover(order.coverSeed, coverLabel(order.coverSeed), Modifier.size(60.dp), order.coverUrl, radius = 14.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(order.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${order.customer?.nickname ?: "客户"} · ${order.skuName}", color = p.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                Text(if (order.assigneeName != null) "陪玩师：${order.assigneeName}" else "尚未指派陪玩师", color = if (order.assigneeName != null) p.secondary else p.warning, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            }
            PriceTag(order.payableCents.toLong(), large = false)
        }
        Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(formatDateTime(order.createdAt), color = p.muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            Text(
                when (order.status) {
                    "PAID_WAITING_DISPATCH" -> "立即派单 ›"; "WAITING_SERVICE" -> "开始服务 ›"; "IN_SERVICE" -> "履约中 ›";
                    "PENDING_ACCEPTANCE" -> "等待客户验收 ›"; "DISPUTED" -> "处理售后 ›"; else -> "查看详情 ›"
                },
                color = p.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun MerchantOrdersScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    var orders by remember { mutableStateOf<List<OrderInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val tabKeys = listOf("ALL", "PAID_WAITING_DISPATCH", "WAITING_PLAYER_ACCEPT", "WAITING_SERVICE", "IN_SERVICE", "PENDING_ACCEPTANCE", "DISPUTED", "COMPLETED")
    val tabLabels = listOf("全部", "待派单", "待接单", "待服务", "服务中", "待验收", "售后", "已完成")
    var tab by remember { mutableIntStateOf(tabKeys.indexOf(controller.route.arg).coerceAtLeast(0).let { if (it < 0) 0 else it }) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { orders = controller.api.getArray("/api/v1/staff/orders").objects().map(OrderInfo::parse); error = null } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    val filtered = if (tabKeys[tab] == "ALL") orders else orders.filter { it.status == tabKeys[tab] }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("订单中心", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text); Text("派单、履约、验收与售后", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        Segmented(tabLabels, tab, { tab = it }, Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                filtered.isEmpty() -> EmptyState("这个状态下没有订单", if (orders.isEmpty()) "客户下单并支付后会出现在这里。" else "切换到其它状态看看。")
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filtered.forEach { o -> MerchantOrderCard(o) { controller.navigate(MerchantRoute("order", o.id)) } }
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
    }
}

@Composable
fun MerchantOrderDetailScreen(controller: MerchantController, orderId: String) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    val role = controller.role
    val myId = controller.me?.user?.id
    val canManage = role in listOf("OWNER", "MANAGER", "DISPATCHER")
    var order by remember { mutableStateOf<OrderInfo?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var showAssign by remember { mutableStateOf(false) }
    var players by remember { mutableStateOf<List<StaffPlayer>>(emptyList()) }
    var playersLoading by remember { mutableStateOf(false) }
    var completeNote by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    val uploadedEvidence = remember { mutableStateListOf<Pair<String, String?>>() }
    var disputeNote by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            uploading = true
            scope.launch {
                try {
                    val bytes = controller.api.readBytes(uri)
                    val file = controller.api.uploadImage("EVIDENCE", bytes, "evidence.jpg", "image/jpeg")
                    uploadedEvidence.add(file.id to file.url)
                    controller.toast("凭证图片已上传")
                } catch (e: Exception) { controller.toast(e.message ?: "上传失败") } finally { uploading = false }
            }
        }
    }
    LaunchedEffect(orderId, reload, controller.refreshTick) {
        try { order = OrderInfo.parse(controller.api.get("/api/v1/staff/orders/$orderId")); error = null } catch (e: Exception) { error = e.message ?: "订单加载失败" } finally { loading = false }
    }
    fun refreshOrder() { reload++; controller.refreshTick++ }
    fun loadPlayers() {
        if (playersLoading) return
        playersLoading = true
        scope.launch { try { players = controller.api.getArray("/api/v1/staff/players").objects().map(StaffPlayer::parse) } catch (e: Exception) { controller.toast(e.message ?: "陪玩师列表加载失败") } finally { playersLoading = false } }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("订单详情", onBack = { controller.back() }, subtitle = "XX电竞工作台 · 订单 ${order?.orderNo.orEmpty()}", actions = {
            if (order != null) XxTextButton("沟通", { controller.navigate(MerchantRoute("chat", orderId)) })
        })
        when {
            loading && order == null -> LoadingBox()
            error != null && order == null -> ErrorBox(error!!) { reload++ }
            order != null -> {
                val o = order!!
                val canOperate = canManage || (role == "PLAYER" && o.playerUserId == myId)
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary.copy(alpha = 0.35f)))).padding(17.dp)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(o.statusLabel, color = p.text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.weight(1f))
                                CountdownPill(o.expiresAt)
                            }
                            Text(o.statusHint, color = p.muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                                Text("订单 ${o.orderNo}", color = p.muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                PriceTag(o.payableCents.toLong(), color = p.primary, large = true)
                            }
                        }
                    }
                    if (role == "PLAYER" && (o.status == "PAID_WAITING_DISPATCH" || (o.status == "WAITING_PLAYER_ACCEPT" && o.playerUserId == myId))) {
                        XxCard(Modifier.padding(top = 12.dp), padding = 15.dp, color = p.primary.copy(alpha = 0.09f)) {
                            Text("这是一条派给你的接单邀请", color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("接受后订单进入待服务，请按客户预约时间上线，并在完成后提交履约凭证。", color = p.muted, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
                            Row(Modifier.padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                XxButton("接受订单", {
                                    if (busy) return@XxButton; busy = true
                                    scope.launch { try { controller.api.post("/api/v1/player/offers/$orderId/accept"); controller.toast("已接单，订单进入待服务"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "接单失败") } finally { busy = false } }
                                }, loading = busy, compact = true, modifier = Modifier.weight(1f))
                                XxButton("婉拒", {
                                    if (busy) return@XxButton; busy = true
                                    scope.launch { try { controller.api.post("/api/v1/player/offers/$orderId/decline"); controller.toast("已婉拒，订单回到待派单"); controller.back() } catch (e: Exception) { controller.toast(e.message ?: "操作失败") } finally { busy = false } }
                                }, style = XxButtonStyle.Secondary, compact = true, enabled = !busy, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (canManage && o.status == "PAID_WAITING_DISPATCH") {
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            XxButton("广播抢单", {
                                if (busy) return@XxButton; busy = true
                                scope.launch { try { controller.api.post("/api/v1/staff/orders/$orderId/broadcast"); controller.toast("已向在线陪玩师广播"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "广播失败") } finally { busy = false } }
                            }, loading = busy, compact = true, modifier = Modifier.weight(1f))
                            XxButton("指派陪玩师", { controller.navigate(MerchantRoute("assign", orderId)) }, style = XxButtonStyle.Soft, compact = true, enabled = !busy, modifier = Modifier.weight(1f))
                        }
                    }
                    if (o.status == "WAITING_PLAYER_ACCEPT") {
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp, color = p.warning.copy(alpha = 0.12f)) {
                            Text("已指派 ${o.assigneeName ?: "陪玩师"}，等待对方确认接单", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("若陪玩师婉拒，订单会自动回到待派单，可在订单中心继续处理。", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    XxCard(Modifier.padding(top = 12.dp), padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtCover(o.coverSeed, coverLabel(o.coverSeed), Modifier.size(66.dp), o.coverUrl, radius = 15.dp)
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(o.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${o.skuName} · ${money(o.unitPriceCents)} × ${o.quantity}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                    SectionHeader("客户与需求", "敏感信息已脱敏，仅在必要时通过站内沟通确认", modifier = Modifier.padding(top = 17.dp, bottom = 8.dp))
                    XxCard( padding = 15.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(o.customer?.nickname ?: "客户", size = 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(o.customer?.nickname ?: "客户", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(o.customer?.email?.ifBlank { o.customer?.emailMasked.orEmpty() } ?: "邮箱已脱敏", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                            }
                            XxButton("沟通", { controller.navigate(MerchantRoute("chat", orderId)) }, style = XxButtonStyle.Soft, compact = true)
                        }
                        Spacer(Modifier.height(9.dp))
                        MerchantDetailLine("游戏 ID", o.gameAccount.ifBlank { "客户未填写" })
                        MerchantDetailLine("区服 / 模式", o.serverName.ifBlank { "客户未填写" })
                        MerchantDetailLine("订单备注", o.note.ifBlank { "无" })
                        MerchantDetailLine("下单时间", formatDateTime(o.createdAt))
                        if (o.assigneeName != null) MerchantDetailLine("服务陪玩师", o.assigneeName!!)
                    }
                    if (o.status == "WAITING_SERVICE" && canOperate) {
                        Spacer(Modifier.height(12.dp))
                        XxButton("开始服务", {
                            if (busy) return@XxButton; busy = true
                            scope.launch { try { controller.api.post("/api/v1/staff/orders/$orderId/start"); controller.toast("服务已开始，客户已收到通知"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "操作失败") } finally { busy = false } }
                        }, loading = busy, modifier = Modifier.fillMaxWidth())
                    }
                    if (o.status == "IN_SERVICE" && canOperate) {
                        Spacer(Modifier.height(12.dp))
                        XxCard(padding = 15.dp, color = p.surfaceAlt) {
                            Text("提交完成", color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("请写明完成情况，并上传必要的履约截图。提交后由客户验收；如客户暂不认可，可以补充后重新提交。", color = p.muted, fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp, bottom = 9.dp))
                            XxTextField(value = completeNote, onValueChange = { completeNote = it }, label = "完成说明", placeholder = "例如：保底 1800 万已完成，前后仓库截图已上传", singleLine = false, minLines = 2)
                            if (uploadedEvidence.isNotEmpty()) {
                                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    uploadedEvidence.forEach { (_, url) -> AsyncImage(model = url, contentDescription = "待提交凭证", contentScale = ContentScale.Crop, modifier = Modifier.size(78.dp).clip(RoundedCornerShape(14.dp)).background(p.surface)) }
                                }
                            }
                            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                XxButton(if (uploading) "上传中…" else "添加履约图片", { if (!uploading) picker.launch("image/*") }, style = XxButtonStyle.Secondary, compact = true, enabled = !uploading && !busy, modifier = Modifier.weight(1f))
                                XxButton("提交给客户验收", {
                                    if (completeNote.isBlank() && uploadedEvidence.isEmpty()) { controller.toast("请填写完成说明或上传凭证图片"); return@XxButton }
                                    busy = true
                                    scope.launch {
                                        try {
                                            val body = JSONObject().put("note", completeNote).put("fileIds", org.json.JSONArray(uploadedEvidence.map { it.first }))
                                            controller.api.post("/api/v1/staff/orders/$orderId/complete", body)
                                            controller.toast("已提交完成，等待客户验收"); completeNote = ""; uploadedEvidence.clear(); refreshOrder()
                                        } catch (e: Exception) { controller.toast(e.message ?: "提交失败") } finally { busy = false }
                                    }
                                }, loading = busy, compact = true, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (o.status == "PENDING_ACCEPTANCE") {
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp, color = p.secondary.copy(alpha = 0.12f)) {
                            Text("已提交完成，等待客户验收", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("客户确认后订单完成，陪玩师收益进入钱包；客户暂不认可时会回到服务中，届时可补充履约说明。", color = p.muted, fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (o.status == "DISPUTED") {
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp, color = p.danger.copy(alpha = 0.08f)) {
                            Text("订单售后处理中", color = p.danger, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(o.disputeReason ?: "客户发起了售后申请", color = p.text, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
                            if (canManage) {
                                XxTextField(value = disputeNote, onValueChange = { disputeNote = it }, label = "处理说明（选填）", singleLine = false, minLines = 2, modifier = Modifier.padding(top = 9.dp))
                                Row(Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    XxButton("同意退款", {
                                        if (busy) return@XxButton; busy = true
                                        scope.launch { try { controller.api.post("/api/v1/staff/orders/$orderId/resolve-dispute", JSONObject().put("refund", true).put("note", disputeNote.ifBlank { "客服核实后同意退款" })); controller.toast("已同意退款，款项退回客户钱包"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "处理失败") } finally { busy = false } }
                                    }, style = XxButtonStyle.Danger, compact = true, loading = busy, modifier = Modifier.weight(1f))
                                    XxButton("驳回售后", {
                                        if (busy) return@XxButton; busy = true
                                        scope.launch { try { controller.api.post("/api/v1/staff/orders/$orderId/resolve-dispute", JSONObject().put("refund", false).put("note", disputeNote.ifBlank { "客服核实后驳回售后" })); controller.toast("已驳回售后，订单完成"); refreshOrder() } catch (e: Exception) { controller.toast(e.message ?: "处理失败") } finally { busy = false } }
                                    }, compact = true, enabled = !busy, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    if (role == "PLAYER" && o.playerUserId == myId && o.status == "COMPLETED") {
                        XxCard(Modifier.padding(top = 12.dp), padding = 14.dp, color = p.primary.copy(alpha = 0.10f)) {
                            Text("本单已完成", color = p.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("本单你的收益：${money(o.playerShareCents.toLong())}，可在“收益”中查看明细。", color = p.text, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (o.evidence.isNotEmpty() || !o.proofNote.isNullOrBlank()) {
                        SectionHeader("履约凭证", "客户与员工均可查看", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                        XxCard(padding = 14.dp) {
                            if (!o.proofNote.isNullOrBlank()) { Text("完成说明", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold); Text(o.proofNote, color = p.text, fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp)) }
                            if (o.evidence.isNotEmpty()) {
                                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    o.evidence.forEach { e -> if (!e.url.isNullOrBlank()) AsyncImage(model = e.url, contentDescription = "履约凭证", contentScale = ContentScale.Crop, modifier = Modifier.size(92.dp).clip(RoundedCornerShape(14.dp)).background(p.surfaceAlt)) }
                                }
                            }
                        }
                    }
                    if (o.logs.isNotEmpty()) {
                        SectionHeader("订单时间线", "内部与客户共同的履约记录", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                        XxCard(padding = 15.dp) {
                            o.logs.forEachIndexed { index, log ->
                                Row(Modifier.fillMaxWidth()) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(22.dp)) {
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(if (index == o.logs.lastIndex) p.primary else p.line))
                                        if (index != o.logs.lastIndex) Box(Modifier.width(1.dp).height(46.dp).background(p.line))
                                    }
                                    Column(Modifier.weight(1f).padding(bottom = if (index == o.logs.lastIndex) 0.dp else 11.dp)) {
                                        Row { Text(log.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(formatDateTime(log.createdAt), color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp)) }
                                        if (log.detail.isNotBlank()) Text(log.detail, color = p.muted, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                }
                if (showAssign) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { showAssign = false })
                    Column(Modifier.align(Alignment.CenterHorizontally).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(p.surface).navigationBarsPadding().padding(20.dp).height(540.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("指派陪玩师", color = p.text, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, fontSize = 21.sp); Text("选择后订单进入待接单，陪玩师确认后进入待服务。", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp)) }
                            Text("关闭", color = p.primary, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showAssign = false }.padding(8.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        if (playersLoading) LoadingBox() else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            players.forEach { pl ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surfaceAlt).clickable {
                                    if (!busy) {
                                        busy = true
                                        scope.launch {
                                            try { controller.api.post("/api/v1/staff/orders/$orderId/assign", JSONObject().put("playerUserId", pl.userId).put("note", "")); controller.toast("已指派给 ${pl.displayName}"); showAssign = false; refreshOrder() }
                                            catch (e: Exception) { controller.toast(e.message ?: "指派失败") } finally { busy = false }
                                        }
                                    }
                                }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(pl.displayName, pl.avatarUrl, 42.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) { Text(pl.displayName, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Spacer(Modifier.width(7.dp)); Pill(if (pl.online) "在线" else "离线", background = if (pl.online) p.success.copy(alpha = 0.15f) else p.surface, foreground = if (pl.online) p.success else p.muted) }
                                        Text((pl.tags.joinToString(" · ").ifBlank { "暂未填写技能" }) + " · ★ ${"%.1f".format(pl.rating)} · 完成 ${pl.completedCount}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                                    }
                                    Text("指派 ›", color = p.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (players.isEmpty()) EmptyState("还没有陪玩师", "请先在“员工与陪玩师”里邀请陪玩师加入。")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MerchantDetailLine(label: String, value: String) {
    val p = LocalXxPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = p.muted, fontSize = 12.sp, modifier = Modifier.width(82.dp))
        Text(value, color = p.text, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun OffersScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var offers by remember { mutableStateOf<List<OrderInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busyId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { offers = controller.api.getArray("/api/v1/player/offers").objects().map(OrderInfo::parse); error = null } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 26.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("接单大厅", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text); Text("广播中的订单，先到先得；接受后请按预约时间上线", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp)) }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                offers.isEmpty() -> EmptyState("暂时没有新的接单邀请", "保持在线，客服广播或指派新订单时会实时出现在这里。", "刷新看看") { reload++ }
                else -> offers.forEach { o ->
                    XxCard(padding = 15.dp, color = p.surface) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(o.orderNo, color = p.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            StatusChip(o.status, o.statusLabel)
                        }
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            ArtCover(o.coverSeed, coverLabel(o.coverSeed), Modifier.size(64.dp), o.coverUrl, radius = 15.dp)
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(o.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${o.skuName} · 客户 ${o.customer?.nickname ?: "客户"}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                            PriceTag(o.payableCents.toLong(), large = false)
                        }
                        if (o.note.isNotBlank()) Text("客户备注：${o.note}", color = p.text.copy(alpha = 0.8f), fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 9.dp))
                        Text("接受后收益按完成金额自动结算到你的钱包；未在约定时间开始请在沟通中提前说明。", color = p.muted, fontSize = 10.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 7.dp))
                        Row(Modifier.padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            XxButton("接受订单", {
                                if (busyId != null) return@XxButton; busyId = o.id
                                scope.launch { try { controller.api.post("/api/v1/player/offers/${o.id}/accept"); controller.toast("已接单，订单进入待服务"); controller.refreshTick++; controller.navigate(MerchantRoute("order", o.id)) } catch (e: Exception) { controller.toast(e.message ?: "接单失败") } finally { busyId = null } }
                            }, loading = busyId == o.id, compact = true, modifier = Modifier.weight(1f))
                            XxButton("先看看详情", { controller.navigate(MerchantRoute("order", o.id)) }, style = XxButtonStyle.Secondary, compact = true, enabled = busyId == null, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerOrdersScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    var orders by remember { mutableStateOf<List<OrderInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { orders = controller.api.getArray("/api/v1/player/orders").objects().map(OrderInfo::parse); error = null } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    val filtered = when (tab) {
        1 -> orders.filter { it.status == "WAITING_SERVICE" }
        2 -> orders.filter { it.status == "IN_SERVICE" }
        3 -> orders.filter { it.status == "PENDING_ACCEPTANCE" }
        4 -> orders.filter { it.status in listOf("COMPLETED", "DISPUTED", "REFUNDED") }
        else -> orders
    }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 26.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("我的订单", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text); Text("按时上线、认真履约、完成后提交凭证", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp)) }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        Segmented(listOf("全部", "待服务", "服务中", "待验收", "已结束"), tab, { tab = it }, Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(10.dp))
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                filtered.isEmpty() -> EmptyState("这里有你的接单记录", "接单后，订单会出现在“待服务”里。", "去接单大厅") { controller.resetTo(MerchantRoute("offers")) }
                else -> filtered.forEach { o -> MerchantOrderCard(o) { controller.navigate(MerchantRoute("order", o.id)) } }
            }
        }
    }
}

@Composable
fun EarningsScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<EarningsData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var amountText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = data == null
        try { data = EarningsData.parse(controller.api.get("/api/v1/staff/earnings")); error = null } catch (e: Exception) { if (data == null) error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("我的收益", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text); Text("每一笔陪玩收益与提现都有账本记录", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp)) }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        when {
            loading && data == null -> LoadingBox()
            error != null && data == null -> ErrorBox(error!!) { reload++ }
            data != null -> {
                val d = data!!
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary.copy(alpha = 0.35f)))).padding(18.dp)) {
                    Column {
                        Text("可提现余额", color = p.muted, fontSize = 11.sp)
                        Text(money(d.wallet.availableCents), color = p.primary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 35.sp, modifier = Modifier.padding(top = 4.dp))
                        Text("待结算 ${money(d.wallet.pendingCents)}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                    }
                }
                XxCard(Modifier.padding(horizontal = 18.dp).padding(top = 12.dp), padding = 15.dp) {
                    Text("申请提现", color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("输入金额（元），提交后由老板或财务审核。审核通过前金额会被冻结。", color = p.muted, fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                    XxTextField(value = amountText, onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } }, label = "提现金额（元）", placeholder = "例如 50", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Spacer(Modifier.height(9.dp))
                    XxButton("提交提现申请", {
                        val yuan = amountText.toDoubleOrNull()
                        if (yuan == null || yuan <= 0) { controller.toast("请输入有效的提现金额"); return@XxButton }
                        val cents = (yuan * 100).toLong()
                        if (cents > d.wallet.availableCents) { controller.toast("可提现余额不足"); return@XxButton }
                        busy = true
                        scope.launch { try { controller.api.post("/api/v1/staff/withdrawals", JSONObject().put("amountCents", cents).put("accountLabel", "默认结算账户")); controller.toast("提现申请已提交，等待审核"); amountText = ""; reload++ } catch (e: Exception) { controller.toast(e.message ?: "提交失败") } finally { busy = false } }
                    }, loading = busy, modifier = Modifier.fillMaxWidth())
                }
                SectionHeader("提现记录", "审核通过后按公司结算方式打款", modifier = Modifier.padding(horizontal = 18.dp).padding(top = 18.dp, bottom = 8.dp))
                Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.withdrawals.isEmpty()) XxCard(padding = 14.dp) { Text("还没有提现记录", color = p.muted, fontSize = 13.sp) }
                    d.withdrawals.forEach { w ->
                        XxCard(padding = 13.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text("提现 ${money(w.amountCents)}", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text("${formatDateTime(w.createdAt)} · ${w.accountLabel}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp)) }
                                Pill(statusLabel(w.status), background = statusTint(w.status), foreground = p.text)
                            }
                        }
                    }
                }
                SectionHeader("收益流水", "来自已完成订单的陪玩收益与提现", modifier = Modifier.padding(horizontal = 18.dp).padding(top = 18.dp, bottom = 8.dp))
                Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.ledger.isEmpty()) XxCard(padding = 14.dp) { Text("完成订单后会生成收益流水", color = p.muted, fontSize = 13.sp) }
                    d.ledger.forEach { e ->
                        XxCard(padding = 13.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(if (e.type == "PLAYER_INCOME") "陪玩收益" else if (e.type == "WITHDRAW") "提现" else if (e.type == "WITHDRAW_REFUND") "提现退回" else e.type, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(e.memo.ifBlank { formatDateTime(e.createdAt) }, color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp)) }
                                Text((if (e.amountCents >= 0) "+" else "") + money(e.amountCents), color = if (e.amountCents >= 0) p.success else p.warning, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun statusLabel(status: String): String = when (status) {
    "PENDING_REVIEW" -> "待审核"; "SUCCEEDED" -> "已到账"; "REJECTED" -> "已驳回"; "FAILED" -> "失败"; "PROCESSING" -> "处理中"; else -> status
}

@Composable
private fun statusTint(status: String): Color {
    val p = LocalXxPalette.current
    return when (status) {
        "PENDING_REVIEW", "PROCESSING" -> p.warning.copy(alpha = 0.16f)
        "SUCCEEDED" -> p.success.copy(alpha = 0.15f)
        else -> p.danger.copy(alpha = 0.14f)
    }
}

@Composable
fun AssignPlayerScreen(controller: MerchantController, orderId: String) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var order by remember { mutableStateOf<OrderInfo?>(null) }
    var players by remember { mutableStateOf<List<StaffPlayer>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try {
            order = OrderInfo.parse(controller.api.get("/api/v1/staff/orders/$orderId"))
            players = controller.api.getArray("/api/v1/staff/players").objects().map(StaffPlayer::parse)
            error = null
        } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("指派陪玩师", onBack = { controller.back() }, subtitle = order?.let { "${it.orderNo} · ${it.title}" } ?: "选择接单的陪玩师")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            if (order?.status != "PAID_WAITING_DISPATCH" && order != null) {
                XxCard(Modifier.padding(top = 8.dp), padding = 14.dp, color = p.warning.copy(alpha = 0.12f)) {
                    Text("当前订单状态为「${order!!.statusLabel}」，只有待派单订单可以指派陪玩师。", color = p.text, fontSize = 13.sp, lineHeight = 20.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                players.isEmpty() -> EmptyState("还没有陪玩师", "请先在“员工与陪玩师”里生成邀请码，让陪玩师加入公司。")
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    players.forEach { pl ->
                        XxCard(padding = 14.dp, onClick = {
                            if (busyId != null || order?.status != "PAID_WAITING_DISPATCH") return@XxCard
                            busyId = pl.userId
                            scope.launch {
                                try {
                                    controller.api.post("/api/v1/staff/orders/$orderId/assign", JSONObject().put("playerUserId", pl.userId).put("note", ""))
                                    controller.toast("已指派给 ${pl.displayName}，等待对方接单")
                                    controller.refreshTick++
                                    controller.back()
                                } catch (e: Exception) { controller.toast(e.message ?: "指派失败") } finally { busyId = null }
                            }
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Avatar(pl.displayName, pl.avatarUrl, 44.dp)
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(pl.displayName, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                        Spacer(Modifier.width(7.dp))
                                        Pill(if (pl.online) "在线" else "离线", background = if (pl.online) p.success.copy(alpha = 0.15f) else p.surfaceAlt, foreground = if (pl.online) p.success else p.muted)
                                    }
                                    Text("★ ${"%.1f".format(pl.rating)} · 已完成 ${pl.completedCount} 单 · 待结算 ${money(pl.pendingCents)}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                                    Text(pl.tags.joinToString(" · ").ifBlank { "暂未填写技能标签" }, color = p.secondary, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                                }
                                if (busyId == pl.userId) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), color = p.primary, strokeWidth = 2.dp)
                                else Text("指派 ›", color = p.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
