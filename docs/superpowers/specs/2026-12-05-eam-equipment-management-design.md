# 设备管理系统（EAM）设计与资产点检维修迁移合并

- 日期：2026-12-05
- 状态：设计已确认，待撰写实施计划
- 关联代码包：`bory-ui-equipment-module`（若依适配版 UI）、`equipment-management-ui`（独立工业风 UI）、`gemini-code-*.java`（RuoYi 风格服务示例）、`eam_schema_init.sql`（5 张 eam 表 DDL）

## 1. 背景与目标

### 1.1 背景

- 资产模块已有成熟的**模板化点检**（项目库 → 模板 → 执行记录明细，异常可转报修）和**维修工单**（状态机 + 备件领料联动库存 + 成本核算），但入口分散在「资产管理」下，与固定资产台账混在一起。
- 新交付的 EAM（设备全生命周期管理）代码包提供了设备工作台、设备档案、维修、巡检、保养、校准、统计的页面与简化模型，设备档案独立于固定资产，存在"两张设备表、两套维修点检"的风险。
- 固定资产分类已升级为国标 5 级树，根节点 `B` 即「设备」门类（B01 信息化设备 … B14 汽车制造专用设备），具备按分类子树圈定设备范围的基础。

### 1.2 目标

1. 新增独立的「设备管理」模块，承载设备档案、点检、维修、保养、校准、工作台、统计 7 项能力。
2. 把资产模块的点检与维修**整体迁移**到设备管理，复用现有成熟引擎，不降级功能。
3. 设备档案必须引用固定资产（B 设备门类子树），一资产一设备，字段快照、编码沿用。
4. 点检/维修/保养/校准统一以**设备档案**为操作对象，形成设备运营闭环。

### 1.3 已确认决策

| # | 决策 | 结论 |
|---|---|---|
| 1 | 点检/维修合并深度 | 复用现有模板化点检与备件联动维修引擎，整体迁入设备管理 |
| 2 | 迁移范围 | B 设备门类全部资产（含信息化设备、仪器仪表）纳入；资产模块下线点检/维修菜单 |
| 3 | 设备与资产绑定 | 设备必须引用已建档固定资产，按分类树筛选；字段快照；设备编码默认=资产编号 |
| 4 | 业务操作对象 | 点检/维修/保养/校准挂设备档案；提供「从固定资产引入」批量入口 |
| 5 | 交付范围 | 一期全量交付 7 个页面与后端能力 |
| 6 | 旧表与历史数据 | 旧表 `asset_inspection_*`/`asset_repair_*` 保留，历史数据零迁移，仅代码迁移 |
| 7 | 设备档案表 | 新建 `eam_equipment`，`asset_equipment_info` 保留为资产侧技术参数扩展 |
| 8 | 模块落地 | 新建 Maven 模块 `bory-eam`，包 `com.bory.eam`，REST `/eam`，权限 `eam:*` |

## 2. 范围

### 2.1 本期范围

- 后端：`bory-eam` 模块（设备档案、保养、校准、工作台、统计）+ 点检/维修代码从 `bory-asset` 迁入；`bory-admin` 新增 `controller/eam` 控制器。
- 数据：新增 `eam_equipment`、`eam_maintenance_task`、`eam_calibration_record`；`asset_repair_record` 追加时间轴与故障类型列；字典与编码规则种子；菜单迁移 SQL。
- 前端（bory-ui 独立仓库）：新增 `views/eam/*` 7 个页面与 API/类型；删除资产模块点检/维修页面与 API。
- 测试：后端单测/集成测试、构建与启动冒烟、前端构建与手工冒烟。

### 2.2 不在本期范围

- 真实 OEE 计算（需生产节拍/产量数据；本期以设备完好率趋势替代并明确标注）。
- 备件库存策略、采购补货联动（沿用现有领料能力，不扩展）。
- 移动端/PDA 点检、扫码报修。
- 资产折旧、报废、转固逻辑改动（仅读取资产状态；报废校验不反向依赖）。
- 历史点检/维修数据迁移（记录保留在原表，设备详情可追溯）。

