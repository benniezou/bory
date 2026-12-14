# HRM V1 计划 A：模块骨架 + 组织人事域实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建成 `bory-hrm` 模块、q310 迁移（组织 4 表 + 人员/岗位 13 表）与组织/岗位/人员/用工/任职/异动/合同/技能/附件/班组全量后端+前端，含组织人事菜单。

**Architecture:** 单模块 `bory-hrm`（依赖 bory-common/bory-system，禁止依赖 bory-mes）；Controller 置于 bory-admin 的 `com.bory.web.controller.hrm`；组织单根由 `hr_org_structure_lock` 行锁+版本号保障，层级由闭包表维护；人员无账号模型（员工表无任何账号列）；公司上下文来自配置 `bory.hrm.company-id`（默认 1）。

**Tech Stack:** Java 25 / Spring Boot 4.1.2 / MyBatis-Plus 3.5.18（父 pom 管理）/ MySQL 9.7.1（Docker 容器 mysql，aerps 库）/ JUnit 5.12.2 + Mockito 5.23.0（离线锁定，同 bory-qms）/ Vue3 bory-ui。

**Spec:** `docs/superpowers/specs/2026-12-14-hrm-v1-design.md`

**范围说明：** HRM V1 拆三份计划。本文件为计划 A（骨架+组织人事，产出可独立运行的软件）。计划 B（劳务 11 表+结算+Outbox 生产端）、计划 C（MES 消费端+全链路验收）在本计划验收后另行编写，Spec 已冻结全部口径。

## Global Constraints

- Maven 方向冻结：`bory-hrm` 仅依赖 `bory-common`、`bory-system`、`spring-boot-starter-validation`；**两个方向均禁止 bory-hrm ↔ bory-mes 编译期依赖**；bory-admin 增加 bory-hrm 依赖。
- MyBatis-Plus 经 bory-common 传递引入（父 pom 管理 `mybatis-plus-spring-boot4-starter` 3.5.18），**不得在 bory-hrm/pom.xml 中再声明 mybatis-plus 依赖或钉版本**。
- 单测栈必须在 bory-hrm/pom.xml 的 `<dependencyManagement>` 锁定 JUnit 5.12.2 / Platform 1.12.2 / Mockito 5.23.0 / byte-buddy 1.17.8（Boot 4 BOM 的 JUnit 6 在离线仓库缺 launcher，照抄 bory-qms/pom.xml 的锁定块）。
- 实体规范：纯 POJO 无 Lombok；`@TableName`、`@TableId(type=IdType.ASSIGN_ID)`；Long 主键加 `@JsonSerialize(using=ToStringSerializer.class)`；审计列继承 `BaseEntity`（createBy/gmtCreate→create_by/create_time，updateBy/gmtModified→update_by/update_time，RemarkHandler 自动填充）；有 del_flag 表 `@TableLogic(value="0", delval="2")`；无 del_flag 表（hr_org_closure、hr_org_structure_lock、hr_org_change_log、hr_employee_attachment、hr_employee_change、hr_employee_team_assignment）不加 @TableLogic。
- Controller 规范：`com.bory.web.controller.hrm.*`，继承 BaseController，`startPage()/getDataTable()`；全部接口 `@PreAuthorize("@ss.hasPermi('hrm:*')")` + `@Log(title, businessType)`；新增/修改审计身份用 `getUserId()`。
- 员工一律无账号：`hr_employee` 无 user_id/sys_user 列，员工列表/表单/详情**不出现任何账号字段**。报工人匹配以 `production_work_report.operator_name` 姓名快照为准（计划 B 使用）。
- 公司上下文：写入口不接受前端 companyId，查询强制带 company_id；`HrmCompanyContext.getCompanyId()` 读配置 `bory.hrm.company-id`（默认 1）。
- 全部 SQL 显式列名，禁 `SELECT *`。
- 迁移纪律：执行库 aerps（本机 Docker MySQL）为生产库——执行前必须备份；文件自带幂等守卫（`CREATE TABLE IF NOT EXISTS`、`NOT EXISTS`）；尾注回滚段默认注释；执行后必须 `deploy/scripts/register-migration.sh` 登记；不得执行生成包 `V2026_12_14__*.sql` 原名文件（其中含 `DROP TABLE` 头）。
- git 仅本地提交，不 push；每任务一提交。
- 构建命令统一 `mvn -o`（离线仓库已含全部依赖）。

---

## 文件结构总览（计划 A）

```
bory-hrm/pom.xml                                   新建（模块 pom，JUnit5 锁定块照抄 bory-qms）
bory-hrm/src/main/java/com/bory/hrm/
  support/HrmCompanyContext.java                   公司上下文（配置单公司）
  support/HrmNoSequenceService.java                分类工号序列（行锁取号）
  support/HrmIdHmacSupport.java                    证件 HMAC-SHA256
  organization/domain/  HrOrg, HrOrgClosure, HrOrgStructureLock, HrOrgChangeLog
  organization/mapper/  四个 Mapper 接口
  organization/support/ OrgClosureSupport（纯函数：闭包行计算/移动校验）
  organization/dto/     HrmOrgDtos（静态嵌套 DTO）
  organization/service/ IOrganizationService + impl/OrganizationServiceImpl
  position/domain/      HrJobLevel, HrPosition, HrOrgPosition
  position/mapper/      三个 Mapper
  position/service/     IJobLevelService, IPositionService, IOrgPositionService + impl
  person/domain/        HrEmployee, HrEmployeeExtension, HrEmployment, HrEmployeeAssignment,
                        HrEmployeeChange, HrEmployeeContract, HrEmployeeAttachment,
                        HrEmployeeSkill, HrEmployeeTeamAssignment, HrEmployeeNoSequence
  person/mapper/        十个 Mapper
  person/dto/           HrmPersonDtos
  person/service/       IEmployeeService, IEmploymentService, IAssignmentService,
                        IChangeService, IContractService, IAttachmentService,
                        ISkillService, ITeamAssignmentService + impl
bory-hrm/src/main/resources/mapper/hrm/
  organization/*Mapper.xml, position/*Mapper.xml, person/*Mapper.xml
bory-admin/src/main/java/com/bory/web/controller/hrm/
  HrmOrganizationController, HrmJobLevelController, HrmPositionController,
  HrmOrgPositionController, HrmEmployeeController, HrmEmployeeExtensionController,
  HrmEmployeeNoSequenceController, HrmEmploymentController,
  HrmEmployeeAssignmentController, HrmEmployeeChangeController,
  HrmEmployeeContractController, HrmEmployeeAttachmentController,
  HrmEmployeeSkillController, HrmEmployeeTeamAssignmentController
sql/migration/20261214_q310_hrm_org_person.sql     组织4表+人员/岗位13表（修订版）
sql/migration/20261214_q312_hrm_menu.sql           菜单（本计划插入组织人事部分；计划B追加劳务部分）
bory-ui/src/api/hrm/*.ts                           14 个 api 文件
bory-ui/src/types/api/hrm.ts                       HRM 类型定义
bory-ui/src/views/hrm/**                           页面
```

依赖关系：Task 2（q310）先于全部运行态任务；Task 3（support）被 Task 4/6 消费；Task 4 的组织服务被 Task 9 异动执行消费；Task 5 序列服务被 Task 6/8 消费。

---

### Task 1: Maven 模块骨架

**Files:**
- Modify: `pom.xml`（modules 加 `bory-hrm`；dependencyManagement 加 bory-hrm 条目）
- Create: `bory-hrm/pom.xml`
- Modify: `bory-admin/pom.xml`（加 bory-hrm 依赖）

**Interfaces:**
- Produces: 可编译的空模块 `com.bory:bory-hrm:3.9.2`；后续所有 Task 的 Java 源码放在 `bory-hrm/src/main/java`。

- [ ] **Step 1: 新建 bory-hrm/pom.xml**

JUnit 5 锁定块与 surefire 必须与 bory-qms/pom.xml 完全一致（离线构建硬约束）：

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <parent>
        <artifactId>bory</artifactId>
        <groupId>com.bory</groupId>
        <version>3.9.2</version>
    </parent>
    <modelVersion>4.0.0</modelVersion>

    <artifactId>bory-hrm</artifactId>

    <description>
        人事管理模块（组织/人员/用工/劳务计价与结算；不依赖 bory-mes，跨模块通过 hr_integration_outbox）
    </description>

    <dependencyManagement>
        <dependencies>
            <!-- 与 bory-qms 同口径：Boot 4 BOM 的 JUnit 6 在离线仓库缺 launcher，单测栈锁定 JUnit 5.12.2 -->
            <dependency>
                <groupId>org.junit.jupiter</groupId>
                <artifactId>junit-jupiter</artifactId>
                <version>5.12.2</version>
            </dependency>
            <dependency>
                <groupId>org.junit.jupiter</groupId>
                <artifactId>junit-jupiter-api</artifactId>
                <version>5.12.2</version>
            </dependency>
            <dependency>
                <groupId>org.junit.jupiter</groupId>
                <artifactId>junit-jupiter-engine</artifactId>
                <version>5.12.2</version>
            </dependency>
            <dependency>
                <groupId>org.junit.jupiter</groupId>
                <artifactId>junit-jupiter-params</artifactId>
                <version>5.12.2</version>
            </dependency>
            <dependency>
                <groupId>org.junit.platform</groupId>
                <artifactId>junit-platform-commons</artifactId>
                <version>1.12.2</version>
            </dependency>
            <dependency>
                <groupId>org.junit.platform</groupId>
                <artifactId>junit-platform-engine</artifactId>
                <version>1.12.2</version>
            </dependency>
            <dependency>
                <groupId>org.junit.platform</groupId>
                <artifactId>junit-platform-launcher</artifactId>
                <version>1.12.2</version>
            </dependency>
            <dependency>
                <groupId>org.mockito</groupId>
                <artifactId>mockito-core</artifactId>
                <version>5.23.0</version>
            </dependency>
            <dependency>
                <groupId>org.mockito</groupId>
                <artifactId>mockito-junit-jupiter</artifactId>
                <version>5.23.0</version>
            </dependency>
            <dependency>
                <groupId>net.bytebuddy</groupId>
                <artifactId>byte-buddy</artifactId>
                <version>1.17.8</version>
            </dependency>
            <dependency>
                <groupId>net.bytebuddy</groupId>
                <artifactId>byte-buddy-agent</artifactId>
                <version>1.17.8</version>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <dependencies>
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-common</artifactId>
        </dependency>
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-system</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.junit.platform</groupId>
            <artifactId>junit-platform-launcher</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.mockito</groupId>
            <artifactId>mockito-core</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.mockito</groupId>
            <artifactId>mockito-junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.5.4</version>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 2: 根 pom 注册模块与依赖管理**

`pom.xml` `<modules>` 中在 `<module>bory-qms</module>` 后加 `<module>bory-hrm</module>`；`<dependencyManagement>` 中 bory-qms 条目块后加：

```xml
            <!-- 人事管理模块（组织/人员/用工/劳务计价与结算）--> 
            <dependency>
                <groupId>com.bory</groupId>
                <artifactId>bory-hrm</artifactId>
                <version>${bory.version}</version>
            </dependency>
```

- [ ] **Step 3: bory-admin 增加依赖**

`bory-admin/pom.xml` 中 bory-mes 依赖块后加：

```xml
        <!-- 人事管理模块 -->
        <dependency>
            <groupId>com.bory</groupId>
            <artifactId>bory-hrm</artifactId>
        </dependency>
```

- [ ] **Step 4: 编译验证（占位类无源码时验证模块装配）**

Run: `cd /Users/bennie.zou/Desktop/bory && mvn -o -q -pl bory-hrm -am compile`
Expected: BUILD SUCCESS（无源码模块也通过；若报依赖缺失，检查是否误加了 mybatis-plus 条目）

- [ ] **Step 5: Commit**

```bash
git add pom.xml bory-hrm/pom.xml bory-admin/pom.xml
git commit -m "feat(hrm): 新增 bory-hrm 模块骨架与依赖方向装配"
```

---

### Task 2: q310 迁移（组织 4 表 + 人员/岗位 13 表，修订版）执行与登记

**Files:**
- Create: `sql/migration/20261214_q310_hrm_org_person.sql`

