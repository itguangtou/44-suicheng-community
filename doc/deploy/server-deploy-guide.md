# 绥城生活智慧社区平台 · 服务器连接与项目更新指南

> **安全提示**：本文档包含线上服务器、数据库及项目部署信息，**请勿将本文档提交或推送到公开的 Git 仓库**（建议仅保存在本地或私有团队文档中，或将其加入 `.gitignore`）。

---

## 一、服务器基本信息与连接方式

| 项目 | 配置值 |
| --- | --- |
| 服务器公网 IP | `203.160.55.114` |
| 主机名 | `ser819120186870` |
| 操作系统 | Ubuntu 24.04.1 LTS (x86_64) |
| SSH 端口 | `22` |
| SSH 用户名 | `root` |
| SSH 密码 | `akkfQXLA5047` |
| 宝塔面板端口 | `8888` |
| 放行端口（UFW） | `20`、`21`、`22`、`80`、`443`、`888`、`3306`、`8888`、`39000:40000` |

### 1. SSH 连接方式

- **方式 A：密码连接（新电脑直接登录）**
  ```bash
  ssh root@203.160.55.114
  # 按提示输入密码：akkfQXLA5047
  ```

- **方式 B：配置公钥免密 + 连接复用（推荐，避免频繁新建连接触发限流）**
  ```bash
  # 1. 上传本机公钥到服务器
  ssh-copy-id -i ~/.ssh/id_ed25519.pub root@203.160.55.114

  # 2. 在本机 ~/.ssh/config 追加以下配置后，直接执行 ssh 203.160.55.114
  ```
  ```sshconfig
  Host 203.160.55.114
    HostName 203.160.55.114
    User root
    IdentityFile ~/.ssh/id_ed25519
    IdentitiesOnly yes
    StrictHostKeyChecking accept-new
    ControlMaster auto
    ControlPath ~/.ssh/cm-%r@%h:%p
    ControlPersist 10m
    ServerAliveInterval 30
    ServerAliveCountMax 6
    ConnectTimeout 10
  ```

### 2. 连接注意事项（防拦截 / 防代理阻断）
1. **本地代理软件**：如果本机开启了代理软件的 **TUN 模式**，代理节点通常会拦截 `22` 端口出站，导致 SSH 在握手机制阶段断开（`kex_exchange_identification: Connection closed by remote host`）。请将 `203.160.55.114/32` 设为 **`DIRECT`（直连）** 前置规则，或临时关闭 TUN。
2. **服务器防爆破机制（Fail2Ban + sshd 限流）**：
   - 配置文件：`/etc/fail2ban/jail.local`（联动 UFW）。
   - 策略：`10` 分钟（`600s`）内连续认证失败 `5` 次封禁 `1` 小时（`3600s`）；`sshd` 配置 `/etc/ssh/sshd_config.d/00-ssh-ratelimit.conf` 限制单源并发未认证连接 `PerSourceMaxStartups 5`。
   - **密码输错切勿连续盲试**；若不小心被封，可在宝塔终端执行 `fail2ban-client set sshd unbanip <你的公网IP>` 解封。

---

## 二、域名与 Nginx 反向代理结构

Nginx 主程序位于 `/www/server/nginx/sbin/nginx`（宝塔托管），两个业务域名均已解析到 `203.160.55.114` 并配置 HTTPS 证书。

| 用途 | 域名 | 站点根目录 | Nginx 主配置 |
| --- | --- | --- | --- |
| PC 管理后台 | `https://admin.it-guangtou.xyz` | `/www/wwwroot/suicheng-community/suicheng-community-admin` | `/www/server/panel/vhost/nginx/admin.it-guangtou.xyz.conf` |
| 小程序后端接口 | `https://it-guangtou.xyz` | `/www/wwwroot/suicheng-community/suicheng-community-miniprogram` | `/www/server/panel/vhost/nginx/it-guangtou.xyz.conf` |

### 关键附加配置（请勿删除）
1. **Admin SPA 历史路由回退**：`/www/server/panel/vhost/rewrite/admin.it-guangtou.xyz.conf`
   ```nginx
   location / {
       try_files $uri $uri/ /index.html;
   }
   ```
