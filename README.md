# 快速开始

<cite>
**本文档引用的文件**
- [pom.xml](file://pom.xml)
- [bory-admin/pom.xml](file://bory-admin/pom.xml)
- [BoryApplication.java](file://bory-admin/src/main/java/com/bory/BoryApplication.java)
- [BoryServletInitializer.java](file://bory-admin/src/main/java/com/bory/BoryServletInitializer.java)
- [application.yml](file://bory-admin/src/main/resources/application.yml)
- [application-druid.yml](file://bory-admin/src/main/resources/application-druid.yml)
- [application-prod.yml](file://bory-admin/src/main/resources/application-prod.yml)
- [CaptchaController.java](file://bory-admin/src/main/java/com/bory/web/controller/common/CaptchaController.java)
- [SysLoginController.java](file://bory-admin/src/main/java/com/bory/web/controller/system/SysLoginController.java)
- [JwtAuthenticationTokenFilter.java](file://bory-framework/src/main/java/com/bory/framework/security/filter/JwtAuthenticationTokenFilter.java)
- [RedisCache.java](file://bory-common/src/main/java/com/bory/common/core/redis/RedisCache.java)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能考量](#性能考量)
8. [故障排查指南](#故障排查指南)
9. [结语](#结语)

## 简介
本指南面向首次接触 BORY 后端工程的新人，目标是让你从「一台干净电脑」出发，到「本地可登录、可调通受保护接口、可打开文档页面」为止。全文按「环境准备 → 拉码编译 → 配置密钥 → 启动 → 登录调试 → 多环境切换 → 常见问题」的顺序展开，所有操作步骤均可照做复现。

BORY 是一个基于 Spring Boot 的企业管理系统（版本 `3.9.2`），采用 Maven 多模块聚合构建。运行期依赖 JDK 25、MySQL 8、Redis（Lettuce）以及 Git。默认服务监听 8080 端口，并提供 SpringDoc/OpenAPI 文档页用于接口联调。

**章节来源**
- [pom.xml:1-15](file://pom.xml#L1-L15)
- [BoryApplication.java:1-31](file://bory-admin/src/main/java/com/bory/BoryApplication.java#L1-L31)

## 项目结构
仓库根 pom 定义了统一版本与依赖治理，`bory-admin` 是 Web 入口模块（打包为 jar 并可部署到外部 Tomcat），其余业务模块（`bory-system`、`bory-framework`、`bory-common`、`bory-dataproc`、`bory-md`、`bory-ams`、`bory-erp`、`bory-qms`、`bory-mes`、`bory-plm`、`bory-pmc`、`bory-fms`、`bory-quartz`、`bory-print`）作为依赖被引入。资源层把配置文件拆成基础段 `application.yml`、数据源段 `application-druid.yml`、生产覆盖段 `application-prod.yml`，通过 Spring Profile 机制组合装配。

```mermaid
graph TB
    A["根 POM<br/>com.bory:bory:3.9.2"] --> B["bory-admin<br/>Web 入口"]
    A --> C["bory-framework<br/>安全/配置/拦截器"]
    A --> D["bory-common<br/>公共工具与 Redis 封装"]
    A --> E["bory-system<br/>用户/角色/菜单等系统功能"]
    A --> F["bory-dataproc<br/>调度/分片 SQL"]
    A --> G["bory-md / bory-ams / bory-erp<br/>主数据/资产/ERP"]
    A --> H["bory-qms / bory-mes / bory-plm<br/>质量/制造/项目"]
    A --> I["bory-pmc / bory-fms / bory-quartz<br/>计划/财务/定时任务"]
    A --> J["bory-print<br/>打印中心"]
```

**图表来源**
- [pom.xml:1-15](file://pom.xml#L1-L15)
- [bory-admin/pom.xml:1-170](file://bory-admin/pom.xml#L1-L170)

**章节来源**
- [pom.xml:1-15](file://pom.xml#L1-L15)
- [bory-admin/pom.xml:1-170](file://bory-admin/pom.xml#L1-L170)

## 核心组件
围绕「从零到跑起来」这一目标，以下是最关键的一批要素：

| 组件 | 职责 | 关键实现位置 |
| --- | --- | --- |
| 应用入口 | 加载 Spring 容器、扫描 Mapper、输出启动日志 | `BoryApplication.main` |
| Servlet 启动器 | 将应用以 WAR 方式交给外部 Tomcat 加载 | `BoryServletInitializer.configure` |
| 验证码控制器 | 生成 Kaptcha 图形或算术题并落库 Redis | `CaptchaController.getCaptchaImage` |
| 登录控制器 | 校验验证码 → 调用登录服务 → 签发 Token | `SysLoginController.login` |
| JWT 过滤器 | 解析请求头中的 Token，写入 SecurityContext | `JwtAuthenticationTokenFilter.doFilterInternal` |
| Redis 封装 | 对 RedisTemplate 的统一 Key/Value/List/Map/Set 操作 | `RedisCache` |
| 配置文件 | 服务端口、日志、数据源、Redis、Token、MyBatis-Plus 等 | `application.yml` 系列 |

**章节来源**
- [BoryApplication.java:15-31](file://bory-admin/src/main/java/com/bory/BoryApplication.java#L15-L31)
- [BoryServletInitializer.java:10-18](file://bory-admin/src/main/java/com/bory/BoryServletInitializer.java#L10-L18)
- [CaptchaController.java:27-94](file://bory-admin/src/main/java/com/bory/web/controller/common/CaptchaController.java#L27-L94)
- [SysLoginController.java:45-62](file://bory-admin/src/main/java/com/bory/web/controller/system/SysLoginController.java#L45-L62)
- [JwtAuthenticationTokenFilter.java:22-44](file://bory-framework/src/main/java/com/bory/framework/security/filter/JwtAuthenticationTokenFilter.java#L22-L44)
- [RedisCache.java:20-269](file://bory-common/src/main/java/com/bory/common/core/redis/RedisCache.java#L20-L269)

## 架构总览
下图展示了从「获取验证码 → 提交登录 → 返回 Token → 携带 Token 访问接口」的完整链路，其中每一步对应的代码节点均已标注。

```mermaid
sequenceDiagram
    participant Dev as "开发者浏览器"
    participant Captcha as "CaptchaController"
    participant Redis as "RedisCache"
    participant Login as "SysLoginController"
    participant Filter as "JwtAuthenticationTokenFilter"
    participant Sec as "SecurityContext"
    Dev->>Captcha: GET /captchaImage
    Captcha->>Redis: set(uuid, code, 过期时间)
    Redis-->>Captcha: 成功
    Captcha-->>Dev: {uuid, img(Base64)}
    Dev->>Login: POST /login {username,password,code,uuid}
    Login-->>Dev: {token}
    Dev->>Filter: GET ... Header: Authorization=Bearer {token}
    Filter->>Filter: tokenService.getLoginUser()
    Filter->>Filter: verifyToken(loginUser)
    Filter->>Sec: setAuthentication(Authentication)
    Filter-->>Dev: 业务响应
```

**图表来源**
- [CaptchaController.java:55-94](file://bory-admin/src/main/java/com/bory/web/controller/common/CaptchaController.java#L55-L94)
- [SysLoginController.java:45-62](file://bory-admin/src/main/java/com/bory/web/controller/system/SysLoginController.java#L45-L62)
- [JwtAuthenticationTokenFilter.java:28-44](file://bory-framework/src/main/java/com/bory/framework/security/filter/JwtAuthenticationTokenFilter.java#L28-L44)

## 详细组件分析

### 前置环境要求
在动手之前，请先确保本机满足以下条件：

| 环境 | 最低版本 | 说明 |
| --- | --- | --- |
| JDK | 25 | 根 POM 中 `java.version=25`；虚拟线程开关默认开启 |
| Maven | 3.x | 聚合项目必须使用 Maven 构建 |
| MySQL | 8 | Druid 驱动为 `com.mysql.cj.jdbc.Driver` |
| Redis | 任意 6+ | 默认 `localhost:6379`，密码可选 |
| Git | 任意 | 用于克隆仓库 |

若未安装 JDK/Maven/MySQL/Redis，请先通过各自官方渠道完成安装与基础初始化。

**章节来源**
- [pom.xml:10-14](file://pom.xml#L10-L14)
- [application-druid.yml:12-14](file://bory-admin/src/main/resources/application-druid.yml#L12-L14)
- [application.yml:210-230](file://bory-admin/src/main/resources/application.yml#L210-L230)

### 第一步：克隆仓库并编译
按顺序执行以下命令（Windows PowerShell / macOS + Linux zsh 通用语法）：

```bash
# 1. 从仓库克隆源码
git clone <你的仓库地址> bory
cd bory

# 2. 指定 JDK 25 进行全量构建（跳过测试可加 -DskipTests）
mvn clean install -DskipTests
```

构建产物位于 `bory-admin/target/bory-admin.jar`。该 jar 同时由 `spring-boot-maven-plugin` 的 `repackage` 目标重新包装，具备自包含的 `main` 方法，可直接用 `java -jar` 运行；若需要部署到独立 Tomcat，则在构建时启用 `maven-war-plugin` 产出 war（见 `bory-admin/pom.xml` 的 build 配置）。

**章节来源**
- [bory-admin/pom.xml:135-170](file://bory-admin/pom.xml#L135-L170)
- [pom.xml:1-15](file://pom.xml#L1-L15)

### 第二步：准备 .env 与数据库、Redis
#### 2.1 从示例环境变量模板创建实际值
仓库提供 `.env.example` 用于声明全部必需的环境变量。在根目录复制一份并填写真实值：

```bash
cp .env.example .env
```

本项目通过 `application.yml` 中的 `spring.config.import` 同时尝试加载两个位置的文件：当前工作目录下的 `.env[.properties]`，以及上一级目录下的 `.env[.properties]`（IDE 以 `bory-admin` 为工作目录启动时命中上一级的 `.env`）。因此只要确保至少一个路径存在 `.env`，项目即可读取其中的变量。

#### 2.2 必须提供的密钥与口令
以下为启动前必须存在的变量（缺失即 fail-fast，直接报启动错误）：

| 环境变量 | 用途 | 是否必填 | 默认值 |
| --- | --- | --- | --- |
| `TOKEN_SECRET` | JWT 签名密钥 | 必填 | 无（缺失即启动失败） |
| `DB_USERNAME` | 主库用户名 | 可选 | `root` |
| `DB_PASSWORD` | 主库密码 | 必填 | 无（缺失即启动失败） |
| `DB_URL` | 主库 JDBC URL | 可选 | 指向本机 3306/aerps |
| `DB_SLAVE_URL` | 从库 JDBC URL | 可选 | 指向本机 3307/aerps |
| `DB_SLAVE_USERNAME` | 从库用户名 | 可选 | `root` |
| `DB_SLAVE_PASSWORD` | 从库密码 | 可选 | 无（缺失即启动失败） |
| `REDIS_HOST` | Redis 地址 | 可选 | `localhost` |
| `REDIS_PORT` | Redis 端口 | 可选 | `6379` |
| `REDIS_PASSWORD` | Redis 密码 | 可选 | 空串 |
| `DRUID_USERNAME` / `DRUID_PASSWORD` | Druid 监控控制台账号/密码 | 可选 | `admin` / 空串 |
| `BORY_PROFILE` | 上传文件根目录 | 可选 | `.../aerps/uploadPath` |
| `BORY_SUPPLIER_BANK_KEY` | 银行账号 AES 解密密钥 | 生产必填 | 无（缺失即启动失败） |
| `BORY_PRINT_STORAGE_PATH` | PDF 归档根目录 | 可选 | `${user.home}/bory-print/archive` |
| `BORY_PRINT_FONT_PATH` | PDF 字体路径 | 可选 | `classpath:print/NotoSansSC-Regular.ttf` |
| `BORY_PRINT_AGENT_TOKEN` | 本地打印代理令牌 | 可选 | 空串（关闭代理通道） |
| `BORY_VIRTUAL_THREADS` | 虚拟线程开关 | 可选 | `true` |
| `BORY_SCHEDULER_ENABLED` | 定时任务调度节点开关 | 可选 | `true` |

#### 2.3 建库与建表
启动前需要在 MySQL 中建立对应数据库（默认库名 `aerps`，字符集 UTF-8），并按 `sql/` 目录下的脚本依次建表与初始化字典数据（例如 `print/01_print_center_ddl.sql`、`migration/` 下的增量脚本）。若跳过建表，应用启动后会因找不到表而抛出 SQL 异常，属于常见的第一次启动问题。

**章节来源**
- [application.yml:108-118](file://bory-admin/src/main/resources/application.yml#L108-L118)
- [application-druid.yml:12-38](file://bory-admin/src/main/resources/application-druid.yml#L12-L38)
- [application-prod.yml:1-20](file://bory-admin/src/main/resources/application-prod.yml#L1-L20)

### 第三步：配置加载优先级与覆盖语义
BORY 的配置加载链如下，后加载的会覆盖先加载的同名字段：

```mermaid
flowchart LR
    A[".env(项目根/.env)"] --> B["application.yml<br/>基础配置 + spring.profiles.active=druid"]
    B --> C["application-druid.yml<br/>数据源与连接池定义"]
    C --> D{"profile=prod ?"}
    D -->|否| E["运行结束：开发模式"]
    D -->|是| F["application-prod.yml<br/>生产行为覆盖"]
    F --> E
```

逐项关键字段含义如下：

| 配置段 | 含义 | 典型取值与建议 |
| --- | --- | --- |
| `server` | HTTP 服务 | `port: 8080`，Tomcat `max=800`、`min-spare=100`、`accept-count=1000` |
| `logging` | 日志级别 | `com.bory: debug`；生产应收敛为 `info` |
| `user.password` | 密码策略 | `maxRetryCount: 5`，`lockTime: 10`（分钟） |
| `spring.datasource.druid` | Druid 连接池开关与监控 | `webStatFilter.enabled=true`、`statViewServlet.enabled=true`、慢 SQL 阈值 `slow-sql-millis: 1000` |
| `spring.data.redis` | Redis（Lettuce） | `host/port/database/password`、`timeout: 10s`、`lettuce.pool.max-active: 8` |
| `token` | JWT 鉴权 | `header: Authorization`、`expireTime: 30`（分钟）、`secret` 必填且建议 ≥32 位 |
| `mybatis-plus` | ORM 唯一配置源 | `type-aliases-package: com.bory.**.domain` |
| `bory.mrp` | MRP 灰度开关 | `write-enabled: false`（只读观察模式） |
| `bory.print` | 打印中心 | `storage-path`、`font-path`、`logo-path`、`agent-token` |
| `bory.scheduler` | 调度节点 | 多实例只取一个 `enabled=true` |

注意 `spring.profiles.group.prod = druid`：激活 prod 时会自动叠加 druid 数据源定义，而 `application-prod.yml` 在 druid 之后加载，因此能正确覆盖掉开发期的监控开关与慢 SQL 阈值。不要把「开关」写在 druid 档里，否则 prod 覆盖会被回写。

**图表来源**
- [application.yml:108-170](file://bory-admin/src/main/resources/application.yml#L108-L170)
- [application-druid.yml:12-48](file://bory-admin/src/main/resources/application-druid.yml#L12-L48)
- [application-prod.yml:1-61](file://bory-admin/src/main/resources/application-prod.yml#L1-L61)

**章节来源**
- [application.yml:108-200](file://bory-admin/src/main/resources/application.yml#L108-L200)
- [application-druid.yml:1-48](file://bory-admin/src/main/resources/application-druid.yml#L1-L48)
- [application-prod.yml:1-61](file://bory-admin/src/main/resources/application-prod.yml#L1-L61)

### 第四步：启动方式
三种常用启动方式任选其一：

**方式一：IDE 直接运行**
找到 `com.bory.BoryApplication` 的 `main` 方法并运行。启动成功后日志尾部会输出 `<<<<<<< 启动成功 >>>>>>>>`。

**方式二：命令行运行已打包的 jar**
```bash
java -jar bory-admin/target/bory-admin.jar \
  --spring.config.additional-location=file:.env
```

**方式三：部署到 Tomcat**
构建出 war（`bory-admin` 中已配置 `maven-war-plugin`，`finalName=bory-admin`），将其放入 Tomcat 的 `webapps` 目录，Tomcat 会自动解压并经由 `BoryServletInitializer` 引导 SpringBoot 启动。

> 提醒：`BoryApplication` 显式排除了 `DataSourceAutoConfiguration`，改用 MyBatis-Plus 的自动装配接管数据源。

**章节来源**
- [BoryApplication.java:15-31](file://bory-admin/src/main/java/com/bory/BoryApplication.java#L15-L31)
- [BoryServletInitializer.java:10-18](file://bory-admin/src/main/java/com/bory/BoryServletInitializer.java#L10-L18)
- [bory-admin/pom.xml:135-170](file://bory-admin/pom.xml#L135-L170)

### 第五步：登录调试全流程
完整的鉴权链路可分为四步，对应四个端点/组件：

```mermaid
flowchart TD
    S["开始：浏览器发起请求"] --> A["GET /captchaImage<br/>获取验证码图片与 uuid"]
    A --> B{"验证码类型？"}
    B -->|math| M["算术题: captchaProducerMath"]
    B -->|char| C2["字符型: captchaProducer"]
    M --> R["存入 Redis<br/>key=CAPTCHA_CODE_KEY+uuid"]
    C2 --> R
    R --> L["POST /login<br/>提交 username/password/code/uuid"]
    L --> T["校验通过则签发 JWT<br/>返回字段 TOKEN"]
    T --> U["后续请求带上<br/>Header: Authorization={TOKEN}"]
    U --> F["JwtAuthenticationTokenFilter 解析并校验"]
    F --> X["放行至业务 Controller"]
```

要点说明：

1. **验证码**：`/captchaImage` 根据 `bory.captchaType` 决定走 `captchaProducerMath` 还是 `captchaProducer`，结果以 Base64 图片形式返回，并把答案以 `{CAPTCHA_CODE_KEY}{uuid}` 为 key 缓存进 Redis，过期时间为 `Constants.CAPTCHA_EXPIRATION`（分钟级）。
2. **登录**：`/login` 接收 `username/password/code/uuid`，交由 `SysLoginService` 校验后由 `TokenService` 签发令牌，返回键为常量 `TOKEN`。
3. **鉴权过滤**：每个受保护接口都会被 `JwtAuthenticationTokenFilter` 拦截，先取出 `LoginUser`，再调用 `verifyToken`，通过后构造 `UsernamePasswordAuthenticationToken` 置入 `SecurityContextHolder`，最后放行。
4. **携带 Token**：客户端需在请求头 `Authorization` 中放置 `Bearer {token}`，这是 `token.header` 的取值约定。

**图表来源**
- [CaptchaController.java:55-94](file://bory-admin/src/main/java/com/bory/web/controller/common/CaptchaController.java#L55-L94)
- [SysLoginController.java:45-62](file://bory-admin/src/main/java/com/bory/web/controller/system/SysLoginController.java#L45-L62)
- [JwtAuthenticationTokenFilter.java:28-44](file://bory-framework/src/main/java/com/bory/framework/security/filter/JwtAuthenticationTokenFilter.java#L28-L44)

**章节来源**
- [CaptchaController.java:1-94](file://bory-admin/src/main/java/com/bory/web/controller/common/CaptchaController.java#L1-L94)
- [SysLoginController.java:1-138](file://bory-admin/src/main/java/com/bory/web/controller/system/SysLoginController.java#L1-L138)
- [JwtAuthenticationTokenFilter.java:1-44](file://bory-framework/src/main/java/com/bory/framework/security/filter/JwtAuthenticationTokenFilter.java#L1-L44)

### 第六步：多环境激活 Profile
默认 `spring.profiles.active = druid`，因此不传参数即以「开发模式 + Druid 数据源」运行。

| 需求 | 做法 |
| --- | --- |
| 切换到生产 | `java -jar bory-admin.jar --spring.profiles.active=prod` |
| 切换数据库主机 | 修改 `.env` 中 `DB_URL`，或 `spring.config.additional-location` 传入外部 `application.yml` |
| 关闭虚拟线程 | 设置 `BORY_VIRTUAL_THREADS=false` |
| 仅单节点调度 | 多实例下只有一个节点设置 `bory.scheduler.enabled=true` |

生产模式还会额外关闭 devtools、Druid 监控、Swagger UI，并将日志级别收敛为 info。

**章节来源**
- [application.yml:156-170](file://bory-admin/src/main/resources/application.yml#L156-L170)
- [application-prod.yml:1-61](file://bory-admin/src/main/resources/application-prod.yml#L1-L61)

### 第七步：常用验证接口
| 端点 | 方法 | 说明 |
| --- | --- | --- |
| `/captchaImage` | GET | 获取验证码图片与 uuid |
| `/login` | POST | 登录，返回 token |
| Swagger/OpenAPI UI | GET | 详见下文地址 |

SpringDoc 前端面板默认随 starter 一起打包，但生产环境中会被 `springdoc.api-docs.enabled` 与 `springdoc.swagger-ui.enabled` 一并关闭。本地开发环境下可直接访问：

- Swagger UI：**`http://localhost:8080/swagger-ui.html`**
- OpenAPI JSON：**`http://localhost:8080/v3/api-docs`**

若首页打不开，请检查浏览器控制台网络面板是否返回 401（此时通常是未携带 Token）或确认 `spring.profiles.active` 未被设为 `prod`。

**章节来源**
- [application-prod.yml:44-52](file://bory-admin/src/main/resources/application-prod.yml#L44-L52)
- [bory-admin/pom.xml:23-31](file://bory-admin/pom.xml#L23-L31)

### 第八步：本地验证清单
按照下列步骤自检一次完整链路：

```bash
# 1) 启动应用（IDE 或 java -jar）
# 2) 看最后一行日志出现“启动成功”

# 3) 抓验证码
curl "http://localhost:8080/captchaImage"

# 4) 登录后拿到 token（假设表单字段分别为 username / password / code / uuid）
curl -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"你的用户名","password":"你的密码","code":"验证码","uuid":"上一步返回的uuid"}'

# 5) 携带 Token 访问受保护接口（以 /system/getInfo 为例）
curl http://localhost:8080/system/getInfo \
  -H "Authorization: Bearer {第4步返回的token}"

# 6) 打开文档
open "http://localhost:8080/swagger-ui.html"
```

上述第 5 步若返回 401 或鉴权失败，请按「第九步」排查。

## 依赖关系分析

```mermaid
graph TB
    Admin["bory-admin<br/>Spring Boot 应用入口"] --> FW["bory-framework<br/>安全/配置/拦截器"]
    Admin --> Common["bory-common<br/>工具类与 RedisCache"]
    Admin --> Sys["bory-system<br/>用户/角色/菜单"]
    Admin --> DataProc["bory-dataproc"]
    Admin --> MD["bory-md"]
    Admin --> AMS["bory-ams"]
    Admin --> ERP["bory-erp"]
    Admin --> QMS["bory-qms"]
    Admin --> MES["bory-mes"]
    Admin --> PLM["bory-plm"]
    Admin --> PMC["bory-pmc"]
    Admin --> FMS["bory-fms"]
    Admin --> Quartz["bory-quartz"]
    Admin --> Print["bory-print"]
    FW --> Common
    Sys --> Common
    FW --> DB["MySQL (Druid)"]
    FW --> RD["Redis (Lettuce)"]
```

**图表来源**
- [bory-admin/pom.xml:23-130](file://bory-admin/pom.xml#L23-L130)
- [application-druid.yml:12-14](file://bory-admin/src/main/resources/application-druid.yml#L12-L14)
- [application.yml:210-230](file://bory-admin/src/main/resources/application.yml#L210-L230)

**章节来源**
- [bory-admin/pom.xml:1-170](file://bory-admin/pom.xml#L1-L170)
- [application-druid.yml:1-48](file://bory-admin/src/main/resources/application-druid.yml#L1-L48)

## 性能考量
BORY 在虚拟线程与连接池两个维度上做了明确权衡，值得开发者理解后再调整：

| 关注点 | 当前默认 | 影响与调整建议 |
| --- | --- | --- |
| 虚拟线程 | `BORY_VIRTUAL_THREADS=true`（JDK 25） | 每请求一条虚拟线程，`server.tomcat.threads.*` 不再生效；真正的并发瓶颈仍在 Druid `maxActive=20`，应先扩容连接数 |
| Tomcat 线程 | `max=800`、`min-spare=100`、`accept-count=1000` | 开启虚拟线程后仅作为队列长度参考 |
| Druid 连接池 | `initialSize=5`、`minIdle=10`、`maxActive=20`、`maxWait=60000` | 高并发场景需提升 `maxActive`，否则连接等待超时 |
| Lettuce 连接池 | `min-idle=0`、`max-idle=8`、`max-active=8`、`max-wait=-1ms` | `max-wait` 为负数表示无限等待，配合低 `max-active` 易积压 |
| 慢 SQL | 开发 `slow-sql-millis: 1000`，生产覆盖为 `2000` | 通过 Druid stat 过滤器输出 |

**章节来源**
- [application.yml:73-93](file://bory-admin/src/main/resources/application.yml#L73-L93)
- [application.yml:150-170](file://bory-admin/src/main/resources/application.yml#L150-L170)
- [application.yml:210-230](file://bory-admin/src/main/resources/application.yml#L210-L230)
- [application-druid.yml:26-48](file://bory-admin/src/main/resources/application-druid.yml#L26-L48)

## 故障排查指南
本节列出最常见的问题及定位方法。

### 端口冲突
症状：启动时报类似 `Port already in use` 错误。
原因：默认 `server.port=8080`，可能与其它 Spring Boot 实例或 IDE 内置服务冲突。
处理：

```bash
# 覆盖端口重新启动
java -jar bory-admin/target/bory-admin.jar --server.port=8081
```

也可修改 `.env` 中 `SERVER_PORT` 或在 `application.yml` 中调整。

**章节来源**
- [application.yml:73-88](file://bory-admin/src/main/resources/application.yml#L73-L88)
- [application-prod.yml:18-20](file://bory-admin/src/main/resources/application-prod.yml#L18-L20)

### Druid 连接池耗尽 / 主从连接失败
症状：请求堆积，日志出现 `GetConnectionTimeoutException`；或启动时抛出 `Cannot create PoolManager`。
原因：`maxActive=20` 过小，或慢查询/长事务长期占用连接；主从切换时从库 `enabled=false`。
处理：

- 提升 `maxActive` 使其与峰值并发匹配（含虚拟线程并发）；
- 检查慢 SQL（Druid Stat View `/druid/sql.html`，开发默认开放）；
- 若启用从库，确认 `DB_SLAVE_URL`/`DB_SLAVE_PASSWORD` 非空且在 `.env` 中已配置（后者缺失会 fail-fast）。

**章节来源**
- [application-druid.yml:12-48](file://bory-admin/src/main/resources/application-druid.yml#L12-L48)
- [application.yml:120-150](file://bory-admin/src/main/resources/application.yml#L120-L150)

### Redis 连接异常
症状：验证码始终校验失败、登录卡住、或抛出 Redis 通信异常。
原因：`REDIS_HOST`/`REDIS_PORT`/`REDIS_PASSWORD` 与真实服务不一致；Lettuce 连接池默认 `max-active=8` 且 `max-wait=-1ms`（无限等待）。
处理：

- 核对 `.env` 中的 Redis 三项变量；
- 如需缓解排队阻塞，适当提高 `lettuce.pool.max-active`，并给 `max-wait` 设置正数上限。

**章节来源**
- [application.yml:210-230](file://bory-admin/src/main/resources/application.yml#L210-L230)

### Token 长度不足导致鉴权失败
症状：登录接口正常返回了 token，但后续调用一律返回鉴权失败。
原因：`token.secret` 无默认值，未设置即启动失败；即使能启动，短密钥也可能触发签名校验错误。
处理：在 `.env` 中给出不少于 32 位的随机字符串，例如：

```
TOKEN_SECRET=<32 个以上随机字符>
```

更换后此前签发的 token 全部失效，需重新登录。

**章节来源**
- [application.yml:232-242](file://bory-admin/src/main/resources/application.yml#L232-L242)

### 虚拟线程 I/O 阻塞与 maxActive 并发上限不匹配
症状：开启虚拟线程后，看似吞吐上升，但在 I/O 密集（多次 DB 往返 + 库存服务调用）的请求链路上仍出现明显抖动。
原因：虚拟线程让每请求一条线程，但底层物理连接上限仍是 `druid.maxActive=20`。
处理：先把 `druid.maxActive` 与真实业务并发需求对齐，再谈线程规模；必要时同步提升 `spring.data.redis.lettuce.pool.max-active`。

**章节来源**
- [application.yml:150-170](file://bory-admin/src/main/resources/application.yml#L150-L170)
- [application-druid.yml:26-48](file://bory-admin/src/main/resources/application-druid.yml#L26-L48)

### 启动后立即 401 或未路由
- 确认请求路径是否正确（`spring.servlet.context-path=/` 默认为空）；
- 确认是否带了 `Authorization: Bearer {token}`；
- 确认 profile 不是 `prod`（prod 会关闭 swagger 及部分开发态能力）。

**章节来源**
- [application.yml:73-88](file://bory-admin/src/main/resources/application.yml#L73-L88)
- [application-prod.yml:44-52](file://bory-admin/src/main/resources/application-prod.yml#L44-L52)

## 结语
通过以上步骤，你已经完成了环境准备、编译构建、密钥配置、启动、登录鉴权和文档访问的全部闭环。日常开发中请重点关注三条主线：① `.env` 中的密钥与数据库/Redis 地址；② `application.yml → application-druid.yml → application-prod.yml` 的三段式覆盖语义；③ 虚拟线程开启后必须同步提升 Druid 与 Lettuce 的连接池上限。遇到问题时优先对照「故障排查指南」逐条定位。

[No sources needed since this section summarizes without analyzing specific files]