**Interfaces:**
- Produces: aerps 库 17 张 `hr_*` 表；后续任务的 Mapper/实体字段以本 DDL 为唯一权威。

- [ ] **Step 1: 组装迁移文件**

文件分三段拼接（禁止包含任何 `DROP TABLE` 在生效段；全部改 `CREATE TABLE IF NOT EXISTS`）：

1. **组织 4 表**：照抄 `deploy/HRM/HRM-BE0151-全量源码/bory-hrm/src/main/resources/db/hrm/V2026_12_14__hrm_org_structure.sql` 的第 14–85 行（4 个 CREATE TABLE），各表名后加 `IF NOT EXISTS`；**去掉文件头第 9–12 行的 DROP 语句**。
2. **13 表中 9 张原样表**：照抄 `deploy/HRM/HRM-BE0151-全量源码/bory-hrm/src/main/resources/db/hrm/V2026_12_14__hrm_hr01_all_tables.sql` 的以下表（各 CREATE 后补默认表注释与分号，表名加 `IF NOT EXISTS`）：`hr_job_level`（13–30 行）、`hr_position`（32–54）、`hr_org_position`（56–75）、`hr_employee_no_sequence`（77–89，`number_type` 注释改为 `EMPLOYEE/LABOR/EMPLOYMENT`）、`hr_employee_extension`（121–143）、`hr_employee_contract`（229–257）、`hr_employee_attachment`（259–277）、`hr_employee_skill`（279–302）、`hr_employee_team_assignment`（304–326）。注意原文件多个 CREATE 结尾缺 `;`，必须逐个补齐并以 `COMMENT='表中文名'` 结束。
3. **4 张修订表**：用下方冻结版全文替换原表（不照抄原文件中的这 4 张）：

```sql
CREATE TABLE IF NOT EXISTS hr_employee (
    id BIGINT NOT NULL COMMENT 'Snowflake主键',
    company_id BIGINT NOT NULL COMMENT '所属公司',
    employee_no VARCHAR(32) NOT NULL COMMENT '人员编号',
    person_category VARCHAR(20) NOT NULL COMMENT 'EMPLOYEE/LABOR',
    employee_name VARCHAR(100) NOT NULL COMMENT '姓名',
    gender VARCHAR(10) DEFAULT NULL,
    birthday DATE DEFAULT NULL,
    mobile VARCHAR(30) DEFAULT NULL,
    email VARCHAR(100) DEFAULT NULL,
    id_type VARCHAR(20) DEFAULT NULL,
    id_no_encrypted VARCHAR(512) DEFAULT NULL COMMENT '证件号（V1沿用列名原样存储，加密升级点见spec§11）',
    id_no_hmac CHAR(64) DEFAULT NULL COMMENT '证件号HMAC-SHA256十六进制，防重复建档',
    nationality VARCHAR(50) DEFAULT NULL,
    employee_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_no (company_id, employee_no),
    UNIQUE KEY uk_employee_id_hmac (company_id, id_no_hmac),
    KEY idx_employee_category (company_id, person_category, employee_status),
    KEY idx_employee_mobile (company_id, mobile),
    KEY idx_employee_status (company_id, employee_status),
    CONSTRAINT ck_employee_category CHECK (person_category IN ('EMPLOYEE','LABOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM人员身份主档（无账号列）';

CREATE TABLE IF NOT EXISTS hr_employment (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    employment_no VARCHAR(32) NOT NULL,
    employment_type VARCHAR(30) NOT NULL COMMENT 'LABOR_CONTRACT/SERVICE_AGREEMENT/DISPATCH/OTHER',
    source_type VARCHAR(20) NOT NULL COMMENT 'DIRECT/AGENCY',
    provider_id BIGINT DEFAULT NULL,
    start_date DATE NOT NULL,
    end_date DATE DEFAULT NULL,
    settlement_party_type VARCHAR(20) NOT NULL COMMENT 'PERSON/SUPPLIER',
    settlement_party_id BIGINT NOT NULL,
    employment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    termination_reason VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_employment_no (company_id, employment_no),
    KEY idx_employment_employee (company_id, employee_id),
    KEY idx_employment_provider (provider_id),
    KEY idx_employment_status (company_id, employment_status),
    KEY idx_employment_period (employee_id, start_date, end_date),
    CONSTRAINT ck_employment_type CHECK (employment_type IN ('LABOR_CONTRACT','SERVICE_AGREEMENT','DISPATCH','OTHER')),
    CONSTRAINT ck_employment_source CHECK (source_type IN ('DIRECT','AGENCY')),
    CONSTRAINT ck_employment_settlement CHECK (settlement_party_type IN ('PERSON','SUPPLIER')),
    CONSTRAINT ck_employment_agency CHECK (source_type <> 'AGENCY' OR (provider_id IS NOT NULL AND provider_id = settlement_party_id)),
    CONSTRAINT ck_employment_period CHECK (end_date IS NULL OR end_date >= start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM用工关系历史';

CREATE TABLE IF NOT EXISTS hr_employee_assignment (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    employment_id BIGINT NOT NULL,
    org_id BIGINT NOT NULL,
    position_id BIGINT DEFAULT NULL,
    assignment_type VARCHAR(20) NOT NULL DEFAULT 'PRIMARY' COMMENT 'PRIMARY/PART_TIME/TEMPORARY',
    start_date DATE NOT NULL,
    end_date DATE DEFAULT NULL,
    assignment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    change_id BIGINT DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    KEY idx_assignment_employee (company_id, employee_id, start_date),
    KEY idx_assignment_org (company_id, org_id, assignment_status),
    KEY idx_assignment_position (position_id),
    KEY idx_assignment_employment (employment_id),
    CONSTRAINT ck_assignment_type CHECK (assignment_type IN ('PRIMARY','PART_TIME','TEMPORARY')),
    CONSTRAINT ck_assignment_period CHECK (end_date IS NULL OR end_date >= start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM组织任职历史';

CREATE TABLE IF NOT EXISTS hr_employee_change (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    change_no VARCHAR(32) NOT NULL,
    employee_id BIGINT NOT NULL,
    employment_id BIGINT DEFAULT NULL,
    change_type VARCHAR(30) NOT NULL COMMENT 'TRANSFER/PROMOTION/DEMOTION/TERMINATION/OTHER',
    effective_date DATE NOT NULL,
    reason VARCHAR(1000) DEFAULT NULL,
    before_snapshot JSON DEFAULT NULL COMMENT '执行前快照',
    after_snapshot JSON DEFAULT NULL COMMENT '目标快照（执行依据）',
    approval_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    approved_by BIGINT DEFAULT NULL,
    approved_time DATETIME DEFAULT NULL,
    execute_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    execute_remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_change_no (company_id, change_no),
    KEY idx_change_employee (employee_id, effective_date),
    KEY idx_change_status (company_id, approval_status, execute_status),
    CONSTRAINT ck_change_approval CHECK (approval_status IN ('DRAFT','PENDING','APPROVED','REJECTED')),
    CONSTRAINT ck_change_execute CHECK (execute_status IN ('PENDING','EXECUTED','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM人事异动及审计';
```

文件头（固定格式，同仓库 p4_035 风格）：

```sql
-- 20261214_q310_hrm_org_person.sql
-- HRM V1 计划A：组织4表 + 人员/岗位13表（17张，规格：docs/superpowers/specs/2026-12-14-hrm-v1-design.md §4.1/§4.2）
-- 执行库：aerps（本机 Docker mysql 容器）
-- 变更原因：HRM 模块首次建表；hr_employee/hr_employment/hr_employee_assignment/hr_employee_change
--   为相对生成包的冻结修订版（删入职离职日期与账号相关、person_category、id_no_hmac、E1~E4、JSON快照）
-- 幂等：CREATE TABLE IF NOT EXISTS；执行前表存在即跳过
-- 执行前：备份 aerps（deploy/scripts/backup.sh）；确认 hr% 表不存在（2026-12-14 已实测 0 张）
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS hr_employee_team_assignment, hr_employee_skill, hr_employee_attachment,
--     hr_employee_contract, hr_employee_change, hr_employee_assignment, hr_employment,
--     hr_employee_extension, hr_employee_no_sequence, hr_org_position, hr_position, hr_job_level,
--     hr_employee, hr_org_change_log, hr_org_structure_lock, hr_org_closure, hr_org;
SET NAMES utf8mb4;
```

- [ ] **Step 2: 备份并执行**

```bash
cd /Users/bennie.zou/Desktop/bory
./deploy/scripts/backup.sh
docker exec -i mysql sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" aerps' \
  < sql/migration/20261214_q310_hrm_org_person.sql
```

Expected: 无报错输出（mysql 静默成功）。

- [ ] **Step 3: 核验表结构与约束**

```bash
docker exec mysql sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" aerps -N -e "
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='aerps' AND table_name LIKE 'hr\_%';
SELECT table_name, constraint_name FROM information_schema.table_constraints
 WHERE table_schema='aerps' AND table_name LIKE 'hr\_%' AND constraint_type='CHECK' ORDER BY table_name;
SELECT table_name, COUNT(*) FROM information_schema.columns
 WHERE table_schema='aerps' AND table_name LIKE 'hr\_%' GROUP BY table_name ORDER BY table_name;
"'
```

Expected: 表数 = 17；CHECK = 10 条（employee 1、employment 5、assignment 2、change 2）；hr_employee 列数 = 18（无 hire_date/exit_date/person_type/user_id）。

- [ ] **Step 4: 登记迁移**

```bash
./deploy/scripts/register-migration.sh sql/migration/20261214_q310_hrm_org_person.sql "HRM V1 组织4表+人员13表"
```

Expected: 输出登记成功（sys_schema_migration 新增一行）。

- [ ] **Step 5: Commit**

```bash
git add sql/migration/20261214_q310_hrm_org_person.sql
git commit -m "feat(hrm): q310 迁移 组织4表+人员13表（冻结修订版）并在 aerps 执行登记"
```

---