2. **API 反向代理（两个站点均已配置）**：
   - `/www/server/panel/vhost/nginx/extension/admin.it-guangtou.xyz/api_proxy.conf`
   - `/www/server/panel/vhost/nginx/extension/it-guangtou.xyz/api_proxy.conf`
   ```nginx
   client_max_body_size 30m;

   location ^~ /api/ {
       proxy_pass http://127.0.0.1:8080;
       proxy_http_version 1.1;
       proxy_set_header Host $host;
       proxy_set_header X-Real-IP $remote_addr;
       proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
       proxy_set_header X-Forwarded-Proto $scheme;
       proxy_set_header Connection "";
       proxy_connect_timeout 10s;
       proxy_read_timeout 60s;
       proxy_send_timeout 60s;
   }
   ```
   > `^~` 前缀优先于宝塔默认的 `.jpg/.png/.js/.css` 后缀正则，确保 `/api/uploads/*.jpg` 等上传文件访问正常转发到后端 `8080`。

---

## 三、服务器项目目录与后端运行信息

### 1. 目录结构
```text
/www/wwwroot/suicheng-community/              (属主 www:www)
├── suicheng-community-server/
│   └── suicheng-community-server-0.0.1-SNAPSHOT.jar   # 后端 Spring Boot 可执行包
├── suicheng-community-admin/                 # Admin 前端静态产物 (dist 内容)
│   ├── index.html
│   ├── assets/
│   ├── favicon.svg
│   ├── icons.svg
│   ├── .user.ini                             # 宝塔防跨站文件（更新时保留）
│   └── .well-known/                          # SSL 证书续签校验目录（更新时保留）
├── suicheng-community-miniprogram/           # 小程序站占位目录
└── uploads/                                  # 本地上传文件目录（对应后端 ../uploads）
```

### 2. 后端服务（Systemd）
- **服务单元文件**：`/etc/systemd/system/suicheng-community-server.service`
- **Java 环境**：`/www/server/java/jdk-17.0.21.1/bin/java`（JDK 17）
- **运行用户 / 工作目录**：`www:www` / `/www/wwwroot/suicheng-community/suicheng-community-server`
- **启动参数**：`--spring.profiles.active=prod`（监听 `8080` 端口，接口前缀 `/api`）
- **日志文件**：`/www/wwwlogs/suicheng-community-server.log`

---

## 四、数据库信息（MySQL 8.0.46）

| 项目 | 配置值 |
| --- | --- |
| 连接地址 | `203.160.55.114:3306`（服务器本机 `127.0.0.1:3306`） |
| 数据库名 | `suicheng_community` |
| 字符集 | `utf8mb4` / `utf8mb4_unicode_ci` |
| 应用/远端账号 | `suicheng_community`（主机授权 `%`） |
| 密码 | `12345678` |
| 配置文件 / 数据目录 | `/etc/my.cnf` / `/www/server/data` |
| 二进制工具路径 | `/www/server/mysql/bin/mysql`、`/www/server/mysql/bin/mysqldump` |

- **已存在基础表**：`tb_house`、`tb_house_member`、`tb_sys_role`、`tb_sys_user`、`tb_user`。
- **增量 SQL 脚本位置**：本地仓库 `doc/sql/` 目录（如 `01_people_system.sql` ~ `12_care_phone_collation.sql`），上线新功能前请先备份线上库，再按编号顺序执行对应增量 SQL。

---

## 五、项目更新与发布流程

### 1. 更新后端（`suicheng-community-server`）
在本地仓库根目录执行：
```bash
# 1. 本地打包（跳过单测）
cd suicheng-community-server
./mvnw clean package -DskipTests

# 2. 备份服务器旧包并上传新包
ssh root@203.160.55.114 "cp /www/wwwroot/suicheng-community/suicheng-community-server/suicheng-community-server-0.0.1-SNAPSHOT.jar /www/wwwroot/suicheng-community/suicheng-community-server/suicheng-community-server-0.0.1-SNAPSHOT.jar.bak"
scp target/suicheng-community-server-0.0.1-SNAPSHOT.jar root@203.160.55.114:/www/wwwroot/suicheng-community/suicheng-community-server/

# 3. 修正属主并重启服务
ssh root@203.160.55.114 "chown www:www /www/wwwroot/suicheng-community/suicheng-community-server/suicheng-community-server-0.0.1-SNAPSHOT.jar && systemctl restart suicheng-community-server"

# 4. 查看启动日志与状态（确认 Tomcat started on port 8080）
ssh root@203.160.55.114 "systemctl status suicheng-community-server --no-pager && tail -n 30 /www/wwwlogs/suicheng-community-server.log"
```

