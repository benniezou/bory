# HRM 人事管理模块 V1 设计规格

- 日期：2026-12-14
- 状态：设计已确认（架构路径 A 修正版），等待用户审阅本 spec 后进入实施计划
- 需求来源：`deploy/HRM/` 设计资料 + `deploy/HRM/HRM-BE0151-全量源码/docs/` 冻结决议
- 用户已确认口径：
  1. 全量 V1.0 一次建成（组织、人员、劳务计价/结算、工单成本归集，后端+前端）
  2. DDL 生成并在本机 Docker MySQL `aerps` 库执行
  3. 个人计价与供应商计价拆两张表并存
  4. 架构路径 A（单模块 `bory-hrm`），修正跨模块依赖与劳务域表清单后进入正式 spec
  5. 员工均为无账号人员：不做账号关联、员工列表不体现账号信息，账号关联由用户后续单独处理
  6. 本地 git 提交，不 push

---

## 一、目标与范围

### 1.1 目标

在 BORY ERP 中建成人事管理 V1：组织架构（单根+闭包）、人员身份/用工关系/任职/异动、职级岗位编制、合同技能附件班组、劳务供应商准入、个人小时单价、供应商费率、个人与供应商四张结算表、工时占用台账、结算差异对账、数据巡检、工单劳务成本台账，并通过可靠事件（Outbox）将成本台账回写 MES 工单报价字段。

### 1.2 范围内

| 项 | 内容 |
|---|---|
| 数据库 | 28 张 HRM 表（17 HR-01 + 11 HR-02）+ 1 张 HRM 发件箱表；MES 侧 `production_order` 两列 + 1 张回执表 |
| 后端 | 新建 `bory-hrm` 模块；Controller 17+ 个置于 `bory-admin`；MES 侧 Outbox 消费任务 |
| 前端 | `bory-ui` 全部 HRM 页面与 API 封装 |
| 菜单/权限 | 两棵目录树（人事管理、劳务管理），按 perm 幂等、自增 ID |
| 迁移 | 4 个 `sql/migration/20261214_q310..q313`，经 `register-migration.sh` 登记后在 aerps 执行 |
| 验收 | BE01-IT-015~028、D04-T01~16、L78-IT-101~110、结算/红冲/Outbox 集成用例、`mvn clean verify` 全绿 |

### 1.3 范围外（明确不做）

| 项 | 原因 |
|---|---|
| `hr_work_hour` / `hr_work_hour_adjustment` | 生产侧报工是权威来源；已结算工时的生产侧修改走差异处理/红冲重结，不建 HRM 报工表与修改通道 |
| 员工 ↔ sys_user 账号绑定列 | 用户明确本轮不操作；报工人匹配以 `production_work_report.operator_name` 姓名快照为准 |
| 生产报工审核流（audit_status） | MES 现无该状态；V1 参与结算条件见 §5.5 |
| 组织变更领域事件（C09） | BE-01.5 冻结为延迟项 |
| HR-03 以后（薪酬、考勤、绩效等） | 后续阶段 |
| 多公司主档 | 系统当前无公司主档与用户公司绑定，V1 用配置固定公司（见 §3.5） |

---

## 二、冻结决策基线（实施不得偏离）

| 编号 | 决策 | 出处 |
|---|---|---|
| D1 | 每公司单根组织：`hr_org_structure_lock` 行锁 → 判根 → 建组织 → 登记 → 版本+1，同一事务；禁止 count-then-insert | BE-01.5 |
| D2 | 保留 `hr_employee_no_sequence`（分类工号序列，company_id+number_type 唯一） | BE-01.5 |
| D3 | `hr_org` 无 `org_level`/`org_path`；根节点 `parent_id IS NULL`；层级由闭包表表达 | BE-01.5 / 冻结决议 |
| E1 | `settlement_party_type` ∈ {PERSON, SUPPLIER}（AGENCY 作废） | HR-02 E1 |
| E2 | `employment_type` ∈ {LABOR_CONTRACT, SERVICE_AGREEMENT, DISPATCH, OTHER} | HR-02 E2 |
| E3 | `settlement_party_id` NOT NULL | HR-02 E3 |
| E4 | `uk_employment_no` = UNIQUE(company_id, employment_no) | HR-02 E4 |
| D01 | 个人/供应商结算明细分表，唯一性分策略 | HR-02 D01 |
| D02 | 台账红冲用 `direction`，金额恒非负，`reversal_of_id` + 唯一键 | HR-02 D02 |
| D03 | 计件报工由生产侧唯一维护，HRM 只存来源快照，不建报工表 | HR-02 D03 |
| D04 | `hr_labor_provider` 为**准入闸**（7 业务字段 + C01~C10） | D04-R2 收口 |
| D05 | 有效期校验 = 事务实时校验 + 每日巡检（`hr_labor_inspection_log`） | HR-02 D05 |
| D06 | `hr_labor_reconciliation` 独立建表，差异只能新增调整/红冲 | HR-02 D06 |
| D07 | 分摊比例容差固定 0.0001，金额上限独立校验 | HR-02 D07 |
| L78-S1~S8 | 结算主单 `direction`/`reversal_of_settlement_id`；红冲单恒非负=可红冲余额；整单/部分互斥；占用独立表 L8o；`ACTIVE→RELEASED` 单向；唯一键 `(company_id, active_work_hour_key)`；仅全额红冲释放占用 | L78 决议 |
| LAB-01~04 | 个人计价与供应商结算拆表；`cost_hourly_rate` 为唯一成本口径 | LAB 决议 |
| C01~C16 | 组织复合外键、闭包检查器、移动原子性、结构版本、公司数据权限、变更审计表等 | BE-01.5 |
| 用户修正 | `hr_labor_supplier_rate` 表名；删除自建报工表；四张结算表；HR-02 九表不可缩减（终版 11 张 = 九核心 + L8o + C1） | 本轮会话 |

