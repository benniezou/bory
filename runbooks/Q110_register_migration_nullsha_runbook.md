# Q110 / BORY-12-0192 register-migration.sh NULL 摘要误判与 script_name 归一 Runbook

- 工单: Q110 · BORY-12-0192 [P2] (deploy, database) ｜ 原始状态: CONFIRMED（整改未实施）
- 前提句: `register-migration.sh:24` 以 `mysql --batch` 取 `script_sha256`，NULL 渲染为字符串 `"NULL"` → `[ -n "$EXISTING" ]` 成立 → 历史 NULL 行一律 exit 2 并提示「改用新的脚本文件名」；照提示改名会插入同一 DDL 的第二条登记（uk 仅约束 script_name），使 0089 的账本缺口无法按官方路径闭合；script_name 混用仓库根与 deploy/ 两种根。
- 交付形态定性: `deploy/scripts/register-migration.sh` 在仓库中为 **gitignore 命中、不在版本库**（`git check-ignore -v` → `.gitignore:28:deploy/`；`git ls-files deploy/scripts/` 为空）。因此本单交付 = ①直接修补主仓运行时脚本 `/Users/bennie.zou/Desktop/bory/deploy/scripts/register-migration.sh`（改动不进 git，原文件已备份至 `~/Desktop/bory_fix_loop/backups/20261230_Q110_register-migration_prefx.sh`，sha256 `e0a1ad89c923bf45c13afcb70338e049c97e4d3fb594340c512fdf06f72b2716`）+ ②本文档（版本库内固化补丁说明与复测证据）。
- 状态: **运行时工具已修复并通过沙箱复测；aerps 全程只读零写入**。历史行 script_name 迁移与 非空化 DDL 列为遗留项（见 §5）。

## 0. 复测结论（2026-12-30，本机 docker 容器 `mysql`，bory_migration 账号走 127.0.0.1，只读）

| 前提要素 | 实况 | 判定 |
|---|---|---|
| NULL 渲染为 "NULL" 触发 exit 2 | 与 q() 同款取数 `SELECT script_sha256 FROM sys_schema_migration WHERE id=19` 输出字符串 `NULL`；原脚本 `[ -n "$EXISTING" ]` 判定成立、进入"sha256 不一致"分支 exit 2（沙箱按原脚本逐字复现，见 §4-T0） | **成立** |
| 19 条 NULL 历史行 | Q040 已补账（id=27，`sql/migration/20261213_q040_schema_migration_backfill.sql`）：账本现为 **32 行，NULL sha / NULL applied_at 各剩 1 行**，即 id=19 `sql/print/01_print_center_ddl 2.sql`（applied_by=backfill-register，指向的文件副本已删除，无法按内容回填） | 缺陷面收窄但逻辑缺陷仍在 |
| 改名产生重复登记 | uk 仅 `uk_schema_migration_script(script_name)`，同内容不同名可无限插行；沙箱用原脚本已实证插入第三条登记（§4 附注） | **成立** |
| script_name 混根 | 按仓库根比对：id=19 指向已删除副本（MISS）、id=20 `audit/phase2/fix/01_schema_fixes.sql` 实际位于 `deploy/audit/phase2/fix/` 下（deploy 根）；另发现 id=30/31 直接以**宿主机绝对路径**入库。前缀统计：`sql/` 29、`audit/` 1、无前缀 2 | **成立（比建单更宽）** |
| 表侧不强制非空 | `SHOW CREATE TABLE`：`script_sha256 char(64) DEFAULT NULL`、`applied_at datetime(3) DEFAULT NULL`，UNIQUE 仅 script_name | **成立** |

结论：**前提句全部成立**；行级数字相对建单快照收窄（22→32 行、NULL 19→1），系 Q040 补账所致，不影响工具缺陷定性。

## 1. 归一口径裁定（"两个读法"选了哪个）

script_name 归一的两种候选读法：

- **读法 A（已采用）——真实路径法**：把入参解析为仓库内真实绝对路径（`pwd -P`），再相对仓库根截断。deploy/ 下文件登记为 `deploy/...`，仓库根 sql/ 下文件登记为 `sql/...`；仓库外文件保留绝对路径并告警。
- 读法 B（弃用）——别名映射法：维护 deploy 根 ↔ 仓库根前缀映射逐条改写历史行。

选 A 的理由：①确定性、无需维护映射表；②同时治愈 id=30/31 绝对路径入库这类第三种根混用；③历史存量行不强行改写（旧名保持原样，靠 §2 的 sha 反查防重复登记兜底），避免在未评审的情况下批量 UPDATE 生产账本的 script_name。代价是新旧名共存，靠 §5 的非空化 DDL 评审一并做历史名迁移。

## 2. 运行时脚本修复内容（/Users/bennie.zou/Desktop/bory/deploy/scripts/register-migration.sh）

完整 diff 以 `diff -u backups/20261230_Q110_register-migration_prefx.sh <运行时脚本>` 可再生，要点：

1. **补登记分支**：先 `SELECT COUNT(*)` 区分"无行"与"有行但摘要 NULL"；有行且 `EXISTING` 为 `NULL`/空串时执行幂等
   `UPDATE sys_schema_migration SET script_sha256='<sha>', applied_at=COALESCE(applied_at, NOW(3)), applied_by='backfill-register', remark=COALESCE(NULLIF('<备注>',''), remark) WHERE script_name='<归一名>' AND (script_sha256 IS NULL OR script_sha256='')`
   后 exit 0——回填同一行、不新增行；重跑命中"sha256 一致"exit 0（幂等）。
