# bory-asset V2 扩展子域整合实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 用 V2 代码包与 DDL 完整替换 bory-asset 的电脑/服务器/监控/点检扩展子域，保持 `asset_info` 主档链路不变。

**Architecture:** 19 个实体拍平到 `com.bory.asset.domain` 并统一继承 `BaseEntity`；Mapper 保持纯 `BaseMapper`；Service 改 `IAsset*Service`；Controller 统一收敛到 `bory-admin`；`AssetInfoServiceImpl` 适配新关联键（设备产品关系改为 `equipment_id`）。

**Tech Stack:** Spring Boot 4、MyBatis-Plus、Jackson 3（`tools.jackson`）、JUnit 5 + Mockito、MySQL 8。

**Spec:** `docs/superpowers/specs/2026-12-05-asset-v2-integration-design.md`

## Global Constraints

- 源码包：`/Users/bennie.zou/Downloads/bory-asset-complete-backend-v2`
- DDL 源：`/Users/bennie.zou/Downloads/bory_asset_it_equipment_inspection_v2.sql`
- 所有 `mvn` 命令前必须 `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home`
- 构建顺序：先 `install` 依赖模块，再 `package` fat jar；禁止同仓库并行构建
- 启动冒烟固定 8081 端口，单命令内完成「启动-轮询- kill」
- 不新增注解 SQL；Mapper 只允许 `extends BaseMapper<T>`
- 不提交 git：全部改动完成后交用户确认
- 实体审计字段口径：`create_by/update_by varchar(64)`、`create_time/update_time datetime(3)`、`update_by_name`；禁止 `gmt_create/gmt_modified/create_name/update_name`

---

### Task 1: 备份旧点检模板并落新 DDL

**Files:**
- Create: `sql/asset/backup/asset_inspection_template_backup_20261205.sql`
- Create: `sql/asset/07_asset_it_equipment_inspection_v2.sql`

**Interfaces:**
- Produces: 19 张新表，表名见 DDL 源文件；审计列按 Global Constraints。

- [x] **Step 1: 导出旧模板数据**

用临时脚本（不入库）连接 `.env` 中的 `aerps`，把 `asset_inspection_template`、`asset_inspection_template_item` 全列导出为 `INSERT INTO ... VALUES ...;`，写入备份文件；文件头注明「V1 点检模板备份，V2 重建前导出」。

- [x] **Step 2: 生成新 DDL**

复制 DDL 源到 `sql/asset/07_asset_it_equipment_inspection_v2.sql`，对 19 张表统一替换审计列：

```sql
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
```

保留 `is_deleted tinyint NOT NULL DEFAULT 0`、`active_flag` 生成列、`version int NOT NULL DEFAULT 0`；删除 `create_name`/`update_name`/`gmt_create`/`gmt_modified`。

- [x] **Step 3: 执行 DDL**

用 `pymysql`（已验证可用）连接 `.env` 的 `DB_URL`，开启 `CLIENT.MULTI_STATEMENTS` 执行脚本；执行前确认备份文件非空。

- [x] **Step 4: 验证表结构**

查询 `SHOW COLUMNS FROM asset_computer_info`，断言含 `create_time/update_time/create_by/update_by/update_by_name`，不含 `gmt_create/gmt_modified`；查询 `SELECT COUNT(*) FROM asset_inspection_template` 为 0（已重建）。

---

### Task 2: 19 个实体落位并统一基类

**Files:**
- Modify（V2 覆盖 V1）: `bory-asset/src/main/java/com/bory/asset/domain/AssetComputerInfo.java`、`AssetServerInfo.java`、`AssetCameraInfo.java`、`AssetEquipmentInfo.java`、`AssetEquipmentProductRelation.java`、`AssetInspectionRecord.java`、`AssetInspectionRecordDetail.java`、`AssetInspectionTemplate.java`、`AssetInspectionTemplateItem.java`
- Create: 同目录下 `AssetComputerConfigHistory.java`、`AssetComputerRepairRecord.java`、`AssetServerDisk.java`、`AssetServerNetwork.java`、`AssetServerService.java`、`AssetServerConfigHistory.java`、`AssetSurveillanceDevice.java`、`AssetCameraSnapshot.java`、`AssetInspectionItem.java`、`AssetEquipmentInspectionBinding.java`

