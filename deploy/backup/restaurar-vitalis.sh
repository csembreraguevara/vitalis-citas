#!/bin/bash
# =====================================================================
# Restauración de un respaldo de vitalis_citas.
# Uso: DB_PASSWORD=... ./restaurar-vitalis.sh backups/vitalis_citas_AAAAMMDD_HHMMSS.sql.gz [base_destino]
# Si se indica base_destino, restaura en esa base (útil para probar el respaldo
# sin tocar la base en uso); si no, restaura sobre vitalis_citas.
# =====================================================================
set -euo pipefail
ARCHIVO=${1:?Indique el archivo .sql.gz}
DESTINO=${2:-}
DB_HOST=${DB_HOST:-127.0.0.1}; DB_PORT=${DB_PORT:-3306}; DB_USER=${DB_USER:-root}
: "${DB_PASSWORD:?Defina DB_PASSWORD}"
export MYSQL_PWD="$DB_PASSWORD"

# Comprueba la integridad antes de restaurar.
[ -f "$ARCHIVO.sha256" ] && sha256sum -c "$ARCHIVO.sha256"

if [ -n "$DESTINO" ]; then
  mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" -e "CREATE DATABASE IF NOT EXISTS \`$DESTINO\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"
  # Cambia el nombre de la base dentro del volcado para no sobrescribir la original.
  zcat "$ARCHIVO" | sed -E "s/^(CREATE DATABASE .*|USE )\`vitalis_citas\`/\1\`$DESTINO\`/" \
    | mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" --default-character-set=utf8mb4
else
  zcat "$ARCHIVO" | mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" --default-character-set=utf8mb4
fi
echo "$(date '+%F %T') Restaurado $ARCHIVO en ${DESTINO:-vitalis_citas}"
