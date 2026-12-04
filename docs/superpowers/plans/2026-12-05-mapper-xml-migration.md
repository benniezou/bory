# Mapper 注解 SQL 迁移至 XML 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 8 个业务模块的 119 个注解 SQL 方法迁移为 59 个同名 XML mapper 文件，行为零变化，按模块分 8 批提交。

**Architecture:** 每个含注解 SQL 的 Mapper 接口对应一个同名 XML（`namespace` = 接口全限定名，statement `id` = 方法名）。SQL 原样搬运、统一 `resultType`（`domain` 直系实体用简单别名、`domain.vo` 用全限定名）。每批静态校验 + 编译 + 启动冒烟后独立提交。

**Tech Stack:** Spring Boot 3 / MyBatis-Plus（`mapper-locations: classpath*:mapper/**/*Mapper.xml` 已全局配置）/ Maven 多模块 / JDK 25 / Python 3（校验脚本）

**Spec:** `docs/superpowers/specs/2026-12-05-mapper-xml-migration-design.md`

## Global Constraints

- 仅改 8 个模块：`bory-qc`、`bory-md`、`bory-purchase`、`bory-customer`、`bory-inventory`、`bory-asset`、`bory-outsource`、`bory-production`；不动 `bory-system`/`bory-dataproc`/`bory-quartz`。
- 不迁移 `BaseMapper` 内置 CRUD；不删除任何 `@Param`、`@Mapper`；不改 `mapper-locations`、不改任何 `pom.xml`。
- SQL 语义零变化：`SELECT *`、`FOR UPDATE`、物理 `DELETE`、`INSERT IGNORE`、`now()` 等原样保留；不做任何优化。
- `resultType` 规则：`com.bory.**.domain` 直系实体 → 简单别名（如 `AssetInfo`）；`domain.vo` 下的 VO → 全限定名（如 `com.bory.asset.domain.vo.AssetRepairPartVO`）；`Map` → `java.util.Map`；标量 → `int` / `long` / `java.math.BigDecimal` / `java.lang.String`。
- XML 路径：`src/main/resources/mapper/<模块简称>/XxxMapper.xml`；文件头用标准 MyBatis 3 DTD；每个 statement 上方一行中文注释。
- 所有 `mvn` 命令串行执行；每次执行前先 `ps aux | grep -E "mvn|surefire" | grep -v grep` 确认无残留构建进程（历史教训：同仓库并行构建会导致假死）。
- 提交格式：`refactor(<scope>): <中文简述>`，subject ≤100 字符、不以句号或感叹号结尾（`.githooks/commit-msg` 强制校验）。
- 工作目录固定为仓库根：`/Users/bennie.zou/Desktop/benerp/bory`。

## File Structure

**新建（59 个 XML）:**

- `bory-qc/src/main/resources/mapper/qc/`：`QcInspLotMapper.xml`、`QcNcrMapper.xml`
- `bory-md/src/main/resources/mapper/md/`：`MaterialBomMapper.xml`、`SiteMapper.xml`、`SiteUsageMapper.xml`
- `bory-purchase/src/main/resources/mapper/purchase/`：`SupplierMaterialMapper.xml`、`SupplierPriceMapper.xml`
- `bory-customer/src/main/resources/mapper/customer/`：`CustomerContractLineMapper.xml`、`SalesDeliveryLineMapper.xml`、`SalesDeliveryMapper.xml`、`SalesOrderMapper.xml`
- `bory-inventory/src/main/resources/mapper/inventory/`：`InventoryBalanceMapper.xml`、`InventoryCountItemMapper.xml`、`InventoryCountMapper.xml`、`InventoryIssueItemMapper.xml`、`InventoryIssueMapper.xml`、`InventoryReservationMapper.xml`、`InventoryTransferItemMapper.xml`、`InventoryTransferMapper.xml`、`StockReceiptItemMapper.xml`、`StockReceiptMapper.xml`
- `bory-asset/src/main/resources/mapper/asset/`：`AssetCapitalizationMapper.xml`、`AssetCategoryMapper.xml`、`AssetDepreciationMapper.xml`、`AssetInfoMapper.xml`、`AssetRepairPartMapper.xml`、`AssetRepairRecordMapper.xml`、`MoldComponentMapper.xml`、`MoldFileMapper.xml`、`MoldMapper.xml`、`MoldProductMapper.xml`、`MoldUsageMapper.xml`
- `bory-outsource/src/main/resources/mapper/outsource/`：`InvOutsideStockMapper.xml`、`InvOutsideTransactionMapper.xml`、`OsAlertLogMapper.xml`、`OsCostRecordMapper.xml`、`OsMaterialIssueMapper.xml`、`OsMaterialReturnMapper.xml`、`OsOrderChangeMapper.xml`、`OsOrderDetailMapper.xml`、`OsOrderMapper.xml`、`OsOrderMaterialMapper.xml`、`OsOrderMoldMapper.xml`、`OsOrderOperationMapper.xml`、`OsQcRecordMapper.xml`、`OsReceiptMapper.xml`、`OsReconcileStatementMapper.xml`
- `bory-production/src/main/resources/mapper/production/`：`MrpCompareMapper.xml`、`MrpPlanMapper.xml`、`MrpProductionSuggestionMapper.xml`、`MrpPurchaseSuggestionMapper.xml`、`MrpRunLockMapper.xml`、`MrpSourceMapper.xml`、`ProdInspTaskMapper.xml`、`ProductionOrderMapper.xml`、`ProductionOrderMaterialMapper.xml`、`ProductionOrderMrpRelMapper.xml`、`ProductionOrderStateLogMapper.xml`、`ProductionWorkReportMapper.xml`

**修改（59 个接口）:** 上述 XML 各对应一个同名接口，删除其中 `@Select`/`@Insert`/`@Update`/`@Delete` 注解及无用 import，逻辑零改动。

**临时工具（不进仓库）:** `/tmp/mapper_migration/verify_mapper_binding.py`、`/tmp/mapper_migration/baseline/`（注解原文备份）、`/tmp/mapper_migration/boot.log`。