**Interfaces:**
- Produces: 19 个实体，包 `com.bory.asset.domain`，均 `extends BaseEntity`。

- [x] **Step 1: 逐个改写实体**

对源包 `domain/entity/*.java` 每个文件执行：

1. `package com.bory.asset.domain;`
2. `public class X extends BaseEntity`（删除 `implements Serializable` 与 `serialVersionUID`）
3. 删除字段与访问器：`createBy`、`createName`、`gmtCreate`、`updateBy`、`updateName`、`gmtModified`、`remark`
4. 保留 `id`（`@TableId ASSIGN_ID`）、业务字段、`isDeleted`（`@TableLogic`）、`version`（`@Version`）
5. 新增：

```java
@TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
private String updateByName;

public String getUpdateByName() { return updateByName; }
public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
```

6. 清理无用 import（`Serializable` 等），补充 `com.bory.common.core.domain.BaseEntity`

- [x] **Step 2: 静态检查**

```bash
grep -rn "domain.entity\|createName\|updateName\|gmtCreate\|gmtModified" bory-asset/src/main/java/com/bory/asset/domain
```

Expected: 只匹配到 `updateByName`，无 `createName/updateName/gmtCreate/gmtModified/domain.entity`。

---

### Task 3: 19 个 Mapper

**Files:**
- Modify（覆盖）: 现有 9 个 `bory-asset/src/main/java/com/bory/asset/mapper/Asset*Mapper.java`
- Create: `AssetComputerConfigHistoryMapper`、`AssetComputerRepairRecordMapper`、`AssetServerDiskMapper`、`AssetServerNetworkMapper`、`AssetServerServiceMapper`、`AssetServerConfigHistoryMapper`、`AssetSurveillanceDeviceMapper`、`AssetCameraSnapshotMapper`、`AssetInspectionItemMapper`、`AssetEquipmentInspectionBindingMapper`（同目录）

**Interfaces:**
- Consumes: Task 2 实体
- Produces: `@Mapper public interface XMapper extends BaseMapper<X> {}`

- [x] **Step 1: 落 19 个接口**

import 改为 `com.bory.asset.domain.X`，其余保持 `@Mapper` + `BaseMapper<X>`；不添加任何方法。

- [x] **Step 2: 静态检查**

```bash
grep -rn "@Select\|@Insert\|@Update\|@Delete" bory-asset/src/main/java/com/bory/asset/mapper | wc -l
```

Expected: `0`。

---

### Task 4: 5 个聚合 DTO

**Files:**
- Copy: 源包 `domain/dto/AssetComputerSaveDTO.java`、`AssetEquipmentBundleDTO.java`、`AssetInspectionRecordBundleDTO.java`、`AssetInspectionTemplateBundleDTO.java`、`AssetServerSaveDTO.java` → `bory-asset/src/main/java/com/bory/asset/domain/dto/`

- [x] **Step 1: 复制并改包**

`package com.bory.asset.domain.dto;`，实体 import 改 `com.bory.asset.domain.*`；其余字段不动。

- [x] **Step 2: 确认无旧 DTO 冲突**

与现有 `AssetInspectionTemplateSaveDTO`、`AssetInspectionExecuteDTO` 不重名（后者 Task 7 删除）。

---

### Task 5: 9 个 Service 接口与实现

**Files:**
- Copy+rename: 源 `service/Asset*.java` → `bory-asset/.../service/IAsset*.java`（9 个）
- Copy+rename: 源 `service/impl/Asset*ServiceImpl.java` → `bory-asset/.../service/impl/`（9 个）

重命名映射：

```text
AssetCameraInfoService            → IAssetCameraInfoService
AssetComputerInfoService          → IAssetComputerInfoService
AssetComputerRepairRecordService  → IAssetComputerRepairRecordService
AssetEquipmentInfoService         → IAssetEquipmentInfoService
AssetInspectionItemService        → IAssetInspectionItemService
AssetInspectionRecordService      → IAssetInspectionRecordService
AssetInspectionTemplateService    → IAssetInspectionTemplateService
AssetServerInfoService            → IAssetServerInfoService
AssetSurveillanceDeviceService    → IAssetSurveillanceDeviceService
```

- [x] **Step 1: 接口改包与改名**