### Task 3: 公司上下文 + 组织闭包纯函数

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/support/HrmCompanyContext.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/organization/support/OrgClosureSupport.java`
- Test: `bory-hrm/src/test/java/com/bory/hrm/organization/support/OrgClosureSupportTest.java`

**Interfaces:**
- Produces:
  - `HrmCompanyContext.getCompanyId()` → `Long`（Spring `@Component`，读 `bory.hrm.company-id`）
  - `OrgClosureSupport.ClosureRow`（字段 `ancestorId, descendantId, depth`）
  - `OrgClosureSupport.buildRowsForNewOrg(List<ClosureRow> parentAncestorRows, Long newOrgId)` → `List<ClosureRow>`（父的全部含自身祖先行 + 新组织自身行 depth 0）
  - `OrgClosureSupport.rebuildRowsForMove(List<ClosureRow> newParentAncestorRows, List<ClosureRow> subtreeDescendantRows)` → `List<ClosureRow>`（交叉积：每个新父祖先 × 每个子树节点，depth = 父祖先行.depth + 1 + 子树行.depth）
  - `OrgClosureSupport.isInSubtree(List<ClosureRow> subtreeDescendantRows, Long targetOrgId)` → `boolean`（移动合法性：目标父不得在当前子树内）

- [ ] **Step 1: 写失败测试**

```java
package com.bory.hrm.organization.support;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrgClosureSupportTest {

    @Test
    void buildRowsForNewOrg_shouldAppendSelfRowAndOffsetParentDepths() {
        List<OrgClosureSupport.ClosureRow> parentRows = List.of(
                new OrgClosureSupport.ClosureRow(1L, 1L, 0),
                new OrgClosureSupport.ClosureRow(1L, 2L, 1),
                new OrgClosureSupport.ClosureRow(2L, 2L, 0));
        List<OrgClosureSupport.ClosureRow> rows = OrgClosureSupport.buildRowsForNewOrg(parentRows, 9L);
        assertEquals(4, rows.size());
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(1L, 9L, 2)));
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(2L, 9L, 1)));
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(9L, 9L, 0)));
    }

    @Test
    void rebuildRowsForMove_shouldCrossProductAncestorsWithSubtree() {
        List<OrgClosureSupport.ClosureRow> newParentAncestors = List.of(
                new OrgClosureSupport.ClosureRow(3L, 3L, 0),
                new OrgClosureSupport.ClosureRow(1L, 3L, 1));
        List<OrgClosureSupport.ClosureRow> subtree = List.of(
                new OrgClosureSupport.ClosureRow(5L, 5L, 0),
                new OrgClosureSupport.ClosureRow(5L, 8L, 1));
        List<OrgClosureSupport.ClosureRow> rows = OrgClosureSupport.rebuildRowsForMove(newParentAncestors, subtree);
        assertEquals(4, rows.size());
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(3L, 5L, 1)));
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(1L, 8L, 3)));
    }

    @Test
    void isInSubtree_shouldDetectCycle() {
        List<OrgClosureSupport.ClosureRow> subtree = List.of(
                new OrgClosureSupport.ClosureRow(5L, 5L, 0),
                new OrgClosureSupport.ClosureRow(5L, 8L, 1));
        assertTrue(OrgClosureSupport.isInSubtree(subtree, 8L));
        assertFalse(OrgClosureSupport.isInSubtree(subtree, 6L));
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `mvn -o -q -pl bory-hrm test -Dtest=OrgClosureSupportTest`
Expected: 编译失败（类不存在）

- [ ] **Step 3: 实现**

```java
package com.bory.hrm.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** V1 单公司上下文：公司来自配置，写入口不接受前端 companyId（spec §3.5）。 */
@Component
public class HrmCompanyContext {

    private final Long companyId;

    public HrmCompanyContext(@Value("${bory.hrm.company-id:1}") Long companyId) {
        this.companyId = companyId;
    }

    public Long getCompanyId() {
        return companyId;
    }
}
```

```java
package com.bory.hrm.organization.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 组织闭包行计算（纯函数，不碰库；移动/新增的行集合由 Service 交给 Mapper 落库）。 */
public final class OrgClosureSupport {

    private OrgClosureSupport() {
    }

    public record ClosureRow(Long ancestorId, Long descendantId, int depth) {
        @Override
        public boolean equals(Object o) {
            if (!(o instanceof ClosureRow r)) {
                return false;
            }
            return depth == r.depth && Objects.equals(ancestorId, r.ancestorId)
                    && Objects.equals(descendantId, r.descendantId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(ancestorId, descendantId, depth);
        }
    }

    /** 新建组织：父的全部祖先行（含父自身 depth 0）depth+1 + 新组织自身行。 */
    public static List<ClosureRow> buildRowsForNewOrg(List<ClosureRow> parentAncestorRows, Long newOrgId) {
        List<ClosureRow> rows = new ArrayList<>(parentAncestorRows.size() + 1);
        for (ClosureRow r : parentAncestorRows) {
            rows.add(new ClosureRow(r.ancestorId(), newOrgId, r.depth() + 1));
        }
        rows.add(new ClosureRow(newOrgId, newOrgId, 0));
        return rows;
    }

    /** 移动子树：新父祖先集 × 子树节点集，depth = 新父祖先.depth + 1 + 子树.depth。 */
    public static List<ClosureRow> rebuildRowsForMove(List<ClosureRow> newParentAncestorRows,
                                                      List<ClosureRow> subtreeDescendantRows) {
        List<ClosureRow> rows = new ArrayList<>(newParentAncestorRows.size() * subtreeDescendantRows.size());
        for (ClosureRow a : newParentAncestorRows) {
            for (ClosureRow d : subtreeDescendantRows) {
                rows.add(new ClosureRow(a.ancestorId(), d.descendantId(), a.depth() + 1 + d.depth()));
            }
        }
        return rows;
    }

    public static boolean isInSubtree(List<ClosureRow> subtreeDescendantRows, Long targetOrgId) {
        for (ClosureRow r : subtreeDescendantRows) {
            if (Objects.equals(r.descendantId(), targetOrgId)) {
                return true;
            }
        }
        return false;
    }
}
```

- [ ] **Step 4: 测试通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=OrgClosureSupportTest`
Expected: Tests run: 3, Failures: 0

- [ ] **Step 5: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/support/HrmCompanyContext.java \
        bory-hrm/src/main/java/com/bory/hrm/organization/support/OrgClosureSupport.java \
        bory-hrm/src/test/java/com/bory/hrm/organization/support/OrgClosureSupportTest.java
git commit -m "feat(hrm): 公司上下文与组织闭包纯函数"
```

---

### Task 4: 组织域（实体/Mapper/Service/Controller）

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/organization/domain/`：`HrOrg.java`、`HrOrgClosure.java`、`HrOrgStructureLock.java`、`HrOrgChangeLog.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/organization/mapper/`：`HrOrgMapper.java`、`HrOrgClosureMapper.java`、`HrOrgStructureLockMapper.java`、`HrOrgChangeLogMapper.java`
- Create: `bory-hrm/src/main/resources/mapper/hrm/organization/HrOrgMapper.xml`、`HrOrgClosureMapper.xml`、`HrOrgStructureLockMapper.xml`
- Create: `bory-hrm/src/main/java/com/bory/hrm/organization/dto/HrmOrgDtos.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/organization/service/IOrganizationService.java`、`impl/OrganizationServiceImpl.java`
- Create: `bory-admin/src/main/java/com/bory/web/controller/hrm/HrmOrganizationController.java`
- Test: `bory-hrm/src/test/java/com/bory/hrm/organization/service/OrganizationServiceImplTest.java`

**Interfaces:**
- Consumes: `HrmCompanyContext`、`OrgClosureSupport`（Task 3）
- Produces（计划 B 会用 `selectActiveOrg`）:
  - `IOrganizationService`：`selectPage(Page<HrOrg>, HrOrg query)`、`listTree()`、`getInfo(Long id)`、`createRoot(Long operatorId)`、`create(HrOrg org, Long expectedVersion)`、`update(HrOrg org)`、`move(Long orgId, Long newParentId, Long expectedVersion)`、`changeStatus(Long orgId, String status)`、`delete(Long orgId)`、`currentVersion()`
  - 组织编码服务端生成：`org_code = org_type + "-" + id`
  - Mapper：`HrOrgClosureMapper.selectAncestorRows(companyId, orgId)`（descendant=orgId 的全部行）、`selectSubtreeRows(companyId, orgId)`（ancestor=orgId 的全部行）、`deleteAncestorLinks(companyId, orgId)`、`batchInsert(rows)`；`HrOrgStructureLockMapper.lockByCompany(companyId)`（SELECT FOR UPDATE）、`insertIgnore(companyId)`

- [ ] **Step 1: 实体与 Mapper**

字段与 DDL 列一一对应（驼峰↔下划线自动映射）；`HrOrg`/`HrOrgChangeLog` 继承 `BaseEntity`（change_log 的 operate_time/operator_id/trace_id 为普通字段），`HrOrgClosure`/`HrOrgStructureLock` 为独立 POJO（无 del_flag、无 BaseEntity）。关键两处：

```java
@TableName("hr_org")
public class HrOrg extends BaseEntity {
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private Long companyId;
    private Long parentId;
    private String orgCode;
    private String orgName;
    private String orgType;
    private Long managerEmployeeId;
    private Integer sortOrder;
    private LocalDate effectiveStart;
    private LocalDate effectiveEnd;
    private String status;
    @TableLogic(value = "0", delval = "2")
    private String delFlag;
    // getter/setter 全量补齐（下同，不再展示）
}
```

```java
@Mapper
public interface HrOrgClosureMapper extends BaseMapper<HrOrgClosure> {

    List<OrgClosureSupport.ClosureRow> selectAncestorRows(@Param("companyId") Long companyId,
                                                          @Param("orgId") Long orgId);

    List<OrgClosureSupport.ClosureRow> selectSubtreeRows(@Param("companyId") Long companyId,
                                                         @Param("orgId") Long orgId);

    int deleteAncestorLinks(@Param("companyId") Long companyId, @Param("orgId") Long orgId);

    int batchInsert(@Param("companyId") Long companyId,
                    @Param("rows") List<OrgClosureSupport.ClosureRow> rows);
}
```

`HrOrgClosureMapper.xml` 关键 SQL（显式列，禁 SELECT *）：

```xml
<select id="selectAncestorRows" resultType="com.bory.hrm.organization.support.OrgClosureSupport$ClosureRow">
    SELECT ancestor_id AS ancestorId, descendant_id AS descendantId, depth
    FROM hr_org_closure WHERE company_id = #{companyId} AND descendant_id = #{orgId}
</select>
<select id="selectSubtreeRows" resultType="com.bory.hrm.organization.support.OrgClosureSupport$ClosureRow">
    SELECT ancestor_id AS ancestorId, descendant_id AS descendantId, depth
    FROM hr_org_closure WHERE company_id = #{companyId} AND ancestor_id = #{orgId}
</select>
<delete id="deleteAncestorLinks">
    DELETE FROM hr_org_closure
    WHERE company_id = #{companyId} AND ancestor_id &lt;&gt; #{orgId}
      AND descendant_id IN (SELECT descendant_id FROM hr_org_closure
                            WHERE company_id = #{companyId} AND ancestor_id = #{orgId})
</delete>
<insert id="batchInsert">
    INSERT INTO hr_org_closure (ancestor_id, descendant_id, company_id, depth) VALUES
    <foreach collection="rows" item="r" separator=",">
        (#{r.ancestorId}, #{r.descendantId}, #{companyId}, #{r.depth})
    </foreach>
</insert>
```

`HrOrgStructureLockMapper`：`lockByCompany` 用 `SELECT company_id, version, root_org_id FROM hr_org_structure_lock WHERE company_id=#{companyId} FOR UPDATE`；`insertIgnore` 用 `INSERT IGNORE INTO hr_org_structure_lock (company_id, version) VALUES (#{companyId}, 1)`。

- [ ] **Step 2: 写失败测试（组织核心规则）**

```java
package com.bory.hrm.organization.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.domain.HrOrgClosure;
import com.bory.hrm.organization.domain.HrOrgStructureLock;
import com.bory.hrm.organization.mapper.*;
import com.bory.hrm.organization.support.OrgClosureSupport.ClosureRow;
import com.bory.hrm.support.HrmCompanyContext;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceImplTest {

    @Mock HrOrgMapper orgMapper;
    @Mock HrOrgClosureMapper closureMapper;
    @Mock HrOrgStructureLockMapper lockMapper;
    @Mock HrOrgChangeLogMapper changeLogMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks OrganizationServiceImpl service;

    private HrOrgStructureLock lockOf(long version, Long rootId) {
        HrOrgStructureLock l = new HrOrgStructureLock();
        l.setCompanyId(1L);
        l.setVersion(version);
        l.setRootOrgId(rootId);
        return l;
    }

    @Test
    void createRoot_whenRootExists_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(3, 100L));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.createRoot(9L));
        assertTrue(ex.getMessage().contains("根组织"));
    }

    @Test
    void createRoot_shouldInsertSelfClosureRegisterRootAndBumpVersion() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, null));
        when(orgMapper.selectCount(any())).thenReturn(0L);
        doAnswer(inv -> { ((HrOrg) inv.getArgument(0)).setId(100L); return 1; })
                .when(orgMapper).insert(any(HrOrg.class));

        service.createRoot(9L);

        ArgumentCaptor<List<ClosureRow>> rows = ArgumentCaptor.forClass(List.class);
        verify(closureMapper).batchInsert(eq(1L), rows.capture());
        assertEquals(List.of(new ClosureRow(100L, 100L, 0)), rows.getValue());
        verify(lockMapper).registerRoot(1L, 100L);
        verify(lockMapper).bumpVersion(1L);
        verify(changeLogMapper).insert(argThat(log -> "CREATE_ROOT".equals(log.getChangeType())));
    }

    @Test
    void move_whenTargetInsideSubtree_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrOrg moving = new HrOrg();
        moving.setId(5L);
        moving.setParentId(1L);
        when(orgMapper.selectById(5L)).thenReturn(moving);
        when(closureMapper.selectSubtreeRows(1L, 5L)).thenReturn(List.of(
                new ClosureRow(5L, 5L, 0), new ClosureRow(5L, 8L, 1)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.move(5L, 8L, null));
        assertTrue(ex.getMessage().contains("子树"));
        verify(closureMapper, never()).deleteAncestorLinks(anyLong(), anyLong());
    }

    @Test
    void create_whenVersionStale_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg org = new HrOrg();
        org.setParentId(100L);
        org.setOrgType("DEPT");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(org, 6L));
        assertTrue(ex.getMessage().contains("版本"));
    }
}
```

- [ ] **Step 3: 运行确认失败**

Run: `mvn -o -q -pl bory-hrm test -Dtest=OrganizationServiceImplTest`
Expected: 编译失败（Service 不存在）

- [ ] **Step 4: 实现 Service 与 Controller**

`OrganizationServiceImpl` 核心逻辑（`@Transactional`）：

```java
@Service
public class OrganizationServiceImpl implements IOrganizationService {

    // 构造注入四个 Mapper + HrmCompanyContext

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrOrg createRoot(Long operatorId) {
        Long companyId = companyContext.getCompanyId();
        lockMapper.insertIgnore(companyId);
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        if (lock.getRootOrgId() != null) {
            throw new ServiceException("根组织已存在，禁止重复创建");
        }
        HrOrg org = new HrOrg();
        org.setCompanyId(companyId);
        org.setParentId(null);
        org.setOrgType("COMPANY");
        org.setOrgName("总公司");
        org.setSortOrder(0);
        org.setEffectiveStart(LocalDate.now());
        org.setStatus("ACTIVE");
        orgMapper.insert(org);
        org.setOrgCode("COMPANY-" + org.getId());
        orgMapper.updateById(org);
        closureMapper.batchInsert(companyId, List.of(new ClosureRow(org.getId(), org.getId(), 0)));
        lockMapper.registerRoot(companyId, org.getId());
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, org.getId(), "CREATE_ROOT", null, org, operatorId);
        return org;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrOrg create(HrOrg org, Long expectedVersion) {
        Long companyId = companyContext.getCompanyId();
        lockMapper.insertIgnore(companyId);
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        if (lock.getRootOrgId() == null) {
            throw new ServiceException("尚未创建根组织，请先创建根组织");
        }
        if (expectedVersion != null && !expectedVersion.equals(lock.getVersion())) {
            throw new ServiceException("组织结构已被他人修改（版本冲突），请刷新后重试");
        }
        HrOrg parent = orgMapper.selectById(org.getParentId());
        if (parent == null || !"ACTIVE".equals(parent.getStatus())) {
            throw new ServiceException("父组织不存在或已停用");
        }
        org.setId(null);
        org.setCompanyId(companyId);
        if (org.getSortOrder() == null) {
            org.setSortOrder(0);
        }
        orgMapper.insert(org);
        org.setOrgCode(org.getOrgType() + "-" + org.getId());
        orgMapper.updateById(org);
        List<ClosureRow> parentRows = closureMapper.selectAncestorRows(companyId, parent.getId());
        closureMapper.batchInsert(companyId, OrgClosureSupport.buildRowsForNewOrg(parentRows, org.getId()));
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, org.getId(), "CREATE", null, org, null);
        return org;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(Long orgId, Long newParentId, Long expectedVersion) {
        Long companyId = companyContext.getCompanyId();
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        if (expectedVersion != null && !expectedVersion.equals(lock.getVersion())) {
            throw new ServiceException("组织结构已被他人修改（版本冲突），请刷新后重试");
        }
        HrOrg org = requireOrg(companyId, orgId);
        if (Objects.equals(lock.getRootOrgId(), orgId)) {
            throw new ServiceException("根组织不允许移动");
        }
        if (Objects.equals(orgId, newParentId)) {
            throw new ServiceException("不能移动到自身");
        }
        List<ClosureRow> subtree = closureMapper.selectSubtreeRows(companyId, orgId);
        if (OrgClosureSupport.isInSubtree(subtree, newParentId)) {
            throw new ServiceException("不能移动到自身子树内");
        }
        HrOrg newParent = orgMapper.selectById(newParentId);
        if (newParent == null || !"ACTIVE".equals(newParent.getStatus())) {
            throw new ServiceException("目标父组织不存在或已停用");
        }
        List<ClosureRow> newParentRows = closureMapper.selectAncestorRows(companyId, newParentId);
        closureMapper.deleteAncestorLinks(companyId, orgId);
        closureMapper.batchInsert(companyId, OrgClosureSupport.rebuildRowsForMove(newParentRows, subtree));
        String beforeParent = String.valueOf(org.getParentId());
        org.setParentId(newParentId);
        orgMapper.updateById(org);
        lockMapper.bumpVersion(companyId);
        HrOrg after = new HrOrg();
        after.setId(orgId);
        after.setParentId(newParentId);
        insertChangeLog(companyId, orgId, "MOVE", "{\"parentId\":\"" + beforeParent + "\"}",
                after, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long orgId) {
        Long companyId = companyContext.getCompanyId();
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        if (Objects.equals(lock.getRootOrgId(), orgId)) {
            throw new ServiceException("根组织不允许删除");
        }
        if (orgMapper.selectCount(Wrappers.<HrOrg>lambdaQuery()
                .eq(HrOrg::getCompanyId, companyId).eq(HrOrg::getParentId, orgId)) > 0) {
            throw new ServiceException("存在子组织，禁止删除");
        }
        if (assignmentMapper.selectCount(Wrappers.<HrEmployeeAssignment>lambdaQuery()
                .eq(HrEmployeeAssignment::getCompanyId, companyId)
                .eq(HrEmployeeAssignment::getOrgId, orgId)
                .eq(HrEmployeeAssignment::getAssignmentStatus, "ACTIVE")) > 0) {
            throw new ServiceException("存在在职任职记录，禁止删除");
        }
        orgMapper.deleteById(orgId);
        closureMapper.delete(Wrappers.<HrOrgClosure>lambdaQuery()
                .eq(HrOrgClosure::getCompanyId, companyId)
                .and(w -> w.eq(HrOrgClosure::getAncestorId, orgId).or()
                        .eq(HrOrgClosure::getDescendantId, orgId)));
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, orgId, "DELETE", null, null, null);
    }
    // changeStatus/update/currentVersion/listTree/getInfo/selectPage 同模式补齐；
    // changeStatus：根不可停用；update：orgCode 不可改
}
```

注意：`assignmentMapper` 属 Task 9 的类——本任务先声明字段延迟到 Task 9 接入。**落地顺序调整**：本任务先做除 delete 任职校验外的全部实现，`delete` 中任职校验在 Task 9 末补入（Task 9 增加一行依赖后跑 `mvn -o -q -pl bory-hrm compile` 验证）。为避免跨任务悬空，本任务 `delete` 暂只校验"根/子节点"两条，Task 9 的步骤里显式补 `assignmentMapper` 校验。

`HrmOrganizationController`（其余 13 个 Controller 同款结构）：

```java
@RestController
@RequestMapping("/hrm/organization")
public class HrmOrganizationController extends BaseController {

    @Autowired
    private IOrganizationService organizationService;

    @PreAuthorize("@ss.hasPermi('hrm:organization:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrOrg query) {
        return getDataTable(organizationService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:query')")
    @GetMapping("/tree")
    public AjaxResult tree() {
        return success(organizationService.listTree());
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:query')")
    @GetMapping("/version")
    public AjaxResult version() {
        return success(organizationService.currentVersion());
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(organizationService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:add')")
    @Log(title = "组织架构", businessType = BusinessType.INSERT)
    @PostMapping("/root")
    public AjaxResult createRoot() {
        return success(organizationService.createRoot(getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:add')")
    @Log(title = "组织架构", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody HrmOrgDtos.OrgSaveDTO dto) {
        return success(organizationService.create(dto.toEntity(), dto.getStructureVersion()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:edit')")
    @Log(title = "组织架构", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody HrmOrgDtos.OrgSaveDTO dto) {
        return success(organizationService.update(dto.toEntity()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:edit')")
    @Log(title = "组织架构", businessType = BusinessType.UPDATE)
    @PutMapping("/move")
    public AjaxResult move(@RequestBody HrmOrgDtos.OrgMoveDTO dto) {
        organizationService.move(dto.getOrgId(), dto.getNewParentId(), dto.getStructureVersion());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:edit')")
    @Log(title = "组织架构", businessType = BusinessType.UPDATE)
    @PutMapping("/status")
    public AjaxResult changeStatus(@RequestBody HrmOrgDtos.OrgStatusDTO dto) {
        organizationService.changeStatus(dto.getOrgId(), dto.getStatus());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:remove')")
    @Log(title = "组织架构", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id) {
        organizationService.delete(id);
        return success();
    }
}
```

`HrmOrgDtos`：静态嵌套类 `OrgSaveDTO`（org 全字段 + Long structureVersion）、`OrgMoveDTO`（orgId/newParentId/structureVersion）、`OrgStatusDTO`（orgId/status）。

- [ ] **Step 5: 测试与编译通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=OrganizationServiceImplTest && mvn -o -q -pl bory-admin -am compile`
Expected: 4 tests pass；编译成功

- [ ] **Step 6: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/organization bory-hrm/src/main/resources/mapper/hrm/organization \
        bory-hrm/src/test/java/com/bory/hrm/organization bory-admin/src/main/java/com/bory/web/controller/hrm/HrmOrganizationController.java
git commit -m "feat(hrm): 组织域 实体/闭包Mapper/单根锁服务/Controller"
```

---

### Task 5: 分类工号序列（HrmNoSequenceService + Controller）

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/domain/HrEmployeeNoSequence.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/mapper/HrEmployeeNoSequenceMapper.java` + `bory-hrm/src/main/resources/mapper/hrm/person/HrEmployeeNoSequenceMapper.xml`
- Create: `bory-hrm/src/main/java/com/bory/hrm/support/HrmNoSequenceService.java`
- Create: `bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeNoSequenceController.java`
- Test: `bory-hrm/src/test/java/com/bory/hrm/support/HrmNoSequenceServiceTest.java`

**Interfaces:**
- Produces: `String HrmNoSequenceService.nextNo(String numberType)`，numberType ∈ {EMPLOYEE, LABOR, EMPLOYMENT}；前缀 E/L/EM、宽度 6、惰性建行；供 Task 6（员工建档）与 Task 8（用工关系编号）消费。
- Controller：`/hrm/employee-no-sequence` list/query/edit。

- [ ] **Step 1: 写失败测试**

```java
package com.bory.hrm.support;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployeeNoSequence;
import com.bory.hrm.person.mapper.HrEmployeeNoSequenceMapper;

@ExtendWith(MockitoExtension.class)
class HrmNoSequenceServiceTest {

    @Mock HrEmployeeNoSequenceMapper sequenceMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks HrmNoSequenceService service;

    @Test
    void nextNo_shouldIncrementAndFormat() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeNoSequence row = new HrEmployeeNoSequence();
        row.setId(1L); row.setCompanyId(1L); row.setNumberType("EMPLOYEE");
        row.setNumberPrefix("E"); row.setCurrentValue(41L); row.setNumberWidth(6);
        when(sequenceMapper.lockByCompanyAndType(1L, "EMPLOYEE")).thenReturn(row);
        assertEquals("E000042", service.nextNo("EMPLOYEE"));
        verify(sequenceMapper).bumpValue(1L, "EMPLOYEE");
    }

    @Test
    void nextNo_employmentType_shouldUseEMPrefix() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(sequenceMapper.lockByCompanyAndType(1L, "EMPLOYMENT")).thenReturn(null);
        doNothing().when(sequenceMapper).insertDefault(1L, "EMPLOYMENT", "EM");
        HrEmployeeNoSequence created = new HrEmployeeNoSequence();
        created.setId(2L); created.setCompanyId(1L); created.setNumberType("EMPLOYMENT");
        created.setNumberPrefix("EM"); created.setCurrentValue(0L); created.setNumberWidth(6);
        when(sequenceMapper.lockByCompanyAndType(1L, "EMPLOYMENT")).thenReturn(null, created);
        assertEquals("EM000001", service.nextNo("EMPLOYMENT"));
    }

    @Test
    void nextNo_invalidType_shouldReject() {
        assertThrows(ServiceException.class, () -> service.nextNo("BOGUS"));
    }
}
```

- [ ] **Step 2: 确认失败**

Run: `mvn -o -q -pl bory-hrm test -Dtest=HrmNoSequenceServiceTest`
Expected: 编译失败

- [ ] **Step 3: 实现**

`HrEmployeeNoSequenceMapper`（XML 三条）：

```xml
<select id="lockByCompanyAndType" resultType="com.bory.hrm.person.domain.HrEmployeeNoSequence">
    SELECT id, company_id, number_type, number_prefix, current_value, number_width, status, update_time
    FROM hr_employee_no_sequence WHERE company_id = #{companyId} AND number_type = #{numberType} FOR UPDATE
</select>
<insert id="insertDefault">
    INSERT IGNORE INTO hr_employee_no_sequence (id, company_id, number_type, number_prefix, current_value, number_width, status)
    VALUES (#{id}, #{companyId}, #{numberType}, #{prefix}, 0, 6, 'ACTIVE')
</insert>
<update id="bumpValue">
    UPDATE hr_employee_no_sequence SET current_value = current_value + 1
    WHERE company_id = #{companyId} AND number_type = #{numberType}
</update>
```

`HrmNoSequenceService`：

```java
@Service
public class HrmNoSequenceService {

    private static final Map<String, String> DEFAULT_PREFIX = Map.of(
            "EMPLOYEE", "E", "LABOR", "L", "EMPLOYMENT", "EM");

    // 构造注入 mapper + companyContext

    @Transactional(rollbackFor = Exception.class)
    public String nextNo(String numberType) {
        if (!DEFAULT_PREFIX.containsKey(numberType)) {
            throw new ServiceException("非法工号类型: " + numberType);
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployeeNoSequence row = sequenceMapper.lockByCompanyAndType(companyId, numberType);
        if (row == null) {
            sequenceMapper.insertDefault(IdWorker.getId(), companyId, numberType, DEFAULT_PREFIX.get(numberType));
            row = sequenceMapper.lockByCompanyAndType(companyId, numberType);
        }
        sequenceMapper.bumpValue(companyId, numberType);
        long next = (row.getCurrentValue() == null ? 0 : row.getCurrentValue()) + 1;
        int width = row.getNumberWidth() == null ? 6 : row.getNumberWidth();
        return row.getNumberPrefix() + String.format("%0" + width + "d", next);
    }
}
```

`IdWorker.getId()` 来自 `com.baomidou.mybatisplus.core.toolkit.IdWorker`。Controller `HrmEmployeeNoSequenceController`：`GET /list`（分页）、`GET /{id}`、`PUT`（仅允许改 number_prefix/number_width/status；number_type 禁改），权限 `hrm:employee-no-sequence:list|query|edit`。

- [ ] **Step 4: 测试通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=HrmNoSequenceServiceTest`
Expected: 3 tests pass

- [ ] **Step 5: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/support/HrmNoSequenceService.java \
        bory-hrm/src/main/java/com/bory/hrm/person/domain/HrEmployeeNoSequence.java \
        bory-hrm/src/main/java/com/bory/hrm/person/mapper/HrEmployeeNoSequenceMapper.java \
        bory-hrm/src/main/resources/mapper/hrm/person/HrEmployeeNoSequenceMapper.xml \
        bory-hrm/src/test/java/com/bory/hrm/support \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeNoSequenceController.java
git commit -m "feat(hrm): 分类工号序列服务（E/L/EM 三档行锁取号）"
```

---

### Task 6: 员工域（hr_employee + extension，HMAC 防重）

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/support/HrmIdHmacSupport.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/domain/HrEmployee.java`、`HrEmployeeExtension.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/mapper/HrEmployeeMapper.java`、`HrEmployeeExtensionMapper.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/dto/HrmPersonDtos.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/service/IEmployeeService.java`、`impl/EmployeeServiceImpl.java`、`IEmployeeExtensionService.java`、`impl/EmployeeExtensionServiceImpl.java`
- Create: `bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeController.java`、`HrmEmployeeExtensionController.java`
- Test: `bory-hrm/src/test/java/com/bory/hrm/person/service/EmployeeServiceImplTest.java`

**Interfaces:**
- Consumes: `HrmNoSequenceService.nextNo`（Task 5）
- Produces（计划 B 用工/结算会引用）:
  - `IEmployeeService`：`selectPage(Page<HrEmployee>, HrEmployee)`、`getInfo(Long id)`、`create(EmployeeSaveDTO, Long operatorId)`、`update(EmployeeSaveDTO, Long operatorId)`、`remove(Long id)`
  - `HrmIdHmacSupport.hmacOrNull(String idNo)`（idNo 空 → null；secret 未配置且有 idNo → 抛 ServiceException("未配置证件HMAC密钥")）
  - 员工 DTO/VO **无任何账号字段**；`idNoHmac` 不出现在任何 VO 中（列表/详情只回显 `idNoMasked`：前 4 后 2 掩码，如 `3301**********12`）

- [ ] **Step 1: 写失败测试**

```java
package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.dto.HrmPersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.support.HrmCompanyContext;
import com.bory.hrm.support.HrmIdHmacSupport;
import com.bory.hrm.support.HrmNoSequenceService;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest {

    @Mock HrEmployeeMapper employeeMapper;
    @Mock HrmCompanyContext companyContext;
    @Mock HrmNoSequenceService noSequenceService;
    @Mock HrmIdHmacSupport hmacSupport;
    @InjectMocks EmployeeServiceImpl service;

    private EmployeeSaveDTO dto(String category, String idNo) {
        EmployeeSaveDTO d = new EmployeeSaveDTO();
        d.setPersonCategory(category);
        d.setEmployeeName("张三");
        d.setIdNo(idNo);
        return d;
    }

    @Test
    void create_shouldGenerateNoAndStoreHmac() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("E000001");
        when(hmacSupport.hmacOrNull("330100199001011234")).thenReturn("abc123");
        service.create(dto("EMPLOYEE", "330100199001011234"), 9L);
        verify(employeeMapper).insert(argThat(e ->
                "E000001".equals(e.getEmployeeNo())
                        && "abc123".equals(e.getIdNoHmac())
                        && "EMPLOYEE".equals(e.getPersonCategory())
                        && e.getCompanyId() == 1L));
    }

    @Test
    void create_laborCategory_shouldUseLaborSequence() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(noSequenceService.nextNo("LABOR")).thenReturn("L000001");
        service.create(dto("LABOR", null), 9L);
        verify(employeeMapper).insert(argThat(e -> "L000001".equals(e.getEmployeeNo())));
    }

    @Test
    void create_duplicateHmac_shouldTranslateToServiceException() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("E000002");
        when(hmacSupport.hmacOrNull(anyString())).thenReturn("dup");
        when(employeeMapper.insert(any(HrEmployee.class)))
                .thenThrow(new DuplicateKeyException("uk_employee_id_hmac"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("EMPLOYEE", "330100199001011111"), 9L));
        assertTrue(ex.getMessage().contains("证件号已存在"));
    }
}
```

- [ ] **Step 2: 确认失败**

Run: `mvn -o -q -pl bory-hrm test -Dtest=EmployeeServiceImplTest`
Expected: 编译失败

- [ ] **Step 3: 实现**

`HrmIdHmacSupport`：

```java
@Component
public class HrmIdHmacSupport {

    private final String secret;

    public HrmIdHmacSupport(@Value("${bory.hrm.id-hmac.secret:}") String secret) {
        this.secret = secret == null ? "" : secret.trim();
    }

    public String hmacOrNull(String idNo) {
        if (idNo == null || idNo.isBlank()) {
            return null;
        }
        if (secret.isEmpty()) {
            throw new ServiceException("未配置证件HMAC密钥（bory.hrm.id-hmac.secret），禁止写入证件号");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] out = mac.doFinal(idNo.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : out) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (GeneralSecurityException e) {
            throw new ServiceException("证件HMAC计算失败");
        }
    }
}
```

`EmployeeServiceImpl.create` 核心：校验 personCategory ∈ {EMPLOYEE,LABOR}；`employeeNo` 服务端取号（EMPLOYEE/LABOR 按类别）；`idNoHmac = hmacSupport.hmacOrNull(dto.getIdNo())`；`idNoEncrypted = dto.getIdNo()`；catch `DuplicateKeyException` → ServiceException("证件号已存在，禁止重复建档")。`update` 只允许改姓名/性别/生日/手机/邮箱/证件/国籍/备注/状态，禁改 employeeNo/personCategory（变更走 Task 9 异动）；证件号变化时重算 HMAC。`remove` 逻辑删除前校验：无 ACTIVE 用工关系（查询 `HrEmploymentMapper`——**Task 8 才存在**，同 Task 4 处理方式：本任务先放置 `employmentMapper` 校验为 TODO 会违反无占位规则——因此将 `remove` 的用工校验并入 Task 8 步骤显式补入，本任务 `remove` 仅做逻辑删除）。

`HrmEmployeeController`：list/query/add/edit/remove 五动作 + `GET /page` 复用；权限 `hrm:employee:*`。DTO 出参 VO：`EmployeeVo`（id/employeeNo/employeeName/personCategory/gender/birthday/mobile/email/idType/idNoMasked/nationality/employeeStatus/remark/createTime）——**无账号字段、无 idNoHmac、无 idNoEncrypted 原文**。掩码规则：长度≥7 时保留前 4 后 2，中间 `*`。

- [ ] **Step 4: 测试通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=EmployeeServiceImplTest`
Expected: 3 tests pass

- [ ] **Step 5: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/person bory-hrm/src/test/java/com/bory/hrm/person \
        bory-hrm/src/main/java/com/bory/hrm/support/HrmIdHmacSupport.java \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeController.java \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeExtensionController.java
git commit -m "feat(hrm): 员工身份主档（无账号列、HMAC防重、掩码出参）"
```

---

### Task 7: 职级/岗位/编制（3 套 CRUD）

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/position/domain/`：`HrJobLevel.java`、`HrPosition.java`、`HrOrgPosition.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/position/mapper/`：三个 Mapper
- Create: `bory-hrm/src/main/java/com/bory/hrm/position/service/`：`IJobLevelService`、`IPositionService`、`IOrgPositionService` + `impl/`
- Create: `bory-admin/src/main/java/com/bory/web/controller/hrm/HrmJobLevelController.java`、`HrmPositionController.java`、`HrmOrgPositionController.java`
- Test: `bory-hrm/src/test/java/com/bory/hrm/position/service/PositionServiceImplTest.java`

**Interfaces:**
- Produces: 标准分页 CRUD；`IPositionService.getInfo` 校验 `jobLevelId` 存在且 ACTIVE；`IOrgPositionService.create` 校验 (org, position, effectiveStart) 唯一、approvedHeadcount ≥ 0，org 必须 ACTIVE 存在。

- [ ] **Step 1: 写失败测试**

```java
package com.bory.hrm.position.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.position.domain.HrOrgPosition;
import com.bory.hrm.position.domain.HrPosition;
import com.bory.hrm.position.mapper.HrJobLevelMapper;
import com.bory.hrm.position.mapper.HrOrgPositionMapper;
import com.bory.hrm.position.mapper.HrPositionMapper;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.support.HrmCompanyContext;

@ExtendWith(MockitoExtension.class)
class PositionServiceImplTest {

    @Mock HrPositionMapper positionMapper;
    @Mock HrJobLevelMapper jobLevelMapper;
    @Mock HrOrgPositionMapper orgPositionMapper;
    @Mock HrOrgMapper orgMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks PositionServiceImpl positionService;
    @InjectMocks OrgPositionServiceImpl orgPositionService;

    @Test
    void createPosition_withMissingJobLevel_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(jobLevelMapper.selectById(88L)).thenReturn(null);
        HrPosition p = new HrPosition();
        p.setPositionCode("P001"); p.setPositionName("装配工"); p.setJobLevelId(88L);
        ServiceException ex = assertThrows(ServiceException.class, () -> positionService.create(p));
        assertTrue(ex.getMessage().contains("职级"));
    }

    @Test
    void createOrgPosition_duplicateSlot_shouldTranslateToServiceException() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrOrgPosition op = new HrOrgPosition();
        op.setOrgId(1L); op.setPositionId(2L); op.setApprovedHeadcount(3);
        op.setEffectiveStart(java.time.LocalDate.of(2026, 12, 1));
        when(orgPositionMapper.insert(any(HrOrgPosition.class)))
                .thenThrow(new org.springframework.dao.DuplicateKeyException("uk_org_position"));
        ServiceException ex = assertThrows(ServiceException.class, () -> orgPositionService.create(op));
        assertTrue(ex.getMessage().contains("编制"));
    }
}
```

- [ ] **Step 2: 确认失败 → Step 3: 实现**

三个 Service 均为薄封装（继承 MyBatis-Plus `ServiceImpl` 或用 Mapper 直编；本仓 QMS 风格为 Mapper 直编，照此）：`create` 注入 companyId、默认值（status ACTIVE、approvedHeadcount 0）、捕获 `DuplicateKeyException` 转中文 ServiceException；`update` 禁改 code 字段；`remove` 逻辑删除。Controllers 标准五动作，权限 `hrm:job-level:*`、`hrm:position:*`、`hrm:org-position:*`。

- [ ] **Step 4: 测试通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=PositionServiceImplTest`
Expected: 2 tests pass

- [ ] **Step 5: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/position bory-hrm/src/test/java/com/bory/hrm/position \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmJobLevelController.java \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmPositionController.java \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmOrgPositionController.java
git commit -m "feat(hrm): 职级/岗位/组织编制 CRUD"
```

---

### Task 8: 用工关系（E1~E4 + 期间重叠 + 供应商标识）

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/domain/HrEmployment.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/mapper/HrEmploymentMapper.java` + `bory-hrm/src/main/resources/mapper/hrm/person/HrEmploymentMapper.xml`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/service/IEmploymentService.java`、`impl/EmploymentServiceImpl.java`
- Create: `bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmploymentController.java`
- Modify: `EmployeeServiceImpl`（补 remove 的 ACTIVE 用工校验）、`OrganizationServiceImpl`（补 delete 的任职校验 + `assignmentMapper` 字段）
- Test: `bory-hrm/src/test/java/com/bory/hrm/person/service/EmploymentServiceImplTest.java`

**Interfaces:**
- Consumes: `HrmNoSequenceService.nextNo("EMPLOYMENT")`、`IEmployeeService` 数据（Mock）
- Produces（计划 B 消费）: `IEmploymentService.getActiveEmployment(Long companyId, Long employeeId, LocalDate date)` → `HrEmployment`（结算校验用）；`endEmployment(Long employmentId, LocalDate endDate, String reason)`
- E1~E4 冻结落地：type 四值、source DIRECT/AGENCY、AGENCY ⇒ providerId=settlementPartyId 非空、settlementPartyType PERSON/SUPPLIER、uk(company_id, employment_no)

- [ ] **Step 1: 写失败测试**

```java
package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmPersonDtos.EmploymentSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.support.HrmCompanyContext;
import com.bory.hrm.support.HrmNoSequenceService;

@ExtendWith(MockitoExtension.class)
class EmploymentServiceImplTest {

    @Mock HrEmploymentMapper employmentMapper;
    @Mock HrEmployeeMapper employeeMapper;
    @Mock HrmCompanyContext companyContext;
    @Mock HrmNoSequenceService noSequenceService;
    @InjectMocks EmploymentServiceImpl service;

    private EmploymentSaveDTO dto(String type, String source, Long providerId, Long partyId) {
        EmploymentSaveDTO d = new EmploymentSaveDTO();
        d.setEmployeeId(7L); d.setEmploymentType(type); d.setSourceType(source);
        d.setProviderId(providerId); d.setSettlementPartyType("SUPPLIER");
        d.setSettlementPartyId(partyId); d.setStartDate(LocalDate.of(2026, 12, 1));
        return d;
    }

    @Test
    void create_agencyWithoutProvider_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(employeeMapper.selectById(7L)).thenReturn(activeEmployee());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("DISPATCH", "AGENCY", null, 500L), 9L));
        assertTrue(ex.getMessage().contains("劳务公司"));
    }

    @Test
    void create_overlappingPeriod_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(employeeMapper.selectById(7L)).thenReturn(activeEmployee());
        when(employmentMapper.countOverlap(eq(1L), eq(7L), any(), any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("LABOR_CONTRACT", "DIRECT", null, 7L), 9L));
        assertTrue(ex.getMessage().contains("重叠"));
    }

    @Test
    void create_valid_shouldGenerateEmploymentNo() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(employeeMapper.selectById(7L)).thenReturn(activeEmployee());
        when(employmentMapper.countOverlap(anyLong(), anyLong(), any(), any())).thenReturn(0L);
        when(noSequenceService.nextNo("EMPLOYMENT")).thenReturn("EM000001");
        service.create(dto("LABOR_CONTRACT", "DIRECT", null, 7L), 9L);
        verify(employmentMapper).insert(argThat(e -> "EM000001".equals(e.getEmploymentNo())));
    }

    private HrEmployee activeEmployee() {
        HrEmployee e = new HrEmployee();
        e.setId(7L); e.setCompanyId(1L); e.setEmployeeStatus("ACTIVE");
        return e;
    }
}
```

- [ ] **Step 2: 确认失败 → Step 3: 实现**

`HrEmploymentMapper.xml` 关键 SQL（重叠 = `start1 < end2` 且 `end1 IS NULL OR end1 > start2`，ACTIVE 口径）：

```xml
<select id="countOverlap" resultType="long">
    SELECT COUNT(*) FROM hr_employment
    WHERE company_id = #{companyId} AND employee_id = #{employeeId}
      AND employment_status = 'ACTIVE' AND del_flag = '0'
      AND start_date &lt; IFNULL(#{endDate}, '9999-12-31')
      AND IFNULL(end_date, '9999-12-31') &gt; #{startDate}
</select>
```

`EmploymentServiceImpl.create`：employee 必须存在且 ACTIVE；type 四值校验；AGENCY ⇒ providerId 非空且 = settlementPartyId；PERSON ⇒ settlementPartyType='PERSON' 时 settlementPartyId 必须等于 employeeId（个人结算对象即本人——写入前强制，前端可简化）；SUPPLIER 时 settlementPartyId 为 BORY supplier_id（**ACTIVE provider 映射校验在计划 B 的 provider 服务接入**，本任务在类注释注明）；期间重叠用 `countOverlap`；employmentNo 取号。`endEmployment`：仅 ACTIVE 可结束；endDate ≥ startDate；置 ENDED + terminationReason，不动物理数据。

同步修改：`EmployeeServiceImpl.remove` 增加 `employmentMapper.count ACTIVE by employee` 校验；`OrganizationServiceImpl` 增加 `assignmentMapper` 构造依赖与 delete 在职任职校验（Task 4 注释处）。

- [ ] **Step 4: 测试通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=EmploymentServiceImplTest,EmployeeServiceImplTest,OrganizationServiceImplTest && mvn -o -q -pl bory-hrm compile`
Expected: 全绿

- [ ] **Step 5: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/person bory-hrm/src/test/java/com/bory/hrm/person \
        bory-hrm/src/main/java/com/bory/hrm/organization \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmploymentController.java
git commit -m "feat(hrm): 用工关系 E1~E4 落地与期间重叠校验"
```

---

### Task 9: 任职 + 异动（PRIMARY 唯一 + 审批执行双轨 + JSON 快照）

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/domain/HrEmployeeAssignment.java`、`HrEmployeeChange.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/mapper/HrEmployeeAssignmentMapper.java`、`HrEmployeeChangeMapper.java` + 对应 XML
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/service/IAssignmentService.java`、`impl/AssignmentServiceImpl.java`、`IChangeService.java`、`impl/ChangeServiceImpl.java`
- Create: `bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeAssignmentController.java`、`HrmEmployeeChangeController.java`
- Test: `bory-hrm/src/test/java/com/bory/hrm/person/service/ChangeServiceImplTest.java`

**Interfaces:**
- Consumes: `IOrganizationService`（组织存在校验）、`HrEmploymentMapper`、`HrEmployeeAssignmentMapper`
- Produces: `IChangeService.execute(Long changeId, Long operatorId)`；change_type ∈ {TRANSFER, PROMOTION, DEMOTION, TERMINATION, OTHER}；执行语义：
  - TRANSFER/PROMOTION/DEMOTION：`after_snapshot` 必填 `assignment` 对象（orgId/positionId/assignmentType/startDate）→ 关闭当前 PRIMARY（end_date=生效日前一天、status=CLOSED）→ 插入新任职（change_id 关联）→ 写 before_snapshot（旧任职 JSON）
  - TERMINATION：结束该员工 ACTIVE 用工关系（end_date=生效日）
  - OTHER：仅记录快照
  - 执行失败：execute_status=FAILED + execute_remark，可重新发起
- 任职唯一性：同一员工同期至多一条 PRIMARY（ACTIVE 口径，服务校验）

- [ ] **Step 1: 写失败测试**

```java
package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.domain.HrEmployeeChange;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.mapper.HrEmployeeAssignmentMapper;
import com.bory.hrm.person.mapper.HrEmployeeChangeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.support.HrmCompanyContext;

@ExtendWith(MockitoExtension.class)
class ChangeServiceImplTest {

    @Mock HrEmployeeChangeMapper changeMapper;
    @Mock HrEmployeeAssignmentMapper assignmentMapper;
    @Mock HrEmploymentMapper employmentMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks ChangeServiceImpl service;

    @Test
    void execute_transferShouldClosePrimaryAndInsertNewAssignment() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeChange change = new HrEmployeeChange();
        change.setId(31L); change.setCompanyId(1L); change.setEmployeeId(7L);
        change.setEmploymentId(3L); change.setChangeType("TRANSFER");
        change.setApprovalStatus("APPROVED"); change.setExecuteStatus("PENDING");
        change.setEffectiveDate(LocalDate.of(2027, 1, 1));
        change.setAfterSnapshot("{\"assignment\":{\"orgId\":\"12\",\"positionId\":\"5\",\"assignmentType\":\"PRIMARY\"}}");
        when(changeMapper.selectById(31L)).thenReturn(change);
        HrEmployeeAssignment primary = new HrEmployeeAssignment();
        primary.setId(77L); primary.setAssignmentType("PRIMARY");
        primary.setStartDate(LocalDate.of(2026, 1, 1));
        when(assignmentMapper.selectActivePrimary(1L, 7L)).thenReturn(primary);

        service.execute(31L, 9L);

        verify(assignmentMapper).closePrimary(77L, LocalDate.of(2026, 12, 31));
        verify(assignmentMapper).insert(argThat(a -> a.getOrgId() == 12L
                && a.getEmploymentId() == 3L && a.getChangeId() == 31L
                && a.getStartDate().equals(LocalDate.of(2027, 1, 1))));
        verify(changeMapper).markExecuted(31L, "EXECUTED", null);
    }

    @Test
    void execute_whenNotApproved_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeChange change = new HrEmployeeChange();
        change.setId(32L); change.setApprovalStatus("DRAFT"); change.setExecuteStatus("PENDING");
        when(changeMapper.selectById(32L)).thenReturn(change);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.execute(32L, 9L));
        assertTrue(ex.getMessage().contains("审批"));
    }

    @Test
    void execute_transferWithoutSnapshot_shouldMarkFailed() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeChange change = new HrEmployeeChange();
        change.setId(33L); change.setEmployeeId(7L); change.setChangeType("TRANSFER");
        change.setApprovalStatus("APPROVED"); change.setExecuteStatus("PENDING");
        change.setEffectiveDate(LocalDate.of(2027, 1, 1));
        change.setAfterSnapshot(null);
        when(changeMapper.selectById(33L)).thenReturn(change);
        service.execute(33L, 9L);
        verify(changeMapper).markExecuted(eq(33L), eq("FAILED"), contains("快照"));
    }
}
```

- [ ] **Step 2: 确认失败 → Step 3: 实现**

`ChangeServiceImpl.execute` 骨架（`@Transactional`，内部 try/catch 将业务异常转 markFailed 并正常返回）：

```java
@Override
@Transactional(rollbackFor = Exception.class)
public void execute(Long changeId, Long operatorId) {
    Long companyId = companyContext.getCompanyId();
    HrEmployeeChange change = changeMapper.selectById(changeId);
    if (change == null || !companyId.equals(change.getCompanyId())) {
        throw new ServiceException("异动单不存在");
    }
    if (!"APPROVED".equals(change.getApprovalStatus())) {
        throw new ServiceException("异动单未审批通过，禁止执行");
    }
    if (!"PENDING".equals(change.getExecuteStatus())) {
        throw new ServiceException("异动单已执行或执行中");
    }
    try {
        switch (change.getChangeType()) {
            case "TRANSFER", "PROMOTION", "DEMOTION" -> executeAssignmentChange(companyId, change);
            case "TERMINATION" -> executeTermination(companyId, change);
            case "OTHER" -> { /* 仅记录 */ }
            default -> throw new ServiceException("未知异动类型");
        }
        changeMapper.markExecuted(changeId, "EXECUTED", null);
    } catch (ServiceException ex) {
        changeMapper.markExecuted(changeId, "FAILED", ex.getMessage());
    }
}
```

`executeAssignmentChange`：解析 `afterSnapshot` JSON（`com.fasterxml.jackson.databind.ObjectMapper`，`JsonNode.assignments`/`assignment` 节点）→ orgId/positionId/assignmentType 必填 → 当前 PRIMARY 存在则 `closePrimary(id, effectiveDate.minusDays(1))` → 写 beforeSnapshot（旧任职 JSON）→ 插入新任职（employmentId 取 change.employmentId，primary 时再校验同期无其他 PRIMARY）。JSON 工具用 Spring 注入的 `ObjectMapper`。

`AssignmentServiceImpl.create`：employment 必须 ACTIVE 且 employment.employeeId = assignment.employeeId；assignmentType=PRIMARY 时 `selectActivePrimary` 同期不得共存（区间重叠校验）。Mapper 两条自定义 SQL：

```xml
<select id="selectActivePrimary" resultType="com.bory.hrm.person.domain.HrEmployeeAssignment">
    SELECT id, company_id, employee_id, employment_id, org_id, position_id, assignment_type,
           start_date, end_date, assignment_status, change_id
    FROM hr_employee_assignment
    WHERE company_id = #{companyId} AND employee_id = #{employeeId}
      AND assignment_type = 'PRIMARY' AND assignment_status = 'ACTIVE' AND del_flag = '0'
    ORDER BY start_date DESC LIMIT 1
