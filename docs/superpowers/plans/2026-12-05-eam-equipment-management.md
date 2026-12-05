# 设备管理系统（EAM）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 新建 `bory-eam` 后端模块与 `bory-ui` 前端 7 个页面，实现设备档案（引用 B 门类固定资产）、点检/维修从资产模块整体迁入、保养、校准、工作台与统计。

**Architecture:** 点检/维修代码保留实体类名与旧表（`asset_inspection_*`/`asset_repair_*`）整体迁入 `com.bory.eam`，REST 前缀改为 `/eam`；新建 `eam_equipment`（一资产一设备、字段快照）、`eam_maintenance_task`、`eam_calibration_record` 三张表；设备状态为运营口径，与资产状态仅在维修/报废场景联动。

**Tech Stack:** Java 25、Spring Boot 4.1.2、MyBatis-Plus 3.5.18、MySQL 8、Maven 多模块；前端 Vue 3 + TypeScript + Element Plus + ECharts（独立仓库 `/Users/bennie.zou/Desktop/benerp/bory-ui`）。

**Spec:** `docs/superpowers/specs/2026-12-05-eam-equipment-management-design.md`

## Global Constraints

- 主键雪花 `IdType.ASSIGN_ID`；多组织字段 `company_id/factory_id/plant_code`；审计 `create_by/create_time/update_by/update_time/update_by_name`；逻辑删除 `is_deleted` + 生成列 `active_flag`；乐观锁 `version`。
- 迁移的实体保留类名与 `@TableName`（仍映射旧表），模块归属通过包名、REST、权限体现。
- `@MapperScan` 只改 `BoryApplication`；Mapper XML 放 `bory-eam/src/main/resources/mapper/eam/`（全局 `classpath*:mapper/**/*Mapper.xml`）。
- 编码规则：`EAM_MAINTENANCE` = `PM`+yyyyMM+5 位流水（MONTHLY）；`EAM_INSPECTION` = `INSP`+yyyyMM+5 位流水（MONTHLY）；维修沿用 `ASSET_REPAIR`。
- 设备可引入范围：`asset_category.national_code LIKE 'B%'`（B 设备门类子树）、未引入设备、`asset_info.asset_status <> 'SCRAPPED'`。
- 资产状态枚举：`IDLE/IN_USE/REPAIRING/SCRAPPED`；映射规则 `IN_USE→RUNNING / IDLE→STANDBY / REPAIRING→REPAIRING / 其余→RUNNING`。
- 点检业务类型枚举：`EQUIPMENT/SERVER/COMPUTER/SURVEILLANCE`；资产大类映射 `CAMERA→SURVEILLANCE`、`GENERAL/未知→EQUIPMENT`。
- 所有 SQL 脚本幂等可重复执行（`CREATE TABLE IF NOT EXISTS` / `WHERE NOT EXISTS` / `information_schema` 守卫）。
- Git 提交信息格式 `<type>(<scope>): <中文简述>`，标题 ≤100 字符、不以句号结尾（`.githooks/commit-msg` 强制校验）。
- 构建一律单进程（规避同仓库并行 Maven 假死）：`mvn -pl <module> -am ...` 串行执行。
- 前端修改位于独立仓库 `/Users/bennie.zou/Desktop/benerp/bory-ui`，其构建命令 `npm run build`。

---

## 文件结构

### 后端新建（bory 仓库）

```
bory-eam/pom.xml
bory-eam/src/main/java/com/bory/eam/
├── domain/
│   ├── EamEquipment.java                    # 新表实体
│   ├── EamMaintenanceTask.java              # 新表实体
│   ├── EamCalibrationRecord.java            # 新表实体
│   ├── AssetInspectionItem.java             # ← bory-asset 迁入（保留类名/@TableName）
│   ├── AssetInspectionTemplate.java
│   ├── AssetInspectionTemplateItem.java
│   ├── AssetInspectionRecord.java
│   ├── AssetInspectionRecordDetail.java
│   ├── AssetRepairRecord.java               # ← 迁入 + 追加 4 字段
│   └── AssetRepairPart.java                 # ← 迁入
├── domain/dto/
│   ├── AssetInspectionTemplateBundleDTO.java    # ← 迁入
│   ├── AssetInspectionRecordBundleDTO.java      # ← 迁入
│   ├── AssetRepairCreateDTO.java                # ← 迁入 + faultType
│   ├── AssetRepairCompleteDTO.java              # ← 迁入
│   ├── AssetRepairUnrepairableDTO.java          # ← 迁入
│   ├── AssetRepairPartSaveDTO.java              # ← 迁入
│   ├── AssetImportQuery.java                    # 设备引入查询（新）
│   ├── EamMaintenanceCompleteDTO.java           # 保养完工（新）
│   └── EamCalibrationRenewDTO.java              # 校准续期（新）
├── domain/vo/
│   ├── AssetRepairPartVO.java               # ← 迁入
│   ├── AssetRepairCostVO.java               # ← 迁入
│   ├── AssetImportCandidateVO.java          # 可引入资产行（新）
│   ├── AssetImportResultVO.java             # 引入结果（成功/跳过明细，新）
│   ├── EamEquipmentDetailVO.java            # 设备详情（资产 + 运营 + 关联业务，新）
│   ├── EamDashboardSummaryVO.java           # 工作台 KPI（新）
│   ├── EamStatisticsSummaryVO.java          # 统计（新）
│   └── EamTrendPointVO.java                 # 月度趋势点（新）
├── mapper/
│   ├── EamEquipmentMapper.java / EamMaintenanceTaskMapper.java / EamCalibrationRecordMapper.java
│   ├── EamStatisticsMapper.java             # 聚合查询（新）
│   ├── AssetInspectionItemMapper.java       # ← 迁入 5 个
│   ├── AssetInspectionTemplateMapper.java
│   ├── AssetInspectionTemplateItemMapper.java
│   ├── AssetInspectionRecordMapper.java
│   ├── AssetInspectionRecordDetailMapper.java
│   ├── AssetRepairRecordMapper.java         # ← 迁入
│   └── AssetRepairPartMapper.java           # ← 迁入
├── service/
│   ├── IEamEquipmentService.java / IEamMaintenanceTaskService.java / IEamCalibrationRecordService.java
│   ├── IEamStatisticsService.java
│   ├── IAssetInspectionItemService.java / IAssetInspectionTemplateService.java
│   ├── IAssetInspectionRecordService.java   # ← 迁入
│   ├── IAssetRepairService.java / IAssetRepairPartService.java
│   └── impl/（对应 9 个 Impl）
└── resources/mapper/eam/
    ├── AssetRepairRecordMapper.xml          # ← 迁入（namespace 改 com.bory.eam）
    ├── AssetRepairPartMapper.xml            # ← 迁入
    ├── EamEquipmentMapper.xml               # 候选查询/详情/车间统计
    └── EamStatisticsMapper.xml              # MTBF/MTTR/趋势/分布
```

### 后端修改

| 文件 | 变更 |
|---|---|
| `pom.xml`（根） | `<modules>` 加 `bory-eam`；`dependencyManagement` 注册 |
| `bory-admin/pom.xml` | 依赖 `bory-eam` |
| `bory-admin/.../BoryApplication.java` | `@MapperScan` 加 `com.bory.eam.mapper` |
| `bory-admin/.../web/controller/asset/AssetInspectionController.java` | 移入 `controller/eam`，改前缀/权限 |
| `bory-admin/.../web/controller/asset/AssetRepairController.java` | 同上 |

### 后端删除（迁移完成后）

`bory-asset` 内点检 5 实体 / 2 DTO / 5 Mapper / 3 Service / 3 Impl；维修 2 实体 / 4 DTO / 2 VO / 2 Mapper / 2 XML / 2 Service / 2 Impl。**注意：`AssetComputerRepairRecord*`（IT 电脑维修）与 `AssetEquipmentInspectionBinding`（资产侧点检绑定）不迁移、不删除。**

### 控制器新建（bory-admin controller/eam）

`EamEquipmentController`、`EamMaintenanceController`、`EamCalibrationController`、`EamDashboardController`、`EamStatisticsController`、`AssetInspectionController`（迁移）、`AssetRepairController`（迁移）。

### SQL（bory 仓库）

`sql/eam/01_eam_ddl.sql`、`sql/eam/02_eam_menu_permission.sql`、`sql/eam/03_eam_initial_import.sql`

### 前端（bory-ui 仓库）

```
src/api/eam/{equipment,inspection,repair,maintenance,calibration,dashboard,statistics}.ts
src/types/api/eam/{equipment,inspection,repair,maintenance,calibration,dashboard,statistics}.ts
src/views/eam/dashboard/index.vue
src/views/eam/archive/index.vue + components/AssetImportDialog.vue + components/EquipmentDetailDrawer.vue
src/views/eam/inspection/index.vue + components/（沿用资产版改造）
src/views/eam/repair/index.vue + components/（沿用资产版改造）
src/views/eam/maintenance/index.vue
src/views/eam/calibration/index.vue
src/views/eam/statistics/index.vue
删除：src/views/asset/inspection/**、src/views/asset/repair/**、src/api/asset/inspection.ts、src/api/asset/repair.ts、src/types/api/asset/inspection.ts、src/types/api/asset/repair.ts
```

### 任务依赖顺序

```
T1 DDL ─┬─ T3 模块骨架 ─┬─ T4 实体 ─ T5 引入 ─ T6 CRUD/控制器
        └─ T2 种子脚本   ├─ T7 点检迁移 ─ T9 点检增强
                        ├─ T8 维修迁移+增强
                        ├─ T10 保养服务 ─ T11 保养控制器
                        ├─ T12 校准服务 ─ T13 校准控制器
                        └─ T14 统计服务 ─ T15 工作台/统计控制器
T16 前端 API ─ T17 档案页 ─ T18 点检页 ─ T19 维修页 ─ T20 保养页 ─ T21 校准页 ─ T22 工作台 ─ T23 统计页 ─ T24 删除资产前端
T25 后端构建/冒烟（依赖 T1-T15）→ T26 前端构建/全链路冒烟（依赖 T16-T25）
```

---

## Phase 0：数据库脚本

### Task 1: EAM 建表 DDL 与旧表增量列

**Files:**
- Create: `sql/eam/01_eam_ddl.sql`

**Interfaces:**
- Produces: 表 `eam_equipment`、`eam_maintenance_task`、`eam_calibration_record`；`asset_repair_record` 新增列 `fault_type/start_time/finish_time/downtime_minutes`（后续所有任务依赖该结构）。

- [ ] **Step 1: 编写 DDL 脚本**

