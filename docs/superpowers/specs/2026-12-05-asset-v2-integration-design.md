# bory-asset V2 扩展子域整合设计

日期：2026-12-05
状态：已确认（用户选择「完整替换升级到 V2」）

## 1. 背景与目标

外部交付了 `bory-asset-complete-backend-v2` 代码包与 `bory_asset_it_equipment_inspection_v2.sql`：

- 代码包：19 个实体、19 个 Mapper、9 个 Service 接口与实现、6 个 Controller、5 个聚合 DTO、1 个单测。
- DDL：19 张表，覆盖电脑、服务器（含磁盘/网卡/服务子表）、安防监控、通用设备点检、生产设备及关联映射。

现有仓库已有一套 V1 扩展（9 个同名实体/表，点检模板与记录链路已接入 `AssetInfoServiceImpl`），但字段设计、审计口径、包结构均与 V2 不一致，不能直接复制。

目标：用 V2 设计完整替换 V1 扩展代码与表结构；`asset_info` 主档、折旧、维修、报废等既有链路保持不变；前端 bory-ui 本轮不改造。

## 2. 关键决策

| 冲突点 | 决策 |
| --- | --- |
| 实体包路径 | V2 `domain/entity` 子包拍平到 `com.bory.asset.domain`，与现有实体同包 |
| 审计字段 | 统一仓库口径：`create_by/update_by varchar(64)`、`create_time/update_time datetime(3)`、`update_by_name`；丢弃 V2 的 `gmt_*`、`create_by bigint`、`create_name/update_name` |
| 实体基类 | 19 个实体全部 `extends BaseEntity`；保留 `id/isDeleted/version/updateByName`，移除其余审计字段 |
| 序列化 | 全局 `JacksonConfig` 已将 Long 序列化为 String，新实体不加逐字段 `@JsonSerialize` |
| Jackson 版本 | 仓库使用 Jackson 3（`tools.jackson.*`），V2 的 `com.fasterxml.jackson.databind.ObjectMapper` 全部替换 |
| 异常口径 | `IllegalArgumentException/IllegalStateException` 改 `ServiceException`；更新 0 行改 `OptimisticLockUtils.requireVersion/checkUpdated`（409 语义） |
| Service 命名 | `AssetXxxService` → `IAssetXxxService`（9 个），实现类 `AssetXxxServiceImpl` |
| Controller 位置 | 统一放 `bory-admin/src/main/java/com/bory/web/controller/asset`，删除包内 controller 方案 |
| 分页 | 改为 `getDataTable(service.pageXxx(startPage(), query))`（仓库无 `getDataTable(List)`） |
| Mapper | 19 个纯 `BaseMapper`，不引入注解 SQL，无需 XML |
| 单元测试 | 保留服务器主子表事务测试，Jackson 3 + Mockito（本地仓库已有 5.23.0） |

## 3. SQL 方案

- 新脚本：`sql/asset/07_asset_it_equipment_inspection_v2.sql`，19 张表，`DROP TABLE IF EXISTS` + `CREATE TABLE`。
- 审计列按第 2 节口径改写；保留 `is_deleted`、`active_flag` 生成列（软删唯一索引复用）、`version` 乐观锁。
- 数据备份：执行前导出旧 `asset_inspection_template` 与 `asset_inspection_template_item` 数据到 `sql/asset/backup/asset_inspection_template_backup_20261205.sql`。
- 本地库现状（已核实）：9 张受影响表 8 张为空，模板 6 行、模板明细 6 行；`asset_info` 1052 行不受影响。

## 4. 代码落位

```text
bory-asset/src/main/java/com/bory/asset/
├── domain/                 19 个实体（替换 9 个 V1 文件 + 新增 10 个）
├── domain/dto/             5 个聚合 DTO
├── mapper/                 19 个 BaseMapper
└── service/                9 个 IAsset*Service
    └── impl/               9 个 Asset*ServiceImpl

bory-admin/src/main/java/com/bory/web/controller/asset/
├── AssetComputerInfoController.java
├── AssetServerInfoController.java
├── AssetEquipmentInfoController.java
├── AssetComputerRepairRecordController.java
├── AssetSurveillanceController.java
└── AssetInspectionController.java
```

## 5. AssetInfoServiceImpl 适配

- 扩展建档补齐编号/名称：`computerCode/computerName`、`serverCode/serverName`、`equipmentCode/equipmentName`、`cameraCode/cameraName` 取资产编号/名称；缺失必填状态按表默认值补（`IN_USE/RUNNING/ONLINE`，服务器类型缺省 `PHYSICAL`）。
- 可生产产品：V2 关联键为 `equipment_id`（非 `asset_id`）。先落设备扩展拿到 equipmentId，再写 `asset_equipment_product_relation`；无设备扩展却传产品时抛 `ServiceException`。
- 详情聚合：`products` 先按 assetId 查 equipmentId，再按 equipmentId 查关联。
- 删除级联：先按 assetId 查 equipmentId 删关联，再删扩展行。
- 时间线字段映射：`record_no→inspection_no`、`overall_result→inspection_result`、`inspect_time→inspection_date`。
- 扩展匹配校验保持：仅对应资产大类可填扩展/产品。

## 6. 下线清单

- `bory-asset/.../service/IAssetInspectionService.java`
- `bory-asset/.../service/impl/AssetInspectionServiceImpl.java`
- `bory-admin/.../controller/asset/AssetInspectionTemplateController.java`
- `bory-admin/.../controller/asset/AssetInspectionRecordController.java`
- `bory-asset/.../domain/dto/AssetInspectionTemplateSaveDTO.java`
- `bory-asset/.../domain/dto/AssetInspectionExecuteDTO.java`
- `bory-asset/.../domain/vo/AssetInspectionDetailVO.java`
- 9 个 V1 实体文件由 V2 版本覆盖

## 7. 验证

1. `mvn -pl bory-asset -am test`：新单测通过。
2. 全量编译与 fat jar 打包。
3. 对本地 `aerps` 执行新 DDL 与备份脚本。
4. 8081 启动冒烟：19 个 Mapper、6 个 Controller 正常注入，应用无启动异常。
5. 静态检查：旧类引用清零、无注解 SQL 新增。

## 8. 不在本次范围

- bory-ui 页面改造（点检页、资产表单扩展区、产品选择器）。
- 菜单/权限 SQL（管理员 `*:*:*` 可访问，菜单待前端接入时补）。
- 点检单号/维修单号接入统一编码引擎（V2 由前端传号）。
- V2 表数据初始化与业务数据迁移（当前无生产数据，模板旧数据仅备份）。
