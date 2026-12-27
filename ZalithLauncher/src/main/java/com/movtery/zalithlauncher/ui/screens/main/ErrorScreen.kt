/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.ui.activities.CrashType
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.ScalingActionButton
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.theme.backgroundColor
import com.movtery.zalithlauncher.ui.theme.onBackgroundColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

private data class SmartCrashDiagnosis(
    val title: String,
    val cause: String,
    val suspect: String?,
    val steps: List<String>,
    val snippet: String?,
    val accent: Color
)

/**
 * Lightweight offline crash analyzer — runs ONLY when ErrorScreen is opened,
 * reads at most the last 64 KB of the newest log/crash file on Dispatchers.IO.
 */
private fun analyzeLatestCrashLog(context: Context): SmartCrashDiagnosis? {
    val candidates = mutableListOf<File>()
    val roots = listOfNotNull(
        context.getExternalFilesDir(null),
        context.filesDir
    )
    roots.forEach { root ->
        if (!root.exists()) return@forEach
        runCatching {
            root.walkTopDown().maxDepth(4).filter { f ->
                f.isFile && f.length() > 0 && (
                    f.name.equals("latestlog.txt", ignoreCase = true) ||
                        f.name.equals("latest.log", ignoreCase = true) ||
                        (f.name.startsWith("crash-", ignoreCase = true) && f.name.endsWith(".txt", ignoreCase = true))
                    )
            }.forEach { candidates.add(it) }
        }
    }

    val newest = candidates.maxByOrNull { it.lastModified() } ?: return null
    val tailText = runCatching { readFileTail(newest, 65536) }.getOrNull() ?: return null
    if (tailText.isBlank()) return null

    val lower = tailText.lowercase()
    val errorSnippet = tailText.lineSequence()
        .filter { line ->
            line.contains("Caused by:", ignoreCase = true) ||
                line.contains("Exception", ignoreCase = true) ||
                line.contains("Error", ignoreCase = true) ||
                line.contains("ERROR]", ignoreCase = true)
        }
        .toList()
        .lastOrNull()
        ?.trim()
        ?.take(180)

    // 1. Out of Memory
    if (lower.contains("outofmemoryerror") || lower.contains("java heap space") || lower.contains("gc overhead limit exceeded")) {
        return SmartCrashDiagnosis(
            title = "نفاد الرام (Out of Memory)",
            cause = "الذاكرة المخصصة للعبة امتلأت بالكامل أثناء التحميل أو اللعب.",
            suspect = "إعدادات الرام أو المودات/الشيدرز الثقيلة",
            steps = listOf(
                "لو جهازك 4 جيجا رام، اضبط الرام بين 1800 و 2048 MB فقط.",
                "قلل مسافة الرندر (Render Distance) إلى 6–8 chunks.",
                "عطّل الشيدرز أو المودات الثقيلة وجرّب مرة أخرى."
            ),
            snippet = errorSnippet,
            accent = Color(0xFFE57373)
        )
    }

    // 2. Missing Mod Dependencies
    if (lower.contains("modresolutionexception") ||
        lower.contains("could not find required mod") ||
        lower.contains("requires any version of") ||
        lower.contains("missing or unsupported mandatory dependencies") ||
        lower.contains("incompatible mods found")
    ) {
        val depRegex = Regex("""(?:requires any version of|Mod '([^']+)' requires|could not find required mod:?)\s*['"]?([a-zA-Z0-9_.\-:]+)['"]?""", RegexOption.IGNORE_CASE)
        val suspect = depRegex.find(tailText)?.groupValues?.lastOrNull { it.isNotBlank() }
        return SmartCrashDiagnosis(
            title = "مكتبة أو مود أساسي ناقص",
            cause = "أحد المودات يحتاج إلى مود/مكتبة إضافية غير موجودة أو بإصدار غير متوافق.",
            suspect = suspect,
            steps = listOf(
                "افتح إدارة المودات وتأكد من تحميل المكتبة الناقصة.",
                "تأكد أن إصدار المكتبة يطابق نفس إصدار ماينكرافت واللودر (Fabric / Forge).",
                "إذا لم تجد المكتبة، عطّل المود الذي يطلبها مؤقتاً."
            ),
            snippet = errorSnippet,
            accent = Color(0xFFFFB74D)
        )
    }

    // 3. Java Version Mismatch
    if (lower.contains("unsupportedclassversionerror") || lower.contains("compiled by a more recent version of the java runtime")) {
        return SmartCrashDiagnosis(
            title = "إصدار Java غير مناسب",
            cause = "اللعبة أو أحد المودات مبني على إصدار Java أحدث من المختار حالياً.",
            suspect = "إعدادات Java في اللانشر",
            steps = listOf(
                "لإصدار 1.16.5 فأقدم: اختر Java 8.",
                "لإصدار 1.18 حتى 1.20.4: اختر Java 17.",
                "لإصدار 1.20.5 فأحدث: اختر Java 21."
            ),
            snippet = errorSnippet,
            accent = Color(0xFFFFB74D)
        )
    }

    // 4. Duplicate Mods
    if (lower.contains("found duplicate mods") || lower.contains("duplicate mod") || lower.contains("is already loaded")) {
        return SmartCrashDiagnosis(
            title = "مود مكرر مرتين",
            cause = "يوجد نسختان من نفس المود داخل مجلد mods.",
            suspect = "مجلد المودات (mods)",
            steps = listOf(
                "افتح قائمة المودات وابحث عن الاسم المكرر.",
                "احذف النسخة القديمة وأبقِ على أحدث نسخة فقط."
            ),
            snippet = errorSnippet,
            accent = Color(0xFFFFB74D)
        )
    }

    // 5. Mixin Conflict
    if (lower.contains("mixinapplyerror") || lower.contains("mixintransformererror") || lower.contains("critical injection failure")) {
        val modRegex = Regex("""([a-z0-9_]+\.mixins\.json)""", RegexOption.IGNORE_CASE)
        val suspect = modRegex.find(tailText)?.groupValues?.getOrNull(1)
        return SmartCrashDiagnosis(
            title = "تعارض بين مودين (Mixin Conflict)",
            cause = "مودان يحاولان تعديل نفس الجزء داخل اللعبة في نفس الوقت.",
            suspect = suspect,
            steps = listOf(
                "لو أضفت موداً مؤخراً، عطّله وجرّب التشغيل.",
                "تأكد أن جميع المودات متوافقة مع نفس إصدار اللعبة واللودر.",
                "حدّث المود المذكور أعلاه (إن وجد) لأحدث إصدار."
            ),
            snippet = errorSnippet,
            accent = Color(0xFFE57373)
        )
    }

    // 6. Renderer / OpenGL / EGL / Shader
    if (lower.contains("failed to create context") ||
        lower.contains("egl_") ||
        lower.contains("gl_invalid") ||
        lower.contains("libmobileglues") ||
        lower.contains("libltw") ||
        lower.contains("shader compilation failed")
    ) {
        return SmartCrashDiagnosis(
            title = "مشكلة في الريندر أو الشيدرز",
            cause = "محرك الرسوميات (Renderer) أو الشيدر واجه خطأ أثناء رسم اللعبة.",
            suspect = "إعدادات الريندر (MobileGlues / LTW)",
            steps = listOf(
                "بدّل من إعدادات Renderer بين MobileGlues و LTW.",
                "جرّب تفعيل وضع «الاستقرار» في شاشة الريندر.",
                "إذا كنت تستخدم شيدر، أوقفه وجرّب مرة أخرى."
            ),
            snippet = errorSnippet,
            accent = Color(0xFF64B5F6)
        )
    }

    // 7. Incompatible Class/Method
    if (lower.contains("classnotfoundexception") || lower.contains("noclassdeffounderror") || lower.contains("nosuchmethoderror")) {
        return SmartCrashDiagnosis(
            title = "مود غير متوافق مع الإصدار",
            cause = "مود يستدعي دالة أو ملفاً غير موجود في هذا الإصدار من اللعبة أو مكتبة أخرى.",
            suspect = null,
            steps = listOf(
                "تأكد أن كل المودات مخصصة لنفس رقم إصدار ماينكرافت.",
                "حدّث المودات الأساسية (مثل Fabric API أو Architectury).",
                "جرّب تعطيل آخر مود قمت بإضافته."
            ),
            snippet = errorSnippet,
            accent = Color(0xFFFFB74D)
        )
    }

    // 8. Generic helpful fallback
    if (errorSnippet != null) {
        return SmartCrashDiagnosis(
            title = "تشخيص سريع من آخر سجل",
            cause = "لم يطابق العطل أحد الأنماط الشائعة، لكن هذا آخر سطر خطأ تم العثور عليه في السجل.",
            suspect = null,
            steps = listOf(
                "راجع المقتطف أدناه لمعرفة اسم المود أو الملف المسبب.",
                "يمكنك استخدام زر «مشاركة السجلات» لإرساله لو احتجت مساعدة."
            ),
            snippet = errorSnippet,
            accent = Color(0xFF90CAF9)
        )
    }

    return null
}