---

## 三、架构

### 3.1 模块与 Maven 依赖方向（冻结）

```
bory-common ← bory-system ← bory-hrm
bory-admin → bory-common, bory-system, bory-mes, bory-hrm（装配两域）
bory-mes 不依赖 bory-hrm；bory-hrm 不依赖 bory-mes（两个方向均禁止编译期依赖）
```

- 根 pom `modules` 由 15 增为 16；`dependencyManagement` 增加 `bory-hrm` 条目（version = 根 pom 统一版本）
- `bory-hrm` 依赖仅 `bory-common`、`bory-system`、`spring-boot-starter-validation`；MyBatis-Plus 经 bory-common 传递引入（父 pom 管理 `mybatis-plus-spring-boot4-starter` 3.5.18，**不另钉版本、不用生成包的 `mybatis-plus-boot-starter`**）
- `bory-admin/pom.xml` 增加 `bory-hrm` 依赖
- 包结构：`com.bory.hrm.organization | person | position | labor | support`；Controller 在 `com.bory.web.controller.hrm.*`（仓库 Body 层规范，不用生成包的 `com.bory.hrm.*.controller`）

### 3.2 跨模块集成：Outbox 可靠事件（仿 QMS 先例）

```
HRM 结算确认/红冲事务 ──同事务──> hr_work_order_cost_collection 流水
                                └> hr_integration_outbox（PENDING）
MES HrmLaborCostOutboxConsumeTask（com.bory.production.integration，@Scheduled 60s）
  ├ selectConsumable(retry<5, stale>5min, batch 20) → claim(id) CAS 置 PROCESSING
  ├ 校验 payload schemaVersion=1 与必填字段
  ├ 查 production_order：不存在→失败；mo_status ∈ {DRAFT, CANCELLED, CLOSED}→失败留痕
  ├ INSERT prod_labor_cost_event_receipt（event_key UNIQUE，同事务）——重复即幂等成功
  ├ UPDATE production_order SET actual_labor_hours/actual_labor_cost ± 值, version=version+1
  └ markSuccess / markFailed（next_retry_at=+5min；5 次封顶留 FAILED 供人工）
```

- 消费端自带 Mapper（`HrmLaborCostOutboxMapper`），SQL 直连 `hr_integration_outbox`，**不共享 HRM 内部 Mapper、不读写 HRM 业务表**
- 事件契约（JSON，ID 一律字符串）：

```json
{
  "schemaVersion": 1,
  "eventId": "<outbox 主键>",
  "eventType": "LABOR_COST_COLLECTED | LABOR_COST_REVERSED",
  "companyId": "1",
  "collectionId": "...", "collectionNo": "CB202612-0001",
  "settlementId": "...", "settlementNo": "JS202612-0001",
  "workOrderId": "...",
  "direction": "NORMAL | REVERSAL",
  "hours": "8.00", "amount": "480.00",
  "occurredAt": 1797200000000
}
```

- 事件类型：`LABOR_COST_COLLECTED`（归集行插入）、`LABOR_COST_REVERSED`（红冲台账行插入）
- `event_key` 规则：`HRM:LABOR_COST:<collectionId>`，唯一索引兜底幂等
- **供应商结算确认不生成工单成本台账行**（V1 口径：成本口径 = 个人 `cost_hourly_rate`；供应商应付费用进应付账款，不进直接人工成本。若后续需要，按主单增加来源类型扩展）