## 3. 总体架构

### 3.1 模块与依赖

```
bory-eam (com.bory.eam)
  ├── 依赖 bory-common / bory-system（编码引擎）/ bory-md（物料、地点）
  ├── 依赖 bory-inventory（维修备件领料草稿）
  └── 依赖 bory-asset（资产/分类/设备扩展只读）
```

- 依赖方向：`eam → asset → md → system → common`，`eam → inventory`。asset 不反向依赖 eam。
- 根 `pom.xml`：`dependencyManagement` 注册 `bory-eam`；`bory-admin/pom.xml` 引入。
- `bory-admin` 的 `@MapperScan` 增加 `com.bory.eam.mapper`。
- Mapper XML：`bory-eam/src/main/resources/mapper/eam/*.xml`（全局 `classpath*:mapper/**/*Mapper.xml` 自动加载）。
- 控制器：`bory-admin/src/main/java/com/bory/web/controller/eam/`。

### 3.2 包结构（沿用仓库单域布局）

```
com.bory.eam
├── domain/            # EamEquipment、EamMaintenanceTask、EamCalibrationRecord、
│                      # 迁移的 AssetInspection*/AssetRepair* 实体
├── domain/dto/        # 迁移的 7 个 DTO + 设备引入/保养/校准 DTO
├── domain/vo/         # 统计/详情/成本等 VO
├── mapper/            # 统一 Mapper 包（含迁移的点检/维修 Mapper）
├── service/           # IEam*Service + 迁移的 IAssetInspection*/IAssetRepair*Service
├── service/impl/
└── task/              # 如后续需要定时任务（本期校准状态为查询时计算，无新增任务）
```

### 3.3 代码迁移清单（bory-asset → bory-eam）

| 类别 | 文件 |
|---|---|
| 点检实体 | `AssetInspectionItem`、`AssetInspectionTemplate`、`AssetInspectionTemplateItem`、`AssetInspectionRecord`、`AssetInspectionRecordDetail` |
| 点检 DTO | `AssetInspectionTemplateBundleDTO`、`AssetInspectionRecordBundleDTO`（执行表单由前端组装为 RecordBundleDTO，后端无独立 ExecuteForm） |
| 点检 Mapper/Service | 5 个 Mapper + `IAssetInspectionItemService`、`IAssetInspectionTemplateService`、`IAssetInspectionRecordService` + Impl |
| 维修实体 | `AssetRepairRecord`、`AssetRepairPart` |
| 维修 DTO/VO | `AssetRepairCreateDTO`、`AssetRepairCompleteDTO`、`AssetRepairUnrepairableDTO`、`AssetRepairPartSaveDTO`、`AssetRepairPartVO`、`AssetRepairCostVO` |
| 维修 Mapper/Service | `AssetRepairRecordMapper`(+XML)、`AssetRepairPartMapper`(+XML)、`IAssetRepairService`、`IAssetRepairPartService` + Impl |
| 测试 | 相关单测/集成测试同步迁移到 `bory-eam`/`bory-admin` 对应包 |

约束：

- **保留实体类名与 `@TableName`**（仍映射 `asset_inspection_*`、`asset_repair_*`），不改表名、不改历史数据；模块归属通过包名、REST、权限体现。
- 维修备件服务依赖 `com.bory.inv`、`com.bory.material`、`com.bory.site`，迁移后由 `bory-eam` 依赖对应模块。
- 维修服务直接使用 `AssetInfoMapper` 更新资产状态（现有逻辑保留），迁移后 `bory-eam` 依赖 `bory-asset`。
- 已核实：点检/维修代码仅被各自 Controller 引用，资产核心流程不依赖，可安全迁出。

### 3.4 REST 接口

