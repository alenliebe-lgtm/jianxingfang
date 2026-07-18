#!/usr/bin/env bash
# MySQL 自动备份脚本，配合 cron 每日执行。
# 用法（root 的 crontab，每天 03:17）：
#   17 3 * * * /opt/craftsman/scripts/backup-mysql.sh >> /var/log/craftsman-backup.log 2>&1
#
# 行为：导出 craftsman_db 到 backup 目录，gzip 压缩，保留最近 N 天，更老的自动删除。
# 在 /opt/craftsman 目录下运行（需要能读到 .env 里的 DB_PASSWORD 和 compose 文件）。
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/craftsman}"
BACKUP_DIR="${BACKUP_DIR:-/opt/craftsman/backups}"
KEEP_DAYS="${KEEP_DAYS:-14}"
DB_NAME="craftsman_db"

cd "$APP_DIR"

if [ ! -f .env ]; then
  echo "[$(date '+%F %T')] ERROR: $APP_DIR/.env not found" >&2
  exit 1
fi

# 从 .env 取 DB_PASSWORD（不写进命令行避免被 ps 看到）
set -a; . ./.env; set +a
if [ -z "${DB_PASSWORD:-}" ]; then
  echo "[$(date '+%F %T')] ERROR: DB_PASSWORD is empty" >&2
  exit 1
fi

mkdir -p "$BACKUP_DIR"
STAMP="$(date +%Y%m%d_%H%M%S)"
FILE="$BACKUP_DIR/craftsman_${STAMP}.sql.gz"

# 通过 docker compose exec 在容器内导出，密码用 MYSQL_PWD 传递
echo "[$(date '+%F %T')] backing up to $FILE"
docker compose exec -T -e MYSQL_PWD="$DB_PASSWORD" mysql \
  sh -c "exec mysqldump -uroot --single-transaction --routines --triggers --events ${DB_NAME} | gzip" \
  > "$FILE"

if [ ! -s "$FILE" ]; then
  echo "[$(date '+%F %T')] ERROR: backup file is empty" >&2
  rm -f "$FILE"
  exit 1
fi

# 清理过期备份
find "$BACKUP_DIR" -name 'craftsman_*.sql.gz' -mtime +${KEEP_DAYS} -delete
echo "[$(date '+%F %T')] done (kept $(ls -1 "$BACKUP_DIR"/craftsman_*.sql.gz 2>/dev/null | wc -l | tr -d ' ') backups)"