### 3.3 工时读取边界与人员匹配（无账号口径）

- HRM 不建报工表；结算取数通过 HRM 自持**只读 Mapper**（SELECT-only）查询 `production_work_report` 与 `production_order`，不引用 bory-mes 任何类
- 报工人匹配：`production_work_report.operator_name` 姓名快照 = `hr_employee.employee_name`（精确文本）。不建账号绑定列；账号关联由用户后续处理，本轮员工列表/表单**不出现任何账号字段**
- 报工来源快照（计件 9 项）写入结算明细（见 §4.3 L10）；已结算报工被生产侧修改时 HRM 不回写、不覆盖，走 R1 差异处理或红冲重结

### 3.4 代码组织

```
bory-hrm/src/main/java/com/bory/hrm/
  organization/  domain|mapper|dto|vo|service(+impl)|support|constants
  person/        domain|mapper|service(+impl)
  position/      同上
  labor/         domain|mapper|dto|vo|service(+impl)|support
  support/       HrmCompanyContext, HrmIdHmacSupport, HrmNoSequenceService
bory-hrm/src/main/resources/mapper/hrm/**/*Mapper.xml
bory-admin/src/main/java/com/bory/web/controller/hrm/**（17+ Controller）
bory-mes/src/main/java/com/bory/production/integration/HrmLaborCostOutboxConsumeTask.java
bory-mes/src/main/java/com/bory/production/mapper/HrmLaborCostOutboxMapper.java（+XML）
```

实体规范：纯 POJO（无 Lombok），`@TableName`、`@TableId(type=ASSIGN_ID)`、Long 主键 `@JsonSerialize(ToStringSerializer)`；审计列完整表继承 `BaseEntity`（字段映射 create_by/create_time/update_by/update_time），无 del_flag 表不加 `@TableLogic`；有 del_flag 表 `@TableLogic(value="0", delval="2")`

### 3.5 公司上下文适配（BE-01.5 C07 的仓库落地）

现状核实：`sys_user` 无 company_id 列、`SysUser` 无 companyId 字段、库中无公司主档；AMS 等模块的 company_id 为数据属性（请求传入/实体字段，模板默认 0）。生成包的反射式"登录用户公司"校验在本仓 fail-closed 不可用。

V1 落地：新增 `HrmCompanyContext`，公司来自配置 `bory.hrm.company-id`（默认 `1`），服务层所有读写强制注入该值、查询条件必带 `company_id`。多公司列与复合唯一键保持原样，待系统引入公司主档与用户公司绑定后切换（升级点记入 §11）。

---

## 四、数据模型

### 4.1 HR-01 组织域（4 张，按生成包 DDL 执行）

| 表 | 要点 |
|---|---|
| `hr_org` | parent_id NULL=根；`uk_hr_org_company_code(company_id,org_code)`、`uk_hr_org_company_id(company_id,id)` 供复合外键；`fk_hr_org_parent(company_id,parent_id)→hr_org(company_id,id)`；无 org_level/org_path |
| `hr_org_closure` | 组合主键 (ancestor_id, descendant_id)，depth 自身=0，无逻辑删除，双复合外键 |
| `hr_org_structure_lock` | company_id 主键，version 默认 1，root_org_id 登记唯一根 |
| `hr_org_change_log` | 只追加，before/after JSON 快照，change_type ∈ CREATE_ROOT/CREATE/MOVE/UPDATE/STATUS/DELETE |

### 4.2 HR-01 人员/岗位域（13 张，相对 i4 的修订）

| 表 | 修订内容（冻结） |
|---|---|
| `hr_job_level` | 原样 |
| `hr_position` | 原样（岗位默认职级 `job_level_id` 保留） |
| `hr_org_position` | 原样（编制生效区间 + approved/warning headcount） |
| `hr_employee_no_sequence` | number_type 扩为 EMPLOYEE/LABOR/EMPLOYMENT 三档；种子行惰性初始化 |
| `hr_employee` | **删 hire_date/exit_date**（移至用工关系）；`person_type`→`person_category`(EMPLOYEE/LABOR)；**增 `id_no_hmac CHAR(64)`**（HMAC-SHA256 十六进制，防重复建档，可空）；保留 id_no_encrypted；**不加 user_id/任何账号列**；uk: (company_id, employee_no)、(company_id, id_no_hmac) |
| `hr_employee_extension` | 原样（uk employee_id） |
| `hr_employment` | E1~E4 落地：settlement_party_type ∈ {PERSON,SUPPLIER} NOT NULL；settlement_party_id NOT NULL；employment_type 四值；uk(company_id, employment_no)；**删 agreement_id**（合同表关联）；保留 source_type(DIRECT/AGENCY)/provider_id/start_date/end_date；CHECK：AGENCY ⇒ provider_id = settlement_party_id 且非空 |
| `hr_employee_assignment` | **删 job_level_id、is_primary**；assignment_type ∈ {PRIMARY, PART_TIME, TEMPORARY} |
| `hr_employee_change` | **删 old/new_org_id、old/new_position_id**；增 `before_snapshot JSON`/`after_snapshot JSON`；保留 approval_status/execute_status |
| `hr_employee_contract` | 原样（contract 关联 employment） |
| `hr_employee_attachment` | 原样（元数据 + 路径；文件上传复用系统通用上传，V1 不做文件中心深集成） |
| `hr_employee_skill` | 原样 |
| `hr_employee_team_assignment` | 原样（仅关联生产班组主数据，不重建班组） |