包 `com.bory.asset.service`；`public interface IAssetXxxService`；实体 import 改 `com.bory.asset.domain.X`。

- [x] **Step 2: 实现类适配**

逐文件执行：

1. `implements IAssetXxxService`，包 `com.bory.asset.service.impl`
2. 实体 import 改 `com.bory.asset.domain.X`
3. `IllegalArgumentException` → `ServiceException`（import `com.bory.common.exception.ServiceException`）
4. 版本校验改：

```java
OptimisticLockUtils.requireVersion(incoming.getVersion(), "服务器台账");
```

更新 0 行改：

```java
OptimisticLockUtils.checkUpdated(serverMapper.updateById(existing), "服务器台账");
```

（import `com.bory.common.utils.OptimisticLockUtils`；`IllegalStateException` 全部消除）
5. 删除 `incoming.getUpdateName()` / `existing.setUpdateName(...)` / `history.setCreateName(...)` / `history.setUpdateName(...)` 相关行
6. `operatorId` 回退改为仅 `dto.getOperatorId()`（`createBy` 是 String，不能与 Long 混用）
7. `com.fasterxml.jackson.databind.ObjectMapper` → `tools.jackson.databind.ObjectMapper`；`JsonProcessingException` 捕获改为 `tools.jackson.core.JacksonException`（或在 Jackson 3 下直接不捕获、按运行时异常处理，保持编译通过）
8. `validateCreate` 中必填状态保留（调用方负责补默认值）

- [x] **Step 3: 静态检查**

```bash
grep -rn "com.fasterxml\|IllegalArgumentException\|IllegalStateException\|getUpdateName\|setUpdateName\|getCreateName\|setCreateName" bory-asset/src/main/java/com/bory/asset/service
```

Expected: 无匹配。

---

### Task 6: 6 个 Controller 收敛到 bory-admin

**Files:**
- Create: `bory-admin/src/main/java/com/bory/web/controller/asset/AssetComputerInfoController.java`、`AssetServerInfoController.java`、`AssetEquipmentInfoController.java`、`AssetComputerRepairRecordController.java`、`AssetSurveillanceController.java`、`AssetInspectionController.java`

- [x] **Step 1: 复制并改包/import**

`package com.bory.web.controller.asset;`；Service 接口改 `IAsset*Service`，字段类型与构造器同步。

- [x] **Step 2: 分页改造**

每个 list 方法由：

```java
startPage();
List<AssetXxx> list = service.listXxx(query);
return getDataTable(list);
```

改为：

```java
return getDataTable(service.pageXxx(startPage(), query));
```

对应关系：`listComputers→pageComputers`、`listServers→pageServers`、`listEquipments→pageEquipments`、`listRepairRecords→pageRepairRecords`、`listDevices→pageDevices`、`listCameras→pageCameras`、`listItems→pageItems`、`listTemplates→pageTemplates`、`listRecords→pageRecords`。

- [x] **Step 3: 清理无用 import**

删除 `java.util.List`（若不再使用）等编译告警项。

---

### Task 7: 删除 V1 旧链路并适配 AssetInfoServiceImpl

**Files:**
- Delete: `bory-asset/.../service/IAssetInspectionService.java`
- Delete: `bory-asset/.../service/impl/AssetInspectionServiceImpl.java`
- Delete: `bory-admin/.../controller/asset/AssetInspectionTemplateController.java`
- Delete: `bory-admin/.../controller/asset/AssetInspectionRecordController.java`
- Delete: `bory-asset/.../domain/dto/AssetInspectionTemplateSaveDTO.java`
- Delete: `bory-asset/.../domain/dto/AssetInspectionExecuteDTO.java`
- Delete: `bory-asset/.../domain/vo/AssetInspectionDetailVO.java`
- Modify: `bory-asset/.../service/impl/AssetInfoServiceImpl.java`

- [x] **Step 1: 删除旧文件**

删除上述 7 个文件；`AssetInspectionRecordController` 删除前确认其引用的 `AssetInspectionExecuteDTO` 同步移除。

- [x] **Step 2: 扩展建档补编号/名称/默认状态**

`saveExtension` 中四个分支插入前分别补：

