-- ============================================================
-- GAD-09 行政事务管理 批次2A：行政服务 / 失物招领 建表（9 张表）
--   1. gad_service_category          行政服务分类
--   2. gad_service_item              行政服务项目
--   3. gad_service_item_requirement  行政服务项目材料及办理要求
--   4. gad_service_request           行政服务申请单
--   5. gad_service_request_line      行政服务申请明细
--   6. gad_service_handling_record   行政事务处理记录
--   7. gad_service_evaluation        行政服务评价
--   8. gad_lost_found_record         失物招领登记
--   9. gad_lost_found_claim          失物认领申请及处理记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次10-GAD-09行政事务管理.sql 保持一致（仅含批次2A表）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_lost_found_claim;
--   DROP TABLE IF EXISTS gad_lost_found_record;
--   DROP TABLE IF EXISTS gad_service_evaluation;
--   DROP TABLE IF EXISTS gad_service_handling_record;
--   DROP TABLE IF EXISTS gad_service_request_line;
--   DROP TABLE IF EXISTS gad_service_request;
--   DROP TABLE IF EXISTS gad_service_item_requirement;
--   DROP TABLE IF EXISTS gad_service_item;
--   DROP TABLE IF EXISTS gad_service_category;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 1. 行政服务分类
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_category (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    category_code       VARCHAR(64)  NOT NULL COMMENT '分类编码',
    category_name       VARCHAR(128) NOT NULL COMMENT '分类名称',
    parent_id           BIGINT       DEFAULT NULL COMMENT '上级分类ID',
    category_path       VARCHAR(1000) DEFAULT NULL COMMENT '分类路径',
    description         VARCHAR(1000) DEFAULT NULL COMMENT '分类说明',
    sort_order          INT          NOT NULL DEFAULT 0,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_category (company_id, category_code),
    KEY idx_gad_service_category_parent (company_id, parent_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政服务分类';

-- ---------------------------------------------------------
-- 2. 行政服务项目
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_item (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    service_code        VARCHAR(64)  NOT NULL COMMENT '服务项目编码',
    service_name        VARCHAR(128) NOT NULL COMMENT '服务项目名称',
    category_id         BIGINT       NOT NULL COMMENT '服务分类ID',
    service_description VARCHAR(2000) DEFAULT NULL COMMENT '服务说明',
    service_channel     VARCHAR(24)  NOT NULL DEFAULT 'INTERNAL'
                                    COMMENT 'INTERNAL/ONLINE/OFFLINE/BOTH',
    handling_department_id BIGINT    DEFAULT NULL COMMENT '负责部门ID',
    default_handler_id  BIGINT       DEFAULT NULL COMMENT '默认处理人HRM员工ID',
    expected_hours      DECIMAL(10,2) DEFAULT NULL COMMENT '参考处理时长（小时）',
    require_confirmation TINYINT    NOT NULL DEFAULT 1 COMMENT '是否需要申请人确认完成',
    require_review      TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要人工审核',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE',
    sort_order          INT          NOT NULL DEFAULT 0,
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_item (company_id, service_code),
    KEY idx_gad_service_item_category (company_id, category_id, status),
    KEY idx_gad_service_item_department (company_id, handling_department_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政服务项目';

-- ---------------------------------------------------------
-- 3. 行政服务项目材料及办理要求
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_item_requirement (
    id                  BIGINT       NOT NULL COMMENT '主键',
    service_item_id     BIGINT       NOT NULL COMMENT '服务项目ID',
    requirement_type    VARCHAR(24)  NOT NULL COMMENT 'MATERIAL/INFORMATION/CONDITION/OTHER',
    requirement_name    VARCHAR(128) NOT NULL COMMENT '要求名称',
    requirement_desc    VARCHAR(1000) DEFAULT NULL COMMENT '要求说明',
    is_required         TINYINT      NOT NULL DEFAULT 1 COMMENT '是否必需',
    sort_order          INT          NOT NULL DEFAULT 0,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_service_requirement (service_item_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政服务项目办理要求';

-- ---------------------------------------------------------
-- 4. 行政服务申请单
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_request (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '申请公司ID',
    site_id             BIGINT       DEFAULT NULL COMMENT '申请工厂/站点ID',
    request_no          VARCHAR(64)  NOT NULL COMMENT '申请单号',
    service_item_id     BIGINT       NOT NULL COMMENT '服务项目ID',
    service_code_snapshot VARCHAR(64) NOT NULL COMMENT '服务项目编码快照',
    service_name_snapshot VARCHAR(128) NOT NULL COMMENT '服务项目名称快照',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人HRM员工ID',
    applicant_name      VARCHAR(128) NOT NULL COMMENT '申请人姓名快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '申请部门ID',
    department_name     VARCHAR(128) DEFAULT NULL COMMENT '部门名称快照',
    contact_mobile      VARCHAR(64)  DEFAULT NULL COMMENT '联系电话',
    request_title       VARCHAR(255) NOT NULL COMMENT '申请标题',
    request_description VARCHAR(3000) DEFAULT NULL COMMENT '申请说明',
    priority            VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW/NORMAL/HIGH/URGENT',
    requested_at        DATETIME     NOT NULL COMMENT '申请时间',
    expected_complete_at DATETIME    DEFAULT NULL COMMENT '期望完成时间',
    location_id         BIGINT       DEFAULT NULL COMMENT '涉及地点md_location.id',
    location_snapshot   VARCHAR(500) DEFAULT NULL COMMENT '地点快照',
    request_status      VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/ACCEPTED/PROCESSING/WAITING_CONFIRM/COMPLETED/REJECTED/WITHDRAWN/CANCELLED',
    review_result       VARCHAR(24)  DEFAULT NULL COMMENT 'PENDING/APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '完成确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '完成确认时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '实际完成时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    version             INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_request_no (company_id, request_no),
    KEY idx_gad_service_request_applicant (company_id, applicant_id, request_status),
    KEY idx_gad_service_request_item (company_id, service_item_id, requested_at),
    KEY idx_gad_service_request_handler_query (company_id, request_status, priority, requested_at),
    KEY idx_gad_service_request_department (company_id, department_id, requested_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政服务申请单';

-- ---------------------------------------------------------
-- 5. 行政服务申请明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_request_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    request_id          BIGINT       NOT NULL COMMENT '申请单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    requirement_id      BIGINT       DEFAULT NULL COMMENT '服务要求ID',
    line_name           VARCHAR(128) NOT NULL COMMENT '申请项目名称',
    line_description    VARCHAR(1000) DEFAULT NULL COMMENT '明细说明',
    requested_quantity  DECIMAL(18,4) DEFAULT NULL COMMENT '申请数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '计量单位',
    line_status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACCEPTED/REJECTED/COMPLETED',
    result_description  VARCHAR(1000) DEFAULT NULL COMMENT '处理结果',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_request_line (request_id, line_no),
    KEY idx_gad_service_request_line_status (request_id, line_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政服务申请明细';

-- ---------------------------------------------------------
-- 6. 行政事务处理记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_handling_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    request_id          BIGINT       NOT NULL COMMENT '行政服务申请ID',
    handling_no         VARCHAR(64)  NOT NULL COMMENT '处理记录编号',
    handling_type       VARCHAR(24)  NOT NULL COMMENT 'ACCEPT/ASSIGN/TRANSFER/PROCESS/WAIT/COMPLETE/REOPEN',
    handler_id          BIGINT       DEFAULT NULL COMMENT '处理人HRM员工ID',
    handler_name        VARCHAR(128) DEFAULT NULL COMMENT '处理人姓名快照',
    handling_department_id BIGINT    DEFAULT NULL COMMENT '处理部门ID',
    previous_handler_id BIGINT      DEFAULT NULL COMMENT '原处理人',
    next_handler_id     BIGINT      DEFAULT NULL COMMENT '新处理人',
    handling_result     VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    handling_remark     VARCHAR(1000) DEFAULT NULL COMMENT '处理说明',
    handled_at          DATETIME     NOT NULL COMMENT '处理时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_handling_no (company_id, handling_no),
    KEY idx_gad_service_handling_request (request_id, handled_at),
    KEY idx_gad_service_handling_handler (company_id, handler_id, handled_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政事务处理记录';

-- ---------------------------------------------------------
-- 7. 行政服务评价
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_evaluation (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    request_id          BIGINT       NOT NULL COMMENT '行政服务申请ID',
    evaluator_id        BIGINT       NOT NULL COMMENT '评价人HRM员工ID',
    evaluator_name      VARCHAR(128) NOT NULL COMMENT '评价人姓名快照',
    service_score       TINYINT      NOT NULL COMMENT '服务评分',
    response_score      TINYINT      DEFAULT NULL COMMENT '响应评分',
    quality_score       TINYINT      DEFAULT NULL COMMENT '质量评分',
    evaluation_content  VARCHAR(2000) DEFAULT NULL COMMENT '评价内容',
    evaluated_at        DATETIME     NOT NULL COMMENT '评价时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_evaluation_request (request_id),
    KEY idx_gad_service_evaluation_company (company_id, evaluated_at, service_score)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政服务评价';

-- ---------------------------------------------------------
-- 18. 失物招领登记
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_lost_found_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       DEFAULT NULL COMMENT '工厂/站点ID',
    record_no           VARCHAR(64)  NOT NULL COMMENT '失物招领编号',
    record_type         VARCHAR(20)  NOT NULL COMMENT 'FOUND/LOST',
    item_category       VARCHAR(32)  NOT NULL COMMENT 'DOCUMENT/ELECTRONIC/PERSONAL_ITEM/KEY/OTHER',
    item_name           VARCHAR(128) NOT NULL COMMENT '物品名称',
    item_description    VARCHAR(2000) DEFAULT NULL COMMENT '物品特征描述',
    found_location_id   BIGINT       DEFAULT NULL COMMENT '发现地点md_location.id',
    found_location_snapshot VARCHAR(500) DEFAULT NULL COMMENT '地点快照',
    found_at            DATETIME     DEFAULT NULL COMMENT '发现时间',
    reported_by         BIGINT       NOT NULL COMMENT '登记人',
    owner_employee_id   BIGINT       DEFAULT NULL COMMENT '可能失主HRM员工ID',
    owner_name          VARCHAR(128) DEFAULT NULL COMMENT '可能失主姓名',
    storage_location_id BIGINT       DEFAULT NULL COMMENT '保管地点md_location.id',
    custodian_id        BIGINT       DEFAULT NULL COMMENT '保管人HRM员工ID',
    item_status         VARCHAR(24)  NOT NULL DEFAULT 'REGISTERED'
                                    COMMENT 'REGISTERED/STORED/CLAIM_PENDING/CLAIMED/RETURNED/TRANSFERRED/DESTROYED/CLOSED',
    storage_at          DATETIME     DEFAULT NULL COMMENT '入库保管时间',
    retention_until     DATE         DEFAULT NULL COMMENT '保管期限截止日期',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '物品照片附件关系ID',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_lost_found_no (company_id, record_no),
    KEY idx_gad_lost_found_status (company_id, item_status, found_at),
    KEY idx_gad_lost_found_owner (company_id, owner_employee_id, item_status),
    KEY idx_gad_lost_found_location (company_id, found_location_id, found_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD失物招领登记';

-- ---------------------------------------------------------
-- 19. 失物认领申请及处理记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_lost_found_claim (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    claim_no            VARCHAR(64)  NOT NULL COMMENT '认领编号',
    lost_found_id       BIGINT       NOT NULL COMMENT '失物招领记录ID',
    claimant_employee_id BIGINT      NOT NULL COMMENT '认领人HRM员工ID',
    claimant_name       VARCHAR(128) NOT NULL COMMENT '认领人姓名快照',
    claimant_department_id BIGINT    DEFAULT NULL COMMENT '认领人部门ID',
    claim_description   VARCHAR(2000) DEFAULT NULL COMMENT '认领依据及物品特征',
    identity_verified   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否完成身份核验',
    verification_by     BIGINT       DEFAULT NULL COMMENT '核验人',
    verification_at     DATETIME     DEFAULT NULL COMMENT '核验时间',
    claim_status        VARCHAR(24)  NOT NULL DEFAULT 'SUBMITTED'
                                    COMMENT 'SUBMITTED/VERIFIED/APPROVED/REJECTED/DELIVERED/CANCELLED',
    review_result       VARCHAR(24)  DEFAULT NULL COMMENT 'PENDING/APPROVED/REJECTED',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    delivered_by        BIGINT       DEFAULT NULL COMMENT '交付人',
    delivered_at        DATETIME     DEFAULT NULL COMMENT '实际交付时间',
    claimant_confirmed  TINYINT      NOT NULL DEFAULT 0 COMMENT '认领人是否确认领取',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_lost_found_claim_no (company_id, claim_no),
    KEY idx_gad_lost_found_claim_record (lost_found_id, claim_status),
    KEY idx_gad_lost_found_claim_employee (company_id, claimant_employee_id, claim_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD失物认领处理记录';

SELECT COUNT(*) AS tables_created
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN (
      'gad_service_category',
      'gad_service_item',
      'gad_service_item_requirement',
      'gad_service_request',
      'gad_service_request_line',
      'gad_service_handling_record',
      'gad_service_evaluation',
      'gad_lost_found_record',
      'gad_lost_found_claim'
  );
