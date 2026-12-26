package com.sakhuwood.app.data

import com.sakhuwood.app.model.FrameTemplateType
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
        id = "arch-door",
        title = "Arch Door",
        subtitle = "3'-6\" × 7'-0\" Curve",
        widthIn = 5.0,
        breadthIn = 3.0,
        template = FrameTemplateType.ARCH_DOOR,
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
        id = "sakhu-beams",
        title = "Beams & Patti",
        subtitle = "Single Wood Calc",
        widthIn = 5.0,
        breadthIn = 3.0,
        template = FrameTemplateType.U_DOOR,
        openSingleCalc = true,
    ),
)
