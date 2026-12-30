package jclm.sjz.xx.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import coil3.compose.AsyncImage
import jclm.sjz.xx.core.model.TrendPoint
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults as MiuixTextFieldDefaults
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarItem

fun coverLabel(seed: String): String = when {
    seed.contains("delta", true) || seed.contains("哈弗", true) -> "三角洲行动"
    seed.contains("valorant", true) || seed.contains("无畏", true) || seed.contains("萝莉", true) -> "无畏契约"
    seed.contains("honor", true) || seed.contains("王者", true) -> "王者荣耀"
    seed.contains("peace", true) || seed.contains("和平", true) -> "和平精英"
    seed.contains("naraka", true) || seed.contains("永劫", true) -> "永劫无间"
    seed.contains("lol", true) -> "英雄联盟"
    else -> "XX电竞"
}

@Composable
fun XxTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val p = LocalXxPalette.current
    SmallTopAppBar(
        title = title,
        subtitle = subtitle.orEmpty(),
        modifier = Modifier.fillMaxWidth(),
        color = p.background,
        titleColor = p.text,
        subtitleColor = p.muted,
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = p.text) }
            }
        },
        actions = actions,
    )
}

@Composable
fun XxCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    radius: Dp = 22.dp,
    color: Color = LocalXxPalette.current.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalXxPalette.current
    val clickModifier = if (onClick != null) {
        modifier.fillMaxWidth().clip(RoundedCornerShape(radius)).clickable(onClick = onClick)
    } else modifier.fillMaxWidth()
    Card(
        modifier = clickModifier,
        cornerRadius = radius,
        insideMargin = PaddingValues(padding),
        colors = CardDefaults.defaultColors(color = color, contentColor = p.text),
        content = content,
    )
}

@Composable
fun ArtCover(
    seed: String,
    label: String,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    radius: Dp = 22.dp,
    showLabel: Boolean = true,
) {
    val colors = when {
        seed.contains("delta", true) || seed.contains("哈弗", true) -> listOf(Color(0xFF2D3B1E), Color(0xFF728F35), Color(0xFFD7E88A))
        seed.contains("valorant", true) || seed.contains("萝莉", true) || seed.contains("无畏", true) -> listOf(Color(0xFF351C2A), Color(0xFFB13F50), Color(0xFFFFB177))
        seed.contains("honor", true) || seed.contains("王者", true) -> listOf(Color(0xFF2B2538), Color(0xFF7C5E9B), Color(0xFFF0C777))
        seed.contains("peace", true) || seed.contains("和平", true) -> listOf(Color(0xFF132A3A), Color(0xFF27798E), Color(0xFF8FE0D2))
        seed.contains("naraka", true) || seed.contains("永劫", true) -> listOf(Color(0xFF1A2433), Color(0xFF4E4C86), Color(0xFFC6B5F5))
        seed.contains("lol", true) -> listOf(Color(0xFF0E2436), Color(0xFF176177), Color(0xFF76D6F2))
        else -> listOf(Color(0xFF211A17), Color(0xFF5C3827), Color(0xFFF6B36A))
    }
    BoxWithConstraints(modifier = modifier.clip(RoundedCornerShape(radius)).background(Brush.linearGradient(colors))) {
        val small = maxWidth < 130.dp
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawCircle(Color.White.copy(alpha = 0.12f), radius = size.minDimension * 0.46f, center = Offset(w * 0.92f, h * 0.05f))
            drawCircle(colors[2].copy(alpha = 0.28f), radius = size.minDimension * 0.25f, center = Offset(w * 0.12f, h * 0.92f))
            for (i in 0..4) {
                val x = w * (0.08f + i * 0.12f)
                drawLine(Color.White.copy(alpha = 0.10f), Offset(x, h * 1.02f), Offset(x + w * 0.42f, -h * 0.02f), strokeWidth = if (small) 1f else 2.5f)
            }
        }
        if (showLabel) Text(
            text = label.take(6),
            color = Color.White.copy(alpha = 0.92f),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = if (small) 15.sp else 27.sp,
            lineHeight = if (small) 18.sp else 31.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(if (small) 8.dp else 14.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(model = imageUrl, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = LocalXxPalette.current.surfaceAlt,
    foreground: Color = LocalXxPalette.current.text,
) {
    Box(modifier = modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, color = foreground, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun PriceTag(cents: Long, modifier: Modifier = Modifier, color: Color = LocalXxPalette.current.primary, large: Boolean = true) {
    val text = moneyPlain(cents)
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text("¥", color = color, fontWeight = FontWeight.Bold, fontSize = if (large) 15.sp else 12.sp, modifier = Modifier.padding(bottom = if (large) 3.dp else 1.dp))
        Text(text, color = color, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, fontSize = if (large) 26.sp else 17.sp, lineHeight = if (large) 28.sp else 19.sp)
    }
}

enum class XxButtonStyle { Primary, Secondary, Soft, Danger, Text }

@Composable
fun XxTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    MiuixTextButton(
        text = text, onClick = onClick, modifier = modifier, enabled = enabled,
        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
    )
}

@Composable
fun XxButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    style: XxButtonStyle = XxButtonStyle.Primary,
    leadingIcon: ImageVector? = null,
    compact: Boolean = false,
) {
    val p = LocalXxPalette.current
    val height = if (compact) 42.dp else 54.dp
    val radius = if (compact) 14.dp else 18.dp
    val active = enabled && !loading
    when (style) {
        XxButtonStyle.Primary, XxButtonStyle.Soft, XxButtonStyle.Danger -> {
            val bg = when (style) {
                XxButtonStyle.Primary -> p.primary
                XxButtonStyle.Soft -> p.primary.copy(alpha = 0.12f)
                else -> p.danger.copy(alpha = 0.14f)
            }
            val fg = when (style) {
                XxButtonStyle.Primary -> p.onPrimary
                XxButtonStyle.Soft -> p.primary
                else -> p.danger
            }
            MiuixButton(
                onClick = onClick, enabled = active, modifier = modifier.height(height),
                cornerRadius = radius, minHeight = height,
                colors = MiuixButtonDefaults.buttonColors(
                    color = bg, disabledColor = bg.copy(alpha = 0.45f),
                    contentColor = fg, disabledContentColor = fg.copy(alpha = 0.55f),
                ),
                insideMargin = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.dp)
                else if (leadingIcon != null) Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp), tint = fg)
                if (loading || leadingIcon != null) Spacer(Modifier.width(8.dp))
                Text(text, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 15.sp, maxLines = 1, color = fg)
            }
        }
        XxButtonStyle.Secondary -> MiuixButton(
            onClick = onClick, enabled = active, modifier = modifier.height(height),
            cornerRadius = radius, minHeight = height,
            colors = MiuixButtonDefaults.buttonColors(
                color = p.surface, disabledColor = p.surfaceAlt,
                contentColor = p.text, disabledContentColor = p.muted,
            ),
            insideMargin = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = p.primary, strokeWidth = 2.dp)
            else if (leadingIcon != null) Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp), tint = p.text)
            if (loading || leadingIcon != null) Spacer(Modifier.width(8.dp))
            Text(text, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 15.sp, maxLines = 1, color = if (active) p.text else p.muted)
        }
        XxButtonStyle.Text -> MiuixTextButton(
            text = text, onClick = onClick, enabled = active, modifier = modifier.height(height),
            colors = MiuixButtonDefaults.textButtonColorsPrimary(),
        )
    }
}

