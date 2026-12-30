package jclm.sjz.xx.core.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jclm.sjz.xx.core.model.Announcement
import jclm.sjz.xx.core.model.HomeData
import jclm.sjz.xx.core.model.Product
import jclm.sjz.xx.core.model.ReviewInfo
import jclm.sjz.xx.core.model.objects
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Locale

@Composable
fun HomeScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<HomeData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var gameIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(reloadKey, controller.refreshTick) {
        loading = data == null
        try {
            data = HomeData.parse(controller.api.get("/api/v1/home"))
            error = null
        } catch (e: Exception) {
            if (data == null) error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }
    val d = data
    Column(Modifier.fillMaxSize().background(p.background).verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandGlyph(Modifier.size(42.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("XX电竞", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp, color = p.text)
                Text("把下一局，打成主场", color = p.muted, fontSize = 11.sp)
            }
            IconButton(onClick = { reloadKey++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
            IconButton(onClick = { controller.resetTo(ClientRoute("messages")) }) { Icon(Icons.Default.Notifications, contentDescription = "消息", tint = p.text) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(18.dp)).background(p.surface)
                .clickable { controller.navigate(ClientRoute("products")) }.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = p.muted, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(9.dp))
            Text("搜索护航、陪玩或商品标题", color = p.muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Pill("搜索", background = p.primary.copy(alpha = 0.12f), foreground = p.primary)
        }
        when {
            loading -> LoadingBox(Modifier.padding(top = 40.dp))
            error != null -> ErrorBox(error!!) { reloadKey++ }
            d != null -> {
                val hero = d.featured.firstOrNull()
                if (hero != null) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(238.dp).clip(RoundedCornerShape(28.dp))
                            .clickable { controller.navigate(ClientRoute("product", hero.id)) },
                    ) {
                        ArtCover(hero.gameId, hero.title, Modifier.matchParentSize(), hero.coverUrl, radius = 28.dp, showLabel = false)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)), startY = 120f)))
                        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                            Pill("本周主推 · ${hero.typeLabel}", background = Color.White.copy(alpha = 0.16f), foreground = Color.White)
                            Text(hero.title, color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 32.sp, modifier = Modifier.padding(top = 9.dp))
                            Text(hero.subtitle, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                            Row(Modifier.fillMaxWidth().padding(top = 11.dp), verticalAlignment = Alignment.Bottom) {
                                PriceTag(hero.minPriceCents.toLong(), color = Color.White, large = true)
                                Spacer(Modifier.weight(1f))
                                Box(Modifier.clip(RoundedCornerShape(50)).background(p.primary).padding(horizontal = 16.dp, vertical = 9.dp)) {
                                    Text("去看看", color = p.onPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
                if (d.announcements.isNotEmpty()) {
                    val a = d.announcements.first()
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(16.dp)).background(p.surfaceAlt)
                            .clickable { controller.navigate(ClientRoute("announcement", a.id)) }.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Pill("公告", background = p.primary, foreground = p.onPrimary)
                        Text(a.title, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp).weight(1f))
                        Text("›", color = p.muted, fontSize = 20.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    StatTile("在线陪玩师", "${d.onlinePlayers} 位", Modifier.weight(1f))
                    StatTile("已上架服务", "${d.activeProducts} 项", Modifier.weight(1f))
                    StatTile("已完成订单", "${d.completedOrders} 单", Modifier.weight(1f))
                }
                val gameOptions = listOf("全部") + d.games.map { it.name }
                Segmented(gameOptions, gameIndex.coerceIn(0, gameOptions.lastIndex), { gameIndex = it }, Modifier.padding(horizontal = 18.dp))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    d.categories.forEach { cat ->
                        val bg = if (cat.contains("陪玩")) p.secondary.copy(alpha = 0.18f) else p.primary.copy(alpha = 0.11f)
                        Row(
                            Modifier.clip(RoundedCornerShape(16.dp)).background(bg).clickable {
                                controller.navigate(ClientRoute("products", "", cat, if (gameIndex > 0) d.games[gameIndex - 1].id else null))
                            }.padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(cat.take(1), color = p.primary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Spacer(Modifier.width(7.dp))
                            Text(cat, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
                val shown = if (gameIndex <= 0) d.featured else d.featured.filter { it.gameId == d.games.getOrNull(gameIndex - 1)?.id }
                SectionHeader(
                    "店长推荐", if (gameIndex <= 0) "全店精选 · 过程留证 · 确认后结算" else "${d.games[gameIndex - 1].name} 精选服务",
                    "全部服务", { controller.navigate(ClientRoute("products", "", null, if (gameIndex > 0) d.games[gameIndex - 1].id else null)) },
                    Modifier.padding(horizontal = 18.dp).padding(top = 20.dp, bottom = 10.dp),
                )
                if (shown.isEmpty()) {
                    EmptyState("这个游戏的服务正在准备中", "可以看看其它游戏的推荐，或联系客服告诉我们你想要的服务。")
                } else {
                    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        shown.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { product ->
                                    ProductGridCard(product, Modifier.weight(1f)) { controller.navigate(ClientRoute("product", product.id)) }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                XxCard(
                    modifier = Modifier.padding(horizontal = 18.dp), onClick = { controller.navigate(ClientRoute("brand")) },
                    color = p.ink,
                ) {
                    Text("XX / ESPORTS", color = p.secondary, fontSize = 10.sp, letterSpacing = 2.sp)
                    Text("一家店，认真对待每一单。", color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 21.sp, modifier = Modifier.padding(top = 7.dp))
                    Text("实名陪玩师 · 担保交易 · 客服全程跟进", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(p.surface).padding(horizontal = 11.dp, vertical = 10.dp)) {
        Text(value, color = p.text, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, fontSize = 17.sp)
        Text(label, color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun ProductGridCard(product: Product, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(p.surface).clickable(onClick = onClick).padding(9.dp)) {
        Box {
            ArtCover(product.gameId, product.gameName, Modifier.fillMaxWidth().aspectRatio(1.06f), product.coverUrl, radius = 17.dp)
            Pill(product.typeLabel, Modifier.align(Alignment.TopStart).padding(8.dp), Color.White.copy(alpha = 0.9f), p.ink)
        }
        Text(product.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp, start = 2.dp, end = 2.dp))
        Text(product.subtitle.ifBlank { product.gameName + " · " + product.category }, color = p.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 2.dp, end = 2.dp, bottom = 3.dp), verticalAlignment = Alignment.Bottom) {
            PriceTag(product.minPriceCents.toLong(), large = false)
            Spacer(Modifier.weight(1f))
            Text("已售 ${product.salesCount} · ★ ${"%.1f".format(product.rating)}", color = p.muted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun ProductRowCard(product: Product, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.surface).clickable(onClick = onClick).padding(10.dp)) {
        ArtCover(product.gameId, product.gameName, Modifier.size(108.dp), product.coverUrl, radius = 17.dp)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f).padding(vertical = 3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(product.typeLabel, background = p.primary.copy(alpha = 0.11f), foreground = p.primary)
                Spacer(Modifier.width(6.dp))
                Text(product.gameName, color = p.muted, fontSize = 11.sp)
            }
            Text(product.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            Text(product.subtitle, color = p.muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
            Spacer(Modifier.weight(1f))
            Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.Bottom) {
                PriceTag(product.minPriceCents.toLong(), large = false)
                Spacer(Modifier.weight(1f))
                Text("★ ${"%.1f".format(product.rating)} · 已售 ${product.salesCount}", color = p.muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun ProductsScreen(controller: ClientController, initialQuery: String, category: String?, gameId: String?) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var draft by remember { mutableStateOf(initialQuery) }
    var applied by remember { mutableStateOf(initialQuery) }
    var sortIndex by remember { mutableIntStateOf(0) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val sortValues = listOf("recommend", "sales", "price_asc", "price_desc", "new")
    LaunchedEffect(reloadKey, controller.refreshTick, sortIndex) {
        loading = true
        try {
            val params = mutableListOf<String>()
            if (applied.isNotBlank()) params += "q=${URLEncoder.encode(applied.trim(), "UTF-8")}"
            if (!category.isNullOrBlank()) params += "category=${URLEncoder.encode(category, "UTF-8")}"
            if (!gameId.isNullOrBlank()) params += "gameId=${URLEncoder.encode(gameId, "UTF-8")}"
            params += "sort=${sortValues[sortIndex]}"
            products = controller.api.getArray("/api/v1/products?" + params.joinToString("&")).objects().map(Product::parse)
            error = null
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar(if (category.isNullOrBlank()) "全部服务" else category!!, onBack = { controller.back() }, subtitle = if (applied.isBlank()) "单公司自营 · 全部服务均由 XX电竞提供" else "搜索「$applied」")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                XxTextField(
                    value = draft, onValueChange = { draft = it }, label = "搜索服务", placeholder = "例如：哈弗币 / 陪玩 / 护航",
                    modifier = Modifier.weight(1f), leadingIcon = Icons.Default.Search,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    trailing = {
                        IconButton(onClick = { applied = draft; reloadKey++ }) { Icon(Icons.Default.Search, contentDescription = "搜索", tint = p.primary) }
                    },
                )
                Spacer(Modifier.width(8.dp))
                XxButton("搜索", { applied = draft; reloadKey++; focus.clearFocus() }, compact = true, modifier = Modifier.width(74.dp))
            }
            Spacer(Modifier.height(12.dp))
            Segmented(listOf("综合", "销量", "价格低", "价格高", "最新"), sortIndex, { sortIndex = it })
            Spacer(Modifier.height(14.dp))
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reloadKey++ }
                products.isEmpty() -> EmptyState("没有找到合适的服务", "换个关键词，或看看全部服务。", "清空筛选") { draft = ""; applied = ""; reloadKey++ }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        products.forEach { product -> ProductRowCard(product) { controller.navigate(ClientRoute("product", product.id)) } }
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
fun ProductDetailScreen(controller: ClientController, productId: String) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var product by remember { mutableStateOf<Product?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedSku by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(productId, reloadKey, controller.refreshTick) {
        try {
            val o = controller.api.get("/api/v1/products/$productId")
            product = Product.parse(o)
            if (selectedSku > (product?.skus?.size ?: 1) - 1) selectedSku = 0
            error = null
        } catch (e: Exception) { error = e.message ?: "商品加载失败" } finally { loading = false }
    }
    BackHandler(enabled = sheet) { sheet = false }
    Box(Modifier.fillMaxSize().background(p.background)) {
        when {
            loading -> Column(Modifier.fillMaxSize().statusBarsPadding()) { XxTopBar("服务详情", onBack = { controller.back() }); LoadingBox() }
            error != null || product == null -> Column(Modifier.fillMaxSize().statusBarsPadding()) { XxTopBar("服务详情", onBack = { controller.back() }); ErrorBox(error ?: "商品不存在") { reloadKey++ } }
            else -> {
                val pr = product!!
                val sku = pr.skus.getOrNull(selectedSku.coerceIn(0, (pr.skus.size - 1).coerceAtLeast(0)))
                val price = sku?.priceCents ?: pr.priceCents
                Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 108.dp)) {
                    Box(Modifier.fillMaxWidth().height(328.dp)) {
                        ArtCover(pr.gameId, pr.title, Modifier.fillMaxSize(), pr.coverUrl, radius = 0.dp, showLabel = false)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.25f)))))
                        IconButton(onClick = { controller.back() }, modifier = Modifier.padding(8.dp)) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = Color.White)
                            }
                        }
                        Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                            IconButton(onClick = {
                                val next = !pr.favorite
                                product = pr.copy(favorite = next)
                                scope.launch {
                                    try {
                                        if (next) controller.api.put("/api/v1/favorites/$productId") else controller.api.delete("/api/v1/favorites/$productId")
                                    } catch (e: Exception) { product = pr.copy(favorite = !next); controller.toast(e.message ?: "操作失败") }
                                }
                            }) {
                                Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
                                    Icon(if (pr.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "收藏", tint = if (pr.favorite) p.secondary else Color.White)
                                }
                            }
                        }
                        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                            Pill(pr.typeLabel, background = Color.White.copy(alpha = 0.18f), foreground = Color.White)
                            Text(pr.title, color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    Column(Modifier.padding(horizontal = 18.dp).padding(top = 18.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            PriceTag(price.toLong(), large = true)
                            if (sku?.originalPriceCents != null && sku.originalPriceCents > price) {
                                Text(money(sku.originalPriceCents), color = p.muted, fontSize = 13.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            Text("★ ${"%.1f".format(pr.rating)} · 已售 ${pr.salesCount}", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        Text(pr.subtitle, color = p.text, fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            pr.tags.forEach { Pill(it, background = p.surfaceAlt, foreground = p.muted) }
                        }
                        if (pr.type == "TARGET_DELIVERY" && pr.targetAmount != null) {
                            Spacer(Modifier.height(16.dp))
                            GuaranteeCard(pr)
                        }
                        if (pr.type == "COMPANION") {
                            Spacer(Modifier.height(16.dp))
                            XxCard(color = p.secondary.copy(alpha = 0.16f), padding = 15.dp) {
                                Text("陪玩须知", fontWeight = FontWeight.Bold, color = p.text, fontSize = 14.sp)
                                Text("本服务为成年人之间的线上语音/文字/组队陪伴，仅线上进行；所有陪玩师均已通过成年实名审核。", color = p.text.copy(alpha = 0.78f), fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                        SectionHeader("服务详情", "由 XX电竞自营团队提供")
                        XxCard(Modifier.padding(top = 10.dp), padding = 16.dp) {
                            Text(pr.description.ifBlank { "客服会在接单后与你确认具体需求。" }, color = p.text.copy(alpha = 0.86f), fontSize = 14.sp, lineHeight = 24.sp)
                            if (pr.durationMinutes != null) {
                                Spacer(Modifier.height(12.dp))
                                InfoRow("预计时长", "${pr.durationMinutes} 分钟")
                            }
                            InfoRow("服务方式", "线上履约 · 站内聊天 · 客服跟进")
                            InfoRow("验收方式", "陪玩师提交完成凭证，客户确认后完成")
                        }
                        Spacer(Modifier.height(22.dp))
                        SectionHeader("服务评价", "${pr.ratingCount} 条真实订单评价")
                        if (pr.reviews.isEmpty()) {
                            XxCard(Modifier.padding(top = 10.dp), padding = 16.dp) {
                                Text("还没有评价", color = p.text, fontWeight = FontWeight.SemiBold)
                                Text("完成订单后，你可以留下第一条真实体验。", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        } else {
                            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                pr.reviews.take(4).forEach { review -> ReviewCard(review) }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        XxCard(onClick = { controller.navigate(ClientRoute("brand")) }, color = p.ink, padding = 16.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BrandGlyph(Modifier.size(42.dp), light = true)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("XX电竞自营", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text("实名陪玩师 · 过程留证 · 客服全程跟进", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                                Text("品牌主页 ›", color = p.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Surface(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = p.surface, shadowElevation = 14.dp) {
                    Row(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.padding(end = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = {
                                val next = !pr.favorite
                                product = pr.copy(favorite = next)
                                scope.launch {
                                    try {
                                        if (next) controller.api.put("/api/v1/favorites/$productId") else controller.api.delete("/api/v1/favorites/$productId")
                                    } catch (e: Exception) { product = pr.copy(favorite = !next); controller.toast(e.message ?: "操作失败") }
                                }
                            }, modifier = Modifier.size(38.dp)) {
                                Icon(if (pr.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "收藏", tint = if (pr.favorite) p.primary else p.muted)
                            }
                            Text(if (pr.favorite) "已收藏" else "收藏", color = p.muted, fontSize = 10.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("到手价", color = p.muted, fontSize = 10.sp)
                            PriceTag(price.toLong(), large = true)
                        }
                        XxButton(
                            "立即下单", { if (pr.skus.isNotEmpty()) sheet = true else controller.navigate(ClientRoute("checkout", pr.id, "")) },
                            enabled = pr.status == "ACTIVE" && pr.stock > 0, modifier = Modifier.width(142.dp),
                        )
                    }
                }
                if (sheet) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)).clickable { sheet = false })
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(p.surface).navigationBarsPadding().padding(20.dp).verticalScroll(rememberScrollState()),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtCover(pr.gameId, pr.gameName, Modifier.size(68.dp), pr.coverUrl, radius = 16.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(pr.title, fontWeight = FontWeight.SemiBold, color = p.text, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                PriceTag(price.toLong(), large = true, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                        Text("选择服务规格", fontWeight = FontWeight.Bold, color = p.text, modifier = Modifier.padding(top = 18.dp, bottom = 9.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            pr.skus.forEachIndexed { index, item ->
                                val active = index == selectedSku
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                        .background(if (active) p.primary.copy(alpha = 0.10f) else p.surfaceAlt)
                                        .clickable { selectedSku = index }.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text("库存 ${if (item.unlimitedStock) "充足" else item.stock.toString()}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                    }
                                    PriceTag(item.priceCents.toLong(), large = false)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        XxButton("确认规格，去下单", { sheet = false; controller.navigate(ClientRoute("checkout", pr.id, pr.skus[selectedSku.coerceIn(0, pr.skus.lastIndex)].id)) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun GuaranteeCard(product: Product) {
    val p = LocalXxPalette.current
    XxCard(color = p.ink, padding = 17.dp) {
        Text("保底交付规则", color = p.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("保 ${formatTarget(product.targetAmount ?: 0)} ${if (product.title.contains("哈弗")) "哈弗币" else "目标数量"}", color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("${product.deliveryHours ?: "约定"} 小时内交付", background = Color.White.copy(alpha = 0.12f), foreground = Color.White)
            Pill("截图留证", background = Color.White.copy(alpha = 0.12f), foreground = Color.White)
        }
        Text("完成标准", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, modifier = Modifier.padding(top = 13.dp))
        Text(product.completionCriteria ?: "以订单双方确认的完成标准为准。", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp))
        Text("未达成补偿", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, modifier = Modifier.padding(top = 11.dp))
        Text(product.compensationRule ?: "按订单规则协商补足或退款。", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val p = LocalXxPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = p.muted, fontSize = 12.sp, modifier = Modifier.width(74.dp))
        Text(value, color = p.text, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ReviewCard(review: ReviewInfo) {
    val p = LocalXxPalette.current
    XxCard(padding = 14.dp, color = p.surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(review.nickname, review.avatarUrl, 30.dp)
            Spacer(Modifier.width(8.dp))
            Text(review.nickname, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(relativeTime(review.createdAt), color = p.muted, fontSize = 10.sp)
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Stars(review.rating.toDouble(), size = 12)
            Text(review.content.ifBlank { "体验不错。" }, color = p.text.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

fun formatTarget(amount: Long): String {
    val formatted = NumberFormat.getIntegerInstance(Locale.CHINA).format(amount)
    return if (amount >= 10000 && amount % 10000 == 0L) "${formatted}（${amount / 10000}万）" else formatted
}

@Composable
fun BrandScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    var data by remember { mutableStateOf<HomeData?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        try { data = HomeData.parse(controller.api.get("/api/v1/home")); error = null } catch (e: Exception) { error = e.message ?: "加载失败" }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("品牌主页", onBack = { controller.back() }, subtitle = "XX电竞 · 自营陪玩与护航")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Box(Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary)))) {
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    BrandGlyph(Modifier.size(48.dp), light = true)
                    Text(data?.company?.name ?: "XX电竞", color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, modifier = Modifier.padding(top = 10.dp))
                    Text(data?.company?.tagline ?: "把每一局，打成值得回味的主场", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            if (error != null) ErrorBox(error!!) { reload++ }
            val d = data
            if (d != null) {
                XxCard(Modifier.padding(top = 14.dp)) {
                    Text("关于我们", fontWeight = FontWeight.Bold, color = p.text, fontSize = 15.sp)
                    Text(d.company.description.ifBlank { "XX电竞自营陪玩与护航团队。" }, color = p.text.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 7.dp))
                    InfoRow("服务时间", d.company.hours.ifBlank { "每天 10:00 – 次日 02:00" })
                    InfoRow("客服方式", d.company.servicePhone.ifBlank { "请通过站内聊天联系" })
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PromiseTile("实名", "陪玩师实名审核", Modifier.weight(1f))
                    PromiseTile("留证", "履约证据可查", Modifier.weight(1f))
                    PromiseTile("担保", "确认验收后结算", Modifier.weight(1f))
                }
                SectionHeader("公司公告", "来自 XX电竞的最新说明", "全部", { controller.navigate(ClientRoute("announcements")) }, Modifier.padding(top = 22.dp, bottom = 9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    d.announcements.take(3).forEach { a ->
                        AnnouncementRow(a) { controller.navigate(ClientRoute("announcement", a.id)) }
                    }
                }
                SectionHeader("在售服务", "全部由 XX电竞自营提供", "全部服务", { controller.navigate(ClientRoute("products")) }, Modifier.padding(top = 22.dp, bottom = 9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    d.featured.take(6).forEach { product -> ProductRowCard(product) { controller.navigate(ClientRoute("product", product.id)) } }
                }
            } else if (error == null) LoadingBox()
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PromiseTile(title: String, subtitle: String, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(p.surface).padding(12.dp)) {
        Text(title, color = p.primary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        Text(subtitle, color = p.muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun AnnouncementRow(a: Announcement, onClick: () -> Unit) {
    val p = LocalXxPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (a.pinned) { Pill("置顶", background = p.primary.copy(alpha = 0.12f), foreground = p.primary); Spacer(Modifier.width(8.dp)) }
        Column(Modifier.weight(1f)) {
            Text(a.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatDateTime(a.publishedAt), color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Text("›", color = p.muted, fontSize = 22.sp)
    }
}

@Composable
fun AnnouncementsScreen(controller: ClientController) {
    val p = LocalXxPalette.current
    var items by remember { mutableStateOf<List<Announcement>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { items = controller.api.getArray("/api/v1/announcements").objects().map(Announcement::parse); error = null } catch (e: Exception) { error = e.message } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("公司公告", onBack = { controller.back() }, subtitle = "XX电竞的预约提醒与服务说明")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                items.isEmpty() -> EmptyState("暂时没有公告", "有新的服务安排会第一时间发布在这里。")
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { items.forEach { a -> AnnouncementRow(a) { controller.navigate(ClientRoute("announcement", a.id)) } } }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun AnnouncementDetailScreen(controller: ClientController, id: String) {
    val p = LocalXxPalette.current
    var item by remember { mutableStateOf<Announcement?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(id, reload) {
        try { item = Announcement.parse(controller.api.get("/api/v1/announcements/$id")); error = null } catch (e: Exception) { error = e.message }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("公告详情", onBack = { controller.back() })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                error != null -> ErrorBox(error!!) { reload++ }
                item == null -> LoadingBox()
                else -> XxCard(Modifier.padding(top = 4.dp), padding = 20.dp) {
                    if (item!!.pinned) Pill("置顶公告", background = p.primary.copy(alpha = 0.12f), foreground = p.primary)
                    Text(item!!.title, color = p.text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 32.sp, modifier = Modifier.padding(top = 10.dp))
                    Text(formatDateTime(item!!.publishedAt), color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
                    Text(item!!.body, color = p.text.copy(alpha = 0.88f), fontSize = 15.sp, lineHeight = 26.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
