-- ============================================================
-- GAD-09 行政事务管理 批次2B：邮件快递 / 印章用印 / 行政巡检 / 事务历史与附件 建表（12 张表）
--   1. gad_mail_register               邮件快递收发登记
--   2. gad_mail_handover               邮件快递交接记录
--   3. gad_seal                        印章档案
--   4. gad_seal_application            用印申请
--   5. gad_seal_usage_record           实际用印记录
--   6. gad_admin_inspection_plan       行政巡检计划
--   7. gad_admin_inspection_item       行政巡检项目
--   8. gad_admin_inspection_record     行政巡检记录
--   9. gad_admin_inspection_result     行政巡检结果明细
--  10. gad_admin_inspection_rectification 行政巡检整改记录
--  11. gad_admin_affair_history       行政事务业务历史
--  12. gad_admin_affair_file          行政事务附件关联
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次10-GAD-09行政事务管理.sql 保持一致（仅含批次2B表；
-- 原文第 8-17、20-21 节，此处按批次内顺序重编号 1-12）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_admin_affair_file;
--   DROP TABLE IF EXISTS gad_admin_affair_history;
--   DROP TABLE IF EXISTS gad_admin_inspection_rectification;
--   DROP TABLE IF EXISTS gad_admin_inspection_result;
--   DROP TABLE IF EXISTS gad_admin_inspection_record;
--   DROP TABLE IF EXISTS gad_admin_inspection_item;
--   DROP TABLE IF EXISTS gad_admin_inspection_plan;
--   DROP TABLE IF EXISTS gad_seal_usage_record;
--   DROP TABLE IF EXISTS gad_seal_application;
--   DROP TABLE IF EXISTS gad_seal;
--   DROP TABLE IF EXISTS gad_mail_handover;
--   DROP TABLE IF EXISTS gad_mail_register;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 1. 邮件快递收发登记（原文 8）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_mail_register (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       DEFAULT NULL COMMENT '工厂/站点ID',
    mail_no             VARCHAR(64)  NOT NULL COMMENT '邮件快递登记编号',
    mail_type           VARCHAR(24)  NOT NULL COMMENT 'INCOMING/OUTGOING/INTERNAL',
    mail_category       VARCHAR(24)  NOT NULL DEFAULT 'PARCEL' COMMENT 'LETTER/PARCEL/DOCUMENT/OTHER',
    tracking_no         VARCHAR(128) DEFAULT NULL COMMENT '快递单号',
    courier_company     VARCHAR(128) DEFAULT NULL COMMENT '快递公司',
    sender_name         VARCHAR(128) DEFAULT NULL COMMENT '寄件人',
    sender_company      VARCHAR(128) DEFAULT NULL COMMENT '寄件单位',
    sender_contact      VARCHAR(64)  DEFAULT NULL COMMENT '寄件人联系方式',
    recipient_employee_id BIGINT     DEFAULT NULL COMMENT '收件员工HRM ID',
    recipient_name      VARCHAR(128) NOT NULL COMMENT '收件人姓名快照',
    recipient_department_id BIGINT   DEFAULT NULL COMMENT '收件部门ID',
    recipient_mobile    VARCHAR(64)  DEFAULT NULL COMMENT '收件联系电话',
    received_location_id BIGINT      DEFAULT NULL COMMENT '收件地点md_location.id',
    received_at         DATETIME     DEFAULT NULL COMMENT '实际收件时间',
    sent_at             DATETIME     DEFAULT NULL COMMENT '寄件时间',
    mail_description    VARCHAR(1000) DEFAULT NULL COMMENT '邮件物品说明',
    mail_quantity       INT          NOT NULL DEFAULT 1 COMMENT '件数',
    mail_status         VARCHAR(24)  NOT NULL DEFAULT 'REGISTERED'
                                    COMMENT 'REGISTERED/RECEIVED/NOTIFIED/PICKED_UP/DELIVERED/RETURNED/CANCELLED',
    notified_at         DATETIME     DEFAULT NULL COMMENT '通知时间',
    picked_up_at        DATETIME     DEFAULT NULL COMMENT '领取时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    registered_by       BIGINT       NOT NULL COMMENT '登记人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_mail_no (company_id, mail_no),
    KEY idx_gad_mail_tracking (company_id, tracking_no),
    KEY idx_gad_mail_recipient (company_id, recipient_employee_id, mail_status),
    KEY idx_gad_mail_date (company_id, mail_type, received_at, sent_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD邮件快递收发登记';

-- ---------------------------------------------------------
-- 2. 邮件快递交接记录（原文 9）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_mail_handover (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    mail_id             BIGINT       NOT NULL COMMENT '邮件快递登记ID',
    handover_type       VARCHAR(24)  NOT NULL COMMENT 'RECEIVE/TRANSFER/DELIVER/RETURN',
    from_person_id      BIGINT       DEFAULT NULL COMMENT '交出人',
    from_person_name    VARCHAR(128) DEFAULT NULL COMMENT '交出人姓名快照',
    to_person_id        BIGINT       DEFAULT NULL COMMENT '接收人',
    to_person_name      VARCHAR(128) DEFAULT NULL COMMENT '接收人姓名快照',
    handover_at         DATETIME     NOT NULL COMMENT '交接时间',
    handover_location_id BIGINT      DEFAULT NULL COMMENT '交接地点md_location.id',
    signature_file_relation_id BIGINT DEFAULT NULL COMMENT '签收凭证附件关系ID',
    handover_remark     VARCHAR(1000) DEFAULT NULL COMMENT '交接说明',
    recorded_by         BIGINT       NOT NULL COMMENT '登记人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_mail_handover_mail (mail_id, handover_at),
    KEY idx_gad_mail_handover_person (company_id, to_person_id, handover_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD邮件快递交接记录';

-- ---------------------------------------------------------
-- 3. 印章档案（原文 10）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_seal (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    seal_code           VARCHAR(64)  NOT NULL COMMENT '印章编码',
    seal_name           VARCHAR(128) NOT NULL COMMENT '印章名称',
    seal_type           VARCHAR(32)  NOT NULL COMMENT 'COMPANY/CONTRACT/FINANCE/LEGAL/DEPARTMENT/OTHER',
    seal_number         VARCHAR(128) DEFAULT NULL COMMENT '印章编号/备案号',
    applicable_scope    VARCHAR(1000) DEFAULT NULL COMMENT '适用范围',
    custodian_employee_id BIGINT     NOT NULL COMMENT '保管人HRM员工ID',
    custodian_name      VARCHAR(128) NOT NULL COMMENT '保管人姓名快照',
    storage_location_id BIGINT       DEFAULT NULL COMMENT '保管地点md_location.id',
    enabled_date        DATE         DEFAULT NULL COMMENT '启用日期',
    disabled_date       DATE         DEFAULT NULL COMMENT '停用日期',
    seal_status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'DRAFT/ACTIVE/SUSPENDED/LOST/DESTROYED/CLOSED',
    image_file_relation_id BIGINT    DEFAULT NULL COMMENT '印章影像附件关系ID',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_seal_code (company_id, seal_code),
    KEY idx_gad_seal_custodian (company_id, custodian_employee_id, seal_status),
    KEY idx_gad_seal_type (company_id, seal_type, seal_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD印章档案';

-- ---------------------------------------------------------
-- 4. 用印申请（原文 11）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_seal_application (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '申请公司ID',
    seal_application_no VARCHAR(64)  NOT NULL COMMENT '用印申请编号',
    seal_id             BIGINT       NOT NULL COMMENT '印章ID',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人HRM员工ID',
    applicant_name      VARCHAR(128) NOT NULL COMMENT '申请人姓名快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '申请部门ID',
    document_title      VARCHAR(255) NOT NULL COMMENT '用印文件名称',
    document_type       VARCHAR(32)  DEFAULT NULL COMMENT 'CONTRACT/AGREEMENT/LETTER/CERTIFICATE/OTHER',
    document_count      INT          NOT NULL DEFAULT 1 COMMENT '用印份数',
    seal_count          INT          NOT NULL DEFAULT 1 COMMENT '盖章次数',
    usage_purpose       VARCHAR(2000) NOT NULL COMMENT '用印用途',
    external_party      VARCHAR(255) DEFAULT NULL COMMENT '外部单位/对象',
    expected_use_at     DATETIME     DEFAULT NULL COMMENT '预计用印时间',
    application_status  VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED/RETURNED/USED/CANCELLED',
    review_result       VARCHAR(24)  DEFAULT NULL COMMENT 'PENDING/APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    applicant_confirmed_at DATETIME  DEFAULT NULL COMMENT '申请人确认时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_seal_application_no (company_id, seal_application_no),
    KEY idx_gad_seal_application_seal (company_id, seal_id, application_status),
    KEY idx_gad_seal_application_applicant (company_id, applicant_id, application_status),
    KEY idx_gad_seal_application_date (company_id, expected_use_at, application_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD用印申请';

-- ---------------------------------------------------------
-- 5. 实际用印记录（原文 12）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_seal_usage_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    usage_no            VARCHAR(64)  NOT NULL COMMENT '用印记录编号',
    application_id      BIGINT       NOT NULL COMMENT '用印申请ID',
    seal_id             BIGINT       NOT NULL COMMENT '印章ID',
    document_title      VARCHAR(255) NOT NULL COMMENT '文件名称快照',
    actual_document_count INT        NOT NULL DEFAULT 1 COMMENT '实际用印份数',
    actual_seal_count   INT          NOT NULL DEFAULT 1 COMMENT '实际盖章次数',
    used_by             BIGINT       NOT NULL COMMENT '实际用印操作人',
    witnessed_by        BIGINT       DEFAULT NULL COMMENT '现场见证人/复核人',
    used_at             DATETIME     NOT NULL COMMENT '实际用印时间',
    usage_location_id   BIGINT       DEFAULT NULL COMMENT '用印地点md_location.id',
    document_file_relation_id BIGINT DEFAULT NULL COMMENT '用印文件附件关系ID',
    usage_result        VARCHAR(24)  NOT NULL DEFAULT 'COMPLETED' COMMENT 'COMPLETED/VOID/ABNORMAL',
    usage_remark        VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_seal_usage_no (company_id, usage_no),
    KEY idx_gad_seal_usage_application (application_id),
    KEY idx_gad_seal_usage_seal (company_id, seal_id, used_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD实际用印记录';

-- ---------------------------------------------------------
-- 6. 行政巡检计划（原文 13）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_admin_inspection_plan (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       DEFAULT NULL COMMENT '工厂/站点ID',
    plan_code           VARCHAR(64)  NOT NULL COMMENT '巡检计划编码',
    plan_name           VARCHAR(128) NOT NULL COMMENT '巡检计划名称',
    inspection_type     VARCHAR(32)  NOT NULL COMMENT 'OFFICE_ENVIRONMENT/CLEANLINESS/SAFETY/PUBLIC_AREA/OTHER',
    location_id         BIGINT       DEFAULT NULL COMMENT '巡检地点md_location.id',
    frequency_type      VARCHAR(24)  NOT NULL DEFAULT 'AD_HOC' COMMENT 'DAILY/WEEKLY/MONTHLY/QUARTERLY/AD_HOC',
    responsible_department_id BIGINT DEFAULT NULL COMMENT '责任部门ID',
    responsible_employee_id BIGINT  DEFAULT NULL COMMENT '责任人HRM员工ID',
    effective_from      DATE         DEFAULT NULL COMMENT '生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日期',
    plan_status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'DRAFT/ACTIVE/SUSPENDED/CLOSED',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_admin_inspection_plan (company_id, plan_code),
    KEY idx_gad_admin_inspection_plan_location (company_id, location_id, plan_status),
    KEY idx_gad_admin_inspection_plan_owner (company_id, responsible_employee_id, plan_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政巡检计划';

-- ---------------------------------------------------------
-- 7. 行政巡检项目（原文 14）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_admin_inspection_item (
    id                  BIGINT       NOT NULL COMMENT '主键',
    plan_id             BIGINT       NOT NULL COMMENT '巡检计划ID',
    item_code           VARCHAR(64)  NOT NULL COMMENT '检查项目编码',
    item_name           VARCHAR(128) NOT NULL COMMENT '检查项目名称',
    item_description    VARCHAR(1000) DEFAULT NULL COMMENT '检查要求',
    result_type         VARCHAR(24)  NOT NULL DEFAULT 'PASS_FAIL' COMMENT 'PASS_FAIL/YES_NO/NUMBER/TEXT',
    required_flag       TINYINT      NOT NULL DEFAULT 1 COMMENT '是否必检',
    failure_severity    VARCHAR(20)  DEFAULT NULL COMMENT 'LOW/NORMAL/HIGH/CRITICAL',
    sort_order          INT          NOT NULL DEFAULT 0,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_admin_inspection_item (plan_id, item_code),
    KEY idx_gad_admin_inspection_item_order (plan_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政巡检项目';

-- ---------------------------------------------------------
-- 8. 行政巡检记录（原文 15）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_admin_inspection_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    inspection_no       VARCHAR(64)  NOT NULL COMMENT '巡检记录编号',
    plan_id             BIGINT       DEFAULT NULL COMMENT '巡检计划ID',
    inspection_type     VARCHAR(32)  NOT NULL COMMENT '巡检类型',
    location_id         BIGINT       DEFAULT NULL COMMENT '巡检地点md_location.id',
    location_snapshot   VARCHAR(500) DEFAULT NULL COMMENT '地点快照',
    inspector_id        BIGINT       NOT NULL COMMENT '巡检人HRM员工ID',
    inspector_name      VARCHAR(128) NOT NULL COMMENT '巡检人姓名快照',
    inspection_at       DATETIME     NOT NULL COMMENT '巡检时间',
    inspection_result   VARCHAR(24)  NOT NULL COMMENT 'PASS/FAIL/CONDITIONAL',
    problem_count       INT          NOT NULL DEFAULT 0 COMMENT '问题数量',
    record_status       VARCHAR(20)  NOT NULL DEFAULT 'COMPLETED' COMMENT 'DRAFT/COMPLETED/CANCELLED',
    summary             VARCHAR(2000) DEFAULT NULL COMMENT '巡检总结',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '复核人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_admin_inspection_no (company_id, inspection_no),
    KEY idx_gad_admin_inspection_date (company_id, inspection_at, inspection_result),
    KEY idx_gad_admin_inspection_plan (plan_id, inspection_at),
    KEY idx_gad_admin_inspection_location (company_id, location_id, inspection_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政巡检记录';

-- ---------------------------------------------------------
-- 9. 行政巡检结果明细（原文 16）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_admin_inspection_result (
    id                  BIGINT       NOT NULL COMMENT '主键',
    inspection_record_id BIGINT      NOT NULL COMMENT '巡检记录ID',
    inspection_item_id  BIGINT       DEFAULT NULL COMMENT '巡检项目ID',
    item_name_snapshot  VARCHAR(128) NOT NULL COMMENT '项目名称快照',
    result_value        VARCHAR(500) DEFAULT NULL COMMENT '检查结果值',
    result_status       VARCHAR(24)  NOT NULL COMMENT 'PASS/FAIL/NOT_APPLICABLE',
    problem_description VARCHAR(2000) DEFAULT NULL COMMENT '问题描述',
    rectification_required TINYINT   NOT NULL DEFAULT 0 COMMENT '是否需要整改',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '现场照片附件关系ID',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_admin_inspection_result_record (inspection_record_id),
    KEY idx_gad_admin_inspection_result_item (inspection_item_id, result_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政巡检结果明细';

-- ---------------------------------------------------------
-- 10. 行政巡检整改记录（原文 17）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_admin_inspection_rectification (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    rectification_no    VARCHAR(64)  NOT NULL COMMENT '整改编号',
    inspection_result_id BIGINT     NOT NULL COMMENT '巡检结果明细ID',
    rectification_description VARCHAR(2000) NOT NULL COMMENT '整改要求',
    responsible_department_id BIGINT DEFAULT NULL COMMENT '整改责任部门',
    responsible_employee_id BIGINT DEFAULT NULL COMMENT '整改责任人HRM员工ID',
    expected_complete_at DATETIME    DEFAULT NULL COMMENT '要求完成时间',
    rectification_status VARCHAR(24) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/PROCESSING/WAITING_RECHECK/COMPLETED/CANCELLED',
    completed_at        DATETIME     DEFAULT NULL COMMENT '整改完成时间',
    completion_description VARCHAR(2000) DEFAULT NULL COMMENT '整改说明',
    rechecked_by        BIGINT       DEFAULT NULL COMMENT '复查人',
    rechecked_at        DATETIME     DEFAULT NULL COMMENT '复查时间',
    recheck_result      VARCHAR(24)  DEFAULT NULL COMMENT 'PASS/FAIL',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_admin_rectification_no (company_id, rectification_no),
    KEY idx_gad_admin_rectification_status (company_id, rectification_status, expected_complete_at),
    KEY idx_gad_admin_rectification_owner (company_id, responsible_employee_id, rectification_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政巡检整改记录';

-- ---------------------------------------------------------
-- 11. 行政事务业务历史（原文 20）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_admin_affair_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    business_type       VARCHAR(32)  NOT NULL COMMENT 'SERVICE/MAIL/SEAL/INSPECTION/LOST_FOUND/CLAIM/OTHER',
    business_id         BIGINT       NOT NULL COMMENT '业务对象ID',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'CREATE/UPDATE/SUBMIT/REVIEW/TRANSFER/CONFIRM/CANCEL/CLOSE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_admin_affair_history (company_id, business_type, business_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政事务业务历史';

-- ---------------------------------------------------------
-- 12. 行政事务附件关联（原文 21）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_admin_affair_file (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    business_type       VARCHAR(32)  NOT NULL COMMENT 'SERVICE/MAIL/SEAL/INSPECTION/LOST_FOUND/CLAIM/OTHER',
    business_id         BIGINT       NOT NULL COMMENT '业务对象ID',
    file_relation_id    BIGINT       NOT NULL COMMENT '公共附件关系ID',
    file_category       VARCHAR(32)  NOT NULL COMMENT 'APPLICATION/PROOF/PHOTO/REPORT/CONTRACT/OTHER',
    is_cover            TINYINT      NOT NULL DEFAULT 0 COMMENT '是否封面',
    relation_status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE',
    created_by          BIGINT       NOT NULL COMMENT '关联操作人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_admin_affair_file (company_id, business_type, business_id, file_relation_id),
    KEY idx_gad_admin_affair_file_business (company_id, business_type, business_id, relation_status),
    KEY idx_gad_admin_affair_file_relation (file_relation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政事务附件关联';

-- 执行结果自检：应返回 12 张表
SELECT COUNT(*) AS tables_present
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN (
      'gad_mail_register',
      'gad_mail_handover',
      'gad_seal',
      'gad_seal_application',
      'gad_seal_usage_record',
      'gad_admin_inspection_plan',
      'gad_admin_inspection_item',
      'gad_admin_inspection_record',
      'gad_admin_inspection_result',
      'gad_admin_inspection_rectification',
      'gad_admin_affair_history',
      'gad_admin_affair_file'
  );
