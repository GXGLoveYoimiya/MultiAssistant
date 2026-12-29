package com.gxgloveyoimiya.multiassistant

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** 全部页面共用的 MIUIX 主题（跟随系统深浅色）。 */
@Composable
fun MultiAssistantTheme(content: @Composable () -> Unit) {
    val controller = remember { ThemeController(ColorSchemeMode.System) }
    MiuixTheme(controller = controller, content = content)
}

/** MIUI 大标题（上滑收起）+ 可回弹的列表。 */
@Composable
fun PageList(
    title: String,
    bottom: Dp = 0.dp,
    actions: @Composable RowScope.() -> Unit = {},
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val scrollBehavior: ScrollBehavior = MiuixScrollBehavior()
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = title,
            scrollBehavior = scrollBehavior,
            actions = actions,
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .scrollEndHaptic()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(bottom = bottom + 12.dp),
            userScrollEnabled = userScrollEnabled,
            overscrollEffect = null,
            content = content,
        )
    }
}

/** 一组设置项：MIUI 风格的圆角卡片，组与组之间留出间距。 */
@Composable
fun Group(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
    ) { content() }
}

/** 行首图标（跟随前景色）。 */
@Composable
fun RowIcon(v: ImageVector) {
    Icon(
        v,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onBackground,
        modifier = Modifier.padding(end = 16.dp).size(24.dp),
    )
}

/** 开关设置：点整行或开关都能切换，改完立即写入。 */
@Composable
fun PrefSwitch(
    repo: SettingsRepo,
    key: String,
    icon: ImageVector,
    title: String,
    summary: String,
    onChange: (Boolean) -> Unit = {},
) {
    var on by remember { mutableStateOf(repo.getBool(key)) }
    SwitchPreference(
        title = title,
        summary = summary,
        startAction = { RowIcon(icon) },
        checked = on,
        onCheckedChange = { v -> on = v; repo.setBool(key, v); onChange(v) },
    )
}

/** 模块没在 LSPosed 里启用时的提示卡片。 */
@Composable
fun NotSharedWarning() {
    val dark = isSystemInDarkTheme()
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        colors = CardDefaults.defaultColors(color = if (dark) Color(0xFF3F1F1F) else Color(0xFFFDE4E4)),
    ) {
        Text(
            stringResource(R.string.common_not_shared_warning),
            color = MiuixTheme.colorScheme.error,
            fontSize = 14.sp,
            modifier = Modifier.padding(16.dp),
        )
    }
}

/** 卡片下方的灰色说明文字。 */
@Composable
fun Note(text: String) {
    Text(
        text,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontSize = 13.sp,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
    )
}

/** MIUI 对话框底部的两个按钮：左边取消，右边主色确认。 */
@Composable
fun DialogButtons(
    cancel: String,
    confirm: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
) {
    Row(horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(text = cancel, onClick = onCancel, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(20.dp))
        TextButton(
            text = confirm,
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}

/** 对话框里的一行选项：左边图标，右边文字，整行可点 */
@Composable
fun DialogOption(text: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(16.dp))
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

/** 已安装应用的图标 */
@Composable
fun AppIcon(pkg: String) {
    val context = LocalContext.current
    val image = remember(pkg) {
        runCatching {
            val d = context.packageManager.getApplicationIcon(pkg)
            val bmp = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, 144, 144)
            d.draw(Canvas(bmp))
            bmp.asImageBitmap()
        }.getOrNull()
    }
    if (image != null) Image(image, contentDescription = null, modifier = Modifier.size(40.dp))
}

@Composable
fun Spinner() {
    Box(modifier = Modifier.padding(end = 8.dp)) {
        InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}
