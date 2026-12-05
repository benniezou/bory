# 统一业务编码引擎（Business Number Engine）V1.0

高级版建设方案落地产物。编码规则从 Java 代码中彻底剥离，由管理员在「系统管理 → 编码规则管理」中配置：
固定片段、日期、公司/工厂/部门、业务分类、自定义字段、流水号自由组合；支持条件匹配、规则版本、编码预览、
按规则独立重置、流水范围隔离，并发安全由 MySQL 行锁保证。

## 交付物索引

| 交付物 | 位置 |
| --- | --- |
| 数据库 DDL（四张核心表） | `sql/number_engine/01_number_engine_ddl.sql` |
| 菜单与权限初始化 | `sql/number_engine/02_menu_permission.sql` |
| 旧编码中心迁移脚本（规则 + 片段 + 流水） | `sql/number_engine/03_migrate_sys_code_rule.sql` |
| 数据库字段字典 | `docs/number-engine/01-字段字典.md` |
| Java 后端实现方案 | `docs/number-engine/02-后端实现方案.md` |
| 迁移方案（盘点 / 初始化 / 灰度 / 回滚） | `docs/number-engine/03-迁移方案.md` |
| 业务模块接入指南（采购订单完整示例） | `docs/number-engine/05-接入指南.md` |
| 前端配置页面方案与代码 | `docs/number-engine/04-前端配置页面方案.md` + `docs/number-engine/frontend/` |
| 并发与事务集成测试 | `bory-admin/src/test/java/com/bory/system/number/BusinessNumberEngineIT.java` |

## 代码位置

```
bory-system/src/main/java/com/bory/system/number/
├── controller/      （在 bory-admin：com.bory.web.controller.system.*）
├── domain/          SysNumberRule / SysNumberRuleSegment / SysNumberSequence / SysNumberLog
├── dto/             NumberRuleDesign / NumberPreviewRequest / NumberConditionConfig / NumberScopeFields / ...
├── enums/           NumberSegmentType / NumberResetType / NumberSequenceScope / NumberRuleStatus / NumberOverflowPolicy
├── mapper/          四个 Mapper（XML 在 resources/mapper/system/SysNumber*.xml）
├── engine/          NumberRuleResolver / NumberConditionEvaluator / NumberSequenceAllocator
│   └── processor/   11 个片段处理器（策略模式）
└── service/         BusinessNumberService（发号）/ ISysNumberRuleService（规则管理）/ ISysNumberLogService（日志）
```

## 快速开始

1. 执行 `sql/number_engine/01_number_engine_ddl.sql` 建表；
2. 执行 `02_menu_permission.sql` 建菜单（幂等，可重复执行）；
3. 如存在旧编码中心数据，执行 `03_migrate_sys_code_rule.sql`（幂等，事务内试跑验证后再正式执行）；
4. 重启应用，用 admin 登录后在「系统管理 → 编码规则管理」查看迁移出的 52 条规则；
5. 业务模块接入（示例见 `02-后端实现方案.md` §接入示例）：

```java
Map<String, Object> context = new HashMap<>();
context.put("purchaseType", "RAW");
context.put("companyCode", "A01");
String orderCode = businessNumberService.generate("PURCHASE_ORDER", context);
```

## 验收状态

| 验收项 | 状态 |
| --- | --- |
| 四张核心表 DDL | ✅ 已执行（aerps） |
| 规则版本管理（草稿/启用/停用，发布后不可变） | ✅ |
| 片段自定义组合（10 类片段 + 分隔符） | ✅ |
| 日期格式动态配置（含粒度 vs 重置周期校验） | ✅ |
| 公司/工厂/部门/分类/自定义字段 | ✅ |
| 条件匹配（EQ/NE/IN/NOT_IN/IS_NULL/NOT_NULL，优先级+冲突拒发） | ✅ |
| 按规则独立重置（NEVER/DAILY/MONTHLY/YEARLY） | ✅ |
| 多线程并发不重复（48 线程集成测试） | ✅ |
| 预览不消耗正式流水号、不写日志 | ✅ |
| 规则发布后历史版本不可变 | ✅ |
| 编码生成与业务保存同事务回滚 | ✅ |
| 旧编码迁移（52 规则 / 257 片段 / 49 流水行） | ✅ 已执行 |
| 旧编码生成方法清理 | ⏳ 按迁移方案第五阶段执行 |
| 业务主表保留编码唯一约束 | ⏳ 随各模块接入逐一核对 |

## 与旧编码中心（sys_code_rule）的关系

新引擎独立于旧引擎运行，两套数据并存：
- 旧引擎 `IBusinessCodeService.generate(ruleCode)` 保持可用（迁移期间业务模块继续用它）；
- 新引擎 `BusinessNumberService.generate(businessType, context)` 按条件自动选规则；
- 迁移期间两者互不干扰，业务模块逐个切换，全部切换完成后删除旧引擎调用。

迁移详情见 `03-迁移方案.md`。
