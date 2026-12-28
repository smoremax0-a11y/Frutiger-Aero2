package app.aero.patches.youtube.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

internal object Constants {
    val COMPATIBILITY_YOUTUBE = Compatibility(
        name = "YouTube",
        packageName = "com.google.android.youtube",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xFF0033,
        targets = listOf(
            AppTarget(version = "21.20.405", minSdk = 28, isExperimental = true),
            AppTarget(version = "20.51.39", minSdk = 28),
        ),
    )
}