### 4.3 HR-02 劳务域（11 张）

九张已复核表按生成包 DDL 原样执行（`hr_labor_provider` 7 业务字段、`hr_labor_rate` 19 列、`hr_labor_supplier_rate` 20 列+生成列、`hr_labor_personal_settlement(_detail)`、`hr_labor_work_hour_occupancy`、`hr_labor_inspection_log`、`hr_labor_reconciliation`、`hr_work_order_cost_collection`），另两张按 HR-02.1 §2.3/§2.4 补齐并同步 L78：

**L9 `hr_labor_supplier_settlement`（本次冻结 DDL 口径）**
- 字段：id、company_id、settlement_no、supplier_id、period_start/period_end、total_quantity DECIMAL(14,2)、total_amount DECIMAL(14,2)、overhead_amount DECIMAL(14,2)、payable_amount DECIMAL(16,2)、currency_code CHAR(3)、settlement_status(DRAFT/CONFIRMED/CANCELLED，CANCELLED 仅从 DRAFT)、direction(NORMAL/REVERSAL)、reversal_of_settlement_id、resettle_from_id、confirmed_by/confirmed_time、审计五列、del_flag
- 键：uk(company_id, settlement_no)、uk(company_id, reversal_of_settlement_id)、idx(supplier_id, period_start)、idx(settlement_status)
- CHECK：状态/方向三态、direction='NORMAL' ⇒ reversal_of_settlement_id IS NULL 且反之非空、period_end>period_start、金额非负

**L10 `hr_labor_supplier_settlement_detail`（本次冻结 DDL 口径，含计件来源快照）**
- 字段：id、company_id、settlement_id、work_hour_id、employment_id、worker_id（=hr_employee.id，按所选用工关系固化）、supplier_id、process_code、rate_id、rate_effective_start、currency_code、billing_mode(HOURLY/PIECE)、quantity、unit_price、allocation_ratio DECIMAL(6,4) 默认 1、amount DECIMAL(14,2)、overhead_rate DECIMAL(8,4)、overhead_amount DECIMAL(14,2)、**计件快照：source_report_id、qualified_qty DECIMAL(12,2)、qty_unit、period_key VARCHAR(16)**、direction(NORMAL/REVERSAL)、reversal_of_detail_id、审计五列、del_flag、生成列 process_code_key=IFNULL(process_code,'~')
- 键：uk(company_id, settlement_id, work_hour_id, rate_id, process_code_key, direction)；fk settlement → L9；CHECK 同 L8 方向联动；PIECE 时来源快照四项必填（服务层校验）
- **补外键**：原包因 L9/L10 未定稿欠的两处，本版补上——`hr_labor_work_hour_occupancy.supplier_detail_id → L10(id)`、`hr_labor_reconciliation.supplier_settlement_id → L9(id)`（`SET FOREIGN_KEY_CHECKS=0` 建表顺序内完成）

### 4.4 集成表与 MES 变更

**`hr_integration_outbox`（HRM 侧，仿 qm_integration_outbox）**
- id、company_id、event_key VARCHAR(128) UNIQUE、event_type VARCHAR(60)、aggregate_type VARCHAR(40)、aggregate_id BIGINT、payload_json JSON、publish_status VARCHAR(20) 默认 PENDING、retry_count INT 默认 0、next_retry_at DATETIME、published_at DATETIME、last_error VARCHAR(2000)、created_at、updated_at
- idx(publish_status, next_retry_at, created_at)、idx(aggregate_type, aggregate_id)、idx(company_id)

