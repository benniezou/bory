# 质量门禁（版本库内）

0193 门禁入库裁决（REV-20261213-03）落地位置。这里只放**通用、无凭据、可在干净检出执行**的检查脚本；
生产部署材料、审计记录、密钥仍在 `deploy/`（继续整目录 gitignore，规则未改）。

## 门禁清单

| 编号 | 脚本 | 检查内容 | 退出码 |
|---|---|---|---|
| G1 | `check-source-hygiene.sh` | A) 副本命名残留（`"<原名> <数字>.<扩展名>"`）；B) 顶层公有类型名与文件名一致性。`--allow-build-copies`：`target/` 内副本降级为提示（仅用于必定 `mvn clean` 的入口与 git hook，源树副本仍硬拦） | 0 通过 / 1 违规 / 2 环境或参数错误 |
| G2 | `build-verify.sh` | G1 → G5 → Maven 构建串行守卫 → `mvn clean verify`（参数可透传） | 0 通过 / 1 门禁或构建失败 / 2 环境错误（含检出并发构建） |
| G3 | `check-token-secret.sh` | Q031/BORY-12-0073：**主/生产配置**的 token.secret 必须为无默认值占位符 `${TOKEN_SECRET}`（禁硬编码/禁兜底默认值）；**`src/test/resources` 下的隔离 profile**（2026-12-14 裁决）允许自带命名空间的占位符如 `${T0_TOKEN_SECRET}`——刻意不与生产变量同名，避免测试期拿到真实签名密钥，但形态仍须是「无默认值的 `${大写变量名}`」，硬编码与带默认值同样硬拦。`.env.example` 模板 TOKEN_SECRET 留空。运行期强度由 `TokenService.validateSecret` 启动 fail-fast 兜底 | 0 通过 / 1 违规 / 2 环境或参数错误 |
| G4 | `check-hrm-audit-writes.sh` | BE-03.2.1.3.3 D③：`bory-hrm` 生产码里 Mapper 写调用（`*Mapper.insert/update/delete*`）所在方法必须显式维护操作人（`requireOperator` / `operatorId` / `applyCreateAudit` / `applyUpdateAudit` / `setCreateBy` / `setUpdateBy`）。依据 T0-3/T0-4：12 张 `hr_*` 主档表的 `create_by`/`update_by` 是 BIGINT，平台填充器兜底 `'system'` 即 MySQL 1366。5 张无审计列表走脚本内白名单（只计数不静默）；确属豁免的行写 `// hrm-audit-ok <原因>` | 0 通过 / 1 违规 / 2 环境或参数错误 |
| G5 | `check-lot-batch-scope.sh` | BORY-12-0323 批次双口径裁定（用户 2026-12-13 01:05）的两向守卫：**A)** 凡构造 ERP 过账命令（`new InboundCommand(` / `new OutboundCommand(`）的主源码必须引用物料主档 `getIsBatch`（`"1".equals(...)` 才保留批次，否则落空串）——非批次物料带批次入 `inv_balance` 后，出库侧按空批次定位不到六元组行，该余额永久不可领用；**B)** 外协仓台账侧（`OutsideStockDomainServiceImpl` / `OutsideStockCommand`）**不得**出现 `getIsBatch`/`resolveLotNo`——该台账按单据批次分维属有意保留的业务设计，不是待消除的技术债；**C)** `bory-pmc` 主源码内 `BORY-12-0323` 裁定锚点注释不得少于 3 处（重构时说明随代码走）。豁免写 `// lot-batch-ok <原因>`；当前 6 个 ERP 构造方全部在册（3 个 bory-erp + 3 个 bory-pmc） | 0 通过 / 1 违规 / 2 环境或参数错误 |
| G6 | `check-code-rule-collisions.sh` | N-219 编码规则码空间冲突体检（离线数据检查，不连库）：按 `--sql <dump.sql[.gz]>` 解析转储的 `sys_code_rule` 数据行，仅对启用规则（`status='0'`）按 `(trim(prefix), trim(date_format), int(sequence_length), upper(trim(reset_type)))` 聚合；同签名出现 ≥2 条启用规则即报 `VIOLATION`（列出冲突的 `rule_code` 与 `id`），停用规则不计入。与 `BusinessCodeServiceImpl` 的 trim/大写/整数归一化口径一致；支持显式列清单、`CREATE TABLE` 列顺序、库限定表名、plain 与 `.gz`，忽略注释及其他表（含 `sys_code_rule_history`）。**不设白名单**；当前干净检出无数据转储、不能接入 CI/G2，需在发版/审计窗口显式执行 | 0 通过 / 1 违规 / 2 环境或参数错误 |