## 公共转换范式

以下三种形态覆盖全部 119 个方法，转换时逐字搬运 SQL 内容：

**范式 A：text block → `<select>`**

改造前（`InventoryBalanceMapper.java`）：

```java
    @Select("""
            SELECT * FROM inv_balance
            WHERE material_id = #{materialId}
              AND warehouse_site_id = #{warehouseSiteId}
            FOR UPDATE
            """)
    InventoryBalance selectForUpdate(@Param("materialId") Long materialId,
                                     @Param("warehouseSiteId") Long warehouseSiteId);
```

改造后（`InventoryBalanceMapper.xml`）：

```xml
    <!-- 按六维锁定余额行；不存在时返回 null -->
    <select id="selectForUpdate" resultType="InventoryBalance">
        SELECT * FROM inv_balance
        WHERE material_id = #{materialId}
          AND warehouse_site_id = #{warehouseSiteId}
        FOR UPDATE
    </select>
```

**范式 B：`<script>` 动态 SQL → 原生动态标签**

改造前（`MrpProductionSuggestionMapper.java`）：

```java
    @Select("<script>"
            + "select * from mrp_production_suggestion where del_flag = '0' and id in "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + " order by id for update"
            + "</script>")
    List<MrpProductionSuggestion> selectByIdsForUpdate(@Param("ids") List<Long> ids);
```

改造后（`MrpProductionSuggestionMapper.xml`）：

```xml
    <!-- 按ID批量锁定建议行 -->
    <select id="selectByIdsForUpdate" resultType="MrpProductionSuggestion">
        select * from mrp_production_suggestion where del_flag = '0' and id in
        <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
        order by id for update
    </select>
```

**范式 C：物理 `DELETE` / 标量返回**

```xml
    <!-- 物理删除：按模具ID清空组件行（非逻辑删除） -->
    <delete id="deleteByMoldId">
        DELETE FROM mold_component WHERE mold_id = #{moldId}
    </delete>

    <!-- 查询当前最大行号 -->
    <select id="maxLineNo" resultType="int">
        SELECT COALESCE(MAX(line_no), 0) FROM asset_repair_part WHERE repair_id = #{repairId}
    </select>
```

**XML 文件骨架（所有 59 个文件统一使用）：**

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper
PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
"http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="接口全限定名">

    <!-- 中文注释 -->
    <select id="方法名" resultType="...">
        SQL 原文
    </select>

</mapper>
```

**接口侧改动模板：**

```java
// 删除前：@Select("...") / @Insert("...") / @Update("...") / @Delete("...") 及其 import
// 删除后仅保留：
    /**
     * 原 javadoc 原样保留
     */
    QcInspLot selectByIdForUpdate(@Param("id") Long id);
```

`@Param` 注解、接口 javadoc、`@Mapper`、`extends BaseMapper<X>` 一律保留。

### Task 0: 搭建验证工具与迁移基线

**Files:**
- Create: `/tmp/mapper_migration/verify_mapper_binding.py`（不进仓库）
- Create: `/tmp/mapper_migration/baseline/`（注解原文备份，不进仓库）

**Interfaces:**
- Consumes: 无
- Produces: `verify_mapper_binding.py <模块目录> [...]` —— 供 Task 1–8 共用，退出码 0 为通过

- [ ] **Step 1: 确认工作区状态并备份 8 个模块的接口原文**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
git status --short   # 存在用户已确认保留的既有改动（非 mapper 文件）；不得 add/commit 它们
ps aux | grep -E "mvn|surefire" | grep -v grep   # 预期无残留构建进程
mkdir -p /tmp/mapper_migration/baseline
for m in bory-qc bory-md bory-purchase bory-customer bory-inventory bory-asset bory-outsource bory-production; do
  mkdir -p /tmp/mapper_migration/baseline/$m
  cp -R $m/src/main/java /tmp/mapper_migration/baseline/$m/
done
ls /tmp/mapper_migration/baseline
```

Expected: 无残留 mvn 进程；`ls` 输出 8 个模块目录名。既有未提交改动保持原样，后续提交仅用精确路径。

- [ ] **Step 2: 写入校验脚本**

写入 `/tmp/mapper_migration/verify_mapper_binding.py`，完整内容：