**MES 侧（q313）**
- `production_order` 增列：`actual_labor_hours DECIMAL(12,2) NULL`、`actual_labor_cost DECIMAL(14,2) NULL`
- 新表 `prod_labor_cost_event_receipt`：id、company_id、event_key VARCHAR(128) UNIQUE、event_type、settlement_id、work_order_id、direction、hours DECIMAL(12,2)、amount DECIMAL(14,2)、apply_status(APPLIED)、applied_at、create_time

### 4.5 DDL 通用规范

- 目标库 MySQL ≥ 8.0.16（CHECK 生效；本机实测 9.7.1 满足）；utf8mb4 / InnoDB
- 主键 Snowflake ASSIGN_ID，`BIGINT NOT NULL` 无 auto_increment；审计列固定 5 列；`del_flag CHAR(1) DEFAULT '0'`（逻辑删除值 2）
- 金额 DECIMAL，禁止 FLOAT/DOUBLE；单价 4 位、金额 2 位、比例 4~6 位
- 迁移文件头：执行库 aerps、备份说明、变更原因、幂等守卫（NOT EXISTS / information_schema 判断）、回滚段（默认注释的 DROP，执行前人工确认）

---

## 五、关键业务规则

### 5.1 组织

- 建根：锁 `hr_org_structure_lock` 行（不存在先 INSERT ON DUPLICATE）→ root_org_id IS NULL 才允许 → 建 hr_org(parent_id NULL) → 登记 root_org_id → version+1；全流程同一事务
- 普通建/改/移/启停：校验 structureVersion（前端来自 `GET /hrm/organization/version`），成功后 version+1；移动 = parent_id + 闭包重建 + 版本 + 审计同事务，闭包完整性检查不通过整事务回滚
- 根组织不可删/不可停用/不可移动；删除仅逻辑删除且无子节点、无在职任职引用；每次结构变更写 `hr_org_change_log`
- 组织编码服务端生成（`OrgCodeGenerator`），前端不可输

### 5.2 工号

- `HrmNoSequenceService`：按 (company_id, number_type) 行锁取号 + 递增；EMPLOYEE 前缀 E、LABOR 前缀 L、EMPLOYMENT 前缀 EM；宽度 6；惰性建行（缺行先插默认再取号），取号与建档同事务
- 员工编号员工与劳务共用 hr_employee 表，按 person_category 选序列

### 5.3 人员与用工关系

- 建档：person_category 必填；填证件号时计算 HMAC（密钥 `bory.hrm.id-hmac.secret`，取 `application.yml`/环境变量，缺失时**拒绝带证件号的写入**并提示配置）；(company_id, id_no_hmac) 唯一防重
- 用工关系：employment_type 四值、source_type(DIRECT/AGENCY)、settlement 对象枚举；AGENCY ⇒ provider_id=settlement_party_id 非空；SUPPLIER 结算对象 ⇒ 存在该公司 supplier 的 ACTIVE `hr_labor_provider` 映射（服务校验）；同一人同公司有效期内用工关系不重叠（事务校验 + 巡检兜底）
- 任职：每次调岗新增记录；任职必须关联 employment_id；assignment_type 三值；同期同一人至多一条 PRIMARY（服务校验）
- 异动：审批状态 + 执行状态双轨；审批通过执行时写 before/after JSON 快照并更新人员/任职/用工数据；执行失败可补偿（执行状态回 FAILED + 备注）
- 合同/技能/附件/班组：标准 CRUD + 到期提醒字段；班组仅存 production_team_id 引用

### 5.4 单价与费率

- 个人单价 `hr_labor_rate`：绑定 employment；五态审批（DRAFT/PENDING/APPROVED/REJECTED/CANCELLED）；同用工关系有效期段不重叠（含 PENDING 参与判定）；payable/cost 双价必填非负；币种 3 位大写
- 供应商费率 `hr_labor_supplier_rate`：建/启用前校验该公司 L1 映射 ACTIVE（同事务 FOR UPDATE 锁映射行）；档位 = (supplier, process_code|全工序, billing_mode) 区间不重叠；HOURLY 必须 unit_code=HOUR
- 审批动作权限独立：`hrm:labor-rate:approve` / `hrm:supplier-rate:approve`；驳回需填原因

### 5.5 个人结算（L7/L8/L8o/C1/Outbox）

状态机：`DRAFT → CONFIRMED → （作废仅 DRAFT 可达 CANCELLED）`；已确认单只能通过 REVERSAL 红冲单冲销