@Composable
fun XxTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    enabled: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leadingIcon: ImageVector? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val p = LocalXxPalette.current
    val textState = rememberTextFieldState(initialText = value)
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect { current ->
            if (current != value) onValueChange(current)
        }
    }
    LaunchedEffect(value) {
        if (textState.text.toString() != value) textState.setTextAndPlaceCursorAtEnd(value)
    }
    MiuixTextField(
        state = textState, modifier = modifier.fillMaxWidth(), label = label, useLabelAsPlaceholder = true,
        enabled = enabled, cornerRadius = 18.dp,
        colors = MiuixTextFieldDefaults.textFieldColors(
            backgroundColor = p.surfaceAlt, labelColor = p.muted, borderColor = p.primary,
        ),
        keyboardOptions = keyboardOptions,
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minHeightInLines = minLines.coerceAtLeast(1)),
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, tint = p.muted, modifier = Modifier.size(20.dp)) } },
        trailingIcon = trailing,
    )
}

@Composable
fun XxSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val p = LocalXxPalette.current
    MiuixSwitch(
        checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled,
        colors = SwitchDefaults.switchColors(
            checkedThumbColor = p.onPrimary, uncheckedThumbColor = p.muted,
            disabledCheckedThumbColor = p.onPrimary.copy(alpha = 0.5f), disabledUncheckedThumbColor = p.muted.copy(alpha = 0.5f),
            checkedTrackColor = p.primary, uncheckedTrackColor = p.surfaceAlt,
            disabledCheckedTrackColor = p.primary.copy(alpha = 0.4f), disabledUncheckedTrackColor = p.surfaceAlt.copy(alpha = 0.6f),
        ),
    )
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null, actionText: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = p.text)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.muted, modifier = Modifier.padding(top = 3.dp))
        }
        if (actionText != null && onAction != null) {
            Text(actionText, color = p.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(8.dp))
        }
    }
}