| 模块 | 路径 | 说明 |
|---|---|---|
| 设备档案 | `/eam/equipment` | list/{id}/POST/PUT/DELETE/export |
| 设备引入 | `/eam/equipment/import-candidates`、`/eam/equipment/import`、`/eam/equipment/{id}/sync-asset` | 可引入资产查询、批量引入、同步快照 |
| 点检 | `/eam/inspection/item/**`、`/eam/inspection/template/**`、`/eam/inspection/record/**` | 沿用现有后端结构，仅前缀变更 |
| 维修 | `/eam/repair/**` | 沿用现有维修 API（list/detail/cost/part/add/start/complete/unrepairable） |
| 保养 | `/eam/maintenance/**` | list/{id}/POST/PUT/DELETE/start/complete |
| 校准 | `/eam/calibration/**` | list/{id}/POST/PUT/DELETE/renew |
| 工作台 | `/eam/dashboard/summary` | KPI + 趋势 + 车间统计 + 待办 |
| 统计 | `/eam/statistics/summary` | MTBF/MTTR、停机原因、车间维度、保养完成率、校准分布 |

### 3.5 权限标识

- `eam:equipment:list|query|add|edit|remove|export|import|sync`
- `eam:inspectionItem:list|query|add|edit|remove`
- `eam:inspectionTemplate:list|query|add|edit|remove`
- `eam:inspectionRecord:list|query|add|edit|remove`
- `eam:repair:list|query|add|start|complete|unrepairable|part`
- `eam:maintenance:list|query|add|edit|remove|start|complete`
- `eam:calibration:list|query|add|edit|remove|renew`
- `eam:dashboard:view`、`eam:statistics:view`

### 3.6 前端边界（bory-ui 独立仓库）

- 新增：`src/views/eam/{dashboard,archive,repair,inspection,maintenance,calibration,statistics}`、`src/api/eam/*`、`src/types/api/eam/*`。
- 以 `bory-ui-equipment-module` 为基线替换 mock 为真实接口；图表复用已有 `echarts`；保留工业紧凑风（2px 圆角、小表格、紧凑间距）。
- 设备档案抽屉：删除自由文本"设备类别"，改为资产分类树筛选 + 资产引入；资产来源字段只读 + "同步快照"。
- 点检/维修页基于现有资产页面改造（设备选择器 + 真实接口 + 字段对齐）。现有 bory-ui 点检页调用 `/asset/inspect-template`、`/asset/inspect-record`，与后端实际 `/asset/inspection/**` 不一致，本次按真实后端重建。
- 删除：`views/asset/inspection`、`views/asset/repair`、`api/asset/inspection.ts`、`api/asset/repair.ts` 及对应类型文件。
- 菜单动态下发，无需修改静态路由。

## 4. 数据模型

### 4.1 通用规范

- 主键：`BIGINT`，MyBatis-Plus `IdType.ASSIGN_ID`（雪花）。
- 多组织：`company_id`、`factory_id`、`plant_code`。
- 审计：`create_by/create_time/update_by/update_time/update_by_name`；`BaseEntity` + `BoryMetaObjectHandler`。
- 逻辑删除：`is_deleted tinyint(0/1)` + `active_flag` 虚拟生成列（`IF(is_deleted=0,1,NULL)`），唯一索引带 `active_flag`。
- 乐观锁：`version int`，`@Version` + `OptimisticLockUtils`。
- 字符集：`utf8mb4_unicode_ci`。

### 4.2 `eam_equipment` 设备档案

| 字段 | 类型 | 说明 |
|---|---|---|
| id | bigint PK | 雪花 |
| company_id / factory_id / plant_code | bigint / bigint / varchar(32) | 组织 |
| asset_id | bigint NOT NULL | 关联 `asset_info.id`，一资产一设备 |
| equip_code | varchar(64) NOT NULL | 设备编码=引入时资产编号快照 |
| asset_name | varchar(128) NOT NULL | 资产名称快照 |
| category_id / category_code / category_name | bigint / varchar(64) / varchar(128) | 固定资产分类快照 |
| model_spec / manufacturer / serial_no | varchar | 规格/厂商/序列号快照 |
| unit | varchar(32) | 计量单位快照 |
| enable_date | date | 启用日期快照（优先 `asset_equipment_info.commission_date`，否则 `asset_info.enable_date`，为空再回退 `purchase_date`） |
| asset_value | decimal(14,2) | 资产原值快照 |
| workshop / line_name | varchar(100) | 所属车间/产线工位（EAM 运营字段） |
| responsible_person | varchar(64) | 责任人（默认取资产保管人） |
| status | varchar(32) NOT NULL DEFAULT 'RUNNING' | RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED |
| remark | varchar(500) | 备注 |
| 审计/逻辑删除/乐观锁 | | 通用规范 |

