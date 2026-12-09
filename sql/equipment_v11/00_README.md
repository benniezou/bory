# 设备管理 V1.1 身份统一（第一批：新建 + 迁移）

用户 2026-12-09 对三个卡点的裁定，逐字与落档解释：

| 裁定 | 用户原话 | 落档解释 |
| --- | --- | --- |
| ① 身份主表 | 「新建迁移」 | **新建 `md_equipment`**，把 `eam_equipment` 的数据迁过去；不是把 `eam_equipment` 改名转正。旧表切换后保留观察期，不删。 |
| ② 四大业务表归属 | 「改名md」 | 维修/点检/巡检/保养**不新建业务表**，把既有表改名到 `md_` 命名空间（`03_rename_to_md.sql`，**已于 2026-12-09 13:23:42 在你给的停机窗口内执行**，执行戳与指纹在脚本头）。停机要求见同名一节。 |
| ③ 设备编号 | 「新建设备编号，生成编号规则，设备不里面清除信息设备」 | 新设备用编号规则生成独立 `equipment_code`；**存量 1041 条不改写、不清空任何字段**（含 `equip_code = asset_code` 的现值）。规则行已存在、Java 取号点已改（见「设备编号规则」一节），存量未动。 |

## 本目录解决什么

只做「身份」这一段：`md_equipment` 建表 + 从 `eam_equipment` 迁移 + 迁移映射 + 校验。
组件寿命、仪表采集、专业档案（`md_equipment_component*` / `md_equipment_meter*` / `md_equipment_production`）不在本批。

## 文件与执行顺序

1. `01_md_equipment_identity.sql` — 建 `md_equipment`、`md_equipment_migration_map`（`CREATE TABLE IF NOT EXISTS`）。
2. `02_migrate_eam_equipment.sql` — 从 `eam_equipment` 灌入，**按 `id` 幂等**，可同时写映射表。
3. `04_enums_and_code_comment.sql` — 补 `TRANSPORT`/`AUXILIARY` 两个枚举值（注释 + 186 行补录）+ 把 `eam_equipment.equip_code` 的注释改口为「新建档由 EQUIPMENT 规则取号」。序号 04 排在 03 之后执行也可以，两者无依赖。
4. `05_md_equipment_asset_code.sql` — 给已迁移的库补 `asset_code` 列 + 索引 + 回填（已知遗留 #7 的落地）。**`01`/`02` 已含该列，全新库跑 `05` 是空操作**（守卫见脚本）。
5. `90_verify.sql` — 断言（**r3 尺子：2026-12-09 第八轮实测 27 项 PASS / 0 FAIL + 19 行 NOTE**；r1 的四条等值断言在读取侧切换后必红、r3 只因补了一条 `update_by_name` 丢值断言，改动范围见脚本头与「第七轮」「第八轮」）。
6. `03_rename_to_md.sql` — ②的改名脚本，**已于 2026-12-09 13:23:42 执行**（执行戳与指纹在脚本头）。⚠ **不可重放**：旧名已不存在，重跑第一条 RENAME 就 ERROR 1146。
7. `06_md_column_comments.sql` — 补 `03` 漏改的 7 条父指针列注释，**已于 2026-12-09 执行**（rc=0；列形状指纹前后同为 15786202489，只动注释不动列）。它的三条断言**留在脚本内、没并进 `90_verify`**：`#10` 还没裁定，全新环境是按旧名建表的，把「注释零旧名」放进共享门禁会在新环境恒红——红得没有信息量的门禁会掩盖真正的红。
8. `07_md_equipment_ledger_bridge.sql` — 读取侧切换的桥接 DDL：4 列（`workshop`/`line_name`/`responsible_person`/`update_by_name`）+ `equipment_status` 注释改口指向字典。**已于 2026-12-09 执行**（rc=0、stderr 0 字节；列形状指纹前后同为 **67583180504 / 33 列**，数据指纹 **2253281330751 / 1041 行** 不变，指纹鉴别力在同轮现测：`varchar(65)`→68055097824、漏 `NOT NULL`→67520497671）。为什么需要这 4 列、以及为什么**没**把 `category_id`/`category_name`/`unit`/`asset_value` 一起接进来，见「第七轮」与已知遗留 #14。
9. `08_backfill_update_by_name.sql` — 把 `07` 漏回填的 `update_by_name`（旧表 3 行有值、新表 0 行）按 `id` 原样搬过来，**已于 2026-12-09 第八轮执行**（rc=0、stderr 0 字节；`rows_all` 恒 **1041**、`data_fp` **2206467135839 → 2211091313197** = 旧表同形状指纹、`still_diff=0`、重跑指纹不变 ⇒ 幂等）。**SET 里必须写 `m.update_time = m.update_time`**，否则该列的 `ON UPDATE CURRENT_TIMESTAMP(3)` 会把历史修改时间刷成脚本执行时刻（第一版就栽在这，被 r2 的「05 补录没把 update_time 刷成执行时刻」抓红 0→3）。

## 关键取舍：迁移保留旧 ID

`md_equipment.id = eam_equipment.id`，而不是 DB 方案 §8.3 假设的「迁移程序另发雪花 ID」。理由：

- `eam_maintenance_task.equip_id` / `eam_calibration_record.equip_id` 的注释就是「设备ID(eam_equipment.id)」，保留同 ID 后这两张表（以及后续改名进来的表）**不需要重写外键值**，只需重解释指向。
- 迁移可逆：`md_equipment` 出问题直接 drop，`eam_equipment` 原样在。
- **前提约束**：保留旧 ID 只在「唯一有数据的来源是 `eam_equipment`」时成立。现网其余候选来源全 0 行（`asset_computer_info`/`asset_server_info`/`asset_it_portable`/`asset_camera_info`/`asset_surveillance_device`/`asset_equipment_info`），且实测 `eam_equipment.id` 与 `asset_equipment_info.id` 交集为 0。将来若从别的表补建档案，那些来源必须改用新雪花 + 映射表，否则撞 `uk_migration_equipment`。

## 字段映射（eam_equipment → md_equipment）

| md_equipment | 来源 | 说明 |
| --- | --- | --- |
| `id`/`company_id`/`factory_id`/`plant_code`/`asset_id`/`is_deleted`/`version`/`create_*`/`update_*`/`remark` | 同名列直搬 | `active_flag`/`active_asset_id` 是生成列，不参与 INSERT |
| `equipment_code` | `equip_code` | 现值即资产编号，按裁定③原样保留 |
| `asset_code` | `asset_info.asset_code`（`LEFT JOIN asset_info ON id = asset_id`） | 来源资产编号快照，只读冗余，供台账按资产编号检索（2026-12-09 补，见 `05`）。普通索引 `idx_equipment_asset_code`，**不建唯一键**：去重后 1040 值 / 1041 行，唯一那个重复值 `B010102-202612-0604` 是「1 条 `is_deleted=1` 历史行 + 1 条有效行挂同一 `asset_id`」——正是 `uk_equipment_asset_active` 刻意放过的形状；直接 `UNIQUE(asset_code)` 只会让 `02` 在这行撞 1062，却不增加任何约束 |
| `equipment_name` | `asset_name` | |
| `equipment_model` | `model_spec` | |
| `manufacturer` | `manufacturer` | 源列是「厂商/品牌快照」合一列，`brand` 迁移时留 NULL（不猜拆分） |
| `serial_number` | `serial_no` | |
| `equipment_category` | `category_code` | 分类**编码**入列；`category_name`/`category_id` 可由 `asset_id` 回查，不新增列 |
| `equipment_status` | `status` 映射 | `RUNNING→RUNNING`、`STANDBY→IDLE`、`REPAIRING→REPAIR`、`MAINTENANCE→MAINTENANCE`、`SCRAPPED→SCRAPPED`（两套枚举不同名） |
| `management_source` | 常量 `ASSET_IMPORT` | 现网 1041 行全部由资产引入产生 |
| `commission_date` | `enable_date` | 源列注释即「启用日期快照」 |
| `equipment_type` | 由 `category_code` 前缀推导 | 见下 |

**有意丢弃**（`asset_value`、`unit` 各 1040 行非空）：这两列的值都在 `asset_info` 上，按 §十「设备模块不负责财务价值」和「能由现有数据组合出来的值不新增字段」，靠 `asset_id` 回查，不搬。

**迁移后会丢写入能力的列**：`workshop`、`line_name`、`responsible_person` 是**文本**，`md_equipment` 只有 `workshop_id`/`production_line_id`/`responsible_user_id` **ID** 列。实测这三列现网**全为空**（0 行受影响），所以本批无损；但旧界面若曾写入过它们，切换前要先补 ID 化（否则是静默丢字段）。

## equipment_type 推导与枚举缺口

按 `category_code` 前缀映射，实测 1041 行分类无缺失（`category_code IS NULL` = 0 行）：

| equipment_type | 行数 | 依据 |
| --- | --- | --- |
| PRODUCTION | 631 | B04/B10/B11（机床、锻压、输送、起重、包装、印刷、电子生产设备） |
| **OTHER** | **149** | B05：空调、风扇、饮水器、多用电源、稳压电源、配电屏、发电机、电动工具 |
| INSPECTION | 89 | B08/B09：仪器仪表、试验机、量具、衡器 |
| COMPUTER | 85 | B01：台式/便携式计算机 |
| **OTHER** | **37** | B03：厂内物流车辆、轿车 |
| OFFICE | 34 | B02：打印机、投影仪、显示器、输入输出设备 |
| SERVER | 9 | B010101 服务器（必须排在 B01 之前判定） |
| NETWORK | 4 | B06：无线电通信、电话交换、视频会议终端 |
| SURVEILLANCE | 3 | B070103 视频监控设备 |

**待你裁定的枚举缺口**：DB 方案的 `equipment_type` 只有 `PRODUCTION/COMPUTER/SERVER/NETWORK/SURVEILLANCE/INSPECTION/OFFICE/OTHER`，**没有「运输设备」和「动力/辅助设备」** → 186 行（17.9%）只能落 `OTHER`，其中 B05 一大坨 149 行。落 `OTHER` 不影响数据，但设备台账按类型筛选时这 186 行不可区分。建议加 `TRANSPORT` 与 `AUXILIARY` 两个值。本批脚本**先按现有枚举落 OTHER**，不擅自扩枚举。

