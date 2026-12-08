#!/usr/bin/env bash
# Copie săptămânală a bazei Supabase pe VM: planul gratuit nu are backup-uri pe care să le poți descărca.
# Salvează schema public (tot ce scrie aplicația, plus istoricul Flyway); pozele rămân în Supabase Storage.
# Pe server, lângă .env, în ~/upb-unify. O singură dată, cu `crontab -e` (duminică la 4 dimineața):
#   0 4 * * 0 bash ~/upb-unify/backup.sh >> ~/upb-unify/backup.log 2>&1
# Restaurare: gunzip -c ~/backups/<fișier>.sql.gz | psql "<url>"
set -euo pipefail
cd "$(dirname "$0")"
# Doar valorile de care e nevoie, citite ca text: `. ./.env` rula fișierul ca script, iar o parolă cu ' sau ; îl oprea.
# Ca docker compose: CHEIE=valoare, cu ghilimele opționale în jur.
env_value() {
  local value
  value=$(grep -m1 "^$1=" .env | cut -d= -f2-) || true
  if [[ $value =~ ^\"(.*)\"$ || $value =~ ^\'(.*)\'$ ]]; then value=${BASH_REMATCH[1]}; fi
  [ -n "$value" ] || { echo "$1 lipsește din .env" >&2; exit 1; }
  printf '%s' "$value"
}
DB_URL=$(env_value DB_URL)
PGUSER=$(env_value DB_USER)
PGPASSWORD=$(env_value DB_PASS)
# Parola ajunge în container prin mediu, nu pe linia de comandă, unde ar apărea în `ps`.
export PGUSER PGPASSWORD

DIR=~/backups; KEEP=8
mkdir -p "$DIR"
FILE="$DIR/upb-unify-$(date +%F).sql.gz"
# Întâi într-un fișier temporar: o copie întreruptă nu ia locul uneia bune.
docker run --rm -e PGUSER -e PGPASSWORD postgres:17-alpine \
  pg_dump "${DB_URL#jdbc:}" --schema=public --no-owner --no-privileges | gzip > "$FILE.tmp"
mv "$FILE.tmp" "$FILE"
ls -1t "$DIR"/upb-unify-*.sql.gz | tail -n +$((KEEP + 1)) | xargs -r rm --
echo "$(date '+%F %T') backup $FILE ($(du -h "$FILE" | cut -f1))"