</select>
<update id="closePrimary">
    UPDATE hr_employee_assignment
    SET assignment_status = 'CLOSED', end_date = #{endDate},
        update_time = NOW(), update_by = #{operatorId}
    WHERE id = #{id}
</update>
```

- [ ] **Step 4: 测试通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=ChangeServiceImplTest`
Expected: 3 tests pass

- [ ] **Step 5: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/person bory-hrm/src/test/java/com/bory/hrm/person \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeAssignmentController.java \
        bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeChangeController.java
git commit -m "feat(hrm): 任职与异动（审批执行双轨、JSON快照、PRIMARY唯一）"
```

---

### Task 10: 合同/附件/技能/班组（4 套 CRUD）

**Files:**
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/domain/`：`HrEmployeeContract.java`、`HrEmployeeAttachment.java`、`HrEmployeeSkill.java`、`HrEmployeeTeamAssignment.java`
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/mapper/`：四个 Mapper
- Create: `bory-hrm/src/main/java/com/bory/hrm/person/service/`：`IContractService`、`IAttachmentService`、`ISkillService`、`ITeamAssignmentService` + `impl/`
- Create: `bory-admin/src/main/java/com/bory/web/controller/hrm/HrmEmployeeContractController.java`、`HrmEmployeeAttachmentController.java`、`HrmEmployeeSkillController.java`、`HrmEmployeeTeamAssignmentController.java`
- Test: `bory-hrm/src/test/java/com/bory/hrm/person/service/SkillServiceImplTest.java`

**Interfaces:**
- Produces:
  - Contract：employment_id 必填且存在；contract_no 取号用 EMPLOYMENT 序列不合适——合同号规则：`HT + yyyyMM + 4位流水的服务端时间戳序号`，V1 简化 `"HT" + IdWorker.getIdStr()`（唯一即可，uk(company_id, contract_no) 兜底）
  - Skill：`verify(Long skillId, Long operatorId)` → verification_status=VERIFIED + verified_by/time
  - Attachment：仅元数据（file_name/file_path/file_size/file_extension/file_hash/security_level/attachment_type），上传走系统通用上传，V1 不深集成文件中心
  - TeamAssignment：production_team_id 仅逻辑引用生产班组主数据，不建 FK、不依赖 bory-mes

- [ ] **Step 1: 写失败测试**

```java
package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployeeSkill;
import com.bory.hrm.person.mapper.HrEmployeeSkillMapper;
import com.bory.hrm.support.HrmCompanyContext;