**已落地（2026-12-09，`04_enums_and_code_comment.sql`）**：按上述建议加 `TRANSPORT`（B03，37 行）与 `AUXILIARY`（B05，149 行）。三处保持同一终态——`01` 的建表注释、`04` 的 `ALTER … MODIFY COMMENT`（文本逐字一致）、`02` 推导 CASE 的新分支，`04` 另带两条**只针对 `equipment_type='OTHER'`** 的补录 UPDATE，所以「01+02 已跑、04 未跑」的库重放 `04` 会补 186 行，全新库跑 `04` 是空操作。不注册 `sys_dict_type`：本仓库没有任何消费方读 `md_equipment.equipment_type` 的字典（`erp_asset_equipment_type` 是资产侧同形异义字段，4 值），现在登记只会重复 `../ams_baseline/00_README.md` 已知遗留 #2。

## 改名（裁定②）的实测爆炸半径

- **DB 侧无库内对象依赖**：`information_schema` 实测 `aerps` 无视图、无存储过程；FK 只有 `QRTZ_*` 与 `supplier_*`；6 个触发器全在 `site/customer/inv` 的 append-only 表上。12 张候选表**没有任何视图/触发器/外键指向**，`RENAME TABLE` 在库内是纯改名。
- **DB 侧也无「按表名硬编码」的配置引用**（2026-12-09 第二轮补测，光看视图/存储过程/FK 不够——**库里存 SQL 的配置表改名不会报错，只会在下次跑任务时静默失效**）：
  - 把 10 个旧表名 + 3 个对照名（`asset_info`/`eam_equipment`/`asset_equipment_info`）拿到 `aerps.dispatch_*`、`borys.dat_*`、`oldbory.dat_*` 的**全部 360 个文本列**（排除 `*_run_log%`/`*_run_error` 这类历史表）做 `LIKE` 扫描：**0 命中**。
  - 这个 0 不是空表造成的假清白，逐条读实数验过：`aerps.dispatch_info` 2 条（`用户账户同步`/`同步部门信息`，目标是 `aerps.sys_user`/`sys_dept`，来源是 ecology10/eteams 两套 OA）、`dispatch_sql_view` 3 条（全打在 CNERP/ecology10/eteams 外部库）、`dispatch_sql_template` 与 `dispatch_version` **0 行**；`borys.dat_dispatch` 9 条 + `dat_sql_view` 9 条全是 CNERP → `borys.material_*`/`pu_*`/`customer_*`。
  - **加工引擎根本不连 `aerps`**：`borys.dat_source` 只有两条连接——`borys-local=localhost:3306/borys`、`cnerp=192.168.0.85:1433`。所以在 `aerps` 里改名不会打断任何同步任务。
  - `borys.gen_table`（若依代码生成器登记表）**0 行** → 不存在「改了名之后重新生成代码会拿旧表名」的残留登记。注意这条是「登记表本来就是空的」，不是「登记了但没有这些表」。
- **从库不需要一起改**：`application-druid.yml:22` 是 `slave.enabled: false`（且注释写明该从库只在 `sharding.enabled=true` 时作为分片库 ds1），全仓 `node fs` 扫 2233 个 `.java/.xml/.yml` 只找到 6 处 `SLAVE` 字样——枚举定义、`DruidConfig:58` 的 bean 装配、yml 本身，**没有任何一处 `@DataSource(... SLAVE)` 使用点**。另实测 `3307` 上的 `aerps` 只有 31 张框架表（`sys_*`/`QRTZ_*`/`gen_table`），连 `eam_equipment`、`asset_info` 都不存在 → 它不是主库副本，`03` 只在 3306 跑一次即可。
- **代码侧「改完才能跑 `03`」的实际范围**（2026-12-09 第三轮收窄。谓词：node `fs` 逐行扫 `bory` + `bory-ui` 的 `.java/.xml/.vue/.js/.ts/.yml`，只取 **snake_case 原表名**、词边界匹配；先前记的「约 160 处 / 56 文件」把 Java 驼峰字段名（`assetRepairRecord`）和 `.md`/`.sql` 文档命中算进来了，**作为改名工作量是错的**）：
  - **硬引用（不改就报表不存在）：27 处 / 14 个文件** —— `@TableName` 10 处（10 张表各 1 处，全在 `bory-ams/…/domain/` 与 `bory-qms/…/domain/QmPatrol{Rule,Schedule}.java`）+ `AssetBusinessRecordViewMapper.java` 的 5 段 `@Select` 内联 SQL（:24 :28 :34 :38 :42）+ mapper XML 12 处（`AssetRepairPartMapper.xml` 4、`EamStatisticsMapper.xml` 7、`AssetRepairRecordMapper.xml` 1）。
  - **软引用（注释，不影响运行但要跟改）：Java javadoc 11 处 + `bory-ui/src/types/api/**` 注释 9 处 / 5 个 `.ts`**。前端 api 路径不含表名，所以**没有接口层要改**。
  - 每表的分布很不均（按同一谓词再分硬/软：`@TableName` 与 SQL 语句行算硬，注释行算软）：`asset_repair_record` 硬 11 / 软 6、`asset_repair_part` 5/3、`asset_inspection_record` 3/2、`eam_maintenance_task` 2/1、其余 6 张表各硬 1。所以 `03` 的窗口里真正要盯的是**维修与统计这两条查询链**，其它表只是改注解里的一个字符串。
  - `bory/.superpowers/sdd/2026-12-05-eam-equipment-management/DropFinishTime.java` 里还有 2 处 `ALTER TABLE asset_repair_record` —— 这是一次性脚手架、不在 Maven 源目录内（不进编译），改名后它会静默失效，**不复用它**。
  - `eam_equipment` 自身的引用（另算，不属于 `03`）是「切读到 `md_equipment`」那一步的范围，见已知遗留 #3/#7。
- **停机要求**：实例数会飘，**每次执行前现查**：2026-12-09 早先记录是「jar 实例 + `:8082` devtools 两个 JVM 同时在跑」，同日 05:30 复测只剩 **1 个**（IDEA 启的 `com.bory.BoryApplication`，监听 `:8080`，PID 52322）。另外 `sys_job` 启用 6 条（`status='0'`）。改名瞬间在跑的进程持有的 MyBatis 语句缓存全部指向不存在的表 → 必须在**所有实例都停**、代码已改完并重新打包的同一窗口内执行 `03`。这也是本批不执行它的原因。
- `qm_patrol_*` 属 `bory-qms` 模块（1 条规则 + 12 条排程，`equipment_id` 现网**全为 NULL**）。把它们改名为 `md_*` 等于把巡检的所有权从 QMS 移到设备域，这是模块归属变更，改名映射里单列出来等你点头。

## 设备编号规则（裁定③）的实测现状

**规则行已经存在且生效，缺的是调用点**：