```python
#!/usr/bin/env python3
"""校验 Mapper 接口方法与 XML statement 一一对应。

规则：
1. 存在同名 XML 的接口：namespace 必须等于接口全限定名，
   XML statement id 集合必须与接口自身声明的方法集合完全相等
   （default / static 方法不计入）。
2. 不存在 XML 的接口：不得再含 @Select/@Insert/@Update/@Delete 注解（防漏迁）。

用法: python3 verify_mapper_binding.py <模块目录> [<模块目录> ...]
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

TAGS = {"select", "insert", "update", "delete"}
SQL_ANNOTATION = re.compile(r"@(Select|Insert|Update|Delete)\b")


def sanitize(src):
    """剥离注释与字符串字面量，避免其中的括号干扰方法名解析。"""
    src = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
    src = re.sub(r"//[^\n]*", "", src)
    src = re.sub(r'""".*?"""', '""', src, flags=re.S)
    src = re.sub(r'"(?:\\.|[^"\\])*"', '""', src)
    return src


def parse_interface(java_path):
    """返回 (全限定接口名, 方法名集合, 是否残留SQL注解)。"""
    raw = java_path.read_text(encoding="utf-8")
    src = sanitize(raw)
    pkg = re.search(r"^\s*package\s+([\w.]+)\s*;", src, flags=re.M)
    iface = re.search(r"\binterface\s+(\w+)", src)
    if not pkg or not iface:
        raise ValueError(f"无法解析接口声明: {java_path}")
    fqn = f"{pkg.group(1)}.{iface.group(1)}"
    body = src.split("{", 1)[1].rsplit("}", 1)[0]

    methods = set()
    depth = 0
    i = 0
    while i < len(body):
        ch = body[i]
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
        elif ch == "(" and depth == 0:
            start = max(body.rfind(";", 0, i), body.rfind("}", 0, i)) + 1
            prefix = body[start:i]
            name_match = re.search(r"(\w+)\s*$", prefix)
            if name_match:
                name = name_match.group(1)
                head = prefix[: name_match.start()]
                if not re.search(r"\b(default|static)\b", head):
                    methods.add(name)
            paren = 1
            j = i + 1
            while j < len(body) and paren:
                if body[j] == "(":
                    paren += 1
                elif body[j] == ")":
                    paren -= 1
                j += 1
            i = j - 1
        i += 1
    return fqn, methods, bool(SQL_ANNOTATION.search(src))


def parse_xml(xml_path):
    root = ET.parse(xml_path).getroot()
    ids = {el.get("id") for el in root if el.tag in TAGS}
    return root.get("namespace"), ids


def main(module_dirs):
    failures = 0
    for module in module_dirs:
        mdir = Path(module)
        if not mdir.is_dir():
            print(f"[FAIL] 模块目录不存在: {module}")
            failures += 1
            continue
        java_files = sorted(mdir.glob("src/main/java/**/*Mapper.java"))
        xml_files = sorted(mdir.glob("src/main/resources/mapper/**/*.xml"))
        xml_by_stem = {x.stem: x for x in xml_files}
        print(f"== {module}: {len(java_files)} 个接口, {len(xml_files)} 个 XML ==")
        for jf in java_files:
            fqn, methods, has_sql_annotation = parse_interface(jf)
            xml_path = xml_by_stem.pop(jf.stem, None)
            if xml_path is None:
                if has_sql_annotation:
                    print(f"[FAIL] {jf}: 仍有 SQL 注解但没有 XML")
                    failures += 1
                else:
                    print(f"[SKIP] {fqn}: 无注解 SQL，无需 XML")
                continue
            ns, ids = parse_xml(xml_path)
            if ns != fqn:
                print(f"[FAIL] {xml_path}: namespace={ns!r} 应为 {fqn!r}")
                failures += 1
            missing = methods - ids
            extra = ids - methods
            if missing:
                print(f"[FAIL] {xml_path}: 接口方法缺少 statement {sorted(missing)}")
                failures += 1
            if extra:
                print(f"[FAIL] {xml_path}: XML 多出 statement {sorted(extra)}")
                failures += 1
            if not missing and not extra and ns == fqn:
                print(f"[ OK ] {fqn}: {len(ids)} 个 statement 全匹配")
        for stem, xp in xml_by_stem.items():
            print(f"[FAIL] {xp}: 找不到同名接口 {stem}.java")
            failures += 1
    print("==" + (" 全部通过 " if failures == 0 else f" 失败 {failures} 项 ") + "==")
    return 0 if failures == 0 else 1


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("用法: python3 verify_mapper_binding.py <模块目录> [...]")
        sys.exit(2)
    sys.exit(main(sys.argv[1:]))
```

- [ ] **Step 3: 用脚本跑迁移前基线（验证脚本能识别漏迁）**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-qc bory-md bory-purchase bory-customer bory-inventory bory-asset bory-outsource bory-production
echo "exit=$?"
```

Expected: `exit=1`，59 条 `[FAIL] ... 仍有 SQL 注解但没有 XML`。这证明脚本可检测漏迁。

### Task 1: bory-qc（2 文件 / 2 方法）

**Files:**
- Create: `bory-qc/src/main/resources/mapper/qc/QcInspLotMapper.xml`
- Create: `bory-qc/src/main/resources/mapper/qc/QcNcrMapper.xml`
- Modify: `bory-qc/src/main/java/com/bory/qc/mapper/QcInspLotMapper.java`
- Modify: `bory-qc/src/main/java/com/bory/qc/mapper/QcNcrMapper.java`

**Interfaces:**
- Consumes: Task 0 的校验脚本
- Produces: `namespace="com.bory.qc.mapper.QcInspLotMapper"`（1 个 statement）、`namespace="com.bory.qc.mapper.QcNcrMapper"`（1 个 statement）

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `QcInspLotMapper.selectByIdForUpdate` | @Select | `QcInspLot` |
| `QcNcrMapper.selectByIdForUpdate` | @Select | `QcNcr` |

- [ ] **Step 1: 创建两个 XML**

`bory-qc/src/main/resources/mapper/qc/QcInspLotMapper.xml`：

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper
PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
"http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.bory.qc.mapper.QcInspLotMapper">

    <!-- 按检验批ID锁定行，不存在返回 null -->
    <select id="selectByIdForUpdate" resultType="QcInspLot">
        SELECT * FROM quality_insp_lot WHERE id = #{id} FOR UPDATE
    </select>

</mapper>
```

`bory-qc/src/main/resources/mapper/qc/QcNcrMapper.xml`：

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper
PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
"http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.bory.qc.mapper.QcNcrMapper">

    <!-- 按不合格品单ID锁定行，不存在返回 null -->
    <select id="selectByIdForUpdate" resultType="QcNcr">
        SELECT * FROM quality_ncr WHERE id = #{id} FOR UPDATE
    </select>

</mapper>
```

- [ ] **Step 2: 修改两个接口，删除 `@Select` 注解与 import**

`QcInspLotMapper.java` 改后（其余 javadoc、`@Mapper`、`extends BaseMapper<QcInspLot>` 保持不变）：

```java
package com.bory.qc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qc.domain.QcInspLot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface QcInspLotMapper extends BaseMapper<QcInspLot>
{
    /**
     * 按检验批ID锁定行，不存在返回 null。
     */
    QcInspLot selectByIdForUpdate(@Param("id") Long id);
}
```

`QcNcrMapper.java` 同样处理：删除 `@Select("SELECT * FROM quality_ncr WHERE id = #{id} FOR UPDATE")` 与 `org.apache.ibatis.annotations.Select` import。

- [ ] **Step 3: 静态校验**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
xmllint --noout bory-qc/src/main/resources/mapper/qc/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-qc/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-qc
```