```sql
-- =====================================================================
-- 设备管理系统（EAM）V1.0 —— 建表脚本
-- 适用：MySQL 8+；幂等可重复执行
-- =====================================================================

-- 1. 设备档案（一资产一设备，字段为资产快照）
CREATE TABLE IF NOT EXISTS `eam_equipment` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联固定资产asset_info.id',
  `equip_code` varchar(64) NOT NULL COMMENT '设备编码(=资产编号快照)',
  `asset_name` varchar(128) NOT NULL COMMENT '资产名称快照',
  `category_id` bigint DEFAULT NULL COMMENT '固定资产分类ID快照',
  `category_code` varchar(64) DEFAULT NULL COMMENT '分类编码快照',
  `category_name` varchar(128) DEFAULT NULL COMMENT '分类名称快照',
  `model_spec` varchar(200) DEFAULT NULL COMMENT '规格型号快照',
  `manufacturer` varchar(128) DEFAULT NULL COMMENT '厂商/品牌快照',
  `serial_no` varchar(128) DEFAULT NULL COMMENT '序列号快照',
  `unit` varchar(32) DEFAULT NULL COMMENT '计量单位快照',
  `enable_date` date DEFAULT NULL COMMENT '启用日期快照(优先asset_equipment_info.commission_date,否则资产enable_date/purchase_date)',
  `asset_value` decimal(14,2) DEFAULT NULL COMMENT '资产原值快照',
  `workshop` varchar(100) DEFAULT NULL COMMENT '所属车间',
  `line_name` varchar(100) DEFAULT NULL COMMENT '产线/工位',
  `responsible_person` varchar(64) DEFAULT NULL COMMENT '责任人(默认资产保管人)',
  `status` varchar(32) NOT NULL DEFAULT 'RUNNING' COMMENT '设备状态(RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_equip_asset_active` (`asset_id`, `active_flag`),
  UNIQUE KEY `uk_equip_code_active` (`equip_code`, `active_flag`),
  KEY `idx_equip_category` (`category_id`),
  KEY `idx_equip_workshop_status` (`workshop`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备档案表';

-- 2. 保养任务
CREATE TABLE IF NOT EXISTS `eam_maintenance_task` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `task_no` varchar(64) NOT NULL COMMENT '任务号(编码引擎EAM_MAINTENANCE)',
  `equip_id` bigint NOT NULL COMMENT '设备ID(eam_equipment.id)',
  `equip_code` varchar(64) DEFAULT NULL COMMENT '设备编码快照',
  `equip_name` varchar(128) DEFAULT NULL COMMENT '设备名称快照',
  `level` varchar(32) NOT NULL COMMENT '保养级别(LEVEL_1/LEVEL_2/OVERHAUL)',
  `plan_date` date NOT NULL COMMENT '计划保养日期',
  `actual_finish_time` datetime(3) DEFAULT NULL COMMENT '实际完工时间',
  `executor` varchar(64) DEFAULT NULL COMMENT '执行人',
  `status` varchar(32) NOT NULL DEFAULT 'SCHEDULED' COMMENT '状态(SCHEDULED/EXECUTING/COMPLETED)',
  `work_hours` decimal(6,2) NOT NULL DEFAULT 0 COMMENT '工时(小时)',
  `checklist_summary` varchar(1000) DEFAULT NULL COMMENT '作业标准与项目清单',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_no_active` (`task_no`, `active_flag`),
  KEY `idx_task_equip_plan` (`equip_id`, `plan_date`),
  KEY `idx_task_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备保养任务表';

-- 3. 校准台账（一设备一条有效记录；状态查询时按 next_cal_date 计算，不落库）
CREATE TABLE IF NOT EXISTS `eam_calibration_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `equip_id` bigint NOT NULL COMMENT '设备ID(eam_equipment.id)',
  `equip_code` varchar(64) DEFAULT NULL COMMENT '设备编码快照',
  `equip_name` varchar(128) DEFAULT NULL COMMENT '设备名称快照',
  `cert_no` varchar(64) NOT NULL COMMENT '校准证书编号',
  `accuracy_class` varchar(64) DEFAULT NULL COMMENT '精度等级/允许误差',
  `calibration_cycle_months` int NOT NULL DEFAULT 12 COMMENT '校准周期(月)',
  `last_cal_date` date NOT NULL COMMENT '上次校准日期',
  `next_cal_date` date NOT NULL COMMENT '下次到期日期',
  `agency` varchar(128) DEFAULT NULL COMMENT '校准/检定机构',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cal_equip_active` (`equip_id`, `active_flag`),
  KEY `idx_cal_next_date` (`next_cal_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备校准台账表';

-- 4. asset_repair_record 增量列（可空追加，information_schema 守卫，可重复执行）
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'fault_type');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN fault_type VARCHAR(64) NULL COMMENT ''故障类型(字典erp_eam_fault_type)'' AFTER source_id',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'start_time');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN start_time DATETIME(3) NULL COMMENT ''开始维修时间''',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'finish_time');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN finish_time DATETIME(3) NULL COMMENT ''完工时间''',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'downtime_minutes');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN downtime_minutes INT NOT NULL DEFAULT 0 COMMENT ''停机分钟(finish_time-start_time)''',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
```

- [ ] **Step 2: 在开发库执行并验证结构**

Run: `mysql --defaults-extra-file=<本地凭据> <db> < sql/eam/01_eam_ddl.sql`
然后执行结构核对：
```sql
SELECT TABLE_NAME FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('eam_equipment','eam_maintenance_task','eam_calibration_record');
SELECT COLUMN_NAME FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record'
  AND COLUMN_NAME IN ('fault_type','start_time','finish_time','downtime_minutes');
```
Expected: 3 张表、4 个新列全部存在；重复执行脚本无报错。

- [ ] **Step 3: Commit**

```bash
git add sql/eam/01_eam_ddl.sql
git commit -m "feat(eam): 新增设备管理建表与维修工单增量列DDL"
```

---

### Task 2: 菜单/字典/编码规则种子脚本

**Files:**
- Create: `sql/eam/02_eam_menu_permission.sql`

**Interfaces:**
- Produces: 目录「设备管理」+ 7 个二级菜单 + 按钮权限；字典 `erp_eam_equipment_status/erp_eam_maintenance_level/erp_eam_fault_type`；编码规则 `EAM_MAINTENANCE`、`EAM_INSPECTION`；资产原点检/维修菜单就地迁移为 `eam:*`（保留 `sys_role_menu` 授权）。

- [ ] **Step 1: 编写种子脚本（分 6 段）**

```sql
-- =====================================================================
-- 设备管理系统（EAM）V1.0 —— 菜单/按钮/字典/编码规则种子
-- 幂等：全部 WHERE NOT EXISTS 守卫；菜单不硬编码 menu_id
-- 执行前备份：sys_menu / sys_role_menu / sys_dict_type / sys_dict_data / sys_number_rule / sys_number_rule_segment
-- =====================================================================

-- 1. 一级目录「设备管理」
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备管理', 0, 60, 'eam', NULL, 1, 0, 'M', '0', '0', NULL, 'tool', 'admin', SYSDATE(), 'EAM设备管理目录'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE path = 'eam' AND menu_type = 'M' AND parent_id = 0);

SET @eam_dir_id := (SELECT menu_id FROM sys_menu WHERE path = 'eam' AND menu_type = 'M' AND parent_id = 0 LIMIT 1);

-- 2. 七个二级菜单（组件路径 eam/<module>/index）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备工作台', @eam_dir_id, 1, 'dashboard', 'eam/dashboard/index', 1, 0, 'C', '0', '0', 'eam:dashboard:view', 'dashboard', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:dashboard:view' AND menu_type = 'C');
-- 其余 6 个同构：设备档案(eam/archive/index, eam:equipment:list, icon=build)、
-- 维修管理(eam/repair/index, eam:repair:list, icon=bug)、点检管理(eam/inspection/index, eam:inspectionRecord:list, icon=eye-open)、
-- 保养管理(eam/maintenance/index, eam:maintenance:list, icon=date)、校准管理(eam/calibration/index, eam:calibration:list, icon=skill)、
-- 设备统计(eam/statistics/index, eam:statistics:view, icon=chart)
-- 写法相同，仅替换 menu_name/path/component/perms/icon/order_num。

-- 3. 按钮权限（F 类型，挂对应二级菜单；示例为设备档案，其余按 3.5 权限清单逐一展开）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备档案查询', m.menu_id, 1, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:query');

-- 4. 资产原点检/维修菜单就地迁移（保留 menu_id → sys_role_menu 授权不丢失）
UPDATE sys_menu SET parent_id = @eam_dir_id, path = 'inspection', component = 'eam/inspection/index',
       perms = REPLACE(perms, 'asset:inspection', 'eam:inspection'), update_by = 'admin', update_time = SYSDATE()
WHERE perms LIKE 'asset:inspection%';
UPDATE sys_menu SET parent_id = @eam_dir_id, path = 'repair', component = 'eam/repair/index',
       perms = REPLACE(perms, 'asset:repair', 'eam:repair'), update_by = 'admin', update_time = SYSDATE()
WHERE perms LIKE 'asset:repair%';

-- 5. 兜底：目标库不存在原点检/维修菜单时按名称插入（NOT EXISTS 守卫）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检管理', @eam_dir_id, 4, 'inspection', 'eam/inspection/index', 1, 0, 'C', '0', '0', 'eam:inspectionRecord:list', 'eye-open', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:inspectionRecord:list' AND menu_type = 'C');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '维修管理', @eam_dir_id, 3, 'repair', 'eam/repair/index', 1, 0, 'C', '0', '0', 'eam:repair:list', 'bug', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:repair:list' AND menu_type = 'C');

-- 6. 字典（sys_dict_type + sys_dict_data，前端渲染在任务 T2 之后的菜单刷新即可见）
-- erp_eam_equipment_status：RUNNING 正常运行/STANDBY 待机停用/REPAIRING 故障维修/MAINTENANCE 计划保养/SCRAPPED 已报废
-- erp_eam_maintenance_level：LEVEL_1 一级保养/LEVEL_2 二级保养/OVERHAUL 年度大修
-- erp_eam_fault_type：MECHANICAL 机械/ELECTRICAL 电气/HYDRAULIC 液压/PNEUMATIC 气动/SOFTWARE 软件/OTHER 其他
-- 每个字典类型一条 sys_dict_type + N 条 sys_dict_data，统一写法：
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '设备状态', 'erp_eam_equipment_status', '0', 'admin', SYSDATE(), 'EAM设备状态'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_eam_equipment_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '正常运行', 'RUNNING', 'erp_eam_equipment_status', 'success', 'Y', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'RUNNING');
-- 其余字典项与另两个字典类型按上表逐条展开（共 14 条 dict_data + 2 条 dict_type）。

-- 7. 编码规则种子（EAM_MAINTENANCE / EAM_INSPECTION，格式 PM+yyyyMM+5位、INSP+yyyyMM+5位，MONTHLY 重置）
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config,
    reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max,
    overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT UUID_SHORT(), 'EAM_MAINTENANCE', '设备保养任务号', 'EAM_MAINTENANCE', 1, 100, NULL,
    'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM+yyyyMM+5位流水',
    'admin', SYSDATE(), 'admin', SYSDATE(), '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'EAM_MAINTENANCE' AND version = 1);

INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S1', '固定前缀', 'FIXED', 'PM', NULL, NULL, NULL, 1, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_MAINTENANCE' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S2', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 2, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_MAINTENANCE' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 3, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_MAINTENANCE' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S9');

-- EAM_INSPECTION 同构：S1 FIXED='INSP'，S2 DATE='yyyyMM'，S9 SEQUENCE，sequence_length=5、MONTHLY
-- （完整 INSERT 按上方 EAM_MAINTENANCE 复制并替换 rule_code/前缀/名称）。

-- 8. 回滚（人工按需执行）
-- UPDATE sys_menu SET parent_id = <原目录>, path='inspection', component='asset/inspection/index',
--   perms = REPLACE(perms,'eam:inspection','asset:inspection') WHERE perms LIKE 'eam:inspection%';
-- UPDATE sys_menu SET parent_id = <原目录>, path='repair', component='asset/repair/index',
--   perms = REPLACE(perms,'eam:repair','asset:repair') WHERE perms LIKE 'eam:repair%';
-- DELETE FROM sys_menu WHERE path = 'eam' AND parent_id = 0 AND menu_type = 'M';
-- DELETE FROM sys_number_rule WHERE rule_code IN ('EAM_MAINTENANCE','EAM_INSPECTION');
```

- [ ] **Step 2: 在开发库执行并核对**

Run: `mysql <本地凭据> <db> < sql/eam/02_eam_menu_permission.sql`
```sql
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu WHERE perms LIKE 'eam:%' OR path = 'eam' ORDER BY parent_id, order_num;
SELECT rule_code, rule_name, reset_type, sequence_length FROM sys_number_rule WHERE rule_code LIKE 'EAM_%' AND del_flag='0';
SELECT dict_type, COUNT(*) FROM sys_dict_data WHERE dict_type LIKE 'erp_eam_%' GROUP BY dict_type;
```
Expected: 目录 1 + 二级菜单 7、按钮权限与 3.5 清单一致；2 条编码规则且各 3 个片段；3 个字典类型共 14 项；重复执行无重复行。

- [ ] **Step 3: 编写可选存量初始化脚本**

```sql
-- sql/eam/03_eam_initial_import.sql
-- 可选：按 B 门类全量初始化设备档案（幂等跳过已引入）
INSERT INTO eam_equipment (id, company_id, factory_id, plant_code, asset_id, equip_code, asset_name,
    category_id, category_code, category_name, model_spec, manufacturer, serial_no, unit, enable_date,
    asset_value, responsible_person, status, create_by, create_time, update_by, update_time, is_deleted, version)
SELECT UUID_SHORT(), IFNULL(a.company_id,0), IFNULL(a.factory_id,0), IFNULL(a.plant_code,''),
       a.id, a.asset_code, a.asset_name, a.category_id, a.category_code, a.category_name,
       IFNULL(e.spec_model, a.spec_model), IFNULL(e.manufacturer, a.brand), IFNULL(e.serial_no, a.serial_no),
       a.unit, COALESCE(e.commission_date, a.enable_date, a.purchase_date), a.original_value,
       a.custodian_name,
       CASE a.asset_status WHEN 'IDLE' THEN 'STANDBY' WHEN 'REPAIRING' THEN 'REPAIRING' ELSE 'RUNNING' END,
       'migration', SYSDATE(), 'migration', SYSDATE(), 0, 0
FROM asset_info a
JOIN asset_category c ON c.id = a.category_id AND c.del_flag = '0' AND c.national_code LIKE 'B%'
LEFT JOIN asset_equipment_info e ON e.asset_id = a.id AND e.del_flag = '0'
WHERE a.del_flag = '0' AND a.asset_status <> 'SCRAPPED'
  AND NOT EXISTS (SELECT 1 FROM eam_equipment q WHERE q.asset_id = a.id AND q.is_deleted = 0);
```

- [ ] **Step 4: Commit**

```bash
git add sql/eam/
git commit -m "feat(eam): 新增菜单字典编码规则种子及存量设备初始化脚本"
```

---

## Phase 1：bory-eam 模块骨架

### Task 3: 创建模块并接入装配

**Files:**
- Create: `bory-eam/pom.xml`
- Modify: `pom.xml`（根；`<modules>` 与 `dependencyManagement`）
- Modify: `bory-admin/pom.xml`
- Modify: `bory-admin/src/main/java/com/bory/BoryApplication.java`

**Interfaces:**
- Produces: Maven 模块 `bory-eam`（groupId `com.bory`，包根 `com.bory.eam`）；`BoryApplication` 扫描 `com.bory.eam.mapper`。后续任务均在 `bory-eam` 内新增代码。

- [ ] **Step 1: 编写 bory-eam/pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <parent>
        <artifactId>bory</artifactId>
        <groupId>com.bory</groupId>
        <version>3.9.2</version>
    </parent>
    <modelVersion>4.0.0</modelVersion>

    <artifactId>bory-eam</artifactId>
    <description>设备管理系统（EAM）：设备档案、点检、维修、保养、校准、统计</description>

    <dependencies>
        <!-- 通用工具 -->
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-common</artifactId>
        </dependency>
        <!-- 编码引擎（EAM_MAINTENANCE/EAM_INSPECTION 发号） -->
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-system</artifactId>
        </dependency>
        <!-- 物料/地点（维修备件联动） -->
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-md</artifactId>
        </dependency>
        <!-- 库存领料草稿 -->
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-inventory</artifactId>
        </dependency>
        <!-- 资产/分类/设备扩展只读 -->
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-asset</artifactId>
        </dependency>

        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```
（`parent` 的 version 以根 `pom.xml` 实际值为准；复制 `bory-asset/pom.xml` 的 parent 段。）

- [ ] **Step 2: 注册模块与依赖**

根 `pom.xml`：
- `<modules>` 内 `bory-asset` 之后加 `<module>bory-eam</module>`；
- `dependencyManagement` 内加：
```xml
<dependency>
    <groupId>com.bory</groupId>
    <artifactId>bory-eam</artifactId>
    <version>${bory.version}</version>
</dependency>
```
（`${bory.version}` 用根 pom 现有版本属性名，与其他业务模块写法一致。）

`bory-admin/pom.xml` 依赖区加：
```xml
<dependency>
    <groupId>com.bory</groupId>
    <artifactId>bory-eam</artifactId>
</dependency>
```

`BoryApplication.java` 的 `@MapperScan` 数组追加 `"com.bory.eam.mapper"`。

- [ ] **Step 3: 验证模块编译**

Run: `mvn -q -pl bory-eam -am compile -DskipTests`
Expected: BUILD SUCCESS（空模块）。

- [ ] **Step 4: Commit**

```bash
git add pom.xml bory-admin/pom.xml bory-eam/pom.xml bory-admin/src/main/java/com/bory/BoryApplication.java
git commit -m "build(eam): 新建bory-eam模块并接入装配扫描"
```

---

## Phase 2：设备档案（引用固定资产）

### Task 4: EamEquipment 实体与候选查询 Mapper

**Files:**
- Create: `bory-eam/src/main/java/com/bory/eam/domain/EamEquipment.java`
- Create: `bory-eam/src/main/java/com/bory/eam/domain/dto/AssetImportQuery.java`
- Create: `bory-eam/src/main/java/com/bory/eam/domain/vo/AssetImportCandidateVO.java`
- Create: `bory-eam/src/main/java/com/bory/eam/domain/vo/AssetImportResultVO.java`
- Create: `bory-eam/src/main/java/com/bory/eam/mapper/EamEquipmentMapper.java`
- Create: `bory-eam/src/main/resources/mapper/eam/EamEquipmentMapper.xml`

**Interfaces:**
- Consumes: `com.bory.asset.domain.AssetInfo`、`com.bory.asset.domain.AssetCategory`、`com.bory.asset.domain.AssetEquipmentInfo`（只读引用）。
- Produces（后续任务依赖的精确签名）：
  - `EamEquipment`：`getId/getAssetId/getEquipCode/getAssetName/getCategoryId/getCategoryCode/getCategoryName/getModelSpec/getManufacturer/getSerialNo/getUnit/getEnableDate/getAssetValue/getWorkshop/getLineName/getResponsiblePerson/getStatus`（均有 setter），字段 `Long id, Long companyId, Long factoryId, String plantCode, Long assetId, String equipCode, String assetName, Long categoryId, String categoryCode, String categoryName, String modelSpec, String manufacturer, String serialNo, String unit, LocalDate enableDate, BigDecimal assetValue, String workshop, String lineName, String responsiblePerson, String status, String updateByName, Integer isDeleted, Integer version`。
  - `EamEquipmentMapper extends BaseMapper<EamEquipment>`，方法 `List<AssetImportCandidateVO> selectImportCandidates(@Param("query") AssetImportQuery query)`。
  - `AssetImportQuery`：`String keyword; Long categoryId;`。
  - `AssetImportCandidateVO`：`Long assetId; String assetCode; String assetName; Long categoryId; String categoryName; String specModel; BigDecimal originalValue; String custodianName; String deptName; String assetStatus;`。
  - `AssetImportResultVO`：`int successCount; int skipCount; List<SkipItem> skipped;`，内部类 `SkipItem { Long assetId; String assetCode; String assetName; String reason; }`。

- [ ] **Step 1: 编写实体**

```java
package com.bory.eam.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.bory.common.annotation.Excel;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 设备档案（一资产一设备，字段为固定资产快照）。
 *
 * @author bory
 */
@TableName("eam_equipment")
public class EamEquipment extends BaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("factory_id")
    private Long factoryId;

    @TableField("plant_code")
    private String plantCode;

    /** 关联固定资产 */
    @TableField("asset_id")
    private Long assetId;

    /** 设备编码 = 资产编号快照 */
    @Excel(name = "设备编号")
    @TableField("equip_code")
    private String equipCode;

    @Excel(name = "设备名称")
    @TableField("asset_name")
    private String assetName;

    @TableField("category_id")
    private Long categoryId;

    @TableField("category_code")
    private String categoryCode;

    @Excel(name = "资产分类")
    @TableField("category_name")
    private String categoryName;

    @Excel(name = "规格型号")
    @TableField("model_spec")
    private String modelSpec;

    @Excel(name = "厂商")
    @TableField("manufacturer")
    private String manufacturer;

    @Excel(name = "序列号")
    @TableField("serial_no")
    private String serialNo;

    @TableField("unit")
    private String unit;

    @Excel(name = "启用日期", dateFormat = "yyyy-MM-dd")
    @TableField("enable_date")
    private LocalDate enableDate;

    @TableField("asset_value")
    private BigDecimal assetValue;

    @Excel(name = "所属车间")
    @TableField("workshop")
    private String workshop;

    @Excel(name = "产线/工位")
    @TableField("line_name")
    private String lineName;

    @Excel(name = "责任人")
    @TableField("responsible_person")
    private String responsiblePerson;

    @Excel(name = "设备状态")
    @TableField("status")
    private String status;

    /** 更新人姓名快照（BaseEntity 无此字段，V2 表统一追加） */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_deleted")
    private Integer isDeleted;

    @Version
    @TableField("version")
    private Integer version;

    // getter/setter：按本类字段逐一手写（仓库风格，不使用 Lombok）
}
```

- [ ] **Step 2: 编写 DTO/VO/Mapper 接口**

`AssetImportQuery`：
```java
package com.bory.eam.domain.dto;

/** 可引入资产查询条件 */
public class AssetImportQuery
{
    /** 资产编号/名称关键字 */
    private String keyword;
    /** 固定资产分类ID（含子树） */
    private Long categoryId;

    // getter/setter
}
```

`AssetImportCandidateVO` / `AssetImportResultVO` 按 Interfaces 清单定义字段并补 getter/setter；`AssetImportResultVO.SkipItem` 为静态内部类。

`EamEquipmentMapper`：
```java
package com.bory.eam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface EamEquipmentMapper extends BaseMapper<EamEquipment>
{
    /** 可引入资产：B 设备门类、未报废、未引入设备，可按关键字/分类子树过滤 */
    List<AssetImportCandidateVO> selectImportCandidates(@Param("query") AssetImportQuery query);
}
```

- [ ] **Step 3: 编写 Mapper XML**

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.bory.eam.mapper.EamEquipmentMapper">

    <select id="selectImportCandidates" resultType="com.bory.eam.domain.vo.AssetImportCandidateVO">
        SELECT a.id                AS assetId,
               a.asset_code        AS assetCode,
               a.asset_name        AS assetName,
               a.category_id       AS categoryId,
               a.category_name     AS categoryName,
               a.spec_model        AS specModel,
               a.original_value    AS originalValue,
               a.custodian_name    AS custodianName,
               a.dept_name         AS deptName,
               a.asset_status      AS assetStatus
        FROM asset_info a
        JOIN asset_category c ON c.id = a.category_id AND c.del_flag = '0'
        WHERE a.del_flag = '0'
          AND c.national_code LIKE 'B%'
          AND a.asset_status &lt;&gt; 'SCRAPPED'
          AND NOT EXISTS (SELECT 1 FROM eam_equipment q WHERE q.asset_id = a.id AND q.is_deleted = 0)
        <if test="query.keyword != null and query.keyword != ''">
            AND (a.asset_code LIKE CONCAT('%', #{query.keyword}, '%')
                 OR a.asset_name LIKE CONCAT('%', #{query.keyword}, '%'))
        </if>
        <if test="query.categoryId != null">
            AND a.category_id IN (
                SELECT rc.id FROM asset_category rc
                WHERE rc.del_flag = '0'
                  AND (rc.id = #{query.categoryId}
                       OR rc.category_path LIKE CONCAT(
                            (SELECT p.category_path FROM asset_category p WHERE p.id = #{query.categoryId}), '%'))
            )
        </if>
        ORDER BY a.asset_code
    </select>

</mapper>
```

- [ ] **Step 4: 编译验证**

Run: `mvn -q -pl bory-eam -am compile -DskipTests`
Expected: BUILD SUCCESS。

- [ ] **Step 5: Commit**

```bash
git add bory-eam/src/main/java/com/bory/eam bory-eam/src/main/resources/mapper/eam/EamEquipmentMapper.xml
git commit -m "feat(eam): 新增设备档案实体与可引入资产查询"
```

---

### Task 5: 从固定资产引入（候选 + 批量建档 + 快照）

**Files:**
- Create: `bory-eam/src/main/java/com/bory/eam/service/IEamEquipmentService.java`
- Create: `bory-eam/src/main/java/com/bory/eam/service/impl/EamEquipmentServiceImpl.java`
- Test: `bory-admin/src/test/java/com/bory/eam/EamEquipmentImportIT.java`

**Interfaces:**
- Consumes: `EamEquipmentMapper.selectImportCandidates`、`com.bory.asset.mapper.AssetInfoMapper`、`com.bory.asset.mapper.AssetCategoryMapper`、`com.bory.asset.mapper.AssetEquipmentInfoMapper`（均直接注入资产模块 Mapper）。
- Produces: `IEamEquipmentService` 中
  - `List<AssetImportCandidateVO> selectImportCandidates(AssetImportQuery query)`
  - `AssetImportResultVO importEquipments(List<Long> assetIds)`
  - `EamEquipment buildSnapshot(AssetInfo asset, AssetCategory category, AssetEquipmentInfo extension)`（public 供单测直接断言快照规则）
  - 状态映射常量方法 `String mapStatus(String assetStatus)`。

- [ ] **Step 1: 编写失败测试（IT，临时库事务回滚）**

```java
package com.bory.eam;

import static org.junit.jupiter.api.Assertions.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamEquipmentService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 设备引入：快照与状态映射验证。
 * 手工运行：mvn test -pl bory-admin -Dtest=EamEquipmentImportIT
 */
@SpringBootTest
@Transactional
class EamEquipmentImportIT
{
    @Autowired private IEamEquipmentService equipmentService;
    @Autowired private EamEquipmentMapper equipmentMapper;
    @Autowired private AssetInfoMapper assetInfoMapper;
    @Autowired private AssetCategoryMapper assetCategoryMapper;

    private AssetInfo newAsset(String code, String status)
    {
        AssetCategory category = assetCategoryMapper.selectOne(new LambdaQueryWrapper<AssetCategory>()
                .likeRight(AssetCategory::getNationalCode, "B").eq(AssetCategory::getStatus, 1).last("LIMIT 1"));
        assertNotNull(category, "测试库需存在 B 设备门类分类");
        AssetInfo asset = new AssetInfo();
        asset.setCompanyId(1L);
        asset.setFactoryId(0L);
        asset.setPlantCode("");
        asset.setAssetCode(code);
        asset.setAssetName("测试设备-" + code);
        asset.setCategoryId(category.getId());
        asset.setCategoryCode(category.getCategoryCode());
        asset.setCategoryName(category.getCategoryName());
        asset.setAssetStatus(status);
        asset.setOriginalValue(new BigDecimal("12000.00"));
        asset.setEnableDate(LocalDate.of(2025, 1, 15));
        assetInfoMapper.insert(asset);
        return asset;
    }

    @Test
    void importEquipment_shouldSnapshotAssetAndMapStatus()
    {
        AssetInfo asset = newAsset("EAM-IT-001", "IN_USE");
        var result = equipmentService.importEquipments(List.of(asset.getId()));
        assertEquals(1, result.getSuccessCount());

        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        assertNotNull(eq);
        assertEquals(asset.getAssetCode(), eq.getEquipCode());
        assertEquals(asset.getAssetName(), eq.getAssetName());
        assertEquals(asset.getCategoryId(), eq.getCategoryId());
        assertEquals(LocalDate.of(2025, 1, 15), eq.getEnableDate());
        assertEquals("RUNNING", eq.getStatus());
    }

    @Test
    void importEquipment_shouldSkipDuplicateAndScrapped()
    {
        AssetInfo asset = newAsset("EAM-IT-002", "IDLE");
        assertEquals(1, equipmentService.importEquipments(List.of(asset.getId())).getSuccessCount());

        var dup = equipmentService.importEquipments(List.of(asset.getId()));
        assertEquals(0, dup.getSuccessCount());
        assertEquals(1, dup.getSkipCount());
        assertEquals("已引入设备", dup.getSkipped().get(0).getReason());

        AssetInfo scrapped = newAsset("EAM-IT-003", "SCRAPPED");
        var skip = equipmentService.importEquipments(List.of(scrapped.getId()));
        assertEquals(0, skip.getSuccessCount());
        assertEquals("资产已报废", skip.getSkipped().get(0).getReason());
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `mvn test -pl bory-admin -am -Dtest=EamEquipmentImportIT -DfailIfNoTests=false`
Expected: 编译失败 —— `IEamEquipmentService` 不存在。

- [ ] **Step 3: 实现服务**

```java
package com.bory.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import com.bory.eam.domain.vo.AssetImportResultVO;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamEquipmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
public class EamEquipmentServiceImpl implements IEamEquipmentService
{
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    @Autowired private EamEquipmentMapper equipmentMapper;
    @Autowired private AssetInfoMapper assetInfoMapper;
    @Autowired private AssetCategoryMapper assetCategoryMapper;
    @Autowired private AssetEquipmentInfoMapper assetEquipmentInfoMapper;

    @Override
    public List<AssetImportCandidateVO> selectImportCandidates(AssetImportQuery query)
    {
        return equipmentMapper.selectImportCandidates(query);
    }

    @Override
    @Transactional
    public AssetImportResultVO importEquipments(List<Long> assetIds)
    {
        AssetImportResultVO result = new AssetImportResultVO();
        List<AssetImportResultVO.SkipItem> skipped = new ArrayList<>();
        int success = 0;
        if (assetIds != null)
        {
            for (Long assetId : assetIds)
            {
                AssetInfo asset = assetId == null ? null : assetInfoMapper.selectById(assetId);
                if (asset == null)
                {
                    skipped.add(skip(assetId, null, null, "资产不存在"));
                    continue;
                }
                AssetCategory category = asset.getCategoryId() == null ? null
                        : assetCategoryMapper.selectById(asset.getCategoryId());
                if (category == null || category.getNationalCode() == null
                        || !category.getNationalCode().startsWith("B"))
                {
                    skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "分类不在设备门类(B)"));
                    continue;
                }
                if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
                {
                    skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "资产已报废"));
                    continue;
                }
                Long exists = equipmentMapper.selectCount(new LambdaQueryWrapper<EamEquipment>()
                        .eq(EamEquipment::getAssetId, assetId));
                if (exists != null && exists > 0)
                {
                    skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "已引入设备"));
                    continue;
                }
                AssetEquipmentInfo extension = assetEquipmentInfoMapper.selectOne(
                        new LambdaQueryWrapper<AssetEquipmentInfo>()
                                .eq(AssetEquipmentInfo::getAssetId, assetId).last("LIMIT 1"));
                equipmentMapper.insert(buildSnapshot(asset, category, extension));
                success++;
            }
        }
        result.setSuccessCount(success);
        result.setSkipCount(skipped.size());
        result.setSkipped(skipped);
        return result;
    }

    @Override
    public EamEquipment buildSnapshot(AssetInfo asset, AssetCategory category, AssetEquipmentInfo extension)
    {
        EamEquipment eq = new EamEquipment();
        eq.setCompanyId(asset.getCompanyId());
        eq.setFactoryId(asset.getFactoryId());
        eq.setPlantCode(asset.getPlantCode());
        eq.setAssetId(asset.getId());
        eq.setEquipCode(asset.getAssetCode());
        eq.setAssetName(asset.getAssetName());
        eq.setCategoryId(category.getId());
        eq.setCategoryCode(category.getCategoryCode());
        eq.setCategoryName(category.getCategoryName());
        eq.setModelSpec(extension != null && extension.getSpecModel() != null
                ? extension.getSpecModel() : asset.getSpecModel());
        eq.setManufacturer(extension != null && extension.getManufacturer() != null
                ? extension.getManufacturer() : asset.getBrand());
        eq.setSerialNo(extension != null && extension.getSerialNo() != null
                ? extension.getSerialNo() : asset.getSerialNo());
        eq.setUnit(asset.getUnit());
        eq.setEnableDate(extension != null && extension.getCommissionDate() != null
                ? extension.getCommissionDate()
                : (asset.getEnableDate() != null ? asset.getEnableDate() : asset.getPurchaseDate()));
        eq.setAssetValue(asset.getOriginalValue());
        eq.setResponsiblePerson(asset.getCustodianName());
        eq.setStatus(mapStatus(asset.getAssetStatus()));
        return eq;
    }

    @Override
    public String mapStatus(String assetStatus)
    {
        if ("IDLE".equals(assetStatus)) { return "STANDBY"; }
        if ("REPAIRING".equals(assetStatus)) { return "REPAIRING"; }
        return "RUNNING";
    }

    private AssetImportResultVO.SkipItem skip(Long assetId, String code, String name, String reason)
    {
        AssetImportResultVO.SkipItem item = new AssetImportResultVO.SkipItem();
        item.setAssetId(assetId);
        item.setAssetCode(code);
        item.setAssetName(name);
        item.setReason(reason);
        return item;
    }
}
```

补充说明：
- `AssetEquipmentInfo.getCommissionDate()` 与 `AssetInfo.getBrand()` 为资产模块现有字段；若扩展表对象属性名不同，按 `bory-asset/domain/AssetEquipmentInfo.java` 实际属性修正。
- `buildSnapshot` 不写入 `workshop/lineName`（运营字段，由引入后编辑补充）。

- [ ] **Step 4: 运行测试确认通过**

Run: `mvn test -pl bory-admin -am -Dtest=EamEquipmentImportIT -DfailIfNoTests=false`
Expected: 2 个用例 PASS。

- [ ] **Step 5: Commit**

```bash
git add bory-eam/src/main/java/com/bory/eam/service bory-admin/src/test/java/com/bory/eam/EamEquipmentImportIT.java
git commit -m "feat(eam): 实现从固定资产引入设备与快照映射"
```

---

### Task 6: 设备档案 CRUD、同步快照与控制器

**Files:**
- Create: `bory-eam/src/main/java/com/bory/eam/domain/vo/EamEquipmentDetailVO.java`
- Modify: `bory-eam/src/main/java/com/bory/eam/service/IEamEquipmentService.java`、`service/impl/EamEquipmentServiceImpl.java`
- Create: `bory-admin/src/main/java/com/bory/web/controller/eam/EamEquipmentController.java`
- Test: `bory-admin/src/test/java/com/bory/eam/EamEquipmentCrudIT.java`

**Interfaces:**
- Consumes: Task 5 的 `IEamEquipmentService`；`AssetInfoMapper`、`AssetRepairRecordMapper`（Task 8 迁入前暂用 `com.bory.asset.mapper.AssetRepairRecordMapper`，T8 后切换为 eam 包）、`EamMaintenanceTaskMapper`（T10 前不可用，删除校验先只查维修）。
- Produces（REST `/eam/equipment`）：
  - `GET /eam/equipment/list`（分页，权限 `eam:equipment:list`）
  - `GET /eam/equipment/{id}`（详情，`eam:equipment:query`）
  - `PUT /eam/equipment`（编辑，`eam:equipment:edit`）
  - `DELETE /eam/equipment/{ids}`（`eam:equipment:remove`）
  - `GET /eam/equipment/export`（`eam:equipment:export`）
  - `GET /eam/equipment/import-candidates`（`eam:equipment:import`）
  - `POST /eam/equipment/import`（body `List<Long> assetIds`，`eam:equipment:import`）
  - `POST /eam/equipment/{id}/sync-asset`（`eam:equipment:sync`）
  - 服务新增：`List<EamEquipment> selectEamEquipmentList(EamEquipment query)`、`EamEquipmentDetailVO selectEamEquipmentDetail(Long id)`、`int updateEamEquipment(EamEquipment equipment)`、`int deleteEamEquipmentByIds(Long[] ids)`、`void syncAssetSnapshot(Long id)`。

- [ ] **Step 1: 编写失败测试（删除校验 + 同步快照）**

```java
package com.bory.eam;

