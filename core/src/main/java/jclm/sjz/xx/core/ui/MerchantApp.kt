package jclm.sjz.xx.core.ui

import android.os.Build
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import jclm.sjz.xx.core.data.XxCore
import jclm.sjz.xx.core.model.AppNotification
import jclm.sjz.xx.core.model.AuthConfig
import jclm.sjz.xx.core.model.ChatMessage
import jclm.sjz.xx.core.model.ConversationInfo
import jclm.sjz.xx.core.model.MeInfo
import jclm.sjz.xx.core.model.OrderInfo
import jclm.sjz.xx.core.model.objects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape

data class MerchantRoute(val key: String, val arg: String? = null)

class MerchantController(context: android.content.Context) {
    val api = XxCore.api
    var booting by mutableStateOf(true)
    var loggedIn by mutableStateOf(false)
    var config by mutableStateOf(AuthConfig())
    var me by mutableStateOf<MeInfo?>(null)
    var refreshTick by mutableIntStateOf(0)
    var message by mutableStateOf<String?>(null)
    val backStack = mutableStateListOf(MerchantRoute("login"))
    val route: MerchantRoute get() = backStack.last()
    val role: String get() = me?.staff?.role ?: ""

    fun navigate(route: MerchantRoute) { backStack.add(route) }
    fun resetTo(route: MerchantRoute) { backStack.clear(); backStack.add(route) }
    fun back(): Boolean { if (backStack.size > 1) { backStack.removeAt(backStack.lastIndex); return true }; return false }
    fun toast(text: String) { message = text }
    fun homeRoute(): MerchantRoute = if (role == "PLAYER") MerchantRoute("offers") else MerchantRoute("dashboard")

    suspend fun boot() {
        try {
            config = AuthConfig.parse(api.config())
            if (api.isLoggedIn) {
                me = MeInfo.parse(api.get("/api/v1/me"))
                if (me?.staff == null) { api.logout(); loggedIn = false; resetTo(MerchantRoute("login")) }
                else { loggedIn = true; resetTo(homeRoute()) }
            } else resetTo(MerchantRoute("login"))
        } catch (e: Exception) {
            if (!api.isLoggedIn) resetTo(MerchantRoute("login"))
            toast(e.message ?: "暂时无法连接服务器")
        } finally { booting = false }
    }

    suspend fun completeLogin(inviteCode: String): String? {
        try {
            me = MeInfo.parse(api.get("/api/v1/me"))
            if (me?.staff == null && inviteCode.isNotBlank()) {
                try {
                    api.post("/api/v1/staff/accept-invite", JSONObject().put("code", inviteCode.trim()))
                    me = MeInfo.parse(api.get("/api/v1/me"))
                } catch (e: Exception) {
                    api.logout(); me = null; loggedIn = false
                    return e.message ?: "邀请码无效或已过期"
                }
            }
            if (me?.staff == null) {
                api.logout(); me = null; loggedIn = false
                return "该邮箱还不是公司成员，请输入老板提供的邀请码后再登录"
            }
            loggedIn = true
            resetTo(homeRoute())
            return null
        } catch (e: Exception) {
            return e.message ?: "登录失败"
        }
    }

    suspend fun reloadMe() {
        try { me = MeInfo.parse(api.get("/api/v1/me")) } catch (_: Exception) { }
    }

    suspend fun logout() {
        api.logout(); me = null; loggedIn = false; resetTo(MerchantRoute("login"))
    }
}

fun roleLabel(role: String?): String = when (role) {
    "OWNER" -> "老板"; "MANAGER" -> "店长"; "DISPATCHER" -> "客服 / 派单"; "FINANCE" -> "财务"; "PLAYER" -> "陪玩师"; else -> "访客"
}

