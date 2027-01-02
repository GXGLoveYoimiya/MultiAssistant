package com.gxgloveyoimiya.multiassistant

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Community
import top.yukonga.miuix.kmp.icon.extended.Contacts
import top.yukonga.miuix.kmp.icon.extended.Favorites
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Report
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Translate
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 主界面：MIUIX 风格，底栏分 主页 / 功能 / 设置 三页。 */
class MainActivity : LocalizedActivity() {
    private lateinit var repo: SettingsRepo

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        repo = SettingsRepo.open(this)
        setContent {
            MultiAssistantTheme { App(repo) }
        }
    }

    companion object {
        const val REPO = "https://github.com/GXGLoveYoimiya/MultiAssistant"
        private const val UI_PREFS = "ui"
        const val KEY_FLOATING_NAV = "floating_nav"
        const val KEY_NAV_BLUR = "nav_blur"
        fun uiPrefs(c: Context) = c.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
    }
}

private const val PKG_GOOGLE = "com.google.android.googlequicksearchbox"
private const val PKG_XIAOAI = "com.miui.voiceassist"
private const val PKG_XIAOAI_WAKE = "com.miui.voicetrigger"

private const val MIC_MODULE_DIR = "/data/adb/modules/multiassistant"
private const val MIC_SHARE_DIR = "/data/adb/multiassistant"
private const val MIC_SHARE_OFF = "/data/adb/multiassistant/mic_share_off"

private val GENERAL_KEYS = listOf(
    Prefs.GOOGLE_ALWAYS_ON,
    Prefs.GOOGLE_SCREEN_OFF,
)

private data class MicShareState(
    val loaded: Boolean = false,
    val hasRoot: Boolean = false,
    val moduleInstalled: Boolean = false,
    val enabled: Boolean = false,
)

/** 已开启的功能数：通用开关 + 小米系统上的 HyperOS 开关（“与 Hey Google 共存”为“修复超级小爱”的子选项） */
private fun countEnabled(repo: SettingsRepo, isXiaomi: Boolean, micShare: MicShareState): Int {
    val general = GENERAL_KEYS.count { repo.getBool(it) }
    if (!isXiaomi) return general
    val xiaoai = listOf(Prefs.MIJIA_DEVICES, Prefs.XIAOAI_OPEN_APPS, Prefs.XIAOAI_PRIVACY, Prefs.XIAOAI_NO_CONTACTS).count { repo.getBool(it) }
    if (!repo.getBool(Prefs.XIAOAI_FIX)) return general + xiaoai
    val mic = if (micShare.loaded) {
        if (micShare.enabled) 1 else 0
    } else {
        if (repo.getBool(Prefs.XIAOAI_MIC_SHARE)) 1 else 0
    }
    return general + xiaoai + 1 + mic
}

