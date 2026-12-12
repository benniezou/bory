# Q043 / BORY-12-0092 binlog 异地备份与归档 Runbook

- 工单: Q043 · BORY-12-0092 [P2] (database) ｜ 前提句: binlog 随库同盘、30 天过期，主机损坏即丢失 PITR 能力
- 证据来源: `deploy/audit/phase10/out/10.4/03_binlog_config.tsv`、`04_binary_logs.tsv`、`04_binary_logs_total.tsv`、`05_mysql_volume.tsv`、`06_mysql_mounts.tsv`、`09_offsite_surface.tsv`、`11_backup_freshness.tsv`（均在版本控制外的主仓 deploy 树）
- 状态: **文档侧已落地（本 runbook + 只读审计脚本 + 幂等归档草案）；异地目标、crontab 注册、FLUSH 轮转属仓外运行栈/外部资源，阻塞待确认**，清单见 `advisories/Q043.md`
- 交付物: `scripts/ops/audit-binlog-posture.sh`（只读核验）、`runbooks/Q043_binlog_archive_draft.sh`（归档+外送草案，建议运维复制到 `deploy/scripts/binlog-archive.sh` 落地）

## 0. 复测结论（2026-12-13 04:39–04:42，全部只读：`SHOW VARIABLES/BINARY LOGS` / `docker inspect` / `df` / `stat` / `crontab -l` / 单文件 cat+gzip 采样）

| 前提要素 | 实况（mysql 容器 = aerps 主库，MySQL 9.7.1） | 判定 |
|---|---|---|
| **binlog 随库同盘** | `log_bin_basename=/var/lib/mysql/binlog`，与 `datadir=/var/lib/mysql/` 同目录、同一匿名卷 `8085e662…`（`docker inspect mysql` 唯一 rw mount）。bory-mysql 容器同构（卷 `bory-mysql-data`） | **成立** |
| **30 天过期** | `binlog_expire_logs_seconds=2592000`（=30d）且 `binlog_expire_logs_auto_purge=ON`——超期文件由 mysqld 自动物理删除，无第二副本 | **成立** |
| **主机损坏即丢失 PITR 能力** | 异地面仅覆盖 dump：`backup-offsite.sh` 只上传 `.sql.gz`，无任何 binlog 复制/归档环节；`09_offsite_surface.tsv` 记 offsite 文件 0，本轮复核 `secrets/offsite.env` 仍缺失（仅 `offsite.key` 600 在位）；`binlog-archive` 类目录不存在。dump 与 binlog 的**唯一副本同在宿主 Data 卷**——主机全损即"最新可恢复点 = 最近一次已异地的 dump 或什么都没有" | **成立** |

复测增量（相对建单快照，均恶化或需修正）:

1. **容量口径修正**：审计时 `04_binary_logs.tsv` 明细为 12 个文件合计 5,570,139,660B（5,312MB），但 `04_binary_logs_total.tsv` 计数列写 17——计数与明细矛盾、字节和一致，以明细为准。本轮实测 13 个文件 / **7,463MB**（binlog.000031..000043），25h 内序号 +2、`max_binlog_size=1G` → **写入增速 ≈ 1.9GB/天 raw**。
2. **备份未自动化**：`crontab -l` 仅有 health-alert 两行，**无 `backup.sh`/`backup-offsite.sh` 调度**；最新带锚点备份仍是 `aerps-20261211-234715.sql.gz`（锚点 `binlog.000040@440418480`，复测时仍在位可重放，但已 29h 未更新且持续逼近 purge 线）。
3. **bory-mysql 无任何 PITR 锚点**：`backups/` 下 bory 库 dump 仅 1 份且无 `.binlog-position` 旁路（backup.sh 的 `--source-data=2` 抽取只对 aerps 跑过）。
4. dur/安全面达标项（不计入风险，归档设计沿用）：`ROW + GTID + sync_binlog=1 + innodb_flush_log_at_trx_commit=1 + binlog_checksum=CRC32`——binlog 本身完整可校验，缺的只是**第二副本**。

结论：**前提句三条全部成立，本单不反转**；真实缺口比建单时更宽——不只是"binlog 没异地"，而是"dump 异地通道本身也未配置、备份调度未落地"，PITR 链在主机全损场景下当前恢复点 = 不定龄的本地 dump。

## 1. 纳入异地备份与归档的方案（三层链，RPO 目标 ≤ 1h）

```
L1 全量 dump      backup.sh（已有）→ 注册 cron 每日，产出 .sql.gz + .sha256 + .binlog-position
L2 binlog 增量归档 binlog-archive.sh（本单草案）→ 每轮: SHOW BINARY LOGS 增量 cat → gzip → 双 sha256 → manifest.tsv
L3 异地外送       backup-offsite.sh 同款通道（age/openssl 加密 + rclone/rsync），密文与 manifest 同传
```

- **锚点对齐**：归档以整文件为单位（manifest 记 `文件名/OK/raw大小/raw sha256/gz大小/gz sha256/时间`），恢复时按 dump 锚点 `START_FILE@POS` 起放 `mysqlbinlog`，与 `pitr-drill.sh` 现行重放口径完全一致；草案含**缺口检测**（manifest 末位与现存最小序号不连续即告警）与**锚点在位检测**（备份锚点文件被 purge 则要求重做基线）。
- **归档节奏**：L2 每小时 cron 一次即可把异地 RPO 从"≤24h（依赖 dump）"压到"≤1h"；`FLUSH BINARY LOGS`（写操作，默认关闭，`DO_FLUSH=1` 显式开启）用于切断对"正在写入的尾部文件"的依赖——尾部文件 sha256 不稳定，草案对失配文件是"下轮重试"而非报错。
- **保留与回收**：本地归档保留 `ARCHIVE_RETAIN_DAYS=35`（覆盖 30d 过期窗口 + 余量），且**仅在发现已生成外送密文后**才清理旧 `.gz`——绝不先删后传。
- 全部落地步骤（复制脚本、装 cron、配 `offsite.env`、首跑全量回填）均为仓外写操作，**须用户授权后由运维执行**，见 §4 移交清单。