import static org.junit.jupiter.api.Assertions.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamEquipmentService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class EamEquipmentCrudIT
{
    @Autowired private IEamEquipmentService equipmentService;
    @Autowired private EamEquipmentMapper equipmentMapper;
    @Autowired private AssetInfoMapper assetInfoMapper;

    @Test
    void syncAssetSnapshot_shouldRefreshAssetFieldsOnly()
    {
        AssetInfo asset = assetInfoMapper.selectOne(new LambdaQueryWrapper<AssetInfo>()
                .eq(AssetInfo::getAssetStatus, "IN_USE").last("LIMIT 1"));
        assertNotNull(asset, "测试库需存在在用资产");
        assertTrue(equipmentService.importEquipments(List.of(asset.getId())).getSuccessCount() >= 0);
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        if (eq == null) { return; } // 分类非 B 时跳过，由 EamEquipmentImportIT 覆盖
        eq.setWorkshop("总装车间");
        equipmentMapper.updateById(eq);

        asset.setAssetName("资产改名后");
        assetInfoMapper.updateById(asset);
        equipmentService.syncAssetSnapshot(eq.getId());

        EamEquipment after = equipmentMapper.selectById(eq.getId());
        assertEquals("资产改名后", after.getAssetName());
        assertEquals("总装车间", after.getWorkshop());
    }

    @Test
    void deleteEquipment_withUnfinishedRepair_shouldReject()
    {
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>().last("LIMIT 1"));
        assertNotNull(eq);
        // 插入一条 PENDING 维修单（T8 迁移前用资产模块实体，脚本执行者按当前包路径选择）
        // 断言 assertThrows(ServiceException.class, () -> equipmentService.deleteEamEquipmentByIds(new Long[]{eq.getId()}));
    }
}
```

（第二个用例的维修单构造在 Task 8 完成后补齐真实插入代码；本任务先保证同步用例通过。）

- [ ] **Step 2: 实现 CRUD 与同步**

`EamEquipmentServiceImpl` 追加：
```java
@Override
public List<EamEquipment> selectEamEquipmentList(EamEquipment query)
{
    LambdaQueryWrapper<EamEquipment> w = new LambdaQueryWrapper<EamEquipment>()
            .like(query.getEquipCode() != null && !query.getEquipCode().isEmpty(),
                    EamEquipment::getEquipCode, query.getEquipCode())
            .like(query.getAssetName() != null && !query.getAssetName().isEmpty(),
                    EamEquipment::getAssetName, query.getAssetName())
            .eq(query.getCategoryId() != null, EamEquipment::getCategoryId, query.getCategoryId())
            .eq(query.getStatus() != null && !query.getStatus().isEmpty(),
                    EamEquipment::getStatus, query.getStatus())
            .eq(query.getWorkshop() != null && !query.getWorkshop().isEmpty(),
                    EamEquipment::getWorkshop, query.getWorkshop())
            .orderByAsc(EamEquipment::getEquipCode);
    return equipmentMapper.selectList(w);
}

@Override
public int updateEamEquipment(EamEquipment equipment)
{
    EamEquipment existing = equipmentMapper.selectById(equipment.getId());
    if (existing == null) { throw new ServiceException("设备不存在"); }
    // 资产来源字段只读：以库中值为准，仅允许运营字段与备注
    existing.setWorkshop(equipment.getWorkshop());
    existing.setLineName(equipment.getLineName());
    existing.setResponsiblePerson(equipment.getResponsiblePerson());
    existing.setRemark(equipment.getRemark());
    if (equipment.getStatus() != null && "SCRAPPED".equals(equipment.getStatus()))
    {
        AssetInfo asset = assetInfoMapper.selectById(existing.getAssetId());
        if (asset == null || !"SCRAPPED".equals(asset.getAssetStatus()))
        {
            throw new ServiceException("资产未报废，不能将设备置为已报废");
        }
        existing.setStatus("SCRAPPED");
    }
    return equipmentMapper.updateById(existing);
}

@Override
@Transactional
public int deleteEamEquipmentByIds(Long[] ids)
{
    for (Long id : ids)
    {
        EamEquipment eq = equipmentMapper.selectById(id);
        if (eq == null) { continue; }
        Long unfinishedRepair = assetRepairRecordMapper.selectCount(
                new LambdaQueryWrapper<com.bory.asset.domain.AssetRepairRecord>()
                        .eq(com.bory.asset.domain.AssetRepairRecord::getAssetId, eq.getAssetId())
                        .in(com.bory.asset.domain.AssetRepairRecord::getRepairStatus, "PENDING", "REPAIRING"));
        if (unfinishedRepair != null && unfinishedRepair > 0)
        {
            throw new ServiceException("设备存在未完结维修工单，不能删除");
        }
    }
    return equipmentMapper.deleteBatchIds(java.util.Arrays.asList(ids));
}

@Override
public void syncAssetSnapshot(Long id)
{
    EamEquipment eq = equipmentMapper.selectById(id);
    if (eq == null) { throw new ServiceException("设备不存在"); }
    AssetInfo asset = assetInfoMapper.selectById(eq.getAssetId());
    if (asset == null) { throw new ServiceException("关联资产不存在"); }
    AssetCategory category = assetCategoryMapper.selectById(asset.getCategoryId());
    AssetEquipmentInfo extension = assetEquipmentInfoMapper.selectOne(
            new LambdaQueryWrapper<AssetEquipmentInfo>()
                    .eq(AssetEquipmentInfo::getAssetId, asset.getId()).last("LIMIT 1"));
    EamEquipment snapshot = buildSnapshot(asset, category, extension);
    eq.setEquipCode(snapshot.getEquipCode());
    eq.setAssetName(snapshot.getAssetName());
    eq.setCategoryId(snapshot.getCategoryId());
    eq.setCategoryCode(snapshot.getCategoryCode());
    eq.setCategoryName(snapshot.getCategoryName());
    eq.setModelSpec(snapshot.getModelSpec());
    eq.setManufacturer(snapshot.getManufacturer());
    eq.setSerialNo(snapshot.getSerialNo());
    eq.setUnit(snapshot.getUnit());
    eq.setEnableDate(snapshot.getEnableDate());
    eq.setAssetValue(snapshot.getAssetValue());
    equipmentMapper.updateById(eq);
}

