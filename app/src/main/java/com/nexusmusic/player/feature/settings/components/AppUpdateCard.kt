package com.nexusmusic.player.feature.settings.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexusmusic.player.data.update.UpdateDownloadManager
import com.nexusmusic.player.data.update.UpdateStatus
import com.nexusmusic.player.feature.update.AppUpdateViewModel
import java.io.File

private val Ivory = Color(0xFFF4F0E6)
private val Grey = Color(0xFFA5A1B4)
private val Peach = Color(0xFFEBC9A0)
private val Violet = Color(0xFF9B7BFF)
private val Danger = Color(0xFFFF777F)

@Composable
fun AppUpdateCard(
    modifier: Modifier = Modifier,
    surface: Color = Color(0xFF14141D),
    border: Color = Color(0xFF302C40),
    highlight: Color = Violet,
    updateViewModel: AppUpdateViewModel = viewModel()
) {
    val state by updateViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showNotes by rememberSaveable { mutableStateOf(false) }

    // Opening this section refreshes a stale result.
    LaunchedEffect(Unit) { updateViewModel.checkIfStale() }

    fun install() {
        updateViewModel.prepareInstall { apk ->
            if (!openInstaller(context, apk)) {
                updateViewModel.showDetail("No installer is available on this device.")
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (context.packageManager.canRequestPackageInstalls()) {
            install()
        } else {
            updateViewModel.showDetail(
                "Permission not granted. Allow NEXUS Music to install apps to continue."
            )
        }
    }

    fun requestInstall() {
        if (context.packageManager.canRequestPackageInstalls()) {
            install()
            return
        }

        try {
            permissionLauncher.launch(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                )
            )
        } catch (e: ActivityNotFoundException) {
            updateViewModel.showDetail(
                "Open Android Settings and allow installs from NEXUS Music."
            )
        }
    }

    val icon = remember {
        context.packageManager
            .getApplicationIcon(context.packageName)
            .toBitmap(144, 144)
            .asImageBitmap()
    }

    val shape = RoundedCornerShape(24.dp)
    val release = state.release
    val hasUpdate = state.status == UpdateStatus.AVAILABLE ||
            state.status == UpdateStatus.DOWNLOADING ||
            state.status == UpdateStatus.VERIFYING ||
            state.status == UpdateStatus.READY ||
            state.status == UpdateStatus.DOWNLOAD_FAILED

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surface)
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        if (hasUpdate) Peach else highlight.copy(alpha = 0.6f),
                        border
                    )
                ),
                shape
            )
            .animateContentSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(15.dp))
            )
            Column {
                Text(
                    "NEXUS Music",
                    color = Ivory,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Installed version ${state.installedVersion}",
                    color = Grey,
                    fontSize = 12.sp
                )
            }
        }

        InfoLine("Latest version", release?.versionName ?: "Not checked yet")
        InfoLine(
            "Last checked",
            if (state.lastCheckedMillis == 0L) {
                "Never"
            } else {
                DateUtils.formatDateTime(
                    context,
                    state.lastCheckedMillis,
                    DateUtils.FORMAT_SHOW_DATE or
                            DateUtils.FORMAT_SHOW_TIME or
                            DateUtils.FORMAT_ABBREV_MONTH
                )
            }
        )

        if (!state.isConfigured) {
            Text(
                "Updates are not set up in this build. Add the GitHub " +
                        "owner and repository to gradle.properties.",
                color = Peach,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            return@Column
        }

        AnimatedContent(
            targetState = state.status,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "updateStatus"
        ) { status ->
            Text(
                text = if (status == UpdateStatus.READY) {
                    "UPDATE READY\n${status.message}"
                } else {
                    status.message
                },
                color = when (status) {
                    UpdateStatus.CHECK_FAILED,
                    UpdateStatus.DOWNLOAD_FAILED -> Danger
                    UpdateStatus.AVAILABLE,
                    UpdateStatus.READY -> Peach
                    else -> Ivory
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        state.detail?.let {
            Text(it, color = Grey, fontSize = 12.sp, lineHeight = 17.sp)
        }

        if (hasUpdate && release != null && release.apkSize > 0) {
            InfoLine(
                "Download size",
                Formatter.formatShortFileSize(context, release.apkSize)
            )
        }

        if (state.status == UpdateStatus.CHECKING ||
            state.status == UpdateStatus.VERIFYING
        ) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = highlight,
                trackColor = border
            )
        }

        if (state.status == UpdateStatus.DOWNLOADING) {
            val target = if (state.totalBytes > 0) {
                (state.downloadedBytes.toFloat() / state.totalBytes)
                    .coerceIn(0f, 1f)
            } else {
                0f
            }
            val progress by animateFloatAsState(target, label = "download")

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = Peach,
                trackColor = border
            )
            InfoLine(
                "${(target * 100).toInt()}%",
                Formatter.formatShortFileSize(context, state.downloadedBytes) +
                        " of " +
                        Formatter.formatShortFileSize(context, state.totalBytes)
            )
        }

        AnimatedVisibility(visible = hasUpdate && release != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showNotes = !showNotes }
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = if (showNotes) "What's New  −" else "What's New  +",
                    color = highlight,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                if (showNotes && release != null) {
                    Text(
                        text = release.title,
                        modifier = Modifier.padding(top = 8.dp),
                        color = Ivory,
                        fontSize = 13.sp
                    )
                    Text(
                        text = release.notes
                            .replace(Regex("(?m)^#+\\s*"), "")
                            .replace("**", "")
                            .ifBlank { "No release notes." },
                        modifier = Modifier.padding(top = 6.dp),
                        color = Grey,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        when (state.status) {
            UpdateStatus.AVAILABLE,
            UpdateStatus.DOWNLOAD_FAILED ->
                PrimaryButton("DOWNLOAD UPDATE", updateViewModel::download)

            UpdateStatus.READY ->
                PrimaryButton("INSTALL UPDATE", ::requestInstall)

            UpdateStatus.DOWNLOADING ->
                SecondaryButton("CANCEL DOWNLOAD", border, updateViewModel::cancel)

            else -> Unit
        }

        if (state.status != UpdateStatus.DOWNLOADING &&
            state.status != UpdateStatus.VERIFYING
        ) {
            SecondaryButton(
                text = "CHECK FOR UPDATES",
                border = border,
                onClick = { updateViewModel.checkNow() },
                enabled = state.status != UpdateStatus.CHECKING
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = Grey, fontSize = 12.sp)
        Text(value, color = Ivory, fontSize = 12.sp)
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Peach,
            contentColor = Color(0xFF17131F)
        )
    ) {
        Text(text, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun SecondaryButton(
    text: String,
    border: Color,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ivory)
    ) {
        Text(text, fontSize = 12.sp, letterSpacing = 1.sp)
    }
}

/** Opens Android's own install confirmation screen. */
private fun openInstaller(context: Context, apk: File): Boolean = try {
    val uri = FileProvider.getUriForFile(
        context, "${context.packageName}.updates", apk
    )

    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, UpdateDownloadManager.APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    true
} catch (e: ActivityNotFoundException) {
    false
}