@Composable
fun MerchantApp() {
    val context = LocalContext.current
    val controller = remember { MerchantController(context.applicationContext) }
    val p = LocalXxPalette.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { controller.boot() }
    LaunchedEffect(controller.loggedIn) {
        if (controller.loggedIn) controller.api.connectRealtime { controller.refreshTick++ }
        else controller.api.disconnectRealtime()
    }
    DisposableEffect(Unit) { onDispose { controller.api.disconnectRealtime() } }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                controller.refreshTick++
                if (controller.loggedIn) controller.api.connectRealtime { controller.refreshTick++ }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(controller.message) {
        controller.message?.let { snackbar.showSnackbar(it); controller.message = null }
    }
    BackHandler(enabled = controller.backStack.size > 1) { controller.back() }
    Box(Modifier.fillMaxSize().background(p.background)) {
        val route = controller.route
        when {
            controller.booting -> MerchantSplash()
            !controller.loggedIn -> MerchantLoginScreen(controller)
            route.key in listOf("dashboard", "orders", "products", "offers", "player-orders", "earnings", "profile") -> MerchantTabs(controller)
            route.key == "order" -> MerchantOrderDetailScreen(controller, route.arg.orEmpty())
            route.key == "product-edit" -> ProductEditScreen(controller, route.arg.orEmpty())
            route.key == "assign" -> AssignPlayerScreen(controller, route.arg.orEmpty())
            route.key == "finance" -> FinanceScreen(controller)
            route.key == "staff" -> StaffScreen(controller)
            route.key == "announcements-manage" -> AnnouncementManageScreen(controller)
            route.key == "messages" -> MerchantMessagesScreen(controller)
            route.key == "chat" -> MerchantChatScreen(controller, route.arg.orEmpty())
            else -> MerchantTabs(controller)
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 104.dp))
    }
}

@Composable
private fun MerchantSplash() {
    val p = LocalXxPalette.current
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.heroStart, p.primary.copy(alpha = 0.4f)))).statusBarsPadding(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)).background(p.primary), contentAlignment = Alignment.Center) {
                Text("X", color = p.onPrimary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 38.sp)
            }
            Spacer(Modifier.height(16.dp))
            Text("XX电竞工作台", color = p.text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp)
            Text("把每一单，稳稳落地。", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
        }
    }
}