@ExtendWith(MockitoExtension.class)
class SkillServiceImplTest {

    @Mock HrEmployeeSkillMapper skillMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks SkillServiceImpl service;

    @Test
    void verify_shouldStampVerifier() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeSkill skill = new HrEmployeeSkill();
        skill.setId(5L); skill.setCompanyId(1L); skill.setVerificationStatus("PENDING");
        when(skillMapper.selectById(5L)).thenReturn(skill);
        service.verify(5L, 9L);
        verify(skillMapper).markVerified(5L, 9L);
    }

    @Test
    void verify_alreadyVerified_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeSkill skill = new HrEmployeeSkill();
        skill.setId(5L); skill.setCompanyId(1L); skill.setVerificationStatus("VERIFIED");
        when(skillMapper.selectById(5L)).thenReturn(skill);
        assertThrows(ServiceException.class, () -> service.verify(5L, 9L));
    }
}
```

- [ ] **Step 2: 确认失败 → Step 3: 实现**

四套 Service/Controller 标准 CRUD（同 Task 7 模式）；Skill 增加 verify 动作（权限 `hrm:employee-skill:verify`，Mapper 自定义 `markVerified`）；Controller 权限前缀：`hrm:employee-contract:*`、`hrm:employee-attachment:*`、`hrm:employee-skill:*`、`hrm:employee-team-assignment:*`。合同 expiry 提醒字段 `renewalRemindDays` 默认 30，仅存储，到期提醒查询 V1 不做定时推送（列表支持按 end_date 过滤）。

- [ ] **Step 4: 测试通过**

Run: `mvn -o -q -pl bory-hrm test -Dtest=SkillServiceImplTest && mvn -o -q -pl bory-admin -am compile`
Expected: 2 tests pass；全模块编译通过（14 个 Controller 就位）

- [ ] **Step 5: Commit**

```bash
git add bory-hrm/src/main/java/com/bory/hrm/person bory-hrm/src/test/java/com/bory/hrm/person \
        bory-admin/src/main/java/com/bory/web/controller/hrm
