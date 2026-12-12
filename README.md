# BORY 企业管理系统（后端）

BORY 是一套面向离散制造企业的 ERP 管理平台，前后端分离。本仓为后端多模块 Maven 工程：
系统管理、物料主数据、客商、采购、库存、生产与计划（MRP/PMC）、委外、质量（QMS）、
资产与设备（AMS/EAM）、模具、项目、财务、数据处理、打印中心等域集中在同一套权限与主数据体系下。

配套前端：独立仓库 `bory-ui`（Vue 3 + TypeScript + Element Plus，开发环境默认把 `/dev-api` 代理到本服务 8080 端口）。

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 运行时 | JDK 25（`maven.compiler.release=25`） |
| 框架 | Spring Boot 4.1.2（Web / Security / Validation） |
| ORM | MyBatis-Plus 3.5.18（mybatis-spring-boot 4.1.0） |
| 数据源 | Druid 1.2.28，主从双数据源；Redis（Token / 字典 / 缓存） |
| 安全 | Spring Security + JWT 0.13、Kaptcha 2.3.3（登录验证码）、XSS 过滤 |
| 任务 | Quartz（当前 RAMJobStore，单实例口径） |
| 文档 | springdoc 3.2.0（OpenAPI，可经前端 `/v3/api-docs` 代理访问） |
| 其他 | Fastjson2 2.0.66、POI 6.0（Excel）、Yauaa 8.3（UA 解析）、OSHI 7.7（服务器监控） |

## 模块一览（15 个）

| 模块 | 说明 |
| --- | --- |
| `bory-admin` | Web 入口。启动类、全部 Controller（约 170+，按域分包）、`application*.yml`、i18n 与日志配置 |
| `bory-framework` | 框架核心。Security/JWT、Redis、数据源、拦截器、AOP 切面、统一响应 |
| `bory-system` | 系统管理。用户/角色/菜单/部门/岗位/字典/参数/公告、登录与操作日志、编码规则（编号中心）与发号序列 |
| `bory-quartz` | 定时任务（`SysJob` / `SysJobLog`） |
| `bory-common` | 公共层。`BaseController`、注解、Excel、常量与工具类 |
| `bory-md` | 主数据。物料/BOM/图纸（`material`）、站点厂房（`site`）、币种与汇率（`exchange`） |
| `bory-ams` | 资产域。资产台账与折旧（`asset`）、设备点检保养维修（`eam`）、模具（`mold`） |
| `bory-erp` | 业务域（客户/销售/采购/供应商/库存）。原 `bory-customer`、`bory-purchase`、`bory-inventory` 并入，包名保持 `com.bory.customer` / `com.bory.sales` / `com.bory.purchase` / `com.bory.supplier` / `com.bory.inventory` |
| `bory-mes` | 生产（工单、生产检验、MRP 计划与建议；原 `bory-production`） |
| `bory-pmc` | 计划物控（MPS、排程、齐套、需求、变更、监控；委外代码并入，包 `com.bory.outsource` 不变） |
| `bory-qms` | 质量管理（检验项目/方案、NCR、CAPA、冻结、缺陷） |
| `bory-plm` | 项目管理（预算/成本/交付物/文件/结项；原 `bory-pm`） |
| `bory-fms` | 财务（汇总看板与财务服务） |
| `bory-dataproc` | 数据处理。SQL 视图/调度执行、授权与参数、泛微 token（`weaver`） |
| `bory-print` | 打印中心。PDF 渲染归档 + 本地打印代理（模板/打印机/任务） |

> 业务分层：`bory-admin` 只放 Controller 与装配；domain / mapper / service 在各自业务模块。
> 新增业务域时按此分层建模块或归入已有模块，不把服务代码写进 admin。
> 模块整合（2026-12）：客户/销售/采购/库存 → `bory-erp`，生产 → `bory-mes`，项目 → `bory-plm`，
> 委外 → `bory-pmc`（包名 `com.bory.outsource` 不变）。旧模块名不得再新建，避免重复开发。

## 快速开始

环境要求：JDK 25、Maven 3.9+、MySQL 8、Redis 6+（Redis 默认 `localhost:6379`）。

```bash
# 1. 准备环境文件（密钥/口令只放 .env，禁止提交入仓）
cp .env.example .env

# 2. 构建（验证用构建一律 clean，避免残留产物冒充新构建）
mvn -o clean package

# 3. 启动（默认 8080；本机开发常用 8082，与前端 vite.config.ts 的代理端口对应）
java -jar bory-admin/target/bory-admin.jar --server.port=8080
```

