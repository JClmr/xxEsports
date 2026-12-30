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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.view.WindowCompat
import jclm.sjz.xx.core.data.ApiException
import jclm.sjz.xx.core.data.XxCore
import jclm.sjz.xx.core.model.AuthConfig
import jclm.sjz.xx.core.model.MeInfo
import jclm.sjz.xx.core.model.objects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape

data class ClientRoute(val key: String, val arg: String? = null, val arg2: String? = null, val arg3: String? = null)

class ClientController(context: android.content.Context) {
    val api = XxCore.api
    var booting by mutableStateOf(true)
    var loggedIn by mutableStateOf(api.isLoggedIn)
    var config by mutableStateOf(AuthConfig())
    var me by mutableStateOf<MeInfo?>(null)
    var refreshTick by mutableIntStateOf(0)
    var message by mutableStateOf<String?>(null)
    val backStack = mutableStateListOf(ClientRoute("home"))
    val route: ClientRoute get() = backStack.last()

    fun navigate(route: ClientRoute) { backStack.add(route) }
    fun replace(route: ClientRoute) { while (backStack.size > 1) backStack.removeAt(backStack.lastIndex); backStack[backStack.lastIndex] = route }
    fun resetTo(route: ClientRoute) { backStack.clear(); backStack.add(route) }
    fun back(): Boolean { if (backStack.size > 1) { backStack.removeAt(backStack.lastIndex); return true }; return false }
    fun toast(text: String) { message = text }

    suspend fun boot() {
        try {
            config = AuthConfig.parse(api.config())
            if (api.isLoggedIn) {
                loggedIn = true
                loadMe()
            } else {
                loggedIn = false
                resetTo(ClientRoute("login"))
            }
        } catch (e: Exception) {
            if (!api.isLoggedIn) resetTo(ClientRoute("login"))
            toast(e.message ?: "暂时无法连接服务器")
        } finally {
            booting = false
        }
    }

    suspend fun loadMe() {
        try { me = MeInfo.parse(api.get("/api/v1/me")) } catch (_: Exception) { }
    }

    suspend fun afterLogin() {
        loggedIn = true
        loadMe()
        resetTo(ClientRoute("home"))
    }

    suspend fun logout() {
        api.logout()
        me = null
        loggedIn = false
        resetTo(ClientRoute("login"))
    }
}

@Composable
fun ClientApp() {
    val context = LocalContext.current
    val controller = remember { ClientController(context.applicationContext) }
    val p = LocalXxPalette.current
    val snackbar = remember { SnackbarHostState() }
    // 登录页顶部是深色渐变，状态栏图标得用浅色；进了浅色主界面再换回深色
    val activity = context as? android.app.Activity
    val darkStatusIcons = controller.loggedIn && !controller.booting
    SideEffect {
        activity?.window?.let { w ->
            WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightStatusBars = darkStatusIcons
        }
    }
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
        controller.message?.let {
            snackbar.showSnackbar(it)
            controller.message = null
        }
    }
    BackHandler(enabled = controller.backStack.size > 1) { controller.back() }

    Box(Modifier.fillMaxSize().background(p.background)) {
        when {
            controller.booting -> SplashScreen()
            !controller.loggedIn -> LoginScreen(controller)
            controller.route.key in listOf("home", "orders", "messages", "profile") -> MainTabs(controller)
            controller.route.key == "products" -> ProductsScreen(controller, controller.route.arg.orEmpty(), controller.route.arg2, controller.route.arg3)
            controller.route.key == "product" -> ProductDetailScreen(controller, controller.route.arg.orEmpty())
            controller.route.key == "checkout" -> CheckoutScreen(controller, controller.route.arg.orEmpty(), controller.route.arg2.orEmpty())
            controller.route.key == "order" -> OrderDetailScreen(controller, controller.route.arg.orEmpty())
            controller.route.key == "chat" -> ChatScreen(controller, controller.route.arg.orEmpty())
            controller.route.key == "announcement" -> AnnouncementDetailScreen(controller, controller.route.arg.orEmpty())
            controller.route.key == "brand" -> BrandScreen(controller)
            controller.route.key == "announcements" -> AnnouncementsScreen(controller)
            controller.route.key == "wallet" -> WalletScreen(controller)
            controller.route.key == "favorites" -> FavoritesScreen(controller)
            controller.route.key == "privacy" -> PrivacyScreen(controller)
            controller.route.key == "login" -> LoginScreen(controller)
            else -> MainTabs(controller)
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 104.dp))
    }
}

