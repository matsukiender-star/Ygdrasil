#!/usr/bin/env bash
set -euo pipefail

# Revisa reglas de código del repo (AGENTS.md):
# 1. Ningún archivo .kt en app/ puede pasar de 800 líneas.
# 2. Nada de Color(0x en ui/ fuera de ui/kit/.
# 3. Nada de import androidx.compose.material3 en ui/ fuera de ui/kit/.

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

MAX_LINES=800
FAIL=0

while IFS= read -r -d '' file; do
    lines=$(wc -l < "$file")
    if [ "$lines" -gt "$MAX_LINES" ]; then
        echo "ERROR [max-$MAX_LINES-lineas] $file: tiene $lines líneas (máximo $MAX_LINES)"
        FAIL=1
    fi
done < <(find app -path '*/build/*' -prune -o -type f -name '*.kt' -print0 | sort -z)

while IFS= read -r -d '' file; do
    if matches=$(grep -n "Color(0x" "$file"); then
        while IFS= read -r line; do
            echo "ERROR [sin-color-suelto] $file:$line (usa colores del tema Yg.c en vez de Color(0x...))"
        done <<< "$matches"
        FAIL=1
    fi

    if matches=$(grep -n "import androidx\.compose\.material3" "$file"); then
        while IFS= read -r line; do
            echo "ERROR [sin-material3] $file:$line (no usar Material 3 fuera de ui/kit/)"
        done <<< "$matches"
        FAIL=1
    fi
done < <(find app -path '*/build/*' -prune -o -path '*/ui/kit/*' -prune -o -path '*/ui/*.kt' -type f -print0 | sort -z)

if [ "$FAIL" -ne 0 ]; then
    echo "check-repo.sh: se encontraron violaciones a las reglas del repo."
    exit 1
fi

echo "check-repo.sh: OK (todas las reglas pasaron)."
