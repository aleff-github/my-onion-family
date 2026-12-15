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
            val nodes = factory.newDocumentBuilder().parse(file).getElementsByTagName("string")
            return (0 until nodes.length).map { nodes.item(it) as Element }
                .filter { it.getAttribute("translatable") != "false" }
                .associate { it.getAttribute("name") to it.textContent }
        }
        val defaults = strings(file("src/main/res/values/strings.xml"))
        val placeholder = Regex("%[0-9]+\\\$[a-zA-Z]")
        resources.filter { it.parentFile.name != "values" }.forEach { resource ->
            val translated = strings(resource)
            check(defaults.keys == translated.keys) { "${resource.path}: translation keys differ from English" }
            defaults.forEach { (name, value) ->
                check(placeholder.findAll(value).map { it.value }.toList().sorted() ==
                    placeholder.findAll(translated.getValue(name)).map { it.value }.toList().sorted()) {
                    "${resource.path}: mismatched placeholders in $name"
                }
            }
        }
    }
}

tasks.matching { it.name == "check" || it.name.startsWith("lint") }.configureEach {
    dependsOn(verifyUiResources)
}