Expected: `XML OK`、`注解已清零`、脚本输出 `全部通过` 且 exit=0。

- [ ] **Step 4: 编译**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
ps aux | grep -E "mvn|surefire" | grep -v grep
mvn -q -pl bory-qc -am compile
```

Expected: 编译成功，无输出报错。

- [ ] **Step 5: 启动冒烟**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
if lsof -ti:8081 >/dev/null 2>&1; then lsof -ti:8081 | xargs kill; sleep 2; fi
nohup mvn -pl bory-admin -am spring-boot:run -Dspring-boot.run.arguments="--server.port=8081" > /tmp/mapper_migration/boot.log 2>&1 &
MVN_RUN_PID=$!
for i in $(seq 1 90); do
  if grep -q "启动成功" /tmp/mapper_migration/boot.log 2>/dev/null; then echo "BOOT OK"; break; fi
  if grep -qE "APPLICATION FAILED TO START|BUILD FAILURE|Invalid bound statement" /tmp/mapper_migration/boot.log 2>/dev/null; then
    echo "BOOT FAILED"; tail -60 /tmp/mapper_migration/boot.log; break; fi
  sleep 2
done
if lsof -ti:8081 >/dev/null 2>&1; then lsof -ti:8081 | xargs kill; fi
kill $MVN_RUN_PID 2>/dev/null
```

Expected: `BOOT OK`。（使用 8081 端口，避免干扰用户可能在 8080 运行的应用。）

- [ ] **Step 6: 提交**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
git add bory-qc/src/main/resources/mapper/qc bory-qc/src/main/java/com/bory/qc/mapper
git commit -m "refactor(qc): 检验批与 NCR Mapper 注解 SQL 迁移至 XML"
```

### Task 2: bory-md（3 文件 / 4 方法）

**Files:**
- Create: `bory-md/src/main/resources/mapper/md/MaterialBomMapper.xml`、`SiteMapper.xml`、`SiteUsageMapper.xml`
- Modify: `bory-md/src/main/java/com/bory/material/mapper/MaterialBomMapper.java`、`bory-md/src/main/java/com/bory/site/mapper/SiteMapper.java`、`bory-md/src/main/java/com/bory/site/mapper/SiteUsageMapper.java`

**Interfaces:**
- Consumes: Task 0 的校验脚本
- Produces: 3 个 XML，namespace 分别为 `com.bory.material.mapper.MaterialBomMapper`、`com.bory.site.mapper.SiteMapper`、`com.bory.site.mapper.SiteUsageMapper`

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `MaterialBomMapper.lockParentMaterialForUpdate` | @Select | `long` |
| `SiteMapper.updateDescendantPaths` | @Update | 无（int 返回值不需要 resultType） |
| `SiteMapper.softDeleteById` | @Update | 无 |
| `SiteUsageMapper.softDeleteBySiteId` | @Update | 无 |

**注意:** `SiteMapper` 的两条 SQL 为多行 `+` 拼接，含 `CONCAT`/`SUBSTRING`/`LIKE`，逐字搬运；`#{}` 名与 `@Param` 一致（`oldPrefix`/`newPrefix`/`levelDelta`、`id`/`operator`）。

- [ ] **Step 1: 创建 3 个 XML**

按公共范式 A/B 与 XML 骨架，逐条从备份文件 `/tmp/mapper_migration/baseline/bory-md/src/main/java/...` 提取 SQL 原文写入。`MaterialBomMapper.lockParentMaterialForUpdate` 的完整 XML 内容：

```xml
    <!-- 对成品物料加行级排他锁（发布切换默认版本前调用） -->
    <select id="lockParentMaterialForUpdate" resultType="long">
        SELECT id FROM material WHERE id = #{materialId} FOR UPDATE
    </select>
```

`SiteMapper`/`SiteUsageMapper` 全部为 `<update>` 标签，无 resultType，SQL 逐字取自备份文件。

- [ ] **Step 2: 修改 3 个接口，删除 4 处注解及 `Select`/`Update` import**

保留 `@Param`、`@Mapper`、javadoc、`extends BaseMapper<X>`。

- [ ] **Step 3: 静态校验**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
xmllint --noout bory-md/src/main/resources/mapper/md/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-md/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-md
```

Expected: 三项通过，脚本 exit=0。注意 `SiteChangeLogMapper` 含 default 方法但无注解，脚本应输出 `[SKIP]`。

- [ ] **Step 4: 编译**

```bash
mvn -q -pl bory-md -am compile
```

- [ ] **Step 5: 启动冒烟**（命令同 Task 1 Step 5）

Expected: `BOOT OK`。

- [ ] **Step 6: 提交**

```bash
git add bory-md/src/main/resources/mapper/md bory-md/src/main/java/com/bory/material/mapper bory-md/src/main/java/com/bory/site/mapper
git commit -m "refactor(md): 物料 BOM 与地点 Mapper 注解 SQL 迁移至 XML"
```

### Task 3: bory-purchase（2 文件 / 3 方法）

**Files:**
- Create: `bory-purchase/src/main/resources/mapper/purchase/SupplierMaterialMapper.xml`、`SupplierPriceMapper.xml`
- Modify: `bory-purchase/src/main/java/com/bory/purchase/mapper/SupplierMaterialMapper.java`、`SupplierPriceMapper.java`

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `SupplierMaterialMapper.selectByIdForUpdate` | @Select | `SupplierMaterial` |
| `SupplierPriceMapper.selectOverlappingPrices` | @Select | `SupplierPrice` |
| `SupplierPriceMapper.selectValidPrices` | @Select | `SupplierPrice` |

**注意:** `selectOverlappingPrices` 可能含日期区间条件与多参数 `@Param`，`#{}` 名保持不变。

- [ ] **Step 1: 创建 2 个 XML**（SQL 从备份文件逐字提取）
- [ ] **Step 2: 修改 2 个接口，删除 3 处 `@Select` 及 import**
- [ ] **Step 3: 静态校验**

```bash
xmllint --noout bory-purchase/src/main/resources/mapper/purchase/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-purchase/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-purchase
```

