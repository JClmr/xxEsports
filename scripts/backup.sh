#!/usr/bin/env bash
# 备份业务库 + 上传目录，保留 14 天。放到服务器上跑，路径用 XX_HOME 覆盖：
#   XX_HOME=/opt/xx-esports ./backup.sh
# 建议挂个 crontab：0 3 * * * XX_HOME=/opt/xx-esports /opt/xx-esports/backup.sh >> /opt/xx-esports/logs/backup.log 2>&1
set -euo pipefail

XX_HOME="${XX_HOME:-/opt/xx-esports}"
cd "$XX_HOME"

set -a
. ./.env
set +a

mkdir -p backups
ts="$(date +%F-%H%M)"

# 库
export PGPASSWORD="$DB_PASSWORD"
pg_dump -h "${DB_HOST:-127.0.0.1}" -p "${DB_PORT:-5432}" -U "$DB_USER" -d "$DB_NAME" | gzip > "backups/db-${ts}.sql.gz"

# 图
tar -czf "backups/uploads-${ts}.tar.gz" data/uploads

# 十四天前的老备份，该请出去了
find backups -type f -mtime +14 -delete
ls -lh "backups/db-${ts}.sql.gz" "backups/uploads-${ts}.tar.gz"
