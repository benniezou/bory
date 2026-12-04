# Mapper 注解 SQL 迁移至 XML —— 设计文档

- 日期：2026-12-05
- 状态：已确认（resultType 方案）
- 范围：8 个业务模块、59 个 Mapper 接口、119 个注解方法

## 1. 背景与现状

项目 ORM 为 MyBatis-Plus，SQL 存在两种写法：注解（`@Select`/`@Insert`/`@Update`/`@Delete`）与 XML mapper。
`bory-system`、`bory-dataproc`、`bory-quartz` 已全部 XML 化（29 个 XML）；其余 8 个业务模块仍有注解 SQL：

| 模块 | Mapper 文件数 | 注解方法数 | 备注 |
|---|---|---|---|
| bory-asset | 11 | 23 | 含 mold 子包 3 个物理 DELETE |
| bory-outsource | 15 | 27 | 含 1 个 `INSERT IGNORE` |
| bory-production | 12 | 38 | 含 10 处 `<script>` 动态 SQL |
| bory-inventory | 10 | 14 | 多为 Java text block SQL |
| bory-customer | 4 | 8 | 含 1 处 `<script>` 与合同行锁 |
| bory-md | 3 | 4 | 含树路径批量 UPDATE |
| bory-qc | 2 | 2 | 纯单表 |
| bory-purchase | 2 | 3 | 简单 |
| **合计** | **59** | **119** | `@Select` 98 / `@Delete` 14 / `@Update` 6 / `@Insert` 1 |

关键配置现状（无需改动）：

- `mybatis-plus.mapper-locations: classpath*:mapper/**/*Mapper.xml`（application.yml，已就绪）
- `type-aliases-package: com.bory.**.domain`（实体别名可解析）
- `map-underscore-to-camel-case: true`（驼峰映射全局开启）
- 各业务模块 `pom.xml` 无自定义 `<resources>`，Maven 默认打包 `src/main/resources` 下全部文件

## 2. 目标

1. 8 个模块内注解 SQL 全部清零，每个含注解 SQL 的 Mapper 对应一个同名 XML。
2. 行为零变化：SQL 语义、参数绑定、返回类型、锁行为与原注解完全一致。
3. 分批提交，每批可独立编译、启动、回滚。

## 3. 范围与边界

**做：**

- 将 119 个注解方法 SQL 迁入 XML。
- 删除接口上的 `@Select`/`@Insert`/`@Update`/`@Delete` 及不再使用的 import。

**不做：**

- 不改 `bory-system`/`bory-dataproc`/`bory-quartz`（已达标）。
- 不迁移 MyBatis-Plus `BaseMapper` 内置 CRUD。
- 不删除 `@Param`、`@Mapper` 注解（`@Param` 是 XML `#{}` 引用的依据，必须保留）。
- 不做任何 SQL 优化、不改变 `SELECT *`、`FOR UPDATE`、物理 DELETE、逻辑删除等语义。
- 不改 `mapper-locations` 配置与各模块 `pom.xml`。

## 4. 目录与命名规范