git commit -m "feat(hrm): 合同/附件/技能/班组 CRUD 与 14 个 Controller 齐套"
```

---

### Task 11: q312 菜单（组织人事部分）

**Files:**
- Create: `sql/migration/20261214_q312_hrm_menu.sql`

**Interfaces:**
- Produces: sys_menu 两棵目录的「人事管理」树（perm 前缀 `hrm:`，不含劳务 `hrm:labor-*`——劳务菜单由计划 B 追加到同文件）；admin 角色授权。菜单 id 全自增，**不得出现 3200–3399 固定 ID**。

- [ ] **Step 1: 写迁移文件**

结构：文件头（同 q310 规范）+ `SET NAMES utf8mb4;` + 幂等插入。核心模式（目录 + 菜单 + 按钮 + 授权）：

```sql
-- 顶层目录：人事管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '人事管理', 0, 60, 'hrm', NULL, 1, 0, 'M', '0', '0', 'hrm', 'user', 'admin', NOW(), 'HRM人事管理目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm');
SET @hrm_dir := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm' LIMIT 1);

-- 一级菜单（组织架构示例；其余 13 个菜单同模式，path/component/perms/order 见下表）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '组织架构', @hrm_dir, 1, 'organization', 'hrm/organization/index', 1, 0,
       'C', '0', '0', 'hrm:organization:list', 'tree', 'admin', NOW(), 'HRM组织架构'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:organization:list');