索引：

- `UNIQUE KEY uk_equip_asset_active (asset_id, active_flag)`
- `UNIQUE KEY uk_equip_code_active (equip_code, active_flag)`
- `KEY idx_equip_category (category_id)`
- `KEY idx_equip_workshop_status (workshop, status)`

快照来源优先级：

1. 资产主档 `asset_info`：编码、名称、规格、品牌→厂商、序列号、启用日期、原值、单位、分类、保管人、部门/地点。
2. 若存在 `asset_equipment_info`（资产侧生产设备扩展）：规格型号、厂商、序列号、投产日期（`commission_date`）优先取扩展值。

### 4.3 `eam_maintenance_task` 保养任务

| 字段 | 类型 | 说明 |
|---|---|---|
| id | bigint PK | 雪花 |
| company_id / factory_id / plant_code | | 组织 |
| task_no | varchar(64) NOT NULL | 编码引擎 `EAM_MAINTENANCE`（PM+yyyyMM+5 位流水，按月重置） |
| equip_id | bigint NOT NULL | `eam_equipment.id` |
| equip_code / equip_name | varchar | 设备快照 |
| level | varchar(32) NOT NULL | 一级保养/二级保养/年度大修（字典） |
| plan_date | date NOT NULL | 计划保养日期 |
| actual_finish_time | datetime | 实际完工时间 |
| executor | varchar(64) | 执行人 |
| status | varchar(32) NOT NULL DEFAULT 'SCHEDULED' | SCHEDULED/EXECUTING/COMPLETED；OVERDUE 不落库，按 `plan_date < 今天 且未完工` 实时计算 |
| work_hours | decimal(6,2) DEFAULT 0 | 工时（小时） |
| checklist_summary | varchar(1000) | 作业标准与项目清单 |
| remark | varchar(500) | 备注 |
| 审计/逻辑删除/乐观锁 | | 通用规范 |

索引：`uk_task_no_active (task_no, active_flag)`、`idx_task_equip_plan (equip_id, plan_date)`、`idx_task_status (status)`。

流转规则：

- 新建 → SCHEDULED；开始执行（SCHEDULED→EXECUTING，设备状态→MAINTENANCE）；完工（EXECUTING→COMPLETED，写实际工时/完工时间，设备状态→RUNNING）。
- 仅 SCHEDULED 可删除；已完成不可改计划日期。
- 逾期：`plan_date < 今天` 且 `status <> COMPLETED`，查询与工作台实时计算。

### 4.4 `eam_calibration_record` 校准台账

| 字段 | 类型 | 说明 |
|---|---|---|
| id | bigint PK | 雪花 |
| company_id / factory_id / plant_code | | 组织 |
| equip_id | bigint NOT NULL | `eam_equipment.id`，一设备一条有效台账 |
| equip_code / equip_name | varchar | 设备快照 |
| cert_no | varchar(64) NOT NULL | 校准证书编号（外部机构证书号，手填） |
| accuracy_class | varchar(64) | 精度等级/允许误差 |
| calibration_cycle_months | int NOT NULL DEFAULT 12 | 校准周期（月） |
| last_cal_date | date NOT NULL | 上次校准日期 |
| next_cal_date | date NOT NULL | 下次到期日期（保存时按上次+周期计算） |
| agency | varchar(128) | 校准/检定机构 |
| remark | varchar(500) | 备注 |
| 审计/逻辑删除/乐观锁 | | 通用规范 |

索引：`uk_cal_equip_active (equip_id, active_flag)`、`idx_cal_next_date (next_cal_date)`。