@Composable
private fun MerchantLoginScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("owner@qq.com") }
    var code by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var bootstrapCode by remember { mutableStateOf("") }
    var showMore by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(0) }
    var sending by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(cooldown) { if (cooldown > 0) { delay(1000); cooldown -= 1 } }
    val accounts = listOf("owner@qq.com" to "老板", "manager@qq.com" to "店长", "service@qq.com" to "客服", "finance@qq.com" to "财务", "player1@qq.com" to "陪玩师")
    val validEmail = Regex("^[A-Za-z0-9._%+-]+@(qq\\.com|foxmail\\.com)$").matches(email.trim())
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        LoginBackdrop(backdrop, workbench = true)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
            // 墨蓝到墨绿的渐变一路铺到底，品牌文字直接落在上面
            Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(p.primary), contentAlignment = Alignment.Center) { Text("X", color = p.onPrimary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp) }
                    Spacer(Modifier.width(12.dp))
                    Text("XX / WORKBENCH", color = p.muted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
                Text("把每一单，\n稳稳落地。", color = p.text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 43.sp, modifier = Modifier.padding(top = 12.dp))
                Text("XX电竞公司内部工作台 · 仅限公司成员使用", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
            Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).glassPanel(
                backdrop = if (Build.VERSION.SDK_INT >= 33) backdrop else null,
                shape = GlassShape(30.dp),
                style = GlassDefaults.style(true),
                material = GlassMaterials.puredThinGlass(true),
                stroke = GlassEdgeStrokes.forTheme(true),
                fallback = Modifier.background(p.surface.copy(alpha = 0.94f)),
            ),
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 16.dp)) {
                Text("成员登录", color = p.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("使用 QQ 邮箱验证码登录。新成员请输入老板提供的邀请码；首次部署老板可展开填写一次性 bootstrap code。", color = p.muted, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 5.dp, bottom = 12.dp))
                XxTextField(value = email, onValueChange = { email = it; error = null }, label = "成员 QQ 邮箱", placeholder = "name@qq.com", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), leadingIcon = Icons.Default.Email)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    XxTextField(value = code, onValueChange = { code = it.filter { c -> c.isDigit() }.take(6); error = null }, label = "验证码", placeholder = "6 位数字", modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    Spacer(Modifier.width(8.dp))
                    XxButton(if (cooldown > 0) "${cooldown}s" else "获取验证码", {
                        if (!validEmail) { error = "请输入正确的 QQ 邮箱或 Foxmail 邮箱"; return@XxButton }
                        sending = true; error = null
                        scope.launch {
                            try {
                                val r = controller.api.sendCode(email.trim())
                                cooldown = r.optInt("cooldownSeconds", 60)
                                val dev = r.optString("devCode")
                                if (dev.isNotBlank()) { code = dev; hint = if (controller.api.demoMode) "演示环境：验证码已填入（$dev），不用等邮件" else "试用环境：验证码已填入（$dev）" } else hint = "验证码已发送到 QQ 邮箱"
                            } catch (e: Exception) { error = e.message ?: "发送失败" } finally { sending = false }
                        }
                    }, enabled = cooldown == 0 && !sending, loading = sending, style = XxButtonStyle.Soft, compact = true, modifier = Modifier.width(122.dp))
                }
                hint?.let { Text(it, color = p.success, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                XxTextField(value = inviteCode, onValueChange = { inviteCode = it.uppercase().take(12) }, label = "邀请码（新成员填写，已是成员可留空）", placeholder = "例如 K7M2QX9P", modifier = Modifier.padding(top = 10.dp))
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).clickable { showMore = !showMore }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (showMore) "收起首次部署选项" else "首次部署 / 老板认领？", color = p.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (showMore) {
                    XxTextField(value = bootstrapCode, onValueChange = { bootstrapCode = it }, label = "一次性 Bootstrap Code（仅首次老板认领）", placeholder = "服务器 .env 中的一次性 code")
                }
                if (controller.config.devOtpEnabled) {
                    Text("试用成员（点击填入）", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        accounts.forEach { (account, label) -> Pill("$label · ${account.substringBefore("@")}", Modifier.clip(RoundedCornerShape(50)).clickable { email = account; error = null }, p.surfaceAlt, p.text) }
                    }
                }
                error?.let { Text(it, color = p.danger, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp)) }
                Spacer(Modifier.height(14.dp))
                XxButton("进入工作台", {
                    when {
                        !validEmail -> error = "请输入正确的 QQ 邮箱或 Foxmail 邮箱"
                        code.length != 6 -> error = "请输入 6 位验证码"
                        else -> {
                            verifying = true; error = null
                            scope.launch {
                                try {
                                    controller.api.verify(email.trim(), code.trim(), inviteCode.takeIf { it.isNotBlank() }, bootstrapCode.takeIf { it.isNotBlank() })
                                    val msg = controller.completeLogin(inviteCode)
                                    if (msg != null) error = msg else controller.toast("欢迎，${controller.me?.staff?.displayName ?: "成员"}")
                                } catch (e: Exception) { error = e.message ?: "登录失败" } finally { verifying = false }
                            }
                        }
                    }
                }, loading = verifying, modifier = Modifier.fillMaxWidth())
            }
        }
        Text("XX电竞单公司自营系统 · 仅公司员工使用", color = p.muted, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 18.dp), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MerchantTabs(controller: MerchantController) {
    val p = LocalXxPalette.current
    val playerMode = controller.role == "PLAYER"
    val keys = if (playerMode) listOf("offers", "player-orders", "earnings", "profile") else listOf("dashboard", "orders", "products", "profile")
    val selected = keys.indexOf(controller.route.key).coerceAtLeast(0)
    val items = if (playerMode) listOf(
        GlassNavigationItem(icon = Icons.Default.Add, label = "接单"),
        GlassNavigationItem(icon = Icons.Default.List, label = "订单"),
        GlassNavigationItem(icon = Icons.Default.Star, label = "收益"),
        GlassNavigationItem(icon = Icons.Default.Person, label = "我的"),
    ) else listOf(
        GlassNavigationItem(icon = Icons.Default.Home, label = "工作台"),
        GlassNavigationItem(icon = Icons.Default.List, label = "订单"),
        GlassNavigationItem(icon = Icons.Default.ShoppingCart, label = "商品"),
        GlassNavigationItem(icon = Icons.Default.Person, label = "我的"),
    )
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize().background(p.background)) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(p.background)) {
            Box(Modifier.fillMaxSize().padding(bottom = 92.dp)) {
                when (controller.route.key) {
                    "dashboard" -> DashboardScreen(controller)
                    "orders" -> MerchantOrdersScreen(controller)
                    "products" -> ProductsManageScreen(controller)
                    "offers" -> OffersScreen(controller)
                    "player-orders" -> PlayerOrdersScreen(controller)
                    "earnings" -> EarningsScreen(controller)
                    "profile" -> MerchantProfileScreen(controller)
                }
            }
            Box(Modifier.align(Alignment.BottomStart).offset(x = 16.dp, y = 50.dp).size(110.dp).clip(CircleShape).background(p.primary.copy(alpha = 0.24f)))
            Box(Modifier.align(Alignment.BottomEnd).offset(x = (-14).dp, y = 52.dp).size(130.dp).clip(CircleShape).background(p.secondary.copy(alpha = 0.22f)))
        }
        GlassNavigationBar(
            items = items, selectedIndex = selected,
            onSelect = { index -> controller.resetTo(MerchantRoute(keys[index])) },
            backdrop = if (Build.VERSION.SDK_INT >= 33) backdrop else null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp),
            selectedColor = p.primary, unselectedColor = p.muted,
            indicatorColor = p.primary.copy(alpha = 0.18f), indicatorPressedColor = p.primary.copy(alpha = 0.28f),
        )
    }
}

