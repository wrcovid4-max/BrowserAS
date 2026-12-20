package com.thebrowser.core.features

enum class LayoutMode { Phone, Tablet, Desktop }
enum class Posture { Flat, TableTop, Book }

/**
 * Chooses the layout from Android's window size and fold posture. No device model is ever consulted.
 * widthDp comes from the current window metrics; [foldHalfOpened] and [foldFlat] from Jetpack WindowManager's FoldingFeature.
 */
object WindowLayout {
    fun mode(widthDp: Int, hasFold: Boolean, foldFlat: Boolean, desktopWhenUnfolded: Boolean): LayoutMode = when {
        widthDp >= 1000 -> LayoutMode.Desktop
        hasFold && foldFlat && desktopWhenUnfolded && widthDp >= 600 -> LayoutMode.Desktop
        widthDp >= 600 -> LayoutMode.Tablet
        else -> LayoutMode.Phone
    }
    fun posture(hasFold: Boolean, foldFlat: Boolean, horizontalFold: Boolean): Posture = when {
        !hasFold || foldFlat -> Posture.Flat
        horizontalFold -> Posture.TableTop
        else -> Posture.Book
    }
    /** Margins from the design system: 16dp phone, 24–32dp tablet. */
    fun marginDp(mode: LayoutMode): Int = when (mode) { LayoutMode.Phone -> 16; LayoutMode.Tablet -> 24; LayoutMode.Desktop -> 32 }
    /** Left-handed mode mirrors the side that holds the primary controls. */
    fun primaryControlsOnRight(leftHanded: Boolean) = !leftHanded
}
