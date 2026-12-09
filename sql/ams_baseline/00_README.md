# 资产域基线（sql/ams_baseline）

## 这个目录解决什么

`2026-12-07` 的两次整理提交把资产域的**种子脚本**和**集成测试**一起删掉了，之后仓库里只剩 `sql/aerps.sql`：

| 提交 | 删了什么 |
|---|---|
| `bfcb63c 整理信息` | `sql/asset/`（6 个文件）、`sql/asset_category/`（3）、`sql/eam/`（3）、`sql/number_engine/`（3），以及 28 个 `*IT.java` |
| `9c98055 Delete bory-admin/src/test/java/com/bory directory` | 同一批 28 个测试中的 8 个（该提交删的目录与上一提交重叠，去重后仍是 28 个） |

`sql/aerps.sql` 补不上这个洞，实测三条：

1. 全文 **0 条** `insert into sys_menu / sys_dict_data / sys_job` —— 菜单、字典、定时任务从来没进过这个 dump；
2. `introduce_status / alias_name / nameplate_no / tax_type / agent / responsible_person / mgmt_category / category_code` 八个管制卡字段 **0 命中** —— 比现行实体和开发库都旧；
3. 它是 2026-12-07 的快照，而 `asset_info` 的这八个字段是 12-08 加的。

结果是 **109 条资产域菜单权限、37 个字典类型 / 126 条字典数据、3 个 Quartz 任务、13+16 条编号规则只存在于开发库 `aerps`**。换机器、重建库、或想让另一个人跑起来，都做不到。

本目录把这批配置态**按当前开发库原样**落回版本控制，不多不少。

## 文件与执行顺序

| 文件 | 内容 | 幂等键 |
|---|---|---|
| `01_ddl_asset_domain.sql` | 45 张表的 `CREATE TABLE IF NOT EXISTS`（31 `asset_*` + 3 `eam_*` + 11 `mold_*`） | 表名 |
| `02_sys_menu_asset.sql` | 113 行 `sys_menu`（4 目录 + 18 页面 + 91 按钮）+ 67 条 `sys_role_menu` | 目录/页面按 `(parent_id, path)`，按钮按 `(parent_id, perms)` |
| `03_sys_dict_asset.sql` | 37 个 `sys_dict_type` + 126 条 `sys_dict_data` | `dict_type` / `uk_dict_type_value` |
| `04_sys_job_asset.sql` | 3 个 `sys_job`（2026-12-09 起三条均启用）+ 1 条 `sys_config`（看门狗阈值） | `invoke_target` / `config_key` |
| `05_number_rule_asset.sql` | 13 `sys_code_rule` + 16 `sys_number_rule` + 76 分段 | `uk_code_rule` / `uk_rule_version` / `(rule_id, segment_code)` |
| （不在本目录）`sql/asset/08_asset_it_extension.sql` | IT 档案扩展层 4 张表 `asset_it_{info_device,computer,server,portable}`；另含 `asset_transfer_log` 与 `ASSET_TRANSFER` 编号规则，但这两者已被 `01`/`05` 覆盖，08 重放时靠 `IF NOT EXISTS` / `NOT EXISTS` 静默跳过 | 表名 / `(rule_code, version)` |
| `90_verify.sql` | 只读自检，输出 PASS/FAIL/NOTE | — |

`01~05` 是资产域**基线**，跑完即得 45 张表的可复现状态；IT 档案扩展层不在 `01` 内，需要它就在 01~05 之后再跑一次 `sql/asset/08_asset_it_extension.sql`（开发库已连跑两遍 08，退出码 0、stderr 0 行，`ASSET_TRANSFER` 仍只有 1 条规则）。

```bash
docker exec -i -e MYSQL_PWD=<pwd> mysql mysql -uroot <库名> < sql/ams_baseline/01_ddl_asset_domain.sql
# 02~05 同理，然后
docker exec -i -e MYSQL_PWD=<pwd> mysql mysql -uroot <库名> < sql/asset/08_asset_it_extension.sql   # 可选：IT 档案扩展层
docker exec -i -e MYSQL_PWD=<pwd> mysql mysql -uroot -t <库名> < sql/ams_baseline/90_verify.sql
```

`90_verify.sql` 的 15 项断言在开发库与**回放库**上全绿，并且都做过变异验证，不是恒绿的摆设：