- DRAFT 阶段：录入明细（work_hour_id、rate_id、payable_hours；服务端按费率重算金额与合计，不信任前端金额）
- 参与结算校验（事务内逐行）：工时存在于 `production_work_report`（只读查询）；报工人姓名快照 = 员工姓名；工时日期落在 employment [start_date,end_date) 且状态 ACTIVE；工单（`production_order`）状态 ∉ {DRAFT, CANCELLED, CLOSED}；rate.employment_id = 主单 employment_id；employee_id 一致
- 确认：校验全部明细 → **每行插入 L8o ACTIVE 占用**（唯一键冲突即整事务失败，含跨通道占用）→ 状态 CONFIRMED + 确认人/时间 → **按工单分组生成 C1 台账 NORMAL 行**（amount=Σcost_amount，hours=Σpayable_hours，无工单的明细不计台账）→ 同事务写 `hr_integration_outbox`（LABOR_COST_COLLECTED，每台账行一条）
- 明细确认后不可变；已占用工时在 L8o 释放前不得再入任何结算单

### 5.6 供应商结算（L9/L10）

状态机同 L7。V1 管理费口径冻结：`amount = ROUND(quantity × unit_price, 2)`；`overhead_amount = ROUND(amount × overhead_rate, 2)`；主单 `total_amount = Σamount + Σoverhead_amount`；`payable_amount = total_amount`（"价外加管理费"口径，原 1.6 未决项在本 spec 冻结点，后续如需改口径走新决策）

- 明细录入：work_hour_id 可拆多费率行；同 (settlement, work_hour) 比例和 |Σratio−1| ≤ 0.0001；Σamount ≤ 工时允许金额上限（无有效费率上限为 0 拒绝）；worker_id+employment_id 交叉校验（employment.employee_id=worker_id、company 一致、结算对象=SUPPLIER 且 settlement_party_id=supplier_id、报工日期在关系期内）；PIECE 时 9 项来源快照必填
- 确认：提交前校验 L1 映射 ACTIVE（同事务锁行）→ 每 (work_hour) 插入 L8o ACTIVE（supplier_detail_id 关联本单该工时的**首行**，拆分时按明细 id 升序第一行）→ CONFIRMED
- 红冲：同 L78 规则（见 §5.8）；整单红冲释放占用，部分红冲不释放

### 5.7 工时占用生命周期（L8o）

- 登记只发生在结算确认事务；`UNIQUE(company_id, active_work_hour_key)` 保证全公司同一工时至多一条 ACTIVE（跨通道、跨单、跨账期）
- 释放：仅**整单红冲**确认事务内 UPDATE 为 RELEASED 并同语句写 released_at/released_by/release_reversal_detail_id；无恢复路径，重结插新行
- 本表仅生命周期状态，不含金额数量；财务快照不可变约束只针对 L7/L8/L9/L10

### 5.8 红冲（L7/L8/L9/L10）

- 红冲 = 新主单（direction=REVERSAL，reversal_of_settlement_id=原单，金额=可红冲余额且恒非负）；`uk(company_id, reversal_of_settlement_id)` 一张原单至多一张红冲单
- 明细 = REVERSAL 行，`reversal_of_detail_id` 必填且同公司同单；事务校验工时/公司/金额/数量一致
- 整单/部分由覆盖面判定：红冲单明细覆盖原单全部明细 → 整单（释放占用）；仅覆盖部分 → 部分（不释放）。`uk(company_id, reversal_of_settlement_id)` 保证同一原单至多一张红冲单，叠加冲销超 100% 天然不可能；红冲单确认后禁止追加或删除明细
- 红冲单确认：生成 C1 REVERSAL 台账行（settlement_id=红冲单 id，按工单分组，金额=被冲 cost 合计）+ outbox LABOR_COST_REVERSED；整单红冲同时释放 L8o；原单汇总/明细/确认信息一字不改
- 已入账台账禁止物理删除；红冲行不可重复红冲

### 5.9 对账与巡检

- R1 对账：两列互斥外键 + OPEN 生成列唯一；类型三值；处理方式 SUPPLEMENT/REVERSAL/HOLD；ADJUSTED 必填 related_ref_id、IGNORED 必填说明；状态只能 OPEN→CONFIRMED_DIFF/ADJUSTED/IGNORED，禁止停滞不动（推进留痕 handled_by/time）
- 巡检（`@Scheduled` 每日，`hrm.inspection.cron` 可配）：RATE_OVERLAP、SUPPLIER_RATE_OVERLAP、EMPLOYMENT_RATE_MISMATCH、PROVIDER_MAPPING_MISSING、WORK_HOUR_ANOMALY（工时孤儿）、SETTLED_HOUR_CHANGED（已结算报工 work_hours/qualified_qty 与快照不一致）→ 写 inspection_log（OPEN），只记录不自动改；处理接口 HANDLED/IGNORED