- [ ] **Step 4: 编译** `mvn -q -pl bory-purchase -am compile`
- [ ] **Step 5: 启动冒烟**（命令同 Task 1 Step 5）
- [ ] **Step 6: 提交**

```bash
git add bory-purchase/src/main/resources/mapper/purchase bory-purchase/src/main/java/com/bory/purchase/mapper
git commit -m "refactor(purchase): 供应商物料与价格 Mapper 注解 SQL 迁移至 XML"
```

### Task 4: bory-customer（4 文件 / 8 方法）

**Files:**
- Create: `bory-customer/src/main/resources/mapper/customer/CustomerContractLineMapper.xml`、`SalesDeliveryLineMapper.xml`、`SalesDeliveryMapper.xml`、`SalesOrderMapper.xml`
- Modify: `bory-customer/src/main/java/com/bory/customer/contract/mapper/CustomerContractLineMapper.java`、`bory-customer/src/main/java/com/bory/sales/mapper/SalesDeliveryLineMapper.java`、`SalesDeliveryMapper.java`、`SalesOrderMapper.java`

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `CustomerContractLineMapper.selectForUpdate` | @Select | `CustomerContractLine` |
| `CustomerContractLineMapper.sumOrderedQty` | @Select | `java.math.BigDecimal` |
| `CustomerContractLineMapper.sumOrderedQtyReadOnly` | @Select | `java.math.BigDecimal` |
| `CustomerContractLineMapper.selectActiveLineOptions` | @Select | `com.bory.customer.contract.domain.vo.ContractLineOption` |
| `CustomerContractLineMapper.deleteByContractIdPhysical` | @Delete | 无 |
| `SalesDeliveryLineMapper.deleteByDeliveryIdPhysical` | @Delete | 无 |
| `SalesDeliveryMapper.selectByIdForUpdate` | @Select | `SalesDelivery` |
| `SalesOrderMapper.selectByIdForUpdate` | @Select | `SalesOrder` |

**注意:** 两条 `@Delete` 为物理删除，XML 注释中标注「物理删除」；`sumOrderedQty*` 含子查询与 `ifnull/coalesce`；`selectActiveLineOptions` 为 `<script>` 包裹并含 1 个 `<if test='materialId != null'>`，按范式 B 转换；全部逐字搬运。

- [ ] **Step 1: 创建 4 个 XML**（SQL 从备份文件逐字提取）
- [ ] **Step 2: 修改 4 个接口，删除 8 处注解及 import**
- [ ] **Step 3: 静态校验**

```bash
xmllint --noout bory-customer/src/main/resources/mapper/customer/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-customer/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-customer
```

Expected: 脚本对 `CustomerMapper`（default 方法、无注解）输出 `[SKIP]`。

- [ ] **Step 4: 编译** `mvn -q -pl bory-customer -am compile`
- [ ] **Step 5: 启动冒烟**（命令同 Task 1 Step 5）
- [ ] **Step 6: 提交**

```bash
git add bory-customer/src/main/resources/mapper/customer bory-customer/src/main/java/com/bory/customer/contract/mapper bory-customer/src/main/java/com/bory/sales/mapper
git commit -m "refactor(customer): 合同与销售 Mapper 注解 SQL 迁移至 XML"
```

### Task 5: bory-inventory（10 文件 / 14 方法）

**Files:**
- Create: `bory-inventory/src/main/resources/mapper/inventory/` 下 10 个 XML（清单见 File Structure）
- Modify: `bory-inventory/src/main/java/com/bory/inv/mapper/` 下 10 个同名接口

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `InventoryBalanceMapper.selectForUpdate` | @Select | `InventoryBalance` |
| `InventoryBalanceMapper.selectByIdForUpdate` | @Select | `InventoryBalance` |
| `InventoryBalanceMapper.selectDashboardMetrics` | @Select | `java.util.Map` |
| `InventoryBalanceMapper.sumAvailableByMaterial` | @Select | `java.math.BigDecimal` |
| `InventoryCountItemMapper.deleteByCountId` | @Delete | 无 |
| `InventoryCountMapper.selectByIdForUpdate` | @Select | `InventoryCount` |
| `InventoryIssueItemMapper.deleteByIssueId` | @Delete | 无 |
| `InventoryIssueItemMapper.selectByIssueIdForUpdate` | @Select | `InventoryIssueItem` |
| `InventoryIssueMapper.selectByIdForUpdate` | @Select | `InventoryIssue` |
| `InventoryReservationMapper.selectByIdForUpdate` | @Select | `InventoryReservation` |
| `InventoryTransferItemMapper.deleteByTransferId` | @Delete | 无 |
| `InventoryTransferMapper.selectByIdForUpdate` | @Select | `InventoryTransfer` |
| `StockReceiptItemMapper.deleteByReceiptId` | @Delete | 无 |
| `StockReceiptMapper.selectByIdForUpdate` | @Select | `StockReceipt` |

**注意:** 本模块多为 Java text block（`"""`），按范式 A 转换；`selectDashboardMetrics` 的列别名（`skuCount` 等）原样保留并配 `resultType="java.util.Map"`。

- [ ] **Step 1: 创建 10 个 XML**（SQL 从备份文件逐字提取）
- [ ] **Step 2: 修改 10 个接口，删除 14 处注解及 import**
- [ ] **Step 3: 静态校验**

```bash
xmllint --noout bory-inventory/src/main/resources/mapper/inventory/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-inventory/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-inventory
```

- [ ] **Step 4: 编译** `mvn -q -pl bory-inventory -am compile`
- [ ] **Step 5: 启动冒烟**（命令同 Task 1 Step 5）
- [ ] **Step 6: 提交**

```bash
git add bory-inventory/src/main/resources/mapper/inventory bory-inventory/src/main/java/com/bory/inv/mapper
git commit -m "refactor(inventory): 库存 Mapper 注解 SQL 迁移至 XML"
```

### Task 6: bory-asset（11 文件 / 23 方法，含 mold 子包）

