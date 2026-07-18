#!/usr/bin/env bash
# 匠心坊首次部署 / 更新脚本，在服务器 /opt/craftsman 下运行。
#
# 用法：
#   首次部署（会引导生成 .env、构建前端、起容器、装 Nginx 配置）：
#     sudo ./scripts/deploy.sh
#   更新（拉代码后重起容器 + 重建前端）：
#     sudo ./scripts/deploy.sh --update
#
# 前置：Docker、Docker Compose、Node.js 18+、Nginx 已装。
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/craftsman}"
NGINX_DOMAIN="${NGINX_DOMAIN:-craftsman.example.com}"
cyan(){ printf '\033[36m%s\033[0m\n' "$1"; }
red(){ printf '\033[31m%s\033[0m\n' "$1"; }
green(){ printf '\033[32m%s\033[0m\n' "$1"; }

cd "$APP_DIR"

# ---------- 1. 校验依赖 ----------
need(){ command -v "$1" >/dev/null 2>&1 || { red "缺少依赖：$1，请先安装"; exit 1; }; }
need docker
need node 2>/dev/null || true   # 容器化后端不强制本地有 java/mvn
if ! docker compose version >/dev/null 2>&1; then red "需要 Docker Compose v2"; exit 1; fi

# ---------- 2. .env ----------
gen_secret(){ head -c 48 /dev/urandom | base64 | tr -d '/+=' | cut -c1-64; }

if [ ! -f .env ]; then
  cyan "首次部署：生成 .env（请稍后手动核对域名与密码）"
  cp .env.example .env
  DB_PW="$(gen_secret)"
  JWT="$(gen_secret)"
  # 用 sed 替换占位（macOS/bash 通用）
  sed -i.bak -e "s|^DB_PASSWORD=.*|DB_PASSWORD=${DB_PW}|" \
             -e "s|^JWT_SECRET=.*|JWT_SECRET=${JWT}|" \
             -e "s|^CORS_ALLOWED_ORIGINS=.*|CORS_ALLOWED_ORIGINS=https://${NGINX_DOMAIN}|" \
             .env
  rm -f .env.bak
  green ".env 已生成，DB_PASSWORD / JWT_SECRET 已填随机值"
  echo ">>> 请编辑 $APP_DIR/.env 把 CORS_ALLOWED_ORIGINS 改成你的正式域名 <<<"
else
  green ".env 已存在，跳过生成"
fi

# ---------- 3. 构建前端 ----------
cyan "构建前端 dist/"
if [ ! -d node_modules ]; then npm install; fi
npm run build

# ---------- 4. 起容器 ----------
cyan "构建并启动 mysql + backend 容器"
docker compose up -d --build
docker compose ps

# ---------- 5. Nginx 配置 ----------
NGINX_CONF="/etc/nginx/sites-available/craftsman.conf"
if [ ! -L /etc/nginx/sites-enabled/craftsman.conf ]; then
  cyan "安装 Nginx 站点配置（域名占位：$NGINX_DOMAIN，请在 $NGINX_CONF 中改证书路径和域名）"
  sed "s|craftsman.example.com|${NGINX_DOMAIN}|g" nginx/craftsman.conf | sudo tee "$NGINX_CONF" >/dev/null
  sudo ln -sf "$NGINX_CONF" /etc/nginx/sites-enabled/craftsman.conf
  echo ">>> 证书若已就绪，执行：sudo nginx -t && sudo systemctl reload nginx <<<"
  echo ">>> 证书未就绪：先 certbot --nginx -d $NGINX_DOMAIN，再 reload <<<"
else
  green "Nginx 配置已安装，跳过"
fi
if sudo nginx -t 2>/dev/null; then
  sudo systemctl reload nginx || true
  green "Nginx 已 reload"
fi

green "部署完成。访问 https://$NGINX_DOMAIN"
echo "  查看后端日志：docker compose logs -f backend"
echo "  首次启动后端需等约 40s，可通过 curl -s http://127.0.0.1:8080/ 检查"