- 菜单/字典：删掉 1 行菜单 + 1 行字典 → 4 项立刻转 FAIL；
- 任务启用：给同一条谓词注入一行 `status='1'` 的假数据 → FAIL，真表 → PASS；
- 阈值：取值断言喂 `'45'` → FAIL；行数断言的守卫改成永不命中 → FAIL；
- 种子本身：`04` 在临时库（`CREATE TABLE ... LIKE aerps.sys_*`）连跑两遍，`sys_job=3` 行 / `sys_config=1` 行且 CRC32 指纹不变；去掉 `job_id`/`config_id` 后的内容指纹与开发库**逐项相等**。验证完 DROP 临时库。

## 已验证的可复现性

在 `ams_replay_scratch` 临时库（`CREATE TABLE ... LIKE aerps.sys_*` 复制系统表结构，验证后 DROP，未碰 `aerps` 一根毫毛）实测：

- **结构**：45 张表的列定义、索引、表级 collation/engine/row_format/comment 共 1238 行比对，与开发库 **0 差异**；
- **内容**：菜单 109 行的 `(根, 页面, 类型, 名称, 排序, 可见, 状态, perms, component, path, is_frame, is_cache, route_name, query)` 元组，以及字典/任务/编号规则/角色授权共 335 行，与开发库 **0 差异**；
- **幂等**：01~05 连跑两遍，`sys_menu`/`sys_dict_*`/`sys_job`/`sys_config`/`sys_code_rule`/`sys_number_rule*`/`sys_role_menu` 的行数与 CRC32 指纹 **完全不变**。2026-12-09 因改动 `04` 又整体重放一遍：`tables=54, menu=113, dict=126, job=3, cfg=1, code_rule=13, number_rule=16, segment=76, role_menu=67`，两遍逐项相同，`90_verify.sql` 的 15 项断言在回放库全绿。

> 这条幂等验证抓到一个真 bug：初版生成器把按钮行的 `parent_id` 写成根目录变量、守卫却按页面变量判重，首轮就把 91 个按钮挂错父级，第二轮又重复插一遍（113 → 204 行）。修的是生成器，不是数据。

## 有意**没有**复现的东西

这些不是遗漏，是边界。写进种子只会造成假象：

- **业务数据**：`asset_info` 1053 行、折旧批次与明细、变更记录 —— 属数据迁移，另议；
- **`QRTZ_*` 运行态**：`bory-quartz/.../config/ScheduleConfig.java` **整类被注释掉**，本仓库跑的是 Spring Boot 默认的**内存 JobStore**（开发库 `QRTZ_TRIGGERS` 实测 0 行）。触发器只活在各 JVM 内存里、启动时由 `SysJobServiceImpl` 依 `sys_job` 重新注册，灌触发器行既无意义也会和 `sys_job` 打架；
- **`sys_code_sequence` / `sys_number_sequence` 水位**：已消耗的序列计数，写死会让新环境从错误序号继续发号；
- **`update_by` / `update_time`**：运行时审计列，不作为种子内容；
- **`menu_id` / `dict_id` / `dict_code` / `job_id` 的具体取值**：交给自增。`sys_menu` 需要父级引用，因此用仓库既有做法（`SET @var := (SELECT ...)`）解析，而非硬编码开发库主键。`sys_code_rule.id` / `sys_number_rule.id` / 分段 `id` 三张表主键非自增，沿用开发库值，仅作标识、无语义。

## 已知遗留：如实登记，未擅自修改

种子是"当前状态的副本"，不是"理想状态"。以下问题在开发库里就存在，本目录原样保留并登记：

1. ~~**4 张表被实体声明但不存在**~~ —— **本条已于 2026-12-09 处理，不再是大缺口**。
   事实链：`sql/asset/07` 建了 19 张 V2 表（开发库全在），被 `bfcb63c`/`9c98055` 删掉的 `sql/asset/08_asset_it_extension.sql` 建的是 `asset_it_{info_device,computer,server,portable}` **加最后一节的 `asset_transfer_log`**。开发库里 `asset_transfer_log` 存在且 0 行、四张 `asset_it_*` 却是 `ERROR 1146` —— 说明 08 曾完整跑过，四张表是**事后被手工 DROP** 的，不是"从未建过"。而 `AssetInfoServiceImpl.java:436-442` 在删除资产时无条件 `delete` 这四张表，`AssetItArchiveMapper.xml` 也引用其中三张，前端 `AssetDetailDrawer.vue` 的「IT 扩展」页签仍在调用 `api/asset/itExtension.ts`。因此这是**活缺陷**（删除资产 500、详情页该页签 500），不是单纯的历史遗留。
   处理：`git show bfcb63c^:sql/asset/08_asset_it_extension.sql` 原文恢复回 `sql/asset/08`，在开发库连跑两遍（EXIT=0 / stderr 0 行）；`asset_it_* = 4` 张，列数 `computer=33 / server=42 / portable=25 / info_device=25`，与 DDL 一致；`AssetItArchiveMapper.xml` 需要的 16/17/19 个列在恢复后的表里**全部存在**；服务里那四条 delete 语句实测可执行、影响 0 行（用 `asset_id=-1` 探针，未碰任何业务数据）。因失败发生在 MySQL 侧，无需重启 JVM。
   **仍开放**：`src/api/asset/itArchive.ts` 与对应页面仍是孤儿（下方第 2 条的 33 个无载体权限包含它们），以及"这 28 个 IT 档案到底算恢复还是算放弃"没有定论；`90_verify.sql` 的 N3 已改为如实显示"01~05 得 0 张 / 追加 08 得 4 张"，不再断言期望 0。
