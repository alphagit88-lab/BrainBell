#!/bin/bash
# Makes ~/Downloads/primelife-server.zip: backend + libraries + admin website, for cPanel. It holds no passwords or keys.
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
zip="$HOME/Downloads/primelife-server.zip"

rsync -a backend/ "$work/primelife/" \
  --exclude '.env' --exclude '.env.backup' --exclude '.env.production' --exclude '/vendor' --exclude '/node_modules' --exclude '/tests' \
  --exclude '/storage/app/firebase-auth.json' --exclude '/storage/logs/*.log' --exclude '/bootstrap/cache/*.php' \
  --exclude '/storage/framework/sessions/*' --exclude '/storage/framework/views/*.php' --exclude '/storage/framework/cache/data/*' \
  --exclude '/public/storage' --exclude '/database/*.sqlite' --exclude '.phpunit*' --exclude '.DS_Store'
cp deploy/env.example "$work/primelife/.env.live"
composer install --working-dir="$work/primelife" --no-dev --optimize-autoloader --no-scripts --no-interaction --quiet
(cd web && npm run build)
cp -R web/dist/. "$work/primelife/public/"
rm -f "$zip"
(cd "$work" && zip -qr "$zip" primelife)
ls -lh "$zip"
