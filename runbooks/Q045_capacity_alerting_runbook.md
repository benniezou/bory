# Q045 / BORY-12-0094 容量预警与扩容 Runbook

- 工单: Q045 · BORY-12-0094 [P2] (deploy) ｜ 前提句: 磁盘/连接/内存逼近上限时无预警
- 证据来源: `deploy/audit/phase10/out/DOC-10.9.md` §10.9.19（PARTIAL：无阈值、无扩容 runbook）、`out/10.4/08_host_cron.tsv`
- 状态: **文档侧已落地；告警通道接入与 cron 修复属运行栈/外部资源，移交运维执行**（见 §5 交接清单）

## 0. 复测结论（2026-12-13，全部只读）

| 前提要素 | 复测结果 |
|---|---|
| 预警机制是否存在 | `deploy/scripts/health-alert.sh` 已存在（DEP-P1-002 产物，含 backup/disk/probe/slowlog/replication 五检查 + 状态机去重），host crontab 已装管理块（`crontab -l` 4 行标记块） |
| 预警是否实际生效 | **否**。`deploy/logs/health-cron.log` 350/350 条均为 `bash: ./scripts/health-alert.sh: Operation not permitted`——macOS TCC 拒绝 `/usr/sbin/cron` 读取 Desktop 下脚本（`deploy/runbooks/alerting.md` §3 已定位根因，修复需 GUI 授予完全磁盘访问权限，属人工授权动作） |
| 磁盘阈值 | 仅覆盖容器内 `df /var/lib/mysql`（实测 4%，分母是 Docker VM 虚拟盘）；**宿主 Data 卷（实测 73%，审计时 71%，恶化中）无任何检查**——Docker VM 盘是 Data 卷上的稀疏文件，容器内视角看不到宿主耗尽 |
| 连接阈值 | **完全缺失**。health-alert.sh 无 connections 检查；实测 `mysql` 容器 max_connections=200（当前连接 1、历史峰值 8）、`bory-mysql` max_connections=151 |
| 内存阈值 | **完全缺失**。health-alert.sh 无 memory 检查；宿主 48GiB（当前充裕），但 Docker VM 上限 7.749GiB 且全容器零限额（同 Q044），`mysql` 单容器已占 3.221GiB（41.6%），VM 内 OOM 无预警 |
| 仓内可修对象 | `git ls-files deploy` → 0 命中；`.gitignore:28 deploy/`。health-alert.sh/crontab 均在版本控制外（Q033/Q044 同根因） |

结论：前提句成立且比建单时更具体——不是"没有预警脚本"，而是 **(a) 脚本缺 memory/connections/宿主磁盘三项检查，(b) 已装的 cron 通道被 TCC 打死，(c) 告警目标 deploy 树不在版本控制内**。

## 1. 阈值设定（health-alert 接入基准）

配置落点：`deploy/secrets/alert.env`（600，gitignored）。变量草案与默认值见本仓 `runbooks/health-alert-thresholds.env.example`；数值依据如下。

### 1.1 磁盘
| 变量 | 值 | 依据 |
|---|---|---|
| `ALERT_DISK_WARN` / `ALERT_DISK_CRIT` | 80 / 90（沿用现值） | 容器卷视图阈值不变 |
| `ALERT_HOST_DISK_WARN` / `_CRIT` | **75 / 85（新增，宿主 Data 卷）** | 实测已 73%，逼近既有告警线，故 warn 压到 75 使本次整改即可验证触发链路 |
| `ALERT_HOST_DISK_FREE_CRIT_G` | 20（新增，剩余空间绝对兜底） | Data 卷 460Gi，剩余 <20Gi 时 Docker VM 与备份产物（单份约 53MB、保留多份）无法周转 |

### 1.2 内存
| 变量 | 值 | 依据 |
|---|---|---|
| `ALERT_MEM_VM_WARN` / `_CRIT` | 80 / 90（Docker VM 已用 %） | VM 总 7.749GiB；现状 mysql+bory-mysql+bory-backend 合计约 72%，warn 阈值应低于当前合计以保留响应窗口 |
| `ALERT_MEM_HOST_FREE_WARN` | 15（宿主空闲 %，含 swap 压力） | 宿主 48GiB；`memory_pressure -Q` 可脚本化取数 |
| `ALERT_OOM_WINDOW` | 开（检查 `docker inspect` OOMKilled 自上次探测后翻真即 crit） | 单容器限额未设时，OOMKill 是 VM 挤兑的既成事实信号，必须捕获 |