`.env` 的加载：`application.yml` 通过 `spring.config.import` 自动导入项目根 `./.env`
（IDE 以 `bory-admin` 为工作目录时命中 `../.env`），文件缺失不报错，但无默认值的变量
会因占位符解析失败而启动失败（fail-fast）。

### 环境变量（见 `.env.example`）

| 变量 | 用途 |
| --- | --- |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | 主库连接 |
| `DB_SLAVE_URL` / `DB_SLAVE_USERNAME` / `DB_SLAVE_PASSWORD` | 从库连接（Druid 主从） |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 连接（端口默认 6379） |
| `DRUID_USERNAME` / `DRUID_PASSWORD` | Druid 监控台登录账号 |
| `TOKEN_SECRET` | JWT 签名密钥（启动校验强度：≥32 位随机串，拒绝弱值；生成 `openssl rand -base64 48`，换值即全员重登录） |
| `BORY_SUPPLIER_BANK_KEY` | 供应商银行账号加密密钥（AES-256-GCM，Base64 编码 32 字节；换 key 会导致历史密文不可解） |
| `BORY_PROFILE` | 上传文件根目录（可选，有默认值） |
| `BORY_PRINT_STORAGE_PATH` / `BORY_PRINT_FONT_PATH` / `BORY_PRINT_FONT_FAMILY` / `BORY_PRINT_LOGO_PATH` / `BORY_PRINT_AGENT_TOKEN` | 打印中心配置（可选，有默认值） |

### 数据库初始化

- `sql/migration/`：按日期命名的增量脚本（`YYYYMMDD_<主题>.sql`），按序执行；发布前把已执行脚本登记到变更台账。
- `sql/print/`：打印中心 DDL 与菜单初始化脚本。
- 主数据/字典类脚本可重复执行前先核对当前库状态，种子脚本不得写审批或审计状态。

## 配置要点

- 激活 profile 固定为 `druid`；`application-druid.yml` 管主从数据源与连接池。
- MRP 灰度开关：`bory.mrp.write-enabled`，默认 `false`（只读观察：查询/批次/对比/溯源开放，计划运算与建议写操作关闭）。
- 打印中心：PDF 按 `yyyyMMdd/<任务号>.pdf` 归档到 `BORY_PRINT_STORAGE_PATH`；本地打印代理走 `X-Print-Token` 请求头，令牌留空即关闭代理通道。
- 验证码类型：`bory.captchaType`（`math` 数字计算 / `char` 字符验证）。

## 目录结构

```text
bory/
├── bory-admin/        # 启动模块：BoryApplication + 全部 Controller + 配置文件
├── bory-framework/    # 安全、缓存、数据源、切面等框架件
├── bory-common/       # 常量、注解、工具、Excel
├── bory-system/       # 系统管理与编号中心
├── bory-md/ ...       # 各业务域模块（见上表）
├── sql/
│   ├── migration/     # 增量迁移脚本
│   └── print/         # 打印中心 DDL / 菜单
├── .env.example       # 环境变量模板（.env 已被 git 忽略）
└── pom.xml            # 聚合 POM（15 个模块）
```

## 开发约定

1. **表规范**：业务表必须有雪花 `id`、`code`、`name`、`del_flag` 与审计四列
   （`create_by` / `create_time` / `update_by` / `update_time`）。
2. **业务编码**：统一走编号中心 `IBusinessCodeService.generate(ruleCode)`（取号即占号、独立事务提交，
   保存失败不回退流水，允许空号）；实现类必须跨 bean 注入以让事务代理生效。
3. **权限**：后端 `@PreAuthorize`、前端 `v-hasPermi`、`sys_menu` 三处权限串保持一致；
   新端点上线时随批登记权限与菜单。
4. **密钥纪律**：口令与密钥只进 `.env` 或部署侧注入，不入库、不入仓、不打印。
5. **迁移脚本**：命名 `YYYYMMDD_<主题>.sql`，放 `sql/migration/`，执行前备份、执行后核对行数与指纹。
6. **构建复核**：冒烟/验证用 jar 必须来自 `mvn -o clean package`，运行前核对产物大小或 md5。

## 相关仓库

- 前端：`bory-ui`（本机工作区 `~/Desktop/benerp/bory-ui`），开发端口 80，`/dev-api` 代理到本服务。
- 接口文档：springdoc 开启后经前端代理访问 `/v3/api-docs`。

## 许可证

见 [LICENSE](./LICENSE)。
