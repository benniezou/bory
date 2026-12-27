-- ============================================================================
-- 20261222_crm_07_service.sql
-- BORY CRM P1 DDL — CRM-07 客户服务与售后管理（5 张表）
--   1) crm_service_ticket      客户服务单（主表）
--   2) crm_service_ticket_item 服务问题明细（明细表）
--   3) crm_service_assignment  服务分派记录（明细/历史表）
--   4) crm_service_process     服务处理记录（明细/历史表）
--   5) crm_service_feedback    客户服务反馈（明细/历史表）
--
-- 口径依据：CRM-07 详细设计与 DDL 复核 + CRM-09.2 跨模块关系审计 + CRM-09.3 统一审计
--   - CRM 管客户提出的问题、投诉、服务请求及处理与反馈；QMS/设备/仓储/财务由对应 ERP 模块负责
--   - 投诉不单独建主档，通过服务单类型 + 投诉扩展字段管理
--   - 处理记录/反馈/分派只追加保留历史，不覆盖
--   - 附件统一走 BORY 文件管理，本模块不建附件表
--   - 幂等：CREATE TABLE IF NOT EXISTS
--
-- 口径裁定（相对早期文档）：
--   1) ticket_code → ticket_no（CRM-ST）；sales_contract_id → contract_id；
--      responsible_dept_id → dept_id；公共审计字段统一为 create_by/create_time/update_by/update_time。
--   2) ticket_status 按 09.3 §七统一为 9 态：
--      PENDING/ACCEPTED/ASSIGNED/PROCESSING/WAITING_CUSTOMER/WAITING_INTERNAL/RESOLVED/CLOSED/CANCELLED。
--   3) 按 CRM-07 §六规则 7（客户未确认但需内部关闭必须记录关闭原因）增加 close_reason；
--      按 09.2 增加可选外部业务引用 erp_return_id、erp_repair_id（VARCHAR(128)）。
--   4) 各子表补齐 company_id 与公共审计字段（不含 version）；主表 version 默认 1。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS crm_service_feedback;
--   DROP TABLE IF EXISTS crm_service_process;
--   DROP TABLE IF EXISTS crm_service_assignment;
--   DROP TABLE IF EXISTS crm_service_ticket_item;
--   DROP TABLE IF EXISTS crm_service_ticket;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 客户服务单 ----------
CREATE TABLE IF NOT EXISTS `crm_service_ticket` (
  `id` BIGINT NOT NULL COMMENT '服务单ID，Snowflake',
  `ticket_no` VARCHAR(48) NOT NULL COMMENT '服务单编号（CRM-ST，后端生成，前端只读）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contact_id` BIGINT DEFAULT NULL COMMENT '客户联系人ID（crm_customer_contact.id）',

  `ticket_type` VARCHAR(32) NOT NULL
    COMMENT '服务类型：QUALITY/DELIVERY/TECHNICAL/AFTER_SALES/COMPLAINT/RETURN/EXCHANGE/OTHER',
  `problem_category` VARCHAR(64) DEFAULT NULL COMMENT '问题分类字典编码',

  `ticket_title` VARCHAR(200) NOT NULL COMMENT '问题标题',
  `problem_description` TEXT COMMENT '问题描述',
  `customer_requirement` TEXT COMMENT '客户要求',

  `complaint_level` VARCHAR(24) DEFAULT NULL COMMENT '投诉等级',
  `problem_priority` VARCHAR(24) NOT NULL DEFAULT 'NORMAL'
    COMMENT '优先级：LOW/NORMAL/HIGH/URGENT',

  `contract_id` BIGINT DEFAULT NULL COMMENT '关联销售合同ID（crm_contract.id，可空）',
  `product_id` BIGINT DEFAULT NULL COMMENT '关联ERP产品ID（可空）',
  `sales_order_id` BIGINT DEFAULT NULL COMMENT '关联ERP销售订单ID（可空）',
  `batch_code` VARCHAR(100) DEFAULT NULL COMMENT '关联批次编号（可空）',

  `customer_feedback_at` DATETIME(3) DEFAULT NULL COMMENT '客户反馈时间',
  `received_at` DATETIME(3) NOT NULL COMMENT '服务受理时间',
  `expected_finish_at` DATETIME(3) DEFAULT NULL COMMENT '要求完成时间',

  `responsible_employee_id` BIGINT DEFAULT NULL COMMENT '负责人ID',
  `dept_id` BIGINT DEFAULT NULL COMMENT '负责部门ID',

  `ticket_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '服务单状态：PENDING/ACCEPTED/ASSIGNED/PROCESSING/WAITING_CUSTOMER/WAITING_INTERNAL/RESOLVED/CLOSED/CANCELLED',

  `is_quality_issue` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否涉及质量问题：0否，1是',

  `qms_issue_id` BIGINT DEFAULT NULL COMMENT '关联QMS异常ID',
  `erp_return_id` VARCHAR(128) DEFAULT NULL COMMENT '关联ERP退货单ID（如有）',
  `erp_repair_id` VARCHAR(128) DEFAULT NULL COMMENT '关联ERP维修单ID（如有）',

  `customer_confirmed` TINYINT(1) NOT NULL DEFAULT 0
    COMMENT '客户是否确认解决：0否，1是（汇总最近有效反馈）',

  `closed_at` DATETIME(3) DEFAULT NULL COMMENT '关闭时间',
  `closed_by` BIGINT DEFAULT NULL COMMENT '关闭人用户ID',
  `close_reason` VARCHAR(1000) DEFAULT NULL COMMENT '关闭原因（客户未确认需内部关闭时必填）',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_ticket_no` (`company_id`, `ticket_no`),
  KEY `idx_crm_service_ticket_customer` (`company_id`, `customer_id`, `ticket_status`),
  KEY `idx_crm_service_ticket_customer_time` (`customer_id`, `ticket_status`, `create_time`),
  KEY `idx_crm_service_ticket_owner` (`responsible_employee_id`, `ticket_status`),
  KEY `idx_crm_service_ticket_contract` (`contract_id`),
  KEY `idx_crm_service_ticket_product` (`product_id`),
  KEY `idx_crm_service_ticket_qms` (`qms_issue_id`),
  KEY `idx_crm_service_ticket_received` (`received_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户服务单';

-- ---------- 2) 服务问题明细 ----------
CREATE TABLE IF NOT EXISTS `crm_service_ticket_item` (
  `id` BIGINT NOT NULL COMMENT '服务问题明细ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与服务单主表一致）',
  `ticket_id` BIGINT NOT NULL COMMENT '服务单ID（crm_service_ticket.id）',

  `line_no` INT NOT NULL COMMENT '行号',

  `problem_category` VARCHAR(64) DEFAULT NULL COMMENT '问题分类字典编码',

  `product_id` BIGINT DEFAULT NULL COMMENT 'ERP产品ID',
  `product_code` VARCHAR(64) DEFAULT NULL COMMENT '产品编码快照',
  `product_name` VARCHAR(200) DEFAULT NULL COMMENT '产品名称快照',
  `specification` VARCHAR(500) DEFAULT NULL COMMENT '规格快照',

  `batch_code` VARCHAR(100) DEFAULT NULL COMMENT '批次编号',
  `affected_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '影响数量',
  `affected_unit` VARCHAR(32) DEFAULT NULL COMMENT '数量单位',

  `problem_description` TEXT COMMENT '具体问题描述',
  `customer_requirement` TEXT COMMENT '客户处理要求',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_service_ticket_item_line` (`ticket_id`, `line_no`),
  KEY `idx_crm_service_ticket_item_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户服务问题明细';

-- ---------- 3) 服务分派记录 ----------
CREATE TABLE IF NOT EXISTS `crm_service_assignment` (
  `id` BIGINT NOT NULL COMMENT '分派记录ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与服务单主表一致）',
  `ticket_id` BIGINT NOT NULL COMMENT '服务单ID（crm_service_ticket.id）',

  `assignment_no` INT NOT NULL COMMENT '分派次数（服务单内从 1 递增）',

  `from_employee_id` BIGINT DEFAULT NULL COMMENT '原负责人ID',
  `to_employee_id` BIGINT NOT NULL COMMENT '新负责人ID',

  `from_dept_id` BIGINT DEFAULT NULL COMMENT '原负责部门ID',
  `to_dept_id` BIGINT DEFAULT NULL COMMENT '新负责部门ID',

  `assignment_reason` VARCHAR(1000) DEFAULT NULL COMMENT '分派原因',

  `assigned_by` BIGINT DEFAULT NULL COMMENT '分派操作人用户ID',
  `assigned_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '分派时间',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_service_assignment_no` (`ticket_id`, `assignment_no`),
  KEY `idx_crm_service_assignment_employee` (`to_employee_id`, `assigned_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户服务分派记录';

-- ---------- 4) 服务处理记录 ----------
CREATE TABLE IF NOT EXISTS `crm_service_process` (
  `id` BIGINT NOT NULL COMMENT '处理记录ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与服务单主表一致）',
  `ticket_id` BIGINT NOT NULL COMMENT '服务单ID（crm_service_ticket.id）',

  `process_no` INT NOT NULL COMMENT '处理序号（服务单内从 1 递增）',

  `process_type` VARCHAR(32) NOT NULL
    COMMENT '处理类型：COMMUNICATION/INVESTIGATION/SOLUTION/FOLLOWUP/OTHER',

  `process_title` VARCHAR(200) DEFAULT NULL COMMENT '处理标题',
  `process_content` TEXT NOT NULL COMMENT '处理内容',

  `investigation_result` TEXT COMMENT '调查结果',
  `solution_content` TEXT COMMENT '处理方案',

  `is_customer_visible` TINYINT(1) NOT NULL DEFAULT 0
    COMMENT '是否允许对客户展示：0否，1是',

  `process_employee_id` BIGINT NOT NULL COMMENT '处理人员工ID',
  `process_at` DATETIME(3) NOT NULL COMMENT '处理时间',

  `next_followup_at` DATETIME(3) DEFAULT NULL COMMENT '下次跟进时间',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_service_process_no` (`ticket_id`, `process_no`),
  KEY `idx_crm_service_process_employee` (`process_employee_id`, `process_at`),
  KEY `idx_crm_service_process_followup` (`next_followup_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户服务处理记录';

-- ---------- 5) 客户服务反馈 ----------
CREATE TABLE IF NOT EXISTS `crm_service_feedback` (
  `id` BIGINT NOT NULL COMMENT '客户反馈ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与服务单主表一致）',
  `ticket_id` BIGINT NOT NULL COMMENT '服务单ID（crm_service_ticket.id）',

  `feedback_no` INT NOT NULL DEFAULT 1 COMMENT '反馈次数（服务单内从 1 递增）',

  `customer_confirmed` TINYINT(1) NOT NULL DEFAULT 0
    COMMENT '客户是否确认解决：0否，1是',

  `satisfaction_score` TINYINT DEFAULT NULL COMMENT '满意度评分',
  `satisfaction_level` VARCHAR(24) DEFAULT NULL
    COMMENT '满意度等级：VERY_SATISFIED/SATISFIED/NEUTRAL/DISSATISFIED',

  `feedback_content` TEXT COMMENT '客户反馈内容',

  `feedback_contact_id` BIGINT DEFAULT NULL COMMENT '反馈联系人ID（crm_customer_contact.id）',
  `feedback_at` DATETIME(3) DEFAULT NULL COMMENT '反馈时间',

  `need_followup` TINYINT(1) NOT NULL DEFAULT 0
    COMMENT '是否需要再次跟进：0否，1是',
  `followup_at` DATETIME(3) DEFAULT NULL COMMENT '计划跟进时间',

  `create_by` BIGINT DEFAULT NULL COMMENT '录入人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_service_feedback_no` (`ticket_id`, `feedback_no`),
  KEY `idx_crm_service_feedback_at` (`feedback_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户服务反馈';
