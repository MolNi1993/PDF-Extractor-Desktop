#!/usr/bin/env python3
"""
Erzeugt src/test/resources/Features.pdf: ein künstliches PDF mit allem, was beim Entnehmen von Seiten schiefgehen kann.

12 Seiten mit geerbten Schriften und Seitengrößen, Gliederung, Links, benannten Zielen, Formularfeldern, Anhang,
Strukturbaum (Tags), Seitenbezeichnungen, Ebene und Metadaten. Jede Seite n enthält den Text „MARK-nn“.

    python3 tools/make_test_pdf.py          benötigt: pip install pikepdf
"""
import os

import pikepdf
from pikepdf import Array, Dictionary, Name, String

N = 12
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "test", "resources", "Features.pdf")


def main():
    pdf = pikepdf.new()
    new = pdf.make_indirect
    font = new(Dictionary(Type=Name.Font, Subtype=Name.Type1, BaseFont=Name.Helvetica, Encoding=Name.WinAnsiEncoding))
    layer = new(Dictionary(Type=Name.OCG, Name=String("Notes")))
    # Schriften, Ebene, Seitengröße und Drehung stehen nur in übergeordneten Knoten und werden von den Seiten geerbt
    root = new(Dictionary(Type=Name.Pages, Count=N, MediaBox=Array([0, 0, 420, 595]),
                          Resources=Dictionary(Font=Dictionary(F1=font), Properties=Dictionary(L1=layer))))
    groups, pages = [], []
    for g in range(3):
        node = new(Dictionary(Type=Name.Pages, Count=4, Parent=root))
        if g == 2:
            node.Rotate = 90
        kids = []
        for k in range(4):
            i = g * 4 + k
            text = (f"/P <</MCID 0>> BDC BT /F1 40 Tf 40 480 Td (MARK-{i + 1:02d}) Tj ET EMC\n"
                    f"/OC /L1 BDC BT /F1 12 Tf 40 440 Td (Layer text {i + 1}) Tj ET EMC\n")
            pg = new(Dictionary(Type=Name.Page, Parent=node, Contents=pdf.make_stream(text.encode()), StructParents=i))
            if i == 6:
                pg.MediaBox = Array([0, 0, 842, 595])
            pages.append(pg)
            kids.append(pg)
        node.Kids = Array(kids)
        groups.append(node)
    root.Kids = Array(groups)
    cat = pdf.Root
    cat.Pages = root
    cat.OCProperties = Dictionary(OCGs=Array([layer]), D=Dictionary(ON=Array([layer]), Order=Array([layer])))

    # Links: Seite 2 → Seite 3 (direkt), Seite 2 → Seite 9 (Aktion), Seite 3 → benanntes Ziel auf Seite 10
    def link(page, y, **kw):
        a = new(Dictionary(Type=Name.Annot, Subtype=Name.Link, Rect=Array([40, y, 200, y + 20]), P=page, Border=Array([0, 0, 1]), **kw))
        if Name.Annots not in page:
            page.Annots = Array()
        page.Annots.append(a)
        return a

    link(pages[1], 300, Dest=Array([pages[2], Name.Fit]))
    link(pages[1], 330, A=Dictionary(S=Name.GoTo, D=Array([pages[8], Name.Fit])))
    link(pages[1], 360, A=Dictionary(S=Name.URI, URI=String("https://example.org/")))
    link(pages[2], 300, Dest=String("chapter-10"))
    note = new(Dictionary(Type=Name.Annot, Subtype=Name.Text, Rect=Array([300, 500, 320, 520]), P=pages[3], Contents=String("Comment on page 4")))
    pages[3].Annots = Array([note])
    cat.Names = Dictionary(
        Dests=Dictionary(Names=Array([String("chapter-10"), Array([pages[9], Name.Fit]), String("chapter-3"), Array([pages[2], Name.Fit])])),
        EmbeddedFiles=Dictionary(Names=Array([String("data.txt"), new(Dictionary(
            Type=Name.Filespec, F=String("data.txt"), UF=String("data.txt"),
            EF=Dictionary(F=pdf.make_stream(b"ATTACHMENT-CONTENT", Type=Name.EmbeddedFile))))])))
    cat.OpenAction = Array([pages[8], Name.Fit])

    # Formular: ein Feld auf Seite 3, eines auf Seite 9, eines mit Feldern auf beiden
    def widget(page, y, **kw):
        w = new(Dictionary(Type=Name.Annot, Subtype=Name.Widget, Rect=Array([40, y, 240, y + 24]), P=page, F=4, MK=Dictionary(BC=Array([0, 0, 1])), **kw))
        if Name.Annots not in page:
            page.Annots = Array()
        page.Annots.append(w)
        return w

    f3 = widget(pages[2], 200, FT=Name.Tx, T=String("name"), V=String("Value 3"), DA=String("/F1 12 Tf 0 g"))
    f9 = widget(pages[8], 200, FT=Name.Tx, T=String("secret"), V=String("FIELD-ON-9"), DA=String("/F1 12 Tf 0 g"))
    both = new(Dictionary(FT=Name.Tx, T=String("both"), V=String("same"), DA=String("/F1 12 Tf 0 g")))
    both.Kids = Array([widget(pages[2], 160, Parent=both), widget(pages[8], 160, Parent=both)])
    cat.AcroForm = Dictionary(Fields=Array([f3, f9, both]), DR=Dictionary(Font=Dictionary(F1=font)), DA=String("/F1 12 Tf 0 g"), NeedAppearances=True)

    # Seitenbezeichnungen: i–iv, danach 1–8
    cat.PageLabels = Dictionary(Nums=Array([0, Dictionary(S=Name.r), 4, Dictionary(S=Name.D)]))

    # Strukturbaum: Document → je Seite ein Abschnitt mit einem Absatz
    tree = new(Dictionary(Type=Name.StructTreeRoot))
    doc = new(Dictionary(Type=Name.StructElem, S=Name.Document, P=tree))
    sects, nums = [], []
    for i, pg in enumerate(pages):
        sect = new(Dictionary(Type=Name.StructElem, S=Name.Sect, P=doc, ID=String(f"s{i + 1:02d}")))
        para = new(Dictionary(Type=Name.StructElem, S=Name.P, P=sect, Pg=pg, K=0, Alt=String(f"ALT-{i + 1:02d}")))
        sect.K = para
        sects.append(sect)
        nums += [i, Array([para])]
    doc.K = Array(sects)
    tree.K = doc
    tree.ParentTree = new(Dictionary(Nums=Array(nums)))
    tree.ParentTreeNextKey = N
    tree.IDTree = Dictionary(Names=Array([x for i, s in enumerate(sects) for x in (String(f"s{i + 1:02d}"), s)]))
    cat.StructTreeRoot = tree
    cat.MarkInfo = Dictionary(Marked=True)
    cat.Lang = String("en")

    with pdf.open_outline() as outline:
        for i in (0, 4, 8):
            part = pikepdf.OutlineItem(f"Part {i // 4 + 1}", i)
            part.children.extend(pikepdf.OutlineItem(f"Page {k + 1}", k) for k in range(i, i + 4))
            outline.root.append(part)
    with pdf.open_metadata() as meta:
        meta["dc:title"] = "Feature test"
    pdf.docinfo["/Title"] = "Feature test"
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    pdf.save(OUT, compress_streams=False, object_stream_mode=pikepdf.ObjectStreamMode.disable, deterministic_id=True)
    print(OUT)


if __name__ == "__main__":
    main()