### 2. 更新 Admin 管理端（`suicheng-community-admin`）
在本地仓库根目录执行：
```bash
# 1. 本地构建静态产物
cd suicheng-community-admin
pnpm build

# 2. 同步 dist/ 到服务器（保留宝塔 .user.ini / .htaccess / .well-known）
rsync -avz --delete \
  --exclude='.user.ini' \
  --exclude='.htaccess' \
  --exclude='.well-known' \
  dist/ root@203.160.55.114:/www/wwwroot/suicheng-community/suicheng-community-admin/

# 3. 修正静态文件属主
ssh root@203.160.55.114 "chown -R www:www /www/wwwroot/suicheng-community/suicheng-community-admin/assets /www/wwwroot/suicheng-community/suicheng-community-admin/index.html /www/wwwroot/suicheng-community/suicheng-community-admin/favicon.svg /www/wwwroot/suicheng-community/suicheng-community-admin/icons.svg"
```
> 若本地执行 `rsync` 报错无法删除服务器 `.user.ini`（含不可变属性 `chattr +i`），可忽略或使用 `scp -r dist/* root@203.160.55.114:/www/wwwroot/suicheng-community/suicheng-community-admin/` 覆盖后再清理旧 `assets/` 文件。

### 3. 更新小程序端（`suicheng-community-miniprogram`）
1. 确认 `suicheng-community-miniprogram/miniprogram/config/env.ts` 中线上环境配置：
   - `DEV.baseUrl = 'http://localhost:8080/api'`
   - `PROD.baseUrl = 'https://it-guangtou.xyz/api'`
   - `CURRENT_ENV = 'PROD'`
2. 在本地校验 TypeScript 类型：
   ```bash
   cd suicheng-community-miniprogram
   npm run typecheck
   ```
3. 使用 **微信开发者工具** 打开 `suicheng-community-miniprogram/`，确认构建 npm 后点击 **上传**，并在微信公众平台提交体验版 / 审核发布（需确保微信后台 `request` / `uploadFile` 合法域名已配置 `https://it-guangtou.xyz`）。

### 4. 更新数据库（执行增量 SQL 前先备份）
```bash
# 1. 服务器端备份线上数据库
ssh root@203.160.55.114 "/www/server/mysql/bin/mysqldump -h 127.0.0.1 -u suicheng_community -p12345678 --single-transaction suicheng_community > /root/backup_suicheng_\$(date +%Y%m%d_%H%M%S).sql"

# 2. 导入指定的增量 SQL（以 doc/sql/02_community_and_house_upgrade.sql 为例）
scp doc/sql/02_community_and_house_upgrade.sql root@203.160.55.114:/tmp/
ssh root@203.160.55.114 "/www/server/mysql/bin/mysql -h 127.0.0.1 -u suicheng_community -p12345678 --default-character-set=utf8mb4 suicheng_community < /tmp/02_community_and_house_upgrade.sql"
```

---

## 六、常用排查与验收命令

```bash
# 1. 检查所有核心服务状态
ssh root@203.160.55.114 "for s in nginx mysqld suicheng-community-server fail2ban ssh; do echo \"\$s: \$(systemctl is-active \$s)\"; done"

# 2. 检查端口监听（80 / 443 / 8080 / 3306 / 8888 / 22）
ssh root@203.160.55.114 "ss -tnlp | grep -E ':(22|80|443|3306|8080|8888)\b'"

# 3. 实时查看后端日志
ssh root@203.160.55.114 "tail -f /www/wwwlogs/suicheng-community-server.log"

# 4. 校验并重载 Nginx
ssh root@203.160.55.114 "/www/server/nginx/sbin/nginx -t && /etc/init.d/nginx reload"

# 5. 外网端到端验收（应返回 HTTP 200 与后端 JSON）
curl -I https://admin.it-guangtou.xyz/login
curl -sS https://admin.it-guangtou.xyz/api/auth/me
curl -sS https://it-guangtou.xyz/api/auth/me
```