依据：0186/0193 两轮均为「未跟踪副本源文件让 clean 构建必失败、增量构建按 stale 子集跳过」。
G1 把 `javac` 的报错前置，G2 把「必须带 clean」固化进唯一入口。

## 专用执行器（需要 Docker，未接 CI）

| 编号 | 脚本 | 前置 | 证据落位 |
|---|---|---|---|
| S1 | `hrm-smoke.sh` | 非生产 MySQL 实例 + 隔离库 `bory_hrm_smoke`（随机口令，仅环境变量） | `$HOME/.bory/hrm-smoke-evidence/`（`target/` 之外） |
| S2 | `t0-integration.sh` | 非生产实例 `bory-mysql`(3308) + 源实例只读 `mysqldump --no-data` + 一次性 Redis(6399) | `$HOME/.bory/t0-evidence/t0-<stamp>/`（报告 + 指定类的 Surefire XML + `MANIFEST.sha256`） |

两者都在 `$HOME` 下归档、**绝不写 `target/`**：本仓所在工作区的 IDE 后台构建会在构建中途清空 `target/`（2026-12-14 21:11 现场复现）。
CI 不接入的原因见 `.github/workflows/quality-gates.yml` 注释——干净检出没有隔离库，跑空等于假绿。

## 强制层级

| 层级 | 载体 | 性质 |
|---|---|---|
| 强制 | `.github/workflows/quality-gates.yml`（干净检出跑 G1+G3+G4+G2；G2 内含 G1 与 G5） | 唯一真正的阻断点；需在 GitHub 侧设为 required status check |
| 辅助 | `scripts/git-hooks/pre-commit`、`pre-push` | 本机即时拦截；`--no-verify` 可跳过，也不会自动安装到他人机器 |
| 辅助 | 手动执行 G1/G2 | 发版前、复测窗口的自证 |

安装辅助 hooks（复制文件，不改 `git config`、不设 `core.hooksPath`）：

```bash
./scripts/git-hooks/install-hooks.sh   # 已存在的同名自定义 hook 会先备份为 *.bak-<时间戳>
```

## 依赖与可移植性约定

- 仓库根由 `git rev-parse --show-toplevel` 推导，无 git 时按 `<root>/scripts/quality-gates/` 反推；脚本内不出现任何机器绝对路径。
- JDK：优先沿用调用方 `JAVA_HOME`；macOS 上无 `JAVA_HOME` 时按 `java.version=25` 选择；其它平台交给 `mvn` 自行解析。
- 默认 `MVN_FLAGS=-o`（本机仓库已有离线依赖缓存）；CI 与首次拉取依赖的环境置 `MVN_FLAGS=''`。
- G2 的串行守卫分两级：命令行 `mvn`/surefire 判为冲突并拒绝（exit 2）；IDE 常驻 Maven Server（argv 含 `-Didea.version=`）只提示不阻断，否则开着 IDE 就永远无法构建。需要一并硬拦时设 `STRICT_SERIAL=1`。
- G1–G5 门禁脚本不读密钥、不连数据库、不引用 `deploy/` 下的任何材料；输出只有文件名与计数，不含内容片段。G6 同样不读密钥、不连数据库、不引用 `deploy/`，但按设计输出冲突签名与 `rule_code`/`id` 便于定位，输入转储由调用方显式通过 `--sql` 传入；干净检出没有数据转储，传空输入会按环境错误（exit 2）拒绝而非假绿。（S1/S2 专用执行器按上表前置例外：自建随机口令、只连非生产实例。）

## 未纳入版本库的检查

`deploy/scripts/` 下的 `check-empty-defaults.sh`、`check-field-conventions.sh`、`register-migration.sh` 等
依赖实时数据库凭据与 gitignore 的基线文件，属部署/审计材料，按裁决继续留在 `deploy/` 不入库。
`deploy/scripts/{check-source-hygiene,build-verify}.sh` 现为指向本目录的转发器，旧调用路径保持可用。