### 1.3 连接
| 变量 | 值 | 依据 |
|---|---|---|
| `ALERT_CONN_WARN_PCT` / `_CRIT_PCT` | 70 / 85（`Threads_connected / @@max_connections`） | mysql=200 → warn@140 / crit@170；151 → 105/128。当前利用率 <5%，阈值留量充足 |
| `ALERT_CONN_HEADROOM_MIN` | 20（crit 绝对兜底：剩余许可连接数） | 防 max_connections 被调小后百分比失真 |
| 采集口径 | `mysqladmin status` 的 `Threads` 或 `Threads_connected` 状态变量，每轮记录增量供扩容评审 | 与 Q044 限额整改联动：限额落地后连接风暴是首要次生风险 |

## 2. health-alert.sh 增量参考实现（运维落地用）

现脚本 `CHECKS` 白名单为 `backup|disk|probe|slowlog|replication`，需新增 `memconn`（或与现有 disk 检查合并扩为 `capacity`）一个检查函数。参考骨架（对生产全只读）：

```bash
check_capacity() {
  local pw row use free hv hu pct_free mem_ok=1 conn_ok=1 msg=""
  # a. 宿主 Data 卷（macOS 宿主直跑，不在容器内）
  hv="$(df -P /System/Volumes/Data | awk 'NR==2 {gsub("%","",$5); print $5}')"
  [ "${hv:-0}" -ge "${ALERT_HOST_DISK_CRIT:-85}" ] && { printf 'crit\t宿主 Data 盘 %s%%' "$hv"; return; }
  # b. Docker VM 内存（docker stats --no-stream 汇总 used/limit）
  # c. MySQL 连接利用率（docker exec + mysqladmin status，同 check_probe 取密方式）
  # 任一子项达 crit 即 crit；仅 warn 取最高级别；msg 拼接子项
}
```

落地顺序（每步都属仓外/运行栈写操作，**须用户授权后由运维执行**）：
1. 系统设置 → 隐私与安全性 → 完全磁盘访问权限：添加 `/usr/sbin/cron`（GUI 一次性人工动作，`deploy/runbooks/alerting.md` §3）。
2. `./scripts/install-cron.sh selftest` 复测 cron 通道（`logs/cron-selftest.log` 无 `Operation not permitted`）。
3. 将 §1 阈值并入 `secrets/alert.env`；按 §2 为 `deploy/scripts/health-alert.sh` 增加宿主磁盘/VM 内存/连接三项检查（部署树不在 git，改动以 PR-of-file 方式留档到 deploy/audit 或直接评审后替换）。
4. `crontab` 标记块内将 capacity 检查并入 `*/5` 行（`health-alert.sh probe replication capacity`）。
5. 演练验收（复用 alerting.md §4 模式）：临时把 `ALERT_HOST_DISK_WARN=1` 跑一轮应出 warn，复位后应出恢复通知；`mysql` 容器内 `SET GLOBAL max_connections=2` 制造连接压力属写操作，改用 `ALERT_CONN_WARN_PCT=0` 注入替代。
6. 外部通道（webhook/钉钉）凭证填入 `secrets/alert.env` 并发一条测试消息确认可达。

## 3. 扩容 Runbook（逼近上限时的处置剧本）