private fun readFileTail(file: File, maxBytes: Int): String {
    RandomAccessFile(file, "r").use { raf ->
        val length = raf.length()
        val toRead = minOf(length, maxBytes.toLong()).toInt()
        val start = length - toRead
        raf.seek(start)
        val buffer = ByteArray(toRead)
        raf.readFully(buffer)
        return String(buffer, Charsets.UTF_8)
    }
}

@Composable
private fun SmartDiagnosisCard(diagnosis: SmartCrashDiagnosis) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = diagnosis.accent.copy(alpha = 0.2f)
                ) {
                    Text(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        text = "تحليل ذكي",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = diagnosis.accent
                    )
                }
                Text(
                    text = diagnosis.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = diagnosis.cause,
                style = MaterialTheme.typography.bodyMedium
            )

            diagnosis.suspect?.takeIf { it.isNotBlank() }?.let { suspect ->
                Text(
                    text = "المشتبه به: $suspect",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = diagnosis.accent
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "خطوات الحل المقترحة:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                diagnosis.steps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            diagnosis.snippet?.takeIf { it.isNotBlank() }?.let { snippet ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Text(
                        modifier = Modifier.padding(8.dp),
                        text = snippet,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        maxLines = 4
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorScreen(
    crashType: CrashType,
    shareLogs: Boolean = true,
    canUpload: Boolean = false,
    canRestart: Boolean = true,
    onShareLogsClick: () -> Unit = {},
    onUploadClick: () -> Unit = {},
    onRestartClick: () -> Unit = {},
    onExitClick: () -> Unit = {},
    onOrientationChanged: (Int) -> Unit = {},
    body: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    var diagnosis by remember { mutableStateOf<SmartCrashDiagnosis?>(null) }

    LaunchedEffect(crashType) {
        if (crashType == CrashType.GAME_CRASH) {
            diagnosis = withContext(Dispatchers.IO) {
                analyzeLatestCrashLog(context)
            }
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val enrichedBody: @Composable ColumnScope.() -> Unit = {
        diagnosis?.let {
            SmartDiagnosisCard(diagnosis = it)
        }
        body()
    }

    if (isLandscape) {
        ErrorScreenLandscape(
            crashType = crashType,
            shareLogs = shareLogs,
            canUpload = canUpload,
            canRestart = canRestart,
            onShareLogsClick = onShareLogsClick,
            onUploadClick = onUploadClick,
            onRestartClick = onRestartClick,
            onExitClick = onExitClick,
            onRotateClick = {
                onOrientationChanged(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
            },
            body = enrichedBody
        )
    } else {
        ErrorScreenPortrait(
            crashType = crashType,
            shareLogs = shareLogs,
            canUpload = canUpload,
            canRestart = canRestart,
            onShareLogsClick = onShareLogsClick,
            onUploadClick = onUploadClick,
            onRestartClick = onRestartClick,
            onExitClick = onExitClick,
            onRotateClick = {
                onOrientationChanged(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            },
            body = enrichedBody
        )
    }
}

/**
 * 崩溃页面（横屏页面）
 */
@Composable
private fun ErrorScreenLandscape(
    crashType: CrashType,
    shareLogs: Boolean,
    canUpload: Boolean,
    canRestart: Boolean,
    onShareLogsClick: () -> Unit,
    onUploadClick: () -> Unit,
    onRestartClick: () -> Unit,
    onExitClick: () -> Unit,
    onRotateClick: () -> Unit,
    body: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        topBar = {
            val text = when (crashType) {
                CrashType.LAUNCHER_CRASH -> stringResource(R.string.crash_launcher_title, BuildKeys.LAUNCHER_NAME)
                CrashType.GAME_CRASH -> BuildKeys.LAUNCHER_NAME
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = text)
                IconButton(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp),
                    onClick = onRotateClick
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fullscreen_exit),
                        contentDescription = null
                    )
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
        containerColor = backgroundColor(),
        contentColor = onBackgroundColor(),
        contentWindowInsets = if (LauncherSettings.launcherFullScreen.state) {
            WindowInsets()
        } else {
            WindowInsets.safeContent.only(WindowInsetsSides.Horizontal)
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ErrorContent(
                modifier = Modifier.weight(7f),
                body = body
            )

            ActionLayout(
                modifier = Modifier.weight(3f),
                crashType = crashType,
                shareLogs = shareLogs,
                canUpload = canUpload,
                canRestart = canRestart,
                onShareLogsClick = onShareLogsClick,
                onUploadClick = onUploadClick,
                onRestartClick = onRestartClick,
                onExitClick = onExitClick
            )
        }
    }
}

/**
 * 崩溃页面（竖屏版本）
 */
@Composable
private fun ErrorScreenPortrait(
    crashType: CrashType,
    shareLogs: Boolean,
    canUpload: Boolean,
    canRestart: Boolean,
    onShareLogsClick: () -> Unit,
    onUploadClick: () -> Unit,
    onRestartClick: () -> Unit,
    onExitClick: () -> Unit,
    onRotateClick: () -> Unit,
    body: @Composable ColumnScope.() -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                title = {
                    Text(text = BuildKeys.LAUNCHER_NAME)
                },
                actions = {
                    IconButton(onClick = onRotateClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mobile_rotate_filled),
                            contentDescription = null
                        )
                    }

                    Row {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.generic_more)
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            if (canUpload) {
                                DropdownMenuItem(
                                    text = { MarqueeText(text = stringResource(R.string.crash_link_share_button)) },
                                    onClick = {
                                        showMenu = false
                                        onUploadClick()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { MarqueeText(text = stringResource(R.string.crash_share_logs)) },
                                onClick = {
                                    showMenu = false
                                    onShareLogsClick()
                                },
                                enabled = shareLogs
                            )
                            if (canRestart) {
                                DropdownMenuItem(
                                    text = { MarqueeText(text = stringResource(R.string.crash_restart)) },
                                    onClick = {
                                        showMenu = false
                                        onRestartClick()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { MarqueeText(text = stringResource(R.string.crash_exit)) },
                                onClick = {
                                    showMenu = false
                                    onExitClick()
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScrollWithBar(rememberScrollState())
                .padding(all = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.crash_type,
                    stringResource(crashType.textRes)
                )
            )

            if (crashType == CrashType.LAUNCHER_CRASH) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.crash_launcher_title, BuildKeys.LAUNCHER_NAME)
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    content = body
                )
            } else {
                body()
            }
        }
    }
}

@Composable
private fun ErrorContent(
    modifier: Modifier = Modifier,
    body: @Composable ColumnScope.() -> Unit
) {
    BackgroundCard(
        modifier = modifier,
        influencedByBackground = false,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollWithBar(state = rememberScrollState())
                .padding(all = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = body
        )
    }
}

@Composable
private fun ActionLayout(
    modifier: Modifier = Modifier,
    crashType: CrashType,
    shareLogs: Boolean,
    canUpload: Boolean,
    canRestart: Boolean,
    onShareLogsClick: () -> Unit = {},
    onUploadClick: () -> Unit = {},
    onRestartClick: () -> Unit = {},
    onExitClick: () -> Unit = {}
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = stringResource(
                    R.string.crash_type,
                    stringResource(crashType.textRes)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom)
        ) {
            if (canUpload) {
                ScalingActionButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onUploadClick
                ) {
                    MarqueeText(text = stringResource(R.string.crash_link_share_button))
                }
            }
            if (shareLogs) {
                ScalingActionButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onShareLogsClick
                ) {
                    MarqueeText(text = stringResource(R.string.crash_share_logs))
                }
            }
            if (canRestart) {
                ScalingActionButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onRestartClick
                ) {
                    MarqueeText(text = stringResource(R.string.crash_restart))
                }
            }
            ScalingActionButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onExitClick
            ) {
                MarqueeText(text = stringResource(R.string.crash_exit))
            }
        }
    }
}

@Preview
@Composable
private fun PreviewErrorScreen() {
    MaterialExpressiveTheme {
        ErrorScreen(
            crashType = CrashType.LAUNCHER_CRASH,
            shareLogs = true,
            canUpload = true,
            canRestart = true,
            onShareLogsClick = {},
            onUploadClick = {},
            onRestartClick = {},
            onExitClick = {},
            body = {}
        )
    }
}