private fun openUrl(context: Context, url: String) {
    // 没有浏览器时 startActivity 会抛异常，不让界面闪退
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun openVoiceInputSettings(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
}

private fun runSu(cmd: String): Pair<Int, String> {
    return try {
        val pr = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        pr.outputStream.close()
        val out = pr.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val code = pr.waitFor()
        code to out
    } catch (_: Throwable) {
        -1 to ""
    }
}

private fun queryMicShareState(): MicShareState {
    val cmd = "echo ROOT=1; " +
        // 模块在 KernelSU/Magisk 里被停用（disable）或待删除（remove）时目录还在，也当作未启用
        "[ -d $MIC_MODULE_DIR ] && [ ! -f $MIC_MODULE_DIR/disable ] && [ ! -f $MIC_MODULE_DIR/remove ] && echo MOD=1 || echo MOD=0; " +
        "[ -f $MIC_SHARE_OFF ] && echo OFF=1 || echo OFF=0"
    val (code, out) = runSu(cmd)
    if (code != 0 || !out.contains("ROOT=1")) {
        return MicShareState(loaded = true, hasRoot = false, moduleInstalled = false, enabled = false)
    }
    val mod = out.contains("MOD=1")
    val off = out.contains("OFF=1")
    return MicShareState(
        loaded = true,
        hasRoot = true,
        moduleInstalled = mod,
        enabled = mod && !off,
    )
}

private fun setMicShareEnabled(targetOn: Boolean): MicShareState {
    val op = if (targetOn) {
        "rm -f $MIC_SHARE_OFF"
    } else {
        "mkdir -p $MIC_SHARE_DIR && touch $MIC_SHARE_OFF"
    }
    runSu(op)
    return queryMicShareState()
}

private val Green = Color(0xFF36D167)

// ---------------------------------------------------------------- 外框：底栏 + 左右翻页

@Composable
private fun App(repo: SettingsRepo) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui = remember { MainActivity.uiPrefs(context) }
    val pager = rememberPagerState(pageCount = { 3 })
    val labels = listOf(
        stringResource(R.string.nav_home),
        stringResource(R.string.nav_features),
        stringResource(R.string.nav_settings),
    )
    val icons = listOf(MiuixIcons.Regular.Home, MiuixIcons.Regular.Tune, MiuixIcons.Regular.Settings)

    val isXiaomi = remember { Xiaomi.isXiaomi() }
    var micShare by remember { mutableStateOf(MicShareState()) }
    var micShareBusy by remember { mutableStateOf(false) }
    var micSharePending by remember { mutableStateOf(false) }
    var enabledCount by remember { mutableIntStateOf(countEnabled(repo, isXiaomi, micShare)) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey, isXiaomi) {
        if (isXiaomi) {
            val state = withContext(Dispatchers.IO) { queryMicShareState() }
            micShare = state
            repo.setBool(Prefs.XIAOAI_MIC_SHARE, state.enabled)
            enabledCount = countEnabled(repo, true, state)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabledCount = countEnabled(repo, isXiaomi, micShare)
                refreshKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun toggleMicShare(target: Boolean) {
        if (micShareBusy || !micShare.loaded || !micShare.hasRoot || !micShare.moduleInstalled) return
        micShareBusy = true
        micSharePending = target
        scope.launch {
            val state = withContext(Dispatchers.IO) { setMicShareEnabled(target) }
            micShare = state
            repo.setBool(Prefs.XIAOAI_MIC_SHARE, state.enabled)
            micShareBusy = false
            enabledCount = countEnabled(repo, isXiaomi, state)
        }
    }

    val backdrop = rememberLayerBackdrop()
    var floating by remember { mutableStateOf(ui.getBoolean(MainActivity.KEY_FLOATING_NAV, false)) }
    var blur by remember { mutableStateOf(ui.getBoolean(MainActivity.KEY_NAV_BLUR, false)) }
    val useBlur = floating && blur && Build.VERSION.SDK_INT >= 33 // Android 12 不做模糊
    val go = { i: Int -> scope.launch { pager.animateScrollToPage(i, animationSpec = spring(dampingRatio = 1f, stiffness = 900f)) }; Unit }

    Scaffold(
        bottomBar = {
            if (floating) {
                GlassNavigationBar(
                    items = labels.mapIndexed { i, t -> GlassNavigationItem(icon = icons[i], label = t) },
                    selectedIndex = pager.targetPage,
                    onSelect = { go(it) },
                    backdrop = if (useBlur) backdrop else null,
                    selectedColor = MiuixTheme.colorScheme.primary,
                    indicatorColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                    indicatorPressedColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.2f),
                    // 非中日韩等标签较长的语言缩小两侧留白，避免标签拥挤或折成两行
                    modifier = Modifier.padding(horizontal = if (labels.any { it.length >= 7 }) 20.dp else 72.dp).padding(bottom = 8.dp),
                    height = 64.dp,
                )
            } else {
                NavigationBar {
                    labels.forEachIndexed { i, t ->
                        NavigationBarItem(selected = pager.targetPage == i, onClick = { go(i) }, icon = icons[i], label = t)
                    }
                }
            }
        },
    ) { outer ->
        val bottom = outer.calculateBottomPadding()
        // 方向锁：横向为主只翻页，纵向为主只滚列表，直到松手才解除
        val slop = LocalViewConfiguration.current.touchSlop
        HorizontalPager(
            state = pager,
            modifier = Modifier
                .fillMaxSize()
                .then(if (useBlur) Modifier.layerBackdrop(backdrop) else Modifier)
                .pointerInput(slop) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        gestureAxis.intValue = AXIS_NONE
                        var total = Offset.Zero
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            if (gestureAxis.intValue == AXIS_NONE) {
                                total += c.position - c.previousPosition
                                if (total.getDistance() > slop * 0.5f) {
                                    gestureAxis.intValue = if (abs(total.x) > abs(total.y)) AXIS_H else AXIS_V
                                }
                            }
                        }
                        gestureAxis.intValue = AXIS_NONE
                    }
                },
            beyondViewportPageCount = 2,
            userScrollEnabled = gestureAxis.intValue != AXIS_V,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pager,
                snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 900f),
            ),
        ) { page ->
            when (page) {
                0 -> HomePage(repo, isXiaomi, enabledCount, refreshKey, go, bottom)
                1 -> FeaturesPage(
                    title = labels[1],
                    repo = repo,
                    isXiaomi = isXiaomi,
                    micShare = micShare,
                    micShareBusy = micShareBusy,
                    micSharePending = micSharePending,
                    onToggleMicShare = ::toggleMicShare,
                    onFeatureChanged = { enabledCount = countEnabled(repo, isXiaomi, micShare) },
                    bottom = bottom,
                )
                else -> SettingsPage(
                    repo,
                    labels[2],
                    floating,
                    { floating = it; ui.edit().putBoolean(MainActivity.KEY_FLOATING_NAV, it).apply() },
                    blur,
                    { blur = it; ui.edit().putBoolean(MainActivity.KEY_NAV_BLUR, it).apply() },
                    bottom,
                )
            }
        }
    }
}