### 5.10 权限与数据范围

- 全部接口 `@PreAuthorize("@ss.hasPermi('...')")` + `@Log(title, businessType)`；权限串小写 `hrm:*`
- 公司上下文 `HrmCompanyContext`（配置单公司，见 §3.5），写入口不接受前端 companyId，查询强制带 company_id
- 密钥类配置（HMAC secret）不入库不入仓

---

## 六、接口设计（Controller / 权限矩阵）

基路径统一 `/hrm/**`，Controller 位于 `com.bory.web.controller.hrm`，继承 BaseController，列表 `startPage()/getDataTable()`，返回 `AjaxResult`/`TableDataInfo`。

| Controller | 基路径 | 权限（动作） |
|---|---|---|
| HrmOrganizationController | /hrm/organization | list/query/add/edit/remove/move/disable/version（+root 创建） |
| HrmJobLevelController | /hrm/job-level | list/query/add/edit/remove |
| HrmPositionController | /hrm/position | list/query/add/edit/remove |
| HrmOrgPositionController | /hrm/org-position | list/query/add/edit/remove |
| HrmEmployeeController | /hrm/employee | list/query/add/edit/remove（含档案聚合详情） |
| HrmEmployeeExtensionController | /hrm/employee-extension | list/query/add/edit/remove |
| HrmEmployeeNoSequenceController | /hrm/employee-no-sequence | list/query/edit |
| HrmEmploymentController | /hrm/employment | list/query/add/edit/remove（含结束用工动作） |
| HrmEmployeeAssignmentController | /hrm/employee-assignment | list/query/add/edit/remove |
| HrmEmployeeChangeController | /hrm/employee-change | list/query/add/approve/execute/remove |
| HrmEmployeeContractController | /hrm/employee-contract | list/query/add/edit/remove |
| HrmEmployeeAttachmentController | /hrm/employee-attachment | list/query/add/remove |
| HrmEmployeeSkillController | /hrm/employee-skill | list/query/add/edit/remove/verify |
| HrmEmployeeTeamAssignmentController | /hrm/employee-team-assignment | list/query/add/edit/remove |
| HrmLaborProviderController | /hrm/labor/provider | list/query/add/edit/status（BLACKLISTED 解除独立权限 hrm:labor-provider:unblacklist） |
| HrmLaborRateController | /hrm/labor/rate | list/query/add/edit/remove/submit/approve |
| HrmSupplierRateController | /hrm/labor/supplier-rate | 同上 + approve |
| HrmPersonalSettlementController | /hrm/labor/personal-settlement | list/query/add/edit-line/remove/confirm/cancel/reverse |
| HrmSupplierSettlementController | /hrm/labor/supplier-settlement | 同上 |
| HrmLaborWorkHourController | /hrm/labor/work-hour | list（只读：可结算工时查询，姓名/期间/工单过滤；权限 hrm:labor-work-hour:list） |
| HrmLaborReconciliationController | /hrm/labor/reconciliation | list/query/add/handle |
| HrmLaborInspectionController | /hrm/labor/inspection | list/query/handle |
| HrmCostCollectionController | /hrm/labor/cost-collection | list/query |

实现要点：新增/修改由 `getUserId()` 写审计列；结算确认/红冲在 Service `@Transactional`；Outbox 入队与业务写入同事务；工时只读查询走自持 Mapper 的显式列 SELECT（禁 `SELECT *`）。

---

## 七、前端（bory-ui）

- `src/api/hrm/*.ts`：每 Controller 一个 api 文件（list/get/add/update/del + 业务动作）
- `src/views/hrm/`：
  - `organization/index.vue`：树 + 详情面板 + 建根/新建/移动（提交 structureVersion）/启停/删除
  - `jobLevel/`、`position/`、`orgPosition/`：列表 + 表单
  - `employee/`：列表（无账号信息列）+ 表单 + 聚合详情页签（任职/合同/技能/附件/班组/扩展）
  - `employment/`、`assignment/`、`change/`、`contract/`、`skill/`、`attachment/`、`teamAssignment/`、`extension/`、`noSequence/`
  - `labor/provider/`、`labor/rate/`、`labor/supplierRate/`：列表 + 审批动作
  - `labor/personalSettlement/`：主单 + 明细编辑（选工时→选费率→自动算金额）+ 确认/红冲
  - `labor/supplierSettlement/`：同上 + 分摊比例校验提示 + 管理费展示
  - `labor/reconciliation/`、`labor/inspection/`、`labor/costCollection/`