```java
if (StringUtils.isEmpty(equipment.getEquipmentCode())) equipment.setEquipmentCode(asset.getAssetCode());
if (StringUtils.isEmpty(equipment.getEquipmentName())) equipment.setEquipmentName(asset.getAssetName());
if (StringUtils.isEmpty(equipment.getEquipmentStatus())) equipment.setEquipmentStatus("RUNNING");

if (StringUtils.isEmpty(computer.getComputerCode())) computer.setComputerCode(asset.getAssetCode());
if (StringUtils.isEmpty(computer.getComputerName())) computer.setComputerName(asset.getAssetName());
if (StringUtils.isEmpty(computer.getComputerStatus())) computer.setComputerStatus("IN_USE");

if (StringUtils.isEmpty(server.getServerCode())) server.setServerCode(asset.getAssetCode());
if (StringUtils.isEmpty(server.getServerName())) server.setServerName(asset.getAssetName());
if (StringUtils.isEmpty(server.getServerType())) server.setServerType("PHYSICAL");
if (StringUtils.isEmpty(server.getServiceStatus())) server.setServiceStatus("RUNNING");

if (StringUtils.isEmpty(camera.getCameraCode())) camera.setCameraCode(asset.getAssetCode());
if (StringUtils.isEmpty(camera.getCameraName())) camera.setCameraName(asset.getAssetName());
if (StringUtils.isEmpty(camera.getCameraStatus())) camera.setCameraStatus("ONLINE");
```

- [x] **Step 3: 产品关联改 equipmentId**

`saveProducts` 全量替换为：

```java
private void saveProducts(AssetInfo asset, List<AssetEquipmentProductRelation> products)
{
    if (products == null || products.isEmpty())
    {
        return;
    }
    AssetEquipmentInfo equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<AssetEquipmentInfo>()
            .eq(AssetEquipmentInfo::getAssetId, asset.getId()).last("LIMIT 1"));
    if (equipment == null)
    {
        throw new ServiceException("可生产产品需先填写设备扩展信息（设备类型不能为空）");
    }
    List<Long> ids = products.stream().map(AssetEquipmentProductRelation::getProductId)
            .filter(Objects::nonNull).distinct().collect(Collectors.toList());
    Map<Long, Material> materials = ids.isEmpty() ? Collections.emptyMap()
            : materialMapper.selectByIds(ids).stream()
                    .collect(Collectors.toMap(Material::getId, Function.identity(), (a, b) -> a));
    Set<Long> seen = new HashSet<>();
    for (AssetEquipmentProductRelation row : products)
    {
        if (row.getProductId() == null || !seen.add(row.getProductId()))
        {
            throw new ServiceException("可生产产品的物料为空或重复：" + row.getProductId());
        }
        Material material = materials.get(row.getProductId());
        if (material == null)
        {
            throw new ServiceException("物料不存在：" + row.getProductId());
        }
        row.setId(null);
        row.setCompanyId(asset.getCompanyId());
        row.setEquipmentId(equipment.getId());
        row.setProductCode(material.getMaterialCode());
        row.setProductName(material.getMaterialName());
        if (row.getPriorityLevel() == null) row.setPriorityLevel(10);
        if (row.getStatus() == null) row.setStatus(1);
        productMapper.insert(row);
    }
}
```

- [x] **Step 4: 删除级联改按 equipmentId**

删除资产时先按 assetId 找 equipment，再删关联：

```java
AssetEquipmentInfo equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<AssetEquipmentInfo>()
        .eq(AssetEquipmentInfo::getAssetId, id).last("LIMIT 1"));
if (equipment != null)
{
    productMapper.delete(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
            .eq(AssetEquipmentProductRelation::getEquipmentId, equipment.getId()));
}
equipmentMapper.delete(new LambdaQueryWrapper<AssetEquipmentInfo>()
        .eq(AssetEquipmentInfo::getAssetId, id));
```

（删除原先直接按 `getAssetId` 删 product 的两行）

- [x] **Step 5: 详情产品聚合改按 equipmentId**

`selectAssetDetail` 中复用 equipment 查询结果，`products` 改为按 `equipment.getId()` 查询；无 equipment 时 `Collections.emptyList()`。

- [x] **Step 6: 时间线字段映射**

```java
timeline.add(line("INSPECTION", record.getInspectionNo(), "点检记录",
        record.getInspectionResult(), record.getInspectionDate()));
```

