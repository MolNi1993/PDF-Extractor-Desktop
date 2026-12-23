#!/usr/bin/env python3
"""
Erzeugt src/main/resources/i18n/<sprache>.properties aus tools/strings/*.py und prüft die Platzhalter.

    python3 tools/gen_strings.py

Welche Sprache beim ersten Start vorausgewählt ist, steht in AppInfo.kt (DEFAULT_LANGUAGE).
"""
import importlib.util
import os
import re
import sys

LANGS = ["de", "en", "zh", "hi", "es", "fr", "ar", "bn", "pt", "ru", "ur"]
HERE = os.path.dirname(os.path.abspath(__file__))
PH = re.compile(r"%(\d+\$)?[sd]")


def load_parts():
    texts, plurals = {}, {}
    folder = os.path.join(HERE, "strings")
    for name in sorted(os.listdir(folder)):
        if not name.endswith(".py"):
            continue
        spec = importlib.util.spec_from_file_location(name[:-3], os.path.join(folder, name))
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        for k, v in getattr(mod, "T", {}).items():
            if k in texts:
                sys.exit(f"Doppelter Schlüssel: {k}")
            texts[k] = v
        plurals.update(getattr(mod, "P", {}))
    return texts, plurals


def french_spacing(s):
    nb = "\u00a0"
    s = s.replace("« ", "«" + nb).replace(" »", nb + "»")
    return re.sub(r" ([:;?!])", nb + r"\1", s)


def escape(s, lang):
    """Wert für eine Java-Properties-Datei (UTF-8)."""
    if lang == "fr":
        s = french_spacing(s)
    s = s.replace(" %%", "\u00a0%%")
    s = s.replace("\\", "\\\\").replace("\n", "\\n")
    return "\\" + s if s[:1] == " " else s


def main(out_dir):
    texts, plurals = load_parts()
    errors = []
    for key, values in texts.items():
        if len(values) != len(LANGS):
            errors.append(f"{key}: {len(values)} statt {len(LANGS)} Sprachen")
            continue
        ref = sorted(PH.findall(values[0]))
        for lang, v in zip(LANGS, values):
            if sorted(PH.findall(v)) != ref:
                errors.append(f"{key} [{lang}]: Platzhalter {sorted(PH.findall(v))} statt {ref}")
            if not v.strip():
                errors.append(f"{key} [{lang}]: leer")
            if "%" in v and not ref and "%%" not in v and "٪" not in v:
                errors.append(f"{key} [{lang}]: einzelnes % ohne Platzhalter")
    for key, per_lang in plurals.items():
        for lang in LANGS:
            if lang not in per_lang or "other" not in per_lang[lang]:
                errors.append(f"plurals {key} [{lang}]: „other“ fehlt")
    if errors:
        print("\n".join(errors))
        sys.exit(1)

    check_usage(texts, plurals)
    os.makedirs(out_dir, exist_ok=True)
    for i, lang in enumerate(LANGS):
        out = ["# Erzeugt von tools/gen_strings.py – nicht von Hand bearbeiten."]
        out += [f"{key}={escape(values[i], lang)}" for key, values in texts.items()]
        for key, per_lang in plurals.items():
            out += [f"{key}.{q}={escape(t, lang)}" for q, t in per_lang[lang].items()]
        with open(os.path.join(out_dir, f"{lang}.properties"), "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(out) + "\n")
    print(f"{len(texts)} Texte + {len(plurals)} Mengenformen in {len(LANGS)} Sprachen geschrieben.")


def check_usage(texts, plurals):
    """Jeder im Quellcode benutzte Text muss existieren, jeder vorhandene benutzt werden."""
    src = ""
    for folder, _, files in os.walk(os.path.join(HERE, "..", "src", "main", "kotlin")):
        for name in files:
            if name.endswith(".kt"):
                with open(os.path.join(folder, name), encoding="utf-8") as f:
                    src += f.read()
    known = set(texts) | set(plurals)
    used = set(re.findall(r'"([a-z]+(?:_[a-z0-9]+)*)"', src))
    called = set(re.findall(r'(?:Txt\.get|Txt\.plural|\btr|\bplural)\("([a-z0-9_]+)"', src))
    if called - known:
        sys.exit("Im Quellcode benutzt, aber nicht vorhanden: " + ", ".join(sorted(called - known)))
    if known - used:
        print("Unbenutzte Texte: " + ", ".join(sorted(known - used)))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "src", "main", "resources", "i18n"))
