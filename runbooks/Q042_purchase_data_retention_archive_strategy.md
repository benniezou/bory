# Q042 / BORY-12-0091 采购数据保留与归档策略草案（部分落地 + 阻塞待确认）

- 工单: Q042 · BORY-12-0091 [P2] (database) ｜ 分支: fix/Q042（基线 6adbf2c）
- 结论: **部分可修 + 部分阻塞待确认**
  - 已落地（技术动作）: 对账慢查询覆盖索引脚本 `sql/migration/20261213_q042_purchase_reconcile_cover_index.sql`（幂等，交主会话评审执行）。
  - 阻塞待确认（业务/运维裁定）: 保留年限、归档窗口与目标、分区启用、物化对象清单（见 §4）。本文件为裁定素材，非执行承诺。

## 1. 前提句复测（2026-12-13，全部只读，mysql 容器 / aerps）

| 前提要素 | 实测证据 | 判定 |
|---|---|---|
| 采购数据自 2014 年累积 | `purchase_order` 160,838 行，`MIN(order_date)=2014-09-23`；`purchase_receipt` 235,817 行，`MIN(receipt_date)=2014-09-22`；`purchase_order_item` 229,557 行；`purchase_receipt_item` 365,253 行，`MIN(create_time)=2014-10-05`。与证据文件 `phase10/out/10.9/09_business_growth.tsv` 完全一致 | **成立** |
| 无归档 | `information_schema.TABLES` 无 `purchase_*_archive/_hist/_bak` 表（现有 `_history/_bak` 表均属资产/项目/密码域）；无归档/清理定时任务落库痕迹 | **成立** |
| 无分区 | `information_schema.PARTITIONS` 中 `aerps` 库带分区表数 = 0；四张采购表 `CREATE_OPTIONS` 为空、引擎 InnoDB | **成立** |
| 审计 SQL 已出现 1s 级全表扫描 | `phase10/out/10.9/12_slow_sql.tsv` Top1：`purchase_order_item` LEFT JOIN `purchase_receipt_item`/`purchase_receipt` 对账聚合，avg 1068.83ms、SUM_ROWS_EXAMINED 959,869（驱动侧全表扫 222,590 行 + 收货侧 31 万+ 次回表）；Top2 同族语句 963.92ms。EXPLAIN 复核（只读）：`Table scan on p` + `Index lookup on ri using idx_po_item_id`（非覆盖，需回聚集索引取 receipt_id/arrival_qty/qualified_qty）。同形语句即应用侧 `PurchaseReconcileMapper.selectMismatchSample/selectCohortBuckets`（bory-erp） | **成立** |

补充事实：行数虽跨 12 年但绝对量不大（四表合计约 99 万行、`purchase_receipt_item` 单表约 36.5 万行），慢的根因是**宽行全表聚合 + 非覆盖回表**，不是容量级失控——这决定了修复顺序应为 索引 → 归档 → （暂缓）分区。

## 2. 已落地：覆盖索引（可修部分）

- 脚本: `sql/migration/20261213_q042_purchase_reconcile_cover_index.sql`
- 动作: `purchase_receipt_item` 增 `idx_ri_poitem_cover (po_item_id, receipt_id, arrival_qty, qualified_qty)`，服务对账三查询与 `PurchaseStatsMapper.selectDeliveryOnTimeByPeriod` 派生表的收货侧联查（消除 57 列宽行回表）。
- 冗余说明: 既有 `idx_po_item_id(po_item_id)` 为新索引最左前缀，本期保留，一个发布周期后经 DDL 评审单独 DROP。
- 验收口径: 索引落地后重放 §1 第四行语句的 EXPLAIN，收货侧应为 `idx_ri_poitem_cover` 且无回表 Filter；`PurchaseReconcileServiceTest` 保持绿。

## 3. 归档策略草案（供裁定，未执行）

### 3.1 范围与冷数据界定（实测口径）
- 候选: `purchase_order`（主）+ `purchase_order_item`、`purchase_receipt`、`purchase_receipt_item` 四表整体成组迁移（外键引用实测为 0，`information_schema.KEY_COLUMN_USAGE` 无指向 purchase 域的引用，迁移无 FK 阻塞）。
- 冷数据判据建议: `po_status IN ('2','3')`（已完成/关闭）且 `audit_status='2'` 且 `order_date` 早于保留窗口的订单及其关联收货链。实测 2014–2022 已关闭订单约 102,182 单、该窗口内非终态订单 17,472 单（须留在在线库或先业务清理）。

### 3.2 保留窗口选项（需业务裁定，推荐 A）
| 方案 | 在线保留 | 归档量（订单） | 说明 |
|---|---|---|---|
| A（推荐） | 滚动 5 年（2022-01-01 起） | ≈10.2 万行级 | 与财务档案 5 年查询习惯对齐；四表在线量降 ~60% |
| B | 滚动 3 年 | ≈12.4 万 | 更激进，需确认无 3 年以上追溯需求 |
| C | 仅归档 2014–2019（CNERP 迁移批 create_by='CNERP'） | ≈7.5 万 | 迁移批对账已由 Q042/BORY-12-0081 对账链路兜底，风险最低但收益最小 |

### 3.3 落地机制（裁定通过后另行出脚本）
- 归档表: `purchase_order_archive` 等四表，`CREATE TABLE ... LIKE` 同构 + 追加 `archived_time`/`archive_batch` 列；**不加二级索引**（归档库读极少）。
- 迁移方式: 按月分批 `INSERT IGNORE ... SELECT` + 计数校验 + `DELETE`（同事务，批大小 ≤5,000，避开业务高峰）；只读校验和 = 迁移前行数。
- 访问路径: 归档数据经 dataproc 一次性导出/专用只读接口查询，不进应用常规列表页。
- 回退: 保留在线表备份集（maintenance-window 口径）至校验通过 +7 天。
- 节奏建议: 每季度首个凌晨批执行上季冷数据；先演练库全量回放一次。

## 4. 需裁定事项清单（阻塞项）

1. **保留窗口**: §3.2 A/B/C 择一并签字（涉及财务/审计追溯口径）。
2. **非终态历史单处置**: 2022 年前 17,472 张非终态订单是业务清理（关单）还是随档保留？
3. **分区评估结论确认**: 实测四表合计 <100 万行，且 MySQL RANGE 分区要求分区键进入每张表的 UNIQUE/PRIMARY 主键（`uk_po_no`/`uk_receipt_no`/`uk_po_line`/`uk_receipt_line` 均需改造为复合唯一键），改动大、当前收益小——**建议本阶段不分区**，以归档控量；请确认该结论。
4. **物化对象**: 若覆盖索引后对账仍 >500ms，再评估按 `po_item_id` 预聚合的物化汇总表（含失效/重算策略）；属新架构对象，需单独立项裁定，本单不建。
5. **归档目标与通道**: 同库归档表（草案默认）还是实例级冷备库；归档批的告警通道归属。

## 5. 验证记录

- 本单改动均为 SQL 脚本与本 runbook，无 Java/资源装配变更，未跑 mvn 全链（LOOP 口径：纯 SQL 免跑）。
- 脚本仅交主会话经 DDL 评审后在 aerps 执行；worktree 与审计过程对库零写入。