SET @org_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:organization:list' LIMIT 1);

-- 按钮（示例：query/add/edit/remove/move/status 六枚；perms 后缀按 §6 权限矩阵）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('组织', v.act_name), @org_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:organization:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:organization:add'
    UNION ALL SELECT '修改', 3, 'hrm:organization:edit'
    UNION ALL SELECT '删除', 4, 'hrm:organization:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- admin 角色授权（INSERT IGNORE 依赖 sys_role_menu 复合主键）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m
WHERE r.role_key = 'admin' AND (m.perms = 'hrm' OR m.perms LIKE 'hrm:%');
```

菜单清单（菜单名/order/path/component/perms 主体，按钮组按 §6 各动作）：组织架构(1/organization/hrm/organization/index)、职级管理(2/job-level/hrm/jobLevel/index)、岗位管理(3/position/hrm/position/index)、组织编制(4/org-position/hrm/orgPosition/index)、员工管理(5/employee/hrm/employee/index)、用工关系(6/employment/hrm/employment/index)、任职记录(7/assignment/hrm/assignment/index)、人事异动(8/change/hrm/change/index)、合同管理(9/contract/hrm/contract/index)、技能资格(10/skill/hrm/skill/index)、员工附件(11/attachment/hrm/attachment/index)、班组分配(12/team-assignment/hrm/teamAssignment/index)、工号序列(13/no-sequence/hrm/noSequence/index)、扩展资料(14/extension/hrm/extension/index)。按钮组：query/add/edit/remove 基础四枚 + 组织另有 move/status + 异动另有 approve/execute + 技能另有 verify + 序列仅 query/edit。

- [ ] **Step 2: 执行与核验**

```bash
docker exec -i mysql sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" aerps' \
  < sql/migration/20261214_q312_hrm_menu.sql
docker exec mysql sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" aerps -N -e "
SELECT COUNT(*) FROM sys_menu WHERE perms LIKE 'hrm%';
SELECT menu_name, menu_type FROM sys_menu WHERE perms='hrm' OR perms LIKE 'hrm:organization:%';
SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 3200 AND 3399 AND perms LIKE 'hrm%';"'
```

Expected: 总 perms 数 = 1 目录 + 14 菜单 + 按钮（4×12 + 2 + 2 + 1 + 0 = 53）≈ 68；固定区间冲突计数 = 0。

- [ ] **Step 3: 登记与提交**

```bash
./deploy/scripts/register-migration.sh sql/migration/20261214_q312_hrm_menu.sql "HRM菜单-组织人事部分"
git add sql/migration/20261214_q312_hrm_menu.sql
git commit -m "feat(hrm): q312 菜单种子 组织人事14菜单+按钮（perm幂等、自增ID）"
```

---

### Task 12: 前端 api/types + 组织架构页

**Files:**
- Create: `bory-ui/src/types/api/hrm.ts`
- Create: `bory-ui/src/api/hrm/organization.ts`（+ 其余 13 个 api 文件同模式，见 Step 3 清单）
- Create: `bory-ui/src/views/hrm/organization/index.vue`

**Interfaces:**
- Consumes: Task 4/8/9 的 REST 端点
- Produces: 其余页面（Task 13）依赖的类型与 api 函数名

- [ ] **Step 1: types/api/hrm.ts**

```ts
export interface HrmOrg {
  id: string
  parentId: string | null
  orgCode: string
  orgName: string
  orgType: string
  managerEmployeeId: string | null
  sortOrder: number
  effectiveStart: string
  effectiveEnd: string | null
  status: string
  children?: HrmOrg[]
}

export interface HrmOrgSaveDTO {
  id?: string
  parentId: string | null
  orgName: string
  orgType: string
  managerEmployeeId?: string | null
  sortOrder?: number
  effectiveStart: string
  effectiveEnd?: string | null
  structureVersion: number
}

export interface HrmEmployeeVo {
  id: string
  employeeNo: string
  employeeName: string
  personCategory: 'EMPLOYEE' | 'LABOR'
  gender: string | null
  birthday: string | null
  mobile: string | null
  email: string | null
  idType: string | null
  idNoMasked: string | null
  nationality: string | null
  employeeStatus: string
  remark: string | null
  createTime: string
}

