-- ============================================================
-- GAD-08 车辆管理 批次3A：车辆合同 / 驾驶员 / 资格证照 / 车辆证照 / 保险 / 年检 / 日常检查 建表（7 张表）
--   1. gad_vehicle_contract             车辆租赁/外包合同关联
--   2. gad_vehicle_driver               驾驶员/操作人员档案
--   3. gad_vehicle_driver_qualification 驾驶/操作资格证照
--   4. gad_vehicle_document             车辆证照及其他档案
--   5. gad_vehicle_insurance            车辆保险记录
--   6. gad_vehicle_inspection           车辆年检/定期检验记录
--   7. gad_vehicle_check_record         车辆日常安全检查记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次09-GAD-08车辆管理.sql 保持一致（仅含批次3A的 7 张表；
-- 既有 gad_vehicle / gad_vehicle_category / gad_vehicle_status_history 不在本文件内）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_vehicle_check_record;
--   DROP TABLE IF EXISTS gad_vehicle_inspection;
--   DROP TABLE IF EXISTS gad_vehicle_insurance;
--   DROP TABLE IF EXISTS gad_vehicle_document;
--   DROP TABLE IF EXISTS gad_vehicle_driver_qualification;
--   DROP TABLE IF EXISTS gad_vehicle_driver;
--   DROP TABLE IF EXISTS gad_vehicle_contract;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 3. 车辆租赁/外包合同关联
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_contract (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    contract_type       VARCHAR(24)  NOT NULL COMMENT 'LEASE/OUTSOURCE/OTHER',
    contract_no         VARCHAR(64)  NOT NULL COMMENT '合同编号',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    supplier_name       VARCHAR(128) DEFAULT NULL COMMENT '供应商名称快照',
    start_date          DATE         NOT NULL COMMENT '合同开始日期',
    end_date            DATE         DEFAULT NULL COMMENT '合同结束日期',
    settlement_method   VARCHAR(24)  DEFAULT NULL COMMENT 'MONTHLY/DAILY/TRIP/FIXED/OTHER',
    contract_amount     DECIMAL(18,2) DEFAULT NULL COMMENT '合同金额',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    contract_status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'DRAFT/ACTIVE/EXPIRED/TERMINATED',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '合同附件关系ID',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_contract (company_id, contract_no),
    KEY idx_gad_vehicle_contract_vehicle (vehicle_id, contract_status),
    KEY idx_gad_vehicle_contract_supplier (supplier_id, start_date, end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆租赁及外包合同';

-- ---------------------------------------------------------
-- 5. 驾驶员/操作人员档案
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_driver (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    site_id             BIGINT       NOT NULL COMMENT '所属工厂/站点ID',
    employee_id         BIGINT       NOT NULL COMMENT 'HRM员工ID',
    employee_name       VARCHAR(128) NOT NULL COMMENT '员工姓名快照',
    employee_no         VARCHAR(64)  DEFAULT NULL COMMENT '员工工号快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '部门ID快照',
    driver_type         VARCHAR(24)  NOT NULL COMMENT 'DRIVER/FORKLIFT_OPERATOR/BOTH',
    mobile              VARCHAR(64)  DEFAULT NULL COMMENT '联系电话',
    driver_status       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/SUSPENDED/INACTIVE',
    qualification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/QUALIFIED/EXPIRED/UNQUALIFIED',
    effective_from      DATE         DEFAULT NULL COMMENT '可驾驶/操作起始日期',
    effective_to        DATE         DEFAULT NULL COMMENT '可驾驶/操作截止日期',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_driver_employee (company_id, employee_id),
    KEY idx_gad_vehicle_driver_site (company_id, site_id, driver_status),
    KEY idx_gad_vehicle_driver_qualification (company_id, qualification_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆驾驶员及操作人员档案';

-- ---------------------------------------------------------
-- 6. 驾驶/操作资格证照
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_driver_qualification (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    driver_id           BIGINT       NOT NULL COMMENT '驾驶员/操作人员档案ID',
    qualification_type  VARCHAR(32)  NOT NULL COMMENT 'DRIVING_LICENSE/FORKLIFT_CERT/OTHER',
    qualification_no    VARCHAR(128) NOT NULL COMMENT '证照编号',
    qualification_level VARCHAR(64)  DEFAULT NULL COMMENT '准驾车型/资格等级',
    issuing_authority   VARCHAR(128) DEFAULT NULL COMMENT '发证机关',
    issue_date          DATE         DEFAULT NULL COMMENT '发证日期',
    expiry_date         DATE         DEFAULT NULL COMMENT '有效期截止日期',
    qualification_status VARCHAR(20) NOT NULL DEFAULT 'VALID' COMMENT 'VALID/EXPIRED/REVOKED/SUSPENDED',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '证照附件关系ID',
    verified_by         BIGINT       DEFAULT NULL COMMENT '核验人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '核验时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_qualification_no (company_id, qualification_type, qualification_no),
    KEY idx_gad_vehicle_qualification_driver (driver_id, qualification_status),
    KEY idx_gad_vehicle_qualification_expiry (company_id, expiry_date, qualification_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD驾驶员及车辆操作人员资格证照';

-- ---------------------------------------------------------
-- 7. 车辆证照及其他档案
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_document (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    document_type       VARCHAR(32)  NOT NULL COMMENT 'REGISTRATION/PERMIT/OPERATION_CERT/OTHER',
    document_no         VARCHAR(128) DEFAULT NULL COMMENT '证照编号',
    document_name       VARCHAR(128) NOT NULL COMMENT '证照名称',
    issuing_authority   VARCHAR(128) DEFAULT NULL COMMENT '签发机构',
    issue_date          DATE         DEFAULT NULL COMMENT '签发日期',
    expiry_date         DATE         DEFAULT NULL COMMENT '有效期截止日期',
    document_status     VARCHAR(20)  NOT NULL DEFAULT 'VALID' COMMENT 'VALID/EXPIRED/REVOKED',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '附件关系ID',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_vehicle_document_vehicle (vehicle_id, document_type),
    KEY idx_gad_vehicle_document_expiry (company_id, expiry_date, document_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆证照档案';

-- ---------------------------------------------------------
-- 8. 车辆保险记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_insurance (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    insurance_type      VARCHAR(32)  NOT NULL COMMENT 'COMPULSORY/COMMERCIAL/THIRD_PARTY/OTHER',
    insurance_company   VARCHAR(128) NOT NULL COMMENT '保险公司',
    policy_no           VARCHAR(128) NOT NULL COMMENT '保单号',
    insured_amount      DECIMAL(18,2) DEFAULT NULL COMMENT '保险金额',
    premium_amount      DECIMAL(18,2) DEFAULT NULL COMMENT '保费',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    effective_from      DATE         NOT NULL COMMENT '保险开始日期',
    effective_to        DATE         NOT NULL COMMENT '保险结束日期',
    insurance_status    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/EXPIRED/CANCELLED',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '保单附件关系ID',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_insurance_policy (company_id, policy_no),
    KEY idx_gad_vehicle_insurance_expiry (company_id, vehicle_id, effective_to, insurance_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆保险记录';

-- ---------------------------------------------------------
-- 9. 车辆年检/定期检验记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_inspection (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    inspection_type     VARCHAR(32)  NOT NULL COMMENT 'ANNUAL/SAFETY/EMISSION/SPECIAL/OTHER',
    inspection_date     DATE         NOT NULL COMMENT '检验日期',
    next_inspection_date DATE        DEFAULT NULL COMMENT '下次检验日期',
    inspection_org      VARCHAR(128) DEFAULT NULL COMMENT '检验机构',
    inspection_result   VARCHAR(24)  NOT NULL COMMENT 'PASS/FAIL/CONDITIONAL',
    inspection_fee      DECIMAL(18,2) DEFAULT NULL COMMENT '检验费用',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    defect_description  VARCHAR(2000) DEFAULT NULL COMMENT '问题描述',
    rectification_status VARCHAR(20) NOT NULL DEFAULT 'NOT_REQUIRED'
                                    COMMENT 'NOT_REQUIRED/PENDING/COMPLETED',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '检验报告附件关系ID',
    operator_id         BIGINT       NOT NULL COMMENT '登记人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_vehicle_inspection_vehicle (vehicle_id, inspection_date),
    KEY idx_gad_vehicle_inspection_next (company_id, next_inspection_date, inspection_result)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆年检及定期检验记录';

-- ---------------------------------------------------------
-- 10. 车辆日常安全检查记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_check_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    check_no            VARCHAR(64)  NOT NULL COMMENT '检查编号',
    check_type          VARCHAR(24)  NOT NULL COMMENT 'PRE_USE/DAILY/PERIODIC/RETURN/OTHER',
    check_at            DATETIME     NOT NULL COMMENT '检查时间',
    checker_id          BIGINT       NOT NULL COMMENT '检查人HRM员工ID',
    checker_name        VARCHAR(128) NOT NULL COMMENT '检查人姓名快照',
    mileage_reading     DECIMAL(18,2) DEFAULT NULL COMMENT '检查时里程',
    operating_hours     DECIMAL(18,2) DEFAULT NULL COMMENT '检查时运行小时',
    check_result        VARCHAR(24)  NOT NULL COMMENT 'PASS/FAIL/CONDITIONAL',
    defect_count        INT          NOT NULL DEFAULT 0 COMMENT '异常项数量',
    vehicle_restricted  TINYINT      NOT NULL DEFAULT 0 COMMENT '是否限制继续使用',
    remark              VARCHAR(2000) DEFAULT NULL,
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '复核人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_check_no (company_id, check_no),
    KEY idx_gad_vehicle_check_vehicle (vehicle_id, check_at),
    KEY idx_gad_vehicle_check_result (company_id, check_result, check_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆日常安全检查记录';

SELECT COUNT(*) AS tables_created
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN (
      'gad_vehicle_contract',
      'gad_vehicle_driver',
      'gad_vehicle_driver_qualification',
      'gad_vehicle_document',
      'gad_vehicle_insurance',
      'gad_vehicle_inspection',
      'gad_vehicle_check_record'
  );