### 3.1 触发矩阵
| 信号 | 级别 | 首发动作（分钟级） | 扩容动作（小时级） |
|---|---|---|---|
| 宿主 Data 盘 warn(75%) | warn | 清理：`docker system prune`、过期备份/日志轮转、大文件审计（`du -d2` 白名单内） | Data 卷无法在线扩（物理盘）；以清理+外移冷数据为主，评估外接卷 |
| 宿主 Data 盘 crit(85%) 或剩余<20Gi | crit | 立即清理 + 暂停备份本地保留、开启异地备份滚动删除（offsite-backup.md 口径） | 迁移 Docker data-root / 换大盘；当天复盘水位 |
| 容器卷磁盘 ≥80%（现状阈值） | warn/crit | `OPTIMIZE TABLE` 碎片整理（需维护窗口授权）；确认 binlog `expire_logs_days` 生效 | 表分区/归档：12 年采购数据无归档属已知项（P10-DB-004），按 data-retention-policy.md 落地冷表迁移 |
| Docker VM 内存 warn(80%) | warn | 归因 `docker stats`；先清游离容器（Q044 §3：`mysql`/`nginx`/`bory-redis` 双实例是最大可回收项） | 落实 Q044 compose 限额（backend 3g/mysql 2g/redis 512m）→ Docker Desktop 内存上限上调（当前 VM 7.7GiB/宿主 48GiB，余量充足，上调成本≈0，重启 Docker 即可，**需停机窗口授权**） |
| VM 内存 crit(90%) 或任一容器 OOMKilled | crit | 立即 `docker stats` 归因；backend JVM `-Xmx` 与容器限额核对 | 同上 + 评估 MySQL buffer pool 与 VM 内存比例（innodb_buffer_pool_size ≤ 容器限额 70%） |
| 连接 warn(70%) | warn | `SHOW PROCESSLIST` 归因；检查 HikariCP 池总量 vs max_connections（池总和应 ≤80%） | 上调 `max_connections`（mysql 容器现 200；`SET GLOBAL` 动态可回退 + 同步写 `conf.d` 持久化） |
| 连接 crit(85%) 或剩余许可 <20 | crit | kill 空闲睡眠连接（`COMMAND Sleep > 600s`，逐条确认后执行）；后端限流 | 引入连接池代理（ProxySQL/前端池化）评估；应用侧检查连接泄漏（actuator/线程 dump） |

### 3.2 扩容操作骨架（均为写操作，执行前逐单授权）
1. **预检**：确认 Q044 限额已落地（否则扩容无边界意义）；备份一轮 `backup.sh` 并校验 sha256。
2. **变更**：按 §3.1 对应行执行；Docker Desktop VM 内存调整走 GUI/`settings.json`，MySQL 参数走 `SET GLOBAL`（动态项）+ `conf.d/99-tuning.cnf`（持久化，随下次重启生效）。
3. **验证**：复跑 `health-alert.sh` 全量，确认对应检查从 warn/crit 回 ok 且恢复通知送达；`docker stats` 记录新水位。
4. **回写**：更新阈值基线（本文件 §1 表格 + `alert.env` 注释），并在 `deploy/audit/phase10/out/10.9/` 追加复测快照。
5. **回滚**：动态参数保留变更前值于本文件变更日志表（新增行时填写）；VM 内存/磁盘类回滚=还原配置文件 + 重启。

## 4. 验收口径（本单）

- 文档侧（本 commit）：阈值表（§1）+ 参考实现（§2）+ 扩容剧本（§3）入库可评审。
- 运维侧（接入完成判定）：selftest 通过 + 一次注入演练产生 warn→恢复闭环 + 三项新检查进入 `*/5` 调度。以前提句判定："逼近上限时有预警"= 对应维度检查存在、cron 通道存活、至少一条告警实测送达。

## 5. 移交运维项清单

| # | 事项 | 性质 | 依赖 |
|---|---|---|---|
| 1 | 授予 `/usr/sbin/cron` 完全磁盘访问权限（GUI） | 一次性人工授权 | 系统设置 |
| 2 | health-alert.sh 增补 宿主磁盘/VM 内存/连接 三检查（§2 骨架） | 仓外 deploy 树写操作 | 本文件评审通过 |
| 3 | `secrets/alert.env` 并入 §1 阈值 + 填 webhook 真实地址 | 外部通道凭证 | 通道申请（钉钉/Slack） |
| 4 | cron 标记块调度更新（capacity 并入 `*/5` 行） | 运行栈写操作 | #1 #2 |
| 5 | 注入演练 + 恢复闭环验收（§2-5、§4） | 运行栈只读+临时降阈 | #4 |
| 6 | 与 Q044 合并执行：compose 限额落地先于内存扩容动作，避免无界挤兑 | 部署树变更 | Q044 整改 |
| 7 | `slow_query_log=OFF` 持续 warn 噪声处置（启用或移出调度） | 团队决策 | alerting.md §5 既有待确认项 |