**Files:**
- Create: `bory-asset/src/main/resources/mapper/asset/` 下 11 个 XML（清单见 File Structure）
- Modify: `bory-asset/src/main/java/com/bory/asset/mapper/` 6 个接口 + `bory-asset/src/main/java/com/bory/mold/mapper/` 5 个接口

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `AssetCapitalizationMapper.selectByIdForUpdate` | @Select | `AssetCapitalization` |
| `AssetCategoryMapper.countByCodeIncludeDeleted` | @Select | `long` |
| `AssetCategoryMapper.countByCodeIncludeDeletedExcludeId` | @Select | `long` |
| `AssetCategoryMapper.selectByCodeIncludeDeleted` | @Select | `AssetCategory` |
| `AssetCategoryMapper.selectChildCodesIncludeDeleted` | @Select | `java.lang.String` |
| `AssetCategoryMapper.selectAllIncludeDeleted` | @Select | `AssetCategory` |
| `AssetDepreciationMapper.selectByIdForUpdate` | @Select | `AssetDepreciation` |
| `AssetInfoMapper.selectByIdForUpdate` | @Select | `AssetInfo` |
| `AssetInfoMapper.countByAssetCodeIncludeDeleted` | @Select | `long` |
| `AssetInfoMapper.sumNetValueExcludingScrapped` | @Select | `java.math.BigDecimal` |
| `AssetRepairPartMapper.selectPartVOs` | @Select | `com.bory.asset.domain.vo.AssetRepairPartVO` |
| `AssetRepairPartMapper.sumPostedCostByRepair` | @Select | `java.math.BigDecimal` |
| `AssetRepairPartMapper.sumPostedCostByAsset` | @Select | `java.math.BigDecimal` |
| `AssetRepairPartMapper.maxLineNo` | @Select | `int` |
| `AssetRepairRecordMapper.selectByIdForUpdate` | @Select | `AssetRepairRecord` |
| `MoldComponentMapper.deleteByMoldId` | @Delete | 无 |
| `MoldFileMapper.deleteByMoldId` | @Delete | 无 |
| `MoldMapper.selectByIdForUpdate` | @Select | `Mold` |
| `MoldMapper.countByActiveMoldCode` | @Select | `long` |
| `MoldMapper.updateStatusCas` | @Update | 无 |
| `MoldMapper.countActiveUsage` | @Select | `long` |
| `MoldProductMapper.deleteByMoldId` | @Delete | 无 |
| `MoldUsageMapper.selectByIdForUpdate` | @Select | `MoldUsage` |

**注意:** 3 条 mold 物理 `DELETE` 必须原样保留并在注释标注；`updateStatusCas` 为 CAS 状态更新，`#{}` 名与 `@Param` 一致；`AssetRepairPartMapper.selectPartVOs` 的 SQL 为多列拼接查询（`rp.`/`ii.` 前缀），逐字搬运。

- [ ] **Step 1: 创建 11 个 XML**（SQL 从备份文件逐字提取）
- [ ] **Step 2: 修改 11 个接口，删除 23 处注解及 import**
- [ ] **Step 3: 静态校验**

```bash
xmllint --noout bory-asset/src/main/resources/mapper/asset/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-asset/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-asset
```

- [ ] **Step 4: 编译** `mvn -q -pl bory-asset -am compile`
- [ ] **Step 5: 启动冒烟**（命令同 Task 1 Step 5）
- [ ] **Step 6: 提交**

```bash
git add bory-asset/src/main/resources/mapper/asset bory-asset/src/main/java/com/bory/asset/mapper bory-asset/src/main/java/com/bory/mold/mapper
git commit -m "refactor(asset): 资产与模具 Mapper 注解 SQL 迁移至 XML"
```

### Task 7: bory-outsource（15 文件 / 27 方法）

**Files:**
- Create: `bory-outsource/src/main/resources/mapper/outsource/` 下 15 个 XML（清单见 File Structure）
- Modify: `bory-outsource/src/main/java/com/bory/outsource/mapper/` 下 15 个同名接口

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `InvOutsideStockMapper.selectByKeyForUpdate` | @Select | `InvOutsideStock` |
| `InvOutsideStockMapper.selectFifoForUpdate` | @Select | `InvOutsideStock` |
| `InvOutsideStockMapper.selectByLotForUpdate` | @Select | `InvOutsideStock` |
| `InvOutsideTransactionMapper.selectByIdempotentKey` | @Select | `InvOutsideTransaction` |
| `InvOutsideTransactionMapper.insertIgnore` | @Insert | 无（`INSERT IGNORE` 原样保留） |
| `OsAlertLogMapper.selectByAlertKey` | @Select | `OsAlertLog` |
| `OsAlertLogMapper.selectByAlertKeyForUpdate` | @Select | `OsAlertLog` |
| `OsAlertLogMapper.selectByIdForUpdate` | @Select | `OsAlertLog` |
| `OsAlertLogMapper.selectActiveByType` | @Select | `OsAlertLog` |
| `OsCostRecordMapper.sumUnreconciled` | @Select | `java.math.BigDecimal` |
| `OsCostRecordMapper.selectUnreconciled` | @Select | `OsCostRecord` |
| `OsCostRecordMapper.selectByReconcileNoForUpdate` | @Select | `OsCostRecord` |
| `OsMaterialIssueMapper.selectByIdForUpdate` | @Select | `OsMaterialIssue` |
| `OsMaterialReturnMapper.selectByIdForUpdate` | @Select | `OsMaterialReturn` |
| `OsOrderChangeMapper.selectByIdForUpdate` | @Select | `OsOrderChange` |
| `OsOrderDetailMapper.deletePhysicallyByOrderId` | @Delete | 无 |
| `OsOrderMapper.selectByIdForUpdate` | @Select | `OsOrder` |
| `OsOrderMaterialMapper.deletePhysicallyByOrderId` | @Delete | 无 |
| `OsOrderMoldMapper.selectByIdForUpdate` | @Select | `OsOrderMold` |
| `OsOrderMoldMapper.deletePhysicallyByOrderId` | @Delete | 无 |
| `OsOrderOperationMapper.deletePhysicallyByOrderId` | @Delete | 无 |
| `OsQcRecordMapper.selectByIdForUpdate` | @Select | `OsQcRecord` |
| `OsQcRecordMapper.selectByReceiptDetailId` | @Select | `OsQcRecord` |
| `OsReceiptMapper.selectByIdForUpdate` | @Select | `OsReceipt` |
| `OsReconcileStatementMapper.selectByIdForUpdate` | @Select | `OsReconcileStatement` |
| `OsReconcileStatementMapper.selectBySupplierPeriod` | @Select | `OsReconcileStatement` |
| `OsReconcileStatementMapper.selectBySupplierPeriodForUpdate` | @Select | `OsReconcileStatement` |