- 现行引擎 `sys_code_rule`：有 `EQUIPMENT`（设备）`status='0'`（`BusinessCodeServiceImpl.loadEnabledRule` 只认 `status='0'`，`status='1'` 是停用并直接抛「不存在或已停用」）。
- 备用引擎 `sys_number_rule`：`EQUIPMENT` v1 `status=1`（与 `ASSET_INFO` v2 `status=1` 同形态，1=生效版本）、`reset_type=MONTHLY`、流水 5 位；分段 `FIXED 'EQP'` + `SEPARATOR` + `DATE yyyyMM` + `SEPARATOR` + `SEQUENCE` → 出号形状 **`EQP-202612-00001`**。
- 根因原句在改前的 `EamEquipmentServiceImpl.buildSnapshot`（改前 :162）：`eq.setEquipCode(asset.getAssetCode())`——这就是现网 1040/1040 设备编号等于资产编号的原因。
- **调用点已改（2026-12-09）**：[bory-ams/src/main/java/com/bory/eam/service/impl/EamEquipmentServiceImpl.java:145](file:///Users/bennie.zou/Desktop/benerp/bory/bory-ams/src/main/java/com/bory/eam/service/impl/EamEquipmentServiceImpl.java#L145) 在插库前调 `businessNumberService.generate("EQUIPMENT", Collections.emptyMap())`；`buildSnapshot`（现 :172 起）不再复制资产编号；`syncAssetSnapshot`（现 :351 起）不再重写 `equip_code`。规则行不新建。
- **该规则现网从未被调用过**：`sys_number_log` 中 `business_type='EQUIPMENT'` = 0 行、`sys_number_sequence` 中该规则 = 0 行（对比 `MATERIAL` 有 202611/202612 两条、`BOM` 7178）⇒ 首个新建档设备会拿到 `EQP-202612-00001`，`period_key=202612`，与 `reset_type=MONTHLY` 一致。
- 混合态在唯一键 `uk_equip_code_active(company_id, equipment_code, active_flag)` 下成立，因为旧值是资产编号、新值带 `EQP-` 前缀，不会碰撞。
- **取号时机取舍**：取号放在「重复引入判定之后、insert 之前」。`BusinessNumberService.generate` 与调用方同事务（接口 javadoc 明写），整批回滚则不占号；但单行 `DuplicateKeyException` 被降级为跳过时那一号已消耗 → 允许出现空号，不为此改成 `REQUIRES_NEW`（旧引擎 `IBusinessCodeService` 才是那套语义）。

## 执行记录

- **2026-12-09 `01` + `02` 已在开发库 `aerps` 执行**（rc=0，仅新建 `md_equipment` / `md_equipment_migration_map` 并搬数据，未动任何既有表）。
  - `90_verify.sql`：**15 项全 PASS / 0 FAIL**，7 组 NOTE。`md_equipment` = 1041 行，`eam_equipment` = 1041 行，双向 id 差 0、多出行 0。
  - 逐行等值取证（不用两份拼接指纹，防"集合相等≠逐行配对"）：`equipment_code`↔`equip_code`、`asset_id`、`equipment_name`↔`asset_name`、`create_by`/`create_time` 四条断言全部 0 差。
  - `equipment_type` 实测分布：PRODUCTION 631 / OTHER 186 / INSPECTION 89 / COMPUTER 85 / OFFICE 34 / SERVER 9 / NETWORK 4 / SURVEILLANCE 3 = 1041。
- **临时库 `eqp_v11_scratch` 重放验证**（`CREATE TABLE … LIKE` + 显式列搬运，验后 `DROP`，`information_schema.schemata` 复查残留 0）：
  - 重放两遍 `02`：`rows=1041`、`SUM(CRC32(…))` 与映射表指纹**逐次相等**，`mysql` 退出码 0 ⇒ 幂等成立。
  - 四组变异验证：① 删 3 行 md + 2 行 map 后重放 → 恢复 1041 且指纹回到基线（证明补齐逻辑真在跑，不是"行数碰巧对"）；② 强改一行 `asset_id` 撞既有值 → `ERROR 1062 … uk_equipment_asset_active` ⇒ 验收②「一个固定资产不能被两个有效设备重复关联」有 DB 支撑；③ 强改 `equipment_code` 撞重复 → `ERROR 1062 … uk_equipment_code_active` ⇒ 验收①同样有 DB 支撑；④ 注入 `equipment_status='STANDBY'` → 枚举断言计数变 1 ⇒ `90_verify` 的那条断言有牙齿，不是恒绿。
  - **上一条"指纹不相等"的解释已被推翻（2026-12-09 复核）**：真正原因是搬运脚本的列过滤写错——`EXTRA NOT LIKE '%GENERATED%'` 把 `create_time`/`update_time` 一起排除了（MySQL 给带默认值的列也打 `DEFAULT_GENERATED` 标记），临时库这两列因此落到 `CURRENT_TIMESTAMP(3)`。过滤条件改成只排 `VIRTUAL%`/`STORED%` 后重放，**26 列内容指纹（含 `create_time`、不含 `update_time`）与 `aerps` 完全相等**：`rows=1041 fp=2185521575612`。
  - 残余差值只有 `update_time`，且逐行可归因：186 行 = `aerps` 上 `04` 的补录 UPDATE 触发了 `ON UPDATE CURRENT_TIMESTAMP(3)`、而全新库里 `02` 已直接推出正确类型、`04` 是空操作；1 行 = 本轮变异验证改脏后我自己还原的那行。差值类型不是内容差异。
- **2026-12-09 `04_enums_and_code_comment.sql` 已在 `aerps` 执行**（rc=0，四条语句：`md_equipment.equipment_type` 注释、两条补录 UPDATE、`eam_equipment.equip_code` 注释；**未新增列、未改类型、未动任何值以外的东西**）。
  - 补录后 `equipment_type` 分布：PRODUCTION 631 / AUXILIARY 149 / INSPECTION 89 / COMPUTER 85 / TRANSPORT 37 / OFFICE 34 / SERVER 9 / NETWORK 4 / SURVEILLANCE 3 / **OTHER 0** = 1041。
  - `90_verify.sql` 增至 **19 项全 PASS / 0 FAIL / 15 组 NOTE**（`aerps` 与临时库各跑一遍，`mysql` 退出码都是 0）。新增 4 条：值域合法（10 值）、**逐行等于按分类前缀重算值**、`TRANSPORT+AUXILIARY` 行数 = 来源 `B03+B05` 行数（期望值现算，= 186）、两处列注释已改口。
  - 新增断言的变异验证：把临时库一行 `equipment_type` 强改 `OTHER` → `04 类型逐行等于按分类前缀重算值` 由 0 变 1 报 FAIL；还原后回到 19/19。（还原语句自己漏了 `B04/B10/B11→PRODUCTION` 分支，第一次还原后仍红 1 行——这条红本身也证明断言在按分类实算，不是自比较。）
  - 顺带修掉门禁自己的一处脆弱性：`N7` 原来在 `IF(EXISTS(…),'…',(SELECT COUNT(*) FROM QRTZ_TRIGGERS))` 的未命中分支里裸引用 `QRTZ_TRIGGERS`，在**没有 Quartz 表的库**（基线库、临时库）会让整脚本 `ERROR 1146`。改成只报存在性——取不到的行数不改变结论（本仓库跑内存 JobStore），但红得没信息量的门禁会掩盖真正的红。
- **2026-12-09 裁定③ 的 Java 侧落地**：`EamEquipmentServiceImpl`（取号点见上）+ 新增 [bory-ams/src/test/java/com/bory/eam/service/impl/EamEquipmentCodeTest.java](file:///Users/bennie.zou/Desktop/benerp/bory/bory-ams/src/test/java/com/bory/eam/service/impl/EamEquipmentCodeTest.java)。
  - `mvn -o -pl bory-ams test`：**Tests run: 9, Failures: 0**（原有 3 条 listener 断言 + 新增 6 条）。全仓 16 模块 `mvn -o -DskipTests install`：**BUILD SUCCESS**。
  - 四组变异验证，每组的红都指到它守的那件事：M1 `buildSnapshot` 恢复复制资产编号 → `buildSnapshotCarriesNoEquipCode` expected `<null>` but was `<ZC-0001>`；M2 `syncAssetSnapshot` 恢复重写编号 → `syncRefreshesAssetFieldsWithoutRewritingEquipCode` expected `<EQP-202612-00001>` but was `<null>`；M3 取号挪到重复引入判定之前 → `skippedAssetBurnsNoNumber` 与 `importRejectsNonEquipmentCategoryWithoutTakingNumber` 同时红（跳过行不该占号）；M4 规则码写错成 `EAM_EQUIPMENT` → `importTakesEquipCodeFromRuleNotFromAssetCode` 红。改完源码逐字节还原（`diff -q` 通过）后复跑全绿。
  - 未做浏览器实测：`importEquipments` 是后台写路径，真跑一次会往 `eam_equipment` 落真数据（且现有 1041 行的编号来自旧口径），故以单测 + DB 规则行取证替代，**这里显式记账**。
- **2026-12-09 已知遗留 #7 落地：`md_equipment.asset_code`（`05_md_equipment_asset_code.sql`）**。
  - 先测量再决定：`asset_id` 非空 1041/1041、逐行都能在 `asset_info` 命中（悬空 0）；`equipment_code` 与 `asset_info.asset_code` **逐行 BINARY 相等**（1041 行，差 0）；`asset_code` 去重后 **1040** 值 ⇒ 该列**不能**建唯一键，用普通索引。所以这一列是「来源资产编号快照」，不是第二套编号体系（`equipment_code` 已经是设备编号）。
  - `aerps` 执行 rc=0：`rows=1041 / asset_code 非空=1041 / 与设备编号不同的行=0`（现网全是存量迁移行，两条编号同值；新建档走 `EQP-` 后该差值才会 >0，由 `N8` 持续观测）。
  - **`update_time` 守卫实测有效**：回填语句带 `m.update_time = m.update_time`，显式重赋同值以压住 `ON UPDATE CURRENT_TIMESTAMP(3)`（05 自身与 `90_verify` 都断言此点）。`aerps` 上「非 `TRANSPORT/AUXILIARY` 行的 `update_time` 与旧表差值」= **0**，全表差值仍为 186（= `04` 补录时留下的既有差值，本轮一条没新增）。
  - 临时库重放 `01`+`02`+`04`+`05` 两遍：rc 均 0、终态一致 ⇒ `02` 自己已经写 `asset_code`，全新库上 `05` 是空操作。
  - 三条新断言的变异验证（均在 `eqp_v11_scratch`，验后还原并核对全表指纹 `rows=1041 fp=2346066397288` 与变异前逐字节相同）：M-a 把一行 `asset_code` 加后缀 `_MUT` → `05 asset_code 逐行等于来源资产编号` 0→1 FAIL，且同一条 UPDATE 顺带让 `05 补录没把 update_time 刷成执行时刻` 变红（两条都抓到）；M-b `DROP INDEX idx_equipment_asset_code` → `05 asset_code 列与普通索引已就位` 2→1 FAIL，其余仍绿；M-c 只删回填语句里的 `m.update_time = m.update_time` 跑 2 行 → 守卫缺失漂移 = 2、恢复守卫后漂移 = 0。改后终态 **23 项全 PASS / 0 FAIL / 16 组 NOTE**，`aerps` 与临时库各一遍、`mysql` 退出码都是 0。
  - **跨表比较的排序规则坑**：`asset_info` 是 `utf8mb4_0900_ai_ci`，`eam_equipment`/`md_equipment` 是 `utf8mb4_unicode_ci`，`md.asset_code = a.asset_code` 直接比会 `ERROR 1267`。本批断言一律 `BINARY` 比；**后续查询侧若联 `asset_info` 做模糊检索，要么 `COLLATE utf8mb4_unicode_ci` 要么走索引列单表过滤**，否则报错或走不了索引。
- **2026-12-09 第三轮：把 03 的库内依赖从「只量对象」补成「连库里存的 SQL 也量」**，并把结论做成脚本里能跑的一道闸（见 `03_rename_to_md.sql` 的「前置闸 2」，四条前置条件也补到四条）。取证过程与踩坑：
  - 生成器三度翻车，都靠自证拦下：`GROUP_CONCAT` 拼分支时列名收尾写成单引号（`x.\`sql_content' LIKE`）→ `1064`；漏 `SET NAMES utf8mb4` → 中文别名变乱码 `旧è¡` 也是 `1064`；用临时表当名字清单再在 31 个分支里 JOIN 它 → `ERROR 1137 Can't reopen table`（**临时表在一条语句里不能被引用两次**）。最后改成 node 生成、把表名列名全烘焙成字面量。
  - `REGEXP` 也撞排序规则（`ERROR 1267 … for operation 'regexp_like'`，`aerps` 与 `borys` 的列分别是 `0900_ai_ci` / `general_ci`）⇒ 谓词统一 `CAST(CONCAT_WS(…) AS BINARY) REGEXP CAST(@alt AS BINARY)`。
  - 覆盖：`aerps.dispatch_*` + `borys.dat_*` + `oldbory.dat_*` 的 **360 个文本列 × 13 个名字**（10 个改名目标 + `asset_info`/`eam_equipment`/`asset_equipment_info` 三个对照名）**0 命中**。
  - 0 命中不是空表假象，逐条读实数验过：`dispatch_info` 2 条（`用户账户同步`/`同步部门信息` → 目标 `aerps.sys_user`/`sys_dept`，源是 ecology10/eteams 两套 OA）、`dispatch_sql_view` 3 条（全打在外部库）、`borys.dat_dispatch` 9 条 + `dat_sql_view` 9 条全是 `CNERP → borys.material_*/pu_*/customer_*`；`dispatch_sql_template`/`dispatch_version`/`borys.dat_source_table`/`oldbory.dat_dispatch` 确实 0 行。对照谓词（`sys_user|sys_dept`）在同一张表上报 **2**，证明这条 `REGEXP` 有牙齿。
  - **从库不用跟着改**（原来只在脑子里挂着「可能有主从」这一条，现在量了）：`application-druid.yml:22` 是 `slave.enabled: false`，注释写明该从库只在 `sharding.enabled=true` 时作为分片库 ds1；全仓 `node fs` 扫 2233 个 `.java/.xml/.yml` 只有 6 处 `SLAVE`（枚举定义、`DruidConfig:58` 装配、yml 自身），**没有任何 `@DataSource(SLAVE)` 使用点**；`3307` 上的 `aerps` 只有 31 张框架表（`sys_*`/`QRTZ_*`/`gen_table`），连 `eam_equipment`、`asset_info` 都不存在 ⇒ 它是独立骨架库、不是副本，`03` 只需在 3306 跑一次。
  - `borys.gen_table` 存在但 **0 行** ⇒ 没有「代码生成器登记表里留着旧表名，将来重新生成会写回旧名」的残留。（这条是「本来就是空表」，不是「登记了但没有这些表」，别把它当成前者的证据。）
  - 当前停机窗口实况：仍是 **1 个** JVM（PID 52322，`:8080`，已连续跑 1h32m），另有 `node :80` 一个——改名前必须现场再查一次，实例数会飘。

- **2026-12-09 第四轮：`03` 在用户给的停机窗口内执行完毕（13:23:42，取自 `/tmp/03_out.txt` 的 mtime 05:23:42Z = GMT+8 本地时刻）**。四条前置逐条落地，以及执行前后的取证：
  - 停机实况：执行前现查 `com.bory.BoryApplication` = **1 个**（PID 52322，`:8080`，已跑 1h52m），`SIGTERM` 后第 1 次轮询即消失，`:8080` 监听数 = **0**。
  - 代码同批改完：**47 处 / 24 个文件**（`bory` 19 个 + `bory-ui` 5 个），谓词同「爆炸半径」一节。`git diff` 自证是纯改名：**32 个新增行 100% 含 `md_equipment_`，不含任何逻辑改动**。校验分三层——`mvn -o -DskipTests install` **BUILD SUCCESS**（产物 `bory-admin.jar`）；**字节码**里 10 个实体类的 `@TableName` 常量、3 个 mapper XML 副本、`AssetBusinessRecordViewMapper.class` 全部是新名且**零旧名残留**（不只看源码，因为 Jackson/JVM 这类双包坑以前踩过）；`mvn -o -pl bory-ams,bory-qms test` → **9 + 18 全绿**。
  - 改名前的「指纹」这件事本身被纠正过一次：`CHECKSUM TABLE` 对空表恒返回 **0**，这 10 张里 8 张是空表，拿它当证据等于没测。改成**精确 `COUNT(*)` + 含主键的 `SUM(CRC32(CONCAT_WS('#', 全部列)))`**（列清单现取 `information_schema.columns`），并对副本 `CREATE TABLE … LIKE` 做了鉴别力验证：翻转 `enabled` 且显式重赋 `updated_at` → 指纹 4216960642 变 2526574065；翻回来 → 复原；对副本 `RENAME` → 指纹不变。证明这把尺子**对内容敏感、对改名中性**。
  - 执行：`mysql -uroot aerps < 03_rename_to_md.sql` → **rc=0、stderr 空**，前置闸 2 的 9 个位置全 0、阳性对照 = 2（同一次运行里现测，不是引用上一轮的结论）。
  - 改后终态：`旧名残留=0`、`新名到位=10`、5 条身份列注释全部改成 `设备ID(md_equipment.id)`；**两张有数据的巡检表指纹与改前逐位相同**（`md_equipment_patrol_rule` 1 行/4216960642、`md_equipment_patrol_schedule` 12 行/28865047142）。另用 `mysqldump --single-transaction` 把这两张存到 `/tmp/pre03_patrol_backup.sql` 作兜底（改名本身可逆，没打算用它）。
  - **不只看库，还跑了真语句**：从 `AssetBusinessRecordViewMapper.java` / 3 个 mapper XML 的**原文**抠出 SQL，只把 `#{}` 换成现网实值，连实体侧的显式列清单一起，**24 条全部执行成功、零 ERROR**（巡检 1 条规则和 12 条排程原样读回）。含 `FOR UPDATE` 那条放在 `START TRANSACTION … ROLLBACK` 里跑，不留锁。
  - 重启：`java -jar bory-admin/target/bory-admin.jar` 从仓库根启动 → `Started BoryApplication in 6.289s`，`:8080` 恢复监听，日志无 `ERROR`。**注意**：这个 jar 是从工作树打的，里面**包含别人未提交的在制品**（`BoryApplication.java`、`AssetChangeServiceImpl`、`AssetScrapEquipmentListener`、qc 控制器删除等），不代表 HEAD。
  - 顺手发现并隔离一个坏状态：`bory-admin/target/classes/com/bory/BoryApplication 2.class`（macOS 复制产物，`-rw-------`，11:07）让 `spring-boot:repackage` 报 **「Unable to find a single main class from candidates [com.bory.BoryApplication 2, com.bory.BoryApplication]」**。只把这一个移到 `/tmp/quarantine_BoryApplication_2.class`（没删，可还原）后构建通过。**全仓 `target/` 下同类 `* N.class` 残留 475 个**，都在可重生的构建目录里，没清——真要清该走 `mvn clean`，那会连别人的增量编译状态一起丢掉。
  - 两处不属于本批、也没擅自碰：`bory-ams/pom.xml`（别人的注释改动）与 `bory-ui` 里 5 个非 eam 的 `.ts`（别人的在制品），提交时按路径排除。`bory-qms` **整个模块 86 个 java 在 git 里零跟踪**（`bory-ui/src/types/api/qms/index.ts` 同样未跟踪），所以巡检那 6 处改名**改了文件但无法提交**，归模块负责人一起入库。
  - 还没证的：改后 23 项门禁跑在 `aerps` 上仍全绿，但它断言的是 `md_equipment`，**不涉及这次改名的 10 张表**；界面级（真点击台账/维修/巡检页）需要登录态，没做。
    - ⚠ **第五轮把这条收窄了**：台账统计链（维修/保养/校准三张表）在 13:45:32 已被一次真实 HTTP 请求跑通并有回包，不算「没做界面级」；**点检、巡检、备件明细三条仍确实没有运行时证据**，下面第五轮里逐名列出。

- **2026-12-09 第五轮：把「库里还有没有旧名」和「运行时代码是否真查到了新表」这两条最后的不确定量掉**。
  - **全 schema 数据残留扫描**：node 现取 `information_schema.columns` 得 274 张表 / 2662 个文本列，实扫 **260 张**（跳过 14 张 `QRTZ_*`/`dat_run_*`/`sys_oper_log`/`sys_logininfor`/`gen_table*`/`sys_job_log`/`act_*`：调度器内部状态与只写日志，里面出现表名不构成依赖）。谓词与前置闸 2 同形：每表 `CAST(CONCAT_WS('|', 全部文本列) AS BINARY) REGEXP CAST('10 个旧名' AS BINARY)`。
  - 第一次跑出「0 命中」时**整条语句连结果集表头都没打印**——不能把「没输出」当「没命中」。改用 `-t` 表格输出并在**同一条语句里**塞两条对照分支重跑：`__对照A_同机制必命中 = 1041`（`md_equipment_migration_map.source_table` 按 `eam_equipment` 匹配，证明 UNION+CAST+REGEXP 这套机器确实会浮现行）、`__对照B_空表恒零 = 0`（空表不被误报）。终态：**除这两条对照外 0 行** ⇒ `aerps` 里没有任何一行数据存着这 10 个旧表名。
  - `sys_job` 单独扫过（「库里存的可执行引用」最典型的位置）：14 条作业、6 条启用，`invoke_target` 里既无旧表名也无相关 bean 名 ⇒ 没有作业因改名而静默失效。仓库侧只剩 `DropFinishTime.java` 那 2 处非编译脚手架（已在爆炸半径记账）。
  - **运行时证据（这条纠正第四轮「界面级没做」的说法）**：应用自己打的 MyBatis SQL（`/tmp/bory_restart.log`，13:25:16 启动的进程，387 条 `Preparing`）里 `md_equipment_*` 出现 **8 次**（`md_equipment_repair` 5 / `md_equipment_maintenance_task` 2 / `md_equipment_calibration_record` 1）、**旧名 0 次**；8 条全部来自 13:45:32 一次真实 HTTP 请求（线程 `tomcat-handler-239`，`EamStatisticsMapper` 台账统计链，含 `eam_equipment LEFT JOIN md_equipment_repair` 那条聚合），每条都有 `<== Total:` 回包、该时间窗无 ERROR ⇒ **改名后的表在跑着的进程里被真实查询路径读通过**。
  - 字节码那层检查为什么不是「声明了但没生效」的假证：`application.yml:183-201` 的 `mybatis-plus.global-config.db-config` 只有 `id-type` / `logic-delete-value` / `logic-not-delete-value`，**没有 `table-prefix`** ⇒ `@TableName` 字面值就是解析出的表名。
  - **驳掉一个我自己差点采信的假证**：`sys_job` 102「生产巡检自动排程」每分钟触发、改名后连续成功（`status=0`、耗时 6–16ms、`exception_info` 空），但它是 `com.bory.production.task.ProdInspScheduleTask`（日志缩写 `c.b.p.t` 是 production，不是设备域），链路 `scheduleOnce()` 用的 mapper 是 `ProdInspPlanMapper`/`ProdInspTaskMapper`/`ProdInspTaskItemMapper`/`QmInspectionPlanMapper`/`QmInspectionPlanItemMapper`，查 `prod_insp_plan`/`prod_insp_task`，**不碰 `md_equipment_patrol_*`**（它自己打的统计是 `enabledPlanCount=0`）。名字里有「巡检」不等于走巡检表——不能拿它当巡检链的活证。
  - 仍未取得运行时证据的 7 张：`md_equipment_repair_part`、`md_equipment_inspection`、`…_inspection_template`、`…_inspection_item`、`…_inspection_binding`、`md_equipment_patrol_rule`、`…_patrol_schedule`；`AssetBusinessRecordViewMapper` 那 5 段内联 `@Select`（资产详情聚合视图）也只做到 SQL 层执行。这 7 张没有启用的作业会碰，界面路径要登录态。
    - ↗ **第六轮更新（同一份日志继续涨到 503 条 `Preparing`）**：点检三张在 14:09:26 / 14:12:02 被真实分页请求查到——`SELECT COUNT(*) AS total FROM md_equipment_inspection_template WHERE is_deleted = 0`、`… FROM md_equipment_inspection_item …`、`… FROM md_equipment_inspection …`，都出自 `selectList_mpCount`（MyBatis-Plus 分页计数，**走的正是实体 `@TableName` 解析那条路**），有 `<== Total: 1` 回包。运行时覆盖面因此从 3 张升到 **6 张**，旧名仍 **0**。**剩 4 张**：`md_equipment_repair_part`、`md_equipment_inspection_binding`、`md_equipment_patrol_rule`、`md_equipment_patrol_schedule`（后两张要巡检规则/排程页，且属未跟踪的 `bory-qms`）。
  - **顺带量到一个与本批无关的既有缺陷**：同一行 `sys_job_log` 里 `start_time=2026-12-09 13:50:00`（Java 填）而 `create_time=05:50:00`（DB `NOW()` 填）。现查证据：host `date`=13:50:24 CST、容器 `date`=05:50:24 UTC、`SELECT NOW()`=05:50:12 ⇒ 这台 MySQL 跑 **UTC**，凡靠 `DEFAULT CURRENT_TIMESTAMP` / 种子脚本 `NOW()` 落的时间比业务时间早 8 小时（`md_equipment_patrol_schedule` 的 `generated_at=10:09:48` vs `created_at=02:09:29` 是同一个 8 小时差）。`02`/`04`/`05` 只搬既有值所以不受影响，但跨两套时间列按「今天」过滤的报表在日界处会错 → 记为已知遗留 #11。

- **2026-12-09 第六轮：把「旧名还可能藏在哪」从 `aerps` 扩到整个实例，并补掉扫出来的 7 条悬空注释**（新增 `06_md_column_comments.sql`，已在 `aerps` 执行）。
  - 扫描面是 `information_schema` 的五条通道（视图定义 / 例程定义 / 触发器动作体 / 表注释 / 列注释），实例上 17 个库都在范围内。结论：**视图、例程、事件、触发器零引用这 10 张表**；残留只出现在列注释一类。
  - 这条结论差点是「假绿」：第一次跑视图的阳性对照（`eam_equipment`）报 **0**，看起来像谓词失灵。现查总量才看清总体本来就极小——**101 个视图里 100 个属于 MySQL 自带的 `sys` 库，用户视图只有 `borys` 一个**（定义里不含这些名字）；**49 个例程全部属于 `sys`**；事件 **0** 个；触发器 8 个（同谓词换成 `site|customer|inv_` 命中 **6**，证明这条通道有牙）。⇒ 「零引用」是总体小，不是尺子坏。
  - 扫出来的注释残留 = `aerps` **7 条** + `borys` **6 条**。**`borys` 那 6 条不算本次残留**：现查 `borys` 有自己的 `asset_inspection_record`/`…_record_detail`/`asset_inspection_template`/`…_template_item`/`asset_equipment_inspection_binding`/`asset_camera_snapshot`（都存在、各 0 行），注释指向的是它自己库里的表，语义正确，**没动**。
  - `aerps` 那 7 条是真悬空（指向的父表已不存在）：4 条长在**没进改名清单的子表**上（`asset_camera_snapshot.inspection_record_id`、`asset_inspection_record_detail.record_id`、`asset_inspection_template_item.item_id`+`.template_id`），3 条长在**已改名表自己身上**（`md_equipment_inspection.template_id`、`md_equipment_inspection_binding.template_id`、`md_equipment_repair_part.repair_id`）——后者是 `03` 的直接遗漏：`03` 只重解释了 5 条「设备ID」注释，没扫父指针注释。
  - **`MODIFY COLUMN` 的真实风险是整列重定义**：漏写 `NOT NULL` 会把列悄悄改成可空，而「注释改对了」完全看不出这件事。所以取证不写「改完看看注释」：先现取 7 列元数据（全是裸 `bigint`、`EXTRA` 空、无默认值、无字符集/排序）确认写法安全，再定义**列形状指纹** `SUM(CRC32(CONCAT_WS("#", COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, EXTRA, COLLATION_NAME, ORDINAL_POSITION)))`，并在副本库上用「故意漏掉 `NOT NULL`」验证这把尺子：基线 15786202489 → 变异 **16710815502 且 `IS_NULLABLE` 变 YES**（红得对）→ 换成 `06` 的正确写法覆盖后**回到 15786202489**，同一轮里注释指纹 11026809949→13673465603（证明注释确实被改动，不是恒绿）。
  - `aerps` 执行：rc=0、stderr 空，**形状指纹前后同为 15786202489**、注释指纹 13907332983→14862508081、断言②「注释里残留旧表名的列数」= **0**、断言③「新注释指向的不存在表数」= **0**。第一次跑漏给库名，第一条 ALTER 就 `ERROR 1046 No database selected` 退出、库一处没改（执行方式已写进脚本头）。0 的对照：同谓词换成 `md_equipment_inspection` 命中 **6**（第 7 条新值是 `md_equipment_repair`，不计入，数目对得上）；换成 `eam_equipment` 命中 **0**——后者反过来印证 `03` 那 5 条「设备ID」注释确实改口了。副本库 `eqp_v11_scratch` 验后 `DROP`，`schemata` 复查残留 0。
  - 顺带量到一件比注释要紧得多的事，记为已知遗留 **#12**：改名清单只有 10 张，但 `aerps` 里同族的 `asset_inspection_record_detail`、`asset_inspection_template_item`、`asset_camera_info`、`asset_camera_snapshot`、`asset_equipment_info`、`asset_equipment_product_relation` **一张都没改**（各 0 行）⇒ 点检家族现在是**父子分家**：父表 `md_equipment_inspection*`，子表仍叫 `asset_inspection_*`。要不要连子表一起挪进 `md_`，以及唯一还有 1040 行的 `eam_equipment` 何时随读取侧切换一起退场，属裁定，本批没擅自扩范围。

- **2026-12-09 第七轮：读取侧切换（`eam_equipment` → `md_equipment`）+ `07_md_equipment_ledger_bridge.sql` 已在 `aerps` 执行**。
  - **先测量，结论是「这不是换表，是换列词表」**：两表列名差 **17 个 md 独有 / 16 个 eam 独有**；共有字段逐行 BINARY 对撞差值 **全部 0**（阳性对照 `对照A=1041`，同一轮现跑）；两侧都是 **1041 行 / 1040 有效**；状态分布两侧都是 **1041 行 RUNNING** ⇒ 两套枚举到目前为止还没真的分叉。所以实体保留 Java/JSON 旧词（`equipCode`/`assetName`/`status`…），只把 `@TableField` 换成 md 列名，前后端与导出模板不必同批改词。
  - **按 ID 落运营字段这条路被实测否掉**：`information_schema` 现查 `aerps` **没有任何车间/产线/工作中心/位置主数据表**，md 的 `workshop_id`/`production_line_id`/`workcenter_id`/`location_id`/`department_id`/`responsible_user_id` 六列填充率 **全 0**；`asset_info.custodian_name`/`custodian_id` 也是 **0 填充**。台账界面那三个可编辑字段（车间/产线工位/责任人）**没有可指向的 ID 对象**，所以 `07` 按现网既有形状把它们接成过渡文本列（见 #14），既不静默丢弃用户输入，也不擅自建主数据。
  - `07` 内容只有 4 条 `ADD COLUMN`（`workshop` / `line_name` / `responsible_person` / `update_by_name`）+ 1 条 `equipment_status` 改注释；**没加 `category_id`/`category_name`/`unit`/`asset_value` 四列**——它们在 `asset_info` 里是活的，复制到设备表就变成第二份真相（同记忆「能组合出来的值不新增字段」）。`update_by_name` 这条不是新增概念：md 是设备家族里**唯一缺这列**的成员，7 张同族子表都有。
  - **`MODIFY COLUMN` 的形状风险按第六轮那把尺子量过**：改前后「列形状指纹」同为 **67583180504 / 33 列**、数据指纹同为 **2253281330751 / 1041 行**、7 条索引不变、4 新列落位 34–37 且全 NULL。指纹的鉴别力在同一条语句里现测：`varchar(65)` → **68055097824**、漏写 `NOT NULL` → **67520497671**、还原 → 回基线。执行 rc=0、stderr 0 字节，临时库 `eqp_v11_scratch` 验后 `DROP`，`schemata` 复查残留 0。
  - 状态词表按**现网字典为准**（`RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED`，实测 5 值全 `status='0'`），`DEFAULT 'IDLE'` 不动、只把注释改口指向字典，差异登记为 #13 而不是重写 ~15 处代码 + 字典行。
  - Java/XML 改动面：`EamEquipment`（`@TableName` + 7 处列名换算 + `assetCode`/`equipmentType`/`managementSource` 三个真列 + `categoryId`/`categoryName`/`unit`/`assetValue` 四个 `exist=false`）、`EamEquipmentMapper.xml` 新增 `<sql id="ledgerColumns">` 与 `selectEquipmentLedgerPage` / `selectEquipmentLedgerById`（`LEFT JOIN asset_info` 现取派生四列，别名必须显式写 `create_time AS gmtCreate` / `update_time AS gmtModified`，因为 `BaseEntity` 的属性名≠列名驼峰）、`EamEquipmentServiceImpl`（读路径改走 XML、`deriveEquipmentType` 镜像 `02` 的 CASE、`SOURCE_ASSET_IMPORT`、`syncAssetSnapshot` 只刷持久列）、`EamStatisticsMapper.xml` 三处统计、`AssetBusinessRecordViewMapper` 的删除计数。**读写同批改完，不留「写 md 读 eam」的窗口**；全仓 `bory-*/**/*.java|.xml` 现扫 `eam_equipment` 只剩 **6 处注释**，可执行 SQL **0 处**。
  - **顺手修掉一个会静默误判的字符串**：重复键原因判定原来写 `uk_equip_code_active`，而 md 的真索引名是 `uk_equipment_code_active`（`SHOW INDEX` 现查）——旧串不是新串的子串，跳过原因会被贴错。
  - `mvn -o -pl bory-ams test`：**Tests run: 12, Failures: 0**（listener 4 + 编号/映射 8）。新增两条守护：`equipmentTableIsIdentityMaster`（`TableInfo` 解析出的表名必须是 `md_equipment`）、`entityMapsIdentityMasterColumnsOnly`（**完整** 26 项属性→列映射逐名相等 + 四个派生属性必须不在其中）。这两条自己被抓过一次：第一版实体漏改 `status`→`equipment_status`，断言当场报 `status=status`、listener 的 WHERE 也回到 `status <> ?`，改对才绿；派生列断言的变异验证是把 `unit` 写成真列，`assertFalse` 立刻红。
  - 台账 SQL 在**现网库**上跑过（不是只在脑子里对）：映射列缺失 **0**（阳性对照：7 个旧列名全缺）；分页 total **1040**，带/不带 `LEFT JOIN` 的计数 SQL 都是 1040（`optimizeJoin` 不改总数）；样例行四个派生值都取到（`unit=台 / assetValue=20512.82 / categoryName=服务器 / categoryId=2128796508286640129 / type=SERVER / source=ASSET_IMPORT`）；LIKE 转义有鉴别力（未转义 `%` → 1040，转义 → 0）；子树过滤 B01 **93** / B04 **596** / B0402 **363**，而「仅本级」三档都是 **0** ⇒ 展开子树这件事必须留在 SQL 里；悬空资产 **0**、一资产多设备 **0**。
  - 裁定③ 的取号规则确认能出号：`sys_number_rule` 有 `rule_code=EQUIPMENT`（`status=1`、`del_flag=0`、`sequence_length=5`、`reset_type=MONTHLY`），`sys_number_rule_segment` 五段 = `FIXED EQP` + `-` + `DATE yyyyMM` + `-` + `SEQUENCE` ⇒ **`EQP-yyyyMM-00001`**。但**现网 1040 行仍然 `equipment_code == asset_code`、`EQP-` 前缀 0 行**——不是规则没配，是切换后应用还没跑过（见下条）。
  - `90_verify.sql` 升到 **r2：26 项 PASS / 0 FAIL**。r1 有四条等值断言在切换后必红（`md 行数 = eam 行数`、`id 双向无缺失` 的 md→eam 方向、`映射表行数 = md 行数`、`TRANSPORT+AUXILIARY = 来源 B03+B05`），全部改成下界断言，**差值本身就是切换后新建档数**；新增 07 段三条（桥接四列齐备 4/4、eam 旧词表列未在 md 复活 **0**、状态注释已指向字典 1/1）与 N9/N10 两条观测。新断言的对照都现跑过：假状态 `IDLE` 被计入字典外 **1041**（谓词有牙）、字典按 `status='9'` 取空时 `dictn=0` 会红（防空字典假绿）、同一旧词表谓词打在 `eam_equipment` 上命中 **8/8** 列、桥接列计数在 `asset_info`=2 / `md_equipment_maintenance_task`=1（说明它能小于 4）。**踩坑**：新写的状态断言拿 `md_equipment.equipment_status` 直比 `sys_dict_data.dict_value` 撞 `ERROR 1267`（unicode_ci vs general_ci），改 `BINARY` 才通——本仓第 N 次，写进脚本注释了。
  - 前端补齐 #7：台账检索栏加「资产编号」输入、列表加「资产编号」列、修改弹窗把它并入只读区、`EquipmentQuery`/`Equipment` 补 `assetCode`/`equipmentType`/`managementSource` 并把类型注释里的表名改口。`npm run type-check` 基线 **14 条错误，本轮改动前后同数、且我这两个文件零新增**（`views/eam/archive/index.vue` 那条 `FormInstance` 是既有全局问题）；`src/api/equipment/device.ts` 是**未跟踪的他人在制品**（引了一个还不存在的 `@/types/api/equipment/device`），没碰。
  - **运行时本轮先没证**（当时 `ps` 现查在跑的仍是切换前的 jar，PID 70788）——第八轮补，见下条。界面真点击（台账分页/详情/按资产编号检索/导出）需要登录态，本批没做，按第四轮同一口径记账。

- **2026-12-09 第八轮：读取侧切换的运行时取证（不改代码、不写库，只读探针 + `performance_schema`）**。
  - **应用是被外部重启的，不是我**：IDEA 于 **15:04:19** 拉起 PID 91809（`ps -o lstart`）。先量它加载的是哪份产物：进程自带 `-classpath` 共 **166 条**（留在 `/tmp/cp_91809.txt`），其中**零个仓内模块 jar**，`bory-ams/target/classes` 是 bory-ams 的唯一条目（第 146 位）⇒ 运行时读的是 `target/classes`。那份产物确实是切换后的：`EamEquipment.class`（mtime 15:03:49）`javap -v` 常量池 **`md_equipment`×2 / `eam_equipment`×0**；`mapper/eam/EamEquipmentMapper.xml`（mtime 15:03:47）**md 6 次 / eam 0 次**，且整个 classpath 只解析到这 **1 份**同名 XML（没有第二份遮蔽）。
  - **语句级证据用进程自己的 classpath 跑单文件 Java 探针**（`/tmp/eam_probe/LedgerProbe.java`，`conf.setLogImpl(StdOutImpl.class)` 让 MyBatis 自己打 `Preparing:`）：打出 `SELECT COUNT(*) AS total FROM md_equipment m WHERE m.is_deleted = 0`（A `total=1040`）、台账分页（含 `LEFT JOIN asset_info` 的派生列）、`AND m.asset_code LIKE CONCAT('%', ?, '%') ESCAPE '\\'`（B `B0101`→**93**、C 乱填→**0**）、单行详情四个派生列 + `gmtCreate` 别名都取到值。**10 条 `Preparing` 全指 `md_equipment`、0 条指 `eam_equipment`。**
  - **探针的鉴伪对照**：把一份加了 `/*MARKER*/` 的同名 XML 放到 classpath 最前 → **4/8** 条 `Preparing` 出现 MARKER。说明「前插生效」也说明探针读的确实是磁盘上那份产物，不是缓存或记忆里的形状。
  - **`eam_equipment` vs `md_equipment` 在当前数据上行为不可分**（这条要说白）：两表有效行都是 **1040**、`EQP-` 前缀仍 **0 行**，所以任何「查哪张表」的对比都是等价结果。导入候选链返回 0 行也**不是静默失败**——现算 `B类资产(未删,未报废)=1040 / 已引入(md)=1040 / 已引入(eam)=1040 / 候选(排md)=0 / 候选(排eam)=0`，而探针打出的 `NOT EXISTS (SELECT 1 FROM md_equipment q …)` 指向新表。**所以切换的证明只能是装载级 + 语句级，不能靠行数差。**
  - **`performance_schema` 的时间线（这是「页面有没有被真点开」的唯一历史来源）**：`events_statements_history_long` consumer=**NO**、`max_digest_length=1024`，只剩 `events_statements_summary_by_digest`。实测旧台账 SQL 末次执行 **15:03:10**（旧实例还活着时），新实例 15:04:31 只跑过 `md_equipment_inspection{,_template,_item}` 的计数，而 `` FROM `md_equipment` m `` **0 次** ⇒ **新实例上设备台账页一次都没被打开过**。**踩坑（写进这里免得重犯）**：`DIGEST_TEXT` 会把关键字转大写、**给标识符加反引号**、标点两侧补空格，所以 `LIKE '%FROM eam_equipment WHERE%'` 得到 **0 命中是假阴性**；改成 `` '%FROM `eam_equipment`%' `` 才拿到 **52 个 digest / 229 次执行**。
  - `90_verify.sql`（r2）本轮在现网重跑：**26 PASS / 0 FAIL / 18 NOTE**，rc=0。
  - **两种坑本轮各中一次现网印证**：① 15:03:45 那次启动失败是 `BeanDefinitionStoreException: Failed to read candidate component class: …/BoryServletInitializer 2.class`——#15 的冲突副本直接打断了 devtools 重启。本轮早段 `bory` 下还有 **1386** 个，本轮末以 node fs 重测 `bory` = **0**、`bory-ui` = **3**（清理不是我做的，属 IDEA 侧 rebuild；详见 #15 的第八轮追加实测）。② `/eam/statistics/summary` 有 **1 次** `beginDate` 类型不匹配（15:03:18），但前端默认值是 `fmtDate` 补零的 `yyyy-MM-dd`（`bory-ui/src/views/eam/statistics/index.vue:94-98`、`:209-215`）对后端 `@DateTimeFormat(iso = DATE) LocalDate`（`bory-admin/…/EamStatisticsController.java:32-33`）——**复现不出，按观察项登记，不立缺陷**。
  - **统计层 + 备件层的 SQL 本轮第一次真跑**（第七轮只改了文本，从没执行过）：探针 #2（`/tmp/eam_probe/StatsProbe.java`，同一份 classpath）把 `EamStatisticsMapper.xml` 的 9 条与 `AssetRepairPartMapper.xml` 的 4 条在现网跑完，**14 条 `Preparing` 全打 `md_*`、0 条 `eam_*`**，无一条 `Unknown column`（阳性对照：同连接故意 `SELECT no_such_column FROM md_equipment` 立刻 `ERROR 1054` ⇒ "没报错"是有意义的）。有信息量的读数只有两条，因为 `md_equipment_repair / _repair_part / _maintenance_task` **现网都是 0 行**：`countEquipmentByStatus=1040`（同值来自全表 RUNNING，见 #13）与 `selectWorkshopStatistics` 的 **`{workshop=未分配, equipCount=1040, faultCount=0}`**。`AssetRepairRecordMapper.selectByIdForUpdate` 只取 `BoundSql` 文本不执行（`FOR UPDATE` 会锁行），文本确认指向 `md_equipment_repair`。
  - **这条统计读数顺带把 #14 的「未分配」定性清楚**：不是切换造成的回退——现查 `eam_equipment.workshop` 与 `md_equipment.workshop` 在 1040 有效行上**填充都是 0**，逐行 JOIN 对撞 `ew=NULL / mw=NULL / 1040 行`。所以「车间维度全归未分配」是现网真实状态。
  - **但同一次对撞抓到一个真丢值（遗留 #16，本轮已修）**：`eam_equipment.update_by_name` 有 **3 行**值（`update_by='migration'` 那批留下的「超级管理员」，其中 2 行 `is_deleted=0`），而 `md_equipment.update_by_name` **0 行**——`07` 只做了 4 条 `ADD COLUMN`、**没回填**。第七轮台账里「迁移的丢写风险已由 07 消除」因此说过头了，现按实测更正（`workshop/line_name/responsible_person` 三列两侧都是 0 填充，那部分判断成立）。补 `08_backfill_update_by_name.sql`：临时库 `eqp_v11_scratch` 用 `mysqldump --set-gtid-purged=OFF` 复制两张表（`INSERT…SELECT *` 会被生成列 `active_flag` 挡在 `ERROR 3105`），跑脚本 → `rows_all 1041` 不变、`data_fp 2206467135839 → **2211091313197**`（**与旧表同一形状的指纹分毫不差** ⇒ 值是按行搬的，不是新造的）、`still_diff=0`、再跑一次指纹不动（幂等）。守卫的牙也现测：先把某行手改成「张三」再跑 08 ⇒ 仍是「张三」；去掉「新表该列为空」这一条 ⇒ 被覆盖回「超级管理员」。
  - **08 的第一版写错、被自家的尺子抓住**：`md_equipment.update_time` 带 `ON UPDATE CURRENT_TIMESTAMP(3)`（`information_schema.COLUMNS.EXTRA` 现查），只写 `update_by_name` 会把这 3 行的最后修改时间刷成执行时刻 —— `90_verify` 的「05 补录没把 update_time 刷成执行时刻」当场由 PASS 变 **FAIL（0 → 3）**。改法是显式自赋值 `m.update_time = m.update_time`；现网先用 `SET m.update_by_name=e.update_by_name, m.update_time=e.update_time` 复原（3 行时间戳与旧表逐行相等），脚本改对后临时库重验 `update_time_stamped=0`、现网重跑全为 no-op。**这条坑写进脚本注释**：本表任何"只补一列"的 UPDATE 都必须带上它，否则改一次数据就把「谁什么时候改的」洗成「脚本什么时候跑的」。
  - `90_verify.sql` 因升 **r3**（新增「08 update_by_name 两侧逐行一致」+ 观测 N11）现跑 **27 PASS / 0 FAIL / 19 NOTE**；新断言的变异对照是同连接现算：把搬运值改一个字符 → 该条计 **3**（会红），当前值 **0**。临时库用完 `DROP`，`information_schema.SCHEMATA` 复查 `eqp_v11%` 残留 **0**。
  - **仍然没证的（口径要说清）**：页面级点击（Redis `login_tokens:*` 现查 **0** 条，本会话不猜口令）、以及**写路径**——「修改/同步资产」真正落到 `md_equipment` 需要一次真实业务动作。这两件要你在界面上做一次，本轮不代跑。

- **2026-12-09 第九轮：写路径取证（临时库上的 MyBatis-Plus 探针，`aerps` 全程没被写过）+ 抓到两处索引名与提示语不同源**。
  - **为什么必须另起一轮**：第八轮只证到读。写入是同一批改动里风险更高的一半——`@TableLogic` / `@Version` / `BoryMetaObjectHandler` / `exist=false` 四件事只在 INSERT/UPDATE 时才暴露，`SELECT` 一条都验不出。探针（`/tmp/eam_probe/WriteProbe.java`，同一份进程 `-classpath`）**跑在 `eqp_v11_scratch` 副本上**，跑完 `DROP`；本轮末 `aerps` 现查 `md 总行=1041 / eam 总行=1041`、两侧 `MAX(update_time)` 仍同为 `2026-12-09 09:41:57`（N10）、`EQP-` 前缀仍 **0 行**（N9）⇒ **现网一行没动**。
  - **装载级**：`### TABLE=md_equipment withVersion=true logicDeleteField=is_deleted msCount=32`；装配核对 `metaObjectHandler=BoryMetaObjectHandler`。这三项是「优化锁/逻辑删除/审计填充真的生效」的前提，不是装饰性描述。
  - **W2 生成的 INSERT 列清单是本轮最硬的一条**：`INSERT INTO md_equipment ( id, company_id, asset_id, equipment_code, asset_code, equipment_name, equipment_type, management_source, workshop, equipment_status, update_by_name, create_time, update_time )`——四个 `exist=false` 派生列（`category_id`/`category_name`/`unit`/`asset_value`）**一个都没出现**（写进设备表就是第二份真相），`update_by_name=system` 由 handler 兜底填上，主键 `2130569623186444289` 由 `IdType.ASSIGN_ID` 生成。
  - **W3 写后读闭环**：走 `selectEquipmentLedgerPage` 检索刚插的行 → `total=1 rows=1 workshop=探针车间 categoryId=2128796513202364418 categoryName=厨卫用具 unit=只 assetValue=3420.00`。四个派生值确实是从 `asset_info` JOIN 现取的，说明「不落列也能显示」这条路成立。
  - **乐观锁有牙**：`UPDATE md_equipment SET workshop=?, update_by_name=?, version=?, update_time=? WHERE id=? AND version=? AND is_deleted=0` —— 正确 version **影响行=1**、过期 `version=99` **影响行=0**（`OptimisticLockUtils.checkUpdated` 据此出 409）；W4c 复查落库 `version=1`。**W5**：`version` 留空的局部更新（`SET responsible_person=?…` 无 `AND version=?`）**影响行=1** ⇒ 与 `MybatisPlusConfig:37-48` 刻意不调 `setException()` 的说明一致，大量状态流转不会被这批改动打断。
  - **两条「应该拦」都拦住了**：W6 重复引入同一资产 → `Duplicate entry '2128902987402268674' for key 'md_equipment.uk_equipment_asset_active'`；W7 用 `LambdaUpdateWrapper.set(EamEquipment::getUnit, …)` 写派生列 → `MybatisPlusException: can not find lambda cache for this property [unit]`。**W8** 逻辑删除：`UPDATE … SET is_deleted=1 WHERE id=? AND is_deleted=0` 影响行 1、`selectById=null`、台账 `total=0`。
  - **W6 的报错名顺带暴露两处不同源，本轮已改**：库里 `md_equipment` 的真实唯一索引现查是 `uk_equipment_asset_active(active_asset_id)` 与 `uk_equipment_code_active(company_id, equipment_code, active_flag)`，而 ①`AssetScrapEquipmentListener.java:49` 的注释写的是**旧表**的 `uk_equip_asset_active`（`03` 之前 eam_equipment 的索引名，`sql/aerps.sql` 里真有这个名字，所以「全域搜索能不能找到」是假判据）；②`EamEquipmentServiceImpl.java:165` 的跳过原因把 `uk_equipment_code_active` 说成「设备编码已被其他公司占用」——索引带 `company_id`，撞它**只可能是同公司内编号重复（=取号出问题）**，提示语正好说反，会把该排查编号规则的故障误导成「正常并发」。两处按实测改口。
  - **补了一条会真红的守卫**（`bory-ams/src/test/java/com/bory/eam/EamMdEquipmentIndexGuardTest.java`）：从 `sql/equipment_v11` 的 `CREATE TABLE md_equipment` 块解析 UNIQUE KEY 名，要求 eam 写路径两个文件里出现的每个 `uk_*` 都必须落在**这张表**的声明集内；判据按表归因，正是为了不让 `uk_equip_asset_active` 这种「别的表里存在」的名字蒙过去。**变异验证（现跑）**：把 `:165` 改成旧名 `uk_equip_code_active` → `Tests run: 1, Failures: 1`，报文 `uk_equip_code_active 不是 md_equipment 上声明的唯一索引（脚本里是 [uk_equipment_code_active, uk_equipment_asset_active]）`；从 `/tmp/eam_svc_orig.java` 还原后 SHA-256 与变异前同为 `78eb3e0c…`，`mvn -o -pl bory-ams test` 回到 **Tests run: 13, Failures: 0**（原 12 + 守卫 1）。脚本解析出的索引集与现网 `information_schema.statistics` 逐名一致（唯一索引 2 条 + PRIMARY，普通 4 条）。
  - **一个我自己误报又收回的指控**：本轮中段我根据「注解扫描没打印出 `@Version`」在正文里断言 `@Version` 被丢了，随后直读 `EamEquipment.java:140-142` 确认注解在位、W4 的行为证据也一直指向 `withVersion=true`。**教训是探针的输出形状不能当代码事实**，改口以直读文件为准。
  - `90_verify.sql`（r3）本轮重跑：**27 PASS / 0 FAIL / 19 NOTE**，rc=0，ERROR 行 **0**；临时库 `DROP` 后 `information_schema.SCHEMATA` 复查 `eqp_v11%` 残留 **0**。
  - **仍未证的**：页面级真点击（`login_tokens:*` 仍 0 条）与**经 HTTP 的一次真实业务写入**——W1–W8 证的是「这套实体+拦截器+handler 会生成正确的 SQL 并被 MySQL 接受」，不是「控制器→服务→这条 SQL 已在现网跑过」。这两件需要你在界面上做一次引入/修改/同步。

## 已知遗留（本批故意没做）

1. ~~`03_rename_to_md.sql` 未执行~~ → **已执行（2026-12-09 13:23:42，见「执行记录」第四轮）**：10 张表全部落到 `md_*`，`qm_patrol_*` 归属变更已获认可。留下的不是「没跑」而是**读取侧还没切**——设备台账仍走 `eam_equipment`（该表没被改名，仍是旧身份表），见 #3 与 #7。
2. 组件安装唯一性、`usage_status='IN_USE'` 死枚举、维修/点检落库后的身份列改名 —— 属后端方案缺陷清单，见记忆 `project-benerp-equipment-v11-rulings.md` 第八节。
3. ~~**写入路径仍指向 `eam_equipment`，两表会漂移**~~ → **已闭合（2026-12-09 第七轮）**：读写同批切到 `md_equipment`（`@TableName` + 6 处裸 SQL 一起改口，可执行 SQL 里 `eam_equipment` 现扫 0 处），旧表停写由 `N10` 观测（切换时两侧最后写入时间同为 `2026-12-09 09:41:57`）。剩下的不是「会漂移」而是**旧表何时退场**：`eam_equipment` 是唯一还有数据（1040 行）的旧名表，删除属裁定，见 #12。
4. `asset_info.introduce_status` 的 1038 行错配（见 `../ams_baseline/00_README.md` 已知遗留 #5）与本批同源，仍按 A/B 两条路等你选，未动。
5. `sql/equipment/01~03`（第三套设备档案 `eqp_*`）在本轮裁定里仍未提及，未执行、Java 零引用、库里 0 张 `eqp_` 表。
6. **改口后仍写着旧口径的两处 DDL 文本**：`../ams_baseline/01_ddl_asset_domain.sql:1092`（`COMMENT '设备编码(=资产编号快照)'`）与 `../../sql/aerps.sql:2403`。前者是基线建表脚本，新库执行顺序里 `04` 会把它改口，终态一致，所以不改源文件（它是共享门禁的基线，改动要连带动 `ams_baseline/90_verify`）；后者是开发库历史 dump，快照不该被事后编辑。两者都只在 `04` 执行后才正确。
7. ~~**裁定③ 带来的检索口径缺口**~~ → **DB 侧已闭合（2026-12-09，`05`）**：`md_equipment.asset_code` 存来源资产编号 + `idx_equipment_asset_code`，与「两套编号独立」不冲突（它是快照字段，不参与取号）。读取侧条件**也已落地（2026-12-09 第七轮）**：`selectEquipmentLedgerPage` 走 XML，模糊命中 `equipment_code / equipment_name / asset_code` 三列（LIKE 带 `ESCAPE '\\'`，转义实测有鉴别力），前端检索栏同时补上「资产编号」输入与列。
8. **改名后会长得不对但不会坏的字典码**：`sys_dict_type` 里设备域用的是 `erp_eam_equipment_status`（设备状态）、`erp_asset_equipment_type`（设备类型，资产侧 4 值同形异义）、`erp_asset_running_status` 等**前缀是 `erp_eam_` / `erp_asset_`** 的字典码。它们是字典编码不是表名，改名不影响解析，所以**不在 03 里动**；真要统一口径只能在 `md_` 切换后单独一轮，且必须连前端 `useDict('…')` 的调用点一起改（同形字典码按上下文改，不能目录式替换）。
9. `03` 的从库问题已排除，但**加工引擎的调度库不在本仓**：`borys.dat_source` 只有 `borys-local=localhost:3306/borys` 与 `cnerp=192.168.0.85:1433` 两条连接，没有一条指向 `aerps`。若将来给设备域配加工任务，那条任务的源表名要按 `md_*` 写，别照抄旧文档里的 `eam_equipment`。
10. **`03` 之后本仓的建表脚本会自相矛盾**（2026-12-09 第三轮实测，谓词：node fs 扫全仓 `.sql` 的 `CREATE TABLE` 行 + 词边界匹配 10 个旧表名 → **3 个文件 18 条建表语句**）：`../ams_baseline/01_ddl_asset_domain.sql`（:446 :563 :594 :658 :741 :768 :1056 :1125）、`sql/qms/01_qms_v1_tables.sql`（:166 :194）、`sql/aerps.sql`（:724 :849 :883 :954 :1066 :1098 :2362 :2440）。它们仍按**旧名**建表，所以拿它们初始化一套新环境，得到的是旧表名 + 已改名的代码 = 空台账，而且 `CREATE TABLE IF NOT EXISTS` 不会报错。**`03` 因此只对「已跑过 ams_baseline 的现网库」有效**；全新环境要么按旧名建表后再跑 `03`，要么单独出一版 `md_*` 建表脚本——这是裁定，等你定，本批没擅自改基线（`ams_baseline` 是共享门禁的基线，动它要连带动它的 `90_verify`，见 #6 同样的顾虑）。`sql/aerps.sql` 是历史 dump，按既有约定不做事后编辑。
11. **容器 MySQL 跑 UTC，和 Java 侧填的时间差 8 小时**（2026-12-09 第五轮实测：同一行 `sys_job_log` 的 `start_time=13:50:00` / `create_time=05:50:00`；host 13:50:24 CST vs 容器 05:50:24 UTC）。影响面是**一切靠 `DEFAULT CURRENT_TIMESTAMP`、`ON UPDATE CURRENT_TIMESTAMP` 或种子脚本 `NOW()` 落的列**——本仓 v11 的 `created_at`、`md_equipment_*` 的 `create_time` 都属此类，Java 侧 `LocalDateTime.now()` 填的 `generated_at`/`start_time` 属另一类。本批 `02`/`04`/`05` 只搬既有值、不比时间，结论不受影响；但「按今天」「近 30 天」这类筛选只要跨了两套列就会错 8 小时。**没有擅自改容器的 `time_zone` 或 JDBC `serverTimezone`**——那会连动现网所有历史数据的时间语义和别人的在制品，属于你要定的环境级裁定（要么统一到 `SYSTEM`+CST，要么明确「库里一律 UTC、只在展示层换算」并让 Java 侧停止填本地时刻）。
12. **改名只覆盖了 10 张，点检家族现在父子分家**（第六轮实测）：`aerps` 里 `asset_inspection_record_detail`、`asset_inspection_template_item`、`asset_camera_info`、`asset_camera_snapshot`、`asset_equipment_info`、`asset_equipment_product_relation` 六张同族表**没在 `03` 的清单里**（现查各 0 行），于是父表已是 `md_equipment_inspection*`、子表仍叫 `asset_inspection_*`；`eam_equipment` 也还在（**唯一有 1040 行的旧名表**，读取侧切换前不能动）。`06` 只是把这 7 条注释改口到真实存在的表，**没有替这次改名扩范围**。要扩就单独出一版脚本（子表 6 张的引用面要按 `03` 的同一谓词重测：`@TableName` / 内联 `@Select` / mapper XML / 库里存的 SQL），并且和 #3/#7 的读取侧切换排同一批更省事。
13. **`equipment_status` 的两套词**（第七轮裁定项）：`01` 的 DDL 写 `IDLE/RUNNING/STOPPED/MAINTENANCE/REPAIR` 且 `DEFAULT 'IDLE'`，而**现网字典 `erp_eam_equipment_status` 是 `RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED`（5 值全启用）**，前端 `STATUS_FALLBACK` 也按字典。本轮选择**字典为准**（`07` 只把列注释改口指向字典，`90_verify` 的状态断言改成实取字典），**没动 `DEFAULT 'IDLE'`、没动字典行、没重写业务代码里的状态常量**——因为现网 1041 行全是 `RUNNING`，两套词还没真正分叉，改哪一边都是不可逆口径。要么「DDL 与文档改成字典口径」（推荐，改动只在 `01` 注释与 `DEFAULT`），要么「字典换成语义文档的 6 值」，后者要连动维修/保养/点检联动写值。
14. **车间/产线工位/责任人是过渡文本列**（第七轮）：`07` 把这三列接成 `varchar`，因为 `aerps` 里**没有车间、产线、工作中心、位置、部门之外的主数据表**（现查 `information_schema` 零命中），且 md 的六个 `*_id` 运营列填充率全 0、`asset_info.custodian_*` 也 0 填充。设计文档要的是 ID 化（`workshop_id` / `production_line_id` / `responsible_user_id`）。补齐主数据后要做的是：建表 → 回填 ID → 台账改选择器 → 删文本列，**不能两套并存**（否则改名与调产线会分叉）。同一批还有 `update_by_name`：它是家族约定（7 张同族子表都有），不是临时列。**第九轮补一条同一裁定的证据**：`01` 在 ID 列上建的 `idx_equipment_line (production_line_id, workcenter_id)` 现网确实存在（与 `information_schema.statistics` 逐名对上），但那两列填充率仍是 **0**，台账实际读写的是 `workshop` / `line_name` 文本列 ⇒ **这个索引目前在替一条没人走的路守着**。补齐主数据时它才变成活的；若最终裁定「就用文本列」，这个索引和那六个 ID 列要一起清掉，别留成第三种口径。
15. **仓库 `target/` 里被复制出 858 个「`名字 2.class`」形状的文件**（第七轮实测：`bory-qms` 537 / `bory-admin` 315 / `bory-ams` 6，权限 `-rw-------`，mtime 从 12:38 到 14:36 持续新增；本仓在 `~/Desktop` 下，形状是 macOS 复制/iCloud 冲突副本）。它不是编译产物而是**构建目录里的脏文件**，已经有两种实际危害：`bory-admin` 的 `BoryApplication 2.class` 让 `spring-boot:repackage` 报「Unable to find a single main class from candidates」（第四轮隔离 1 个），`bory-ams` 的 6 个让 **surefire fork 直接崩在 `…AssetScrapEquipmentListenerTest 3 (wrong name: …)`、`Tests run: 0`**（第七轮删掉本模块这 6 个后 12/12 恢复）。没做全仓清理：`target/` 被 gitignore、`mvn clean` 会连别人增量编译状态一起丢，且 `bory-qms`/`bory-admin` 是他人在制品。要么给个窗口跑 `mvn clean`，要么把 `~/Desktop` 移出云同步范围——后者是根因，属环境裁定。**第八轮追加实测**：这个形状不止坏测试和打包，**它还打断过应用自己的启动**（15:03:45 `BoryServletInitializer 2.class` → `BeanDefinitionStoreException`）。第八轮期间数量先涨后被清（本轮早段 `bory` 下数到 **1386** 个，其中 1381 个是 `target/` 下的 `.class`；本轮末以 node fs 现扫重测为 **`bory` 0 个 / `bory-ui` 3 个**（`.ico`/`.html`/`.scss` 各 1））——清空是 IDEA 侧重建做的，不是本会话删的。**注意 `bory-ui` 那 3 个是真源码树文件，不会被 `mvn clean` 带走**，构建前端时按同名副本检查。
16. ~~**`07` 只加列没回填，`update_by_name` 的 3 行历史值会随旧表退场丢掉**~~ → **已修（2026-12-09 第八轮，`08_backfill_update_by_name.sql` 已在 `aerps` 执行，rc=0）**：搬运前后 `rows_all` 恒为 1041、`data_fp` 由 `2206467135839` 变到 `2211091313197`（= 旧表同形状指纹），`still_diff=0`，`90_verify` 升 r3 后新增那条断言持续守着（现值 `eam=3 / md=3`，见 N11）。**留下的教训比这条本身值钱**：`md_equipment.update_time` 是 `ON UPDATE CURRENT_TIMESTAMP(3)`，任何"只补一列"的 UPDATE 若不显式 `update_time = update_time`，就会把这行的历史修改时间洗成脚本执行时刻——08 的第一版就是这样被自家尺子的「05 补录没把 update_time 刷成执行时刻」抓红的。另两侧仍为 0 填充的 `workshop / line_name / responsible_person` 无需回填（现查旧表也全 NULL），它们的缺口属 #14 的主数据裁定，不属丢值。
17. **设备域菜单没做任何角色授权 —— 非 admin 账号登录后整个子树为空**（2026-12-09 用户回报「没有菜单」时的实测）：`sys_menu` 里 `3667 设备管理`（`parent_id=3410 资产管理`、`menu_type=M`、`visible=0`、`status=0`）与 7 条子菜单、20 条按钮 F 行**共 40 条**，`sys_role_menu` 里只有 **1 条**（`role_id=2 → menu_id=3415 维修工单`）。`SysMenuServiceImpl.selectMenuTreeByUserId` 的非管理员分支要经 `sys_role_menu → sys_user_role → sys_role` 三跳，且 `SysPermissionServiceImpl` 之外没有兜底，所以 dev/ops/common 账号取到 **0 条**（现跑 `BY_USER` 计数 = **0**）。另两点同批实测：① admin 之所以看得见，是 `Constants.ADMIN_USER_ID = 1170679673971531779L`（= 现网 `admin` 的 `user_id`，`sys_user_role` 对该用户 **0 行**）命中 `selectMenuTreeAll` 分支——用现进程同一份 classpath 复现 `/getRouters`，payload 里确有 `path=eam name=Eam component=ParentView hidden=false metaTitle=设备管理 children=7`，接口侧没问题；② 台账那条菜单**叫「设备档案」**（`component=eam/archive/index`、`perms=eam:equipment:list`），入口是 资产管理 → 设备管理 → 设备档案，本批文档与对话里说的「设备台账」是同一页。**没擅自补授权**：授给哪个角色、要不要连按钮级 F 行一起授，属 RBAC 裁定（对照：资产台账 `3411` 只授了 `role_id=2`）。补的话出一条 `sys_role_menu` 种子，按 `feedback-rbac-needs-nonadmin-principal` 的要求**用非 admin 账号点验**才算完成，光数授权行不算证。顺带登记一条同名风险：payload 里 `name=Inspection` 出现两次（`/asset/eam/inspection` 与 `/qms/inspection`），`bory-ui/src/store/modules/permission.ts:59-61` 的 `ensureUniqueRouteNames` 正是为此加的（只作用在 `rewriteRoutes`，侧边栏不走 name），本批未碰。