状态（**不落库**，查询时按 `next_cal_date` 计算）：

- `EXPIRED`：`next_cal_date < 今天`
- `EXPIRING_SOON`：`next_cal_date` 在今天与 30 天内
- `VALID`：其余

续期：更新 `last_cal_date`/`next_cal_date`/`cert_no`/`agency`，重算展示状态。

### 4.5 旧表增量变更（`asset_repair_record`，全部可空追加）

| 列 | 类型 | 说明 |
|---|---|---|
| fault_type | varchar(64) NULL | 故障类型（字典 `erp_eam_fault_type`） |
| start_time | datetime NULL | 开始维修时间（开始维修时写） |
| downtime_minutes | int NOT NULL DEFAULT 0 | 停机分钟（完结时=completed_time-start_time） |

- 完工时间复用既有 `completed_time` 列，不新增 `finish_time`。

- 报修时间复用 `create_time`。
- 点检记录不新增字段：自动生成的维修单通过 `source_type='INSPECTION'` + `source_id=点检记录ID` 反查关联。

### 4.6 字典

| 字典类型 | 项 |
|---|---|
| `erp_eam_equipment_status` | RUNNING 正常运行 / STANDBY 待机停用 / REPAIRING 故障维修 / MAINTENANCE 计划保养 / SCRAPPED 已报废 |
| `erp_eam_maintenance_level` | LEVEL_1 一级保养 / LEVEL_2 二级保养 / OVERHAUL 年度大修 |
| `erp_eam_fault_type` | MECHANICAL 机械 / ELECTRICAL 电气 / HYDRAULIC 液压 / PNEUMATIC 气动 / SOFTWARE 软件 / OTHER 其他 |

点检/维修状态沿用 `erp_asset_repair_status`、`erp_asset_repair_source`、`erp_asset_inspection_*` 现有字典，不改类型名。

### 4.7 编码规则（业务编码引擎）

| 规则编码 | 格式 | 使用方 |
|---|---|---|
| `EAM_MAINTENANCE` | PM + yyyyMM + 5 位流水，按月重置 | 保养任务号 |
| `EAM_INSPECTION` | INSP + yyyyMM + 5 位流水，按月重置 | 点检单号（服务端生成，前端不再手填） |

- 设备编码不另发号，= 资产编号快照。
- 维修单号沿用现有 `ASSET_REPAIR` 规则，保持历史连续性。

## 5. 功能设计

### 5.1 设备档案 `/eam/archive`

- 列表：设备编号、名称、分类（树路径）、规格型号、车间、产线、责任人、状态；查询条件：编号/名称、分类树、车间、状态。
- 从固定资产引入（核心）：
  - 入口按钮「引入设备」，弹窗左侧分类树（限 `B` 设备门类子树）、右侧可引入资产列表（资产编号/名称/分类/原值/保管人/部门），支持关键字与多选。
  - 可引入条件：分类在 B 子树内、未引入设备、`asset_status <> SCRAPPED`（报废资产不可引入）。
  - 提交批量建档：逐条生成 `eam_equipment`，快照字段落库，设备状态由资产状态映射（IN_USE→RUNNING / IDLE→STANDBY / REPAIRING→REPAIRING / 其余→RUNNING）；重复资产跳过并返回成功/跳过明细。
- 编辑：运营字段可改；资产来源字段只读；提供「同步资产快照」（只刷新资产来源字段与分类，不动运营字段）。
- 删除：逻辑删除；存在未完结维修工单或未完成保养任务时拒绝。
- 状态修改：报废需二次确认且校验资产已报废（`asset_status='SCRAPPED'`）；其他状态由业务联动写入，不鼓励手工改。
- 详情抽屉：资产信息（只读）、运营信息、关联业务 Tab（点检记录/维修工单/保养任务/校准记录最近记录 + 跳转）。
- 导出：Excel（沿用 RuoYi Excel 注解）。

### 5.2 点检管理 `/eam/inspection`