@Composable
private fun SplashScreen() {
    val p = LocalXxPalette.current
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.primary, Color(0xFFF4B94E)))).statusBarsPadding(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandGlyph(modifier = Modifier.size(88.dp), light = true)
            Spacer(Modifier.height(18.dp))
            Text("XX电竞", color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 38.sp)
            Text("把每一局，打成值得回味的主场", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
fun BrandGlyph(modifier: Modifier = Modifier, light: Boolean = false) {
    val p = LocalXxPalette.current
    Box(modifier.clip(RoundedCornerShape(28)).background(if (light) Color.White.copy(alpha = 0.18f) else p.primary), contentAlignment = Alignment.Center) {
        Text("X", color = if (light) Color.White else p.onPrimary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 42.sp)
        Box(Modifier.align(Alignment.TopEnd).padding(13.dp).size(9.dp).clip(CircleShape).background(if (light) p.secondary else p.secondary))
    }
}

@Composable
private fun LoginScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("demo@qq.com") }
    var code by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cooldown by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(controller.config) { hint = null }
    LaunchedEffect(cooldown) { if (cooldown > 0) { delay(1000); cooldown -= 1 } }
    val quickAccounts = listOf("demo@qq.com" to "客户", "owner@qq.com" to "老板", "service@qq.com" to "客服", "player1@qq.com" to "陪玩师")
    val validEmail = Regex("^[A-Za-z0-9._%+-]+@(qq\\.com|foxmail\\.com)$").matches(email.trim())

    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        LoginBackdrop(backdrop, workbench = false)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
            // 品牌区直接坐在整屏渐变上，不再自带一块 290dp 的硬底板
            Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandGlyph(modifier = Modifier.size(46.dp), light = true)
                    Spacer(Modifier.width(12.dp))
                    Text("XX / ESPORTS", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, letterSpacing = 2.sp)
                }
                Text("把下一局，\n打成主场。", color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 43.sp, modifier = Modifier.padding(top = 18.dp))
                Text(controller.config.tagline.ifBlank { "实名陪玩 · 担保交易 · 过程有据" }, color = Color.White.copy(alpha = 0.78f), fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
            }
            Spacer(Modifier.height(22.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).glassPanel(
                backdrop = if (Build.VERSION.SDK_INT >= 33) backdrop else null,
                shape = GlassShape(30.dp),
                style = GlassDefaults.style(false),
                material = GlassMaterials.puredThinGlass(false),
                stroke = GlassEdgeStrokes.forTheme(false),
                fallback = Modifier.background(p.surface.copy(alpha = 0.94f)),
            ),
        ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 22.dp)) {
            Text("QQ 邮箱登录 / 注册", style = MaterialTheme.typography.headlineMedium, color = p.text)
            Text("无需密码，验证码登录；未注册邮箱会自动创建账号。", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            XxTextField(
                value = email, onValueChange = { email = it; error = null }, label = "QQ 邮箱", placeholder = "name@qq.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), leadingIcon = Icons.Default.Email,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                XxTextField(
                    value = code, onValueChange = { v -> code = v.filter { it.isDigit() }.take(6); error = null }, label = "验证码",
                    placeholder = "6 位数字", modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.width(10.dp))
                XxButton(
                    text = if (cooldown > 0) "${cooldown}s" else "获取验证码",
                    onClick = {
                        if (!validEmail) { error = "请输入 @qq.com 或 @foxmail.com 邮箱"; return@XxButton }
                        sending = true; error = null
                        scope.launch {
                            try {
                                val r = controller.api.sendCode(email.trim())
                                cooldown = r.optInt("cooldownSeconds", 60)
                                val dev = r.optString("devCode")
                                if (dev.isNotBlank()) { code = dev; hint = if (controller.api.demoMode) "演示环境：验证码已自动填入（$dev），不用等邮件。" else "试用环境：验证码已自动填入（$dev），正式环境将发送到 QQ 邮箱。" }
                                else hint = "验证码已发送，请查收 QQ 邮箱，10 分钟内有效。"
                            } catch (e: Exception) { error = e.message ?: "发送失败" } finally { sending = false }
                        }
                    },
                    enabled = cooldown == 0 && !sending, loading = sending, style = XxButtonStyle.Soft, compact = true,
                    modifier = Modifier.width(124.dp),
                )
            }
            hint?.let { Text(it, color = p.success, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp)) }
            if (controller.config.devOtpEnabled) {
                Text("试用账号（点击填入）", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickAccounts.forEach { (account, role) ->
                        Pill("$role · ${account.substringBefore("@")}", Modifier.clip(RoundedCornerShape(50)).clickable { email = account; error = null }, p.surfaceAlt, p.text)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { agreed = !agreed }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = agreed, onCheckedChange = { agreed = it }, colors = CheckboxDefaults.colors(checkedColor = p.primary, uncheckedColor = p.muted))
                Text("我已阅读并同意《用户协议》《隐私政策》，且确认已满 18 周岁", color = p.text, fontSize = 12.sp, lineHeight = 18.sp)
            }
            error?.let { Text(it, color = p.danger, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(12.dp))
            XxButton(
                text = "登录 / 注册", onClick = {
                    when {
                        !validEmail -> error = "请输入正确的 QQ 邮箱或 Foxmail 邮箱"
                        code.length != 6 -> error = "请输入 6 位验证码"
                        !agreed -> error = "请先阅读协议并确认已满 18 周岁"
                        else -> {
                            verifying = true; error = null
                            scope.launch {
                                try {
                                    val session = controller.api.verify(email.trim(), code.trim())
                                    if (!session.user.ageConfirmed) { try { controller.api.post("/api/v1/me/age-confirm") } catch (_: Exception) { } }
                                    controller.toast("欢迎回来，${session.user.nickname}")
                                    controller.afterLogin()
                                } catch (e: Exception) { error = e.message ?: "登录失败" } finally { verifying = false }
                            }
                        }
                    }
                },
                loading = verifying, modifier = Modifier.fillMaxWidth(),
            )
        }
        }
        Text("员工请使用「XX电竞工作台」登录，本客户端仅面向客户。", color = p.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 14.dp, bottom = 22.dp))
        }
    }
}

