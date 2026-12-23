package io.github.pdfextractor

import org.apache.pdfbox.cos.COSArray
import org.apache.pdfbox.cos.COSBase
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.cos.COSNumber
import org.apache.pdfbox.cos.COSObject
import org.apache.pdfbox.cos.COSString
import org.apache.pdfbox.pdmodel.PDDocument
import java.util.Collections
import java.util.IdentityHashMap

/** Hilfen auf COS-Ebene (funktionieren unabhängig davon, wie ein Ziel kodiert ist). */
object Cos {
    val DEST: COSName = COSName.DEST
    val D: COSName = COSName.D
    val S: COSName = COSName.S
    val A: COSName = COSName.A
    val GOTO: COSName = COSName.getPDFName("GoTo")
    val NAMES: COSName = COSName.NAMES
    val DESTS: COSName = COSName.DESTS
    val KIDS: COSName = COSName.KIDS
    val K: COSName = COSName.K
    val FIRST: COSName = COSName.FIRST
    val NEXT: COSName = COSName.NEXT

    fun deref(b: COSBase?): COSBase? = if (b is COSObject) b.getObject() else b

    fun dict(b: COSBase?): COSDictionary? = deref(b) as? COSDictionary
    fun array(b: COSBase?): COSArray? = deref(b) as? COSArray

    fun string(b: COSBase?): String? = when (val x = deref(b)) {
        is COSString -> x.string
        is COSName -> x.name
        else -> null
    }

    /** Eintrag eines Namensbaums; [key] ist das Original-Objekt (Bytes bleiben unverändert). */
    class NameEntry(val key: COSBase, val name: String, val value: COSBase)

    /** Alle Einträge eines Namensbaums (z. B. /Dests, /EmbeddedFiles) in Reihenfolge. */
    fun nameTree(node: COSDictionary?, out: MutableList<NameEntry> = mutableListOf(),
                 seen: MutableSet<COSBase> = Collections.newSetFromMap(IdentityHashMap()), depth: Int = 0): MutableList<NameEntry> {
        if (node == null || depth > 40 || !seen.add(node)) return out
        array(node.getItem(NAMES))?.let { arr ->
            var i = 0
            while (i + 1 < arr.size()) {
                val kRaw = deref(arr.get(i)); val k = string(kRaw); val v = arr.get(i + 1)
                if (kRaw != null && k != null && v != null) out += NameEntry(kRaw, k, v)
                i += 2
            }
        }
        array(node.getItem(KIDS))?.let { kids -> for (k in 0 until kids.size()) nameTree(dict(kids.get(k)), out, seen, depth + 1) }
        return out
    }

    /** Benannte Ziele des Dokuments: Name → Zielarray (aus /Names /Dests und dem alten /Dests-Wörterbuch). */
    fun namedDests(doc: PDDocument): Map<String, COSBase> {
        val map = HashMap<String, COSBase>()
        val cat = doc.documentCatalog.cosObject
        dict(cat.getItem(DESTS))?.let { d -> for (k in d.keySet()) d.getItem(k)?.let { map[k.name] = it } }
        dict(cat.getItem(NAMES))?.let { n -> nameTree(dict(n.getItem(DESTS))).forEach { e -> map[e.name] = e.value } }
        return map
    }

    /** Zielarray aus einem /Dest-Wert (Array, Name/String, Wörterbuch mit /D). */
    fun destArray(value: COSBase?, named: Map<String, COSBase>, depth: Int = 0): COSArray? {
        if (depth > 5) return null
        return when (val v = deref(value)) {
            is COSArray -> v
            is COSString, is COSName -> destArray(named[string(v)], named, depth + 1)
            is COSDictionary -> destArray(v.getItem(D), named, depth + 1)
            else -> null
        }
    }

    /** Ziel einer Gliederungs-/Link-Angabe: /Dest oder /A mit GoTo. */
    fun targetOf(item: COSDictionary): COSBase? {
        item.getItem(DEST)?.let { return it }
        val a = dict(item.getItem(A)) ?: return null
        return if (a.getCOSName(S) == GOTO) a.getItem(D) else null
    }

    /** Seitenindex eines Zielarrays (Seitenobjekt oder – fehlerhaft, aber vorkommend – Seitennummer). */
    fun pageIndex(arr: COSArray?, pageIndex: Map<COSDictionary, Int>): Int {
        if (arr == null || arr.size() == 0) return -1
        return when (val p = deref(arr.get(0))) {
            is COSDictionary -> pageIndex[p] ?: -1
            is COSNumber -> p.intValue()
            else -> -1
        }
    }
}
