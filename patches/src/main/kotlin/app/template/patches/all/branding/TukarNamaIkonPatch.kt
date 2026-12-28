package app.template.patches.all.branding

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Element
import java.io.File

private const val ICON_NAME = "custom_app_icon"

@Suppress("unused")
val tukarNamaIkonPatch = resourcePatch(
    name = "Tukar nama dan ikon apl",
    description = "Menukar nama apl dan ikon apl.",
    default = false
) {
    // Tiada compatibleWith(), jadi patch ini boleh digunakan pada mana-mana apl.
    val appName = stringOption(
        key = "appName",
        title = "Nama apl baharu",
        description = "Biarkan kosong jika tidak mahu tukar nama."
    )

    val iconPath = stringOption(
        key = "iconPath",
        title = "Lokasi fail ikon (PNG)",
        description = "Contoh: /storage/emulated/0/Download/ikon.png. " +
            "Gunakan PNG segi empat sama, sekurang-kurangnya 512x512. " +
            "Biarkan kosong jika tidak mahu tukar ikon."
    )

    execute {
        val newName = appName.value?.trim().orEmpty()
        val newIcon = iconPath.value?.trim().orEmpty()

        if (newName.isEmpty() && newIcon.isEmpty()) {
            throw PatchException("Isi nama baharu atau lokasi ikon dahulu.")
        }

        if (newIcon.isNotEmpty()) {
            val source = File(newIcon)
            if (!source.isFile || !source.canRead()) {
                throw PatchException("Fail ikon tidak boleh dibaca: $newIcon")
            }
            if (!source.extension.equals("png", ignoreCase = true)) {
                throw PatchException("Ikon mesti dalam format PNG.")
            }

            val target = get("res/drawable-nodpi/$ICON_NAME.png")
            target.parentFile?.mkdirs()
            source.copyTo(target, overwrite = true)
        }

        document("AndroidManifest.xml").use { document ->
            fun Element.applyBranding() {
                if (newName.isNotEmpty()) {
                    // Aksara @ dan ? di awal akan dianggap rujukan resource.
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

            // Skrin pelancar boleh ada nama dan ikon sendiri, jadi tukar juga.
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