private const val AXIS_NONE = 0
private const val AXIS_H = 1
private const val AXIS_V = 2
private val gestureAxis = mutableIntStateOf(AXIS_NONE)

// ---------------------------------------------------------------- 主页

@Composable
private fun HomePage(
    repo: SettingsRepo,
    isXiaomi: Boolean,
    enabled: Int,
    refreshKey: Int,
    go: (Int) -> Unit,
    bottom: Dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (verName, verCode) = remember { appVersionFull(context) }
    val pm = context.packageManager
    val defaultAssistant = remember(refreshKey) { defaultAssistantName(context) }
    val googleVer = remember(refreshKey) { pkgVersion(pm, PKG_GOOGLE) }
    val xiaoaiVer = remember(refreshKey, isXiaomi) { if (isXiaomi) pkgVersion(pm, PKG_XIAOAI) else null }
    val xiaoaiWakeVer = remember(refreshKey, isXiaomi) { if (isXiaomi) pkgVersion(pm, PKG_XIAOAI_WAKE) else null }
    val noneText = stringResource(R.string.env_none)
    var restarting by remember { mutableStateOf(false) }

    var showRestart by remember { mutableStateOf(false) }
    val googleOkMsg = stringResource(R.string.restart_google_ok)
    val xiaoaiOkMsg = stringResource(R.string.restart_xiaoai_ok)
    val allOkMsg = stringResource(R.string.restart_all_ok)
    val failMsg = stringResource(R.string.restart_fail)
    fun xiaoai() = restartXiaoAi(wake = xiaoaiWakeVer != null, mijia = repo.getBool(Prefs.MIJIA_DEVICES))
    fun restart(okMsg: String, action: () -> Boolean) {
        showRestart = false
        if (restarting) return
        restarting = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) { action() }
            restarting = false
            Toast.makeText(context, if (ok) okMsg else failMsg, Toast.LENGTH_SHORT).show()
        }
    }

    // 右上角：选择重启 Google 或超级小爱（改完开关后用），重启中显示转圈
    PageList(
        stringResource(R.string.app_name),
        bottom = bottom,
        userScrollEnabled = gestureAxis.intValue != AXIS_H,
        actions = {
            if (restarting) Spinner()
            else IconButton(onClick = { showRestart = true }, enabled = googleVer != null || xiaoaiVer != null, modifier = Modifier.padding(end = 4.dp)) {
                Icon(
                    MiuixIcons.Regular.Refresh,
                    contentDescription = stringResource(R.string.main_restart),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
    ) {
        item {
            StatusCard(repo.shared, verName)
            OverlayDialog(
                show = showRestart,
                title = stringResource(R.string.main_restart),
                onDismissRequest = { showRestart = false },
            ) {
                Column {
                    if (googleVer != null) {
                        DialogOption("Google", { restart(googleOkMsg, ::restartGoogle) }) { AppIcon(PKG_GOOGLE) }
                    }
                    if (xiaoaiVer != null) {
                        DialogOption(stringResource(R.string.info_xiaoai), { restart(xiaoaiOkMsg) { xiaoai() } }) { AppIcon(PKG_XIAOAI) }
                    }
                    if (googleVer != null && xiaoaiVer != null) {
                        DialogOption(stringResource(R.string.restart_all), { restart(allOkMsg) { restartGoogle() && xiaoai() } }) {
                            Icon(
                                MiuixIcons.Regular.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = { showRestart = false },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 两张小卡片：已开启的功能数（点了去功能页）、默认助手（点了去系统默认助手设置）
        item {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatCard(
                    value = "$enabled",
                    label = stringResource(R.string.stat_features),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { go(1) },
                )
                StatCard(
                    value = defaultAssistant ?: noneText,
                    label = stringResource(R.string.info_default_assistant),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { openVoiceInputSettings(context) },
                )
            }
        }

        // 环境信息：模块、Android、默认助手、相关应用是否已安装
        item {
            Group {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    BasicComponent(title = stringResource(R.string.info_module), summary = "$verName ($verCode)")
                    BasicComponent(
                        title = stringResource(R.string.info_android),
                        summary = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    )
                    BasicComponent(
                        title = stringResource(R.string.info_default_assistant),
                        summary = defaultAssistant ?: noneText,
                    )
                    BasicComponent(
                        title = stringResource(R.string.info_google_app),
                        summary = installedSummary(googleVer),
                    )
                    if (isXiaomi) {
                        BasicComponent(
                            title = stringResource(R.string.info_xiaoai),
                            summary = installedSummary(xiaoaiVer),
                        )
                        BasicComponent(
                            title = stringResource(R.string.info_xiaoai_wake),
                            summary = installedSummary(xiaoaiWakeVer),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun installedSummary(version: String?): String = when {
    version == null -> stringResource(R.string.env_not_installed)
    version.isBlank() || version == "?" -> stringResource(R.string.env_installed)
    else -> stringResource(R.string.env_installed_ver, version)
}

private fun defaultAssistantName(context: Context): String? {
    val raw = runCatching {
        Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
    }.getOrNull()?.trim()
    if (raw.isNullOrEmpty() || raw == "null") return null
    val pkg = ComponentName.unflattenFromString(raw)?.packageName
        ?: raw.substringBefore('/').takeIf { it.isNotBlank() }
        ?: return null
    return runCatching {
        val pm = context.packageManager
        val ai = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(ai).toString().takeIf { it.isNotBlank() } ?: pkg
    }.getOrDefault(pkg)
}

private fun pkgVersion(pm: PackageManager, pkg: String): String? = try {
    pm.getPackageInfo(pkg, 0).versionName ?: "?"
} catch (_: Throwable) {
    null
}

private fun appVersionFull(c: Context): Pair<String, Long> = try {
    val pi = c.packageManager.getPackageInfo(c.packageName, 0)
    (pi.versionName ?: "?") to pi.longVersionCode
} catch (_: Throwable) {
    "?" to 0L
}

/** 用 root 强行停止 Google 应用，下次调用或后台拉起时重新加载模块。 */
private fun restartGoogle(): Boolean = runSu("am force-stop $PKG_GOOGLE").first == 0

/**
 * 重启超级小爱。语音唤醒被强行停止后不会自己恢复，要主动启动；开了米家设备控制时米家也要重启，
 * 并把小爱在后台拉起来，好提前连接设备。
 */
private fun restartXiaoAi(wake: Boolean, mijia: Boolean): Boolean {
    val cmd = buildList {
        if (mijia) add("am force-stop ${Hook.MIJIA}")
        add("am force-stop $PKG_XIAOAI")
        if (wake) {
            add("am force-stop $PKG_XIAOAI_WAKE")
            add("am start-foreground-service -n $PKG_XIAOAI_WAKE/.VoiceTriggerService")
        }
    }.joinToString(" && ")
    val ok = runSu(cmd).first == 0
    if (ok && mijia) runSu("timeout 4 content query --uri content://com.miui.voiceassist.xiaoai.manager.provider")
    return ok
}

/** 主页顶部状态卡片：浅绿底、大字“工作中”、右下角露出一半的大对号（未启用时是浅红底和叹号）。 */
@Composable
private fun StatusCard(active: Boolean, version: String) {
    val dark = isSystemInDarkTheme()
    val accent = if (active) Green else MiuixTheme.colorScheme.error
    val bg = when {
        active && dark -> Color(0xFF1B3A26)
        active -> Color(0xFFDFF8E5)
        dark -> Color(0xFF3F1F1F)
        else -> Color(0xFFFDE4E4)
    }
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(top = 12.dp, bottom = 12.dp),
        colors = CardDefaults.defaultColors(color = bg),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
            Icon(
                if (active) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .size(150.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 30.dp, y = 30.dp),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 18.dp, end = 110.dp),
            ) {
                Text(
                    stringResource(if (active) R.string.status_working else R.string.status_inactive),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (active) stringResource(R.string.status_version, version)
                    else stringResource(R.string.status_inactive_summary),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                value,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------- 功能

@Composable
private fun FeaturesPage(
    title: String,
    repo: SettingsRepo,
    isXiaomi: Boolean,
    micShare: MicShareState,
    micShareBusy: Boolean,
    micSharePending: Boolean,
    onToggleMicShare: (Boolean) -> Unit,
    onFeatureChanged: () -> Unit,
    bottom: Dp,
) {
    PageList(title, bottom = bottom, userScrollEnabled = gestureAxis.intValue != AXIS_H) {
        if (!repo.shared) item { NotSharedWarning() }

        item {
            SmallTitle(stringResource(R.string.features_section_general))
            Group {
                PrefSwitch(
                    repo,
                    Prefs.GOOGLE_ALWAYS_ON,
                    MiuixIcons.Regular.Update,
                    stringResource(R.string.pref_google_always_on_title),
                    stringResource(R.string.pref_google_always_on_sub),
                ) { onFeatureChanged() }
                PrefSwitch(
                    repo,
                    Prefs.GOOGLE_SCREEN_OFF,
                    MiuixIcons.Regular.Lock,
                    stringResource(R.string.pref_google_screen_off_title),
                    stringResource(R.string.pref_google_screen_off_sub),
                ) { onFeatureChanged() }
            }
        }

        if (isXiaomi) {
            item {
                var xiaoaiFixOn by remember { mutableStateOf(repo.getBool(Prefs.XIAOAI_FIX)) }
                SmallTitle(stringResource(R.string.features_section_xiaomi))
                Group {
                    PrefSwitch(
                        repo,
                        Prefs.XIAOAI_FIX,
                        MiuixIcons.Regular.Settings,
                        stringResource(R.string.pref_xiaoai_fix_title),
                        stringResource(R.string.pref_xiaoai_fix_sub),
                    ) { on ->
                        xiaoaiFixOn = on
                        onFeatureChanged()
                    }

                    if (xiaoaiFixOn) {
                        val micSummary = when {
                            !micShare.loaded -> stringResource(R.string.pref_xiaoai_mic_share_sub)
                            !micShare.hasRoot -> stringResource(R.string.pref_xiaoai_mic_share_no_root)
                            !micShare.moduleInstalled -> stringResource(R.string.pref_xiaoai_mic_share_no_module)
                            else -> stringResource(R.string.pref_xiaoai_mic_share_sub)
                        }
                        val micChecked = when {
                            !micShare.loaded -> repo.getBool(Prefs.XIAOAI_MIC_SHARE)
                            micShareBusy -> micSharePending
                            else -> micShare.enabled
                        }
                        SwitchPreference(
                            title = stringResource(R.string.pref_xiaoai_mic_share_title),
                            summary = micSummary,
                            startAction = { RowIcon(MiuixIcons.Regular.Tune) },
                            enabled = !micShare.loaded || (micShare.hasRoot && micShare.moduleInstalled),
                            checked = micChecked,
                            onCheckedChange = onToggleMicShare,
                        )
                    }
                    PrefSwitch(
                        repo,
                        Prefs.XIAOAI_OPEN_APPS,
                        MiuixIcons.Regular.Layers,
                        stringResource(R.string.pref_open_apps_title),
                        stringResource(R.string.pref_open_apps_sub),
                    ) { onFeatureChanged() }
                    PrefSwitch(
                        repo,
                        Prefs.XIAOAI_PRIVACY,
                        MiuixIcons.Regular.Hide,
                        stringResource(R.string.pref_privacy_title),
                        stringResource(R.string.pref_privacy_sub),
                    ) { onFeatureChanged() }
                    PrefSwitch(
                        repo,
                        Prefs.XIAOAI_NO_CONTACTS,
                        MiuixIcons.Regular.Contacts,
                        stringResource(R.string.pref_no_contacts_title),
                        stringResource(R.string.pref_no_contacts_sub),
                    ) { onFeatureChanged() }
                    MijiaItems(repo, onFeatureChanged)
                }
            }
        }
    }
}

/** 米家设备控制：开关、导入插件、已导入的插件。要靠小爱来说，所以放在 HyperOS 分组里 */
@Composable
private fun MijiaItems(repo: SettingsRepo, onFeatureChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(repo.getBool(Prefs.MIJIA_DEVICES)) }
    var plugins by remember { mutableStateOf(DevicePlugin.parseAll(repo.getString(Prefs.DEVICE_PLUGINS, ""))) }
    var detail by remember { mutableStateOf<DevicePlugin?>(null) }
    var showDetail by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    fun save(list: List<DevicePlugin>) {
        plugins = list
        repo.setString(Prefs.DEVICE_PLUGINS, JSONArray(list.map { it.toJson() }).toString())
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { readPluginFile(context, uri) }
            val plugin = runCatching { DevicePlugin(JSONObject(text ?: throw IOException(context.getString(R.string.plugin_read_failed)))) }
            plugin.onSuccess { p ->
                save(plugins.filter { it.model != p.model } + p)     // 同型号的旧插件直接替换
                Toast.makeText(context, context.getString(R.string.plugin_imported, p.name), Toast.LENGTH_SHORT).show()
            }.onFailure {
                error = it.message.orEmpty()
                showError = true
            }
        }
    }

    PrefSwitch(
        repo,
        Prefs.MIJIA_DEVICES,
        MiuixIcons.Regular.Community,
        stringResource(R.string.pref_mijia_title),
        stringResource(R.string.pref_mijia_sub),
    ) {
        on = it
        onFeatureChanged()
    }
    if (on) {
        PrefSwitch(
            repo,
            Prefs.MIJIA_KEEP_CONNECTED,
            MiuixIcons.Regular.Link,
            stringResource(R.string.pref_mijia_keep_title),
            stringResource(R.string.pref_mijia_keep_sub),
        )
        plugins.forEach { p ->
            ArrowPreference(
                title = p.name,
                summary = listOf(p.model, p.version).filter { it.isNotEmpty() }.joinToString(" · "),
                startAction = { RowIcon(MiuixIcons.Regular.Layers) },
                onClick = { detail = p; confirmDelete = false; showDetail = true },
            )
        }
        ArrowPreference(
            title = stringResource(R.string.plugin_import),
            summary = stringResource(R.string.plugin_import_sub),
            startAction = { RowIcon(MiuixIcons.Regular.Tune) },
            onClick = { runCatching { picker.launch(arrayOf("*/*")) } },
        )
        ArrowPreference(
            title = stringResource(R.string.plugin_docs),
            summary = stringResource(R.string.plugin_docs_sub),
            startAction = { RowIcon(MiuixIcons.Regular.Info) },
            onClick = { openUrl(context, MainActivity.REPO + "/blob/main/docs/PLUGIN.md") },
        )
    }

    PluginErrorDialog(showError, error) { showError = false }

    val p = detail
    OverlayDialog(
        show = showDetail && p != null,
        title = if (confirmDelete) stringResource(R.string.plugin_delete_confirm, p?.name.orEmpty()) else p?.name,
        summary = p?.author?.takeIf { it.isNotEmpty() && !confirmDelete }?.let { stringResource(R.string.plugin_author, it) },
        onDismissRequest = { showDetail = false },
    ) {
        if (p != null) {
            if (p.examples.isNotEmpty() && !confirmDelete) {
                Text(
                    stringResource(R.string.plugin_examples),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    p.examples.joinToString("\n"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                )
                Spacer(Modifier.height(24.dp))
            }
            // 删除要再确认一次，避免误点
            if (confirmDelete) {
                DialogButtons(
                    cancel = stringResource(android.R.string.cancel),
                    confirm = stringResource(R.string.plugin_delete),
                    onCancel = { confirmDelete = false },
                    onConfirm = { showDetail = false; save(plugins.filter { it.model != p.model }) },
                )
            } else {
                DialogButtons(
                    cancel = stringResource(R.string.plugin_delete),
                    confirm = stringResource(R.string.plugin_close),
                    onCancel = { confirmDelete = true },
                    onConfirm = { showDetail = false },
                )
            }
        }
    }
}

/** 导入失败的原因：完整显示，可以复制后发给 AI 修改 */
@Composable
private fun PluginErrorDialog(show: Boolean, error: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    OverlayDialog(
        show = show,
        title = stringResource(R.string.plugin_import_failed),
        onDismissRequest = onDismiss,
    ) {
        Text(
            error,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .verticalScroll(rememberScrollState()),
        )
        Spacer(Modifier.height(24.dp))
        DialogButtons(
            cancel = stringResource(R.string.plugin_copy_error),
            confirm = stringResource(R.string.plugin_close),
            onCancel = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("plugin error", error))
                onDismiss()
            },
            onConfirm = onDismiss,
        )
    }
}

/** 读插件文件，读不了或超过 256 KB 时返回 null */
private fun readPluginFile(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val max = 256 * 1024
        val buf = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (buf.size() <= max) {
            val n = input.read(chunk)
            if (n < 0) break
            buf.write(chunk, 0, n)
        }
        if (buf.size() > max) null else buf.toString("UTF-8").removePrefix("\uFEFF")
    }
}.getOrNull()

// ---------------------------------------------------------------- 设置

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Latest(val version: String) : UpdateState
    data class Available(val version: String, val url: String, val notes: String) : UpdateState
    data object Failed : UpdateState
}

@Composable
private fun SettingsPage(
    repo: SettingsRepo,
    title: String,
    floating: Boolean, setFloating: (Boolean) -> Unit,
    blur: Boolean, setBlur: (Boolean) -> Unit,
    bottom: Dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val verName = remember { appVersionFull(context).first }
    var update by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var showNotes by remember { mutableStateOf(false) }
    val icon = remember {
        context.packageManager.getApplicationIcon(context.packageName).toBitmap(256, 256).asImageBitmap()
    }

    fun checkNow() {
        if (update == UpdateState.Checking) return
        update = UpdateState.Checking
        scope.launch {
            update = withContext(Dispatchers.IO) {
                runCatching { UpdateCheck.fetchLatest() }.fold(
                    onSuccess = { r ->
                        if (UpdateCheck.compare(r.version, verName) > 0)
                            UpdateState.Available(r.version, r.url, UpdateCheck.notes(r.body, context.resources.configuration.locales[0]))
                        else UpdateState.Latest(r.version)
                    },
                    onFailure = { UpdateState.Failed },
                )
            }
            if (update is UpdateState.Available) showNotes = true
        }
    }

    PageList(title, bottom = bottom, userScrollEnabled = gestureAxis.intValue != AXIS_H) {
        item {
            SmallTitle(stringResource(R.string.settings_section_general))
            Group {
                val options = listOf(stringResource(R.string.lang_system)) + AppLanguage.NATIVE_NAMES
                var lang by remember { mutableIntStateOf(AppLanguage.current(context)) }
                val configuration = LocalConfiguration.current
                LaunchedEffect(configuration) { lang = AppLanguage.current(context) }
                OverlayDropdownPreference(
                    title = stringResource(R.string.main_language_title),
                    summary = stringResource(R.string.lang_summary),
                    startAction = { RowIcon(MiuixIcons.Regular.Translate) },
                    items = options,
                    selectedIndex = lang,
                    onSelectedIndexChange = { i ->
                        if (i != lang) {
                            lang = i
                            val activity = context as? Activity
                            // 等下拉菜单和屏幕变暗的淡出动画放完再切：动画中途切语言会让整个屏幕闪一下
                            if (activity != null) scope.launch {
                                delay(450)
                                AppLanguage.set(activity, i)
                            }
                        }
                    },
                )
                SwitchPreference(
                    title = stringResource(R.string.pref_floating_nav),
                    summary = stringResource(R.string.pref_floating_nav_summary),
                    startAction = { RowIcon(MiuixIcons.Regular.Layers) },
                    checked = floating,
                    onCheckedChange = setFloating,
                )
                if (floating) SwitchPreference(
                    title = stringResource(R.string.pref_nav_blur),
                    summary = stringResource(R.string.pref_nav_blur_summary),
                    startAction = { RowIcon(MiuixIcons.Regular.Hide) },
                    checked = blur,
                    onCheckedChange = setBlur,
                )
            }
        }

        item {
            SmallTitle(stringResource(R.string.settings_section_update))
            Group {
                var auto by remember { mutableStateOf(repo.getBool(Prefs.AUTO_UPDATE, true)) }
                SwitchPreference(
                    title = stringResource(R.string.settings_auto_update),
                    summary = stringResource(R.string.settings_auto_update_sub),
                    startAction = { RowIcon(MiuixIcons.Regular.Refresh) },
                    checked = auto,
                    onCheckedChange = { auto = it; repo.setBool(Prefs.AUTO_UPDATE, it) },
                )
                val u = update
                ArrowPreference(
                    title = if (u is UpdateState.Available) stringResource(R.string.settings_new_version, u.version)
                    else stringResource(R.string.settings_check_now),
                    summary = when (u) {
                        UpdateState.Idle -> stringResource(R.string.settings_version, verName)
                        UpdateState.Checking -> stringResource(R.string.settings_checking)
                        is UpdateState.Latest -> stringResource(R.string.settings_up_to_date, verName)
                        is UpdateState.Available -> stringResource(R.string.settings_tap_to_download, verName)
                        UpdateState.Failed -> stringResource(R.string.settings_check_failed)
                    },
                    startAction = { RowIcon(MiuixIcons.Regular.Update) },
                    enabled = u != UpdateState.Checking,
                    endActions = { if (u == UpdateState.Checking) Spinner() },
                    onClick = { if (u is UpdateState.Available) showNotes = true else checkNow() },
                )
            }
        }

        item {
            SmallTitle(stringResource(R.string.settings_section_about))
            Group {
                BasicComponent(
                    title = stringResource(R.string.app_name),
                    summary = stringResource(R.string.settings_version, verName),
                    startAction = {
                        Image(
                            icon,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 16.dp).size(40.dp).clip(RoundedCornerShape(10.dp)),
                        )
                    },
                )
                listOf(
                    Triple(MiuixIcons.Regular.Link, R.string.settings_project, MainActivity.REPO),
                    Triple(MiuixIcons.Regular.Report, R.string.settings_issues, MainActivity.REPO + "/issues"),
                    Triple(MiuixIcons.Regular.Contacts, R.string.settings_author, "https://github.com/GXGLoveYoimiya"),
                    Triple(MiuixIcons.Regular.Community, R.string.settings_blog, "https://gxgloveyoimiya.github.io"),
                    Triple(MiuixIcons.Regular.Favorites, R.string.settings_donate, "https://gxgloveyoimiya.github.io/donate"),
                ).forEach { (ic, label, url) ->
                    ArrowPreference(
                        title = stringResource(label),
                        summary = url.removePrefix("https://"),
                        startAction = { RowIcon(ic) },
                        onClick = { openUrl(context, url) },
                    )
                }
                BasicComponent(
                    title = stringResource(R.string.settings_license),
                    summary = stringResource(R.string.settings_license_gpl3),
                    startAction = { RowIcon(MiuixIcons.Regular.Info) },
                )
            }
        }
    }

    val avail = update as? UpdateState.Available
    OverlayDialog(
        show = showNotes && avail != null,
        title = avail?.let { stringResource(R.string.update_title, it.version) },
        onDismissRequest = { showNotes = false },
    ) {
        if (avail != null) {
            Text(
                listOf(stringResource(R.string.update_text, verName), avail.notes)
                    .filter { it.isNotEmpty() }.joinToString("\n\n"),
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(24.dp))
            DialogButtons(
                cancel = stringResource(R.string.update_later),
                confirm = stringResource(R.string.update_download),
                onCancel = { showNotes = false },
                onConfirm = { showNotes = false; openUrl(context, avail.url) },
            )
        }
    }
}