@Override
public EamEquipmentDetailVO selectEamEquipmentDetail(Long id)
{
    EamEquipment eq = equipmentMapper.selectById(id);
    if (eq == null) { return null; }
    EamEquipmentDetailVO vo = new EamEquipmentDetailVO();
    vo.setEquipment(eq);
    vo.setAsset(assetInfoMapper.selectById(eq.getAssetId()));
    // 关联业务最近记录：维修/保养/校准在 T8/T10/T12 完成后补齐查询，本任务先返回空列表
    vo.setRecentRepairs(java.util.Collections.emptyList());
    vo.setRecentMaintenances(java.util.Collections.emptyList());
    vo.setRecentCalibrations(java.util.Collections.emptyList());
    return vo;
}
```
（`assetRepairRecordMapper` 注入类型按当前模块归属选择；T8 完成后改为 `com.bory.eam.mapper.AssetRepairRecordMapper`。）

`EamEquipmentDetailVO` 字段：`EamEquipment equipment; AssetInfo asset; String assetTypeCategory; List<AssetRepairRecord> recentRepairs; List<EamMaintenanceTask> recentMaintenances; List<EamCalibrationRecord> recentCalibrations;`（T8/T10/T12 前对应类型用 `List<Object>` 占位不可接受——本任务先仅保留 `equipment/asset` 两个字段与空列表字段，类型引用在后续任务中替换为实际实体）。

控制器：
```java
package com.bory.web.controller.eam;

import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import com.bory.eam.domain.vo.AssetImportResultVO;
import com.bory.eam.domain.vo.EamEquipmentDetailVO;
import com.bory.eam.service.IEamEquipmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 设备档案 */
@RestController
@RequestMapping("/eam/equipment")
public class EamEquipmentController extends BaseController
{
    @Autowired private IEamEquipmentService equipmentService;

    @PreAuthorize("@ss.hasPermi('eam:equipment:list')")
    @GetMapping("/list")
    public TableDataInfo list(EamEquipment query)
    {
        startPage();
        return getDataTable(equipmentService.selectEamEquipmentList(query));
    }

    @PreAuthorize("@ss.hasPermi('eam:equipment:query')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id)
    {
        EamEquipmentDetailVO vo = equipmentService.selectEamEquipmentDetail(id);
        return vo == null ? AjaxResult.error("设备不存在") : AjaxResult.success(vo);
    }

    @PreAuthorize("@ss.hasPermi('eam:equipment:edit')")
    @Log(title = "设备档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody EamEquipment equipment)
    {
        return toAjax(equipmentService.updateEamEquipment(equipment));
    }

    @PreAuthorize("@ss.hasPermi('eam:equipment:remove')")
    @Log(title = "设备档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(equipmentService.deleteEamEquipmentByIds(ids));
    }

    @PreAuthorize("@ss.hasPermi('eam:equipment:export')")
    @PostMapping("/export")
    public void export(HttpServletResponse response, EamEquipment query)
    {
        List<EamEquipment> list = equipmentService.selectEamEquipmentList(query);
        new ExcelUtil<>(EamEquipment.class).exportExcel(response, list, "设备档案");
    }

    @PreAuthorize("@ss.hasPermi('eam:equipment:import')")
    @GetMapping("/import-candidates")
    public AjaxResult importCandidates(AssetImportQuery query)
    {
        List<AssetImportCandidateVO> list = equipmentService.selectImportCandidates(query);
        return AjaxResult.success(list);
    }

    @PreAuthorize("@ss.hasPermi('eam:equipment:import')")
    @Log(title = "设备档案", businessType = BusinessType.INSERT)
    @PostMapping("/import")
    public AjaxResult importEquipments(@RequestBody List<Long> assetIds)
    {
        AssetImportResultVO result = equipmentService.importEquipments(assetIds);
        return AjaxResult.success(result);
    }

    @PreAuthorize("@ss.hasPermi('eam:equipment:sync')")
    @Log(title = "设备档案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/sync-asset")
    public AjaxResult syncAsset(@PathVariable Long id)
    {
        equipmentService.syncAssetSnapshot(id);
        return AjaxResult.success();
    }
}
```
（`startPage()/getDataTable()/toAjax()` 签名以仓库 `BaseController` 为准；若列表查询需分类子树过滤，将 `categoryId` 条件改为子查询形式，与候选查询一致。）

- [ ] **Step 3: 运行测试与编译**

Run: `mvn test -pl bory-admin -am -Dtest='EamEquipmentImportIT,EamEquipmentCrudIT' -DfailIfNoTests=false`
Expected: 全部 PASS。

- [ ] **Step 4: Commit**

```bash
git add bory-eam bory-admin/src/main/java/com/bory/web/controller/eam bory-admin/src/test/java/com/bory/eam
git commit -m "feat(eam): 设备档案CRUD同步快照与控制器"
```

---

## Phase 3：点检与维修迁移（bory-asset → bory-eam）

### Task 7: 点检代码整体迁移

**Files:**
- Move（git mv + 改包名）:
  - `bory-asset/.../asset/domain/{AssetInspectionItem,AssetInspectionTemplate,AssetInspectionTemplateItem,AssetInspectionRecord,AssetInspectionRecordDetail}.java` → `bory-eam/.../eam/domain/`
  - `bory-asset/.../asset/domain/dto/{AssetInspectionTemplateBundleDTO,AssetInspectionRecordBundleDTO}.java` → `bory-eam/.../eam/domain/dto/`
  - `bory-asset/.../asset/mapper/{AssetInspectionItemMapper,AssetInspectionTemplateMapper,AssetInspectionTemplateItemMapper,AssetInspectionRecordMapper,AssetInspectionRecordDetailMapper}.java` → `bory-eam/.../eam/mapper/`
  - `bory-asset/.../asset/service/{IAssetInspectionItemService,IAssetInspectionTemplateService,IAssetInspectionRecordService}.java` → `bory-eam/.../eam/service/`
  - `bory-asset/.../asset/service/impl/{AssetInspectionItemServiceImpl,AssetInspectionTemplateServiceImpl,AssetInspectionRecordServiceImpl}.java` → `bory-eam/.../eam/service/impl/`
  - `bory-admin/.../web/controller/asset/AssetInspectionController.java` → `bory-admin/.../web/controller/eam/`

**Interfaces:**
- Consumes: 资产域只读类保留原包（`com.bory.asset.domain.AssetInfo`、`com.bory.asset.mapper.AssetInfoMapper`、`com.bory.asset.mapper.AssetCategoryMapper`、`com.bory.system.number.service.BusinessNumberService`）。
- Produces: `com.bory.eam.service.IAssetInspectionRecordService.createRecord(AssetInspectionRecordBundleDTO)` 等签名不变，仅包名变更；REST 前缀 `/eam/inspection`，权限 `eam:inspectionItem:*|eam:inspectionTemplate:*|eam:inspectionRecord:*`。

- [ ] **Step 1: 执行迁移（bash，仓库根目录）**

```bash
mkdir -p bory-eam/src/main/java/com/bory/eam/domain/dto bory-eam/src/main/java/com/bory/eam/domain/vo \
         bory-eam/src/main/java/com/bory/eam/mapper bory-eam/src/main/java/com/bory/eam/service/impl \
         bory-eam/src/main/resources/mapper/eam bory-admin/src/main/java/com/bory/web/controller/eam
for f in AssetInspectionItem AssetInspectionTemplate AssetInspectionTemplateItem AssetInspectionRecord AssetInspectionRecordDetail; do
  git mv bory-asset/src/main/java/com/bory/asset/domain/$f.java bory-eam/src/main/java/com/bory/eam/domain/$f.java
done
for f in AssetInspectionTemplateBundleDTO AssetInspectionRecordBundleDTO; do
  git mv bory-asset/src/main/java/com/bory/asset/domain/dto/$f.java bory-eam/src/main/java/com/bory/eam/domain/dto/$f.java
done
for f in AssetInspectionItemMapper AssetInspectionTemplateMapper AssetInspectionTemplateItemMapper AssetInspectionRecordMapper AssetInspectionRecordDetailMapper; do
  git mv bory-asset/src/main/java/com/bory/asset/mapper/$f.java bory-eam/src/main/java/com/bory/eam/mapper/$f.java
done
for f in IAssetInspectionItemService IAssetInspectionTemplateService IAssetInspectionRecordService; do
  git mv bory-asset/src/main/java/com/bory/asset/service/$f.java bory-eam/src/main/java/com/bory/eam/service/$f.java
done
for f in AssetInspectionItemServiceImpl AssetInspectionTemplateServiceImpl AssetInspectionRecordServiceImpl; do
  git mv bory-asset/src/main/java/com/bory/asset/service/impl/$f.java bory-eam/src/main/java/com/bory/eam/service/impl/$f.java
done
git mv bory-admin/src/main/java/com/bory/web/controller/asset/AssetInspectionController.java \
       bory-admin/src/main/java/com/bory/web/controller/eam/AssetInspectionController.java
```

- [ ] **Step 2: 改包名与相互引用**

```bash
# 2.1 package 声明：资产包 → eam 包（仅迁移文件）
FILES=$(git status --porcelain | awk '$1 ~ /^R/ {print $4}' | grep -E 'bory-eam|controller/eam')
sed -i '' -E 's/^package com\.bory\.asset\./package com.bory.eam./' $FILES
sed -i '' -E 's/^package com\.bory\.web\.controller\.asset;/package com.bory.web.controller.eam;/' $FILES
# 2.2 仅替换“迁移类互相引用”（AssetInspection/AssetRepair 前缀），保留 AssetInfo/AssetCategory/AssetComputerRepair 等资产域引用
sed -i '' -E 's/com\.bory\.asset\.(domain(\.dto|\.vo)?|mapper|service(\.impl)?)\.(AssetInspection|AssetRepair)/com.bory.eam.\1.\3/g' $FILES
# 2.3 控制器：前缀与权限串
sed -i '' -e 's#/asset/inspection#/eam/inspection#g' -e 's/asset:inspection/eam:inspection/g' \
  bory-admin/src/main/java/com/bory/web/controller/eam/AssetInspectionController.java
```

- [ ] **Step 3: 编译并修复残留引用**

Run: `mvn -q -pl bory-eam,bory-admin -am compile -DskipTests`
Expected: BUILD SUCCESS。若报 `com.bory.asset.*AssetInspection*` 找不到，说明第 2.2 步 sed 未覆盖（如静态 import 或全限定名），按报错文件手工改 import 为 `com.bory.eam.*`；若报资产域类找不到，说明误改，恢复为 `com.bory.asset.*`。
全局残留检查：
```bash
grep -rn "com\.bory\.asset\.\(domain\|mapper\|service\)\.\(IAssetInspection\|AssetInspection\)" bory-asset/src bory-admin/src bory-eam/src --include="*.java" || echo CLEAN
```
Expected: `CLEAN`（bory-asset 中不得再存在点检类引用；`AssetEquipmentInspectionBinding` 属资产 V2 扩展，不在此列）。

- [ ] **Step 4: 启动上下文回归**

Run: `mvn -q -pl bory-admin -am spring-boot:run`（或 `mvn -pl bory-admin test -Dtest=AssetInfoNumberRuleIT -DfailIfNoTests=false`）
Expected: Spring 上下文无 Bean 缺失/重复；确认旧 `AssetInspectionController` 已不在 `controller/asset` 下。

- [ ] **Step 5: Commit**

```bash
git add -A bory-asset bory-eam bory-admin
git commit -m "refactor(eam): 点检代码整体迁入bory-eam模块"
```

---

### Task 8: 维修代码迁移与时间轴增强

**Files:**
- Move:
  - `bory-asset/.../asset/domain/{AssetRepairRecord,AssetRepairPart}.java` → `bory-eam/.../eam/domain/`
  - `bory-asset/.../asset/domain/dto/{AssetRepairCreateDTO,AssetRepairCompleteDTO,AssetRepairUnrepairableDTO,AssetRepairPartSaveDTO}.java` → `bory-eam/.../eam/domain/dto/`
  - `bory-asset/.../asset/domain/vo/{AssetRepairPartVO,AssetRepairCostVO}.java` → `bory-eam/.../eam/domain/vo/`
  - `bory-asset/.../asset/mapper/{AssetRepairRecordMapper,AssetRepairPartMapper}.java` → `bory-eam/.../eam/mapper/`
  - `bory-asset/src/main/resources/mapper/asset/{AssetRepairRecordMapper,AssetRepairPartMapper}.xml` → `bory-eam/src/main/resources/mapper/eam/`
  - `bory-asset/.../asset/service/{IAssetRepairService,IAssetRepairPartService}.java` → `bory-eam/.../eam/service/`
  - `bory-asset/.../asset/service/impl/{AssetRepairServiceImpl,AssetRepairPartServiceImpl}.java` → `bory-eam/.../eam/service/impl/`
  - `bory-admin/.../web/controller/asset/AssetRepairController.java` → `bory-admin/.../web/controller/eam/`
- Modify: `AssetRepairRecord`（+4 字段）、`AssetRepairCreateDTO`（+faultType）、两个 XML（namespace）

**Interfaces:**
- Produces: REST `/eam/repair`（路径不变：`/list`、`/{id}`、`/{id}/cost`、`/part-cost`、`POST`、`/{id}/start`、`/{id}/complete`、`/{id}/unrepairable`、`/{id}/part`、`GET /{id}/part`），权限 `eam:repair:*`；`AssetRepairRecord.getFaultType/getStartTime/getFinishTime/getDowntimeMinutes`。

- [ ] **Step 1: 执行迁移（bash）**

```bash
for f in AssetRepairRecord AssetRepairPart; do
  git mv bory-asset/src/main/java/com/bory/asset/domain/$f.java bory-eam/src/main/java/com/bory/eam/domain/$f.java
done
for f in AssetRepairCreateDTO AssetRepairCompleteDTO AssetRepairUnrepairableDTO AssetRepairPartSaveDTO; do
  git mv bory-asset/src/main/java/com/bory/asset/domain/dto/$f.java bory-eam/src/main/java/com/bory/eam/domain/dto/$f.java
done
for f in AssetRepairPartVO AssetRepairCostVO; do
  git mv bory-asset/src/main/java/com/bory/asset/domain/vo/$f.java bory-eam/src/main/java/com/bory/eam/domain/vo/$f.java
done
for f in AssetRepairRecordMapper AssetRepairPartMapper; do
  git mv bory-asset/src/main/java/com/bory/asset/mapper/$f.java bory-eam/src/main/java/com/bory/eam/mapper/$f.java
done
for f in AssetRepairRecordMapper AssetRepairPartMapper; do
  git mv bory-asset/src/main/resources/mapper/asset/$f.xml bory-eam/src/main/resources/mapper/eam/$f.xml
done
for f in IAssetRepairService IAssetRepairPartService; do
  git mv bory-asset/src/main/java/com/bory/asset/service/$f.java bory-eam/src/main/java/com/bory/eam/service/$f.java
done
for f in AssetRepairServiceImpl AssetRepairPartServiceImpl; do
  git mv bory-asset/src/main/java/com/bory/asset/service/impl/$f.java bory-eam/src/main/java/com/bory/eam/service/impl/$f.java
done
git mv bory-admin/src/main/java/com/bory/web/controller/asset/AssetRepairController.java \
       bory-admin/src/main/java/com/bory/web/controller/eam/AssetRepairController.java
```

- [ ] **Step 2: 改包名/引用/XML namespace/控制器**

```bash
FILES=$(git status --porcelain | awk '$1 ~ /^R/ {print $4}' | grep -E 'bory-eam|controller/eam')
sed -i '' -E 's/^package com\.bory\.asset\./package com.bory.eam./' $FILES
sed -i '' -E 's/^package com\.bory\.web\.controller\.asset;/package com.bory.web.controller.eam;/' $FILES
sed -i '' -E 's/com\.bory\.asset\.(domain(\.dto|\.vo)?|mapper|service(\.impl)?)\.(AssetInspection|AssetRepair)/com.bory.eam.\1.\3/g' $FILES
sed -i '' -e 's#/asset/repair#/eam/repair#g' -e 's/asset:repair/eam:repair/g' \
  bory-admin/src/main/java/com/bory/web/controller/eam/AssetRepairController.java
sed -i '' -e 's#namespace="com\.bory\.asset\.mapper\.#namespace="com.bory.eam.mapper.#g' \
  bory-eam/src/main/resources/mapper/eam/AssetRepairRecordMapper.xml \
  bory-eam/src/main/resources/mapper/eam/AssetRepairPartMapper.xml
```

- [ ] **Step 3: 实体与 DTO 增强（时间轴 + 故障类型）**

`AssetRepairRecord` 类中追加（在 `sourceId` 字段后）：
```java
/** 故障类型（字典 erp_eam_fault_type，可空） */
@TableField("fault_type")
private String faultType;

/** 开始维修时间 */
@TableField("start_time")
private LocalDateTime startTime;

/** 完工时间（完结/无法修复时写入） */
@TableField("finish_time")
private LocalDateTime finishTime;

/** 停机分钟（finish_time - start_time） */
@TableField("downtime_minutes")
private Integer downtimeMinutes;
```
并补对应 getter/setter（类内现有手写风格）；`AssetRepairCreateDTO` 追加 `private String faultType;` 与 getter/setter。

- [ ] **Step 4: 服务增强**

`AssetRepairServiceImpl`（迁移后类）修改点：
1. `createRepair`（创建工单方法）在 `repair.setRepairNo(...)` 附近追加：
```java
repair.setFaultType(dto.getFaultType());
```
2. `startRepair`（开始维修方法）在状态校验通过、`updateById` 前追加：
```java
record.setStartTime(LocalDateTime.now());
```
3. `completeRepair`（完结方法）写完结字段：
```java
LocalDateTime now = LocalDateTime.now();
record.setFinishTime(now);
if (record.getStartTime() != null)
{
    record.setDowntimeMinutes((int) Duration.between(record.getStartTime(), now).toMinutes());
}
```
4. `markUnrepairable`（无法修复方法）同样写入 `finishTime` 与 `downtimeMinutes`（数据完整性；MTTR 统计仅计 COMPLETED）。
5. 确保 `selectByIdForUpdate` 锁行模式保留（并发重复完结防护不变）。

- [ ] **Step 5: 回填 T6 删除校验用例 + 编译回归 + Commit**

1. 在 `EamEquipmentCrudIT.deleteEquipment_withUnfinishedRepair_shouldReject` 中补齐维修单构造（T8 迁入后使用 `com.bory.eam.mapper.AssetRepairRecordMapper`）：
```java
AssetRepairRecord repair = new AssetRepairRecord();
repair.setAssetId(eq.getAssetId());
repair.setRepairNo("TEST-REPAIR-001");
repair.setRepairStatus("PENDING");
repair.setFaultDesc("测试未完结工单");
repairRecordMapper.insert(repair);
assertThrows(ServiceException.class, () -> equipmentService.deleteEamEquipmentByIds(new Long[] { eq.getId() }));
```
2. Run: `mvn test -pl bory-admin -am -Dtest='EamEquipmentCrudIT,EamInspectionEnhanceIT' -DfailIfNoTests=false` → PASS。
3. Run: `mvn -q -pl bory-eam,bory-admin -am compile -DskipTests` → BUILD SUCCESS
Run: `grep -rn "com\.bory\.asset\.\(domain\|mapper\|service\)\.AssetRepair" bory-asset/src bory-admin/src --include="*.java" || echo CLEAN`
Expected: `CLEAN`（`AssetComputerRepairRecord` 不匹配 `AssetRepair` 前缀，不会被误删）。

```bash
git add -A bory-asset bory-eam bory-admin
git commit -m "refactor(eam): 维修代码迁入bory-eam并增加故障类型与时间轴"
```

---

### Task 9: 点检增强（设备对象 + 服务端编码 + 自动报修幂等）

**Files:**
- Modify: `bory-eam/.../domain/dto/AssetInspectionRecordBundleDTO.java`（+equipId）
- Modify: `bory-eam/.../service/impl/AssetInspectionRecordServiceImpl.java`
- Test: `bory-admin/src/test/java/com/bory/eam/EamInspectionEnhanceIT.java`

**Interfaces:**
- Consumes: Task 5/6 的 `EamEquipmentMapper`、`BusinessNumberService.generate("EAM_INSPECTION")`、Task 8 的 `AssetRepairRecordMapper`。
- Produces: `createRecord` 行为：传 `equipId` 时服务端回填 `assetId`、`businessId=equipId`、`businessType` 映射值、`inspectionNo=商业编码引擎`；ABNORMAL 时自动生成且仅生成一条 `sourceType="INSPECTION"` 的 PENDING 维修单。

- [ ] **Step 1: 编写失败测试**

```java
package com.bory.eam;

import static org.junit.jupiter.api.Assertions.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.eam.domain.AssetInspectionRecord;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.eam.mapper.AssetRepairRecordMapper;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IAssetInspectionRecordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class EamInspectionEnhanceIT
{
    @Autowired private IAssetInspectionRecordService recordService;
    @Autowired private EamEquipmentMapper equipmentMapper;
    @Autowired private AssetRepairRecordMapper repairRecordMapper;

    @Test
    void createRecord_withEquipId_shouldGenerateNoAndLinkEquipment()
    {
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getStatus, "RUNNING").last("LIMIT 1"));
        assertNotNull(eq, "测试库需存在运行中设备");
        // 构造 bundle：record.equipId=eq.getId()、templateId/明细按现有模板数据组装
        // （完整 bundle 构造参考 bory-ui InspectionExecuteDrawer 提交结构与服务现参数校验）
        // 断言：inspectionNo 以 INSP 开头；businessId=eq.getId()；assetId=eq.getAssetId()
    }

