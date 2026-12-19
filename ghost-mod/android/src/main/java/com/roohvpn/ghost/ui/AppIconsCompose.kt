package com.roohvpn.ghost.ui

/**
 * راهنمای Compose برای گرید آیکون‌ها (بدون وابستگی اجباری به Compose در این ماژول).
 * در اپ اصلی:
 *
 * LazyVerticalGrid / Row of cards:
 *   for (icon in AppIconCatalog.all) {
 *     val selected = icon.id == AppIconApplier.currentId(context)
 *     IconCard(title = icon.titleFa, selected = selected,
 *       imageRes = resources.getIdentifier(icon.drawableResName, "mipmap", packageName),
 *       onClick = { AppIconsSettingsSection.onIconSelected(context, icon.id) })
 *   }
 */
object AppIconsComposeGuide {
    const val COLUMNS = 3
    const val SECTION_TITLE = "آیکون‌ها"
}