@Composable
private fun MerchantProfileScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    val me = controller.me
    var showLogout by remember { mutableStateOf(false) }
    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false }, title = { Text("退出工作台？") }, text = { Text("退出后将停止接收当前账号的实时订单提醒。") },
            confirmButton = { TextButton(onClick = { showLogout = false; scope.launch { controller.logout() } }) { Text("退出", color = p.danger, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showLogout = false }) { Text("取消", color = p.muted) } },
            containerColor = p.surface,
        )
    }
    Column(Modifier.fillMaxSize().background(p.background).verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("我的", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text)
                Text("账号、收益与公司内部管理", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            IconButton(onClick = { scope.launch { controller.reloadMe(); controller.refreshTick++ } }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        if (me == null) {
            LoadingBox()
        } else {
            val staff = me.staff
            XxCard(Modifier.padding(horizontal = 18.dp), color = p.surface, padding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(58.dp).clip(CircleShape).background(p.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Text((staff?.displayName ?: me.user.nickname).take(1), color = p.primary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 25.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(staff?.displayName ?: me.user.nickname, color = p.text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        Text("${roleLabel(staff?.role)} · ${me.user.email}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                    Pill(if (staff?.online == true) "在线" else "离线", background = if (staff?.online == true) p.success.copy(alpha = 0.16f) else p.surfaceAlt, foreground = if (staff?.online == true) p.success else p.muted)
                }
                if (staff?.role == "PLAYER") {
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("接单状态", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("在线后会收到广播抢单提醒；休息中不会收到新 offer。", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                        XxSwitch(checked = staff.online, onCheckedChange = { value ->
                            scope.launch { try { controller.api.patch("/api/v1/staff/players/me", JSONObject().put("online", value)); controller.reloadMe(); controller.refreshTick++; controller.toast(if (value) "已上线，开始接单" else "已切换为休息状态") } catch (e: Exception) { controller.toast(e.message ?: "切换失败") } }
                        })
                    }
                    Text(staff.tags.joinToString(" · ").ifBlank { "还没有技能标签，请联系店长完善擅长游戏。" }, color = p.secondary, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                } else {
                    Text("${staff?.tags?.joinToString(" · ").orEmpty().ifBlank { "XX电竞内部成员" }}", color = p.secondary, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileStat("待结算", money(me.wallet.pendingCents), Modifier.weight(1f))
                        ProfileStat("可提现", money(me.wallet.availableCents), Modifier.weight(1f))
                    }
                }
            }
            XxCard(Modifier.padding(horizontal = 18.dp).padding(top = 14.dp), padding = 6.dp) {
                WorkMenu("消息中心", "订单会话与系统提醒", "讯") { controller.navigate(MerchantRoute("messages")) }
                if (staff?.role == "PLAYER") WorkMenu("我的收益", "收益流水、提现与到账记录", "¥") { controller.resetTo(MerchantRoute("earnings")) }
                if (staff?.role in listOf("OWNER", "FINANCE", "MANAGER")) WorkMenu("财务与提现", "收入、陪玩师收益与提现审核", "账") { controller.navigate(MerchantRoute("finance")) }
                if (staff?.role in listOf("OWNER", "MANAGER", "DISPATCHER", "FINANCE")) WorkMenu("员工与陪玩师", "成员、在线状态与邀请码", "人") { controller.navigate(MerchantRoute("staff")) }
                if (staff?.role in listOf("OWNER", "MANAGER")) WorkMenu("公告管理", "发布与归档公司公告", "告") { controller.navigate(MerchantRoute("announcements-manage")) }
            }
            XxCard(Modifier.padding(horizontal = 18.dp).padding(top = 12.dp), padding = 15.dp, color = p.surfaceAlt) {
                Text("关于工作台", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("XX电竞是单公司自营店，所有订单、商品和收益均归属同一家公司。老板/店长负责商品与成员，客服负责派单和沟通，陪玩师负责接单与履约，财务负责对账与提现审核。", color = p.muted, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
                Text("服务器 ${controller.api.baseUrl}", color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(16.dp))
            XxButton("退出登录", { showLogout = true }, style = XxButtonStyle.Secondary, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp))
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(p.surfaceAlt).padding(11.dp)) {
        Text(label, color = p.muted, fontSize = 10.sp)
        Text(value, color = p.text, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, fontSize = 18.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun WorkMenu(title: String, subtitle: String, glyph: String, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(p.surfaceAlt), contentAlignment = Alignment.Center) { Text(glyph, color = p.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Text("›", color = p.muted, fontSize = 21.sp)
    }
}

@Composable
fun MerchantMessagesScreen(controller: MerchantController) {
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
            else { notifications = controller.api.getArray("/api/v1/notifications").objects().map(AppNotification::parse); try { controller.api.post("/api/v1/notifications/read") } catch (_: Exception) { } }
            error = null
        } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("消息中心", onBack = { controller.back() }, subtitle = "订单会话、系统提醒与运营通知", actions = {
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        })
        Segmented(listOf("订单会话", "系统通知"), tab, { tab = it }, Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                tab == 0 && conversations.isEmpty() -> EmptyState("还没有订单会话", "客户在订单里发消息后，会出现在这里。")
                tab == 1 && notifications.isEmpty() -> EmptyState("还没有系统通知", "新订单、审核、提现与售后提醒会出现在这里。")
                tab == 0 -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    conversations.forEach { c ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).clickable { controller.navigate(MerchantRoute("chat", c.orderId)) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c.customerName, size = 42.dp)
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.customerName, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Text(relativeTime(c.lastMessageAt), color = p.muted, fontSize = 10.sp)
                                }
                                Text("${c.statusLabel} · ${c.title}", color = p.secondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.lastMessage, color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (c.unreadCount > 0) Pill(c.unreadCount.toString(), background = p.danger, foreground = Color.White)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    notifications.forEach { n ->
                        XxCard(onClick = { n.orderId?.let { controller.navigate(MerchantRoute("order", it)) } }, padding = 14.dp, color = if (n.read) p.surface else p.primary.copy(alpha = 0.08f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp).clip(CircleShape).background(p.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) { Text(if (n.type == "CHAT") "聊" else "单", color = p.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(n.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(n.body, color = p.muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                                Text(relativeTime(n.createdAt), color = p.muted, fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
    }
}

@Composable
private fun MerchantChatScreen(controller: MerchantController, orderId: String) {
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
    fun load() {
        scope.launch {
            try {
                order = OrderInfo.parse(controller.api.get("/api/v1/staff/orders/$orderId"))
                messages = controller.api.getArray("/api/v1/conversations/$orderId/messages").objects().map(ChatMessage::parse)
                try { controller.api.post("/api/v1/conversations/$orderId/read") } catch (_: Exception) { }
                error = null
            } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
        }
    }
    LaunchedEffect(orderId, reload, controller.refreshTick) { load() }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }
    val myId = controller.me?.user?.id
    fun send() {
        val text = input.trim(); if (text.isBlank() || sending) return
        sending = true
        scope.launch { try { controller.api.post("/api/v1/conversations/$orderId/messages", JSONObject().put("content", text)); input = ""; reload++; controller.refreshTick++ } catch (e: Exception) { controller.toast(e.message ?: "发送失败") } finally { sending = false } }
    }
    Column(Modifier.fillMaxSize().background(p.background).imePadding()) {
        XxTopBar(order?.customer?.nickname?.let { "与 $it 沟通" } ?: "订单沟通", onBack = { controller.back() }, subtitle = order?.let { "${it.orderNo} · ${it.statusLabel} · ${it.title}" } ?: "订单沟通", actions = {
            XxTextButton("订单", { controller.navigate(MerchantRoute("order", orderId)) })
        })
        when {
            loading && messages.isEmpty() -> LoadingBox(Modifier.weight(1f))
            error != null && messages.isEmpty() -> ErrorBox(error!!, { reload++ }, Modifier.weight(1f))
            messages.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("还没有消息。可以主动和客户确认游戏 ID、预约时间与服务要求。", color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center) }
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 8.dp)) {
                items(messages, key = { it.id }) { m ->
                    val mine = m.senderUserId == myId
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Column(Modifier.widthIn(max = 286.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                            if (!mine) Text(when (m.senderRole) { "CUSTOMER" -> order?.customer?.nickname ?: "客户"; "PLAYER" -> order?.assigneeName ?: "陪玩师"; else -> "成员" }, color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(start = 5.dp, bottom = 3.dp))
                            Column(Modifier.clip(RoundedCornerShape(18.dp)).background(if (mine) p.primary else p.surface).padding(11.dp)) {
                                if (m.content.isNotBlank()) Text(m.content, color = if (mine) p.onPrimary else p.text, fontSize = 14.sp, lineHeight = 21.sp)
                            }
                            Text(formatShortTime(m.createdAt), color = p.muted, fontSize = 9.sp, modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp))
                        }
                    }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("已接单，马上安排", "请提供游戏 ID 和区服", "服务已完成，请验收").forEach { quick -> Pill(quick, Modifier.clip(RoundedCornerShape(50)).clickable { input = quick }, p.surfaceAlt, p.text) }
        }
        Row(Modifier.fillMaxWidth().background(p.surface).navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            XxTextField(value = input, onValueChange = { input = it.take(1000) }, label = "回复客户…", modifier = Modifier.weight(1f), singleLine = false, minLines = 1)
            IconButton(onClick = { send() }, enabled = input.isNotBlank() && !sending) { Icon(Icons.Default.Send, contentDescription = "发送", tint = if (input.isNotBlank() && !sending) p.primary else p.muted) }
        }
    }
}
