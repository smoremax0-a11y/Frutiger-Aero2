package app.aero.patches.youtube.theme

import app.aero.patches.youtube.shared.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Element

private const val WINDOW_BACKGROUND = "@drawable/aero_window_background"

private val RESOURCES = listOf(
    "drawable/aero_bubble.xml",
    "drawable/aero_window_background.xml",
    "drawable-night/aero_window_background.xml",
)

/** Surfaces that may become translucent in glass mode. */
private val DARK_SURFACES = mapOf(
    "yt_black0" to "#04141F",
    "yt_black1" to "#062033",
    "yt_black2" to "#0A2D45",
    "yt_black3" to "#0F3C59",
    "yt_black4" to "#154D6E",
    "material_grey_850" to "#0A2D45",
)

private val OTHER_COLORS = mapOf(
    // Dark theme chrome.
    "yt_black1_opacity95" to "#F2062033",
    "yt_black1_opacity98" to "#FA062033",
    "yt_status_bar_background_dark" to "#FF04141F",
    // Light theme: sky-tinted whites. These are also used as text on dark, so keep them pale.
    "yt_white1" to "#FFF2FBFF",
    "yt_white2" to "#FFE4F6FD",
    "yt_white3" to "#FFD3EFFB",
    "yt_white4" to "#FFC0E7F8",
    "yt_white1_opacity95" to "#F2F2FBFF",
    "yt_white1_opacity98" to "#FAF2FBFF",
    "yt_status_bar_background_light" to "#FFBDE9FB",
    "material_grey_50" to "#FFF2FBFF",
)

private val ACCENT_NAMES = setOf("yt_youtube_red", "yt_youtube_red_pure")

@Suppress("unused")
val frutigerAeroThemePatch = resourcePatch(
    name = "Frutiger Aero theme",
    description = "Aqua, glossy sky-and-grass theme. Do not combine with the Morphe \"Theme\" patch.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_YOUTUBE)

    val accentColor by stringOption(
        key = "accentColor",
        default = "#FF00AEEF",
        title = "Accent color",
        description = "Replaces YouTube red. Format: #AARRGGBB.",
        required = true,
    )

    val glassSurfaces by booleanOption(
        key = "glassSurfaces",
        default = false,
        title = "Glass surfaces (experimental)",
        description = "Makes dark surfaces translucent. Can cause overlapping content.",
        required = true,
    )

    execute {
        val accent = accentColor!!
        if (!Regex("#[0-9A-Fa-f]{8}").matches(accent)) {
            throw PatchException("Accent color must be #AARRGGBB, got: $accent")
        }

        // 1. Add the drawables.
        val loader = object {}.javaClass.classLoader
        RESOURCES.forEach { path ->
            val source = loader.getResourceAsStream("frutigeraero/$path")
                ?: throw PatchException("Missing bundled resource: $path")
            val target = get("res/$path")
            target.parentFile!!.mkdirs()
            source.use { input -> target.outputStream().use { input.copyTo(it) } }
        }

        // 2. Recolor. Only colors the APK already declares are changed.
        val surfaceAlpha = if (glassSurfaces!!) "D9" else "FF"
        val colors = buildMap {
            DARK_SURFACES.forEach { (name, rgb) -> put(name, "#$surfaceAlpha${rgb.drop(1)}") }
            putAll(OTHER_COLORS)
            ACCENT_NAMES.forEach { put(it, accent) }
        }

        val valueDirs = get("res").listFiles { file ->
            file.isDirectory && file.name.startsWith("values")
        }.orEmpty()

        val replaced = mutableSetOf<String>()
        valueDirs.filter { it.resolve("colors.xml").exists() }.forEach { dir ->
            document("res/${dir.name}/colors.xml").use { document ->
                val nodes = document.getElementsByTagName("color")
                for (i in 0 until nodes.length) {
                    val element = nodes.item(i) as Element
                    val name = element.getAttribute("name")
                    val value = colors[name] ?: continue
                    element.textContent = value
                    replaced += name
                }
            }
        }
        if (replaced.isEmpty()) throw PatchException("No known YouTube colors found.")
        (colors.keys - replaced).forEach { println("[Frutiger Aero] Not in this APK: $it") }

        // 3. Find the theme of the launcher activity.
        var launcherTheme = ""
        document("AndroidManifest.xml").use { manifest ->
            fun elements(tag: String) = manifest.getElementsByTagName(tag).let { list ->
                (0 until list.length).map { list.item(it) as Element }
            }

            val activities = elements("activity")
            val launcher = (activities + elements("activity-alias")).firstOrNull { element ->
                val categories = element.getElementsByTagName("category")
                (0 until categories.length).any {
                    (categories.item(it) as Element).getAttribute("android:name") ==
                        "android.intent.category.LAUNCHER"
                }
            } ?: throw PatchException("Launcher activity not found.")

            val targetName = launcher.getAttribute("android:targetActivity")
            val activity = activities.firstOrNull {
                it.getAttribute("android:name") == targetName
            } ?: launcher

            launcherTheme = activity.getAttribute("android:theme")
                .ifEmpty {
                    elements("application").first().getAttribute("android:theme")
                }
                .substringAfter('/')
        }

        // 4. Set the Aero window background on that theme.
        var styled = false
        valueDirs.filter { it.resolve("styles.xml").exists() }.forEach { dir ->
            document("res/${dir.name}/styles.xml").use { document ->
                val styles = document.getElementsByTagName("style")
                for (i in 0 until styles.length) {
                    val style = styles.item(i) as Element
                    if (style.getAttribute("name") != launcherTheme) continue

                    val items = style.getElementsByTagName("item")
                    val item = (0 until items.length)
                        .map { items.item(it) as Element }
                        .firstOrNull { it.getAttribute("name") == "android:windowBackground" }
                        ?: document.createElement("item").also {
                            it.setAttribute("name", "android:windowBackground")
                            style.appendChild(it)
                        }
                    item.textContent = WINDOW_BACKGROUND
                    styled = true
                }
            }
        }
        if (!styled) throw PatchException("Style not found: $launcherTheme")
    }
}