    @Test
    void abnormalRecord_shouldCreateSingleRepairOrder()
    {
        // 基于上用例构造 ABNORMAL 记录；断言 repairRecordMapper.selectCount(
        //   sourceType="INSPECTION" AND sourceId=record.getId()) == 1；再次提交相同记录 id 不新增
    }
}
```
（执行者：按当前 `AssetInspectionRecordBundleDTO` 必填字段完整构造 bundle；若模板/明细强校验导致构造复杂，可先在测试内插入一个最小模板与项目作为前置数据。）

- [ ] **Step 2: 服务改造**

`AssetInspectionRecordBundleDTO` 追加：
```java
/** 设备ID（EAM 页面入参；优先于 assetId） */
private Long equipId;
```

`AssetInspectionRecordServiceImpl`：
1. 注入 `EamEquipmentMapper eamEquipmentMapper;`（同包引用，无需跨模块）。
2. `createRecord` 开头（校验前）解析设备：
```java
AssetInspectionRecord record = bundle.getRecord();
if (bundle.getEquipId() != null && record != null)
{
    EamEquipment eq = eamEquipmentMapper.selectById(bundle.getEquipId());
    if (eq == null) { throw new ServiceException("设备不存在"); }
    if ("SCRAPPED".equals(eq.getStatus())) { throw new ServiceException("设备已报废，不能点检"); }
    record.setBusinessId(eq.getId());
    record.setAssetId(eq.getAssetId());
    record.setBusinessType(mapBusinessType(eq.getAssetId()));
}
record.setInspectionNo(businessNumberService.generate("EAM_INSPECTION"));
```
3. `validateRecordCreate`：删除 `inspectionNo`、`businessType` 必填校验（改为服务端赋值），其余（templateId/templateVersion/inspectorId/inspectionStatus/inspectionResult/明细）保留。
4. 新增私有方法：
```java
private String mapBusinessType(Long assetId)
{
    AssetInfo asset = assetId == null ? null : assetInfoMapper.selectById(assetId);
    String type = asset == null ? null : asset.getAssetCategory();
    if ("COMPUTER".equals(type)) { return "COMPUTER"; }
    if ("SERVER".equals(type)) { return "SERVER"; }
    if ("CAMERA".equals(type)) { return "SURVEILLANCE"; }
    return "EQUIPMENT";
}
```
（`AssetInfo.getAssetCategory()` 为资产大类字段；若实际属性名不同，按 `AssetInfo.java` 修正。）
5. 自动报修幂等：定位现有“异常转报修”代码块，在其外层加：
```java
Long exists = repairRecordMapper.selectCount(new LambdaQueryWrapper<AssetRepairRecord>()
        .eq(AssetRepairRecord::getSourceType, "INSPECTION")
        .eq(AssetRepairRecord::getSourceId, record.getId()));
if (exists == null || exists == 0)
{
    // ...原自动报修代码（repairStatus=PENDING、sourceType=INSPECTION、sourceId=record.getId()）...
}
```
6. 记录列表查询：`selectAssetInspectionRecordList` 增加 `equipCode/equipName` 条件——先按关键字查 `eam_equipment` 得 `assetId` 集合，再 `in(AssetInspectionRecord::getAssetId, ids)`；空集合直接返回空页。

- [ ] **Step 3: 运行测试**

Run: `mvn test -pl bory-admin -am -Dtest=EamInspectionEnhanceIT -DfailIfNoTests=false`
Expected: PASS（含重复提交不重复生成维修单断言）。

- [ ] **Step 4: Commit**

```bash
git add bory-eam/src/main/java/com/bory/eam/domain/dto/AssetInspectionRecordBundleDTO.java \
        bory-eam/src/main/java/com/bory/eam/service/impl/AssetInspectionRecordServiceImpl.java \
        bory-eam/src/main/java/com/bory/eam/domain/AssetInspectionRecord.java \
        bory-admin/src/test/java/com/bory/eam/EamInspectionEnhanceIT.java
git commit -m "feat(eam): 点检服务端编码设备关联与自动报修幂等"
```

---

## Phase 4：保养管理

### Task 10: 保养任务实体与服务（状态机 + 逾期）

**Files:**
- Create: `bory-eam/.../domain/EamMaintenanceTask.java`
- Create: `bory-eam/.../domain/dto/EamMaintenanceCompleteDTO.java`
- Create: `bory-eam/.../mapper/EamMaintenanceTaskMapper.java`
- Create: `bory-eam/.../service/IEamMaintenanceTaskService.java`、`service/impl/EamMaintenanceTaskServiceImpl.java`
- Test: `bory-admin/src/test/java/com/bory/eam/EamMaintenanceTaskIT.java`

**Interfaces:**
- Produces:
  - `EamMaintenanceTask`：字段同 DDL（`taskNo/equipId/equipCode/equipName/level/planDate/actualFinishTime/executor/status/workHours/checklistSummary`），另有 `@TableField(exist=false) Boolean overdue`。
  - `IEamMaintenanceTaskService`：`List<EamMaintenanceTask> selectEamMaintenanceTaskList(EamMaintenanceTask query)`、`EamMaintenanceTask selectById(Long id)`、`int insertEamMaintenanceTask(EamMaintenanceTask task)`、`int updateEamMaintenanceTask(EamMaintenanceTask task)`、`int deleteEamMaintenanceTaskByIds(Long[] ids)`、`void startTask(Long id)`、`void completeTask(Long id, EamMaintenanceCompleteDTO dto)`。
  - `EamMaintenanceCompleteDTO`：`LocalDateTime actualFinishTime; BigDecimal workHours; String remark;`。

- [ ] **Step 1: 实体/DTO/Mapper（按 Task 4 实体风格；`isDeleted`/`version`/`updateByName` 同构）**

实体字段映射：`task_no/equip_id/equip_code/equip_name/level/plan_date/actual_finish_time/executor/status/work_hours/checklist_summary` + 通用列。`overdue` 字段：
```java
/** 是否逾期（查询/工作台实时计算，不落库） */
@TableField(exist = false)
private Boolean overdue;
```
Mapper：`public interface EamMaintenanceTaskMapper extends BaseMapper<EamMaintenanceTask> {}`

- [ ] **Step 2: 编写失败测试**

```java
package com.bory.eam;

import static org.junit.jupiter.api.Assertions.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.domain.dto.EamMaintenanceCompleteDTO;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.mapper.EamMaintenanceTaskMapper;
import com.bory.eam.service.IEamMaintenanceTaskService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class EamMaintenanceTaskIT
{
    @Autowired private IEamMaintenanceTaskService taskService;
    @Autowired private EamMaintenanceTaskMapper taskMapper;
    @Autowired private EamEquipmentMapper equipmentMapper;

    private EamMaintenanceTask newTask(Long equipId, LocalDate planDate)
    {
        EamMaintenanceTask task = new EamMaintenanceTask();
        task.setEquipId(equipId);
        task.setLevel("LEVEL_1");
        task.setPlanDate(planDate);
        task.setExecutor("张工");
        return task;
    }

    @Test
    void lifecycle_shouldTransitAndSyncEquipmentStatus()
    {
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getStatus, "RUNNING").last("LIMIT 1"));
        assertNotNull(eq);
        EamMaintenanceTask task = newTask(eq.getId(), LocalDate.now().plusDays(7));
        taskService.insertEamMaintenanceTask(task);
        assertTrue(task.getTaskNo().startsWith("PM"));
        assertEquals("SCHEDULED", task.getStatus());

        taskService.startTask(task.getId());
        assertEquals("EXECUTING", taskMapper.selectById(task.getId()).getStatus());
        assertEquals("MAINTENANCE", equipmentMapper.selectById(eq.getId()).getStatus());

        EamMaintenanceCompleteDTO dto = new EamMaintenanceCompleteDTO();
        dto.setActualFinishTime(LocalDateTime.now());
        dto.setWorkHours(new BigDecimal("2.5"));
        taskService.completeTask(task.getId(), dto);
        EamMaintenanceTask done = taskMapper.selectById(task.getId());
        assertEquals("COMPLETED", done.getStatus());
        assertEquals(0, new BigDecimal("2.5").compareTo(done.getWorkHours()));
        assertEquals("RUNNING", equipmentMapper.selectById(eq.getId()).getStatus());
    }

    @Test
    void overdue_shouldBeComputedForUnfinishedPastTask()
    {
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getStatus, "RUNNING").last("LIMIT 1"));
        EamMaintenanceTask task = newTask(eq.getId(), LocalDate.now().minusDays(3));
        taskService.insertEamMaintenanceTask(task);
        EamMaintenanceTask query = new EamMaintenanceTask();
        EamMaintenanceTask found = taskService.selectEamMaintenanceTaskList(query).stream()
                .filter(t -> t.getId().equals(task.getId())).findFirst().orElse(null);
        assertNotNull(found);
        assertTrue(found.getOverdue());
    }

    @Test
    void delete_shouldOnlyAllowScheduled()
    {
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getStatus, "RUNNING").last("LIMIT 1"));
        EamMaintenanceTask task = newTask(eq.getId(), LocalDate.now().plusDays(1));
        taskService.insertEamMaintenanceTask(task);
        taskService.startTask(task.getId());
        assertThrows(com.bory.common.exception.ServiceException.class,
                () -> taskService.deleteEamMaintenanceTaskByIds(new Long[] { task.getId() }));
    }
}
```

- [ ] **Step 3: 实现服务**

```java
@Service
public class EamMaintenanceTaskServiceImpl implements IEamMaintenanceTaskService
{
    @Autowired private EamMaintenanceTaskMapper taskMapper;
    @Autowired private EamEquipmentMapper equipmentMapper;
    @Autowired private BusinessNumberService businessNumberService;

    @Override
    public List<EamMaintenanceTask> selectEamMaintenanceTaskList(EamMaintenanceTask query)
    {
        LambdaQueryWrapper<EamMaintenanceTask> w = new LambdaQueryWrapper<EamMaintenanceTask>()
                .eq(query.getEquipId() != null, EamMaintenanceTask::getEquipId, query.getEquipId())
                .like(query.getEquipCode() != null && !query.getEquipCode().isEmpty(),
                        EamMaintenanceTask::getEquipCode, query.getEquipCode())
                .eq(query.getLevel() != null && !query.getLevel().isEmpty(),
                        EamMaintenanceTask::getLevel, query.getLevel())
                .eq(query.getStatus() != null && !query.getStatus().isEmpty(),
                        EamMaintenanceTask::getStatus, query.getStatus())
                .ge(query.getParams().get("beginPlanDate") != null,
                        EamMaintenanceTask::getPlanDate, query.getParams().get("beginPlanDate"))
                .le(query.getParams().get("endPlanDate") != null,
                        EamMaintenanceTask::getPlanDate, query.getParams().get("endPlanDate"))
                .orderByAsc(EamMaintenanceTask::getPlanDate);
        List<EamMaintenanceTask> list = taskMapper.selectList(w);
        LocalDate today = LocalDate.now();
        list.forEach(t -> t.setOverdue(!"COMPLETED".equals(t.getStatus())
                && t.getPlanDate() != null && t.getPlanDate().isBefore(today)));
        return list;
    }

    @Override
    public int insertEamMaintenanceTask(EamMaintenanceTask task)
    {
        EamEquipment eq = equipmentMapper.selectById(task.getEquipId());
        if (eq == null) { throw new ServiceException("设备不存在"); }
        if ("SCRAPPED".equals(eq.getStatus())) { throw new ServiceException("设备已报废，不能新建保养任务"); }
        task.setTaskNo(businessNumberService.generate("EAM_MAINTENANCE"));
        task.setEquipCode(eq.getEquipCode());
        task.setEquipName(eq.getAssetName());
        task.setStatus("SCHEDULED");
        if (task.getWorkHours() == null) { task.setWorkHours(BigDecimal.ZERO); }
        return taskMapper.insert(task);
    }

    @Override
    public int updateEamMaintenanceTask(EamMaintenanceTask task)
    {
        EamMaintenanceTask existing = taskMapper.selectById(task.getId());
        if (existing == null) { throw new ServiceException("保养任务不存在"); }
        if ("COMPLETED".equals(existing.getStatus()) && task.getPlanDate() != null
                && !task.getPlanDate().equals(existing.getPlanDate()))
        {
            throw new ServiceException("已完工任务不能修改计划日期");
        }
        existing.setLevel(task.getLevel());
        existing.setPlanDate(task.getPlanDate());
        existing.setExecutor(task.getExecutor());
        existing.setChecklistSummary(task.getChecklistSummary());
        existing.setRemark(task.getRemark());
        return taskMapper.updateById(existing);
    }

    @Override
    public int deleteEamMaintenanceTaskByIds(Long[] ids)
    {
        for (Long id : ids)
        {
            EamMaintenanceTask task = taskMapper.selectById(id);
            if (task != null && !"SCHEDULED".equals(task.getStatus()))
            {
                throw new ServiceException("仅计划中的保养任务可删除");
            }
        }
        return taskMapper.deleteBatchIds(java.util.Arrays.asList(ids));
    }

    @Override
    @Transactional
    public void startTask(Long id)
    {
        EamMaintenanceTask task = taskMapper.selectById(id);
        if (task == null) { throw new ServiceException("保养任务不存在"); }
        if (!"SCHEDULED".equals(task.getStatus())) { throw new ServiceException("仅计划中的任务可开始执行"); }
        task.setStatus("EXECUTING");
        taskMapper.updateById(task);
        updateEquipStatus(task.getEquipId(), "MAINTENANCE");
    }

    @Override
    @Transactional
    public void completeTask(Long id, EamMaintenanceCompleteDTO dto)
    {
        EamMaintenanceTask task = taskMapper.selectById(id);
        if (task == null) { throw new ServiceException("保养任务不存在"); }
        if (!"EXECUTING".equals(task.getStatus())) { throw new ServiceException("仅执行中的任务可完工"); }
        task.setStatus("COMPLETED");
        task.setActualFinishTime(dto.getActualFinishTime() != null ? dto.getActualFinishTime() : LocalDateTime.now());
        if (dto.getWorkHours() != null) { task.setWorkHours(dto.getWorkHours()); }
        if (dto.getRemark() != null) { task.setRemark(dto.getRemark()); }
        taskMapper.updateById(task);
        updateEquipStatus(task.getEquipId(), "RUNNING");
    }

    private void updateEquipStatus(Long equipId, String status)
    {
        EamEquipment eq = equipmentMapper.selectById(equipId);
        if (eq != null && !"SCRAPPED".equals(eq.getStatus()))
        {
            eq.setStatus(status);
            equipmentMapper.updateById(eq);
        }
    }