- Tab1 模板：沿用现有模板/项目能力，字段不变（模板编码/名称/业务类型/点检类型/版本/状态/明细项/标准值覆盖/必检）。
- Tab2 记录：
  - 查询：点检单号、设备编号/名称、点检结果、执行日期区间。
  - 执行点检抽屉：
    1. 选择设备（按编号/名称搜索，仅非报废设备；显示编号-名称-车间）。
    2. 按设备关联资产的 `assetCategory`（资产大类）映射点检业务类型（EQUIPMENT→EQUIPMENT、COMPUTER→COMPUTER、SERVER→SERVER、CAMERA→SURVEILLANCE、GENERAL/未知→EQUIPMENT），筛选启用模板。
    3. 逐项录入：数值型（上下限判定）、布尔型、异常描述（异常项必填）。
    4. 提交：服务端生成 `EAM_INSPECTION` 单号；写入 `businessType`（映射结果）、`businessId=eam_equipment.id`、`assetId`、`inspectorId=当前用户`、模板版本快照、明细快照；`inspectionResult` 按异常项判定。
  - **异常自动转报修**：`ABNORMAL` 时自动创建维修工单（`sourceType='INSPECTION'`、`sourceId=点检记录ID`、`faultDesc`=异常项汇总、`repairStatus='PENDING'`、不指定维修人）；同一记录重复提交不得重复生成（幂等校验 source 唯一）。
  - 详情：主记录 + 逐项结论 + 关联维修单号（按 source 反查）。
- 历史记录（迁移前数据）照常可查：`assetId` 关联的设备存在时展示设备信息，否则展示资产快照。

### 5.3 维修管理 `/eam/repair`

- 完整保留现有能力：手工报修、开始维修、完结（处理方案/其他费用）、无法修复、备件登记生成领料草稿、成本抽屉、详情。
- 页面改造：报修对象改为设备选择器（`equipId` → 服务端解析 `assetId`；接口仍以 `assetId` 入参，保持兼容）。
- 增强：
  - 报修弹窗增加故障类型（`erp_eam_fault_type`，可空）。
  - 开始维修写 `start_time`；完结写既有 `completed_time`、`downtime_minutes=分钟(completed_time-start_time)`。
  - 列表/详情展示时间轴（报修=create_time、开始、完工）与停机分钟。
  - 查询支持设备编号（=资产编号）、车间（联设备档案）。
- 状态机不变：PENDING→REPAIRING→COMPLETED / UNREPAIRABLE；状态联动按第 6 节。

### 5.4 保养管理 `/eam/maintenance`

- 列表：任务号、设备、级别、计划日期、执行人、状态（含"已逾期"标签）、工时、完工时间；按设备/级别/状态/计划日期区间查询。
- 新建/编辑：设备（非报废）、级别、计划日期、执行人、标准工时、作业清单。
- 操作：开始执行、完工（填实际工时/完工时间/备注）、删除（仅 SCHEDULED）。
- 逾期：查询时计算，不落库；工作台统计逾期数。

### 5.5 校准管理 `/eam/calibration`

- 列表：设备、证书号、精度等级、周期（月）、上次/下次校准、机构、状态（有效/临期/超期）；查询：设备、状态、到期区间。
- 新建：设备选择器默认过滤 `B08 仪器仪表`、`B09 计量标准器具及量具、衡器` 子树，可切换"全部设备"；上次校准日期 + 周期自动算下次。
- 续期：更新证书号/上次日期/机构，重算下次与状态。
- 同设备仅一条有效台账（唯一键）；证书号在有效记录内唯一。

### 5.6 工作台 `/eam/dashboard`

- KPI：设备总数、运行数、待机数、维修中、保养中、完好率（=(总数-维修中-保养中-报废)/总数×100，保留 1 位小数）、MTBF（小时）、MTTR（分钟）、校准临期+超期数、逾期保养数。
- 图表：近 6 个月「故障次数（柱）」+「完好率（线）」；**OEE 需生产数据，本期不展示 OEE**。
- 表格：车间完好率排行；待处理维修工单（PENDING/REPAIRING 前 10）；逾期保养任务前 10。

