package com.sakhuwood.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.sakhuwood.app.data.BankDetails
import com.sakhuwood.app.data.ShopInfo
import com.sakhuwood.app.pdf.ShareUtils
import com.sakhuwood.app.ui.components.AppCard
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.theme.AppColors

/**
 * Single-screen non-scrollable Shop Info, Bank Details (tap-to-copy) & Map view.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapScreen(onToast: (String) -> Unit) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // 1. Shop Details Card
        AppCard(contentPadding = PaddingValues(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ShopInfo.NAME,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "GSTIN: ${ShopInfo.GSTIN}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Accent,
                    )
                }
                PillButton(
                    label = "Directions",
                    icon = Icons.Outlined.Directions,
                    height = 38.dp,
                    fontSize = 11.5f,
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ShopInfo.MAPS_OPEN_URL)))
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocationOn, null, tint = AppColors.Accent, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(ShopInfo.ADDRESS, fontSize = 11.5.sp, color = AppColors.Muted, maxLines = 2)
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, null, tint = AppColors.Accent, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(ShopInfo.HOURS, fontSize = 11.sp, color = AppColors.Muted)
            }
        }

        // 2. Bank Details (tap-to-copy chips)
        AppCard(contentPadding = PaddingValues(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.AccountBalance, null, tint = AppColors.Accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Bank Details",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.WoodDark,
                    modifier = Modifier.weight(1f),
                )
                Text("Tap to copy", fontSize = 10.sp, color = AppColors.Muted)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                BankChip("A/C No", BankDetails.ACCOUNT_NUMBER, Modifier.weight(1.3f)) {
                    ShareUtils.copyToClipboard(context, "A/C No", BankDetails.ACCOUNT_NUMBER)
                    onToast("Account number copied")
                }
                BankChip("IFSC", BankDetails.IFSC_CODE, Modifier.weight(1f)) {
                    ShareUtils.copyToClipboard(context, "IFSC", BankDetails.IFSC_CODE)
                    onToast("IFSC copied")
                }
            }
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                BankChip("Name", BankDetails.ACCOUNT_NAME, Modifier.weight(1f)) {
                    ShareUtils.copyToClipboard(context, "Name", BankDetails.ACCOUNT_NAME)
                    onToast("Name copied")
                }
                BankChip("Branch", "Bahramghat UP 225201", Modifier.weight(1f)) {
                    ShareUtils.copyToClipboard(context, "Branch", BankDetails.BRANCH_ADDRESS)
                    onToast("Branch copied")
                }
            }
        }

        // 3. Embedded Google Map filling remaining screen space!
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(4.dp),
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        loadUrl(ShopInfo.MAPS_EMBED_URL)
                    }
                },
            )
        }
    }
}

@Composable
private fun BankChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = AppColors.Bg,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, AppColors.Border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label.uppercase(), fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.Muted)
                Text(
                    value,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Outlined.ContentCopy, null, tint = AppColors.WoodLight, modifier = Modifier.size(13.dp))
        }
    }
}