**注意:** `InvOutsideTransactionMapper.insertIgnore` 为 23 列大字段插入（`INSERT IGNORE ... VALUES (..., now())`，单实体参数 `txn`，`#{}` 引用实体属性），逐字搬运并用 `<insert>`；5 条 `deletePhysicallyByOrderId` 为物理删除，注释标注。

- [ ] **Step 1: 创建 15 个 XML**（SQL 从备份文件逐字提取）
- [ ] **Step 2: 修改 15 个接口，删除 27 处注解及 import**
- [ ] **Step 3: 静态校验**

```bash
xmllint --noout bory-outsource/src/main/resources/mapper/outsource/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-outsource/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-outsource
```

- [ ] **Step 4: 编译** `mvn -q -pl bory-outsource -am compile`
- [ ] **Step 5: 启动冒烟**（命令同 Task 1 Step 5）
- [ ] **Step 6: 提交**

```bash
git add bory-outsource/src/main/resources/mapper/outsource bory-outsource/src/main/java/com/bory/outsource/mapper
git commit -m "refactor(outsource): 委外 Mapper 注解 SQL 迁移至 XML"
```

### Task 8: bory-production（12 文件 / 38 方法，含 4 处动态 SQL）

**Files:**
- Create: `bory-production/src/main/resources/mapper/production/` 下 12 个 XML（清单见 File Structure）
- Modify: `bory-production/src/main/java/com/bory/production/mapper/` 下 12 个同名接口

**方法清单:**

| 方法 | 注解 | resultType |
|---|---|---|
| `MrpCompareMapper.compareByRun` | @Select | `com.bory.production.domain.vo.MrpCompareRowVO` |
| `MrpPlanMapper.selectByIdForUpdate` | @Select | `MrpPlan` |
| `MrpProductionSuggestionMapper.selectByIdsForUpdate` | @Select | `MrpProductionSuggestion` |
| `MrpProductionSuggestionMapper.selectByIdForUpdate` | @Select | `MrpProductionSuggestion` |
| `MrpProductionSuggestionMapper.selectByPlanRun` | @Select | `MrpProductionSuggestion` |
| `MrpProductionSuggestionMapper.selectChildrenByParentIds` | @Select | `MrpProductionSuggestion` |
| `MrpPurchaseSuggestionMapper.selectByIdForUpdate` | @Select | `MrpPurchaseSuggestion` |
| `MrpPurchaseSuggestionMapper.selectClaimedQtyByMaterial` | @Select | `com.bory.production.domain.vo.MaterialQtySumVO` |
| `MrpRunLockMapper.selectHolderForUpdate` | @Select | `long` |
| `MrpRunLockMapper.hold` | @Update | 无 |
| `MrpRunLockMapper.release` | @Update | 无 |
| `MrpSourceMapper.selectDefaultBomItemsByParents` | @Select | `com.bory.production.domain.vo.MrpBomItemRowVO` |
| `MrpSourceMapper.selectPoInTransit` | @Select | `com.bory.production.domain.vo.MrpSupplySumVO` |
| `MrpSourceMapper.selectClaimedSuggestions` | @Select | `com.bory.production.domain.vo.MrpSupplySumVO` |
| `MrpSourceMapper.selectOpenProductionSuggestions` | @Select | `com.bory.production.domain.vo.MrpSupplySumVO` |
| `MrpSourceMapper.selectMrpWorkOrderSupply` | @Select | `com.bory.production.domain.vo.MrpSupplySumVO` |
| `ProdInspTaskMapper.selectByIdForUpdate` | @Select | `ProdInspTask` |
| `ProductionOrderMapper.selectByIdForUpdate` | @Select | `ProductionOrder` |
| `ProductionOrderMapper.selectByMrpSuggestionId` | @Select | `ProductionOrder` |
| `ProductionOrderMapper.selectChildrenByParentIds` | @Select | `ProductionOrder` |
| `ProductionOrderMapper.countActiveChildOrders` | @Select | `int` |
| `ProductionOrderMapper.selectAncestorChain` | @Select | `ProductionOrder` |
| `ProductionOrderMapper.selectSubtree` | @Select | `ProductionOrder` |
| `ProductionOrderMapper.selectByMrpBatchNo` | @Select | `ProductionOrder` |
| `ProductionOrderMapper.selectWorkshopLoadSummary` | @Select | `com.bory.production.domain.vo.WorkshopLoadVO` |
| `ProductionOrderMaterialMapper.deleteByMoIdPhysical` | @Delete | 无 |
| `ProductionOrderMaterialMapper.selectOpenRequirements` | @Select | `com.bory.production.domain.vo.MrpRequirementVO` |
| `ProductionOrderMaterialMapper.selectOpenRequirementLines` | @Select | `com.bory.production.domain.vo.MrpRequirementVO` |
| `ProductionOrderMaterialMapper.selectActiveLockedQty` | @Select | `com.bory.production.domain.vo.MaterialQtySumVO` |
| `ProductionOrderMaterialMapper.countOpenOrders` | @Select | `int` |
| `ProductionOrderMrpRelMapper.selectByOrderId` | @Select | `ProductionOrderMrpRel` |
| `ProductionOrderMrpRelMapper.selectByBatchNo` | @Select | `ProductionOrderMrpRel` |
| `ProductionOrderMrpRelMapper.countBySuggestionId` | @Select | `int` |
| `ProductionOrderMrpRelMapper.selectBySuggestionId` | @Select | `ProductionOrderMrpRel` |
| `ProductionOrderStateLogMapper.countByIdempotencyKey` | @Select | `int` |
| `ProductionOrderStateLogMapper.selectRecentByOrderId` | @Select | `ProductionOrderStateLog` |
| `ProductionWorkReportMapper.sumQualifiedQty` | @Select | `java.math.BigDecimal` |
| `ProductionWorkReportMapper.sumScrapQty` | @Select | `java.math.BigDecimal` |