### 5.7 设备统计 `/eam/statistics`

- 指标口径：
  - MTBF = 统计期内累计运行时长（设备 `enable_date`/统计起点至今天，扣除停机）÷ 故障次数；无工时数据时以「统计期小时数 × 在用设备数」近似并在页面注明口径。
  - MTTR = 累计停机分钟 ÷ 故障次数（基于维修时间轴，仅统计已完结工单）。
  - 完好率 = 当前非维修/非保养/非报废设备 ÷ 总数。
- 维度：停机原因分布（`fault_type`）、车间维度（设备数/故障次数/停机分钟/完好率）、保养完成率（按月）、校准到期分布。
- 时间范围：默认近 12 个月，支持自定义区间。

## 6. 状态与联动规则

| 事件 | 资产状态 | 设备状态 |
|---|---|---|
| 设备引入 | 不变 | 由资产状态映射（IN_USE→RUNNING / IDLE→STANDBY / REPAIRING→REPAIRING / 其余→RUNNING；SCRAPPED 不可引入） |
| 维修开始 | → REPAIRING（现有逻辑保留） | → REPAIRING |
| 维修完结 | → IN_USE/IDLE（现有逻辑保留） | → RUNNING/STANDBY（随资产结果） |
| 标记无法修复 | 保持 REPAIRING | 保持 REPAIRING |
| 保养开始执行 | 不变 | → MAINTENANCE |
| 保养完工 | 不变 | → RUNNING |
| 点检异常自动报修 | 不变 | 不变（生成 PENDING 维修单） |
| 设备报废 | 不变（校验资产已报废） | → SCRAPPED |

约束：

- 资产状态是财务/使用口径，设备状态是运营口径；两边只在维修/报废场景联动。
- 已报废设备禁止新建点检/维修/保养/校准，列表与详情标注。
- 删除设备前校验未完结业务。

## 7. 菜单、权限与数据迁移

### 7.1 菜单迁移（幂等 SQL，不硬编码 menu_id）

1. 新建一级目录「设备管理」（`path='eam'`，icon `tool`）。
2. 新增二级菜单：设备工作台、设备档案、维修管理、点检管理、保养管理、校准管理、设备统计；组件路径 `eam/<module>/index`。
3. 新增按钮权限（见 3.5）。
4. 资产原有点检/维修菜单**原地迁移**：
   - 按 `perms LIKE 'asset:inspection%'` / `perms LIKE 'asset:repair%'` 定位菜单行；
   - `UPDATE`：`parent_id`=设备管理目录、`path/component` 改为 eam 路径、`perms` 改为 `eam:*`、`menu_name` 保持；
   - `sys_role_menu` 按 menu_id 关联，角色授权不丢失。
5. 兜底：若目标环境不存在原点检/维修菜单，按名称/路径 `NOT EXISTS` 守卫插入，保证脚本可重复执行。
6. 回滚 SQL：随脚本提供（还原 `parent_id/path/component/perms`）。

### 7.2 数据初始化

- `eam_equipment` 初始为空；上线后通过「从固定资产引入」按分类批量引入，或执行可选的 `03_eam_initial_import.sql`（按 B 子树全量插入，幂等跳过已存在）。
- 历史点检/维修数据零迁移；设备详情按 `asset_id` 追溯历史记录。

### 7.3 脚本清单

| 文件 | 内容 |
|---|---|
| `sql/eam/01_eam_ddl.sql` | 3 张新表 + `asset_repair_record` 增量列 |
| `sql/eam/02_eam_menu_permission.sql` | 菜单/按钮/字典/编码规则种子/回滚语句 |
| `sql/eam/03_eam_initial_import.sql` | 可选：存量 B 门类资产批量初始化（幂等） |

## 8. 异常与边界