@Composable
private fun MainTabs(controller: ClientController) {
    val p = LocalXxPalette.current
    val selected = listOf("home", "orders", "messages", "profile").indexOf(controller.route.key).coerceAtLeast(0)
    var orderBadge by remember { mutableIntStateOf(0) }
    var messageBadge by remember { mutableIntStateOf(0) }
    LaunchedEffect(controller.route.key, controller.refreshTick) {
        try {
            val orders = controller.api.getArray("/api/v1/orders").objects()
            orderBadge = orders.count { it.optString("status") in listOf("PENDING_PAYMENT", "PENDING_ACCEPTANCE") }
            val convs = controller.api.getArray("/api/v1/conversations").objects()
            messageBadge = convs.sumOf { it.optInt("unreadCount") }
        } catch (_: Exception) { }
    }
    val items = listOf(
        GlassNavigationItem(icon = Icons.Default.Home, label = "首页"),
        GlassNavigationItem(icon = Icons.Default.List, label = "订单", badge = if (orderBadge > 0) { { NavBadge(orderBadge) } } else null),
        GlassNavigationItem(icon = Icons.Default.Notifications, label = "消息", badge = if (messageBadge > 0) { { NavBadge(messageBadge) } } else null),
        GlassNavigationItem(icon = Icons.Default.Person, label = "我的"),
    )
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize().background(p.background)) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(p.background)) {
            Box(Modifier.fillMaxSize().padding(bottom = 92.dp)) {
                when (controller.route.key) {
                    "home" -> HomeScreen(controller)
                    "orders" -> OrdersScreen(controller)
                    "messages" -> MessagesScreen(controller)
                    "profile" -> ProfileScreen(controller)
                }
            }
            Box(Modifier.align(Alignment.BottomStart).offset(x = 14.dp, y = 50.dp).size(112.dp).clip(CircleShape).background(p.primary.copy(alpha = 0.36f)))
            Box(Modifier.align(Alignment.BottomEnd).offset(x = (-12).dp, y = 52.dp).size(132.dp).clip(CircleShape).background(p.secondary.copy(alpha = 0.48f)))
        }
        GlassNavigationBar(
            items = items, selectedIndex = selected,
            onSelect = { index -> controller.resetTo(ClientRoute(listOf("home", "orders", "messages", "profile")[index])) },
            backdrop = if (Build.VERSION.SDK_INT >= 33) backdrop else null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp),
            selectedColor = p.primary, unselectedColor = p.muted,
            indicatorColor = p.primary.copy(alpha = 0.16f), indicatorPressedColor = p.primary.copy(alpha = 0.26f),
        )
    }
}
