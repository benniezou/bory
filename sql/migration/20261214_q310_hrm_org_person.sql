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

-- =====================================================================
-- 段 1：组织模块 4 表（源：V2026_12_14__hrm_org_structure.sql 第 14–85 行，DROP 段已剔除）
-- =====================================================================
-- 1. 组织主档
CREATE TABLE IF NOT EXISTS hr_org (
    id                  BIGINT       NOT NULL                COMMENT '组织ID，ASSIGN_ID',
    company_id          BIGINT       NOT NULL                COMMENT '公司ID，组织唯一归属维度',
    parent_id           BIGINT       DEFAULT NULL            COMMENT '父组织ID；NULL=公司根组织',
    org_code            VARCHAR(64)  NOT NULL                COMMENT '组织编码，创建后不可变更',
    org_name            VARCHAR(64)  NOT NULL                COMMENT '组织名称',
    org_type            VARCHAR(32)  NOT NULL                COMMENT '组织类型：COMPANY/FACTORY/DEPT/TEAM/WORKSHOP',
    manager_employee_id BIGINT       DEFAULT NULL            COMMENT '负责人员工ID（逻辑引用人员中心）',
    sort_order          INT          NOT NULL DEFAULT 0      COMMENT '同级排序',
    effective_start     DATE         NOT NULL                COMMENT '生效日期（含）',
    effective_end       DATE         DEFAULT NULL            COMMENT '失效日期（不含），NULL=长期有效',
    status              VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE，停用≠删除',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0'    COMMENT '0正常 2已删除（BORY 逻辑删除值）',
    create_by           BIGINT       DEFAULT NULL,
    create_time         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by           BIGINT       DEFAULT NULL,
    update_time         DATETIME     DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_hr_org_company_code (company_id, org_code),
    -- 该键本身几乎恒真，作用是给闭包表/自身的复合外键提供被引用索引（MySQL 8 要求）
    UNIQUE KEY uk_hr_org_company_id (company_id, id),
    KEY idx_hr_org_company_parent (company_id, parent_id),
    KEY idx_hr_org_company_status (company_id, status),
    CONSTRAINT fk_hr_org_parent FOREIGN KEY (company_id, parent_id)
        REFERENCES hr_org (company_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM组织主档';

-- 2. 组织闭包关系（含自身关系 depth=0），组合主键，无代理主键、无逻辑删除
CREATE TABLE IF NOT EXISTS hr_org_closure (
    ancestor_id   BIGINT   NOT NULL COMMENT '祖先组织ID',
    descendant_id BIGINT   NOT NULL COMMENT '后代组织ID',
    company_id    BIGINT   NOT NULL COMMENT '公司ID',
    depth         INT      NOT NULL COMMENT '层级距离，自身为0',
    create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (ancestor_id, descendant_id),
    KEY idx_hr_org_closure_descendant (company_id, descendant_id),
    KEY idx_hr_org_closure_ancestor (company_id, ancestor_id),
    CONSTRAINT fk_hr_org_closure_ancestor FOREIGN KEY (company_id, ancestor_id)
        REFERENCES hr_org (company_id, id),
    CONSTRAINT fk_hr_org_closure_descendant FOREIGN KEY (company_id, descendant_id)
        REFERENCES hr_org (company_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM组织闭包关系';

-- 3. 公司级结构锁 + 结构版本 + 根组织登记（一表三职责）
CREATE TABLE IF NOT EXISTS hr_org_structure_lock (
    company_id   BIGINT   NOT NULL                COMMENT '公司ID，一行一公司',
    version      BIGINT   NOT NULL DEFAULT 1      COMMENT '组织结构版本，每次结构变更+1',
    root_org_id  BIGINT   DEFAULT NULL            COMMENT '本公司唯一根组织；NULL=尚未建立根',
    update_by    BIGINT   DEFAULT NULL            COMMENT '最后操作人',
    update_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (company_id),
    KEY idx_hr_org_lock_root (root_org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM组织结构锁、版本与根组织登记';

-- 4. 组织变更审计（只追加，无 del_flag）
CREATE TABLE IF NOT EXISTS hr_org_change_log (
    id              BIGINT       NOT NULL COMMENT '日志ID，ASSIGN_ID',
    company_id      BIGINT       NOT NULL COMMENT '公司ID',
    org_id          BIGINT       NOT NULL COMMENT '被操作组织ID',
    change_type     VARCHAR(32)  NOT NULL COMMENT 'CREATE_ROOT/CREATE/MOVE/UPDATE/STATUS/DELETE',
    before_snapshot JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot  JSON         DEFAULT NULL COMMENT '变更后快照',
    reason          VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
    operator_id     BIGINT       DEFAULT NULL COMMENT '操作人',
    trace_id        VARCHAR(64)  DEFAULT NULL COMMENT '链路追踪ID',
    operate_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_hr_org_log_org (company_id, org_id, operate_time),
    KEY idx_hr_org_log_company_time (company_id, operate_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM组织变更审计日志';

-- =====================================================================
-- 段 2：人员/岗位 9 张原样表（源：V2026_12_14__hrm_hr01_all_tables.sql，补分号与表注释）
-- =====================================================================
CREATE TABLE IF NOT EXISTS hr_job_level (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    level_code VARCHAR(32) NOT NULL,
    level_name VARCHAR(100) NOT NULL,
    level_rank INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_job_level (company_id, level_code),
    KEY idx_level_rank (company_id, level_rank)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM职级';

CREATE TABLE IF NOT EXISTS hr_position (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    position_code VARCHAR(32) NOT NULL,
    position_name VARCHAR(100) NOT NULL,
    position_category VARCHAR(30) DEFAULT NULL,
    job_level_id BIGINT DEFAULT NULL,
    parent_position_id BIGINT DEFAULT NULL,
    description VARCHAR(1000) DEFAULT NULL,
    qualification_required TINYINT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_position_code (company_id, position_code),
    KEY idx_position_level (job_level_id),
    KEY idx_position_parent (parent_position_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM岗位';

CREATE TABLE IF NOT EXISTS hr_org_position (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    org_id BIGINT NOT NULL,
    position_id BIGINT NOT NULL,
    approved_headcount INT NOT NULL DEFAULT 0,
    warning_headcount INT DEFAULT NULL,
    effective_start DATE NOT NULL,
    effective_end DATE DEFAULT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_org_position (org_id, position_id, effective_start),
    KEY idx_org_position (company_id, org_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM组织岗位编制';

CREATE TABLE IF NOT EXISTS hr_employee_no_sequence (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    number_type VARCHAR(20) NOT NULL COMMENT 'EMPLOYEE/LABOR/EMPLOYMENT',
    number_prefix VARCHAR(10) NOT NULL,
    current_value BIGINT NOT NULL DEFAULT 0,
    number_width INT NOT NULL DEFAULT 6,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_sequence (company_id, number_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM工号序列';

CREATE TABLE IF NOT EXISTS hr_employee_extension (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    education_level VARCHAR(30) DEFAULT NULL,
    graduate_school VARCHAR(200) DEFAULT NULL,
    major VARCHAR(100) DEFAULT NULL,
    address VARCHAR(500) DEFAULT NULL,
    emergency_contact VARCHAR(100) DEFAULT NULL,
    emergency_phone VARCHAR(30) DEFAULT NULL,
    bank_account_encrypted VARCHAR(512) DEFAULT NULL,
    bank_name VARCHAR(100) DEFAULT NULL,
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_extension (employee_id),
    KEY idx_extension_company (company_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM员工扩展信息';

CREATE TABLE IF NOT EXISTS hr_employee_contract (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    contract_no VARCHAR(64) NOT NULL,
    employee_id BIGINT NOT NULL,
    employment_id BIGINT NOT NULL,
    contract_type VARCHAR(30) NOT NULL,
    signing_party_type VARCHAR(20) NOT NULL,
    signing_party_id BIGINT DEFAULT NULL,
    start_date DATE NOT NULL,
    end_date DATE DEFAULT NULL,
    signed_date DATE DEFAULT NULL,
    contract_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    renewal_remind_days INT DEFAULT 30,
    attachment_id BIGINT DEFAULT NULL,
    termination_date DATE DEFAULT NULL,
    termination_reason VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_contract_no (company_id, contract_no),
    KEY idx_contract_employee (employee_id, contract_status),
    KEY idx_contract_employment (employment_id),
    KEY idx_contract_expire (company_id, end_date, contract_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM劳动合同';

CREATE TABLE IF NOT EXISTS hr_employee_attachment (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    employment_id BIGINT DEFAULT NULL,
    attachment_type VARCHAR(30) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(1000) NOT NULL,
    file_size BIGINT DEFAULT NULL,
    file_extension VARCHAR(20) DEFAULT NULL,
    file_hash VARCHAR(128) DEFAULT NULL,
    security_level VARCHAR(20) NOT NULL DEFAULT 'PRIVATE',
    upload_by BIGINT DEFAULT NULL,
    upload_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_attachment_employee (company_id, employee_id),
    KEY idx_attachment_type (employee_id, attachment_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM员工附件';

CREATE TABLE IF NOT EXISTS hr_employee_skill (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    skill_code VARCHAR(32) NOT NULL,
    skill_name VARCHAR(100) NOT NULL,
    skill_level VARCHAR(20) DEFAULT NULL,
    certificate_no VARCHAR(100) DEFAULT NULL,
    issue_date DATE DEFAULT NULL,
    expiry_date DATE DEFAULT NULL,
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    verified_by BIGINT DEFAULT NULL,
    verified_time DATETIME DEFAULT NULL,
    skill_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_skill_employee (company_id, employee_id),
    KEY idx_skill_code (company_id, skill_code),
    KEY idx_skill_expiry (expiry_date, skill_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM员工技能';

CREATE TABLE IF NOT EXISTS hr_employee_team_assignment (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    employment_id BIGINT NOT NULL,
    production_team_id BIGINT NOT NULL
        COMMENT '生产模块班组ID',
    assignment_type VARCHAR(20) NOT NULL DEFAULT 'PRIMARY',
    start_date DATE NOT NULL,
    end_date DATE DEFAULT NULL,
    assignment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    source_type VARCHAR(20) NOT NULL DEFAULT 'HRM',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_team_employee (production_team_id, employee_id),
    KEY idx_team_period (employee_id, start_date, end_date),
    KEY idx_team_status (company_id, assignment_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM班组派工';

-- =====================================================================
-- 段 3：4 张冻结修订表（hr_employee / hr_employment / hr_employee_assignment / hr_employee_change）
--   不照抄生成包旧版；以 spec §4.2 冻结口径为准
-- =====================================================================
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
