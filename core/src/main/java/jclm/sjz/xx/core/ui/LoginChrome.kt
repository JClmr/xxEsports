package jclm.sjz.xx.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop

/**
 * 登录页的整屏背景。
 *
 * 以前的做法是“上面一块 290dp 的渐变色块 + 下面一张卡片”，中间一道齐刷刷的切线，像两张图硬拼起来的。
 * 现在渐变从状态栏一路铺到屏幕底：顶端是深色，往下过渡到暖橙（工作台是墨蓝→墨绿），最后收进页面底色。
 * 品牌区直接坐在渐变上，玻璃卡片只是浮在上面；卡片背后仍然是同一张渐变，所以 blur 出来的是连续的暖色，不是一块贴纸。
 *
 * 颜色分界点写死在下面，懒得抽成主题 token——登录页就这一处用，抽了也没人复用。
 */
@Composable
fun LoginBackdrop(backdrop: LayerBackdrop, workbench: Boolean) {
    val p = LocalXxPalette.current
    val stops: Array<Pair<Float, Color>> = if (workbench) {
        arrayOf(
            0f to Color(0xFF0B1220),
            0.18f to Color(0xFF13273B),
            0.36f to Color(0xFF24402F),
            0.54f to Color(0xFF1D3038),
            0.74f to Color(0xFF0E1726),
            1f to Color(0xFF0B1220),
        )
    } else {
        arrayOf(
            0f to p.heroStart,
            0.24f to p.heroEnd,
            0.42f to Color(0xFFB4542D),
            0.56f to Color(0xFFE88A52),
            0.72f to p.background,
            1f to p.background,
        )
    }
    Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(Brush.verticalGradient(*stops))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 右上角一团暖光，左下角一团回一点色，都是径向渐变，没有硬边
            val topGlow = if (workbench) p.primary.copy(alpha = 0.24f) else Color(0xFFFFB37A).copy(alpha = 0.36f)
            val bottomGlow = if (workbench) p.secondary.copy(alpha = 0.20f) else p.secondary.copy(alpha = 0.30f)
            drawCircle(
                brush = Brush.radialGradient(listOf(topGlow, Color.Transparent), center = Offset(w * 0.86f, h * 0.22f), radius = w * 0.62f),
                radius = w * 0.62f, center = Offset(w * 0.86f, h * 0.22f),
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(bottomGlow, Color.Transparent), center = Offset(w * 0.08f, h * 0.66f), radius = w * 0.55f),
                radius = w * 0.55f, center = Offset(w * 0.08f, h * 0.66f),
            )
        }
    }
}
