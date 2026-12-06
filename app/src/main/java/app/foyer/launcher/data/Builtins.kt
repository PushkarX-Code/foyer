package app.foyer.launcher.data

import androidx.compose.ui.graphics.ImageBitmap

/** Froyer's own tools, listed with the TV's apps so they can be moved, hidden and searched like any app. */
object Builtins {
    const val FILES = "froyer.files"
    const val BROWSER = "froyer.browser"
    const val INFO = "froyer.tvinfo"
    const val MANAGER = "froyer.appmanager"

    private val blank = ImageBitmap(1, 1)

    val all = listOf(
        TvApp(FILES, "Files", blank, false),
        TvApp(BROWSER, "Browser", blank, false),
        TvApp(INFO, "TV info", blank, false),
        TvApp(MANAGER, "App manager", blank, false),
    )

    fun isBuiltin(pkg: String) = pkg.startsWith("froyer.")
}
