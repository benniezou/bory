# 固定资产分类字典 V1.0

资产管理模块的独立基础档案。只回答「这项固定资产属于哪一类」，不承担部门归属、存放地点、保管人、
点检维修、模具寿命等业务；也不复用物料分类、设备类型或系统通用字典。

## 已确认的三项设计边界

| 设计项 | 最终选择 |
| --- | --- |
| 管理范围 | 只管理固定资产 |
| 分类层级 | 数据库支持无限层级，业务建议最多五级（`AssetCategoryConstants.MAX_LEVEL = 5`） |
| 折旧关系 | 分类提供默认折旧规则，资产档案允许修改并保存自己的实际参数 |

其他既定约束：

- 单公司结构，不增加 `company_id` / `site_id` 维度；
- 主键雪花 ID，Java 侧 `IdType.ASSIGN_ID`，JSON 传输统一序列化为字符串；
- 后端不使用 Lombok；
- 资产只能选择**启用中的末级分类**；已被资产引用的分类不能删除、分类编码不能修改；
- 分类默认折旧值只在新建资产时复制一次，修改分类默认值不回写已建档资产。

## 交付物索引

| 交付物 | 位置 |
| --- | --- |
| 数据库 DDL（两张分类表 + `asset_info` 增量列） | `sql/asset_category/01_asset_category_ddl.sql` |
| 菜单、按钮权限与折旧起算规则字典 | `sql/asset_category/02_menu_permission.sql` |
| 迁移检查 SQL（无效分类 / 非末级 / 参数缺失 / 路径为空） | `sql/asset_category/03_migrate_check.sql` |
| 字段字典 | `docs/asset-category/01-字段字典.md` |
| 初始化分类数据 | `docs/asset-category/02-初始化分类数据.md` |
| 前后端开发设计 | `docs/asset-category/03-前后端开发设计.md` |
| 历史数据迁移方案 | `docs/asset-category/04-迁移方案.md` |

## 代码位置

```
bory-asset/src/main/java/com/bory/asset/
├── domain/
│   ├── AssetCategory.java                    分类主表实体（@TableLogic del_flag）
│   ├── AssetCategoryDepreciation.java        分类默认折旧规则实体
│   └── AssetCategoryConstants.java           层级上限 / 状态 / 折旧方法白名单 / 编码格式
├── domain/dto/
│   ├── AssetCategoryQuery.java               树查询条件
│   ├── AssetCategorySaveDTO.java             新增/修改入参
│   ├── AssetCategoryMoveDTO.java             移动入参
│   ├── AssetCategoryStatusDTO.java           启停入参
│   └── AssetCategoryDepreciationSaveDTO.java 默认折旧保存入参
├── domain/vo/
│   ├── AssetCategoryTreeVO.java              树节点（含 disabled、children）
│   ├── AssetCategoryDetailVO.java            详情（分类 + 引用数 + 默认折旧）
│   ├── AssetCategoryUsageVO.java             使用情况
│   ├── AssetCategoryUsageAssetVO.java        引用资产摘要
│   └── AssetCategoryDepreciationVO.java      默认折旧视图（含 configured）
├── mapper/                                   AssetCategoryMapper / AssetCategoryDepreciationMapper
├── service/                                  IAssetCategoryService / IAssetCategoryDepreciationService
└── service/impl/
    ├── AssetCategoryServiceImpl.java
    ├── AssetCategoryDepreciationServiceImpl.java
    └── support/AssetCategorySeedData.java    66 条初始模板

bory-admin/src/main/java/com/bory/web/controller/asset/AssetCategoryController.java
bory-admin/src/test/java/com/bory/asset/AssetCategoryIT.java          分类核心规则集成测试（7 例）
bory-admin/src/test/java/com/bory/asset/AssetCategorySeedIT.java     正式初始化执行入口

bory-ui/src/
├── api/asset/category.ts                     13 个接口封装
├── types/api/asset/category.ts               分类相关类型
└── views/asset/category/index.vue            左树右详情管理页
```

## 快速开始

1. 执行 `sql/asset_category/01_asset_category_ddl.sql`（幂等，列/索引判存在后添加）；
2. 执行 `sql/asset_category/02_menu_permission.sql`（幂等，含折旧起算规则字典）；
3. 初始化 66 条分类模板（任选其一）：
   - 超级管理员调用 `POST /asset/category/seed`；
   - 或执行 `AssetCategorySeedIT`；
4. 刷新菜单缓存（重新登录），在「资产管理 → 基础设置 → 资产分类」维护分类；
5. 为末级分类配置默认折旧规则，或在资产建档时人工填写折旧参数；
6. 迁移历史资产前先执行 `03_migrate_check.sql` 中的检查项。

## 验收状态

| 验收项 | 状态 |
| --- | --- |
| 两张分类表 DDL | ✅ 已执行（aerps） |
| `asset_info` 5 个增量列 + 索引 | ✅ 已执行 |
| 菜单 3659 基础设置 / 3660 资产分类 / 按钮 3661-3665 | ✅ 已落库 |
| 折旧起算规则字典 `erp_asset_depreciation_start_rule` | ✅ 已落库 |
| 66 条分类模板（9 一级 / 17 二级 / 40 三级，41 末级） | ✅ 已落库 |
| 分类树 / 维护 / 移动 / 启停 / 删除守卫 | ✅ 集成测试 7/7 通过 |
| 分类默认折旧与资产实际参数隔离 | ✅ 集成测试覆盖（改默认值不回写历史资产） |
| 资产建档必选末级分类 + 快照落库 | ✅ 集成测试覆盖 |
| 分类管理页 / 资产建档与台账接入 | ✅ 前端构建通过 |
| 历史资产分类映射 | ⏳ 按 `04-迁移方案.md` 执行 |

## 与既有概念的关系

| 既有概念 | 关系 |
| --- | --- |
| `asset_info.asset_category`（资产大类 EQUIPMENT/COMPUTER/SERVER/CAMERA/GENERAL） | 决定加载哪张扩展表，**不是**分类字典；两者并存，互不替代 |
| 模具模块（tooling） | 模具可归类到 `FA_TOOLING_*`，但资产档案只记录财务价值与折旧属性；寿命、使用、维修仍在模具模块 |
| 地点档案（site） | 存放地点由 `site_id` + `site_name` 快照承担，分类字典不存地点 |
| 资产变更单（asset_change） | 已建档资产的分类调整走变更流程，不通过主档编辑直接改 `category_id` |