- 引入设备：资产不存在/已引入/分类不在 B 子树/已报废 → 单条跳过并返回原因；整批不因单条失败回滚（部分成功语义）。
- 设备编辑：修改资产来源字段被忽略（只读）；同步快照时资产已报废 → 设备状态提示，不自动置报废（需手工二次确认）。
- 维修：备件领料依赖库存服务，库存失败时工单状态不变、返回明确错误；点检自动报修与维修完结幂等。
- 保养：计划日期早于今天仍可新建（直接显示逾期）；完工时间必填且不早于开始时间。
- 校准：周期必须 ≥1 个月；下次日期=上次+周期（月末对齐规则：按 LocalDate.plusMonths，保留日）；同设备重复新建 → 提示走续期。
- 统计：无数据时返回 0 而非 null；MTBF 除零保护。

## 9. 测试与验收

### 9.1 后端测试

| 用例 | 断言 |
|---|---|
| 设备引入-必选资产 | 未选资产/资产不存在 → 拒绝 |
| 设备引入-分类范围 | 分类不在 B 子树 → 跳过并返回原因 |
| 设备引入-重复 | 已引入资产 → 跳过 |
| 设备引入-快照 | 编码=资产编号、分类/原值/保管人正确 |
| 设备删除-业务校验 | 存在未完结维修/保养 → 拒绝 |
| 维修时间轴 | 开始写 start_time，完结写 completed_time 与停机分钟 |
| 维修状态联动 | 开始→设备 REPAIRING；完结→RUNNING/STANDBY；无法修复保持 |
| 保养状态机 | SCHEDULED→EXECUTING→COMPLETED；设备状态联动；逾期计算 |
| 校准状态 | VALID/EXPIRING_SOON/EXPIRED 边界（29/30/31 天）；续期重算 |
| 点检自动报修 | ABNORMAL → 生成 1 条 PENDING 工单，source=INSPECTION；重复提交不重复生成 |
| 统计口径 | 构造工单数据断言 MTBF/MTTR/完好率 |

### 9.2 构建与冒烟

- 全量 `mvn` 编译（单进程构建，规避同仓库并行构建假死；必要时显式 `JAVA_HOME`）。
- 后端启动冒烟（8081 端口闭环：启动、健康检查、kill）。
- 前端 `npm run build` / `vue-tsc` 通过。
- 手工冒烟：菜单可见、从固定资产引入、点检执行并自动报修、维修流转与备件、保养完工、校准续期、工作台与统计数据正确。

### 9.3 验收清单

- [ ] 设备管理 7 个菜单可见且权限生效。
- [ ] 资产模块点检/维修菜单、页面、API 已下线。
- [ ] 设备档案必须引用 B 门类固定资产，重复引入被跳过。
- [ ] 点检异常自动生成维修单，来源与关联可追溯。
- [ ] 维修/保养/报废状态联动正确。
- [ ] 校准临期/超期计算正确，工作台预警数量一致。
- [ ] 历史点检/维修记录仍可查询。

## 10. 风险与回滚

| 风险 | 缓解 |
|---|---|
| 菜单原地迁移误伤 | 执行前备份 `sys_menu`/`sys_role_menu`；SQL 附回滚；先事务/演练库验证 |
| 代码迁移遗漏引用 | 迁移后全量编译 + 启动冒烟 + 全局检索旧包引用 |
| 点检页面重建引入回归 | 按真实后端接口逐项核对；执行抽屉与自动报修重点回归 |
| 旧表追加列影响现有维修 | 仅追加可空列，现有 SQL 使用 `SELECT *` 映射不受影响；回滚不删列 |
| 历史记录与设备关联缺失 | 设备未引入时列表展示资产快照；引入后自动追溯 |
| 并行构建假死 | 单进程构建，构建前检查遗留 mvn/脚本进程 |

## 11. 交付物

- 后端：`bory-eam` 模块、`bory-admin` 控制器、根 pom/启动类/Mapper 扫描调整、SQL 脚本、测试。
- 前端（bory-ui）：`views/eam/*`、`api/eam/*`、`types/api/eam/*`；删除资产点检/维修页面与 API。
- 文档：本 spec + 实施计划；必要时补充 `docs/eam/` 字段字典与接入说明。
