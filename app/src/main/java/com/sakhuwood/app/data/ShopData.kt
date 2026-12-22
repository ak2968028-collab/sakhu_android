package com.sakhuwood.app.data

import android.content.Context
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.ShopPhoto
import com.sakhuwood.app.model.WoodProduct
import com.sakhuwood.app.model.WoodSectionPreset

object BankDetails {
    const val ACCOUNT_NUMBER = "750220110000019"
    const val IFSC_CODE = "BKID0007502"
    const val ACCOUNT_NAME = "Mohd Ilayas Suhail Alam"
    const val BRANCH_ADDRESS = "Bahramghat Branch Distt Barabanki UP 225201"
}

object ShopInfo {
    const val NAME = "M/S MOHD. ILIYAS SUHAIL ALAM"
    const val SHORT_NAME = "Sakhu Wood"
    const val GSTIN = "09AAPFM7234D1Z3"
    const val TAGLINE = "Original Desi Sakhu (Sal) • Doors, Windows & Chaukhat"
    const val DEFAULT_RATE = 4500.0
    const val MAPS_EMBED_URL =
        "https://maps.google.com/maps?q=Bahramghat%20Ganeshpur%2C%20Ramnagar%2C%20Barabanki%2C%20Uttar%20Pradesh%20225201&t=&z=15&ie=UTF8&iwloc=&output=embed"
    const val MAPS_OPEN_URL =
        "https://www.google.com/maps/search/?api=1&query=Bahramghat%20Ganeshpur%2C%20Ramnagar%2C%20Barabanki%2C%20Uttar%20Pradesh%20225201"
    const val ADDRESS = "Bahramghat Ganeshpur, Ramnagar, Barabanki, Uttar Pradesh - 225201"
    const val HOURS = "Open Daily • Timber Yard & Frame Workshop"
}

val CommonWoodSections = listOf(
    WoodSectionPreset("5\" × 3\" — Standard Door Frame", 5.0, 3.0),
    WoodSectionPreset("4\" × 3\" — Room Door / Window", 4.0, 3.0),
    WoodSectionPreset("6\" × 3\" — Heavy Main Door", 6.0, 3.0),
    WoodSectionPreset("9\" × 6\" — Heavy Chaukhat / Beam", 9.0, 6.0),
    WoodSectionPreset("5\" × 2.5\" — Window / Partition", 5.0, 2.5),
    WoodSectionPreset("4\" × 2.5\" — Light Window / Vent", 4.0, 2.5),
)

val WoodCatalog = listOf(
    WoodProduct(
        id = "u-door",
        title = "U-Door Frame",
        subtitle = "3'-6\" × 7'-0\" Chaukhat",
        widthIn = 5.0,
        breadthIn = 3.0,
        template = FrameTemplateType.U_DOOR,
        openSingleCalc = false,
    ),
    WoodProduct(
        id = "window-frame",
        title = "Window Frame",
        subtitle = "4'-0\" × 4'-0\" Khidki",
        widthIn = 4.0,
        breadthIn = 3.0,
        template = FrameTemplateType.WINDOW_1BAR,
        openSingleCalc = false,
    ),
    WoodProduct(
        id = "double-door",
        title = "Main Door",
        subtitle = "5'-0\" × 7'-0\" Heavy",
        widthIn = 6.0,
        breadthIn = 3.0,
        template = FrameTemplateType.DOUBLE_DOOR,
        openSingleCalc = false,
    ),
    WoodProduct(
        id = "sakhu-beams",
        title = "Beams & Patti",
        subtitle = "Single Wood Calc",
        widthIn = 5.0,
        breadthIn = 3.0,
        template = FrameTemplateType.U_DOOR,
        openSingleCalc = true,
    ),
)

private val FixedShopPhotos = listOf(
    ShopPhoto(
        assetPath = "photos/shop-signboard.jpg",
        caption = "M/S MOHD. ILIYAS SUHAIL ALAM — Bahramghat",
        category = "Shop",
    )
)

fun loadShopPhotos(context: Context): List<ShopPhoto> {
    return try {
        val files = context.assets.list("catalogue")
            ?.filter { it.endsWith(".jpg", true) || it.endsWith(".jpeg", true) || it.endsWith(".png", true) || it.endsWith(".webp", true) }
            ?.sorted()
            .orEmpty()
        FixedShopPhotos + files.map { file ->
            ShopPhoto(
                assetPath = "catalogue/$file",
                caption = formatPhotoCaption(file),
                category = "Timber",
            )
        }
    } catch (_: Exception) {
        FixedShopPhotos
    }
}

private val genericNameRegex = Regex("""^(IMG_\d+_\d+|FB_IMG_|Screenshot_|[a-f0-9]{16,})""", RegexOption.IGNORE_CASE)

private fun formatPhotoCaption(filename: String): String {
    val base = filename.substringBeforeLast('.')
    if (genericNameRegex.containsMatchIn(base)) {
        return "Desi Sakhu Wood & Door Work"
    }
    return base
        .replace(Regex("[-_]+"), " ")
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
}
