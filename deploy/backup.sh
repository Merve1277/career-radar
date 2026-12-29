#!/bin/sh
set -eu
umask 077
: "${BACKUP_DIR:?Set an encrypted off-host backup destination}"
mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"
stamp=$(date -u +%Y%m%dT%H%M%SZ)
docker compose --env-file deploy/private.env -f deploy/compose.beta.yaml exec -T db \
  pg_dumpall -U careerradar_admin --globals-only > "$BACKUP_DIR/globals-$stamp.sql"
for name in careerradar keycloak; do
  docker compose --env-file deploy/private.env -f deploy/compose.beta.yaml exec -T db \
    pg_dump -U careerradar_admin -Fc "$name" > "$BACKUP_DIR/$name-$stamp.dump"
done
if command -v sha256sum >/dev/null 2>&1; then
  (cd "$BACKUP_DIR" && sha256sum "globals-$stamp.sql" "careerradar-$stamp.dump" "keycloak-$stamp.dump" > "SHA256SUMS-$stamp")
else
  (cd "$BACKUP_DIR" && shasum -a 256 "globals-$stamp.sql" "careerradar-$stamp.dump" "keycloak-$stamp.dump" > "SHA256SUMS-$stamp")
fi