@Composable
fun StatusChip(status: String, label: String, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    val (fg, bg) = when (status) {
        "COMPLETED" -> p.success to p.success.copy(alpha = 0.13f)
        "PENDING_PAYMENT", "WAITING_SERVICE" -> p.warning to p.warning.copy(alpha = 0.14f)
        "PAID_WAITING_DISPATCH", "WAITING_PLAYER_ACCEPT" -> p.primary to p.primary.copy(alpha = 0.13f)
        "IN_SERVICE", "PENDING_ACCEPTANCE" -> p.secondary to p.secondary.copy(alpha = 0.16f)
        "DISPUTED", "REFUNDED", "CANCELLED" -> p.danger to p.danger.copy(alpha = 0.13f)
        else -> p.muted to p.surfaceAlt
    }
    Pill(label, modifier, bg, fg)
}

@Composable
fun Stars(rating: Double, modifier: Modifier = Modifier, size: Int = 13) {
    val p = LocalXxPalette.current
    val rounded = rating.toInt().coerceIn(0, 5)
    Row(modifier = modifier) {
        repeat(5) { index ->
            Text(if (index < rounded) "★" else "☆", color = if (index < rounded) p.secondary else p.line, fontSize = size.sp, lineHeight = (size + 1).sp)
        }
    }
}

@Composable
fun Avatar(name: String, imageUrl: String? = null, size: Dp = 40.dp) {
    val p = LocalXxPalette.current
    Box(Modifier.size(size).clip(CircleShape).background(p.primary.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
        Text(name.take(1).ifBlank { "X" }, color = p.primary, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp)
        if (!imageUrl.isNullOrBlank()) AsyncImage(model = imageUrl, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
    }
}

@Composable
fun EmptyState(title: String, subtitle: String = "", actionText: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Column(modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(p.surfaceAlt), contentAlignment = Alignment.Center) {
            Text("∅", color = p.muted, fontSize = 28.sp, fontFamily = FontFamily.Serif)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = p.text)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.muted, modifier = Modifier.padding(top = 6.dp))
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            XxButton(actionText, onAction, modifier = Modifier.height(44.dp), compact = true)
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String = "", actionText: String, modifier: Modifier = Modifier, onAction: () -> Unit) {
    EmptyState(title, subtitle, actionText, onAction, modifier)
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Box(modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = p.primary, strokeWidth = 3.dp)
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Column(modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = p.warning, modifier = Modifier.size(32.dp))
        Text(message, color = p.muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(12.dp))
        XxButton("重新加载", onRetry, style = XxButtonStyle.Secondary, compact = true, leadingIcon = Icons.Default.Refresh)
    }
}

@Composable
fun ErrorBox(message: String, modifier: Modifier = Modifier, onRetry: () -> Unit) {
    ErrorBox(message, onRetry, modifier)
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    Row(modifier = modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (active) p.primary else p.surface)
                    .border(1.dp, if (active) p.primary else p.line, RoundedCornerShape(50))
                    .clickable { onSelect(index) }.padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Text(label, color = if (active) p.onPrimary else p.muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun CountdownPill(expiresAt: String?, modifier: Modifier = Modifier, prefix: String = "剩余") {
    val p = LocalXxPalette.current
    if (expiresAt.isNullOrBlank()) return
    val remaining by produceState(initialValue = (parseDateMillis(expiresAt) ?: 0L) - System.currentTimeMillis(), expiresAt) {
        while (value > 0) {
            delay(1000)
            value = (parseDateMillis(expiresAt) ?: 0L) - System.currentTimeMillis()
        }
    }
    Pill("$prefix ${formatCountdown(remaining)}", modifier, p.warning.copy(alpha = 0.15f), p.warning)
}

@Composable
fun TrendBars(points: List<TrendPoint>, modifier: Modifier = Modifier) {
    val p = LocalXxPalette.current
    val max = points.maxOfOrNull { it.gmvCents }?.coerceAtLeast(1L) ?: 1L
    Row(modifier = modifier.fillMaxWidth().height(138.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        points.forEach { point ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(88.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier.fillMaxWidth(0.58f).height((8 + (point.gmvCents.toFloat() / max) * 72).dp).clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(p.primary, p.primary.copy(alpha = 0.35f)))),
                    )
                }
                Text(point.label, color = p.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

data class NavItem(val label: String, val icon: ImageVector, val badge: Int = 0)

@Composable
fun NavBadge(count: Int) {
    val p = LocalXxPalette.current
    Box(Modifier.size(16.dp).clip(CircleShape).background(p.danger), contentAlignment = Alignment.Center) {
        Text(if (count > 99) "99+" else count.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun XxBottomNav(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalXxPalette.current
    NavigationBar(color = p.surface, showDivider = false) {
        items.forEachIndexed { index, item ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { onSelect(index) },
                icon = item.icon,
                label = item.label,
                colors = NavigationBarDefaults.navigationBarItemColors(selectedContentColor = p.primary, unselectedContentColor = p.muted),
                badge = if (item.badge > 0) {
                    {
                        Box(Modifier.size(16.dp).clip(CircleShape).background(p.danger), contentAlignment = Alignment.Center) {
                            Text(if (item.badge > 99) "99+" else item.badge.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else null,
            )
        }
    }
}
