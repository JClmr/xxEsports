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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import jclm.sjz.xx.core.model.Announcement
import jclm.sjz.xx.core.model.FinanceOverview
import jclm.sjz.xx.core.model.GameInfo
import jclm.sjz.xx.core.model.InviteInfo
import jclm.sjz.xx.core.model.Product
import jclm.sjz.xx.core.model.StaffPlayer
import jclm.sjz.xx.core.model.WithdrawalInfo
import jclm.sjz.xx.core.model.objects
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

@Composable
fun ProductsManageScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    val canEdit = controller.role in listOf("OWNER", "MANAGER")
    var items by remember { mutableStateOf<List<Product>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busyId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reload, controller.refreshTick) {
        loading = true
        try { items = controller.api.getArray("/api/v1/staff/products").objects().map(Product::parse); error = null } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("商品管理", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 29.sp, color = p.text)
                Text(if (canEdit) "上架、定价与下架；保底类服务务必写清完成标准" else "当前角色只读，可查看全部在售与下架商品", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            }
            if (canEdit) XxButton("新增", { controller.navigate(MerchantRoute("product-edit", "new")) }, compact = true, leadingIcon = Icons.Default.Add)
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                items.isEmpty() -> EmptyState("还没有商品", "新增第一个服务，把标题、图片、价格和履约规则写清楚。", if (canEdit) "新增商品" else null, if (canEdit) ({ controller.navigate(MerchantRoute("product-edit", "new")) } as (() -> Unit)) else null)
                else -> Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    items.forEach { pr ->
                        XxCard(padding = 13.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArtCover(pr.gameId, pr.gameName, Modifier.size(82.dp), pr.coverUrl, radius = 16.dp)
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Pill(pr.typeLabel, background = p.primary.copy(alpha = 0.12f), foreground = p.primary)
                                        Spacer(Modifier.width(6.dp))
                                        Pill(
                                            when (pr.status) { "ACTIVE" -> "销售中"; "PAUSED" -> "已下架"; "ARCHIVED" -> "已归档"; "SOLD_OUT" -> "已售罄"; else -> pr.status },
                                            background = if (pr.status == "ACTIVE") p.success.copy(alpha = 0.15f) else p.surfaceAlt,
                                            foreground = if (pr.status == "ACTIVE") p.success else p.muted,
                                        )
                                    }
                                    Text(pr.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                                    Text("${pr.gameName} · ${pr.skuCountLabel()} · 已售 ${pr.salesCount}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                                        PriceTag(pr.minPriceCents.toLong(), large = false)
                                        Spacer(Modifier.weight(1f))
                                        Text(if (pr.status == "ACTIVE") "★ ${"%.1f".format(pr.rating)}" else "${pr.stock} 库存", color = p.muted, fontSize = 10.sp)
                                    }
                                }
                            }
                            if (canEdit) {
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    XxButton("编辑", { controller.navigate(MerchantRoute("product-edit", pr.id)) }, style = XxButtonStyle.Soft, compact = true, modifier = Modifier.weight(1f))
                                    XxButton(if (pr.status == "ACTIVE") "下架" else "上架", {
                                        if (busyId != null) return@XxButton; busyId = pr.id
                                        val next = if (pr.status == "ACTIVE") "PAUSED" else "ACTIVE"
                                        scope.launch {
                                            try { controller.api.post("/api/v1/staff/products/${pr.id}/status", JSONObject().put("status", next)); controller.toast(if (next == "ACTIVE") "商品已上架" else "商品已下架"); reload++ } catch (e: Exception) { controller.toast(e.message ?: "操作失败") } finally { busyId = null }
                                        }
                                    }, style = XxButtonStyle.Secondary, compact = true, loading = busyId == pr.id, enabled = busyId == null, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

private fun Product.skuCountLabel(): String = if (skus.size > 1) "${skus.size} 个规格" else (skus.firstOrNull()?.name ?: "默认规格")

@Composable
fun ProductEditScreen(controller: MerchantController, productId: String) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    val isNew = productId.isBlank() || productId == "new"
    var games by remember { mutableStateOf<List<GameInfo>>(emptyList()) }
    var gameId by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("陪玩") }
    var type by remember { mutableStateOf("COMPANION") }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var originalText by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("60") }
    var skuName by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var hoursText by remember { mutableStateOf("24") }
    var criteria by remember { mutableStateOf("") }
    var compensation by remember { mutableStateOf("") }
    var coverFileId by remember { mutableStateOf<String?>(null) }
    var coverUrl by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var uploading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            uploading = true
            scope.launch {
                try { val file = controller.api.uploadImage("PRODUCT", controller.api.readBytes(uri), "cover.jpg", "image/jpeg"); coverFileId = file.id; coverUrl = file.url; controller.toast("封面已上传，保存后生效") }
                catch (e: Exception) { controller.toast(e.message ?: "封面上传失败") } finally { uploading = false }
            }
        }
    }
    LaunchedEffect(productId) {
        try {
            games = controller.api.getArray("/api/v1/games").objects().map(GameInfo::parse)
            if (!isNew) {
                val pr = Product.parse(controller.api.get("/api/v1/products/$productId"))
                gameId = pr.gameId; category = pr.category; type = pr.type; title = pr.title; subtitle = pr.subtitle; description = pr.description
                priceText = moneyPlain(pr.priceCents.toLong()); originalText = pr.originalPriceCents?.let { moneyPlain(it.toLong()) }.orEmpty()
                durationText = pr.durationMinutes?.toString().orEmpty(); skuName = pr.skus.firstOrNull()?.name ?: pr.title
                tagsText = pr.tags.joinToString("，"); targetText = pr.targetAmount?.toString().orEmpty(); hoursText = pr.deliveryHours?.toString().orEmpty()
                criteria = pr.completionCriteria.orEmpty(); compensation = pr.compensationRule.orEmpty(); coverFileId = null; coverUrl = pr.coverUrl
            } else {
                gameId = games.firstOrNull()?.id.orEmpty()
            }
            error = null
        } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar(if (isNew) "上架新服务" else "编辑服务", onBack = { controller.back() }, subtitle = "写清楚内容和规则，接单与验收都会更顺")
        if (loading) LoadingBox() else if (error != null) ErrorBox(error!!) { controller.back() } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                SectionHeader("封面与分类", "封面会出现在商品卡片和首页", modifier = Modifier.padding(bottom = 8.dp))
                XxCard(padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArtCover(gameId.ifBlank { "lumen" }, title.ifBlank { "新服务" }, Modifier.size(96.dp), coverUrl, radius = 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (coverUrl == null) "当前使用品牌渐变封面" else "已设置自定义封面", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("支持 JPG / PNG / WebP，大小不超过 10MB。", color = p.muted, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
                            Spacer(Modifier.height(8.dp))
                            XxButton(if (uploading) "上传中…" else "上传封面", { if (!uploading) picker.launch("image/*") }, style = XxButtonStyle.Soft, compact = true, enabled = !uploading)
                        }
                    }
                    Text("所属游戏", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 13.dp, bottom = 6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        games.forEach { g -> Pill(g.name, Modifier.clip(RoundedCornerShape(50)).background(if (gameId == g.id) p.primary else p.surfaceAlt).clickable { gameId = g.id }, if (gameId == g.id) p.primary else p.surfaceAlt, if (gameId == g.id) p.onPrimary else p.text) }
                    }
                    Text("服务类型", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 13.dp, bottom = 6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("COMPANION" to "陪玩", "ESCORT_RUN" to "护航陪练", "TARGET_DELIVERY" to "保底交付", "CUSTOM" to "定制服务").forEach { (value, label) ->
                            Pill(label, Modifier.clip(RoundedCornerShape(50)).clickable { type = value }, if (type == value) p.primary else p.surfaceAlt, if (type == value) p.onPrimary else p.text)
                        }
                    }
                }
                SectionHeader("基础信息", "标题简洁明确，避免夸大承诺", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                XxCard(padding = 14.dp) {
                    XxTextField(value = title, onValueChange = { title = it.take(40) }, label = "商品标题（2–40 字）", placeholder = "例如：99元保1800万哈弗币")
                    Spacer(Modifier.height(9.dp))
                    XxTextField(value = subtitle, onValueChange = { subtitle = it.take(60) }, label = "副标题 / 卖点", placeholder = "例如：24小时保底 · 过程留证 · 未达补偿")
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        XxTextField(value = category, onValueChange = { category = it.take(20) }, label = "分类", placeholder = "护航 / 陪玩 / 陪练", modifier = Modifier.weight(1f))
                        XxTextField(value = skuName, onValueChange = { skuName = it.take(40) }, label = "默认规格名", placeholder = "如 60分钟陪玩", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(9.dp))
                    XxTextField(value = description, onValueChange = { description = it.take(3000) }, label = "服务详情", placeholder = "写清楚服务方式、适合谁、包含哪些内容、不包含哪些内容", singleLine = false, minLines = 4)
                    Spacer(Modifier.height(9.dp))
                    XxTextField(value = tagsText, onValueChange = { tagsText = it.take(120) }, label = "标签（用逗号分隔，最多 8 个）", placeholder = "保底交付，过程留证，未达补偿")
                }
                SectionHeader("价格与库存", "金额单位为元，服务端以整数分保存", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                XxCard(padding = 14.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        XxTextField(value = priceText, onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } }, label = "售价（元）", placeholder = "99", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        XxTextField(value = originalText, onValueChange = { originalText = it.filter { c -> c.isDigit() || c == '.' } }, label = "划线价（选填）", placeholder = "129", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(9.dp))
                    XxTextField(value = durationText, onValueChange = { durationText = it.filter { c -> c.isDigit() }.take(5) }, label = "预计时长（分钟，选填）", placeholder = "60", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    Text("如填写划线价，需不低于售价；时长仅用于展示和预约参考。", color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 7.dp))
                }
                if (type == "TARGET_DELIVERY") {
                    SectionHeader("保底交付规则", "必填，客户会在详情页和验收前看到", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                    XxCard(padding = 14.dp, color = p.primary.copy(alpha = 0.07f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            XxTextField(value = targetText, onValueChange = { targetText = it.filter { c -> c.isDigit() }.take(12) }, label = "保底数量（个）", placeholder = "18000000", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            XxTextField(value = hoursText, onValueChange = { hoursText = it.filter { c -> c.isDigit() }.take(4) }, label = "交付时限（小时）", placeholder = "24", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(9.dp))
                        XxTextField(value = criteria, onValueChange = { criteria = it.take(600) }, label = "完成标准", placeholder = "例如：以订单开始与结束仓库截图对比，累计新增达到保底数量", singleLine = false, minLines = 3)
                        Spacer(Modifier.height(9.dp))
                        XxTextField(value = compensation, onValueChange = { compensation = it.take(600) }, label = "未达成补偿规则", placeholder = "例如：按差额比例补足或退还相应款项", singleLine = false, minLines = 3)
                    }
                }
                Spacer(Modifier.height(18.dp))
                XxButton(if (saving) "保存中…" else if (isNew) "上架商品" else "保存修改", {
                    val price = priceText.toDoubleOrNull()?.let { (it * 100).roundToInt() }
                    val original = originalText.toDoubleOrNull()?.let { (it * 100).roundToInt() }
                    val duration = durationText.toIntOrNull()
                    val tags = tagsText.split(',', '，', '、').map { it.trim() }.filter { it.isNotEmpty() }.take(8)
                    when {
                        title.trim().length !in 2..40 -> controller.toast("标题需为 2–40 个字")
                        gameId.isBlank() -> controller.toast("请选择所属游戏")
                        price == null || price !in 1..100_000_000 -> controller.toast("请输入 0.01 元到 100 万元之间的售价")
                        original != null && original < price -> controller.toast("划线价不能低于售价")
                        type == "TARGET_DELIVERY" && (targetText.toLongOrNull() == null || criteria.trim().length < 10 || compensation.trim().length < 10) -> controller.toast("保底交付需填写保底数量、完成标准与补偿规则")
                        else -> {
                            saving = true
                            scope.launch {
                                try {
                                    val body = JSONObject()
                                        .put("gameId", gameId).put("category", category.ifBlank { "陪玩" }).put("type", type)
                                        .put("title", title.trim()).put("subtitle", subtitle.trim()).put("description", description.trim())
                                        .put("priceCents", price).put("durationMinutes", duration).put("skuName", skuName.trim().ifBlank { title.trim() })
                                        .put("tags", JSONArray(tags))
                                    if (original != null) body.put("originalPriceCents", original)
                                    if (coverFileId != null) body.put("coverFileId", coverFileId)
                                    if (targetText.isNotBlank()) body.put("targetAmount", targetText.toLongOrNull() ?: 0L)
                                    if (hoursText.isNotBlank()) body.put("deliveryHours", hoursText.toIntOrNull() ?: 24)
                                    if (criteria.isNotBlank()) body.put("completionCriteria", criteria.trim())
                                    if (compensation.isNotBlank()) body.put("compensationRule", compensation.trim())
                                    if (isNew) controller.api.post("/api/v1/staff/products", body)
                                    else controller.api.patch("/api/v1/staff/products/$productId", body)
                                    controller.toast(if (isNew) "商品已上架" else "商品已保存")
                                    controller.refreshTick++
                                    controller.back()
                                } catch (e: Exception) { controller.toast(e.message ?: "保存失败") } finally { saving = false }
                            }
                        }
                    }
                }, loading = saving, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
fun FinanceScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<FinanceOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busyId by remember { mutableStateOf<String?>(null) }
    val canReview = controller.role in listOf("OWNER", "FINANCE")
    LaunchedEffect(reload, controller.refreshTick) {
        loading = data == null
        try { data = FinanceOverview.parse(controller.api.get("/api/v1/staff/finance/overview")); error = null } catch (e: Exception) { if (data == null) error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("财务与提现", onBack = { controller.back() }, subtitle = "公司收入、陪玩师待结算与提现审核", actions = { IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) } })
        when {
            loading && data == null -> LoadingBox()
            error != null && data == null -> ErrorBox(error!!) { reload++ }
            data != null -> {
                val d = data!!
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd, p.primary.copy(alpha = 0.35f)))).padding(18.dp)) {
                        Column {
                            Text("累计营业收入", color = p.muted, fontSize = 11.sp)
                            Text(money(d.summary.revenueCents), color = p.primary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 35.sp, modifier = Modifier.padding(top = 4.dp))
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("已完成 ${d.summary.completedOrders} 单", color = p.muted, fontSize = 11.sp)
                                Text("已提现 ${money(d.summary.withdrawnCents)}", color = p.muted, fontSize = 11.sp)
                                Text("待审核 ${d.summary.pendingWithdrawals} 笔", color = p.muted, fontSize = 11.sp)
                            }
                        }
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FinanceStat("陪玩师待结算", money(d.summary.pendingPlayerCents), Modifier.weight(1f))
                        FinanceStat("已完成订单", "${d.summary.completedOrders} 单", Modifier.weight(1f))
                    }
                    SectionHeader("提现申请", if (canReview) "审核通过前金额已冻结；驳回会自动退回可提现余额" else "当前角色可查看，审核由老板或财务完成", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (d.withdrawals.isEmpty()) XxCard(padding = 14.dp) { Text("还没有提现申请", color = p.muted, fontSize = 13.sp) }
                        d.withdrawals.forEach { w ->
                            XxCard(padding = 14.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${w.nickname ?: "成员"} · ${money(w.amountCents)}", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text("${formatDateTime(w.createdAt)} · ${w.accountLabel}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                    }
                                    Pill(withdrawStatus(w.status), background = withdrawTint(w.status), foreground = p.text)
                                }
                                if (canReview && w.status == "PENDING_REVIEW") {
                                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        XxButton("通过并打款", {
                                            if (busyId != null) return@XxButton; busyId = w.id
                                            scope.launch { try { controller.api.post("/api/v1/staff/withdrawals/${w.id}/review", JSONObject().put("approve", true)); controller.toast("已通过，模拟打款成功"); reload++ } catch (e: Exception) { controller.toast(e.message ?: "操作失败") } finally { busyId = null } }
                                        }, compact = true, loading = busyId == w.id, modifier = Modifier.weight(1f))
                                        XxButton("驳回并退回", {
                                            if (busyId != null) return@XxButton; busyId = w.id
                                            scope.launch { try { controller.api.post("/api/v1/staff/withdrawals/${w.id}/review", JSONObject().put("approve", false)); controller.toast("已驳回，金额退回成员余额"); reload++ } catch (e: Exception) { controller.toast(e.message ?: "操作失败") } finally { busyId = null } }
                                        }, style = XxButtonStyle.Secondary, compact = true, enabled = busyId == null, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                    SectionHeader("公司收入流水", "已验收完成订单的实收金额", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (d.orderLedger.isEmpty()) XxCard(padding = 14.dp) { Text("完成订单后会生成公司收入流水", color = p.muted, fontSize = 13.sp) }
                        d.orderLedger.forEach { e ->
                            XxCard(padding = 13.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(e.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${e.orderNo} · ${formatDateTime(e.createdAt)} · 陪玩师分成 ${money(e.playerShareCents)}", color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                                    }
                                    Text("+" + money(e.amountCents), color = p.success, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceStat(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(p.surface).padding(14.dp)) {
        Text(label, color = p.muted, fontSize = 11.sp)
        Text(value, color = p.text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 21.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

private fun withdrawStatus(status: String): String = when (status) {
    "PENDING_REVIEW" -> "待审核"; "PROCESSING" -> "处理中"; "SUCCEEDED" -> "已到账"; "FAILED" -> "失败"; "REJECTED" -> "已驳回"; else -> status
}

@Composable
private fun withdrawTint(status: String): Color {
    val p = LocalXxPalette.current
    return when (status) { "SUCCEEDED" -> p.success.copy(alpha = 0.16f); "PENDING_REVIEW", "PROCESSING" -> p.warning.copy(alpha = 0.17f); else -> p.danger.copy(alpha = 0.14f) }
}

@Composable
fun StaffScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    val isOwner = controller.role == "OWNER"
    var players by remember { mutableStateOf<List<StaffPlayer>>(emptyList()) }
    var invites by remember { mutableStateOf<List<InviteInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var inviteRole by remember { mutableStateOf("PLAYER") }
    var newCode by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val roles = listOf("PLAYER" to "陪玩师", "DISPATCHER" to "客服", "FINANCE" to "财务", "MANAGER" to "店长")
    LaunchedEffect(reload, controller.refreshTick) {
        try {
            players = controller.api.getArray("/api/v1/staff/players").objects().map(StaffPlayer::parse)
            if (isOwner) invites = controller.api.getArray("/api/v1/staff/invites").objects().map(InviteInfo::parse)
            error = null
        } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("员工与陪玩师", onBack = { controller.back() }, subtitle = "本公司单店团队 · 无多店切换", actions = { IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) } })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                else -> {
                    if (isOwner) {
                        SectionHeader("邀请新成员", "生成一次性邀请码，24 小时内有效；新成员在工作台登录时填写", modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                        XxCard(padding = 15.dp) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                roles.forEach { (value, label) -> Pill(label, Modifier.clip(RoundedCornerShape(50)).clickable { inviteRole = value }, if (inviteRole == value) p.primary else p.surfaceAlt, if (inviteRole == value) p.onPrimary else p.text) }
                            }
                            Spacer(Modifier.height(11.dp))
                            XxButton("生成${roles.first { it.first == inviteRole }.second}邀请码", {
                                if (busy) return@XxButton; busy = true
                                scope.launch { try { val r = controller.api.post("/api/v1/staff/invites", JSONObject().put("role", inviteRole)); newCode = r.optString("code"); invites = controller.api.getArray("/api/v1/staff/invites").objects().map(InviteInfo::parse); controller.toast("邀请码已生成") } catch (e: Exception) { controller.toast(e.message ?: "生成失败") } finally { busy = false } }
                            }, loading = busy, modifier = Modifier.fillMaxWidth())
                            if (newCode != null) {
                                Row(Modifier.fillMaxWidth().padding(top = 11.dp).clip(RoundedCornerShape(14.dp)).background(p.primary.copy(alpha = 0.12f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text("新邀请码", color = p.muted, fontSize = 10.sp); Text(newCode!!, color = p.primary, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp, letterSpacing = 2.sp) }
                                    Pill("仅用一次 · 24h", background = p.surfaceAlt, foreground = p.muted)
                                }
                            }
                        }
                    }
                    SectionHeader("陪玩师", "${players.size} 位成员 · 在线状态与历史完成情况", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                    if (players.isEmpty()) XxCard(padding = 14.dp) { Text("还没有陪玩师，先生成陪玩师邀请码。", color = p.muted, fontSize = 13.sp) }
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        players.forEach { pl ->
                            XxCard(padding = 14.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(pl.displayName, pl.avatarUrl, 42.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(pl.displayName, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                            Spacer(Modifier.width(7.dp))
                                            Pill(if (pl.online) "在线" else "离线", background = if (pl.online) p.success.copy(alpha = 0.16f) else p.surfaceAlt, foreground = if (pl.online) p.success else p.muted)
                                        }
                                        Text("★ ${"%.1f".format(pl.rating)} · 完成 ${pl.completedCount} 单 · 待结算 ${money(pl.pendingCents)}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                                        if (pl.tags.isNotEmpty()) Text(pl.tags.joinToString(" · "), color = p.secondary, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (isOwner) {
                        SectionHeader("邀请记录", "已使用和已过期的邀请码都会保留在这里", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (invites.isEmpty()) XxCard(padding = 14.dp) { Text("还没有邀请记录", color = p.muted, fontSize = 13.sp) }
                            invites.forEach { inv ->
                                XxCard(padding = 13.dp) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${inv.code} · ${roleLabel(inv.role)}", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 1.sp)
                                            Text(if (inv.usedAt != null) "已由 ${inv.usedByName ?: "成员"} 使用 · ${formatDateTime(inv.usedAt)}" else "有效期至 ${formatDateTime(inv.expiresAt)}", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                        }
                                        Pill(if (inv.usedAt != null) "已使用" else "未使用", background = if (inv.usedAt != null) p.surfaceAlt else p.primary.copy(alpha = 0.13f), foreground = if (inv.usedAt != null) p.muted else p.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnnouncementManageScreen(controller: MerchantController) {
    val p = LocalXxPalette.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Announcement>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, controller.refreshTick) {
        try { items = controller.api.getArray("/api/v1/staff/announcements").objects().map(Announcement::parse); error = null } catch (e: Exception) { error = e.message ?: "加载失败" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(p.background)) {
        XxTopBar("公告管理", onBack = { controller.back() }, subtitle = "发布后同步到客户端首页与品牌主页", actions = { IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = p.muted) } })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            SectionHeader("发布新公告", "与服务时间、预约提醒、规则变更相关", modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            XxCard(padding = 14.dp) {
                XxTextField(value = title, onValueChange = { title = it.take(60) }, label = "公告标题", placeholder = "例如：周末高峰预约提醒")
                Spacer(Modifier.height(9.dp))
                XxTextField(value = body, onValueChange = { body = it.take(3000) }, label = "公告正文", placeholder = "写清楚时间、适用范围与客户需要做什么", singleLine = false, minLines = 4)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("置顶显示", color = p.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    XxSwitch(checked = pinned, onCheckedChange = { pinned = it })
                }
                XxButton("发布公告", {
                    if (title.trim().length !in 2..60) { controller.toast("标题需为 2–60 个字"); return@XxButton }
                    if (body.trim().length !in 5..3000) { controller.toast("正文需为 5–3000 个字"); return@XxButton }
                    busy = true
                    scope.launch { try { controller.api.post("/api/v1/staff/announcements", JSONObject().put("title", title.trim()).put("body", body.trim()).put("pinned", pinned).put("status", "PUBLISHED")); controller.toast("公告已发布"); title = ""; body = ""; pinned = false; reload++ } catch (e: Exception) { controller.toast(e.message ?: "发布失败") } finally { busy = false } }
                }, loading = busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            SectionHeader("已有公告", "归档后不再在客户端展示", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { reload++ }
                items.isEmpty() -> XxCard(padding = 14.dp) { Text("还没有公告", color = p.muted, fontSize = 13.sp) }
                else -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items.forEach { a ->
                        XxCard(padding = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) { if (a.pinned) { Pill("置顶", background = p.primary.copy(alpha = 0.13f), foreground = p.primary); Spacer(Modifier.width(6.dp)) }; Pill(if (a.status == "PUBLISHED") "已发布" else "已归档", background = p.surfaceAlt, foreground = p.muted) }
                                    Text(a.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                                    Text(a.body, color = p.muted, fontSize = 12.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                                    Text(formatDateTime(a.publishedAt), color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                                if (a.status == "PUBLISHED") XxButton("归档", {
                                    scope.launch { try { controller.api.delete("/api/v1/staff/announcements/${a.id}"); controller.toast("公告已归档"); reload++ } catch (e: Exception) { controller.toast(e.message ?: "归档失败") } }
                                }, style = XxButtonStyle.Text, compact = true)
                            }
                        }
                    }
                }
            }
        }
    }
}