2. **script_name 归一**：见 §1 读法 A；文件候选解析顺序保持原语义（原样 → deploy/ → 仓库根/）。
3. **防改名重复登记**：INSERT 前按 `script_sha256` 反查其他 script_name，命中即 exit 2 并给出"走评审更新原行"的指引；原"请改用新的脚本文件名"文案删除，改为"人工 diff 确认、勿仅改名重放同一 DDL"。
4. **DRY_RUN=1**：写语句（UPDATE/INSERT）仅打印不落库，只读查询照常——本单及后续整改可先对 aerps 预演。
5. 语法检查 `bash -n` 通过；原脚本风格（q()、单引号路径守卫、口令不打印）保持不变。

## 3. 验证环境说明

工单要求不写 aerps。补登记/登记路径的写入验证在 **/tmp 型一次性沙箱库** `q110_sandbox`（本机同一 mysql 容器，bory_admin 建库并仅对该沙箱库授权 bory_migration，表结构照抄 aerps `SHOW CREATE TABLE`）完成后 **已 DROP + REVOKE**；测试夹具 `deploy/tmp_q110/` 已删除。对 aerps 的全部操作仅有 `SELECT`/`SHOW`（含 `DRY_RUN=1` 预演，写语句未执行）；复测后 aerps 仍为 32 行 / NULL sha 1 / NULL applied_at 1，与修复前逐字一致。

## 4. 沙箱复测证据（原文摘录）

**T0 原脚本复现缺陷**（存量行 sha=NULL、按登记名再登记）：

```
同名脚本已登记但 sha256 不一致：库内=NULL 文件=862e7eee60ae0a47754068bccbc7b8e7525b384c0f04dd7e7ae12dc15aa11924
如确需变更，请改用新的脚本文件名，并在备注中写明替代关系
exit=2
```

（附注：同一原脚本以调用侧路径名首查未命中时直接 INSERT 了第三条同内容登记行——改名重复登记缺陷同步复现。）

**T1 新脚本 · NULL-sha 存量行走补登记**（对照 T0 同数据）：

```
补登记 deploy/tmp_q110/a_nullsha.sql（回填 script_sha256/applied_at，applied_by=backfill-register）
  sha256: 862e7eee60ae0a47754068bccbc7b8e7525b384c0f04dd7e7ae12dc15aa11924
exit=0
结果行: 1 | deploy/tmp_q110/a_nullsha.sql | 862e7eee… | 2026-12-12 21:22:10.043 | backfill-register | Q110 backfill   （id 不变，零新增行）
```

**T1b 幂等重跑**：`已登记且 sha256 一致（deploy/tmp_q110/a_nullsha.sql）  exit=0`（`tmp_q110/...` 与 `deploy/tmp_q110/...` 两种调用路径归一为同名，亦证归一生效）。

**T2 同内容改名再登记 → 拒绝**（原缺陷"改名插第二条"路径被封死）：

```
同一 sha256 已由另一 script_name 登记：deploy/tmp_q110/a_nullsha.sql（本次 deploy/tmp_q110/a_renamed.sql）
拒绝以改名方式插入第二条相同 DDL 的登记；确属替代关系请走迁移脚本评审并更新原行
exit=2
```

**T3/T3b 全新登记**：`已登记 deploy/tmp_q110/c_new.sql`（绝对路径调用，入库名已归一），exit=0。

**T4 非空摘要但内容被改** → exit 2，文案不再诱导改名：

```
这表明已登记脚本内容被修改；请人工 diff 确认差异来源，勿仅改用新文件名重复登记同一 DDL
```

**T5 DRY_RUN**：打印 `[DRY_RUN] q110_sandbox> INSERT …` 与 `[DRY_RUN 未写入]`，落库行数不变。

**对 aerps 的只读预演（id=20 实况）**：

```
$ DB_NAME=aerps DRY_RUN=1 register-migration.sh "audit/phase2/fix/01_schema_fixes.sql"
同一 sha256 已由另一 script_name 登记：audit/phase2/fix/01_schema_fixes.sql（本次 deploy/audit/phase2/fix/01_schema_fixes.sql）
exit=2
```

即：按新口径重登该文件，工具会自动识别旧名账行并以 sha 反查拦截，官方路径不再产生第二条登记。

## 5. 遗留项（移交下一次 DDL/DML 评审，本单不写库）

1. **非空化**：`script_sha256`/`applied_at` 纳入 `MODIFY … NOT NULL` 评审（修复动作句第③点）；前提是 id=19 先行处置——其文件副本已删除，需从 binlog/审计产物恢复内容摘要，或以迁移脚本评审改记 `status='UNKNOWN'` 并回填占位说明。
2. **历史 script_name 迁移**（配合读法 A 收口，单评审 DML）：id=20 `audit/phase2/fix/01_schema_fixes.sql` → `deploy/audit/phase2/fix/01_schema_fixes.sql`；id=30/31 绝对路径 → `sql/migration/20261213_q052_material_import_menu.sql`、`sql/migration/20261213_q042_purchase_reconcile_cover_index.sql`。
3. **工具入库**：register-migration.sh 及同目录运维脚本当前整体被 `.gitignore:28 deploy/` 排除在版本库外，建议评审把 `deploy/scripts` 白名单入仓（`.gitignore` 加 `!deploy/scripts/`），否则运行时修复不可审计、换机即丢。
4. aerps 实况基线（本文档复测时点）：32 行、NULL sha 1（id=19）、NULL applied_at 1（id=19）、AUTO_INCREMENT=33。
