#!/bin/sh
# Linux-Starter: ruft die mitgelieferte Java-Laufzeit auf.
here=$(dirname "$(readlink -f "$0")")
# Ohne UTF-8 könnte Java Dateinamen mit Umlauten nicht öffnen
[ "$(locale charmap 2>/dev/null)" = UTF-8 ] || { LC_ALL=C.UTF-8; export LC_ALL; }
# Hochauflösende Bildschirme: Java kennt nur GDK_SCALE, viele Desktops (z. B. KDE) setzen nur Xft.dpi
if [ -z "$GDK_SCALE" ]; then
    dpi=$(xrdb -query 2>/dev/null | sed -n 's/^Xft\.dpi:[[:space:]]*\([0-9][0-9]*\).*/\1/p')
    [ "${dpi:-96}" -ge 168 ] 2>/dev/null && { GDK_SCALE=$(((dpi + 48) / 96)); export GDK_SCALE; }
fi
exec "$here/runtime/bin/java" \
    "-Dpdfextractor.home=$here" "-Dskiko.library.path=$here/app" "-Djna.boot.library.path=$here/app" -Djna.nosys=true \
    -XX:MaxRAMPercentage=50 -Xss2m \
    -jar "$here/app/pdf-extractor.jar" "$@"