## 2. 压缩 / 过期 / 容量评估（实测数字，不做无依据拍板）

| 维度 | 实测/依据 | 结论 |
|---|---|---|
| **压缩** | MySQL 9.7 Community 无 binlog 文件原生压缩；归档层 gzip -6 实测：`binlog.000036` 5,370,516B → 851,163B，**ratio 15.8%**（ROW+CRC32 日志冗余高，可压性好） | 30 天窗口稳态 raw ≈ 7–8GB → gz ≈ 1.2GB；日增外送 ≈ 300MB，异地存储与带宽成本可忽略。**不建议**为省空间开 `binlog_row_value_options=PARTIAL_JSON`——影响面是 JSON 大列的写入量，aerps 是否受益需按 10.6 慢日志/表画像另评，且属 mysqld 配置变更（须授权） |
| **过期** | 30d 过期 vs 本地 dump 保留 7d：第 8–30 天的 binlog 对"PITR 回到某次备份"已无配对价值；但在归档落地前，30d 是**唯一的本地时间旅行窗口** | **先归档、后收紧**：L2/L3 稳定运行一个备份周期并复演 PITR 后，再评估 `binlog_expire_logs_seconds` 降到 14d（1,209,600s）。盘有 410G 空闲，紧迫性低，维持 30d 不动 |
| **容量** | 卷内 `df /var/lib/mysql` 453G/21G/410G（5%）；宿主 Data 卷水位归 Q045 阈值体系（warn 75/crit 85）。binlog 日增 ≈ 1.9GB raw | binlog 不构成容量风险；真正风险是**增速**——若业务写入放大 5 倍，30d 窗口将到 ~28GB raw，届时按 §1 归档外移即可，无需改盘 |

## 3. 验证与验收

```bash
# 3.1 常态化只读核验（本仓交付，FAIL=3 均为 §4 阻塞项时即为"文档侧已修"状态）
DEPLOY_DIR=/Users/bennie.zou/Desktop/bory/deploy bash scripts/ops/audit-binlog-posture.sh

# 3.2 归档草案演练（单文件、不外送、写 /tmp，不触碰 deploy/backups）
DEPLOY_DIR=/tmp/Q043_drill ARCHIVE_DIR=/tmp/Q043_drill/binlog-archive \
  UPLOAD=0 ONLY='binlog\.000036$' bash runbooks/Q043_binlog_archive_draft.sh
# 2026-12-13 实测输出（原文摘要）:
#   [2026-12-13 04:42:10] 现存 1 个文件，目录 /var/lib/mysql
#   [2026-12-13 04:42:11] 归档 binlog.000036：5244KB → 831KB
#   [2026-12-13 04:42:11] 本轮结束 FAIL=0
# manifest.tsv: binlog.000036 OK 5370516 dddc49ca…f2c642 851163 74e2c9f9…13db <ts>
# 幂等复跑第二轮输出 "现存 1 个文件 … FAIL=0"，无重复归档动作（sha 复核跳过生效）
```

**运维落地后的验收标准**（写入工单回填）：
1. `audit-binlog-posture.sh` FAIL=0（备份/归档 cron 在位、offsite.env 在位、归档目录非空）；
2. 异地端可解出 ≥1 组 `dump + manifest + binlog 归档`，按 `deploy/scripts/pitr-drill.sh` 流程（重放源改为解出的 binlog 文件）完成一次 PITR 复演，行数/完整性比对通过；
3. 故意等待一轮 purge 后复跑，确认缺口检测不产生误报。

## 4. 阻塞待确认（移交运维；同族归属项注明，勿在本单重复决策）

1. **异地目标资源**（外部依赖，本单根阻塞）：NAS/rsync 主机或 rclone 对象存储桶 + 凭据，落 `deploy/secrets/offsite.env`（600）。`offsite.key` 已在位，openssl 通道即插即用；age 需装 `brew install age`。
2. **crontab 注册**（仓外写操作）：`backup.sh` 每日 + `binlog-archive.sh` 每小时 + 失败走 health-alert（DEP-P1-002 体系，Q045 已记 TCC 通道问题——cron 落 deploy 树同样受"完全磁盘访问"限制，随 Q045 事项 1 一并授权解决）。
3. **归档草案上线首跑**：首轮回填会把现存 13 个文件（~1.2GB gz）全部归档，属批量读生产 + 写 deploy/backups，需维护窗口确认。
4. **FLUSH BINARY LOGS 周期化**（可选优化，写操作）：若希望尾部文件也能小时级外送，在备份 cron 后追加 `DO_FLUSH=1` 或 `mysql -e 'FLUSH BINARY LOGS;'`——须授权。
5. **bory-mysql（3307/第二环境）纳管**：该库连 dump 调度都无、无锚点旁路；是否纳入备份范围属业务决策（非审计基线库），建议与事项 2 一并定夺。
6. **PARTIAL_JSON 评估**：需 aerps JSON 大列写入画像支撑（10.6 产物），本单不改 mysqld 配置。
