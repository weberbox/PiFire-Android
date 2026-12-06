package com.weberbox.pifire.feature.update.data.model

import com.weberbox.pifire.core.ui.util.UiText

/** Where this build gets its updates. */
enum class UpdateSource {
    /** The `playstore` flavor: Google Play's in-app updates. */
    PLAY_STORE,

    /** The `github` flavor: the user downloads the new APK from the GitHub releases page. */
    GITHUB,
}

/** What Remote Config says about versions newer than this one. */
data class AppUpdatePolicy(
    val latestVersionCode: Int,
    /**
     * The lowest version Remote Config allows, when this version is below it; null when this
     * version may keep running. The app is blocked once an update reaching it can be installed.
     */
    val requiredVersionCode: Int?,
    /** Release notes of the latest version, from Remote Config. */
    val message: String?,
)

/** A newer version this install can update to. */
data class AvailableUpdate(
    val versionCode: Int,
    /** Null when the source doesn't say (GitHub, or Google Play before the download is known). */
    val sizeBytes: Long? = null,
    /** Google Play: an immediate update was started and interrupted; it should be resumed. */
    val isInProgress: Boolean = false,
)

/** What the update source answered for this install. */
sealed interface UpdateCheck {
    data class Available(val update: AvailableUpdate) : UpdateCheck

    /** The source has nothing newer for this install yet (e.g. a release still in Play review). */
    data object NoneYet : UpdateCheck

    /** The source couldn't be asked (no Google Play, or an install that didn't come from Play). */
    data object Unknown : UpdateCheck
}

/** An update started from the app (Google Play only; GitHub updates happen in the browser). */
sealed interface InstallProgress {
    data object Idle : InstallProgress

    /** [fraction] is 0 to 1, or null while the size isn't known. */
    data class Downloading(val fraction: Float?) : InstallProgress

    /** Downloaded in the background; finishing it restarts the app. */
    data object Downloaded : InstallProgress

    data object Installing : InstallProgress

    data class Failed(val message: UiText) : InstallProgress
}