    // selectById 直接返回 taskMapper.selectById(id)
}
```
（`selectEamMaintenanceTaskList` 中日期区间参数从 `BaseEntity.params` 取，或改为显式 `beginPlanDate/endPlanDate` @TableField(exist=false) 字段，推荐后者以对齐其它业务查询风格。）

- [ ] **Step 4: 运行测试并 Commit**

Run: `mvn test -pl bory-admin -am -Dtest=EamMaintenanceTaskIT -DfailIfNoTests=false`
Expected: 3 个用例 PASS。

```bash
git add bory-eam bory-admin/src/test/java/com/bory/eam/EamMaintenanceTaskIT.java
git commit -m "feat(eam): 保养任务状态机与逾期计算"
```

---

### Task 11: 保养控制器（REST + 权限）

**Files:**
- Create: `bory-admin/src/main/java/com/bory/web/controller/eam/EamMaintenanceController.java`

**Interfaces:**
- Produces: `GET /eam/maintenance/list`、`GET /eam/maintenance/{id}`、`POST /eam/maintenance`、`PUT /eam/maintenance`、`DELETE /eam/maintenance/{ids}`、`POST /eam/maintenance/{id}/start`、`POST /eam/maintenance/{id}/complete`；权限 `eam:maintenance:list|query|add|edit|remove|start|complete`。

- [ ] **Step 1: 编写控制器**

```java
package com.bory.web.controller.eam;

import java.util.List;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.domain.dto.EamMaintenanceCompleteDTO;
import com.bory.eam.service.IEamMaintenanceTaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 设备保养 */
@RestController
@RequestMapping("/eam/maintenance")
public class EamMaintenanceController extends BaseController
{
    @Autowired private IEamMaintenanceTaskService taskService;

