package com.sakhuwood.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.BuildConfig
import com.sakhuwood.app.ui.theme.AppColors
import com.sakhuwood.app.update.UpdateInfo
import com.sakhuwood.app.update.UpdateState
import java.util.Locale

private fun fmtMb(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))

@Composable
fun UpdateDialog(
    state: UpdateState,
    onStartDownload: (UpdateInfo) -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit,
    onOpenReleases: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    when (state) {
        UpdateState.Idle, UpdateState.Checking, UpdateState.UpToDate -> return

        is UpdateState.Available -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Color.White,
                title = {
                    Text(
                        text = "Update Available",
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = AppColors.Warm, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}  →  v${state.info.versionName}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppColors.Accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        if (state.info.notes.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = state.info.notes,
                                    fontSize = 12.5.sp,
                                    color = AppColors.Ink,
                                    lineHeight = 18.sp,
                                )
                            }
                        } else {
                            Text(
                                text = "A new version of Sakhu Wood is ready to download and install. Your saved designs and data will be kept.",
                                fontSize = 12.5.sp,
                                color = AppColors.Muted,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onStartDownload(state.info) },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent),
                    ) {
                        Text("Update Now", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Later", color = AppColors.Muted)
                    }
                },
            )
        }

        is UpdateState.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = Color.White,
                title = {
                    Text(
                        text = "Downloading v${state.info.versionName}…",
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (state.totalBytes > 0) {
                            LinearProgressIndicator(
                                progress = { state.progress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = AppColors.Accent,
                                trackColor = AppColors.Warm,
                            )
                            Text(
                                text = "${state.progress}%  (${fmtMb(state.downloadedBytes)} / ${fmtMb(state.totalBytes)})",
                                fontSize = 12.5.sp,
                                color = AppColors.Muted,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = AppColors.Accent,
                                trackColor = AppColors.Warm,
                            )
                            Text(
                                text = "${fmtMb(state.downloadedBytes)} downloaded…",
                                fontSize = 12.5.sp,
                                color = AppColors.Muted,
                            )
                        }
                    }
                },
                confirmButton = {},
            )
        }

        is UpdateState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Color.White,
                title = {
                    Text(
                        text = "Ready to Install",
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                },
                text = {
                    Text(
                        text = if (state.needsInstallPermission) {
                            "Allow \"Install unknown apps\" for Sakhu Wood in Settings, then return and tap Install."
                        } else {
                            "v${state.info.versionName} has finished downloading. Tap Install to update — your saved designs stay safe."
                        },
                        fontSize = 13.sp,
                        color = AppColors.Ink,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent),
                    ) {
                        Text(if (state.needsInstallPermission) "Open Settings" else "Install", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = AppColors.Muted)
                    }
                },
            )
        }

        is UpdateState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Color.White,
                title = {
                    Text(
                        text = "Update Check Failed",
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                },
                text = {
                    Text(
                        text = state.message,
                        fontSize = 13.sp,
                        color = AppColors.Ink,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (state.info != null) onStartDownload(state.info) else onRetry()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent),
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onOpenReleases(state.info?.releasePageUrl) }) {
                        Text("Open Releases", color = AppColors.WoodDark)
                    }
                },
            )
        }
    }
}
