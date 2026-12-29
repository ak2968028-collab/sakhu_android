package com.sakhuwood.app.data

import android.content.Context

data class AppSettings(
    val ratePerCft: Double = ShopInfo.DEFAULT_RATE,
    val pallaRate: Double = 0.0,
    val khidkiRate: Double = 0.0,
    val defaultGstPct: Double = 0.0,
    val defaultWidthIn: Double = 5.0,
    val defaultBreadthIn: Double = 3.0,
    val defaultGridStepIn: Double = 3.0,
    val defaultOrthoLock: Boolean = true,
    val defaultOsnapEnabled: Boolean = true,
    val defaultRealThickness: Boolean = true,
    val shopName: String = ShopInfo.NAME,
    val shopTagline: String = ShopInfo.TAGLINE,
    val shopAddress: String = ShopInfo.ADDRESS,
    val shopGstin: String = ShopInfo.GSTIN,
    val shopPhone: String = "",
)

object SettingsStore {
    private const val PREFS_NAME = "sakhu_app_settings"

    fun load(context: Context): AppSettings = runCatching {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        AppSettings(
            ratePerCft = p.getFloat("rate_cft", ShopInfo.DEFAULT_RATE.toFloat()).toDouble().coerceAtLeast(1.0),
            pallaRate = p.getFloat("palla_rate", 0f).toDouble().coerceAtLeast(0.0),
            khidkiRate = p.getFloat("khidki_rate", 0f).toDouble().coerceAtLeast(0.0),
            defaultGstPct = p.getFloat("gst_pct", 0f).toDouble().coerceIn(0.0, 28.0),
            defaultWidthIn = p.getFloat("width_in", 5f).toDouble().coerceAtLeast(1.0),
            defaultBreadthIn = p.getFloat("breadth_in", 3f).toDouble().coerceAtLeast(1.0),
            defaultGridStepIn = p.getFloat("grid_step_in", 3f).toDouble().coerceIn(0.5, 12.0),
            defaultOrthoLock = p.getBoolean("ortho_lock", true),
            defaultOsnapEnabled = p.getBoolean("osnap_enabled", true),
            defaultRealThickness = p.getBoolean("real_thickness", true),
            shopName = p.getString("shop_name", ShopInfo.NAME)?.ifBlank { ShopInfo.NAME } ?: ShopInfo.NAME,
            shopTagline = p.getString("shop_tagline", ShopInfo.TAGLINE)?.ifBlank { ShopInfo.TAGLINE } ?: ShopInfo.TAGLINE,
            shopAddress = p.getString("shop_address", ShopInfo.ADDRESS)?.ifBlank { ShopInfo.ADDRESS } ?: ShopInfo.ADDRESS,
            shopGstin = p.getString("shop_gstin", ShopInfo.GSTIN) ?: ShopInfo.GSTIN,
            shopPhone = p.getString("shop_phone", "") ?: "",
        )
    }.getOrDefault(AppSettings())

    fun save(context: Context, s: AppSettings) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putFloat("rate_cft", s.ratePerCft.toFloat())
                .putFloat("palla_rate", s.pallaRate.toFloat())
                .putFloat("khidki_rate", s.khidkiRate.toFloat())
                .putFloat("gst_pct", s.defaultGstPct.toFloat())
                .putFloat("width_in", s.defaultWidthIn.toFloat())
                .putFloat("breadth_in", s.defaultBreadthIn.toFloat())
                .putFloat("grid_step_in", s.defaultGridStepIn.toFloat())
                .putBoolean("ortho_lock", s.defaultOrthoLock)
                .putBoolean("osnap_enabled", s.defaultOsnapEnabled)
                .putBoolean("real_thickness", s.defaultRealThickness)
                .putString("shop_name", s.shopName.trim().ifEmpty { ShopInfo.NAME })
                .putString("shop_tagline", s.shopTagline.trim().ifEmpty { ShopInfo.TAGLINE })
                .putString("shop_address", s.shopAddress.trim().ifEmpty { ShopInfo.ADDRESS })
                .putString("shop_gstin", s.shopGstin.trim())
                .putString("shop_phone", s.shopPhone.trim())
                .apply()
        }
    }

    fun reset(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }
}
