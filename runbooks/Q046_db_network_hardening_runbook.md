# Q046 / BORY-12-0095 部署面(DB 端口/账号/口令/网关)核验与加固 Runbook

- 工单: Q046 · BORY-12-0095 [P2] (deploy) ｜ 前提句: DB 端口映射、账号权限、弱口令、网关暴露面未系统核验
- 证据来源: `deploy/audit/phase10/out/10.8/09_config_inventory.tsv`、`out/10.10/07_http_probe.tsv`（均在版本控制外的主仓 deploy 树）
- 状态: **文档侧已落地（本 runbook + 最小权限 SQL 草案 + 只读审计脚本）；运行栈整改（Redis bind/口令、root@%、bory_admin 降权、TLS）阻塞待确认**，清单见 `/Users/bennie.zou/Desktop/bory_fix_loop/advisories/Q046.md`

## 0. 复测结论（2026-12-13，全部只读：`docker ps` / `docker port` / `docker inspect` / `lsof` / 只读 SELECT / 本地 curl 探测）

| 前提要素 | 实况 | 判定 |
|---|---|---|
| **3306 对外映射** | `docker port mysql` → `127.0.0.1:3306->3306`；`docker port bory-mysql` → `127.0.0.1:3308->3306`。`lsof` 佐证：`com.docker ... TCP 127.0.0.1:3306/3308 (LISTEN)`，均仅回环 | **不成立**（phase10 快照所述 3306 对外映射已不存在或从未含宿主外网绑定；"限制 3306 对外映射"一项现状即达标） |
| **同族真实暴露** | `bory-redis`：`0.0.0.0:6379->6379`（`HostConfig.PortBindings` HostIp 为空串）；容器内 `requirepass` 为空、`protected-mode no`、`bind * -::*`；从宿主机 `printf 'PING' | nc 127.0.0.1 6379` 得 `+PONG`（免认证） | **成立且恶化**——未加固的 DB 面暴露实际在 6379（Redis），不在 3306 |
| **aerps 账号权限** | mysql 容器 5 业务账号（见 §2 表）：`bory_app`/`bory_readonly`/`bory_backup` 已是按 aerps schema 的最小授权；但 **`bory_admin`@`%` = *.* ALL PRIVILEGES + GRANT OPTION + 全套 dynamic privileges**（含 SUPER/FILE/SHUTDOWN/CREATE USER），`bory_migration`@`%` 持 aerps.* ALL（含 DROP/ALTER）且 host 为 `%`。bory-mysql 容器存在 **`root`@`%`** | **部分成立**——最小权限框架已就位（BORY-12 早期整改），残留三个超权限账号 |
| **弱口令存在性** | `deploy/.env` 与 `deploy/secrets/mysql_accounts.env` 各口令实测 len≥24、≥3 字符类、不在弱口令字典；文件权限 600；仓内 `application*.yml` 全部为 `${DB_PASSWORD}` 类环境变量占位符（无默认值 fail-fast，Q010 先例）。唯 **Redis 完全无口令**（等价于免认证访问）。MySQL 未装 `validate_password` 组件（`SHOW VARIABLES LIKE 'validate_password%'` 0 行） | **基本不成立**（口令本身不弱；薄弱点是 Redis 无口令 + 无口令策略组件兜底） |
| **HTTP 网关暴露面** | 双入口均 0.0.0.0：`bory-nginx` 90（compose 栈内）、`nginx` 88（栈外游离，Q044 已记）。探测：`/` 200=前端 SPA；`/actuator*` 直连路径为 SPA fallback HTML（非后端）；`/prod-api/actuator/health` → 401 JSON（认证拦截，Q010 整改生效）；`/prod-api/druid/*`、`/prod-api/swagger-ui/*`、`/prod-api/v3/api-docs` → 后端 404 JSON（管理面已关）。**无 TLS/443**（Q033 同项，仍未整改） | **部分成立**——应用管理面已收敛，剩余暴露 = 公网可达的 SPA + 业务 API 且明文 HTTP；游离 nginx:88 重复暴露面 |

结论：前提句作为"未系统核验"成立，本 runbook 即完成核验闭环；四条断言中 **3306 对外映射与口令强度两项已证伪**，但核验新暴露 **Redis 免认证对外暴露（P1 级）** 与 **root@% / bory_admin 超权限** 两个真实整改项，均落仓外运行栈 → 阻塞待确认。

## 1. 常态化核验命令（只读，可直接跑；脚本版见 `scripts/ops/audit-db-exposure.sh`）

