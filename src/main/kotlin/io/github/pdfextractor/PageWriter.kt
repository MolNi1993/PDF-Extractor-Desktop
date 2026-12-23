package io.github.pdfextractor

import org.apache.pdfbox.contentstream.operator.Operator
import org.apache.pdfbox.cos.COSArray
import org.apache.pdfbox.cos.COSBase
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSInteger
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.cos.COSNull
import org.apache.pdfbox.cos.COSNumber
import org.apache.pdfbox.cos.COSString
import org.apache.pdfbox.io.MemoryUsageSetting
import org.apache.pdfbox.pdfparser.PDFStreamParser
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.common.PDPageLabelRange
import org.apache.pdfbox.pdmodel.common.PDPageLabels
import java.io.File
import java.io.OutputStream
import java.util.Collections
import java.util.IdentityHashMap

/** So viel hält PDFBox je Dokument im Arbeitsspeicher, der Rest liegt in einer Zwischendatei. */
private const val MEMORY_BUFFER = 64L * 1024 * 1024

private fun <T> identitySet(): MutableSet<T> = Collections.newSetFromMap(IdentityHashMap<T, Boolean>())

/**
 * Schreibt eine PDF, die nur noch bestimmte Seiten der Quelle enthält – für den Auszug ebenso wie für das verkleinerte
 * Original.
 *
 * Vorgehen: die vollständige Quelle laden, einen neuen Seitenbaum nur mit den behaltenen Seiten anlegen und danach
 * jeden Verweis auf entfernte Seiten bereinigen (Links, Gliederung, benannte Ziele, Formular, Strukturbaum). Ein
 * abschließender Durchlauf über alle erreichbaren Objekte kappt übrig gebliebene Verweise – sonst blieben die
 * entfernten Seiten unsichtbar in der Datei. Anmerkungen, Formularfelder, Lesezeichen, Links zwischen behaltenen
 * Seiten, Ebenen, Tags, Metadaten und Seitenbezeichnungen bleiben erhalten.
 */
class PageWriter(private val source: File, private val tempDir: File) {

    private fun memory() = MemoryUsageSetting.setupMixed(MEMORY_BUFFER).setTempDir(tempDir)

    fun pageCount(file: File): Int = PDDocument.load(file, memory()).use { it.numberOfPages }

    /**
     * @param expectedPages   Seitenzahl, von der die Auswahl ausgeht; weicht die Datei ab, wird nichts geschrieben
     * @param withAttachments an das Dokument angehängte Dateien übernehmen
     * @param keep            wählt die Seiten, die bleiben (0-basiert)
     */
    fun write(expectedPages: Int, out: OutputStream, withAttachments: Boolean, isCancelled: () -> Boolean, keep: (Int) -> Boolean) {
        PDDocument.load(source, memory()).use { doc ->
            val allPages = doc.pages.map { it.cosObject }
            if (allPages.size != expectedPages) throw SourceChangedException()
            if (doc.isEncrypted) {
                doc.isAllSecurityToBeRemoved = true
                DebugLog.line("  Source is encrypted (permissions only) - saved without encryption")
            }
            if (isCancelled()) throw CancelledException()
            Reduction(doc, allPages, keep, withAttachments).run()
            if (isCancelled()) throw CancelledException()
            // Klassische Querverweistabelle: PDFBox schreibt die komprimierte Form nicht ganz normgerecht
            doc.document.setIsXRefStream(false)
            listOf("Type", "W", "Index", "Filter", "DecodeParms", "Length").forEach { doc.document.trailer.removeItem(COSName.getPDFName(it)) }
            doc.save(out)
        }
    }

