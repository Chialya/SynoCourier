package de.dasuku.synocourier

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** Liest die echten Sprachdateien, damit Tests ohne Android dieselben Texte prüfen wie die App. */
internal object StringResources {
    private val resDir = listOf("src/main/res", "app/src/main/res").map(::File).first { it.isDirectory }

    /** Ordnername (`values`, `values-en` …) → Schlüssel → Text. */
    val byFolder: Map<String, Map<String, String>> = resDir.listFiles().orEmpty()
        .filter { it.name == "values" || it.name.startsWith("values-") }
        .map { File(it, "strings.xml") }
        .filter { it.isFile }
        .associate { it.parentFile.name to read(it) }

    val default: Map<String, String> get() = byFolder.getValue("values")

    fun install() {
        val names = R.string::class.java.fields.associate { it.getInt(null) to it.name }
        Texts.useLookup { id -> default.getValue(names.getValue(id)) }
    }

    private fun read(file: File): Map<String, String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until nodes.length).associate { index ->
            val element = nodes.item(index) as Element
            element.getAttribute("name") to unescape(element.textContent)
        }
    }

    private fun unescape(value: String): String =
        Regex("""\\(.)""").replace(value) { if (it.groupValues[1] == "n") "\n" else it.groupValues[1] }
}