```bash
# 端口暴露面（期望：DB/Redis 仅 127.0.0.1；0.0.0.0/空 HostIp 即告警）
docker ps --format '{{.Names}}\t{{.Ports}}'
docker inspect -f '{{.Name}} {{json .HostConfig.PortBindings}}' $(docker ps -q)
lsof -iTCP -sTCP:LISTEN -P -n | grep -E '3306|3308|6379|6380|:80|:88|:90'

# Redis 认证与 bind（期望 requirepass 非空、protected-mode yes）
docker exec bory-redis redis-cli config get requirepass protected-mode bind

# 账号/权限（期望：无 root@%、无 *.* ALL 业务账号；aerps 授权见 §2）
docker exec mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "SELECT user,host FROM mysql.user; SHOW GRANTS FOR CURRENT_USER()"'
docker exec mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "SELECT user,host,Select_priv,Super_priv,File_priv,Grant_priv FROM mysql.user WHERE user NOT LIKE \"mysql.%\""'
docker exec mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "SELECT user,host,db,Select_priv,Insert_priv,Update_priv,Delete_priv,Drop_priv FROM mysql.db WHERE db=\"aerps\""'

# 弱口令核验（只输出判定，不打印明文）：见审计脚本 password_strength() 段
# HTTP 探测（期望：actuator/druid/swagger/api-docs 均非 200 明文数据；401/404 JSON 为过）
for p in /actuator/health /prod-api/actuator/health /prod-api/druid/index.html /prod-api/swagger-ui/index.html /prod-api/v3/api-docs; do
  curl -s -o /dev/null -w "%{http_code} $p\n" "http://127.0.0.1:90$p"; done
```

## 2. aerps 账号权限清单（实测基线，2026-12-13）

| 账号 | host | 有效权限 | 评估 |
|---|---|---|---|
| bory_app | % | aerps.* SELECT/INSERT/UPDATE/DELETE | 达标（应用运行账号最小集） |
| bory_readonly | % | aerps.* SELECT, SHOW VIEW | 达标 |
| bory_backup | % | aerps.* SELECT,LOCK TABLES,SHOW VIEW,EVENT,TRIGGER + REPLICATION CLIENT | 达标 |
| bory_migration | % | aerps.* ALL（含 DROP/ALTER，无 GRANT） | 迁移窗口内合理；**窗口外应锁定**（§3-3） |
| bory_admin | % | *.* ALL + GRANT OPTION + 全套 dynamic | **超权限**，应降为 aerps.* ALL 或限定运维网段（§3-2） |
| root | localhost（mysql 容器） | 全局 | 达标 |
| root | %（**bory-mysql 容器**） | 全局 | **违规**，应删除或改 localhost（§3-1） |

## 3. 整改步骤（均为运行栈写操作，须逐项授权后执行；SQL 草案见 `runbooks/Q046_minpriv_grants_draft.sql`）

1. **Redis 收敛（最高优先级）**：`deploy/docker-compose.yml` 中 bory-redis 端口改 `127.0.0.1:6379:6379`；`redis-server --requirepass ${REDIS_PASSWORD}`（口令入 `deploy/secrets/`，backend 侧 `application-prod.yml` 已有 `REDIS_PASSWORD` 必填护栏，无需改代码）；compose `up -d bory-redis bory-backend` 滚动重建。
2. **bory_admin 降权**：按草案 `ALTER USER`/`REVOKE`，新建限定 host 的运维账号替代；执行前确认 `deploy/` 内以 bory_admin 连接的服务清单。
3. **root@% 删除（bory-mysql）与迁移账号锁定**：草案 §R3/§R4；迁移窗口外用 `ALTER USER ... ACCOUNT LOCK`。
4. **3306 项：无需整改**——实测已仅回环绑定；列入验收口径防止回归（审计脚本会断言 `127.0.0.1:3306/3308`）。
5. **网关**：游离 `nginx`(88) 处置并入 Q044 清单；TLS/443 并入 Q033 清单，本单不重复。
6. **兜底**：安装 `validate_password` 组件（草案 §R5，含参数建议），口令轮换周期写入 `deploy/runbooks/`。

## 4. 验收口径

- 复跑 `bash scripts/ops/audit-db-exposure.sh` 退出码 0（无 FAIL 项：DB/Redis 仅回环、Redis 有口令、无 root@%、无业务 *.* ALL、探测面无 200 管理端点）。
- §3 各项由运维在授权后回填执行记录至 advisories/Q046.md §处置日志。
