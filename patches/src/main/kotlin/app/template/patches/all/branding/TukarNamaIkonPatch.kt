package app.template.patches.all.branding

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Element
import java.io.File

private const val ICON_NAME = "custom_app_icon"
private val IMAGE_TYPES = listOf("png", "jpg", "jpeg")

@Suppress("unused")
val tukarNamaIkonPatch = resourcePatch(
    name = "Tukar nama dan ikon apl",
    description = "Menukar nama apl dan ikon apl.",
    default = false
) {
    val appName = stringOption(
        key = "appName",
        title = "Nama apl baharu",
        description = "Biarkan kosong jika tidak mahu tukar nama."
    )

    val iconPath = stringOption(
        key = "iconPath",
        title = "Gambar ikon atau folder",
        description = "Pilih fail PNG/JPG, atau folder (gambar terbaru akan diguna)."
    )

    execute {
        val newName = appName.value?.trim().orEmpty()
        val newIcon = iconPath.value?.trim().orEmpty()

        if (newName.isEmpty() && newIcon.isEmpty()) {
            throw PatchException("Isi nama baharu atau lokasi ikon dahulu.")
        }

        if (newIcon.isNotEmpty()) {
            val chosen = File(newIcon)
            val source = if (chosen.isDirectory) {
                chosen.listFiles()
                    ?.filter { it.isFile && it.extension.lowercase() in IMAGE_TYPES }
                    ?.maxByOrNull { it.lastModified() }
                    ?: throw PatchException("Tiada gambar PNG/JPG boleh dibaca dalam: $newIcon")
            } else {
                chosen
            }

            if (!source.isFile || !source.canRead()) {
                throw PatchException("Fail ikon tidak boleh dibaca: $source")
            }
            val type = source.extension.lowercase()
            if (type !in IMAGE_TYPES) {
                throw PatchException("Ikon mesti PNG atau JPG.")
            }

            val suffix = if (type == "png") "png" else "jpg"
            val target = get("res/drawable-nodpi/$ICON_NAME.$suffix")
            target.parentFile?.mkdirs()
            source.copyTo(target, overwrite = true)
        }

        document("AndroidManifest.xml").use { document ->
            fun Element.applyBranding() {
                if (newName.isNotEmpty()) {
                    val safeName =
                        if (newName.startsWith("@") || newName.startsWith("?")) "\\$newName"
                        else newName
                    setAttribute("android:label", safeName)
                }
                if (newIcon.isNotEmpty()) {
                    setAttribute("android:icon", "@drawable/$ICON_NAME")
                    if (hasAttribute("android:roundIcon")) {
                        setAttribute("android:roundIcon", "@drawable/$ICON_NAME")
                    }
                }
            }

            val application = document.getElementsByTagName("application")
                .item(0) as Element
            application.applyBranding()

            listOf("activity", "activity-alias").forEach { tag ->
                val nodes = document.getElementsByTagName(tag)
                for (i in 0 until nodes.length) {
                    val component = nodes.item(i) as Element
                    val categories = component.getElementsByTagName("category")
                    val isLauncher = (0 until categories.length).any {
                        (categories.item(it) as Element).getAttribute("android:name") ==
                            "android.intent.category.LAUNCHER"
                    }
                    if (isLauncher) component.applyBranding()
                }
            }
        }
    }
}
