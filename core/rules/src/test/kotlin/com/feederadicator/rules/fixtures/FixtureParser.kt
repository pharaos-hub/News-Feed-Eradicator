package com.feederadicator.rules.fixtures

import com.feederadicator.rules.model.NodeInfo
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import java.io.InputStream

/**
 * Parses `adb shell uiautomator dump` XML output into a [NodeInfo] tree for use in
 * unit tests.
 *
 * The fixture XML format is the standard Android UIAutomator dump format:
 * ```xml
 * <hierarchy rotation="0">
 *   <node index="0" resource-id="..." class="..." package="..." content-desc="..." text="..." ...>
 *     <node .../>
 *   </node>
 * </hierarchy>
 * ```
 *
 * Usage:
 * ```kotlin
 * val rootNode = FixtureParser.parse(
 *     javaClass.getResourceAsStream("/fixtures/facebook_home_feed.xml")!!
 * )
 * ```
 */
object FixtureParser {

    /**
     * Parses an [InputStream] of UIAutomator XML into a [NodeInfo] root.
     *
     * @param stream  XML input stream (caller is responsible for closing).
     * @return        The root [NodeInfo] of the parsed hierarchy.
     * @throws IllegalStateException if the XML has no root `<node>` child.
     */
    fun parse(stream: InputStream): NodeInfo {
        val doc = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(stream)
        val hierarchy = doc.documentElement // <hierarchy>
        val rootElement = (0 until hierarchy.childNodes.length)
            .map { hierarchy.childNodes.item(it) }
            .filterIsInstance<Element>()
            .firstOrNull { it.tagName == "node" }
            ?: error("UIAutomator XML has no root <node> element")
        return parseElement(rootElement)
    }

    private fun parseElement(element: Element): NodeInfo {
        val children = (0 until element.childNodes.length)
            .map { element.childNodes.item(it) }
            .filterIsInstance<Element>()
            .filter { it.tagName == "node" }
            .map { parseElement(it) }

        return NodeInfo(
            viewIdResourceName = element.getAttribute("resource-id").takeIf { it.isNotBlank() },
            contentDescription = element.getAttribute("content-desc").takeIf { it.isNotBlank() },
            text = element.getAttribute("text").takeIf { it.isNotBlank() },
            className = element.getAttribute("class").takeIf { it.isNotBlank() },
            packageName = element.getAttribute("package").takeIf { it.isNotBlank() },
            children = children,
        )
    }
}