- 路由/菜单来自 q312 菜单 SQL（自增 ID、perm 幂等）；前端只按菜单渲染，不写死权限
- 验收：`npm run build` 通过 + 本地 dev server 走通组织树、员工建档、结算确认/红冲主流程

---

## 八、迁移与部署

| 文件 | 内容 | 依赖 |
|---|---|---|
| `sql/migration/20261214_q310_hrm_org_person.sql` | 组织 4 表 + 人员/岗位 13 表（§4.1/4.2 修订版） | 无 |
| `sql/migration/20261214_q311_hrm_labor.sql` | 劳务 11 表 + `hr_integration_outbox` | q310（employment/employee 逻辑引用） |
| `sql/migration/20261214_q312_hrm_menu.sql` | 菜单/按钮/角色授权（perm 幂等、自增 ID、动态父级） | q310/q311（菜单独立，可先行） |
| `sql/migration/20261214_q313_mes_labor_cost.sql` | production_order 两列 + prod_labor_cost_event_receipt | 无 |

执行流程：备份 aerps（mysqldump 业务库）→ 逐个执行 → `deploy/scripts/register-migration.sh` 登记（sha256）→ 冒烟校验（表存在、菜单树正确、CHECK 生效）。执行前核查：`hr%` 表不存在（已核实 0）、sys_menu 无 `hrm:%`（已核实 0）、production_order 无 labor 列（已核实）。回滚：迁移文件末尾注释 DROP 段 + 反向 ALTER，人工确认后执行。

配置项（application.yml / 环境）：`bory.hrm.company-id`（默认 1）、`bory.hrm.id-hmac.secret`（必配，缺失拒绝证件号写入）、`hrm.inspection.cron`、`hrm.outbox`（消费延迟/重试参数，MES 侧）。

---

## 九、测试与验收

### 9.1 构建门禁

- `mvn -o clean verify` 全绿（G2）；`check-source-hygiene.sh` 通过
- 新增单测：组织约束（BE01-IT-015~028 核心 8 条）、结算金额重算与分摊容差、红冲互斥（L78-IT-101~110 的 10 条）、Outbox 入队幂等、MES 消费幂等/CLOSED 拦截（Mockito 单测 + Mapper SQL 静态核对）

### 9.2 数据库验收（隔离副本执行，aerps 只做迁移与只读核验）

- 28+1 张表存在、索引/约束与 spec 一致（information_schema 核对清单）
- 生成列+唯一索引行为实测：L8o 插两条 ACTIVE 同工时 → 第二条被拒；L4/L10 process_key 生成列
- CHECK 生效实测（方向联动、金额非负、两列互斥）
- 菜单：两棵目录树、按钮齐全、admin 角色可见

### 9.3 运行时验收

- 组织：建根→子组织→移动→版本冲突拒绝→闭包完整
- 人员：建档（工号自动）→ 用工关系（E1~E4）→ 任职 → 异动审批执行
- 劳务：供应商映射（准入拒/放）→ 费率审批 → 个人结算确认（占用）→ 红冲（整单释放/部分不释放）→ 供应商结算分摊校验
- 集成：结算确认后台账行+outbox 生成；MES 消费任务回写 production_order 两列；重复事件不重复记账；CLOSED 工单被拦截留痕

---

## 十、三态声明与风险

- 三态纪律：本 spec 为设计产物；DDL"已生成"≠"已执行"≠"已验证"；实现完成后按 §9 分级报告，不合并三态
- 风险与对策：
  1. 生成列+唯一索引组合行为需在目标 MySQL 实测（本机 9.7.1；若目标环境低于 8.0.16，CHECK 失效需应用层兜底）
  2. 菜单/权限 ID 冲突已规避（自增 ID + perm 幂等）；不执行生成包的 3200–3399 固定 ID 脚本
  3. HMAC 密钥未配置时证件号写入拒绝（fail-fast），上线前必须配置
  4. 单公司配置模式下 company_id 恒 1；未来引入公司主档需替换 HrmCompanyContext 实现并迁移数据
  5. 供应商结算管理费"价外加"为 V1 冻结口径，改口径须走新决策与版本化数据迁移
  6. Outbox 消费端与 HRM 仅有表级契约（JSON schemaVersion），字段变更必须升版本并双端兼容

---

## 十一、升级点（记录，不在本期实现）

1. sys_user/公司主档就绪后：HrmCompanyContext 切换登录用户公司
2. 账号关联：hr_employee 增加 sys_user 绑定（用户后续单独处理）
3. MES 报工审核流：production_work_report 增 audit_status 后，结算参与条件收紧为 AUDITED
4. 供应商结算成本进工单台账：按主单来源类型扩展
5. 组织变更领域事件（C09 解冻）