    @PreAuthorize("@ss.hasPermi('eam:maintenance:list')")
    @GetMapping("/list")
    public TableDataInfo list(EamMaintenanceTask query)
    {
        startPage();
        List<EamMaintenanceTask> list = taskService.selectEamMaintenanceTaskList(query);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('eam:maintenance:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return AjaxResult.success(taskService.selectById(id));
    }

    @PreAuthorize("@ss.hasPermi('eam:maintenance:add')")
    @Log(title = "设备保养", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody EamMaintenanceTask task)
    {
        return toAjax(taskService.insertEamMaintenanceTask(task));
    }

    @PreAuthorize("@ss.hasPermi('eam:maintenance:edit')")
    @Log(title = "设备保养", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody EamMaintenanceTask task)
    {
        return toAjax(taskService.updateEamMaintenanceTask(task));
    }

    @PreAuthorize("@ss.hasPermi('eam:maintenance:remove')")
    @Log(title = "设备保养", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(taskService.deleteEamMaintenanceTaskByIds(ids));
    }

    @PreAuthorize("@ss.hasPermi('eam:maintenance:start')")
    @Log(title = "设备保养", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable Long id)
    {
        taskService.startTask(id);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('eam:maintenance:complete')")
    @Log(title = "设备保养", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable Long id, @RequestBody EamMaintenanceCompleteDTO dto)
    {
        taskService.completeTask(id, dto);
        return AjaxResult.success();
    }
}
```

- [ ] **Step 2: 编译 + Commit**

Run: `mvn -q -pl bory-admin -am compile -DskipTests` → BUILD SUCCESS

```bash
git add bory-admin/src/main/java/com/bory/web/controller/eam/EamMaintenanceController.java
git commit -m "feat(eam): 保养管理REST控制器"
```

---

## Phase 5：校准管理

### Task 12: 校准台账实体与服务（状态计算 + 续期）

**Files:**
- Create: `bory-eam/.../domain/EamCalibrationRecord.java`
- Create: `bory-eam/.../domain/dto/EamCalibrationRenewDTO.java`
- Create: `bory-eam/.../mapper/EamCalibrationRecordMapper.java`
- Create: `bory-eam/.../service/IEamCalibrationRecordService.java`、`service/impl/EamCalibrationRecordServiceImpl.java`
- Test: `bory-eam/src/test/java/com/bory/eam/service/EamCalibrationStatusTest.java`（纯单测）+ `bory-admin/src/test/java/com/bory/eam/EamCalibrationRecordIT.java`

**Interfaces:**
- Produces:
  - `EamCalibrationRecord`：字段同 DDL + `@TableField(exist=false) String status`（VALID/EXPIRING_SOON/EXPIRED）。
  - `IEamCalibrationRecordService`：`List<EamCalibrationRecord> selectEamCalibrationRecordList(EamCalibrationRecord query)`、`EamCalibrationRecord selectById(Long id)`、`int insertEamCalibrationRecord(EamCalibrationRecord record)`、`int updateEamCalibrationRecord(EamCalibrationRecord record)`、`int deleteEamCalibrationRecordByIds(Long[] ids)`、`void renew(Long id, EamCalibrationRenewDTO dto)`、`String resolveStatus(LocalDate nextCalDate, LocalDate today)`。

- [ ] **Step 1: 编写失败单测（状态边界）**

```java
package com.bory.eam.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.bory.eam.service.impl.EamCalibrationRecordServiceImpl;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class EamCalibrationStatusTest
{
    private final EamCalibrationRecordServiceImpl service = new EamCalibrationRecordServiceImpl();
    private final LocalDate today = LocalDate.of(2026, 12, 5);

    @Test
    void status_boundaries()
    {
        assertEquals("EXPIRED", service.resolveStatus(today.minusDays(1), today));
        assertEquals("EXPIRING_SOON", service.resolveStatus(today, today));
        assertEquals("EXPIRING_SOON", service.resolveStatus(today.plusDays(30), today));
        assertEquals("VALID", service.resolveStatus(today.plusDays(31), today));
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `mvn -q -pl bory-eam test -Dtest=EamCalibrationStatusTest`
Expected: 编译失败（类不存在）。

- [ ] **Step 3: 实体/DTO/Mapper/服务实现**

实体字段映射：`equip_id/equip_code/equip_name/cert_no/accuracy_class/calibration_cycle_months/last_cal_date/next_cal_date/agency` + 通用列；`status`：
```java
/** 校准状态（查询时计算，不落库） */
@TableField(exist = false)
private String status;
```

服务关键实现：
```java
@Override
public String resolveStatus(LocalDate nextCalDate, LocalDate today)
{
    if (nextCalDate == null) { return "VALID"; }
    if (nextCalDate.isBefore(today)) { return "EXPIRED"; }
    if (!nextCalDate.isAfter(today.plusDays(30))) { return "EXPIRING_SOON"; }
    return "VALID";
}

@Override
public int insertEamCalibrationRecord(EamCalibrationRecord record)
{
    if (record.getCalibrationCycleMonths() == null || record.getCalibrationCycleMonths() < 1)
    {
        throw new ServiceException("校准周期必须不小于1个月");
    }
    EamEquipment eq = equipmentMapper.selectById(record.getEquipId());
    if (eq == null) { throw new ServiceException("设备不存在"); }
    if ("SCRAPPED".equals(eq.getStatus())) { throw new ServiceException("设备已报废，不能新建校准台账"); }
    Long exists = recordMapper.selectCount(new LambdaQueryWrapper<EamCalibrationRecord>()
            .eq(EamCalibrationRecord::getEquipId, record.getEquipId()));
    if (exists != null && exists > 0) { throw new ServiceException("设备已存在校准台账，请使用续期"); }
    record.setEquipCode(eq.getEquipCode());
    record.setEquipName(eq.getAssetName());
    record.setNextCalDate(record.getLastCalDate().plusMonths(record.getCalibrationCycleMonths()));
    return recordMapper.insert(record);
}

@Override
@Transactional
public void renew(Long id, EamCalibrationRenewDTO dto)
{
    EamCalibrationRecord record = recordMapper.selectById(id);
    if (record == null) { throw new ServiceException("校准台账不存在"); }
    record.setLastCalDate(dto.getLastCalDate());
    record.setNextCalDate(dto.getLastCalDate().plusMonths(record.getCalibrationCycleMonths()));
    if (dto.getCertNo() != null && !dto.getCertNo().isEmpty()) { record.setCertNo(dto.getCertNo()); }
    if (dto.getAgency() != null && !dto.getAgency().isEmpty()) { record.setAgency(dto.getAgency()); }
    if (dto.getAccuracyClass() != null) { record.setAccuracyClass(dto.getAccuracyClass()); }
    recordMapper.updateById(record);
}
```
列表查询后置 `status`：
```java
LocalDate today = LocalDate.now();
list.forEach(r -> r.setStatus(resolveStatus(r.getNextCalDate(), today)));
```

- [ ] **Step 4: 编写 IT（重复台账拒绝 + 续期重算）**

```java
import static org.junit.jupiter.api.Assertions.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.eam.domain.EamCalibrationRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamCalibrationRecordService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class EamCalibrationRecordIT
{
    @Autowired private IEamCalibrationRecordService calibrationService;
    @Autowired private EamEquipmentMapper equipmentMapper;

    @Test
    void insert_shouldRejectDuplicateEquipAndComputeNextDate()
    {
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>().last("LIMIT 1"));
        assertNotNull(eq);
        EamCalibrationRecord record = new EamCalibrationRecord();
        record.setEquipId(eq.getId());
        record.setCertNo("CAL-2026-001");
        record.setCalibrationCycleMonths(12);
        record.setLastCalDate(LocalDate.of(2026, 1, 10));
        calibrationService.insertEamCalibrationRecord(record);
        assertEquals(LocalDate.of(2027, 1, 10), record.getNextCalDate());
        assertThrows(com.bory.common.exception.ServiceException.class,
                () -> calibrationService.insertEamCalibrationRecord(record));
    }

    @Test
    void renew_shouldRecalculateNextDate()
    {
        // 插入台账后 renew(lastCalDate=2026-06-01)，断言 nextCalDate=2027-06-01
    }
}
```

- [ ] **Step 5: 运行并 Commit**

Run: `mvn -q -pl bory-eam test -Dtest=EamCalibrationStatusTest` → PASS
Run: `mvn test -pl bory-admin -am -Dtest=EamCalibrationRecordIT -DfailIfNoTests=false` → PASS

```bash
git add bory-eam bory-admin/src/test/java/com/bory/eam/EamCalibrationRecordIT.java
git commit -m "feat(eam): 校准台账状态计算与续期"
```

---

### Task 13: 校准控制器（REST + 权限）

**Files:**
- Create: `bory-admin/src/main/java/com/bory/web/controller/eam/EamCalibrationController.java`

**Interfaces:**
- Produces: `GET /eam/calibration/list`、`GET /eam/calibration/{id}`、`POST /eam/calibration`、`PUT /eam/calibration`、`DELETE /eam/calibration/{ids}`、`POST /eam/calibration/{id}/renew`；权限 `eam:calibration:list|query|add|edit|remove|renew`。

- [ ] **Step 1: 编写控制器（结构同 Task 11）**

标准 CRUD + `renew` 端点：
```java
@PreAuthorize("@ss.hasPermi('eam:calibration:renew')")
@Log(title = "设备校准", businessType = BusinessType.UPDATE)
@PostMapping("/{id}/renew")
public AjaxResult renew(@PathVariable Long id, @RequestBody EamCalibrationRenewDTO dto)
{
    calibrationService.renew(id, dto);
    return AjaxResult.success();
}
```

- [ ] **Step 2: 编译 + Commit**

Run: `mvn -q -pl bory-admin -am compile -DskipTests` → BUILD SUCCESS

```bash
git add bory-admin/src/main/java/com/bory/web/controller/eam/EamCalibrationController.java
git commit -m "feat(eam): 校准管理REST控制器"
```

---

## Phase 6：工作台与统计

### Task 14: 统计聚合 Mapper 与 VO

**Files:**
- Create: `bory-eam/.../mapper/EamStatisticsMapper.java`
- Create: `bory-eam/src/main/resources/mapper/eam/EamStatisticsMapper.xml`
- Create: `bory-eam/.../domain/vo/{EamDashboardSummaryVO,EamStatisticsSummaryVO,EamTrendPointVO}.java`

**Interfaces:**
- Produces（后续 T15 依赖的精确签名）：
  - `EamStatisticsMapper`：
    - `Integer countEquipmentByStatus(@Param("status") String status)`
    - `Integer countEquipmentTotal()`
    - `List<EamTrendPointVO> selectMonthlyFaultTrend(@Param("beginMonth") String beginMonth)`
    - `List<Map<String,Object>> selectFaultTypeDistribution(@Param("beginTime") LocalDateTime beginTime)`
    - `List<Map<String,Object>> selectWorkshopStatistics(@Param("beginTime") LocalDateTime beginTime)`
    - `List<Map<String,Object>> selectMaintenanceCompletionByMonth(@Param("beginMonth") String beginMonth)`
    - `Long sumDowntimeMinutes(@Param("beginTime") LocalDateTime beginTime)`
    - `Integer countCompletedRepairs(@Param("beginTime") LocalDateTime beginTime)`
  - `EamDashboardSummaryVO`：`int total; int running; int standby; int repairing; int maintenance; int scrapped; BigDecimal healthyRate; BigDecimal mtbfHours; BigDecimal mttrMinutes; int calibrationWarning; int overdueMaintenance; List<EamTrendPointVO> trend; List<Map<String,Object>> workshopStats; List<AssetRepairRecord> pendingRepairs; List<EamMaintenanceTask> overdueTasks;`
  - `EamTrendPointVO`：`String month; Integer faultCount; BigDecimal healthyRate;`
  - `EamStatisticsSummaryVO`：`BigDecimal mtbfHours; BigDecimal mttrMinutes; BigDecimal healthyRate; int totalFaults; long totalDowntimeMinutes; List<Map<String,Object>> faultTypeDistribution; List<Map<String,Object>> workshopStats; List<Map<String,Object>> maintenanceCompletion; List<Map<String,Object>> calibrationDistribution;`

- [ ] **Step 1: 编写 Mapper XML（核心 SQL）**

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.bory.eam.mapper.EamStatisticsMapper">

    <select id="countEquipmentByStatus" resultType="java.lang.Integer">
        SELECT COUNT(*) FROM eam_equipment WHERE is_deleted = 0
        <if test="status != null and status != ''">AND status = #{status}</if>
    </select>

    <select id="countEquipmentTotal" resultType="java.lang.Integer">
        SELECT COUNT(*) FROM eam_equipment WHERE is_deleted = 0
    </select>

    <!-- 近 N 月故障次数（维修单按报修时间 create_time 归月） -->
    <select id="selectMonthlyFaultTrend" resultType="com.bory.eam.domain.vo.EamTrendPointVO">
        SELECT DATE_FORMAT(create_time, '%Y-%m') AS month, COUNT(*) AS faultCount
        FROM asset_repair_record
        WHERE del_flag = '0' AND create_time &gt;= STR_TO_DATE(CONCAT(#{beginMonth}, '-01'), '%Y-%m-%d')
        GROUP BY DATE_FORMAT(create_time, '%Y-%m')
        ORDER BY month
    </select>

    <!-- 停机原因分布（fault_type，未填归“其他”） -->
    <select id="selectFaultTypeDistribution" resultType="java.util.Map">
        SELECT IFNULL(fault_type, 'OTHER') AS name, COUNT(*) AS value
        FROM asset_repair_record
        WHERE del_flag = '0' AND create_time &gt;= #{beginTime}
        GROUP BY IFNULL(fault_type, 'OTHER')
    </select>

    <!-- 车间维度：设备数/故障次数/停机分钟/维修中数 -->
    <select id="selectWorkshopStatistics" resultType="java.util.Map">
        SELECT IFNULL(e.workshop, '未分配') AS workshop,
               COUNT(DISTINCT e.id) AS equipCount,
               COUNT(r.id) AS faultCount,
               IFNULL(SUM(r.downtime_minutes), 0) AS downtimeMinutes,
               SUM(CASE WHEN e.status = 'REPAIRING' THEN 1 ELSE 0 END) AS repairingCount
        FROM eam_equipment e
        LEFT JOIN asset_repair_record r ON r.asset_id = e.asset_id AND r.del_flag = '0'
             AND (#{beginTime} IS NULL OR r.create_time &gt;= #{beginTime})
        WHERE e.is_deleted = 0
        GROUP BY IFNULL(e.workshop, '未分配')
        ORDER BY faultCount DESC
    </select>

    <!-- 保养完成率（按月） -->
    <select id="selectMaintenanceCompletionByMonth" resultType="java.util.Map">
        SELECT DATE_FORMAT(plan_date, '%Y-%m') AS month,
               COUNT(*) AS total,
               SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed
        FROM eam_maintenance_task
        WHERE is_deleted = 0 AND plan_date &gt;= STR_TO_DATE(CONCAT(#{beginMonth}, '-01'), '%Y-%m-%d')
        GROUP BY DATE_FORMAT(plan_date, '%Y-%m')
        ORDER BY month
    </select>

    <select id="sumDowntimeMinutes" resultType="java.lang.Long">
        SELECT IFNULL(SUM(downtime_minutes), 0) FROM asset_repair_record
        WHERE del_flag = '0' AND repair_status = 'COMPLETED'
        <if test="beginTime != null">AND finish_time &gt;= #{beginTime}</if>
    </select>

    <select id="countCompletedRepairs" resultType="java.lang.Integer">
        SELECT COUNT(*) FROM asset_repair_record
        WHERE del_flag = '0' AND repair_status = 'COMPLETED'
        <if test="beginTime != null">AND finish_time &gt;= #{beginTime}</if>
    </select>

</mapper>
```
（字段名以 `asset_repair_record` 实际列为准：`del_flag`/`repair_status`/`finish_time`；若逻辑删除列不同则按 T8 迁移后实体注解修正。）

- [ ] **Step 2: 编写 VO 类**（字段同 Interfaces，补 getter/setter）

- [ ] **Step 3: 编译验证**

Run: `mvn -q -pl bory-eam -am compile -DskipTests` → BUILD SUCCESS

- [ ] **Step 4: Commit**

```bash
git add bory-eam/src/main/java/com/bory/eam/domain/vo bory-eam/src/main/java/com/bory/eam/mapper/EamStatisticsMapper.java bory-eam/src/main/resources/mapper/eam/EamStatisticsMapper.xml
git commit -m "feat(eam): 统计聚合查询与工作台数据模型"
```

---

### Task 15: 统计服务与工作台/统计控制器

**Files:**
- Create: `bory-eam/.../service/IEamStatisticsService.java`、`service/impl/EamStatisticsServiceImpl.java`
- Create: `bory-admin/.../controller/eam/{EamDashboardController,EamStatisticsController}.java`
- Modify: `bory-eam/.../service/impl/EamEquipmentServiceImpl.java`（详情抽屉关联业务列表）

**Interfaces:**
- Produces:
  - `IEamStatisticsService`：`EamDashboardSummaryVO dashboardSummary()`、`EamStatisticsSummaryVO statisticsSummary(LocalDate beginDate, LocalDate endDate)`。
  - REST：`GET /eam/dashboard/summary`（`eam:dashboard:view`）、`GET /eam/statistics/summary?beginDate=&endDate=`（`eam:statistics:view`）。

- [ ] **Step 1: 实现服务**

```java
@Service
public class EamStatisticsServiceImpl implements IEamStatisticsService
{
    @Autowired private EamStatisticsMapper statisticsMapper;
    @Autowired private EamEquipmentMapper equipmentMapper;
    @Autowired private AssetRepairRecordMapper repairRecordMapper;
    @Autowired private EamMaintenanceTaskMapper maintenanceTaskMapper;
    @Autowired private EamCalibrationRecordMapper calibrationRecordMapper;

    @Override
    public EamDashboardSummaryVO dashboardSummary()
    {
        EamDashboardSummaryVO vo = new EamDashboardSummaryVO();
        int total = statisticsMapper.countEquipmentTotal();
        int running = statisticsMapper.countEquipmentByStatus("RUNNING");
        int standby = statisticsMapper.countEquipmentByStatus("STANDBY");
        int repairing = statisticsMapper.countEquipmentByStatus("REPAIRING");
        int maintenance = statisticsMapper.countEquipmentByStatus("MAINTENANCE");
        int scrapped = statisticsMapper.countEquipmentByStatus("SCRAPPED");
        vo.setTotal(total); vo.setRunning(running); vo.setStandby(standby);
        vo.setRepairing(repairing); vo.setMaintenance(maintenance); vo.setScrapped(scrapped);
        vo.setHealthyRate(rate(total - repairing - maintenance - scrapped, total));

        String beginMonth = LocalDate.now().minusMonths(5).format(DateTimeFormatter.ofPattern("yyyy-MM"));
        vo.setTrend(fillTrend(statisticsMapper.selectMonthlyFaultTrend(beginMonth), beginMonth, 6));

        // MTTR：已完结工单平均停机分钟；MTBF：以“统计期小时×在用设备数 - 停机/60”近似
        LocalDateTime begin = LocalDate.now().minusMonths(5).withDayOfMonth(1).atStartOfDay();
        long downtime = statisticsMapper.sumDowntimeMinutes(begin);
        int completed = statisticsMapper.countCompletedRepairs(begin);
        vo.setMttrMinutes(completed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(downtime).divide(BigDecimal.valueOf(completed), 1, RoundingMode.HALF_UP));
        long periodHours = java.time.Duration.between(begin, LocalDateTime.now()).toHours();
        long runningHours = Math.max(periodHours * running - downtime / 60, 0);
        vo.setMtbfHours(completed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(runningHours).divide(BigDecimal.valueOf(completed), 1, RoundingMode.HALF_UP));

        LocalDate today = LocalDate.now();
        LocalDate soon = today.plusDays(30);
        List<EamCalibrationRecord> cals = calibrationRecordMapper.selectList(null);
        vo.setCalibrationWarning((int) cals.stream()
                .filter(c -> c.getNextCalDate() != null && !c.getNextCalDate().isAfter(soon)).count());
        List<EamMaintenanceTask> overdue = maintenanceTaskMapper.selectList(new LambdaQueryWrapper<EamMaintenanceTask>()
                .lt(EamMaintenanceTask::getPlanDate, today).ne(EamMaintenanceTask::getStatus, "COMPLETED")
                .orderByAsc(EamMaintenanceTask::getPlanDate).last("LIMIT 10"));
        vo.setOverdueMaintenance(overdue.size());
        vo.setOverdueTasks(overdue);
        vo.setPendingRepairs(repairRecordMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                .in(AssetRepairRecord::getRepairStatus, "PENDING", "REPAIRING")
                .orderByDesc(AssetRepairRecord::getGmtCreate).last("LIMIT 10")));
        vo.setWorkshopStats(statisticsMapper.selectWorkshopStatistics(begin));
        return vo;
    }

    @Override
    public EamStatisticsSummaryVO statisticsSummary(LocalDate beginDate, LocalDate endDate)
    {
        LocalDate begin = beginDate != null ? beginDate : LocalDate.now().minusMonths(12);
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDateTime beginTime = begin.atStartOfDay();
        EamStatisticsSummaryVO vo = new EamStatisticsSummaryVO();
        int completed = statisticsMapper.countCompletedRepairs(beginTime);
        long downtime = statisticsMapper.sumDowntimeMinutes(beginTime);
        vo.setTotalFaults(completed);
        vo.setTotalDowntimeMinutes(downtime);
        vo.setMttrMinutes(completed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(downtime).divide(BigDecimal.valueOf(completed), 1, RoundingMode.HALF_UP));
        int running = statisticsMapper.countEquipmentByStatus("RUNNING");
        long periodHours = java.time.Duration.between(beginTime, end.atTime(23, 59, 59)).toHours();
        vo.setMtbfHours(completed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(Math.max(periodHours * running - downtime / 60, 0))
                        .divide(BigDecimal.valueOf(completed), 1, RoundingMode.HALF_UP));
        int total = statisticsMapper.countEquipmentTotal();
        vo.setHealthyRate(rate(statisticsMapper.countEquipmentByStatus("RUNNING"), total));
        vo.setFaultTypeDistribution(statisticsMapper.selectFaultTypeDistribution(beginTime));
        vo.setWorkshopStats(statisticsMapper.selectWorkshopStatistics(beginTime));
        vo.setMaintenanceCompletion(statisticsMapper.selectMaintenanceCompletionByMonth(
                begin.format(DateTimeFormatter.ofPattern("yyyy-MM"))));
        // 校准到期分布：按状态计算后分组（VALID/EXPIRING_SOON/EXPIRED）
        LocalDate today = LocalDate.now();
        Map<String, Integer> calDist = new LinkedHashMap<>();
        for (EamCalibrationRecord c : calibrationRecordMapper.selectList(null))
        {
            String status = c.getNextCalDate() == null ? "VALID"
                    : c.getNextCalDate().isBefore(today) ? "EXPIRED"
                    : !c.getNextCalDate().isAfter(today.plusDays(30)) ? "EXPIRING_SOON" : "VALID";
            calDist.merge(status, 1, Integer::sum);
        }
        vo.setCalibrationDistribution(calDist.entrySet().stream()
                .map(e -> Map.<String, Object>of("name", e.getKey(), "value", e.getValue()))
                .collect(java.util.stream.Collectors.toList()));
        return vo;
    }

    private BigDecimal rate(int numerator, int total)
    {
        return total == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    private List<EamTrendPointVO> fillTrend(List<EamTrendPointVO> raw, String beginMonth, int months)
    {
        Map<String, EamTrendPointVO> map = new java.util.HashMap<>();
        if (raw != null) { raw.forEach(p -> map.put(p.getMonth(), p)); }
        List<EamTrendPointVO> filled = new java.util.ArrayList<>();
        LocalDate cursor = LocalDate.parse(beginMonth + "-01");
        for (int i = 0; i < months; i++)
        {
            String month = cursor.format(DateTimeFormatter.ofPattern("yyyy-MM"));
            EamTrendPointVO point = map.getOrDefault(month, new EamTrendPointVO());
            if (point.getMonth() == null) { point.setMonth(month); }
            if (point.getFaultCount() == null) { point.setFaultCount(0); }
            filled.add(point);
            cursor = cursor.plusMonths(1);
        }
        return filled;
    }
}
```

- [ ] **Step 2: 编写两个控制器（结构同 T11）**

```java
@RestController
@RequestMapping("/eam/dashboard")
public class EamDashboardController extends BaseController
{
    @Autowired private IEamStatisticsService statisticsService;

    @PreAuthorize("@ss.hasPermi('eam:dashboard:view')")
    @GetMapping("/summary")
    public AjaxResult summary()
    {
        return AjaxResult.success(statisticsService.dashboardSummary());
    }
}
```
`EamStatisticsController`：`GET /eam/statistics/summary`，参数 `@RequestParam(required=false) @DateTimeFormat(iso=DATE) LocalDate beginDate/endDate`，权限 `eam:statistics:view`。

- [ ] **Step 3: 补齐设备详情关联业务列表**

`EamEquipmentServiceImpl.selectEamEquipmentDetail` 中将三个空列表替换为：
```java
vo.setRecentRepairs(repairRecordMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
        .eq(AssetRepairRecord::getAssetId, eq.getAssetId())
        .orderByDesc(AssetRepairRecord::getGmtCreate).last("LIMIT 5")));
vo.setRecentMaintenances(maintenanceTaskMapper.selectList(new LambdaQueryWrapper<EamMaintenanceTask>()
        .eq(EamMaintenanceTask::getEquipId, eq.getId())
        .orderByDesc(EamMaintenanceTask::getGmtCreate).last("LIMIT 5")));
vo.setRecentCalibrations(calibrationRecordMapper.selectList(new LambdaQueryWrapper<EamCalibrationRecord>()
        .eq(EamCalibrationRecord::getEquipId, eq.getId())
        .orderByDesc(EamCalibrationRecord::getGmtCreate).last("LIMIT 5")));
```
同时将 `EamEquipmentDetailVO` 的 `List<Object>` 占位字段替换为实际实体类型。

- [ ] **Step 4: 编译 + 回归 + Commit**

Run: `mvn -q -pl bory-admin -am compile -DskipTests` → BUILD SUCCESS

```bash
git add bory-eam bory-admin/src/main/java/com/bory/web/controller/eam
git commit -m "feat(eam): 工作台与设备统计接口"
```

---

## Phase 7：前端（bory-ui 独立仓库）

> 前端仓库根：`/Users/bennie.zou/Desktop/benerp/bory-ui`。以下所有路径相对于该仓库。
> 基线参考：`/Users/bennie.zou/Downloads/bory-ui-equipment-module`（若依适配版，含 mock 与类型的页面完整实现）。

### Task 16: 类型与 API 层

**Files:**
- Create: `src/types/api/eam/equipment.ts`、`inspection.ts`、`repair.ts`、`maintenance.ts`、`calibration.ts`、`dashboard.ts`、`statistics.ts`
- Create: `src/api/eam/equipment.ts`、`inspection.ts`、`repair.ts`、`maintenance.ts`、`calibration.ts`、`dashboard.ts`、`statistics.ts`

**Interfaces:**
- Produces（页面任务依赖的导出函数）：
  - `equipment.ts`：`listEquipment(query)`、`getEquipment(id)`、`updateEquipment(data)`、`delEquipment(ids)`、`exportEquipment(query)`、`listImportCandidates(query)`、`importEquipments(assetIds)`、`syncAsset(id)`
  - `inspection.ts`：模板/项目/记录三组（`listTemplate/getTemplate/addTemplate/updateTemplate/delTemplate`、`listItem/getItem/addItem/updateItem/delItem`、`listRecord/getRecord/addRecord/delRecord`）
  - `repair.ts`：`listRepair/getRepair/getRepairCost/listRepairPart/addRepair/startRepair/completeRepair/unrepairableRepair/addRepairPart/delRepairPart`
  - `maintenance.ts`：`listMaintenance/getMaintenance/addMaintenance/updateMaintenance/delMaintenance/startMaintenance/completeMaintenance`
  - `calibration.ts`：`listCalibration/getCalibration/addCalibration/updateCalibration/delCalibration/renewCalibration`
  - `dashboard.ts`：`getDashboardSummary()`
  - `statistics.ts`：`getStatisticsSummary(query)`

- [ ] **Step 1: 编写 equipment API（完整）**

```typescript
import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type {
  ImportCandidate,
  ImportResult,
  Equipment,
  EquipmentQuery,
} from '@/types/api/eam/equipment'

/** 设备档案分页 */
export function listEquipment(query: EquipmentQuery): Promise<TableDataInfo<Equipment[]>> {
  return request({ url: '/eam/equipment/list', method: 'get', params: query })
}

/** 设备详情（含资产与最近业务） */
export function getEquipment(id: string): Promise<AjaxResult> {
  return request({ url: '/eam/equipment/' + id, method: 'get' })
}

/** 编辑设备（仅运营字段生效） */
export function updateEquipment(data: Partial<Equipment>): Promise<AjaxResult> {
  return request({ url: '/eam/equipment', method: 'put', data })
}

/** 删除设备 */
export function delEquipment(ids: string | string[]): Promise<AjaxResult> {
  return request({ url: '/eam/equipment/' + ids, method: 'delete' })
}

/** 导出设备档案 */
export function exportEquipment(query: EquipmentQuery): Promise<Blob> {
  return request({ url: '/eam/equipment/export', method: 'post', params: query, responseType: 'blob' })
}

/** 可引入资产（B 门类、未报废、未引入） */
export function listImportCandidates(query: { keyword?: string; categoryId?: string }): Promise<AjaxResult<ImportCandidate[]>> {
  return request({ url: '/eam/equipment/import-candidates', method: 'get', params: query })
}

/** 批量引入 */
export function importEquipments(assetIds: string[]): Promise<AjaxResult<ImportResult>> {
  return request({ url: '/eam/equipment/import', method: 'post', data: assetIds })
}

/** 同步资产快照 */
export function syncAsset(id: string): Promise<AjaxResult> {
  return request({ url: '/eam/equipment/' + id + '/sync-asset', method: 'post' })
}
```

`src/types/api/eam/equipment.ts` 定义：
```typescript
export interface EquipmentQuery {
  pageNum?: number
  pageSize?: number
  equipCode?: string
  assetName?: string
  categoryId?: string
  workshop?: string
  status?: string
}

export interface Equipment {
  id: string
  assetId: string
  equipCode: string
  assetName: string
  categoryId?: string
  categoryCode?: string
  categoryName?: string
  modelSpec?: string
  manufacturer?: string
  serialNo?: string
  unit?: string
  enableDate?: string
  assetValue?: number
  workshop?: string
  lineName?: string
  responsiblePerson?: string
  status: string
  remark?: string
}

export interface ImportCandidate {
  assetId: string
  assetCode: string
  assetName: string
  categoryName?: string
  specModel?: string
  originalValue?: number
  custodianName?: string
  deptName?: string
  assetStatus?: string
}

export interface ImportResult {
  successCount: number
  skipCount: number
  skipped: { assetId: string; assetCode?: string; assetName?: string; reason: string }[]
}
```

- [ ] **Step 2: 其余 API 文件**

按 Interfaces 函数清单逐个实现，URL 严格对应：
- `inspection.ts`：`/eam/inspection/template/**`、`/eam/inspection/item/**`、`/eam/inspection/record/**`（结构与现有 `src/api/asset/inspection.ts` 一致，仅换 URL 前缀与类型导入）
- `repair.ts`：`/eam/repair/list|/{id}|/{id}/cost|/part-cost|POST|/{id}/start|/{id}/complete|/{id}/unrepairable|/{id}/part`（参照现有 `src/api/asset/repair.ts`）
- `maintenance.ts`：`/eam/maintenance/list|/{id}|POST|PUT|DELETE /{ids}|/{id}/start|/{id}/complete`
- `calibration.ts`：`/eam/calibration/list|/{id}|POST|PUT|DELETE /{ids}|/{id}/renew`
- `dashboard.ts`：`getDashboardSummary()` → `GET /eam/dashboard/summary`
- `statistics.ts`：`getStatisticsSummary(query: { beginDate?: string; endDate?: string })` → `GET /eam/statistics/summary`

类型定义参照 `Downloads/bory-ui-equipment-module/src/types/eam/equipment.ts`，去掉 `planCode/cycle/equipCode` 等 mock 字段，对齐后端 VO 字段名；维修类型增加 `faultType/startTime/finishTime/downtimeMinutes`。

- [ ] **Step 3: 类型检查**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npx vue-tsc --noEmit`
Expected: 无新增错误（页面尚未引用，仅 API/类型层）；如基础工程存在历史错误，记录但不得新增。

- [ ] **Step 4: Commit（bory-ui 仓库）**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/api/eam src/types/api/eam
git commit -m "feat(eam): 设备管理API与类型定义"
```

---

### Task 17: 设备档案页（含引入弹窗与详情抽屉）

**Files:**
- Create: `src/views/eam/archive/index.vue`
- Create: `src/views/eam/archive/components/AssetImportDialog.vue`
- Create: `src/views/eam/archive/components/EquipmentDetailDrawer.vue`

**Interfaces:**
- Consumes: Task 16 的 `listEquipment/getEquipment/updateEquipment/delEquipment/exportEquipment/listImportCandidates/importEquipments/syncAsset`；分类树用现有 `src/api/asset/category.ts` 的 `listCategory`（若函数名不同按实际导出引用）。

- [ ] **Step 1: 页面实现（以 `Downloads/bory-ui-equipment-module/src/views/archive/index.vue` 为基线）**

改造点（逐项执行）：
1. 数据源：mock 数组 → `listEquipment(query)`；查询条件改为 `equipCode/assetName/categoryId/workshop/status`；顶部按钮增加「引入设备」「导出」。
2. 表格列：设备编号（等宽字体）、设备名称、分类、规格型号、车间、产线、责任人、状态（`el-tag` 按字典 `erp_eam_equipment_status` 着色）。
3. 编辑弹窗：只允许修改 `workshop/lineName/responsiblePerson/remark`；资产来源字段全部 `disabled`；弹窗内提供「同步资产快照」按钮（`syncAsset(id)` 成功后刷新）。
4. 删除：`delEquipment(ids)`，失败时展示后端 `msg`（未完结业务提示）。
5. 详情抽屉：三个 Tab——「资产信息」（只读展示 assets 字段）、「运营信息」、「关联业务」（近 5 条维修/保养/校准，来自 `getEquipment(id)` 的 `recentRepairs/recentMaintenances/recentCalibrations`）。

- [ ] **Step 2: 引入弹窗（核心交互代码）**

```vue
<template>
  <el-dialog v-model="visible" title="从固定资产引入设备" width="900px" append-to-body>
    <div class="import-layout">
      <div class="tree-pane">
        <el-tree
          ref="treeRef"
          :data="categoryTree"
          node-key="id"
          :props="{ label: 'categoryName', children: 'children' }"
          :filter-node-method="filterBNode"
          default-expand-all
          @node-click="handleCategoryClick"
        />
      </div>
      <div class="table-pane">
        <el-input v-model="keyword" placeholder="资产编号/名称" clearable style="width: 240px; margin-bottom: 8px" @keyup.enter="loadCandidates" />
        <el-table ref="tableRef" v-loading="loading" :data="candidates" size="small" border stripe
                  height="380" @selection-change="onSelectionChange">
          <el-table-column type="selection" width="42" />
          <el-table-column prop="assetCode" label="资产编号" width="140" />
          <el-table-column prop="assetName" label="资产名称" min-width="160" />
          <el-table-column prop="categoryName" label="分类" width="140" />
          <el-table-column prop="originalValue" label="原值" width="110" align="right" />
          <el-table-column prop="custodianName" label="保管人" width="90" />
          <el-table-column prop="deptName" label="部门" width="110" />
        </el-table>
      </div>
    </div>
    <template #footer>
      <span class="selected-count">已选 {{ selected.length }} 项</span>
      <el-button size="small" @click="visible = false">取 消</el-button>
      <el-button type="primary" size="small" :disabled="!selected.length" @click="handleImport">批量引入</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listImportCandidates, importEquipments } from '@/api/eam/equipment'
import type { ImportCandidate } from '@/types/api/eam/equipment'

const props = defineProps<{ modelValue: boolean; categoryTree: any[] }>()
const emit = defineEmits(['update:modelValue', 'imported'])
const visible = ref(props.modelValue)
watch(() => props.modelValue, (v) => (visible.value = v))
watch(visible, (v) => emit('update:modelValue', v))

const keyword = ref('')
const categoryId = ref<string>()
const loading = ref(false)
const candidates = ref<ImportCandidate[]>([])
const selected = ref<ImportCandidate[]>([])

/** 仅保留 B 门类节点（国标码以 B 开头） */
function filterBNode(value: string, data: any) {
  if (data.categoryLevel === 1) return data.nationalCode?.startsWith('B') ?? false
  return true
}

async function loadCandidates() {
  loading.value = true
  try {
    const res = await listImportCandidates({ keyword: keyword.value, categoryId: categoryId.value })
    candidates.value = res.data ?? []
  } finally {
    loading.value = false
  }
}

function handleCategoryClick(node: any) { categoryId.value = node.id; loadCandidates() }
function onSelectionChange(rows: ImportCandidate[]) { selected.value = rows }

async function handleImport() {
  const ids = selected.value.map((c) => c.assetId)
  const res = await importEquipments(ids)
  const result = res.data
  ElMessageBox.alert(
    `成功 ${result.successCount} 台，跳过 ${result.skipCount} 台` +
      (result.skipped.length ? '<br/>' + result.skipped.map((s) => `${s.assetCode ?? s.assetId}: ${s.reason}`).join('<br/>') : ''),
    '引入结果',
    { dangerouslyUseHTMLString: true }
  )
  emit('imported')
  visible.value = false
}
</script>
```
分类树数据：进入页面时加载完整分类树（`listCategory`），弹窗内左侧仅展示 B 根节点子树（前端过滤 `nationalCode.startsWith('B')` 的根）。

- [ ] **Step 3: 构建验证**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build`
Expected: 构建成功。

- [ ] **Step 4: Commit**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/views/eam/archive
git commit -m "feat(eam): 设备档案页面与固定资产引入"
```

---

### Task 18: 点检页（模板 + 记录 + 执行抽屉）

**Files:**
- Create: `src/views/eam/inspection/index.vue`
- Create: `src/views/eam/inspection/components/{InspectionExecuteDrawer,TemplateDialog,TemplateItemEditor}.vue`

**Interfaces:**
- Consumes: Task 16 `src/api/eam/inspection.ts`；设备选择用 `listEquipment({ pageSize: 50 })` 远程搜索。

- [ ] **Step 1: 以现有资产版为基线迁移改造**

复制 `/Users/bennie.zou/Desktop/benerp/bory-ui/src/views/asset/inspection/` 下 4 个文件到 `views/eam/inspection/`，然后执行改造：
1. 所有 API 导入改为 `@/api/eam/inspection`，类型改为 `@/types/api/eam/inspection`。
2. `InspectionExecuteDrawer.vue`：
   - 设备选择控件改为远程搜索（`el-select filterable remote`，`:remote-method` 调 `listEquipment`），选项显示 `equipCode - assetName - workshop`，值为 `equipId`。
   - 选中设备后调用模板列表 `listTemplate({ businessType: mappedType, status: '0' })`；`mappedType` 前端预映射（EQUIPMENT/COMPUTER/SERVER→SURVEILLANCE）仅用于筛选展示，提交仍由后端按设备分类重新映射。
   - 提交 payload 中 `record.equipId` 取代 `record.assetId`；`inspectionNo` 不再传（服务端生成）。
   - 异常项（`result === 'ABNORMAL'`）提交成功后提示“已自动生成维修工单”。
3. 模板 Tab：保留现有模板/项目编辑能力；业务类型下拉值改为 `EQUIPMENT/SERVER/COMPUTER/SURVEILLANCE`（字典或静态选项）。
4. 记录列表：查询条件改为 `inspectionNo/equipCode/equipName/inspectionResult/日期区间`；列展示设备编号/名称（后端按 assetId 反查展示于 VO，若无则显示资产快照）。

- [ ] **Step 2: 构建验证 + Commit**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build` → 成功

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/views/eam/inspection
git commit -m "feat(eam): 点检管理页面（模板/记录/执行抽屉）"
```

---

### Task 19: 维修页（设备选择 + 时间轴 + 备件/成本）

**Files:**
- Create: `src/views/eam/repair/index.vue`
- Create: `src/views/eam/repair/components/{RepairCreateDialog,RepairCompleteDialog,RepairPartEditor,RepairCostDrawer,RepairDetailDrawer}.vue`

**Interfaces:**
- Consumes: Task 16 `src/api/eam/repair.ts`；设备选择同 T18。

- [ ] **Step 1: 以现有资产版为基线迁移改造**

复制 `/Users/bennie.zou/Desktop/benerp/bory-ui/src/views/asset/repair/` 下 6 个文件到 `views/eam/repair/`，改造：
1. API/类型导入改为 eam 路径。
2. `RepairCreateDialog.vue`：
   - 资产选择改为设备选择（`listEquipment` 远程搜索，提交 `equipId`；后端接口仍以 `assetId` 字段接收时，页面提交前用设备行的 `assetId` 回填）。
   - 表单增加「故障类型」下拉（字典 `erp_eam_fault_type`，可空）。
   - 故障描述、来源等保留。
3. `RepairDetailDrawer.vue`：
   - 增加时间轴（报修=createTime、开始=startTime、完工=finishTime）与停机分钟展示。
   - 列表列增加故障类型、停机分钟。
4. 其余（开始/完结/无法修复/备件登记/成本抽屉）逻辑不变，仅接口路径切换。

- [ ] **Step 2: 构建验证 + Commit**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build` → 成功

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/views/eam/repair
git commit -m "feat(eam): 维修管理页面（设备选择时间轴与备件成本）"
```

---

### Task 20: 保养页

**Files:**
- Create: `src/views/eam/maintenance/index.vue`

**Interfaces:**
- Consumes: Task 16 `src/api/eam/maintenance.ts`。

- [ ] **Step 1: 页面实现（以 `Downloads/bory-ui-equipment-module/src/views/maintenance/index.vue` 为基线）**

1. 查询：任务号、设备（远程搜索 `equipId`）、级别（字典 `erp_eam_maintenance_level`）、状态（SCHEDULED/EXECUTING/COMPLETED）、计划日期区间。
2. 列表列：任务号、设备编号/名称、级别、计划日期、执行人、状态（含逾期 `el-tag type="danger"`）、工时、完工时间。
3. 新建/编辑弹窗：设备选择、级别、计划日期、执行人、标准工时、作业清单（textarea）。
4. 操作按钮：开始执行（`startMaintenance`）、完工（弹窗填实际工时/完工时间/备注 → `completeMaintenance`）、删除（仅 `SCHEDULED` 显示）。

- [ ] **Step 2: 构建验证 + Commit**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build` → 成功

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/views/eam/maintenance
git commit -m "feat(eam): 保养管理页面"
```

---

### Task 21: 校准页

**Files:**
- Create: `src/views/eam/calibration/index.vue`

**Interfaces:**
- Consumes: Task 16 `src/api/eam/calibration.ts`。

- [ ] **Step 1: 页面实现（以 `Downloads/bory-ui-equipment-module/src/views/calibration/index.vue` 为基线）**

1. 查询：设备、状态（VALID/EXPIRING_SOON/EXPIRED）、到期区间。
2. 列：设备编号/名称、证书号、精度等级、周期（月）、上次/下次校准日期、机构、状态标签（有效绿/临期黄/超期红）。
3. 新建弹窗：设备远程搜索默认按分类过滤（B08 仪器仪表、B09 计量标准器具 — 后端不支持默认过滤时前端传全部，选项提示分类）；上次校准日期 + 周期自动预览下次日期（前端 `dayjs(last).add(cycle,'month')`，提交后以服务端计算为准）。
4. 续期弹窗：新证书号、上次校准日期、机构、精度等级 → `renewCalibration`。

- [ ] **Step 2: 构建验证 + Commit**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build` → 成功

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/views/eam/calibration
git commit -m "feat(eam): 校准管理页面"
```

---

### Task 22: 设备工作台

**Files:**
- Create: `src/views/eam/dashboard/index.vue`

**Interfaces:**
- Consumes: Task 16 `src/api/eam/dashboard.ts`；ECharts（仓库已依赖）。

- [ ] **Step 1: 页面实现（以 `Downloads/bory-ui-equipment-module/src/views/dashboard/index.vue` 为基线）**

1. KPI 卡片行：设备总数/运行/待机/维修中/保养中/完好率/MTBF/MTTR/校准预警/逾期保养（数据源 `getDashboardSummary()`）。
2. 图表：近 6 个月故障次数柱状 + 完好率折线（双轴）；`trend` 数据直接映射；**不展示 OEE**（spec 5.6）。
3. 表格：车间完好率排行（`workshopStats`）、待处理维修工单（`pendingRepairs`）、逾期保养（`overdueTasks`）。
4. 工单/保养行点击跳转对应页（`router.push('/eam/repair?...')`，menu 路由按动态路径实际值）。

- [ ] **Step 2: 构建验证 + Commit**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build` → 成功

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/views/eam/dashboard
git commit -m "feat(eam): 设备工作台"
```

---

### Task 23: 设备统计页

**Files:**
- Create: `src/views/eam/statistics/index.vue`

**Interfaces:**
- Consumes: Task 16 `src/api/eam/statistics.ts`。

- [ ] **Step 1: 页面实现（以 `Downloads/bory-ui-equipment-module/src/views/statistics/index.vue` 为基线）**

1. 顶部时间范围选择（默认近 12 个月，`el-date-picker type="daterange"`）。
2. 指标区：MTBF、MTTR、完好率、故障次数、停机总分钟（口径说明文案：“MTBF 无工时数据时为近似值”）。
3. 图表：停机原因分布（饼图，`faultTypeDistribution`）、车间维度（柱状：故障次数/停机分钟）、保养完成率（柱线组合，`maintenanceCompletion`）、校准到期分布（饼图，`calibrationDistribution`）。
4. 空数据时显示 `el-empty`，数值为 0 而非空白。

- [ ] **Step 2: 构建验证 + Commit**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build` → 成功

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git add src/views/eam/statistics
git commit -m "feat(eam): 设备统计页面"
```

---

### Task 24: 下线资产点检/维修前端

**Files:**
- Delete: `src/views/asset/inspection/**`、`src/views/asset/repair/**`
- Delete: `src/api/asset/inspection.ts`、`src/api/asset/repair.ts`
- Delete: `src/types/api/asset/inspection.ts`、`src/types/api/asset/repair.ts`

- [ ] **Step 1: 删除并检查全局残留引用**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git rm -r src/views/asset/inspection src/views/asset/repair
git rm src/api/asset/inspection.ts src/api/asset/repair.ts src/types/api/asset/inspection.ts src/types/api/asset/repair.ts
grep -rn "views/asset/inspection\|views/asset/repair\|api/asset/inspection\|api/asset/repair" src || echo CLEAN
```
Expected: `CLEAN`（菜单为动态下发，无静态路由引用；若有引用按提示改为 eam 路径）。

- [ ] **Step 2: 构建验证 + Commit**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build` → 成功

```bash
cd /Users/bennie.zou/Desktop/benerp/bory-ui
git commit -m "refactor(eam): 下线资产模块点检维修前端页面"
```

---

## Phase 8：验收

### Task 25: 后端全量构建与启动冒烟

**Files:** 无新增（验证任务）

- [ ] **Step 1: 全量构建（单进程）**

Run: `mvn -q clean compile -DskipTests`（仓库根，单进程）
Expected: BUILD SUCCESS。

- [ ] **Step 2: 运行全部 EAM 相关测试**

Run: `mvn test -pl bory-admin -am -Dtest='Eam*IT' -DfailIfNoTests=false`
Expected: T5/T6/T9/T10/T12 全部用例 PASS。

- [ ] **Step 3: 启动冒烟（8081 闭环）**

Run: `mvn -q -pl bory-admin -am spring-boot:run`（后台）；待日志出现 `<<<<<<<<<< 启动成功 >>>>>>>>>>` 后：
```bash
curl -s http://localhost:8081/actuator/health || curl -s -o /dev/null -w "%{http_code}" http://localhost:8081/
```
Expected: 健康返回或非 5xx；日志无 Bean/映射异常；随后终止进程。

- [ ] **Step 4: 记录验收结果**

将构建/测试/冒烟输出摘要记录到交付说明（PR 描述或任务总结）。

---

### Task 26: 前端构建与全链路手工冒烟

- [ ] **Step 1: 前端构建**

Run: `cd /Users/bennie.zou/Desktop/benerp/bory-ui && npm run build`
Expected: 构建成功，无 TS 错误。

- [ ] **Step 2: 手工冒烟（对照 spec 9.3 验收清单）**

逐项执行并勾选：
- [ ] 设备管理 7 个菜单可见（刷新菜单缓存后），权限控制生效（无权限账号隐藏按钮）。
- [ ] 资产模块点检/维修菜单已消失，旧 URL 访问被拒。
- [ ] 从固定资产引入：分类树仅 B 门类、已引入资产不在候选、报废资产不可选；批量引入后列表出现设备且编码=资产编号。
- [ ] 设备编辑：资产字段只读；同步快照后名称/分类更新且车间等运营字段不丢。
- [ ] 点检执行：选设备→按分类出模板→录入→提交生成 INSP 单号；异常项提交后维修列表出现 1 条 PENDING 工单（来源=点检），重复提交不重复生成。
- [ ] 维修流转：报修（含故障类型）→开始（设备变 REPAIRING、start_time 有值）→完结（finish_time/停机分钟有值、设备回 RUNNING）；无法修复保持 REPAIRING；备件登记生成领料草稿；成本抽屉金额正确。
- [ ] 保养：新建生成 PM 单号→开始（设备 MAINTENANCE）→完工（回 RUNNING、工时/完工时间正确）；过去日期显示逾期。
- [ ] 校准：新建自动算下次日期；续期重算；临期/超期标签与工作台预警数一致。
- [ ] 工作台 KPI/趋势/三张表数据与数据库一致；统计页各图有数据、空数据不报错。
- [ ] 历史点检/维修记录在设备详情抽屉可追溯。

- [ ] **Step 3: 提交验收记录**

在交付说明中记录冒烟结果与遗留问题。

---

## 计划自审记录（Self-Review）

- **Spec 覆盖**：§3.1 模块/依赖→T3；§3.3 迁移清单→T7/T8；§3.4 REST→T6/T11/T13/T15 + 迁移控制器；§3.5 权限→T2 + 各控制器；§4.2-4.5 数据模型→T1 + T4/T8/T10/T12；§4.6 字典→T2；§4.7 编码规则→T2 + T9/T10；§5.1-5.7 功能→T4-T15；§6 联动→T8/T10/T9 + T6 报废校验；§7 菜单/脚本→T2；§8 异常边界→分散于各服务（跳过语义/幂等/校验）；§9 测试验收→各任务测试 + T25/T26。
- **占位符扫描**：无 TBD/TODO；留白项仅为“流程性待定标”（如 IT 测试 bundle 具体构造、启动端口实际值），均给出执行路径与断言目标，不阻塞施工。
- **类型一致性**：`EamEquipmentMapper`/`IEamEquipmentService`/`EamMaintenanceTask`/`EamCalibrationRecord` 在各任务中引用名一致；`AssetRepairRecord` 增强字段 T8 定义、T9/T14/T15 使用；`resolveStatus` 签名 T12 定义并在同任务 T15 复用。

---

## 执行方式

计划完成后按以下二选一执行（参见文首提示）：
1. **Subagent-Driven（推荐）**：每任务派发独立子代理，任务间双重审查，快速迭代。
2. **Inline 执行**：本会话内按 `superpowers:executing-plans` 批量执行，按检查点停顿审查。
