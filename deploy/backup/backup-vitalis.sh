#!/bin/bash
# =====================================================================
# Respaldo de la base de datos vitalis_citas (MySQL 8.0)
# - Copia consistente sin bloquear la aplicación (--single-transaction, InnoDB).
# - Incluye rutinas, triggers y eventos; comprime con gzip.
# - Conserva los últimos DIAS_RETENCION días y borra los más antiguos.
# Variables (con valores por defecto):
#   DB_HOST=127.0.0.1 DB_PORT=3306 DB_USER=root DB_PASSWORD=(obligatoria)
#   DB_NAME=vitalis_citas BACKUP_DIR=./backups DIAS_RETENCION=7
# Programación diaria sugerida (cron, 02:00):
#   0 2 * * * DB_PASSWORD=... /opt/vitalis/backup-vitalis.sh >> /var/log/vitalis-backup.log 2>&1
# =====================================================================
set -euo pipefail
DB_HOST=${DB_HOST:-127.0.0.1}; DB_PORT=${DB_PORT:-3306}; DB_USER=${DB_USER:-root}
DB_NAME=${DB_NAME:-vitalis_citas}; BACKUP_DIR=${BACKUP_DIR:-./backups}; DIAS_RETENCION=${DIAS_RETENCION:-7}
: "${DB_PASSWORD:?Defina DB_PASSWORD (no se escribe en el script)}"

mkdir -p "$BACKUP_DIR"
ARCHIVO="$BACKUP_DIR/${DB_NAME}_$(date +%Y%m%d_%H%M%S).sql.gz"

# La clave va por variable de entorno, no en la línea de comandos (no queda en el historial ni en ps).
export MYSQL_PWD="$DB_PASSWORD"
mysqldump -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" \
  --single-transaction --routines --triggers --events --set-gtid-purged=OFF \
  --default-character-set=utf8mb4 --databases "$DB_NAME" | gzip -9 > "$ARCHIVO"

# Verificación: el archivo no está vacío y termina con la marca de volcado completo.
if [ ! -s "$ARCHIVO" ] || ! zcat "$ARCHIVO" | tail -1 | grep -q "Dump completed"; then
  echo "$(date '+%F %T') ERROR: respaldo incompleto $ARCHIVO" >&2; rm -f "$ARCHIVO"; exit 1
fi
sha256sum "$ARCHIVO" > "$ARCHIVO.sha256"
echo "$(date '+%F %T') OK $ARCHIVO ($(du -h "$ARCHIVO" | cut -f1))"

# Retención: borra respaldos con más de DIAS_RETENCION días.
find "$BACKUP_DIR" -name "${DB_NAME}_*.sql.gz*" -mtime +"$DIAS_RETENCION" -print -delete
