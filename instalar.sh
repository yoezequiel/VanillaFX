#!/usr/bin/env bash
# Uso: ./instalar.sh /ruta/a/tu/servidor
# Copia VanillaFX a plugins/ y descarga PacketEvents si no esta.
set -euo pipefail

SERVER="${1:-}"
if [ -z "$SERVER" ] || [ ! -d "$SERVER" ]; then
    echo "Uso: ./instalar.sh /ruta/a/tu/servidor" >&2
    exit 1
fi
HERE="$(cd "$(dirname "$0")" && pwd)"
PLUGINS="$SERVER/plugins"
mkdir -p "$PLUGINS"

PE_URL="https://cdn.modrinth.com/data/HYKaKraK/versions/qayhOCO2/packetevents-spigot-2.15.1.jar"
PE_SHA1="48878d8fea6643029c460b5a392daa38940997a8"

if ls "$PLUGINS" | grep -qiE '^packetevents.*\.jar$'; then
    echo "PacketEvents ya esta instalado; no se toca."
else
    echo "Descargando PacketEvents 2.15.1..."
    TMP="$(mktemp)"
    trap 'rm -f "$TMP"' EXIT
    curl -fsSL -o "$TMP" "$PE_URL"
    echo "$PE_SHA1  $TMP" | sha1sum -c --quiet -
    cp "$TMP" "$PLUGINS/packetevents-spigot-2.15.1.jar"
    chmod 644 "$PLUGINS/packetevents-spigot-2.15.1.jar"
fi

rm -f "$PLUGINS"/VanillaFX*.jar
cp "$HERE/dist/VanillaFX.jar" "$PLUGINS/VanillaFX.jar"
echo "Listo. Reinicia el servidor y usa /inmersivo dentro del juego."
