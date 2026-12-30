package jclm.sjz.xx.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jclm.sjz.xx.core.model.LedgerEntry
import jclm.sjz.xx.core.model.MeInfo
import jclm.sjz.xx.core.model.PrivacyInfo
import jclm.sjz.xx.core.model.Product
import jclm.sjz.xx.core.model.WalletInfo
import jclm.sjz.xx.core.model.objects
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun ProfileScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var me by remember { mutableStateOf<MeInfo?>(controller.me) }
    var loading by remember { mutableStateOf(me == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var showLogout by remember { mutableStateOf(false) }
    LaunchedEffect(reload, controller.refreshTick) {
        try { me = MeInfo.parse(controller.api.get("/api/v1/me")); controller.me = me; error = null }
        catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("退出登录？") }, text = { Text("退出后需要重新使用 QQ 邮箱验证码登录。") },
            confirmButton = { TextButton(onClick = { showLogout = false; scope.launch { controller.logout() } }) { Text("退出", color = p.danger, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showLogout = false }) { Text("再待一会", color = p.muted) } },
            containerColor = p.surface,
        )
    }
    Column(Modifier.fillMaxSize().background(p.background).verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("我的", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text)
                Text("你的偏好、钱包与隐私设置", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        when {
            loading && me == null -> LoadingBox()
            error != null && me == null -> ErrorBox(error!!) { reload++ }
            me != null -> {
                val info = me!!
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary))).padding(19.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                                Text(info.user.nickname.take(1), color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 25.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(info.user.nickname, color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp)
                                Text(info.user.email, color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                            Pill(if (info.staff != null) "工作台员工" else "普通用户", background = Color.White.copy(alpha = 0.16f), foreground = Color.White)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f)).padding(12.dp)) {
                                Text("可用余额", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                Text(money(info.wallet.availableCents), color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, fontSize = 20.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f)).padding(12.dp)) {
                                Text("待结算", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                Text(money(info.wallet.pendingCents), color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, fontSize = 20.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                }
                XxCard(Modifier.padding(horizontal = 18.dp).padding(top = 14.dp), padding = 6.dp) {
                    MenuRow("钱包与明细", "余额、充值与账本记录", "¥") { controller.navigate(ClientRoute("wallet")) }
                    MenuRow("我的收藏", "想玩的服务，先收着", "♡") { controller.navigate(ClientRoute("favorites")) }
                    MenuRow("公司公告", "预约提醒、服务时间与活动", "告") { controller.navigate(ClientRoute("announcements")) }
                    MenuRow("品牌主页", "了解 XX电竞 的服务承诺", "X") { controller.navigate(ClientRoute("brand")) }
                }
                XxCard(Modifier.padding(horizontal = 18.dp).padding(top = 12.dp), padding = 6.dp) {
                    MenuRow("隐私与账号", "个性化推荐、营销通知与账号注销", "隐") { controller.navigate(ClientRoute("privacy")) }
                    MenuRow("员工入口", "客服、店长与陪玩师请使用工作台", "工") { controller.toast("请打开 XX电竞工作台 App 登录") }
                }
                XxCard(Modifier.padding(horizontal = 18.dp).padding(top = 12.dp), padding = 15.dp, color = p.secondary.copy(alpha = 0.15f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("已满 18 周岁确认", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(if (info.user.ageConfirmed) "已完成确认 · 可正常下单" else "下单前需要确认年龄", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                        Pill(if (info.user.ageConfirmed) "已完成" else "待确认", background = if (info.user.ageConfirmed) p.success.copy(alpha = 0.16f) else p.warning.copy(alpha = 0.18f), foreground = if (info.user.ageConfirmed) p.success else p.warning)
                    }
                }
                Spacer(Modifier.height(18.dp))
                XxButton("退出登录", { showLogout = true }, style = XxButtonStyle.Secondary, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp))
                Text("XX电竞 客户端 1.0.0 · 服务器 ${controller.api.baseUrl}", color = p.muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun MenuRow(title: String, subtitle: String, glyph: String, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(p.surfaceAlt), contentAlignment = Alignment.Center) {
            Text(glyph, color = p.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Text("›", color = p.muted, fontSize = 21.sp)
    }
}

@Composable
fun WalletScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var wallet by remember { mutableStateOf(WalletInfo()) }
    var ledger by remember { mutableStateOf<List<LedgerEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try {
            wallet = WalletInfo.parse(controller.api.get("/api/v1/wallet"))
            ledger = controller.api.getArray("/api/v1/wallet/ledger").objects().map(LedgerEntry::parse)
            error = null
        } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("钱包", onBack = { controller.back() }, subtitle = "余额仅用于 XX电竞 服务消费与退款")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary))).padding(20.dp)) {
                Column {
                    Text("可用余额", color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
                    Text(money(wallet.availableCents), color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, modifier = Modifier.padding(top = 4.dp))
                    Text("待结算 ${money(wallet.pendingCents)}", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            when {
                loading && ledger.isEmpty() -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                else -> {
                    if (wallet.mockRechargeEnabled) {
                        SectionHeader("模拟充值", "局域网试运行专用 · 不产生真实扣款", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            listOf(10_000 to "¥100", 50_000 to "¥500", 100_000 to "¥1000").forEach { (cents, label) ->
                                XxButton(label, {
                                    if (busy) return@XxButton
                                    busy = true
                                    scope.launch { try { controller.api.post("/api/v1/wallet/recharge", JSONObject().put("amountCents", cents)); controller.toast("模拟充值成功"); reload++ } catch (e: Exception) { controller.toast(e.message ?: "充值失败") } finally { busy = false } }
                                }, style = XxButtonStyle.Soft, compact = true, enabled = !busy, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    SectionHeader("账本明细", "每一笔余额变化都可追溯", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                    if (ledger.isEmpty()) {
                        XxCard(padding = 16.dp) { Text("还没有余额流水", color = p.muted, fontSize = 13.sp) }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            ledger.forEach { entry ->
                                XxCard(padding = 13.dp) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(ledgerLabel(entry.type), color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text(entry.memo.ifBlank { formatDateTime(entry.createdAt) }, color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text((if (entry.amountCents >= 0) "+" else "") + money(entry.amountCents), color = if (entry.amountCents >= 0) p.success else p.danger, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text("余额 ${money(entry.balanceAfterCents)}", color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun ledgerLabel(type: String): String = when (type) {
    "RECHARGE" -> "模拟充值"; "ORDER_PAYMENT" -> "订单支付"; "REFUND" -> "订单退款"; "PLAYER_INCOME" -> "陪玩师收益";
    "WITHDRAW" -> "提现申请"; "WITHDRAW_REFUND" -> "提现退回"; else -> type
}

@Composable
fun FavoritesScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Product>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { items = controller.api.getArray("/api/v1/favorites").objects().map(Product::parse); error = null }
        catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("我的收藏", onBack = { controller.back() }, subtitle = "把想玩的先收着，随时回来下单")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                items.isEmpty() -> EmptyState("还没有收藏", "在商品详情点一下心形，就能把喜欢的服务放在这里。", "去逛逛", { controller.resetTo(ClientRoute("home")) })
                else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEach { pr ->
                        XxCard(onClick = { controller.navigate(ClientRoute("product", pr.id)) }, padding = 10.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArtCover(pr.gameId, pr.title, Modifier.size(84.dp), pr.coverUrl, radius = 16.dp)
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(pr.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.Bottom) {
                                        PriceTag(pr.minPriceCents.toLong(), large = false)
                                        Spacer(Modifier.weight(1f))
                                        Text("取消收藏", color = p.muted, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                            scope.launch { try { controller.api.delete("/api/v1/favorites/${pr.id}"); items = items.filterNot { it.id == pr.id } } catch (e: Exception) { controller.toast(e.message ?: "操作失败") } }
                                        }.padding(6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun PrivacyScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var privacy by remember { mutableStateOf(PrivacyInfo()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var showDelete by remember { mutableStateOf(false) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { privacy = PrivacyInfo.parse(controller.api.get("/api/v1/me/privacy")); error = null }
        catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("确认注销账号？") },
            text = { Text("注销后邮箱、昵称、收藏和通知偏好将被清除或匿名化；存在进行中的订单时无法注销，未结算的售后与账务记录按最小限度保留。此操作不可撤销。") },
            confirmButton = { TextButton(onClick = {
                showDelete = false; busy = true
                scope.launch { try { controller.api.delete("/api/v1/me"); controller.toast("账号已注销"); controller.logout() } catch (e: Exception) { controller.toast(e.message ?: "注销失败") } finally { busy = false } }
            }) { Text("确认注销", color = p.danger, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消", color = p.muted) } },
            containerColor = p.surface,
        )
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("隐私与账号", onBack = { controller.back() }, subtitle = "你的数据，由你决定怎么用")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                else -> {
                    XxCard(padding = 15.dp) {
                        Text("隐私开关", color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        PrivacyToggle("个性化推荐", "关闭后只按上架时间、销量等非个性化因素排序，不再依据你的偏好推荐。", privacy.personalized) { value -> updatePrivacy(controller, scope, privacy, setPersonalized = value) { privacy = it } }
                        PrivacyToggle("营销消息", "默认关闭。开启后才会接收优惠与活动类通知；订单与客服消息不受影响。", privacy.marketing) { value -> updatePrivacy(controller, scope, privacy, setMarketing = value) { privacy = it } }
                    }
                    XxCard(Modifier.padding(top = 12.dp), padding = 15.dp, color = p.surfaceAlt) {
                        Text("我们如何保护你的信息", color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("• 仅收集登录邮箱、履约所需游戏信息与订单记录。\n• 商家端看到的邮箱、订单隐私信息均为脱敏结果。\n• 付款、退款与提现都会记入账本，历史流水不可篡改。\n• 聊天与履约凭证只对订单相关人员和授权客服开放。", color = p.text.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                    XxCard(Modifier.padding(top = 12.dp), padding = 15.dp) {
                        Text("账号注销", color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("注销前请确认没有进行中的订单、售后或未完成的服务。", color = p.muted, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 5.dp))
                        Spacer(Modifier.height(10.dp))
                        XxButton("申请注销账号", { showDelete = true }, style = XxButtonStyle.Danger, enabled = !busy, compact = true, modifier = Modifier.fillMaxWidth())
                    }
                    Text("《XX电竞隐私政策》\n我们不会向无关第三方出售你的个人信息。仅在实现订单履约、客服、支付、风控与法定义务所必需的范围内使用和保存数据。你可以通过本页开关管理个性化与营销偏好，或申请注销账号。", color = p.muted, fontSize = 12.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 18.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PrivacyToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalXxPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = p.muted, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
        }
        XxSwitch(checked = checked, onCheckedChange = onChange)
    }
}

private fun updatePrivacy(
    controller: ClientController, scope: kotlinx.coroutines.CoroutineScope, current: PrivacyInfo,
    setPersonalized: Boolean? = null, setMarketing: Boolean? = null, onResult: (PrivacyInfo) -> Unit,
) {
    val body = JSONObject()
    if (setPersonalized != null) body.put("personalized", setPersonalized)
    if (setMarketing != null) body.put("marketing", setMarketing)
    scope.launch {
        try { onResult(PrivacyInfo.parse(controller.api.patch("/api/v1/me/privacy", body))) }
        catch (e: Exception) { controller.toast(e.message ?: "设置失败") }
    }
}
