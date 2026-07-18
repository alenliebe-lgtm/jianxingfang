#!/usr/bin/env bash
# 续期 Let's Encrypt 证书并重载 Nginx，配合 cron 每周执行。
# 用法（root 的 crontab，每周一 03:33）：
#   33 3 * * 1 /opt/craftsman/scripts/renew-ssl.sh >> /var/log/craftsman-renew.log 2>&1
set -euo pipefail

# certbot 续期：仅当证书临近过期才会真正续期，否则 no-op
if command -v certbot >/dev/null 2>&1; then
  certbot renew --quiet
elif command -v /usr/bin/certbot >/dev/null 2>&1; then
  /usr/bin/certbot renew --quiet
else
  echo "[$(date '+%F %T')] ERROR: certbot not found" >&2
  exit 1
fi

# 只有在用了 Nginx 插件或证书更新后需要重载；这里无脑 reload，幂等无害
if systemctl is-active --quiet nginx; then
  systemctl reload nginx
  echo "[$(date '+%F %T')] nginx reloaded"
else
  echo "[$(date '+%F %T')] WARN: nginx not active, skip reload"
fi