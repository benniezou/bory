# Q073 / BORY-12-0148 采购域 CNERP 迁移边界固化（仅迁移不回写）+ 同步失败补偿可观测补齐

- 工单: Q073 · BORY-12-0148 [P2] (bory-dataproc) ｜ 分支: fix/Q073（基线 b1613a5）
- 证据源: `deploy/audit/phase8/out/ISSUE-8.3-01_purchase_issues.md` 8.3-12；`8.3.16-erp-sync.md`
- 结论: **读法①成立——历史导入定性为一次性迁移，修复走动作 B（文档固化"仅迁移不回写"），不建采购专属 sync_task/log 表**；失败补偿可观测面按实况补齐 REPLAY 触发来源标记（§3）。无 DDL。

## 1. 前提句复测（2026-12-13，只读 SQL / aerps @ mysql 容器）

| 前提要素 | 实测证据 | 判定 |
|---|---|---|
| 历史导入 160,818 单、235,808 收货 | `purchase_order` 160,838 行中 `c_code` 非空 160,818；`purchase_receipt` 235,817 行中 `c_code` 非空 235,808（原生单 20/9，与审计 8.3.16 数据旁证逐项一致） | **成立** |
| dataproc 无采购映射 | `dispatch_info`（`is_deleted='0'`）仅 2 条：`用户账户同步`/`同步部门信息`（OA → `sys_user`/`sys_dept`）；`target_table REGEXP 'purchase|po_|supplier' OR source REGEXP 'CNERP'` 命中 **0** | **成立** |
| 无同步任务/日志/失败补偿表（采购口径） | 通用框架表在库已建并有数据：`dispatch_info` 2 行、`dispatch_run_log` 19 行、`dispatch_run_error` 0 行（含 `replay_log_id` 列）。审计原句按"采购域无专属同步实现"读仍成立；按"系统无同步设施"读**已过时**——基线 dataproc dispatch 框架即 sync_task/log/补偿三件套（Q114 JDBC 护栏后无新增采购接线） | **部分成立（设施已在，采购未接）** |
| 无回写通道 | 采购域无推送/接收端点、无外部唯一同步键（`c_code` 非同步键）；`dispatch_run_log.trigger_source` 19 行全为 `MANUAL`，无 REPLAY/JOB——重跑与手工执行不可分辨（本次补齐，见 §3） | **成立（观测缺口本次闭合）** |

## 2. 边界裁定：CNERP 采购存量 = 仅迁移不回写（固化）

裁定依据（check-sibling-prior-art 实况）：

1. **一次性迁移特征齐备**：导入全部带 `c_code`（旧 ERP 单据号）且止于迁移时点，原生单仅 20/9；审计六节明示"未取得旧 ERP 接口文档/同步作业配置"，代码与配置中无任何采购持续增量诉求（grep `bory-dataproc` 无 purchase/supplier 映射，本复测一致）。
2. **同域先例已按只读边界收口**：客户域 `customer_external_ref`（`CustomerExternalRef`，2026-11-30）即"CNERP 外部键对齐、本期只读展示、不开放维护入口"；采购域对应用 `c_code` 平铺字段承接追溯，无需第二套机制。
3. **通用框架足以承接未来诉求**：若后续确需与外部系统持续同步，走 dataproc dispatch 配置（`dispatch_info` UPSERT + `update_key` 判重键=幂等、`sync_mode=INCR` 水位、`dispatch_run_error` 行级失败、`/dispatch/runlog/rerun` 重跑），**不得再为采购域另建 sync_task/log 专属表**——那会与本框架重复建设（工单修复动作 A 的建表分支按实况否决）。

规范性边界规则（自本文起生效）：

- **R1 不回写**：不为 CNERP 采购单据建立任何在线同步/回写通道；旧 ERP 侧不再产生对 aerps 采购表的写入。
- **R2 不重放导入**：历史导入为一次性 SQL，禁止现网重跑。如需补数，必须以 dispatch UPSERT 映射（幂等键判重）新开批次执行，禁止直连执行旧导入脚本。
- **R3 c_code 仅作追溯**：`c_code` 语义 = "CNERP 历史导入单"标记，**新增业务规则不得依赖它**。现存唯一依赖是收货作废守卫（`PurchaseReceiptServiceImpl.cancelReceipt`，"CNERP 历史导入单不支持作废"，`PurchaseReceipt` 字段注释同口径），保留至存量数据治理批次（Q077/8.3-16）给出替代标识后再评估收敛。
- **R4 原生单不受限**：`c_code` 为空的单据走正常状态机，不得用 `c_code IS NULL` 反向放开历史单的禁改约束以外的新规则。
- **阻塞待确认（另立，不属本单）**：对接新/旧 ERP 实例需要外部资源（对方接口文档、库账号、TLS 与 JDBC 白名单登记，联动 Q114 移交项）——立项前先按本文 R1 口径答复业务方"无回写"。

## 3. 失败补偿可观测面（本次代码切片）

复测发现既有缺口：`/dispatch/runlog/rerun/{dispatchId}` 与手工执行同走 `executeFieldMapping(id)`，日志同为 `MANUAL`，补偿重跑不可审计（aerps 实测 `trigger_source` 19 行全 MANUAL）。修复：

- `DispatchLog` 钉死触发来源常量 `MANUAL/JOB/API/REPLAY`（与字段注释口径一致）。
- `IDispatchInfoService.executeFieldMapping(Long id, String triggerSource)` 新入口；`DispatchInfoServiceImpl.resolveTriggerSource` 仅放行白名单覆盖（REPLAY/API），未知值回落登录态推断，防借覆盖入口伪造审计；无覆盖时与原口径逐字一致，存量链路零变化。
- 重跑端点改传 `TRIGGER_REPLAY`。
- 单测：`DispatchTriggerSourceTest`（6 例，红→绿）。
- 已知未完项（移交给下批，见 §5）：`dispatch_run_error.replay_log_id` 有列无写回逻辑（列已有索引 MUL，无需 DDL），重跑批次与失败行的行级勾稽待实现。

## 4. 只读核验 SQL（复审/复测用，勿改动）

```sql
-- 导入量与批次可追溯性
SELECT COUNT(*) c_code_orders FROM aerps.purchase_order WHERE c_code IS NOT NULL AND c_code<>'';
SELECT COUNT(*) c_code_receipts FROM aerps.purchase_receipt WHERE c_code IS NOT NULL AND c_code<>'';
-- 采购映射应保持 0（R1 生效期内）
SELECT COUNT(*) purchase_mappings FROM aerps.dispatch_info
 WHERE is_deleted='0' AND (target_table REGEXP 'purchase|po_|supplier' OR source_name REGEXP 'CNERP');
-- 补偿可观测：REPLAY 出现后本行应随之增长
SELECT trigger_source, COUNT(*) n FROM aerps.dispatch_run_log GROUP BY trigger_source;
```

## 5. 移交清单

| 事项 | 去向 |
|---|---|
| 对接新/旧 ERP 实例（外部资源：接口文档/账号/白名单登记） | 阻塞待确认，需业务裁定后另立单 |
| `dispatch_run_error.replay_log_id` 行级勾稽写回 | 建议并入 dispatch 框架后续单（无 DDL 需求） |
| `c_code` 依赖收敛（R3） | Q077/8.3-16 存量治理批次落地后评估 |
| 台账改判 | 8.3-12 按"仅迁移不回写已固化 + 通用框架复测在位"关闭 P10/P11（行级勾稽未完项除外） |
