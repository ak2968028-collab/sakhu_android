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

@Composable
fun UpdateDialog(
    state: UpdateState,
    onDownload: (UpdateInfo) -> Unit,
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
                                text = "A new version of Sakhu Wood is ready. Tap Download Update to open it in your browser — your saved designs and data will be kept.",
                                fontSize = 12.5.sp,
                                color = AppColors.Muted,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onDownload(state.info) },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent),
                    ) {
                        Text("Download Update", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Later", color = AppColors.Muted)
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
                        onClick = onRetry,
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
