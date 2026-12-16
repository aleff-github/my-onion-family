// SPDX-License-Identifier: GPL-3.0-only
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

// HardcodedText covers XML; this deliberately stricter guard covers our small Compose UI.
// Keep nonempty string literals out of ui/*.kt (including labels and accessibility text).
val verifyUiResources = tasks.register("verifyUiResources") {
    group = "verification"
    val uiSources = fileTree("src/main/java/org/myonionfamily/ui") { include("**/*.kt") }
    val resources = fileTree("src/main/res") { include("values*/strings.xml") }
    inputs.files(uiSources, resources)
    doLast {
        val literal = Regex("\"(?:[^\"\\\\]|\\\\.)*\"")
        uiSources.forEach { source ->
            check(literal.findAll(source.readText()).none { it.value != "\"\"" }) {
                "${source.name}: move UI string literals to Android resources"
            }
        }
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        fun strings(file: File): Map<String, String> {
            val root = factory.newDocumentBuilder().parse(file).documentElement
            val values = linkedMapOf<String, String>()
            fun add(key: String, value: String) {
                check(values.put(key, value) == null) { "${file.path}: duplicate resource $key" }
            }
            for (index in 0 until root.childNodes.length) {
                val node = root.childNodes.item(index) as? Element ?: continue
                if (node.getAttribute("translatable") == "false") continue
                val name = node.getAttribute("name")
                when (node.tagName) {
                    "string" -> add(name, node.textContent)
                    "plurals" -> {
                        val items = node.getElementsByTagName("item")
                        for (itemIndex in 0 until items.length) {
                            val item = items.item(itemIndex) as Element
                            add("$name:${item.getAttribute("quantity")}", item.textContent)
                        }
                        check(values.containsKey("$name:other")) { "${file.path}: missing other quantity for $name" }
                    }
                }
            }
            return values
        }
        val defaults = strings(file("src/main/res/values/strings.xml"))
        val placeholder = Regex("%[0-9]+\\\$[a-zA-Z]")
        resources.filter { it.parentFile.name != "values" }.forEach { resource ->
            val translated = strings(resource)
            // Plural categories vary by locale (Italian also requires "many"). Lint checks
            // locale-specific completeness; keep names, resource types and every placeholder checked here.
            fun kinds(values: Map<String, String>) = values.keys.groupBy { it.substringBefore(':') }
                .mapValues { (_, keys) -> keys.any { ':' in it } }
            check(kinds(defaults) == kinds(translated)) { "${resource.path}: translation keys/types differ from English" }
            translated.forEach { (name, value) ->
                val original = defaults[name] ?: defaults.getValue("${name.substringBefore(':')}:other")
                check(placeholder.findAll(original).map { it.value }.toList().sorted() ==
                    placeholder.findAll(value).map { it.value }.toList().sorted()) {
                    "${resource.path}: mismatched placeholders in $name"
                }
            }
        }
    }
}

tasks.matching { it.name == "check" || it.name.startsWith("lint") }.configureEach {
    dependsOn(verifyUiResources)
}