2. **33 个代码要求的权限没有任何菜单载体**（admin 绕过所以不报错，非 admin 无法被授予）：
   `asset:{camera,computer,computerRepair,equipment,server,surveillance}:{add,edit,list,query,remove}` 共 30 条 + `asset:it:{edit,import,list}` 3 条。
   复现：
   ```bash
   cd bory && grep -rhoE "has(Any)?Permi\('[^']+'\)" bory-admin/src/main/java bory-ams/src/main \
     | sed -E "s/has(Any)?Permi\('//; s/'\)//" | tr ',' '\n' | grep -E '^(asset|eam|tooling):' | sort -u > /tmp/code.txt
   # 与库里 select distinct perms from sys_menu where perms like 'asset:%' or 'eam:%' or 'tooling:%' 求差
   ```
3. **11 个菜单权限 Java 侧未使用**：8 条 `asset:inspect{Record,Template}:*`（对应 12-07 台账里"故意隐藏"的资产点检页，`sys_menu` 中 `visible='1'` 仅 1 行即菜单 3414）、`eam:equipment:add`、`tooling:config:query`、`tooling:usage:cancel`。
4. **`sys_role_menu` 自身不自洽**：开发库里 `role_id=2` 拿到了「维修工单」页面和 6 个 `eam:repair:*` 按钮，却**没有**「设备管理」目录（`path='eam'`）。按若依建树逻辑，非管理员看不到整棵设备管理。`02` 末尾的授权段原样复现了这一点并写了注释——要不要顺带修，属于策略决定，留给裁定。
5. **排序规则三分**（45 张表内 23 `unicode_ci` / 20 `0900_ai_ci` / 2 `general_ci`）。`asset_info.category_code` 是 `0900_ai_ci`、`asset_category.category_code` 是 `general_ci`，两列直接 JOIN 实测 `ERROR 1267`。当前代码没做这种列间 JOIN 所以没爆，但**新库继承该分裂**。
6. ~~**`asset.depreciation.staleMinutes` 无 `sys_config` 行**~~ —— **2026-12-09 已补**，取值 `30`。它不是新决定：等于代码回落常量 `AssetDepreciationWatchdogTask.DEFAULT_STALE_MINUTES`（[bory-ams/src/main/java/com/bory/asset/task/AssetDepreciationWatchdogTask.java:47](file:///Users/bennie.zou/Desktop/benerp/bory/bory-ams/src/main/java/com/bory/asset/task/AssetDepreciationWatchdogTask.java#L47)），入库只是把隐式默认变成界面可调参数。**代价要知道**：此后改代码默认值不再影响运行时行为，以库为准。`SysConfigServiceImpl.selectConfigByKey:64-79` 在缓存缺失时回读 DB，所以补这行不用清 Redis。
7. ~~**`sys_job` 104/105 为暂停**~~ —— **2026-12-09 执行了那步"交付启用"**，三条资产域任务现均 `status='0'`，`04` 按启用后的状态收录（启用前提已核对：bean 存在，且 `invoke_target` 的 bean 名与方法名逐一比对过 `AssetDepreciationTask.run()` / `AssetDepreciationWatchdogTask.recoverStaleRuns()` / `MoldLifeWarningTask.refresh()`）。
   **但启用 ≠ 生效**：内存 JobStore 下直接改库不会让在跑的实例注册触发器，必须重启、或走界面 `/monitor/job/changeStatus`（它才调 `sysJobService.startJob`）。
   **顺带发现的运行环境隐患**：开发库当前同时挂着两个后端进程（`java -jar bory-admin/target/bory-admin.jar` 与 `-Dserver.port=8082` 的 devtools 实例），内存 JobStore 不共享，于是每个启用任务被两个 JVM 各跑一遍——`sys_job_log` 里 `2026-12-08 18:25:00` 这一轮「模具寿命预警刷新」「生产巡检自动排程」**各 2 行**即为证据。折旧侧目前只靠 `uk_depreciation_active_period(period_active_key)` 唯一键挡重复计提（后到的那个得到「本期已计提」失败日志），防线在数据库而非调度。要么停掉一个实例，要么给 104 指定实例——属环境决定，未替你做。
8. **三套设备档案并存**：`asset_equipment_info`（0 行）、`eam_equipment`（1040 行）、`eqp_*`（`sql/equipment/01~03` 已写未执行、Java 零引用）。本目录**不含** `sql/equipment/` 的内容，因为那套是否成为终态还没裁定。
9. **`bory-ams/pom.xml` 的 description 已过期**：写着"十七张表"和"模具管理（原 bory-tooling）"，实际是 3 前缀 45 张表。它 pin 的 JUnit/Mockito 版本此前无的放矢（写作时全仓 `src/test` 为空），2026-12-09 起因设备联动监听器的单测而重新存在 `bory-ams/src/test/java/com/bory/eam/listener/`。

## 那 28 个集成测试：待裁定，未处理

台账 `.superpowers/sdd/2026-12-05-eam-equipment-management/progress.md` 声称"64/64 IT green"，但：

- 测试文件已不在工作区，`bory-admin/src/test` 整个目录不存在，无法重跑取证；
- 台账描述的模块结构（`bory-asset` + `bory-eam` 两个 Maven 模块、`sql/eam/`、`sql/asset/08`）也已被合并成单模块 `bory-ams` 取代，即台账本身是过期文档。

三个选项，需要人拍板：

| 选项 | 代价 |
|---|---|
| A. `git show bfcb63c^:<path>` 逐个捞回并按新结构改造 | 28 个文件，且它们断言的表/模块名多已不存在，改动量大 |
| B. 承认放弃，改写 progress.md 的验收口径为"结构基线可复现（90_verify 全绿）+ 无自动化回归" | 只需改台账，但折旧/冲销/并发这类最需要回归的路径将没有门禁 |
| C. 只捞回与折旧引擎相关的（`EamDdlScriptIT`、`AssetItExtension*IT` 已随表作废，实际可捞的是编号引擎与 EAM CRUD 那几条） | 折中，需先确认它们断言的对象仍在线 |

**默认按 B 之前的状态搁置**：本轮不动 progress.md，也不擅自恢复测试。

## 与本目录无关、但同一批发现的其他问题

- 顺带发现：`git status` 显示 `sql/pm/`、`sql/exchange/`、`sql/equipment/`、`sql/pmc/` **整目录都还是未跟踪状态**。本目录写作时参照的"仓库既有幂等种子风格"（`sql/pm/04_pm_v1_menu.sql`）本身也没进版本控制，说明这不是资产域孤例，而是 `sql/` 目录的整体习惯问题。
- **`asset_info.introduce_status` 与 `eam_equipment` 的 1038 行错配 —— 2026-12-09 查到根因，它不是历史脏数据，是缺一次写入。**
   列语义由 DDL 注释定义：`0-未引入 1-已引入设备档案`（[sql/ams_baseline/01_ddl_asset_domain.sql:543](file:///Users/bennie.zou/Desktop/benerp/bory/sql/ams_baseline/01_ddl_asset_domain.sql#L543)）。现测：`eam_equipment` 1040 行全部带 `asset_id`（`active_flag=1`），其中 **1038 个资产的 `introduce_status` 仍是 0**、2 个是 1；1053 行资产里另有 13 行无设备档案且为 0 —— 反向漂移 0 行。
   根因：唯一把该列置 1 的写法在未跟踪的桥接服务里（[bory-ams/src/main/java/com/bory/asset/service/impl/AssetBridgeServiceImpl.java:150-151](file:///Users/bennie.zou/Desktop/benerp/bory/bory-ams/src/main/java/com/bory/asset/service/impl/AssetBridgeServiceImpl.java#L150)），而**它没有任何调用方**；真正在跑的引入路径 `EamEquipmentServiceImpl.importEquipments`（[:94-146](file:///Users/bennie.zou/Desktop/benerp/bory/bory-ams/src/main/java/com/bory/eam/service/impl/EamEquipmentServiceImpl.java#L94)）只 `equipmentMapper.insert(buildSnapshot(...))`，从不回写 `asset_info`。建资产时 `AssetInfoServiceImpl:280` 显式置 0。所以 1040 行设备是绕过桥建出来的。
   可感知后果：详情页的「已引入设备」标签（`bory-ui/src/views/asset/info/components/AssetDetailDrawer.vue:127`，条件 `introduceStatus === 1`）对 1038 行**不显示**；列表按 `introduceStatus` 过滤（`AssetInfoServiceImpl:982-984`）会把已引入的资产算进"未引入"候选池。
   **为何本轮仍不回填**：这个值 100% 可由 `EXISTS(SELECT 1 FROM eam_equipment WHERE asset_id=a.id AND active_flag=1)` 得出。若只 `UPDATE` 1038 行而不接上写入方，下一次引入立刻重新漂移；接上写入方又要同时给设备删除路径加复位（桥里 `:163` 那个 set 0），而"设备档案终态是三套里的哪一套"尚未裁定（见「已知遗留」第 8 条：`importEquipments` 现在还把 0 行的 `asset_equipment_info` 当扩展源读）。两条路：
   A. 裁定终态后把 `importEquipments` 改走 `IAssetBridgeService` + 回填；
   B. 承认它是派生值，去掉持久列（表仅 1053 行，`EXISTS` 无性能问题），前端标签取派生结果。
   属裁定 + 业务数据写，未替你做。
- **`AssetChangeEvent` 只有发布、没有消费方** —— **已于 2026-12-09 补上报废联动**。
   原状态：`AssetScrapServiceImpl.java:208` 与 `AssetChangeServiceImpl.java:165` 两处 `publishEvent`，全仓 `@EventListener` 只有 `bory-quartz/.../DispatchScheduleListener.java:36`（数据调度自己的事件，无关）。而设备侧的注释与校验都以"报废由事件联动"为前提：`EamEquipmentServiceImpl.updateEamEquipment` 手工置报废要校验"资产已报废"，`EamMaintenanceTaskServiceImpl.restoreEquipStatus:319` 遇到资产已报废直接 `return` 不写状态 —— 联动方缺位，所以资产报废后设备会永远停在 RUNNING。
   处理：新增 `bory-ams/src/main/java/com/bory/eam/listener/AssetScrapEquipmentListener.java`（`@Component` + `@EventListener`，同事务、不吞异常，与 `DispatchScheduleListener` 的容错策略**故意不同**：联动失败要让报废一起回滚）。稀疏 update + `status <> 'SCRAPPED'` 谓词 + `version = version + 1`；`uk_equip_asset_active(asset_id, active_flag)` 保证至多命中一行。测试 `bory-ams/src/test/java/com/bory/eam/listener/AssetScrapEquipmentListenerTest.java`：3 项全绿，并做过 4 组变异验证（去掉 status 谓词 / 去掉 version 递增 / 去掉 changeType 守卫 / 把 `asset_id` 写成 `company_id`）各自立刻转红，还原后 `cmp` 字节等价。
   开发库现状：`eam_equipment` 1040 行全为 RUNNING，`asset_info` 仅 1 行 SCRAPPED 且该行**没有**对应设备档案，所以历史漂移实测 0 行，无需回填。
   **仍开放（需产品裁定，未擅自实现）**：变更单类型（调拨/领用/退库/保管人变更）没有联动实现——设备侧的 `workshop / line_name / responsible_person` 是运营手工编辑字段，用资产快照覆盖会冲掉人工维护值，得先定"以谁为准"。`AssetChangeEvent` 的类注释与 `AssetChangeServiceImpl:164` 的原注释（"设备模块据此刷新保管与运行位置快照"，当时为假）都已按事实改写。
- **`sys_job_log.create_time` 与 `start_time` 恒差 8 小时**（2026-12-09 现测，未修）：`bory-quartz/src/main/resources/mapper/quartz/SysJobLogMapper.xml:124` 用 `sysdate()` 写 `create_time`，而 MySQL 容器时区是 UTC（实测 `@@global.time_zone='SYSTEM'` 且 `NOW() = UTC_TIMESTAMP() = 2026-12-08 18:29:45`）；`start_time / end_time` 由 Java 侧 `new Date()` 写入（`AbstractQuartzJob.java:74,92-93`），是宿主 CST 墙上时间。全表 6476 行里 **6474 行差 8 小时、2 行差 9 小时**（跨夏令时/边界那一类），不是偶发脏数据。
   **可感知后果**：任务日志列表按 `create_time desc` 排序（`SysJobLogMapper.xml:47,75`），且日期范围筛选走 `date_format(create_time, ...)`（同文件 41/44、69/72）。所以 CST 凌晨 00:30 跑的那一轮，`create_time` 落在前一天 16:30 —— 在界面选"今天"会漏掉它。属既有框架层缺陷（若依原生写法 + 容器 UTC），与资产域无关，本轮只登记。
