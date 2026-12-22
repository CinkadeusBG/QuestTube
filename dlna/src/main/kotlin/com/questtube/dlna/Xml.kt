package com.questtube.dlna

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/** Something a server sent could not be used. The message says what, without quoting the server's data. */
class DlnaException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The small part of XML reading the module needs, on the JDK's own DOM parser (Android has the same
 * classes). Elements are matched by local name: servers disagree about prefixes, not about names.
 */
internal object Xml {
    fun parse(text: String): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.isExpandEntityReferences = false
        // A description comes from whatever answered on the network. No DTDs, no outside entities. Not
        // every parser knows every switch (Android's knows few, and loads nothing external anyway).
        for (feature in listOf(
            "http://apache.org/xml/features/disallow-doctype-decl" to true,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false,
        )) runCatching { factory.setFeature(feature.first, feature.second) }
        val builder = factory.newDocumentBuilder()
        // The default handler prints parse errors to the console.
        builder.setErrorHandler(null)
        return try {
            builder.parse(InputSource(StringReader(text.trimStart('\uFEFF', ' ', '\r', '\n', '\t'))))
        } catch (e: Exception) {
            throw DlnaException("not XML (${e.javaClass.simpleName})", e)
        }
    }

    /**
     * As [parse], but forgiving the commonest fault in a server's item list: a bare `&` in a title or
     * an address.
     */
    fun parseLenient(text: String): Document = try {
        parse(text)
    } catch (e: DlnaException) {
        parse(text.replace(BARE_AMPERSAND, "&amp;"))
    }

    private val BARE_AMPERSAND = Regex("&(?!(amp|lt|gt|quot|apos|#[0-9]+|#x[0-9a-fA-F]+);)")
}

internal val Node.local: String get() = localName ?: nodeName.substringAfter(':')

/** Direct children that are elements. */
internal fun Element.elements(): List<Element> {
    val out = ArrayList<Element>()
    var n = firstChild
    while (n != null) {
        if (n is Element) out += n
        n = n.nextSibling
    }
    return out
}

internal fun Element.children(name: String): List<Element> = elements().filter { it.local == name }

internal fun Element.child(name: String): Element? = elements().firstOrNull { it.local == name }

/** A direct child's text, trimmed; null when missing or blank. */
internal fun Element.text(name: String): String? = child(name)?.textContent?.trim()?.takeIf { it.isNotEmpty() }

/** Every element below this one with the name, in document order. */
internal fun Element.descendants(name: String): List<Element> {
    val out = ArrayList<Element>()
    fun walk(e: Element) {
        for (c in e.elements()) {
            if (c.local == name) out += c
            walk(c)
        }
    }
    walk(this)
    return out
}

/** An attribute by local name, whatever its prefix; null when missing or blank. */
internal fun Element.attr(name: String): String? {
    val map = attributes ?: return null
    for (i in 0 until map.length) {
        val a = map.item(i)
        if (a.local == name) return a.nodeValue?.trim()?.takeIf { it.isNotEmpty() }
    }
    return null
}

internal fun escapeXml(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