- 路径：`src/main/resources/mapper/<模块简称>/XxxMapper.xml`
- 模块简称：`asset`（含 mold 子包）、`outsource`、`production`、`inventory`、`customer`（含 `com.bory.sales.mapper` 包）、`md`、`qc`、`purchase`
- `namespace` = Mapper 接口全限定名（如 `com.bory.mold.mapper.MoldMapper`）
- statement `id` = 接口方法名，一一对应
- XML 头部沿用现有格式：

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper
PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
"http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="...">
```

## 5. SQL 转换规范

### 5.1 标签映射

| 注解 | XML 标签 |
|---|---|
| `@Select` | `<select>` |
| `@Insert` | `<insert>` |
| `@Update` | `<update>` |
| `@Delete` | `<delete>` |

### 5.2 文本搬运

- 单行或 `+` 拼接字符串、Java text block（`"""`）→ XML 多行文本，缩进统一，SQL 文本内容逐字保留。
- 不改变关键字大小写、空格外的任何字符；字符串字面量内部不得受缩进影响。
- `INSERT IGNORE`、`COALESCE`、`FOR UPDATE`、`now()` 等原样保留。

### 5.3 动态 SQL

- `<script>...</script>` 包裹 → 去掉 script 标签，直接使用 `<if>` / `<foreach>` 等标签。
- 属性引号统一 XML 规范（`<foreach collection="ids" item="id" open="(" separator="," close=")">`）。
- 原注解中的 `#{}` 占位符名称一律不变。

### 5.4 resultType 规则（已确认方案）

**统一用 `resultType`，不新建 resultMap。** 原注解无 `@Results`，运行时依赖全局驼峰映射；XML `resultType` 走同一映射规则，行为一致。项目已有先例（`SysNoticeReadMapper.xml` 使用 `resultType="SysNotice"`）。

| 返回类型 | resultType 写法 |
|---|---|
| 实体，位于 `com.bory.**.domain` 包 | 简单类名别名（如 `AssetInfo`、`Mold`） |
| `List<X>` / `Collection<X>` | 元素类型 `X`（同上规则） |
| `Map` / `List<Map>` | `java.util.Map` |
| `int` / `Integer` | `int` |
| `long` / `Long` | `long` |
| `BigDecimal` | `java.math.BigDecimal` |
| `String` | `java.lang.String` |

返回类型不在 `**.domain` 包时使用全限定名，不臆造别名。

### 5.5 SQL 中列别名与实体属性的关系

如 `SELECT *, create_time AS gmt_create ...` 返回实体，`resultType` + 驼峰映射与注解行为完全一致，不做额外处理。

### 5.6 注释

- 接口方法上的 javadoc 原样保留在接口中。
- XML 内每个 statement 上方补一行中文注释说明用途，对齐现有 XML 风格。

## 6. 分批划分（8 批 = 8 次提交，先易后难）

| 批次 | 模块 | 文件 | 方法 | XML 目录 |
|---|---|---|---|---|
| 1 | bory-qc | 2 | 2 | mapper/qc |
| 2 | bory-md | 3 | 4 | mapper/md |
| 3 | bory-purchase | 2 | 3 | mapper/purchase |
| 4 | bory-customer | 4 | 8 | mapper/customer |
| 5 | bory-inventory | 10 | 14 | mapper/inventory |
| 6 | bory-asset | 11 | 23 | mapper/asset |
| 7 | bory-outsource | 15 | 27 | mapper/outsource |
| 8 | bory-production | 12 | 38 | mapper/production |

## 7. 每批执行流程

1. 读取该模块全部 Mapper 接口，提取：注解 SQL、方法名、返回类型、`@Param` 名单。
2. 生成 `XxxMapper.xml`，按第 4、5 节规范。
3. 删除接口中的 SQL 注解，清理无用 import（保留 `@Param`；`@Mapper` 保持现状）。
4. 静态校验（见第 8 节），全部通过才进入下一步。
5. `mvn -pl <module> -am compile` 编译通过（串行执行，禁止并行构建）。
6. 启动冒烟：`mvn -pl bory-admin spring-boot:run`，观察到启动成功日志后停止。
7. 提交：`refactor(<scope>): <中文简述>`，scope 为模块名小写（如 `refactor(asset): 模具与资产 Mapper 注解 SQL 迁移至 XML`）。

## 8. 验证策略

每批静态校验四项：

1. **注解清零**：`grep -rE "@(Select|Insert|Update|Delete)\(" <module>/src` 无结果。
2. **XML 语法**：`xmllint --noout` 全部通过。
3. **绑定一致性**（关键兜底，防运行时 `Invalid bound statement`）：
   - XML `namespace` 对应接口存在，且为全限定名。
   - XML statement id 集合 == 接口自身声明的 public 方法名集合（不含 `BaseMapper` 继承方法）。
4. **SQL 文本对照**：迁移前先记录接口注解 SQL，迁移后与 XML 文本逐条核对（忽略缩进与拼接符）。

最终验收：

- 8 个模块注解 SQL 全局清零。
- 8 批编译、启动冒烟全部通过。
- 8 个 commit 独立可回滚。

## 9. 风险与对策

| 风险 | 影响 | 对策 |
|---|---|---|
| statement id 与接口方法名不一致 | 启动不报错，运行时 `Invalid bound statement` | 第 8 节第 3 项静态比对，逐方法核对 |
| 返回类型不在 `**.domain` 包 | resultType 别名解析失败，启动报错 | 逐条核对返回类型所在包，非 domain 包用全限定名 |
| text block 转 XML 空白差异 | 极低（SQL 空白不敏感） | 逐条 diff 对照，字符串字面量单独检查 |
| 动态 SQL 属性引号错误 | XML 解析失败 | `xmllint` 校验 + 启动冒烟 |
| 同仓库并行 Maven 构建 | 集成测试/构建假死（历史教训） | 所有 mvn 命令串行执行，执行前检查残留 mvn/surefire 进程 |
| 逻辑删除与物理删除混淆 | 数据丢失或残留 | 原样搬运，不做语义改造；物理 DELETE 在 XML 注释中标注 |

## 10. 回滚方案

- 每批独立 commit；单批出问题直接 `git revert <commit>`，注解 SQL 随 commit 历史完整可恢复。
- 迁移期间不修改任何 SQL 语义，回滚无数据兼容性问题。
