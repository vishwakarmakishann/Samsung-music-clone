package com.example.smusic.data

/**
 * Tiny, forgiving, pure-Kotlin XML reader used for TTML lyrics.
 *
 * Why not regex / `XmlPullParser`?
 *  - Regexes cannot match nested elements. Apple's background vocals are `<span ttm:role="x-bg">`
 *    wrapping *more* `<span>`s, which a non-greedy `<span>…</span>` regex cuts in half.
 *  - `android.util.Xml` is not available in plain JVM unit tests.
 *
 * Namespaces are deliberately ignored: attributes/elements are looked up by *local name*
 * (`ttm:agent` -> `agent`, `xml:id` -> `id`) because lyric files use arbitrary prefixes.
 */
internal object LyricsXml {

    class Element(val name: String, val attrs: Map<String, String>) {
        /** Element/attribute name without any namespace prefix. */
        val localName: String = name.substringAfter(':')

        /** Children are either [Element] or [String] (already entity-decoded character data). */
        val children: MutableList<Any> = ArrayList(4)

        fun attr(local: String): String? {
            for ((k, v) in attrs) {
                if (k == local || k.endsWith(":$local")) return v
            }
            return null
        }

        fun childElements(): List<Element> = children.filterIsInstance<Element>()

        fun textContent(): String = buildString { appendText(this@Element, this) }

        fun findDescendant(local: String): Element? {
            for (c in children) {
                if (c is Element) {
                    if (c.localName == local) return c
                    c.findDescendant(local)?.let { return it }
                }
            }
            return null
        }

        fun descendants(local: String, out: MutableList<Element> = ArrayList()): List<Element> {
            for (c in children) {
                if (c is Element) {
                    if (c.localName == local) out += c
                    c.descendants(local, out)
                }
            }
            return out
        }

        private fun appendText(el: Element, sb: StringBuilder) {
            for (c in el.children) {
                when (c) {
                    is String -> sb.append(c)
                    is Element -> appendText(c, sb)
                }
            }
        }
    }

    fun parse(raw: String): Element? = Reader(raw).read()

    private class Reader(private val raw: String) {
        private val n = raw.length
        private val stack = ArrayList<Element>()
        private var root: Element? = null
        private var pos = 0

        fun read(): Element? {
            while (pos < n) {
                val lt = raw.indexOf('<', pos)
                if (lt < 0) {
                    addText(decodeEntities(raw.substring(pos)))
                    break
                }
                if (lt > pos) addText(decodeEntities(raw.substring(pos, lt)))
                pos = lt
                when {
                    raw.startsWith("<!--", pos) -> pos = skipPast("-->", pos + 4)
                    raw.startsWith("<![CDATA[", pos) -> {
                        val e = raw.indexOf("]]>", pos + 9)
                        addText(raw.substring(pos + 9, if (e < 0) n else e))
                        pos = if (e < 0) n else e + 3
                    }
                    raw.startsWith("<?", pos) -> pos = skipPast("?>", pos + 2)
                    raw.startsWith("<!", pos) -> pos = skipPast(">", pos + 2)
                    raw.startsWith("</", pos) -> readEndTag()
                    else -> readStartTag()
                }
            }
            return root
        }

        private fun skipPast(token: String, from: Int): Int {
            val e = raw.indexOf(token, from)
            return if (e < 0) n else e + token.length
        }

        private fun addText(text: String) {
            if (text.isNotEmpty()) stack.lastOrNull()?.children?.add(text)
        }

        private fun readEndTag() {
            val e = raw.indexOf('>', pos + 2)
            val name = raw.substring(pos + 2, if (e < 0) n else e).trim()
            val idx = stack.indexOfLast { it.name == name }
            if (idx >= 0) while (stack.size > idx) stack.removeAt(stack.lastIndex)
            pos = if (e < 0) n else e + 1
        }

        private fun readStartTag() {
            var j = pos + 1
            val nameStart = j
            while (j < n && !raw[j].isWhitespace() && raw[j] != '>' && raw[j] != '/') j++
            val name = raw.substring(nameStart, j)
            val attrs = LinkedHashMap<String, String>()
            var selfClosing = false
            while (j < n) {
                while (j < n && raw[j].isWhitespace()) j++
                if (j >= n) break
                val c = raw[j]
                if (c == '>') {
                    j++
                    break
                }
                if (c == '/') {
                    selfClosing = true
                    j++
                    continue
                }
                val keyStart = j
                while (j < n && !raw[j].isWhitespace() && raw[j] != '=' && raw[j] != '>' && raw[j] != '/') j++
                val key = raw.substring(keyStart, j)
                while (j < n && raw[j].isWhitespace()) j++
                var value = ""
                if (j < n && raw[j] == '=') {
                    j++
                    while (j < n && raw[j].isWhitespace()) j++
                    if (j < n && (raw[j] == '"' || raw[j] == '\'')) {
                        val quote = raw[j]
                        val close = raw.indexOf(quote, j + 1).let { if (it < 0) n else it }
                        value = decodeEntities(raw.substring(j + 1, close))
                        j = minOf(close + 1, n)
                    } else {
                        val vs = j
                        while (j < n && !raw[j].isWhitespace() && raw[j] != '>') j++
                        value = decodeEntities(raw.substring(vs, j))
                    }
                }
                if (key.isNotEmpty()) attrs[key] = value
            }
            val el = Element(name, attrs)
            val parent = stack.lastOrNull()
            if (parent != null) parent.children += el else if (root == null) root = el
            if (!selfClosing) stack += el
            pos = j
        }
    }

    fun decodeEntities(text: String): String {
        if ('&' !in text) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c != '&') {
                sb.append(c)
                i++
                continue
            }
            val semi = text.indexOf(';', i + 1)
            if (semi < 0 || semi - i > 10) {
                sb.append(c)
                i++
                continue
            }
            val body = text.substring(i + 1, semi)
            val decoded: String? = when {
                body == "amp" -> "&"
                body == "lt" -> "<"
                body == "gt" -> ">"
                body == "quot" -> "\""
                body == "apos" -> "'"
                body.startsWith("#x") || body.startsWith("#X") ->
                    body.substring(2).toIntOrNull(16)?.let(::codePointToString)
                body.startsWith("#") -> body.substring(1).toIntOrNull()?.let(::codePointToString)
                else -> null
            }
            if (decoded != null) {
                sb.append(decoded)
                i = semi + 1
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    private fun codePointToString(cp: Int): String? =
        if (cp in 1..0x10FFFF) String(Character.toChars(cp)) else null
}