    private class Reduction(
        private val doc: PDDocument, private val allPages: List<COSDictionary>, keep: (Int) -> Boolean, private val withAttachments: Boolean
    ) {
        private val cat: COSDictionary = doc.documentCatalog.cosObject
        private val kept: List<Int> = allPages.indices.filter(keep)
        private val keptPages = kept.map { allPages[it] }
        private val origIndex = IdentityHashMap<COSDictionary, Int>().apply { allPages.forEachIndexed { i, p -> putIfAbsent(p, i) } }
        private val keepSet: Set<Int> = kept.mapNotNullTo(HashSet()) { origIndex[allPages[it]] } + kept
        private val named = Cos.namedDests(doc)

        /** Objekte, auf die das Ergebnis nicht mehr verweisen darf. */
        private val forbidden = identitySet<COSBase>()
        private val keptAnnots = identitySet<COSDictionary>()
        private var linksKept = 0
        private var linksCut = 0

        fun run() {
            require(kept.isNotEmpty()) { "no pages left" }
            val oldLabels = runCatching { doc.documentCatalog.pageLabels }.getOrNull()
            collectForbidden()
            keptPages.forEach(::materialize)
            dropForeignImages()
            replacePageTree()
            keptPages.forEach { page -> annots(page).forEach { a -> keptAnnots += a } }
            forbidden.removeAll(keptAnnots) // eine Anmerkung kann auf mehreren Seiten hängen
            keptPages.forEach(::fixPage)
            Cos.dict(cat.getItem(COSName.AA))?.let(::fixAdditionalActions)
            fixForm()
            val outline = fixOutline()
            fixNames()
            fixOpenAction()
            fixStructure()
            listOf("Threads", "Perms").forEach { cat.removeItem(name(it)) } // Artikel; Signaturrechte gelten nur für die unveränderte Datei
            if (oldLabels != null) rebuildPageLabels(oldLabels)
            val cut = sweep()
            DebugLog.line(
                "  ${kept.size} of ${allPages.size} pages, ${keptAnnots.size} annotations, $outline outline items, " +
                    "links: $linksKept kept, $linksCut without target, $cut other references cut"
            )
        }

        private fun name(s: String): COSName = COSName.getPDFName(s)
        private fun annots(page: COSDictionary): List<COSDictionary> =
            Cos.array(page.getItem(COSName.ANNOTS))?.let { arr -> (0 until arr.size()).mapNotNull { Cos.dict(arr.get(it)) } }.orEmpty()

        // ------------------------------------------------------------------ Seiten

        private fun collectForbidden() {
            collectPageTreeNodes(Cos.dict(cat.getItem(COSName.PAGES)), identitySet())
            allPages.forEachIndexed { i, p ->
                if (i in keepSet) return@forEachIndexed
                forbidden += p
                forbidden += annots(p)
            }
            keptPages.forEach { forbidden.remove(it) }
        }

        private fun collectPageTreeNodes(root: COSDictionary?, seen: MutableSet<COSDictionary>) {
            val stack = ArrayDeque(listOfNotNull(root))
            while (stack.isNotEmpty()) {
                val node = stack.removeLast()
                if (!seen.add(node) || !(node.getCOSName(COSName.TYPE) == COSName.PAGES || node.containsKey(COSName.KIDS))) continue
                forbidden += node
                Cos.array(node.getItem(COSName.KIDS))?.let { k -> for (i in 0 until k.size()) Cos.dict(k.get(i))?.let { stack.addLast(it) } }
            }
        }

        /** Geerbte Seiteneigenschaften (Schriften und Bilder, Größe, Drehung) direkt in die Seite schreiben. */
        private fun materialize(page: COSDictionary) {
            for (key in listOf(COSName.RESOURCES, COSName.MEDIA_BOX, COSName.CROP_BOX, COSName.ROTATE))
                if (!page.containsKey(key)) inherited(page, key)?.let { page.setItem(key, it) }
            if (!page.containsKey(COSName.RESOURCES)) page.setItem(COSName.RESOURCES, COSDictionary())
        }

        private fun inherited(page: COSDictionary, key: COSName): COSBase? {
            var node: COSDictionary? = page
            var guard = 0
            while (node != null && guard++ < 64) { node.getItem(key)?.let { return it }; node = Cos.dict(node.getItem(COSName.PARENT)) }
            return null
        }

        /**
         * Manche Programme führen die Bilder aller Seiten in einer gemeinsamen Liste. Von ihr behält jede Seite nur, was
         * sie selbst zeichnet – sonst blieben die Bilder der entfernten Seiten in der Datei.
         */
        private fun dropForeignImages() {
            fun images(res: COSBase?) = Cos.dict(Cos.dict(res)?.getItem(COSName.XOBJECT))
            val shared = identitySet<COSDictionary>()
            allPages.forEachIndexed { i, p -> if (i !in keepSet) images(inherited(p, COSName.RESOURCES))?.let { shared += it } }
            if (shared.isEmpty()) return
            for (page in keptPages) {
                val res = Cos.dict(page.getItem(COSName.RESOURCES)) ?: continue
                val all = images(res)?.takeIf { it in shared } ?: continue
                val used = runCatching { drawnObjects(page, res, all) }.getOrNull() ?: continue
                if (used.size == all.size()) continue
                page.setItem(COSName.RESOURCES, COSDictionary(res).apply {
                    setItem(COSName.XOBJECT, COSDictionary().apply { used.forEach { k -> all.getItem(k)?.let { setItem(k, it) } } })
                })
            }
        }

        /** Namen aller Bilder und Formen, die [page] zeichnet; null, wenn es sich nicht sicher sagen lässt. */
        private fun drawnObjects(page: COSDictionary, res: COSDictionary, all: COSDictionary): Set<COSName>? {
            fun borrows(d: COSDictionary?) = d != null && !d.containsKey(COSName.RESOURCES) // greift auf die Liste der Seite zu
            Cos.dict(res.getItem(COSName.FONT))?.let { f ->
                if (f.keySet().any { k -> Cos.dict(f.getItem(k))?.let { it.getCOSName(COSName.SUBTYPE)?.name == "Type3" && borrows(it) } == true }) return null
            }
            val used = LinkedHashSet<COSName>()
            val parser = PDFStreamParser(PDPage(page))
            var last: Any? = null
            while (true) {
                val token = parser.parseNextToken() ?: break
                if (token is Operator && token.name == "Do") (last as? COSName)?.let { used += it }
                last = token
            }
            if (used.any { k -> Cos.dict(all.getItem(k))?.let { it.getCOSName(COSName.SUBTYPE)?.name == "Form" && borrows(it) } == true }) return null
            return used
        }

        private fun replacePageTree() {
            val root = COSDictionary()
            root.setItem(COSName.TYPE, COSName.PAGES)
            root.setItem(COSName.KIDS, COSArray().apply { keptPages.forEach { add(it) } })
            root.setInt(COSName.COUNT, keptPages.size)
            keptPages.forEach { it.setItem(COSName.PARENT, root) }
            cat.setItem(COSName.PAGES, root)
        }

        private fun fixPage(page: COSDictionary) {
            for (a in annots(page)) {
                if (a.containsKey(COSName.P)) a.setItem(COSName.P, page)
                val isLink = a.getCOSName(COSName.SUBTYPE)?.name == "Link"
                a.getItem(Cos.DEST)?.let { if (leadsOutside(it, isLink)) a.removeItem(Cos.DEST) }
                fixActionIn(a, Cos.A, isLink)
                Cos.dict(a.getItem(COSName.AA))?.let(::fixAdditionalActions)
                // Antwort auf eine Anmerkung einer anderen Seite
                Cos.dict(a.getItem(name("IRT")))?.let { if (it !in keptAnnots) a.removeItem(name("IRT")) }
            }
            Cos.dict(page.getItem(COSName.AA))?.let(::fixAdditionalActions)
            page.removeItem(name("B")) // Artikel-Perlen
        }

        // ------------------------------------------------------------------ Ziele, Links, Aktionen

        /** Originalseite eines Ziels oder -1; Ziele als Seitennummer werden auf das Seitenobjekt umgestellt. */
        private fun targetPage(value: COSBase?): Int {
            val arr = Cos.destArray(value, named) ?: return -1
            val idx = Cos.pageIndex(arr, origIndex)
            if (idx in keepSet && Cos.deref(arr.get(0)) is COSNumber) arr.set(0, allPages[idx])
            return idx
        }

        private fun leadsOutside(dest: COSBase?, count: Boolean): Boolean {
            val tp = targetPage(dest)
            val outside = tp >= 0 && tp !in keepSet
            if (count && tp >= 0) if (outside) linksCut++ else linksKept++
            return outside
        }

        private fun fixActionIn(owner: COSDictionary, key: COSName, count: Boolean) {
            val act = Cos.dict(owner.getItem(key)) ?: return
            when (val r = fixAction(act, count, 0)) { null -> owner.removeItem(key); act -> Unit; else -> owner.setItem(key, r) }
        }

        private fun fixAdditionalActions(aa: COSDictionary) = aa.keySet().toList().forEach { fixActionIn(aa, it, false) }

        /** @return dieselbe Aktion, die nächste der Kette (wenn das Ziel entfernt wurde) oder null. */
        private fun fixAction(act: COSDictionary, count: Boolean, depth: Int): COSDictionary? {
            if (depth > 10) return act
            Cos.dict(act.getItem(Cos.NEXT))?.let { nx ->
                val r = fixAction(nx, false, depth + 1)
                if (r == null) act.removeItem(Cos.NEXT) else if (r !== nx) act.setItem(Cos.NEXT, r)
            }
            if (act.getCOSName(Cos.S) != Cos.GOTO || !leadsOutside(act.getItem(Cos.D), count)) return act
            return Cos.dict(act.getItem(Cos.NEXT))
        }

        private fun fixOpenAction() {
            val key = name("OpenAction")
            when (val d = Cos.deref(cat.getItem(key))) {
                is COSArray -> if (targetPage(d) !in keepSet) cat.removeItem(key)
                is COSDictionary -> fixActionIn(cat, key, false)
                else -> Unit
            }
        }

        // ------------------------------------------------------------------ Formular

        /** Nur Felder mit Feldern auf behaltenen Seiten (oder ganz ohne sichtbares Feld) bleiben. */
        private fun fixForm() {
            val form = Cos.dict(cat.getItem(COSName.ACRO_FORM)) ?: return
            // XFA beschreibt das ganze Original und hätte Vorrang vor den einzelnen Feldern
            form.removeItem(name("XFA"))
            cat.removeItem(name("NeedsRendering"))
            val visited = identitySet<COSDictionary>()
            fun filter(key: COSName, alive: (COSDictionary) -> Boolean) {
                val old = Cos.array(form.getItem(key)) ?: return
                form.setItem(key, COSArray().apply {
                    for (i in 0 until old.size()) if (Cos.dict(old.get(i))?.let(alive) == true) add(old.get(i))
                })
            }
            filter(COSName.FIELDS) { pruneField(it, visited) }
            filter(name("CO")) { it !in forbidden }
        }

        private fun pruneField(f: COSDictionary, visited: MutableSet<COSDictionary>): Boolean {
            if (!visited.add(f)) return f !in forbidden
            if (f in forbidden) return false
            val kids = Cos.array(f.getItem(COSName.KIDS)) ?: return true
            val alive = (0 until kids.size()).filter { i -> Cos.dict(kids.get(i))?.let { pruneField(it, visited) } == true }
            if (alive.isEmpty()) { forbidden += f; return false }
            if (alive.size != kids.size()) {
                // /Opt gehört bei Kontrollkästchen und Optionsfeldern Eintrag für Eintrag zu /Kids
                val opt = Cos.array(f.getItem(COSName.OPT))
                if (opt != null && opt.size() == kids.size() && f.getCOSName(COSName.FT)?.name == "Btn")
                    f.setItem(COSName.OPT, COSArray().apply { alive.forEach { add(opt.get(it)) } })
                f.setItem(COSName.KIDS, COSArray().apply { alive.forEach { add(kids.get(it)) } })
            }
            return true
        }

        // ------------------------------------------------------------------ Gliederung (Lesezeichen)

        private fun fixOutline(): Int {
            val outlines = Cos.dict(cat.getItem(COSName.OUTLINES)) ?: return 0
            val items = filterOutline(outlines, identitySet(), 0)
            relink(outlines, items)
            if (items.isEmpty()) cat.removeItem(COSName.OUTLINES)
            return outlineCount
        }

        private var outlineCount = 0

        /** Punkte mit Ziel auf einer behaltenen Seite; Unterpunkte entfernter Punkte rücken auf. */
        private fun filterOutline(parent: COSDictionary, seen: MutableSet<COSDictionary>, depth: Int): List<COSDictionary> {
            val result = mutableListOf<COSDictionary>()
            if (depth > 40) return result
            var item = Cos.dict(parent.getItem(Cos.FIRST))
            while (item != null && seen.add(item)) {
                val next = Cos.dict(item.getItem(Cos.NEXT))
                val kids = filterOutline(item, seen, depth + 1)
                val target = Cos.targetOf(item)
                val tp = targetPage(target)
                val keep = when {
                    tp >= 0 -> tp in keepSet
                    kids.isNotEmpty() -> true                              // reine Überschrift
                    else -> target == null && item.containsKey(Cos.A)      // Web-Link, Datei …
                }
                if (keep) { relink(item, kids); result += item; outlineCount++ } else result += kids
                item = next
            }
            return result
        }

        /** Kinder eines Gliederungspunkts neu verketten; auf- und zugeklappte Punkte bleiben, wie sie waren. */
        private fun relink(parent: COSDictionary, kids: List<COSDictionary>) {
            if (kids.isEmpty()) { listOf(Cos.FIRST, COSName.LAST, COSName.COUNT).forEach { parent.removeItem(it) }; return }
            kids.forEachIndexed { i, k ->
                k.setItem(COSName.PARENT, parent)
                if (i > 0) k.setItem(COSName.PREV, kids[i - 1]) else k.removeItem(COSName.PREV)
                if (i < kids.size - 1) k.setItem(Cos.NEXT, kids[i + 1]) else k.removeItem(Cos.NEXT)
            }
            parent.setItem(Cos.FIRST, kids.first())
            parent.setItem(COSName.LAST, kids.last())
            fun count(d: COSDictionary) = (Cos.deref(d.getItem(COSName.COUNT)) as? COSNumber)?.intValue() ?: 0
            val visible = kids.sumOf { 1 + count(it).coerceAtLeast(0) }
            val open = !parent.containsKey(COSName.TITLE) || count(parent) > 0
            parent.setInt(COSName.COUNT, if (open) visible else -visible)
        }

        // ------------------------------------------------------------------ Benannte Ziele, Anhänge

        private fun fixNames() {
            Cos.dict(cat.getItem(COSName.DESTS))?.let { d -> d.keySet().toList().forEach { if (targetPage(d.getItem(it)) !in keepSet) d.removeItem(it) } }
            val names = Cos.dict(cat.getItem(COSName.NAMES))
            Cos.dict(names?.getItem(COSName.DESTS))?.let { tree ->
                names!!.setItem(COSName.DESTS, flatNameTree(Cos.nameTree(tree).filter { targetPage(it.value) in keepSet }))
            }
            if (!withAttachments) {
                names?.removeItem(name("EmbeddedFiles"))
                listOf("AF", "Collection").forEach { cat.removeItem(name(it)) }
            }
        }

        /** Namensbaum als ein Blatt, sortiert nach Bytes (wie die PDF-Norm verlangt). */
        private fun flatNameTree(entries: List<Cos.NameEntry>): COSDictionary {
            fun bytes(k: COSBase): ByteArray = when (k) { is COSString -> k.bytes; is COSName -> k.name.toByteArray(); else -> ByteArray(0) }
            val sorted = entries.sortedWith { x, y -> java.util.Arrays.compareUnsigned(bytes(x.key), bytes(y.key)) }
            return COSDictionary().apply { setItem(Cos.NAMES, COSArray().apply { sorted.forEach { add(it.key); add(it.value) } }) }
        }

        // ------------------------------------------------------------------ Strukturbaum (Tags für Vorleseprogramme)

        private enum class Part { KEPT, REMOVED, EMPTY }

        private fun fixStructure() {
            val root = Cos.dict(cat.getItem(COSName.STRUCT_TREE_ROOT)) ?: return
            if (runCatching { pruneKids(root, null, identitySet(), 0) }.getOrDefault(Part.REMOVED) != Part.KEPT) {
                cat.removeItem(COSName.STRUCT_TREE_ROOT)
                cat.removeItem(COSName.MARK_INFO)
                keptPages.forEach { it.removeItem(COSName.STRUCT_PARENTS) }
                return
            }
            // Rückverweise (Nummer der Seite bzw. Anmerkung → Strukturelement) nur noch für vorhandene Inhalte
            Cos.dict(root.getItem(name("ParentTree")))?.let { tree ->
                val used = structKeys()
                val nums = COSArray()
                numberTree(tree, sortedMapOf(), identitySet(), 0).forEach { (k, v) -> if (k in used) { nums.add(COSInteger.get(k.toLong())); nums.add(v) } }
                root.setItem(name("ParentTree"), COSDictionary().apply { setItem(name("Nums"), nums) })
            }
            Cos.dict(root.getItem(name("IDTree")))?.let { tree ->
                root.setItem(name("IDTree"), flatNameTree(Cos.nameTree(tree).filter { e -> Cos.dict(e.value)?.let { it in forbidden } == false }))
            }
        }

        /** Entfernt aus [elem] alles, was nur zu entfernten Seiten gehört. */
        private fun pruneKids(elem: COSDictionary, inherited: COSDictionary?, seen: MutableSet<COSDictionary>, depth: Int): Part {
            if (!seen.add(elem)) return if (elem in forbidden) Part.REMOVED else Part.KEPT
            check(depth < 400) { "structure tree too deep" }
            val page = Cos.dict(elem.getItem(name("Pg"))) ?: inherited
            fun ofPage(p: COSDictionary?) = if (p != null && p in forbidden) Part.REMOVED else Part.KEPT
            val raw = Cos.deref(elem.getItem(Cos.K))
            val kids = if (raw is COSArray) (0 until raw.size()).mapNotNull { raw.get(it) } else listOfNotNull(elem.getItem(Cos.K))
            val parts = kids.map { k ->
                when (val v = Cos.deref(k)) {
                    is COSNumber -> ofPage(page)
                    is COSDictionary -> when (v.getCOSName(COSName.TYPE)?.name) {
                        "MCR" -> ofPage(Cos.dict(v.getItem(name("Pg"))) ?: page)
                        "OBJR" -> if (Cos.deref(v.getItem(name("Obj")))?.let { it in forbidden } == true) Part.REMOVED else ofPage(Cos.dict(v.getItem(name("Pg"))) ?: page)
                        else -> pruneKids(v, page, seen, depth + 1)
                    }
                    else -> Part.EMPTY
                }
            }
            val result = when {
                Part.KEPT in parts -> Part.KEPT
                Part.REMOVED in parts || ofPage(page) == Part.REMOVED -> Part.REMOVED
                else -> Part.EMPTY
            }
            // Leere Elemente (z. B. leere Tabellenzellen) bleiben nur neben behaltenen Inhalten
            val rest = kids.filterIndexed { i, k ->
                val stays = parts[i] == Part.KEPT || (parts[i] == Part.EMPTY && result != Part.REMOVED)
                if (!stays) Cos.dict(k)?.let { forbidden += it }
                stays
            }
            if (result == Part.REMOVED) forbidden += elem
            else if (rest.size != kids.size) elem.setItem(Cos.K, if (rest.size == 1) rest[0] else COSArray().apply { rest.forEach { add(it) } })
            return result
        }

        private fun numberTree(node: COSDictionary?, out: java.util.SortedMap<Int, COSBase>, seen: MutableSet<COSDictionary>, depth: Int): Map<Int, COSBase> {
            if (node == null || depth > 40 || !seen.add(node)) return out
            Cos.array(node.getItem(name("Nums")))?.let { n ->
                for (i in 0 until n.size() - 1 step 2) (Cos.deref(n.get(i)) as? COSNumber)?.let { k -> n.get(i + 1)?.let { v -> out[k.intValue()] = v } }
            }
            Cos.array(node.getItem(COSName.KIDS))?.let { k -> for (i in 0 until k.size()) numberTree(Cos.dict(k.get(i)), out, seen, depth + 1) }
            return out
        }

        /** Alle Nummern, mit denen behaltene Seiten, Anmerkungen und eingebettete Formen auf den Strukturbaum verweisen. */
        private fun structKeys(): Set<Int> {
            val keys = HashSet<Int>()
            walk(keptPages) { obj ->
                if (obj is COSDictionary) for (k in listOf(COSName.STRUCT_PARENTS, COSName.STRUCT_PARENT))
                    (Cos.deref(obj.getItem(k)) as? COSNumber)?.let { keys += it.intValue() }
            }
            return keys
        }

        // ------------------------------------------------------------------ Seitenbezeichnungen

        /** Jede Seite behält ihre aufgedruckte Seitenzahl (z. B. „iv“ oder „A-3“). */
        private fun rebuildPageLabels(old: PDPageLabels) {
            val ranges = old.pageIndices.sorted().mapNotNull { s -> old.getPageLabelRange(s)?.let { s to it } }
            if (ranges.isEmpty()) return
            val labels = PDPageLabels(doc)
            var previous: Pair<Int, PDPageLabelRange>? = null
            kept.forEachIndexed { n, o ->
                val r = ranges.lastOrNull { it.first <= o } ?: ranges.first()
                if (n == 0 || r !== previous || o != kept[n - 1] + 1) labels.setLabelItem(n, PDPageLabelRange().apply {
                    r.second.style?.let { style = it }
                    r.second.prefix?.let { prefix = it }
                    start = r.second.start.coerceAtLeast(1) + (o - r.first).coerceAtLeast(0)
                })
                previous = r
            }
            doc.documentCatalog.pageLabels = labels
        }

        // ------------------------------------------------------------------ Sicherheitsnetz

        /** Besucht alle von [start] aus erreichbaren Objekte außer entfernten; /Parent der Seiten wird nicht verfolgt. */
        private fun walk(start: List<COSBase>, visit: (COSBase) -> Unit) {
            val seen = identitySet<COSBase>()
            val pages = identitySet<COSBase>().apply { addAll(keptPages) }
            val stack = ArrayDeque(start)
            fun push(v: COSBase?) { if (v != null && Cos.deref(v)?.let { it in forbidden } != true) stack.addLast(v) }
            while (stack.isNotEmpty()) {
                val obj = Cos.deref(stack.removeLast()) ?: continue
                if (obj in forbidden || !seen.add(obj)) continue
                visit(obj)
                when (obj) {
                    is COSDictionary -> obj.keySet().forEach { k -> if (!(k == COSName.PARENT && obj in pages)) push(obj.getItem(k)) }
                    is COSArray -> for (i in 0 until obj.size()) push(obj.get(i))
                    else -> Unit
                }
            }
        }

        /** Entfernt jeden übrigen Verweis auf entfernte Seiten, Anmerkungen und Strukturelemente. */
        private fun sweep(): Int {
            var cut = 0
            fun bad(v: COSBase?) = Cos.deref(v)?.let { it in forbidden } == true
            val info = doc.document.trailer.let { t -> listOfNotNull(t.getItem(COSName.INFO)) }
            walk(listOf<COSBase>(cat) + info) { obj ->
                when (obj) {
                    is COSDictionary -> obj.keySet().toList().forEach { if (bad(obj.getItem(it))) { obj.removeItem(it); cut++ } }
                    is COSArray -> for (i in 0 until obj.size()) if (bad(obj.get(i))) { obj.set(i, COSNull.NULL); cut++ }
                    else -> Unit
                }
            }
            return cut
        }
    }
}
