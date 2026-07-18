# 匠心坊 — 手工艺品定制平台

Spring Boot 3 (Java 17) 后端 + Vue 3 前端 + MySQL 8 的手工艺品定制/电商平台。
前端由 Vite 构建，后端容器化运行，Nginx 同源托管前端并反代后端 API。

## 本地开发

前置：Node.js 18+、Docker + Docker Compose、JDK 17、Maven 3.9+（如需在宿主机跑后端）。

1. 复制环境变量并按需修改：
   ```bash
   cp .env.example .env
   ```
   - `DB_PASSWORD`：MySQL root 密码
   - `JWT_SECRET`：JWT 签名密钥（≥32 字符）
2. 只起 MySQL（后端/前端仍在宿主机运行，方便调试）：
   ```bash
   docker compose up -d mysql
   ```
3. 启动后端（开发模式下 `DB_URL` 指向 `127.0.0.1:3306`）：
   ```bash
   npm run backend:dev
   ```
4. 启动前端：
   ```bash
   npm install
   npm run dev
   ```
   前端开在 http://localhost:3000，`/api` 经 Vite 代理转发到 http://localhost:8080。

## 生产部署

目标架构：MySQL + 后端都在 Docker 中运行，前端构建产物 `dist/` 由服务器 Nginx 同源托管，`/api/*` 反代到 `127.0.0.1:8080`（后端容器映射到本地的端口）。

### 1. 准备服务器环境

- 安装 Docker、Docker Compose、Nginx
- 准备域名解析和 SSL 证书（Let's Encrypt 或云厂商免费证书）
- 仅放行 80/443；后端 8080、MySQL 3306 不要对公网开放

### 2. 上传代码与配置

```bash
# 服务器上创建目录
sudo mkdir -p /opt/craftsman
sudo chown $USER:$USER /opt/craftsman

# 把代码上传到 /opt/craftsman（仓库根目录）
# git clone 或 rsync 上传均可
```

### 3. 填写生产环境变量

在服务器 `/opt/craftsman` 下：

```bash
cp .env.example .env
# 编辑 .env，务必修改以下项：
#   DB_PASSWORD      强随机密码
#   JWT_SECRET       ≥32 字符的随机串
#   CORS_ALLOWED_ORIGINS  前端正式域名，如 https://craftsman.example.com
#   SPRING_PROFILES_ACTIVE  保持 prod
```

注意 `.env` 中的 `DB_URL` 与 `.env.example` 一致，指向容器名 `mysql:3306`，**不是** `127.0.0.1`。

### 4. 启动 MySQL + 后端容器

```bash
cd /opt/craftsman
docker compose up -d --build
docker compose ps          # 确认 mysql、backend 都 up
docker compose logs -f backend
```

后端会以 `prod` profile 启动，启动时 `ProductionSecurityValidator` 会校验 `JWT_SECRET` 和 `DB_PASSWORD`，不达标会拒绝启动。

### 5. 构建并部署前端

在本地或服务器上构建：

```bash
npm install
npm run build        # 产物在 dist/
```

把 `dist/` 上传到服务器 `/opt/craftsman/dist`（路径与下面 Nginx 配置一致）。

### 6. 配置 Nginx

参考仓库 `nginx/craftsman.conf`，把里面的 `craftsman.example.com` 和证书路径换成你的实际值，然后：

```bash
sudo cp nginx/craftsman.conf /etc/nginx/sites-available/craftsman.conf
sudo ln -s /etc/nginx/sites-available/craftsman.conf /etc/nginx/sites-enabled/
sudo nginx -t
sudo systemctl reload nginx
```

之后浏览器访问 `https://你的域名`，前端由 Nginx 直接返回，`/api/*` 反代到后端容器。

### 7. （可选）一键部署脚本

仓库 `scripts/deploy.sh` 把上述步骤串起来，在服务器 `/opt/craftsman` 下执行：

```bash
# 首次部署：自动生成 .env（填随机密钥）、构建前端、起容器、装 Nginx 配置
sudo NGINX_DOMAIN=你的域名 ./scripts/deploy.sh

# 之后更新代码：重起容器 + 重建前端
sudo ./scripts/deploy.sh --update
```

脚本会用随机串填好 `DB_PASSWORD`/`JWT_SECRET` 并把 `CORS_ALLOWED_ORIGINS` 设成你给的域名；Nginx 配置自动替换域名并软链启用。证书请单独跑 `sudo certbot --nginx -d 你的域名` 后再 reload。

## 常用运维命令

```bash
# 查看日志
docker compose logs -f backend
docker compose logs -f mysql

# 重启后端
docker compose restart backend

# 重建后端镜像（代码更新后）
docker compose up -d --build backend

# MySQL 备份
docker compose exec mysql mysqldump -uroot -p"$DB_PASSWORD" craftsman_db > backup_$(date +%F).sql

# 停止 / 启动全部
docker compose down
docker compose up -d
```

## 自动备份与证书续期

仓库 `scripts/` 提供两个脚本，配合服务器 root 的 crontab 实现无人值守：

```bash
# 编辑 root 的 crontab
sudo crontab -e
```

加入：

```cron
# 每天 03:17 备份 MySQL，保留最近 14 天
17 3 * * * /opt/craftsman/scripts/backup-mysql.sh >> /var/log/craftsman-backup.log 2>&1

# 每周一 03:33 续期 Let's Encrypt 证书并重载 Nginx
33 3 * * 1 /opt/craftsman/scripts/renew-ssl.sh >> /var/log/craftsman-renew.log 2>&1
```

- `backup-mysql.sh`：在 `/opt/craftsman` 下读取 `.env` 的 `DB_PASSWORD`，通过容器内 `mysqldump --single-transaction` 导出并 gzip，自动清理超过 `KEEP_DAYS`（默认 14）天的旧备份。可用环境变量覆盖：`APP_DIR`、`BACKUP_DIR`、`KEEP_DAYS`。
- `renew-ssl.sh`：调用 `certbot renew --quiet`（证书未到期则 no-op），随后 `systemctl reload nginx`（幂等，无害）。

脚本首次运行前确认已 `chmod +x`（仓库已带可执行位），并提前建好日志文件：

```bash
sudo touch /var/log/craftsman-backup.log /var/log/craftsman-renew.log
```

## 项目结构

```
backend/        Spring Boot 后端（含 Dockerfile）
components/     Vue 前端组件
services/       前端 API 调用层
db_schema.sql   数据库初始化脚本（首次启动容器自动导入）
nginx/          Nginx 站点配置示例
scripts/        自动备份 MySQL、续期 SSL 证书的脚本
docker-compose.yml   mysql + backend 编排
.env.example    环境变量模板
```