- [x] **Step 7: 残留引用检查**

```bash
grep -rn "IAssetInspectionService\|AssetInspectionExecuteDTO\|AssetInspectionTemplateSaveDTO\|AssetInspectionDetailVO" --include="*.java" . | grep -v "/target/"
```

Expected: 无匹配。

---

### Task 8: 单测与 Mockito 依赖

**Files:**
- Create: `bory-asset/src/test/java/com/bory/asset/service/impl/AssetServerInfoServiceImplTest.java`
- Modify: `bory-asset/pom.xml`

- [x] **Step 1: pom 增加 test 依赖**

在 `dependencyManagement` 固定 `org.mockito:mockito-core`、`org.mockito:mockito-junit-jupiter` 为 `5.23.0`；`dependencies` 中引入两者，`scope=test`。

- [x] **Step 2: 落单测**

复制源测试，改 `tools.jackson.databind.ObjectMapper`、`IAssetServerInfoService`；把 `assertThrows(IllegalStateException.class, ...)` 改为 `assertThrows(ServiceException.class, ...)`（版本不一致走 `OptimisticLockUtils.checkUpdated`，但本用例在版本比对阶段即抛 `ServiceException`）。

- [x] **Step 3: 跑单测**

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home
mvn -q -pl bory-asset -am -DskipTests=false -Dtest=AssetServerInfoServiceImplTest test
```

Expected: BUILD SUCCESS，2 个用例通过。

---

### Task 9: 全量编译与打包

- [x] **Step 1: 编译**

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home
mvn -q -pl bory-admin -am -DskipTests package
```

Expected: BUILD SUCCESS；若报错，按编译错误逐项修复（重点：实体字段改名后的残留引用）。

- [x] **Step 2: 静态终检**

```bash
grep -rn "domain.entity" bory-asset/src/main/java | wc -l          # 0
grep -rn "@Select\|@Insert\|@Update\|@Delete" bory-asset/src/main/java/com/bory/asset/mapper | wc -l  # 0
find bory-asset/src/main/java/com/bory/asset/domain -name "*.java" | wc -l  # 28（19 新 + 9 既有非扩展实体）
```

---

### Task 10: 启动冒烟

- [x] **Step 1: 单命令闭环冒烟**

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home
mvn -q -pl bory-admin -am -DskipTests install && \
(mvn -q -pl bory-admin -DskipTests package) && \
(java -jar bory-admin/target/bory-admin.jar --server.port=8081 > /tmp/bory-asset-v2-smoke.log 2>&1 & echo $! > /tmp/bory-asset-v2.pid) && \
for i in $(seq 1 60); do grep -q "启动成功\|Started BoryApplication" /tmp/bory-asset-v2-smoke.log && break; sleep 1; done; \
tail -20 /tmp/bory-asset-v2-smoke.log; kill $(cat /tmp/bory-asset-v2.pid)
```

Expected: 日志出现 `Started BoryApplication`，无 BeanCreationException / BindingException。

- [x] **Step 2: 记录结果**

将冒烟日志关键行与表数量（`SHOW TABLES LIKE 'asset_%'`）写入最终回复，不提交 git。

---

## 执行结果记录（2026-12-05）

- **DDL**：19 张表已在本机 aerps 库执行；`asset_*` 表共 31 张；旧点检模板 6+6 行已备份至 `sql/asset/backup/asset_inspection_template_backup_20261205.sql`
- **实体/Mapper**：domain 顶层 33 个 java（19 新 + 14 既有），30 个 `extends BaseEntity`；Mapper 注解 SQL 0 处
- **Service/Controller**：9 接口 + 9 实现 + 6 Controller；单测 `AssetServerInfoServiceImplTest` 2/2 通过（含乐观锁冲突 409 用例）
- **编译**：`mvn -pl bory-admin -am -DskipTests package` 15 模块 BUILD SUCCESS
- **冒烟**：`Started BoryApplication in 5.798s`（端口 18099，避开本机 8080 占用实例），`GET /captchaImage` 返回 200 且内容正常，无 APPLICATION FAILED TO START
- **偏差**：计划预期 domain 实体 28 个，实测 33 个（19 新 + 14 既有）；Mockito 传递的 byte-buddy 1.17.7 本地缺失，pom 显式锁定 1.17.8