**注意:** 本模块共 10 处 `<script>` 包裹的 SQL，按范式 B 转换：
- `MrpSourceMapper` 5 处（`selectDefaultBomItemsByParents`、`selectPoInTransit`、`selectClaimedSuggestions`、`selectOpenProductionSuggestions`、`selectMrpWorkOrderSupply`，均含 `<foreach>`）
- `ProductionOrderMapper` 2 处（`selectChildrenByParentIds` 含 `<foreach>`；`selectWorkshopLoadSummary` 含 3 个 `<if>`，`&gt;=`/`&lt;=` 转义写法保持）
- `MrpProductionSuggestionMapper` 2 处（`selectByIdsForUpdate`、`selectChildrenByParentIds`，均含 `<foreach>`）
- `MrpCompareMapper` 1 处（`compareByRun` 仅 script 包裹、无动态标签，去掉 script 后按普通 `<select>` 书写，SQL 含三段 `union all`，逐字搬运）
转换后逐个确认 `<foreach>` 的 `collection` 名与 `@Param` 一致。

- [ ] **Step 1: 创建 12 个 XML**（SQL 从备份文件逐字提取）
- [ ] **Step 2: 修改 12 个接口，删除 38 处注解及 import**
- [ ] **Step 3: 静态校验**

```bash
xmllint --noout bory-production/src/main/resources/mapper/production/*.xml && echo "XML OK"
grep -rE "@(Select|Insert|Update|Delete)\(" bory-production/src && echo "残留注解!" || echo "注解已清零"
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-production
```

- [ ] **Step 4: 编译** `mvn -q -pl bory-production -am compile`
- [ ] **Step 5: 启动冒烟**（命令同 Task 1 Step 5）
- [ ] **Step 6: 提交**

```bash
git add bory-production/src/main/resources/mapper/production bory-production/src/main/java/com/bory/production/mapper
git commit -m "refactor(production): 生产与 MRP Mapper 注解 SQL 迁移至 XML"
```

### Task 9: 全局终验

**Files:**
- Modify: 无（只读验证）

- [ ] **Step 1: 全局注解清零检查**

```bash
cd /Users/bennie.zou/Desktop/benerp/bory
grep -rE "@(Select|Insert|Update|Delete)\(" --include="*.java" bory-*/src | grep -v bory-system | grep -v bory-quartz | grep -v bory-dataproc || echo "8 个模块注解 SQL 已全部清零"
```

Expected: 输出「已全部清零」（bory-system/quartz/dataproc 本就没有注解 SQL，排除仅防误报）。

- [ ] **Step 2: 8 模块联合校验**

```bash
python3 /tmp/mapper_migration/verify_mapper_binding.py bory-qc bory-md bory-purchase bory-customer bory-inventory bory-asset bory-outsource bory-production
echo "exit=$?"
```

Expected: 全部 `[ OK ]` / `[SKIP]`，`exit=0`。

- [ ] **Step 3: 全量编译 + 最终启动冒烟**

```bash
mvn -q -DskipTests compile
```

然后执行 Task 1 Step 5 的启动冒烟命令，Expected: `BOOT OK`。

- [ ] **Step 4: 确认提交历史**

```bash
git log --oneline -10
```

Expected: 8 条 `refactor(...)` 提交，每条对应一个模块。

## Self-Review

**Spec coverage 对照：**

| 设计文档章节 | 覆盖任务 |
|---|---|
| §3 范围（8 模块 / 不迁移 BaseMapper / 保留 @Param） | Global Constraints + Task 1–8 |
| §4 目录命名（mapper/<简称>/XxxMapper.xml、namespace、id） | File Structure + 各任务 Step 1–2 |
| §5.1–5.3 标签映射 / 文本搬运 / 动态 SQL | 公共转换范式 A/B/C |
| §5.4 resultType 规则（实体别名 / VO 全限定名 / Map / 标量） | 各任务方法清单表格 + Global Constraints |
| §5.6 注释 | XML 骨架 + 各任务「注意」项 |
| §6 8 批划分 | Task 1–8（顺序与模块完全一致） |
| §7 每批流程（提取→生成→删注解→校验→编译→冒烟→提交） | 各任务 Step 1–6 |
| §8 验证策略（清零 / xmllint / 绑定比对 / SQL 对照） | Task 0 脚本 + 各任务 Step 3 + Task 9 |
| §9 风险（id 漂移 / 别名 / 空白 / 并行构建） | Task 0 Step 3 + Global Constraints + verify 脚本 |
| §10 回滚 | 各任务独立 commit（Step 6） |

**Placeholder scan:** 无 TBD/TODO；每个任务给出确切文件路径、方法清单、resultType、完整命令。SQL 原文以 `/tmp/mapper_migration/baseline/` 备份与接口文件为唯一来源，计划中明确「逐字提取、禁止重写」，不存在需要执行者自由发挥的步骤。

**Type consistency:** 方法清单表格中的方法名、resultType 与 §5.4 规则一致；8 个 VO（`ContractLineOption`、`AssetRepairPartVO`、`MrpCompareRowVO`、`MaterialQtySumVO`、`MrpBomItemRowVO`、`MrpSupplySumVO`、`WorkshopLoadVO`、`MrpRequirementVO`）均已在真实代码中确认为 `domain.vo` 包，统一使用全限定名。
