#!/usr/bin/env python3
"""Portable Windows-Ausgabe: alle Programmdateien in einem Ordner als ZIP.

Die Datei portable.txt sorgt dafür, dass Einstellungen und Protokolle im Unterordner „data“ bleiben.
    python3 make_portable.py <Programmdateien> <Ziel.zip> <JJJJ-MM-TT>
"""
import os
import sys
import zipfile

stage, target, date = sys.argv[1:4]
stamp = tuple(int(x) for x in date.split("-")) + (12, 0, 0)
FOLDER = "PDF Extractor"
MARKER = (
    "This file makes PDF Extractor portable: settings and logs are stored in the folder \"data\" next to the program.\r\n"
    "Delete it to use the normal folder of your Windows account instead.\r\n"
)


def add(zf, name, data):
    info = zipfile.ZipInfo(name, stamp)
    info.external_attr = 0o644 << 16
    info.compress_type = zipfile.ZIP_DEFLATED
    zf.writestr(info, data, compresslevel=9)


with zipfile.ZipFile(target, "w") as zf:
    add(zf, f"{FOLDER}/portable.txt", MARKER.encode("utf-8"))
    for folder, dirs, files in os.walk(stage):
        dirs.sort()
        for name in sorted(files):
            path = os.path.join(folder, name)
            rel = os.path.relpath(path, stage).replace(os.sep, "/")
            with open(path, "rb") as f:
                add(zf, f"{FOLDER}/{rel}", f.read())
