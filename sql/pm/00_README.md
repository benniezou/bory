# sql/pm — 项目管理 V1.0（bory-plm / bory-pmc）建库脚本

- Q120 / BORY-12-0336：补齐此前只存在于现网库与版本控制外转储
  `deploy/backups/aerps-business-20261211.sql` 的 PM V1.0 数据库资产。
- 执行库：`aerps`（主库 `mysql` 容器，127.0.0.1:3306），账号 `bory_migration`。
- 纪律与 `sql/equipment_v11` 一致：每个脚本头部声明执行库 / 来源 / 备份 / 幂等 / 回滚 / 登记。

## 执行顺序

| 序号 | 脚本 | 内容 | 对象数 |
|---|---|---|---|
| 01 | `01_pm_v1_ddl.sql` | `pm_` 表 DDL（`CREATE TABLE IF NOT EXISTS`） | 32 张表 |
| 02 | `02_pm_v1_dict_seed.sql` | `erp_pm_*` / `erp_pmc_*` 字典种子（`insert ... where not exists`） | 70 类 / 290 值 |

两步均为幂等，可重复执行；执行前须全库备份到 `deploy/backups/`，执行后逐个用
`deploy/scripts/register-migration.sh <脚本> "<备注>"` 登记 `sys_schema_migration` 账本。

## 字典计数口径

审计口径为 `sys_dict_type.dict_type LIKE 'erp_pm%'`（同时命中两个前缀族）：

- `erp_pm_*`：50 类 / 217 值 —— `bory-plm`（`com.bory.pm`），值域须与
  `bory-plm/src/main/java/com/bory/pm/constant/PmConstants.java` 的常量集合一致。
- `erp_pmc_*`：20 类 / 73 值 —— `bory-pmc`（`com.bory.pmc`）。

合计 70 类 / 290 值。字典缺失时后端 `requireDictValue(...)` 直接抛
`ServiceException`，故 02 脚本是新环境交付 PM 模块的硬前置。

## 校验

```bash
# 表数（期望 32）
mysql -e "SELECT COUNT(*) FROM information_schema.tables
          WHERE table_schema='aerps' AND table_name LIKE 'pm\\_%';"
# 字典数（期望 70 / 290）
mysql aerps -e "SELECT COUNT(*) FROM sys_dict_type WHERE dict_type LIKE 'erp\\_pm%';
                SELECT COUNT(*) FROM sys_dict_data WHERE dict_type LIKE 'erp\\_pm%';"
```