// HrmEmployment / HrmAssignment / HrmChange / HrmContract / HrmSkill / HrmAttachment /
// HrmTeamAssignment / HrmExtension / HrmNoSequence 接口同模式定义（字段=DTO/VO 名驼峰化）
```

- [ ] **Step 2: api/hrm/organization.ts**

```ts
import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { HrmOrg, HrmOrgSaveDTO } from '@/types/api/hrm'

export function listOrg(query: Record<string, unknown>): Promise<TableDataInfo<HrmOrg[]>> {
  return request({ url: '/hrm/organization/list', method: 'get', params: query })
}

export function treeOrg(): Promise<AjaxResult<HrmOrg[]>> {
  return request({ url: '/hrm/organization/tree', method: 'get' })
}

export function getOrgVersion(): Promise<AjaxResult<number>> {
  return request({ url: '/hrm/organization/version', method: 'get' })
}

export function getOrg(id: string): Promise<AjaxResult<HrmOrg>> {
  return request({ url: '/hrm/organization/' + id, method: 'get' })
}

export function addOrgRoot(): Promise<AjaxResult<HrmOrg>> {
  return request({ url: '/hrm/organization/root', method: 'post' })
}

export function addOrg(data: HrmOrgSaveDTO): Promise<AjaxResult<HrmOrg>> {
  return request({ url: '/hrm/organization', method: 'post', data })
}

export function updateOrg(data: HrmOrgSaveDTO): Promise<AjaxResult> {
  return request({ url: '/hrm/organization', method: 'put', data })
}

export function moveOrg(data: { orgId: string; newParentId: string; structureVersion: number }): Promise<AjaxResult> {
  return request({ url: '/hrm/organization/move', method: 'put', data })
}

export function changeOrgStatus(data: { orgId: string; status: string }): Promise<AjaxResult> {
  return request({ url: '/hrm/organization/status', method: 'put', data })
}

export function delOrg(id: string): Promise<AjaxResult> {
  return request({ url: '/hrm/organization/' + id, method: 'delete' })
}
```

- [ ] **Step 3: 其余 13 个 api 文件（同模式）**

`employee.ts`（list/get/add/update/del + `getEmployeeDetail` 聚合详情）、`employeeExtension.ts`、`employment.ts`（+`endEmployment`）、`assignment.ts`、`change.ts`（+`approveChange`/`executeChange`）、`contract.ts`、`attachment.ts`、`skill.ts`（+`verifySkill`）、`teamAssignment.ts`、`noSequence.ts`、`jobLevel.ts`、`position.ts`、`orgPosition.ts`。命名规则：`listXxx/getXxx/addXxx/updateXxx/delXxx`，URL 与 Controller 一一对应。

- [ ] **Step 4: views/hrm/organization/index.vue**

页面逻辑要求（element-plus 树 + 右侧详情）：
- `onMounted`：`treeOrg()` 渲染树；`getOrgVersion()` 存 `structureVersion`
- 「建根」按钮仅在树为空时显示，调 `addOrgRoot()`
- 新建/编辑：dialog 表单（orgName/orgType/sortOrder/effectiveStart/effectiveEnd/managerEmployeeId），提交携带 `structureVersion`；成功后刷新树+版本
- 移动：dialog 选择目标父节点（树选择器排除自身子树），提交 `moveOrg`；版本冲突（后端 500 文案含"版本冲突"）→ ElMessage 提示刷新
- 启停/删除按钮按行状态显示；orgCode 只读展示
- 页面骨架照抄 `bory-ui/src/views/qms/` 任一列表页的 el-card + el-table 结构，删除/确认弹窗用 `ElMessageBox.confirm`

验收：`cd bory-ui && npm run build` 通过。

- [ ] **Step 5: Commit**

```bash
git add bory-ui/src/types/api/hrm.ts bory-ui/src/api/hrm bory-ui/src/views/hrm/organization
git commit -m "feat(hrm-ui): HRM api/types 与组织架构页"
```

---

### Task 13: 前端其余页面（13 个视图模块）

**Files:**
- Create: `bory-ui/src/views/hrm/jobLevel/index.vue`、`position/index.vue`、`orgPosition/index.vue`、`employee/index.vue`、`employee/detail.vue`、`employment/index.vue`、`assignment/index.vue`、`change/index.vue`、`contract/index.vue`、`skill/index.vue`、`attachment/index.vue`、`teamAssignment/index.vue`、`noSequence/index.vue`、`extension/index.vue`

**Interfaces:**
- Consumes: Task 12 的 api 函数与类型

- [ ] **Step 1: 列表页规格（全部照 organization 页骨架：查询区 + el-table + 分页 + 表单 dialog）**

| 页面 | 列 | 表单字段 | 特殊动作 |
|---|---|---|---|
| jobLevel | levelCode/levelName/levelRank/status | 同列 -status | — |
| position | positionCode/positionName/positionCategory/jobLevelId/status | 同列 | 职级下拉（jobLevel api） |
| orgPosition | orgId/positionId/approvedHeadcount/warningHeadcount/effectiveStart/effectiveEnd/status | 同列 | 组织/岗位下拉 |
| employee | employeeNo/employeeName/personCategory/gender/mobile/employeeStatus（**无账号列**） | employeeName/personCategory/gender/birthday/mobile/email/idType/idNo/nationality/remark | 详情跳 `employee/detail.vue?id=` |
| employment | employmentNo/employeeName/employmentType/sourceType/settlementPartyType/settlementPartyId/startDate/endDate/employmentStatus | 同列 + employeeId 选择 | 「结束用工」按钮（endDate+reason） |
| assignment | employeeName/orgId/positionId/assignmentType/startDate/endDate/assignmentStatus | 同列 | PRIMARY 冲突后端报错透传 |
| change | changeNo/employeeName/changeType/effectiveDate/approvalStatus/executeStatus | changeType/effectiveDate/reason/afterSnapshot(JSON 文本框，TRANSFER/PROMOTION/DEMOTION 时必填) | 「审批」「执行」按钮（执行结果 FAILED 弹 remark） |
| contract | contractNo/employeeId/employmentId/contractType/startDate/endDate/contractStatus | 同列 | — |
| skill | employeeId/skillCode/skillName/skillLevel/certificateNo/expiryDate/verificationStatus | 同列 | 「认证」按钮 |
| attachment | employeeId/attachmentType/fileName/filePath/securityLevel/uploadTime | employeeId/attachmentType/fileName/filePath/fileSize/fileExtension/securityLevel | 仅元数据录入 |
| teamAssignment | employeeId/employmentId/productionTeamId/assignmentType/startDate/endDate/assignmentStatus | 同列（productionTeamId 手输 ID，V1 不嵌生产班组选择器） | — |
| noSequence | numberType/numberPrefix/currentValue/numberWidth/status | numberPrefix/numberWidth/status（numberType 只读） | — |
| extension | employeeId/educationLevel/graduateSchool/major/emergencyContact/emergencyPhone | 同列 + bankAccountEncrypted/bankName | — |

- [ ] **Step 2: employee/detail.vue 聚合详情页签**

`getEmployee` + `getEmployeeDetail`；页签：扩展资料 / 任职 / 合同 / 技能 / 附件 / 班组（各页签内嵌对应 list api，按 employeeId 过滤；只读+快捷新增）。**不渲染任何账号页签/字段**。

- [ ] **Step 3: 构建验证**

Run: `cd bory-ui && npm run build`
Expected: 构建成功（vue-tsc 无类型错误）

- [ ] **Step 4: Commit**

```bash
git add bory-ui/src/views/hrm bory-ui/src/api/hrm
git commit -m "feat(hrm-ui): 人事域 13 个视图页面与聚合详情"
```

---

### Task 14: 计划 A 验收（构建门禁 + 数据库断言 + BE01 用例映射）

**Files:**
- Create: `docs/superpowers/plans/2026-12-14-hrm-a-acceptance.md`（验收记录）

- [ ] **Step 1: 全量构建门禁**

Run: `cd /Users/bennie.zou/Desktop/bory && mvn -o clean verify`
Expected: BUILD SUCCESS，全部模块测试绿（重点：bory-hrm 全部新增单测）

- [ ] **Step 2: 数据库断言**

```bash
docker exec mysql sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" aerps -N -e "
SELECT COUNT(*) AS hr_tables FROM information_schema.tables WHERE table_schema=\'aerps\' AND table_name LIKE \'hr\_%\';
SELECT COUNT(*) AS hrm_perms FROM sys_menu WHERE perms LIKE \'hrm%\';
SELECT COUNT(*) AS admin_grants FROM sys_role_menu rm JOIN sys_role r ON r.role_id=rm.role_id
  JOIN sys_menu m ON m.menu_id=rm.menu_id WHERE r.role_key=\'admin\' AND m.perms LIKE \'hrm%\';
SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=\'aerps\'
  AND table_name=\'hr_employee\' AND column_name IN (\'hire_date\',\'exit_date\',\'person_type\',\'user_id\');"'
```

Expected: hr_tables=17；hrm_perms≥60；admin_grants≥60；最后一项=0。

- [ ] **Step 3: BE01-IT 用例映射核对**

在验收记录中逐条登记（实现位置 → 测试方法）：BE01-IT-015 单根唯一（OrganizationServiceImplTest.createRoot_whenRootExists_shouldReject）、BE01-IT-016 闭包自反/传递（OrgClosureSupportTest）、BE01-IT-017 移动防环（move_whenTargetInsideSubtree_shouldReject）、BE01-IT-018 版本冲突（create_whenVersionStale_shouldReject）、BE01-IT-019 工号序列格式（HrmNoSequenceServiceTest）、BE01-IT-020 证件 HMAC 防重（EmployeeServiceImplTest.create_duplicateHmac）、BE01-IT-021 用工 E1~E4（EmploymentServiceImplTest）、BE01-IT-022 AGENCY 一致性（create_agencyWithoutProvider）、BE01-IT-023 期间重叠（create_overlappingPeriod）、BE01-IT-024 PRIMARY 唯一/异动执行（ChangeServiceImplTest）、BE01-IT-025 异动审批门禁（execute_whenNotApproved）、BE01-IT-026 快照必填失败留痕（execute_transferWithoutSnapshot）、BE01-IT-027 技能认证（SkillServiceImplTest）、BE01-IT-028 员工无账号列（hr_employee 断言 SQL = Step 2 第四项）。

- [ ] **Step 4: 运行时冒烟（人工，用户执行）**

启动后端（`mvn -o -pl bory-admin spring-boot:run`）与前端（`cd bory-ui && npm run dev`），按序走通：登录 admin → 人事管理菜单可见 → 建根 → 建子部门 → 移动 → 停用 → 员工建档（自动工号）→ 用工关系 → 任职 → 异动审批+执行 → 技能认证。记录结果到验收文件。

- [ ] **Step 5: Commit**

```bash
git add docs/superpowers/plans/2026-12-14-hrm-a-acceptance.md
git commit -m "docs(hrm): 计划A验收记录（构建门禁+数据库断言+BE01用例映射）"
```

---

## Self-Review 记录

- **Spec 覆盖（计划 A 范围）**：§3.1 模块依赖（Task 1）、§3.5 公司上下文（Task 3）、§4.1 组织 4 表（Task 2/4）、§4.2 人员 13 表（Task 2/5–10）、§5.1 组织规则（Task 4）、§5.2 工号（Task 5）、§5.3 人员/用工/任职/异动（Task 6/8/9）、§6 组织人事 14 Controller（Task 4/5/6/7/8/9/10）、§7 前端组织人事（Task 12/13）、§8 q310/q312（Task 2/11）、§9 验收（Task 14）。劳务域（§4.3/§4.4/§5.4–5.9、7 个劳务 Controller、q311/q313、Outbox）归计划 B/C。
- **跨任务依赖已显式化**：Task 4 delete 的任职校验在 Task 8 补入；Task 6 remove 的用工校验在 Task 8 补入；Task 8 supplier 的 ACTIVE provider 校验在计划 B 补入（类注释标注）。
- **命名一致性**：`HrmCompanyContext.getCompanyId()`、`HrmNoSequenceService.nextNo(String)`、`OrgClosureSupport.ClosureRow`、`IChangeService.execute(Long,Long)` 在定义任务与消费任务中签名一致。
- **占位符扫描**：无 TBD/TODO；Task 4/6 中被延期到 Task 8 的校验以明确步骤写入 Task 8，非悬空。
