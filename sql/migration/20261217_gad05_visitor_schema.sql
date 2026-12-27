-- 20261217_gad05_visitor_schema.sql
-- GAD-05 访客管理表结构（33 张 = 批次06 原文 31 张 + gad_visitor_merge_log + gad_visitor_qualification）
-- 来源：
--   deploy/gad/02-DDL/原文/批次06-GAD-05访客管理.sql（设计稿，未执行，总账评级 C）
--   deploy/gad/01-设计文档/GAD-05-访客管理-总体范围-V1.2.md（已冻结）
--   deploy/gad/01-设计文档/GAD-05.1-访客档案管理-总体范围-V1.1.md（评审稿，D01—D16）
--
-- 对批次06 稿的修订（对齐 GAD-02 工程口径与 05.1 评审稿）：
--   1) 全部 33 张表统一 company_id NOT NULL（05.1 D11：按公司隔离，不建跨公司共享视图）
--   2) 全部业务表补审计列 created_by/created_at/updated_by/updated_at + version_no + del_flag
--      （created_at/updated_at 统一 DATETIME(3)；del_flag 口径 0存在 2删除）
--   3) gad_visitor：
--      - 补 company_id；visitor_no 改名 visitor_code（GAD-VS-{6位}）
--      - 删除 visit_count / last_visit_at / first_visit_at / visitor_level /
--        restriction_reason / visitor_type 等关系字段与状态（05.1 C-628/C-632/C-633）
--      - visitor_status 收为 {ACTIVE, MERGED} 两值 + merged_into_id
--      - source 收为 {VERIFIED_ON_SITE, LEGACY_IMPORT}（05.1 C-636）
--      - mobile 加密列 mobile_enc + 去重摘要 mobile_hash；新增 anonymized_at（1 年匿名化）
--   4) gad_visitor_identity（高敏专用表，05.1 C-630）：
--      - identity_type/identity_number_ciphertext/identity_number_hash
--        改名 doc_type/doc_no_enc/doc_no_hash，补 salt_ver / clear_due_at / cleared_at / verify_channel
--      - 唯一键 uk (company_id, doc_type, doc_no_hash)（原稿仅普通索引，总账 A-4）
--   5) 新增 gad_visitor_merge_log（C-633）、gad_visitor_qualification（资质与身份证件生命周期相反，§12）
--   6) gad_visitor_checkout 补唯一键 uk (checkin_id)（原稿无唯一，总账 A-1）
--   7) gad_visitor_pass 补唯一键 uk (company_id, pass_card_no)（原稿仅普通索引，总账 A-1）
--   8) gad_visitor_access_event 补唯一键 uk (company_id, device_event_id)（门禁设备事件幂等）
--   9) gad_visitor_appointment 补 source_type（APPOINTMENT/APPLICATION/WALK_IN：05.2/05.3 共用一张来访表）
--  10) gad_visitor_checkin 补 expected_leave_at（超时 2 小时待核实离访的判据，VISITOR-SCOPE-010）
--  11) gad_visitor_vehicle 补 record_source（MANUAL/GATE_SYSTEM，VISITOR-SCOPE-012）
--  12) gad_visitor_restriction 补 reason_code / evidence_ref / scope；默认状态改 PENDING（需人工复核确认）
--  13) gad_visitor_export_task 补 result_row_count / result_snapshot（脱敏结果，无证件号明文）
--  14) gad_visitor_category.company_id 原稿可空导致唯一键失效（总账 P-16），改为 NOT NULL
--  15) 全部明细/子表补 company_id NOT NULL（与 GAD-02 口径一致，如 gad_arrival_item）
--
-- 幂等：全部 CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS gad_visitor_export_task, gad_visitor_import_line, gad_visitor_import_batch,
--     gad_visitor_data_access_log, gad_visitor_business_history, gad_visitor_restriction_review,
--     gad_visitor_restriction, gad_visitor_exception, gad_visitor_extension, gad_visitor_checkout_check,
--     gad_visitor_checkout, gad_visitor_parking_record, gad_visitor_vehicle, gad_visitor_belonging_event,
--     gad_visitor_belonging, gad_visitor_pass_history, gad_visitor_access_event, gad_visitor_pass_location,
--     gad_visitor_pass, gad_visitor_checkin_companion, gad_visitor_checkin, gad_visitor_reception_staff,
--     gad_visitor_reception, gad_visitor_appointment_requirement, gad_visitor_appointment_review,
--     gad_visitor_appointment_guest, gad_visitor_appointment, gad_visitor_qualification,
--     gad_visitor_merge_log, gad_visitor_organization_contact, gad_visitor_identity, gad_visitor,
--     gad_visitor_category;

SET NAMES utf8mb4;

-- ============================================================
-- 05.1 访客档案
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_category (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    category_code       VARCHAR(64)  NOT NULL COMMENT '分类编码',
    category_name       VARCHAR(128) NOT NULL COMMENT '分类名称',
    parent_id           BIGINT       DEFAULT NULL COMMENT '父分类ID',
    description         VARCHAR(500) DEFAULT NULL COMMENT '分类说明',
    sort_order          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_category (company_id, category_code),
    KEY idx_gad_visitor_category_parent (company_id, parent_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客分类字典';

CREATE TABLE IF NOT EXISTS gad_visitor (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID（按公司隔离，不跨公司共享）',
    visitor_code        VARCHAR(32)  NOT NULL COMMENT '访客编码 GAD-VS-{6位}，正式建档时生成，永久不回收',
    visitor_name        VARCHAR(128) NOT NULL COMMENT '访客姓名',
    unit_name           VARCHAR(255) DEFAULT NULL COMMENT '所属单位名称（字符串快照，非外键）',
    visitor_category    VARCHAR(24)  NOT NULL DEFAULT 'OTHER'
                                    COMMENT 'CUSTOMER/SUPPLIER/PARTNER/GOVERNMENT/OTHER（不影响流程）',
    mobile_enc          VARCHAR(512) DEFAULT NULL COMMENT '联系电话密文（AES-256-GCM，ENC: 前缀）',
    mobile_hash         VARCHAR(64)  DEFAULT NULL COMMENT '手机号加盐摘要（去重/检索）',
    visitor_status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/MERGED（仅两值）',
    merged_into_id      BIGINT       DEFAULT NULL COMMENT 'MERGED 时指向合并后的档案ID',
    source              VARCHAR(24)  NOT NULL DEFAULT 'VERIFIED_ON_SITE'
                                    COMMENT 'VERIFIED_ON_SITE/LEGACY_IMPORT（档案只能由这两条路径产生）',
    first_verified_at   DATETIME     DEFAULT NULL COMMENT '首次核验建档时间',
    anonymized_at       DATETIME     DEFAULT NULL COMMENT '低敏字段匿名化时间（建档满 1 年）',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_code (company_id, visitor_code),
    KEY idx_gad_visitor_name (company_id, visitor_name),
    KEY idx_gad_visitor_mobile_hash (company_id, mobile_hash),
    KEY idx_gad_visitor_status (company_id, visitor_status),
    KEY idx_gad_visitor_merged (company_id, merged_into_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客档案（低敏主体；不得有指向 HRM 的外键；不存 visit_count/last_visit_at）';

CREATE TABLE IF NOT EXISTS gad_visitor_identity (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    visitor_id          BIGINT       NOT NULL COMMENT '访客档案ID',
    doc_type            VARCHAR(32)  NOT NULL COMMENT 'ID_CARD/PASSPORT/DRIVER_LICENSE/OTHER',
    doc_no_enc          VARCHAR(1024) DEFAULT NULL COMMENT '证件号密文（明文 30 天后清空，不可恢复）',
    doc_no_hash         VARCHAR(64)  NOT NULL COMMENT '证件号加盐摘要（HMAC-SHA256，长期保留作去重键）',
    salt_ver            INT          NOT NULL DEFAULT 1 COMMENT '摘要盐版本（轮换不重算历史）',
    verify_status       VARCHAR(20)  NOT NULL DEFAULT 'VERIFIED'
                                    COMMENT 'VERIFIED/UNVERIFIED/FAILED/EXPIRED/CLEARED',
    verify_at           DATETIME     DEFAULT NULL COMMENT '核验时间',
    verify_channel      VARCHAR(32)  DEFAULT NULL COMMENT 'MANUAL/DEVICE/THIRD_PARTY',
    verified_by         BIGINT       DEFAULT NULL COMMENT '核验人',
    clear_due_at        DATETIME     DEFAULT NULL COMMENT '证件明文清除到期时间（离访后 30 天）',
    cleared_at          DATETIME     DEFAULT NULL COMMENT '证件明文实际清除时间',
    file_ref            VARCHAR(500) DEFAULT NULL COMMENT '证件影像附件引用（随身份行同期删除）',
    is_primary          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否主证件（服务层保证每人最多一条）',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_identity_hash (company_id, doc_type, doc_no_hash),
    KEY idx_gad_visitor_identity_visitor (company_id, visitor_id, is_primary),
    KEY idx_gad_visitor_identity_clear_due (clear_due_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客证件记录（高敏专用表，仅核验/授权查看两个场景访问）';

CREATE TABLE IF NOT EXISTS gad_visitor_organization_contact (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    visitor_id          BIGINT       NOT NULL COMMENT '访客档案ID',
    organization_name   VARCHAR(255) NOT NULL COMMENT '单位名称',
    contact_name        VARCHAR(128) DEFAULT NULL COMMENT '单位联系人',
    contact_mobile_enc  VARCHAR(512) DEFAULT NULL COMMENT '联系人电话密文',
    contact_email       VARCHAR(128) DEFAULT NULL COMMENT '联系人邮箱',
    relationship_desc   VARCHAR(500) DEFAULT NULL COMMENT '关系说明',
    is_primary          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否主要联系人',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    KEY idx_gad_visitor_org_contact (company_id, visitor_id, is_primary)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客单位联系人';

CREATE TABLE IF NOT EXISTS gad_visitor_merge_log (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    from_visitor_id     BIGINT       NOT NULL COMMENT '被合并（置 MERGED）的档案ID',
    to_visitor_id       BIGINT       NOT NULL COMMENT '合并后的目标档案ID',
    merge_reason        VARCHAR(1000) NOT NULL COMMENT '合并原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    merged_at           DATETIME     NOT NULL COMMENT '合并时间',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_merge_from (company_id, from_visitor_id),
    KEY idx_gad_visitor_merge_to (company_id, to_visitor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客档案合并留痕（追加式，不可删）';

CREATE TABLE IF NOT EXISTS gad_visitor_qualification (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    visitor_id          BIGINT       NOT NULL COMMENT '访客档案ID',
    qual_type           VARCHAR(32)  NOT NULL COMMENT 'SPECIAL_OPERATION/HEALTH/ACCESS/OTHER',
    qual_name           VARCHAR(255) NOT NULL COMMENT '资质名称',
    qual_no             VARCHAR(128) DEFAULT NULL COMMENT '资质编号',
    issuer              VARCHAR(255) DEFAULT NULL COMMENT '发证机构',
    valid_from          DATE         DEFAULT NULL COMMENT '有效期起',
    valid_to            DATE         DEFAULT NULL COMMENT '有效期至（过期资质门禁视为无资质）',
    attachment_refs     VARCHAR(1000) DEFAULT NULL COMMENT '资质影像附件引用（长期保留）',
    status              VARCHAR(20)  NOT NULL DEFAULT 'VALID' COMMENT 'VALID/EXPIRED/REVOKED',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    KEY idx_gad_visitor_qualification (company_id, visitor_id, status),
    KEY idx_gad_visitor_qualification_valid (valid_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客资质信息（与身份证件相反：长期保留 + 有效期）';

-- ============================================================
-- 05.2 / 05.3 / 05.4 来访预约 / 来访申请 / 审核（共用一张来访表）
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_appointment (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '来访公司ID',
    appointment_no      VARCHAR(64)  NOT NULL COMMENT '来访单号（05.2 预约 / 05.3 申请 / 临时来访共用）',
    source_type         VARCHAR(16)  NOT NULL DEFAULT 'APPOINTMENT'
                                    COMMENT 'APPOINTMENT(05.2 来访预约)/APPLICATION(05.3 来访申请)/WALK_IN(临时来访)',
    appointment_type    VARCHAR(24)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'NORMAL/MEETING/INTERVIEW/DELIVERY/SERVICE/OTHER',
    visit_subject       VARCHAR(255) NOT NULL COMMENT '来访主题',
    visit_purpose       VARCHAR(1000) DEFAULT NULL COMMENT '来访目的',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '已有访客档案ID（核验后回填）',
    visitor_name        VARCHAR(128) NOT NULL COMMENT '访客姓名快照',
    visitor_mobile      VARCHAR(64)  DEFAULT NULL COMMENT '访客联系电话快照',
    visitor_org_name    VARCHAR(255) DEFAULT NULL COMMENT '访客单位快照',
    visitor_count       INT          NOT NULL DEFAULT 1 COMMENT '来访人数',
    host_employee_id    BIGINT       NOT NULL COMMENT '被访员工HRM ID',
    host_dept_id        BIGINT       DEFAULT NULL COMMENT '被访部门ID',
    reception_dept_id   BIGINT       DEFAULT NULL COMMENT '接待部门ID',
    expected_arrival_at DATETIME     NOT NULL COMMENT '预计到访时间',
    expected_leave_at   DATETIME     DEFAULT NULL COMMENT '预计离开时间',
    visit_location_id   BIGINT       DEFAULT NULL COMMENT '来访地点 md_location.id',
    entry_gate_location_id BIGINT    DEFAULT NULL COMMENT '预计入口地点ID',
    meeting_id          BIGINT       DEFAULT NULL COMMENT '关联 GAD-04 会议ID',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/ARRIVED/COMPLETED/NO_SHOW',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '被访人或授权确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    confirm_result      VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    confirm_comment     VARCHAR(1000) DEFAULT NULL COMMENT '确认意见',
    cancel_reason       VARCHAR(1000) DEFAULT NULL COMMENT '取消原因',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_appointment_no (company_id, appointment_no),
    KEY idx_gad_visitor_appointment_host (host_employee_id, expected_arrival_at),
    KEY idx_gad_visitor_appointment_company (company_id, status, expected_arrival_at),
    KEY idx_gad_visitor_appointment_visitor (visitor_id, expected_arrival_at),
    KEY idx_gad_visitor_appointment_meeting (meeting_id),
    KEY idx_gad_visitor_appointment_source (company_id, source_type, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客来访单（来访事实只有一张表：预约与申请是它的两种来源）';

CREATE TABLE IF NOT EXISTS gad_visitor_appointment_guest (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    appointment_id      BIGINT       NOT NULL COMMENT '来访单ID',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客档案ID（核验后回填）',
    guest_sequence      INT          NOT NULL COMMENT '访客序号',
    guest_name          VARCHAR(128) NOT NULL COMMENT '访客姓名',
    mobile              VARCHAR(64)  DEFAULT NULL COMMENT '联系电话（低敏快照）',
    organization_name   VARCHAR(255) DEFAULT NULL COMMENT '所属单位',
    identity_type       VARCHAR(32)  DEFAULT NULL COMMENT '证件类型（仅类型，不存证件号）',
    identity_hash       VARCHAR(64)  DEFAULT NULL COMMENT '证件号摘要（加盐摘要，无明文）',
    is_primary_contact  TINYINT      NOT NULL DEFAULT 0 COMMENT '是否主要联系人',
    check_status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/CHECKED/REJECTED',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_appointment_guest (appointment_id, guest_sequence),
    KEY idx_gad_visitor_appointment_guest_visitor (visitor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客来访单人员明细（团体来访 = 一份接待 + N 条人员明细）';

CREATE TABLE IF NOT EXISTS gad_visitor_appointment_review (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    appointment_id      BIGINT       NOT NULL COMMENT '来访单ID',
    review_result       VARCHAR(20)  NOT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    reviewer_id         BIGINT       NOT NULL COMMENT '确认人',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '确认意见',
    reviewed_at         DATETIME     NOT NULL COMMENT '确认时间',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_appointment_review (company_id, appointment_id, reviewed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客来访单人工确认历史（追加式）';

CREATE TABLE IF NOT EXISTS gad_visitor_appointment_requirement (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    appointment_id      BIGINT       NOT NULL COMMENT '来访单ID',
    requirement_type    VARCHAR(32)  NOT NULL COMMENT 'RECEPTION/MEETING/MEAL/PARKING/ACCESS/OTHER',
    requirement_desc    VARCHAR(1000) NOT NULL COMMENT '需求说明',
    required_at         DATETIME     DEFAULT NULL COMMENT '要求时间',
    location_id         BIGINT       DEFAULT NULL COMMENT '需求地点 md_location.id',
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/CONFIRMED/COMPLETED/REJECTED/CANCELLED',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '处理责任人',
    result_note         VARCHAR(1000) DEFAULT NULL COMMENT '处理结果',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    KEY idx_gad_visitor_requirement (company_id, appointment_id, requirement_type, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客来访单接待要求';

-- ============================================================
-- 05.8 接待安排
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_reception (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    reception_no        VARCHAR(64)  NOT NULL COMMENT '接待单号',
    appointment_id      BIGINT       NOT NULL COMMENT '来访单ID',
    reception_type      VARCHAR(24)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/VIP/GROUP/MEETING/OTHER',
    reception_dept_id   BIGINT       DEFAULT NULL COMMENT '接待部门ID',
    reception_employee_id BIGINT     NOT NULL COMMENT '接待负责人HRM ID',
    backup_employee_id  BIGINT       DEFAULT NULL COMMENT '备用接待人HRM ID',
    planned_start_at    DATETIME     NOT NULL COMMENT '计划接待开始时间',
    planned_end_at      DATETIME     DEFAULT NULL COMMENT '计划接待结束时间',
    reception_location_id BIGINT     DEFAULT NULL COMMENT '接待地点 md_location.id',
    reception_plan      TEXT         DEFAULT NULL COMMENT '接待安排',
    status              VARCHAR(24)  NOT NULL DEFAULT 'PLANNED'
                                    COMMENT 'PLANNED/READY/IN_PROGRESS/COMPLETED/CANCELLED',
    actual_start_at     DATETIME     DEFAULT NULL COMMENT '实际开始时间',
    actual_end_at       DATETIME     DEFAULT NULL COMMENT '实际结束时间',
    reception_result    VARCHAR(2000) DEFAULT NULL COMMENT '接待结果',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_reception_no (company_id, reception_no),
    KEY idx_gad_visitor_reception_appointment (appointment_id),
    KEY idx_gad_visitor_reception_employee (reception_employee_id, planned_start_at),
    KEY idx_gad_visitor_reception_status (company_id, status, planned_start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客接待安排（团体来访为一份接待）';

CREATE TABLE IF NOT EXISTS gad_visitor_reception_staff (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    reception_id        BIGINT       NOT NULL COMMENT '接待单ID',
    employee_id         BIGINT       NOT NULL COMMENT '员工HRM ID',
    staff_role          VARCHAR(24)  NOT NULL DEFAULT 'ASSISTANT'
                                    COMMENT 'OWNER/ASSISTANT/DRIVER/GUIDE/OTHER',
    start_at            DATETIME     DEFAULT NULL COMMENT '参与开始时间',
    end_at              DATETIME     DEFAULT NULL COMMENT '参与结束时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_reception_staff (reception_id, employee_id, staff_role),
    KEY idx_gad_visitor_reception_staff_employee (employee_id, start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客接待人员安排';

-- ============================================================
-- 05.6 入访登记
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_checkin (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkin_no          VARCHAR(64)  NOT NULL COMMENT '到访登记编号',
    appointment_id      BIGINT       DEFAULT NULL COMMENT '来访单ID',
    appointment_guest_id BIGINT      DEFAULT NULL COMMENT '来访单人员明细ID',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客档案ID',
    visitor_name        VARCHAR(128) NOT NULL COMMENT '访客姓名快照',
    visitor_mobile      VARCHAR(64)  DEFAULT NULL COMMENT '联系电话快照',
    organization_name   VARCHAR(255) DEFAULT NULL COMMENT '单位快照',
    identity_type       VARCHAR(32)  DEFAULT NULL COMMENT '证件类型',
    identity_hash       VARCHAR(64)  DEFAULT NULL COMMENT '证件摘要',
    host_employee_id    BIGINT       NOT NULL COMMENT '被访员工HRM ID',
    host_dept_id        BIGINT       DEFAULT NULL COMMENT '被访部门ID',
    visit_location_id   BIGINT       DEFAULT NULL COMMENT '到访地点 md_location.id',
    entry_gate_location_id BIGINT    DEFAULT NULL COMMENT '入口地点ID',
    checkin_at          DATETIME     NOT NULL COMMENT '登记时间',
    checkin_method      VARCHAR(24)  NOT NULL DEFAULT 'MANUAL'
                                    COMMENT 'MANUAL/QR/CARD/DEVICE/OTHER',
    identity_verified   TINYINT      NOT NULL DEFAULT 0 COMMENT '证件是否核验',
    verified_by         BIGINT       DEFAULT NULL COMMENT '核验人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '核验时间',
    visit_reason        VARCHAR(1000) DEFAULT NULL COMMENT '来访事由',
    actual_guest_count  INT          NOT NULL DEFAULT 1 COMMENT '实际到访人数',
    expected_leave_at   DATETIME     DEFAULT NULL COMMENT '申报/预计离开时间（超时 2 小时进入待核实离访）',
    status              VARCHAR(24)  NOT NULL DEFAULT 'CHECKED_IN'
                                    COMMENT 'CHECKED_IN/IN_SITE/CHECKED_OUT/REJECTED/ABNORMAL',
    receptionist_id     BIGINT       DEFAULT NULL COMMENT '登记接待人',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_checkin_no (company_id, checkin_no),
    KEY idx_gad_visitor_checkin_appointment (appointment_id, appointment_guest_id),
    KEY idx_gad_visitor_checkin_visitor (visitor_id, checkin_at),
    KEY idx_gad_visitor_checkin_host (host_employee_id, checkin_at),
    KEY idx_gad_visitor_checkin_company (company_id, status, checkin_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客到访登记（入访事实，一位访客一次入访登记）';

CREATE TABLE IF NOT EXISTS gad_visitor_checkin_companion (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkin_id          BIGINT       NOT NULL COMMENT '到访登记ID',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '同行访客档案ID',
    companion_name      VARCHAR(128) NOT NULL COMMENT '同行人姓名',
    mobile              VARCHAR(64)  DEFAULT NULL COMMENT '联系电话',
    identity_type       VARCHAR(32)  DEFAULT NULL COMMENT '证件类型',
    identity_hash       VARCHAR(64)  DEFAULT NULL COMMENT '证件摘要',
    checkin_status      VARCHAR(20)  NOT NULL DEFAULT 'CHECKED_IN'
                                    COMMENT 'CHECKED_IN/CHECKED_OUT/REJECTED',
    checkin_at          DATETIME     DEFAULT NULL COMMENT '登记时间',
    checkout_at         DATETIME     DEFAULT NULL COMMENT '离开时间',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_checkin_companion (checkin_id),
    KEY idx_gad_visitor_checkin_companion_visitor (visitor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客同行人员';

-- ============================================================
-- 05.7 通行
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_pass (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    pass_no             VARCHAR(64)  NOT NULL COMMENT '通行证编号',
    pass_type           VARCHAR(24)  NOT NULL DEFAULT 'TEMPORARY'
                                    COMMENT 'TEMPORARY/VIP/VEHICLE/CONTRACTOR/OTHER',
    checkin_id          BIGINT       NOT NULL COMMENT '到访登记ID',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客ID',
    pass_card_no        VARCHAR(64)  DEFAULT NULL COMMENT '实体卡或电子凭证编号',
    issue_at            DATETIME     NOT NULL COMMENT '发放时间',
    valid_from          DATETIME     NOT NULL COMMENT '有效开始时间',
    valid_to            DATETIME     NOT NULL COMMENT '有效结束时间（≤12 小时且不超过申报时段）',
    access_scope        JSON         DEFAULT NULL COMMENT '授权通行地点范围（区域码）',
    access_time_rule    JSON         DEFAULT NULL COMMENT '授权通行时段',
    pass_status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/RETURNED/EXPIRED/LOST/REVOKED',
    issued_by           BIGINT       NOT NULL COMMENT '发放人',
    returned_at         DATETIME     DEFAULT NULL COMMENT '归还时间',
    returned_by         BIGINT       DEFAULT NULL COMMENT '归还确认人',
    revoked_at          DATETIME     DEFAULT NULL COMMENT '撤销时间',
    revoked_by          BIGINT       DEFAULT NULL COMMENT '撤销人',
    revoke_reason       VARCHAR(500) DEFAULT NULL COMMENT '撤销原因',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_pass_no (company_id, pass_no),
    UNIQUE KEY uk_gad_visitor_pass_card (company_id, pass_card_no),
    KEY idx_gad_visitor_pass_checkin (checkin_id, pass_status),
    KEY idx_gad_visitor_pass_validity (company_id, valid_from, valid_to, pass_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客通行证（凭证自带有效期与区域码，可离线自证）';

CREATE TABLE IF NOT EXISTS gad_visitor_pass_location (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    pass_id             BIGINT       NOT NULL COMMENT '通行证ID',
    location_id         BIGINT       NOT NULL COMMENT 'md_location 地点ID',
    access_type         VARCHAR(20)  NOT NULL DEFAULT 'ALLOW' COMMENT 'ALLOW/DENY',
    valid_from          DATETIME     DEFAULT NULL COMMENT '授权开始时间',
    valid_to            DATETIME     DEFAULT NULL COMMENT '授权结束时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_pass_location (pass_id, location_id),
    KEY idx_gad_visitor_pass_location_loc (company_id, location_id, access_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客通行证地点授权';

CREATE TABLE IF NOT EXISTS gad_visitor_access_event (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    event_no            VARCHAR(64)  NOT NULL COMMENT '通行事件编号',
    checkin_id          BIGINT       DEFAULT NULL COMMENT '到访登记ID',
    pass_id             BIGINT       DEFAULT NULL COMMENT '通行证ID',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客ID',
    pass_card_no        VARCHAR(64)  DEFAULT NULL COMMENT '通行卡号',
    location_id         BIGINT       NOT NULL COMMENT '通行地点 md_location.id',
    gate_name           VARCHAR(128) DEFAULT NULL COMMENT '门岗名称',
    direction           VARCHAR(12)  NOT NULL COMMENT 'IN/OUT',
    event_at            DATETIME     NOT NULL COMMENT '通行时间',
    event_source        VARCHAR(24)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/DEVICE/API/QR',
    access_result       VARCHAR(20)  NOT NULL COMMENT 'ALLOWED/DENIED/ERROR',
    deny_reason         VARCHAR(500) DEFAULT NULL COMMENT '拒绝原因',
    device_event_id     VARCHAR(128) DEFAULT NULL COMMENT '外部设备事件ID（幂等键）',
    operator_id         BIGINT       DEFAULT NULL COMMENT '人工登记操作人',
    raw_event_snapshot  JSON         DEFAULT NULL COMMENT '原始事件数据',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_access_event_no (company_id, event_no),
    UNIQUE KEY uk_gad_visitor_access_device (company_id, device_event_id),
    KEY idx_gad_visitor_access_checkin (checkin_id, event_at),
    KEY idx_gad_visitor_access_pass (pass_id, event_at),
    KEY idx_gad_visitor_access_location (company_id, location_id, event_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客通行事件（设备事件按 device_event_id 幂等）';

CREATE TABLE IF NOT EXISTS gad_visitor_pass_history (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    pass_id             BIGINT       NOT NULL COMMENT '通行证ID',
    change_type         VARCHAR(24)  NOT NULL COMMENT 'ISSUE/EXTEND/RESTRICT/REVOKE/RETURN/LOST',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_pass_history (pass_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客通行证变更历史（追加式）';

-- ============================================================
-- 05.9 物品与车辆
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_belonging (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkin_id          BIGINT       NOT NULL COMMENT '到访登记ID',
    belonging_no        VARCHAR(64)  NOT NULL COMMENT '物品登记编号',
    belonging_type      VARCHAR(32)  NOT NULL COMMENT 'EQUIPMENT/TOOL/GOODS/PERSONAL/OTHER',
    belonging_name      VARCHAR(255) NOT NULL COMMENT '物品名称',
    specification       VARCHAR(500) DEFAULT NULL COMMENT '规格型号',
    serial_no           VARCHAR(128) DEFAULT NULL COMMENT '序列号',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '单位',
    entry_status        VARCHAR(20)  NOT NULL DEFAULT 'REGISTERED'
                                    COMMENT 'REGISTERED/APPROVED/REJECTED/EXITED',
    approval_result     VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    approved_by         BIGINT       DEFAULT NULL COMMENT '确认人',
    approved_at         DATETIME     DEFAULT NULL COMMENT '确认时间',
    exit_checked        TINYINT      NOT NULL DEFAULT 0 COMMENT '离厂是否核对',
    exit_checked_by     BIGINT       DEFAULT NULL COMMENT '离厂核对人',
    exit_checked_at     DATETIME     DEFAULT NULL COMMENT '离厂核对时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '登记人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_belonging_no (company_id, belonging_no),
    KEY idx_gad_visitor_belonging_checkin (checkin_id, entry_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客携带物品登记';

CREATE TABLE IF NOT EXISTS gad_visitor_belonging_event (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    belonging_id        BIGINT       NOT NULL COMMENT '携带物品ID',
    event_type          VARCHAR(16)  NOT NULL COMMENT 'ENTRY/EXIT',
    event_at            DATETIME     NOT NULL COMMENT '登记时间',
    quantity            DECIMAL(18,4) NOT NULL COMMENT '本次核对数量',
    checked_by          BIGINT       NOT NULL COMMENT '核对人',
    check_result        VARCHAR(20)  NOT NULL DEFAULT 'MATCHED'
                                    COMMENT 'MATCHED/DIFFERENT/EXCEPTION',
    difference_note     VARCHAR(1000) DEFAULT NULL COMMENT '差异说明',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_belonging_event (belonging_id, event_at, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客携带物品出入记录';

CREATE TABLE IF NOT EXISTS gad_visitor_vehicle (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkin_id          BIGINT       NOT NULL COMMENT '到访登记ID',
    vehicle_plate       VARCHAR(32)  NOT NULL COMMENT '车牌号码（访客申报车牌）',
    vehicle_type        VARCHAR(24)  DEFAULT NULL COMMENT 'CAR/TRUCK/MOTORCYCLE/OTHER',
    vehicle_brand       VARCHAR(64)  DEFAULT NULL COMMENT '品牌',
    vehicle_color       VARCHAR(32)  DEFAULT NULL COMMENT '颜色',
    driver_name         VARCHAR(128) DEFAULT NULL COMMENT '驾驶员',
    driver_mobile       VARCHAR(64)  DEFAULT NULL COMMENT '驾驶员电话',
    parking_required    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要停车',
    parking_location_id BIGINT       DEFAULT NULL COMMENT '停车地点 md_location.id',
    parking_space       VARCHAR(64)  DEFAULT NULL COMMENT '停车位',
    entry_at            DATETIME     DEFAULT NULL COMMENT '车辆入场时间（仅 record_source=MANUAL 时由 GAD-05 代录）',
    exit_at             DATETIME     DEFAULT NULL COMMENT '车辆离场时间（仅 record_source=MANUAL 时由 GAD-05 代录）',
    record_source       VARCHAR(16)  NOT NULL DEFAULT 'MANUAL'
                                    COMMENT 'MANUAL/GATE_SYSTEM（有道闸时进出时刻不在 GAD-05 重复存）',
    vehicle_status      VARCHAR(20)  NOT NULL DEFAULT 'REGISTERED'
                                    COMMENT 'REGISTERED/ENTERED/PARKED/EXITED/ABNORMAL',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    KEY idx_gad_visitor_vehicle_checkin (checkin_id),
    KEY idx_gad_visitor_vehicle_plate (company_id, vehicle_plate, entry_at),
    KEY idx_gad_visitor_vehicle_status (company_id, vehicle_status, entry_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客来访车辆登记（不替代 GAD-08 企业车辆档案）';

CREATE TABLE IF NOT EXISTS gad_visitor_parking_record (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    visitor_vehicle_id  BIGINT       NOT NULL COMMENT '访客车辆ID',
    parking_location_id BIGINT       NOT NULL COMMENT '停车地点 md_location.id',
    parking_space       VARCHAR(64)  DEFAULT NULL COMMENT '停车位',
    parked_at           DATETIME     NOT NULL COMMENT '停车时间',
    departed_at         DATETIME     DEFAULT NULL COMMENT '驶离时间',
    parking_status      VARCHAR(20)  NOT NULL DEFAULT 'PARKED' COMMENT 'PARKED/DEPARTED/ABNORMAL',
    recorded_by         BIGINT       DEFAULT NULL COMMENT '登记人',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_parking_vehicle (visitor_vehicle_id, parked_at),
    KEY idx_gad_visitor_parking_location (company_id, parking_location_id, parking_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客停车记录';

-- ============================================================
-- 05.10 离访
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_checkout (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkout_no         VARCHAR(64)  NOT NULL COMMENT '离厂登记编号',
    checkin_id          BIGINT       NOT NULL COMMENT '到访登记ID（一次入访至多一次有效离厂）',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客ID',
    checkout_at         DATETIME     NOT NULL COMMENT '离厂时间',
    checkout_gate_location_id BIGINT DEFAULT NULL COMMENT '离厂门岗地点ID',
    checkout_method     VARCHAR(24)  NOT NULL DEFAULT 'MANUAL'
                                    COMMENT 'MANUAL/CARD/DEVICE/QR/OTHER',
    pass_returned       TINYINT      NOT NULL DEFAULT 0 COMMENT '通行证是否归还',
    belongings_checked  TINYINT      NOT NULL DEFAULT 0 COMMENT '携带物品是否核对',
    vehicle_checked     TINYINT      NOT NULL DEFAULT 0 COMMENT '车辆是否核对',
    host_confirmed      TINYINT      NOT NULL DEFAULT 0 COMMENT '被访人是否确认结束',
    checkout_operator_id BIGINT      NOT NULL COMMENT '离厂登记操作人',
    checkout_result     VARCHAR(20)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'NORMAL/EXCEPTION/REQUIRES_REVIEW',
    exception_note      VARCHAR(1000) DEFAULT NULL COMMENT '异常说明',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_checkout_no (company_id, checkout_no),
    UNIQUE KEY uk_gad_visitor_checkout_checkin (checkin_id),
    KEY idx_gad_visitor_checkout_company (company_id, checkout_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客离厂登记（离访以出口刷证为准，接待人确认仅辅助）';

CREATE TABLE IF NOT EXISTS gad_visitor_checkout_check (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkout_id         BIGINT       NOT NULL COMMENT '离厂登记ID',
    check_item_type     VARCHAR(24)  NOT NULL COMMENT 'PASS/BELONGING/VEHICLE/OTHER',
    source_record_id    BIGINT       DEFAULT NULL COMMENT '对应业务记录ID',
    check_result        VARCHAR(20)  NOT NULL COMMENT 'MATCHED/MISSING/DIFFERENT/EXEMPTED',
    check_description   VARCHAR(1000) DEFAULT NULL COMMENT '核对说明',
    checked_by          BIGINT       NOT NULL COMMENT '核对人',
    checked_at          DATETIME     NOT NULL COMMENT '核对时间',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_checkout_check (checkout_id, check_item_type, check_result)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客离厂核对明细';

CREATE TABLE IF NOT EXISTS gad_visitor_extension (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkin_id          BIGINT       NOT NULL COMMENT '到访登记ID',
    original_leave_at   DATETIME     DEFAULT NULL COMMENT '原预计离开时间',
    requested_leave_at  DATETIME     NOT NULL COMMENT '申请延长至',
    extension_reason    VARCHAR(1000) NOT NULL COMMENT '延期原因',
    requested_by        BIGINT       NOT NULL COMMENT '申请人',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    confirm_result      VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/APPROVED/REJECTED/CANCELLED',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    PRIMARY KEY (id),
    KEY idx_gad_visitor_extension_checkin (checkin_id, status),
    KEY idx_gad_visitor_extension_company (company_id, status, requested_leave_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客延期离厂记录';

-- ============================================================
-- 05.11 异常与限制名单
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_exception (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    exception_no        VARCHAR(64)  NOT NULL COMMENT '异常编号',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客ID',
    appointment_id      BIGINT       DEFAULT NULL COMMENT '来访单ID',
    checkin_id          BIGINT       DEFAULT NULL COMMENT '到访登记ID',
    exception_type      VARCHAR(32)  NOT NULL
                                    COMMENT 'IDENTITY/ACCESS/PASS/BELONGING/VEHICLE/OVERTIME/SECURITY/OTHER',
    severity            VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM' COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    description         VARCHAR(2000) NOT NULL COMMENT '异常描述',
    occurred_at         DATETIME     NOT NULL COMMENT '发生时间',
    reported_by         BIGINT       NOT NULL COMMENT '报告人',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '处理责任人',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/PROCESSING/RESOLVED/CLOSED',
    resolution          VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    resolved_by         BIGINT       DEFAULT NULL COMMENT '处理人',
    resolved_at         DATETIME     DEFAULT NULL COMMENT '处理时间',
    verified_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '复核时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_exception_no (company_id, exception_no),
    KEY idx_gad_visitor_exception_visitor (visitor_id, occurred_at),
    KEY idx_gad_visitor_exception_checkin (checkin_id, status),
    KEY idx_gad_visitor_exception_company (company_id, status, severity, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客异常事件（异常处理记录长期保留）';

CREATE TABLE IF NOT EXISTS gad_visitor_restriction (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID（公司级限制只在本公司生效）',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客档案ID',
    visitor_name        VARCHAR(128) NOT NULL COMMENT '访客姓名快照',
    identity_type       VARCHAR(32)  DEFAULT NULL COMMENT '证件类型',
    identity_hash       VARCHAR(64)  DEFAULT NULL COMMENT '证件摘要',
    mobile_hash         VARCHAR(64)  DEFAULT NULL COMMENT '手机号摘要',
    restriction_type    VARCHAR(24)  NOT NULL COMMENT 'DENY/REVIEW/RESTRICTED_ACCESS',
    reason_code         VARCHAR(32)  NOT NULL DEFAULT 'OTHER'
                                    COMMENT 'SECURITY_VIOLATION/HARASSMENT/LEGAL_RECORD/OTHER',
    restriction_reason  VARCHAR(2000) NOT NULL COMMENT '限制依据及原因',
    evidence_ref        VARCHAR(500) DEFAULT NULL COMMENT '依据（附件引用/事件单号）',
    source_exception_id BIGINT       DEFAULT NULL COMMENT '来源异常事件ID',
    scope               VARCHAR(16)  NOT NULL DEFAULT 'COMPANY' COMMENT 'COMPANY/GROUP（默认不跨公司）',
    effective_from      DATETIME     NOT NULL COMMENT '生效时间',
    effective_to        DATETIME     DEFAULT NULL COMMENT '失效时间（默认 1 年，到期自动失效）',
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/ACTIVE/EXPIRED/REVOKED',
    proposed_by         BIGINT       NOT NULL COMMENT '提出人',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工复核确认人（审批人）',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '复核确认时间',
    revoke_reason       VARCHAR(1000) DEFAULT NULL COMMENT '解除原因',
    revoked_by          BIGINT       DEFAULT NULL COMMENT '解除人',
    revoked_at          DATETIME     DEFAULT NULL COMMENT '解除时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    KEY idx_gad_visitor_restriction_visitor (company_id, visitor_id, status),
    KEY idx_gad_visitor_restriction_identity (company_id, identity_type, identity_hash, status),
    KEY idx_gad_visitor_restriction_mobile (company_id, mobile_hash, status),
    KEY idx_gad_visitor_restriction_period (company_id, status, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客限制名单（四要素必填：原因/期限/审批人/依据；到期自动失效）';

CREATE TABLE IF NOT EXISTS gad_visitor_restriction_review (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    restriction_id      BIGINT       NOT NULL COMMENT '限制记录ID',
    review_action       VARCHAR(24)  NOT NULL COMMENT 'CONFIRM/REJECT/EXTEND/REVOKE',
    review_result       VARCHAR(20)  NOT NULL COMMENT 'APPROVED/REJECTED',
    reviewer_id         BIGINT       NOT NULL COMMENT '复核人',
    review_reason       VARCHAR(1000) DEFAULT NULL COMMENT '复核说明',
    reviewed_at         DATETIME     NOT NULL COMMENT '复核时间',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_restriction_review (restriction_id, reviewed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客限制名单复核历史（追加式，不得删除限制记录）';

-- ============================================================
-- 公共追溯 / 审计
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_business_history (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    business_type       VARCHAR(32)  NOT NULL COMMENT 'VISITOR/APPOINTMENT/CHECKIN/PASS/CHECKOUT/RECEPTION/EXCEPTION',
    business_id         BIGINT       NOT NULL COMMENT '业务ID',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'CREATE/UPDATE/CONFIRM/CANCEL/STATUS_CHANGE/REVOKE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_business_history (company_id, business_type, business_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客业务变更历史（追加式）';

CREATE TABLE IF NOT EXISTS gad_visitor_data_access_log (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '访客ID',
    data_type           VARCHAR(32)  NOT NULL COMMENT 'IDENTITY/MOBILE/EMAIL/ATTACHMENT/PROFILE',
    access_action       VARCHAR(24)  NOT NULL COMMENT 'VIEW/EXPORT/DOWNLOAD/UPDATE',
    access_reason       VARCHAR(1000) DEFAULT NULL COMMENT '访问原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    access_result       VARCHAR(20)  NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/DENIED/FAILED',
    accessed_at         DATETIME     NOT NULL COMMENT '访问时间',
    client_ip           VARCHAR(64)  DEFAULT NULL COMMENT '来源IP',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_visitor_data_access_visitor (visitor_id, accessed_at),
    KEY idx_gad_visitor_data_access_operator (company_id, operator_id, accessed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客敏感资料访问审计（追加式）';

-- ============================================================
-- 05.12 导入 / 导出
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_visitor_import_batch (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    batch_no            VARCHAR(64)  NOT NULL COMMENT '导入批次号',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '原始文件附件关系ID',
    import_type         VARCHAR(24)  NOT NULL DEFAULT 'VISITOR' COMMENT 'VISITOR',
    total_count         INT          NOT NULL DEFAULT 0 COMMENT '总行数',
    success_count       INT          NOT NULL DEFAULT 0 COMMENT '成功数',
    failure_count       INT          NOT NULL DEFAULT 0 COMMENT '失败数',
    batch_status        VARCHAR(24)  NOT NULL DEFAULT 'UPLOADED'
                                    COMMENT 'UPLOADED/PRECHECKED/CONFIRMED/PROCESSING/COMPLETED/FAILED/CANCELLED',
    uploaded_by         BIGINT       NOT NULL COMMENT '上传人',
    uploaded_at         DATETIME     NOT NULL COMMENT '上传时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '导入确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    result_summary      JSON         DEFAULT NULL COMMENT '导入结果摘要',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_import_batch (company_id, batch_no),
    KEY idx_gad_visitor_import_batch_status (company_id, batch_status, uploaded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客导入批次（只允许低敏历史台账迁移，禁止导入证件号）';

CREATE TABLE IF NOT EXISTS gad_visitor_import_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    batch_id            BIGINT       NOT NULL COMMENT '导入批次ID',
    line_no             INT          NOT NULL COMMENT '原文件行号',
    source_key          VARCHAR(128) DEFAULT NULL COMMENT '来源系统记录键',
    source_snapshot     JSON         NOT NULL COMMENT '原始行数据',
    normalized_snapshot JSON         DEFAULT NULL COMMENT '标准化数据',
    target_visitor_id   BIGINT       DEFAULT NULL COMMENT '生成访客ID',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/VALID/INVALID/IMPORTED/SKIPPED',
    error_message       VARCHAR(2000) DEFAULT NULL COMMENT '错误信息',
    idempotency_key     VARCHAR(128) NOT NULL COMMENT '明细幂等键',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_import_line (batch_id, line_no),
    UNIQUE KEY uk_gad_visitor_import_idempotency (idempotency_key),
    KEY idx_gad_visitor_import_line_status (batch_id, line_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客导入明细';

CREATE TABLE IF NOT EXISTS gad_visitor_export_task (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    export_no           VARCHAR(64)  NOT NULL COMMENT '导出任务编号',
    export_type         VARCHAR(32)  NOT NULL COMMENT 'VISITOR/APPOINTMENT/CHECKIN/ACCESS/EXCEPTION',
    query_snapshot      JSON         NOT NULL COMMENT '查询条件快照',
    field_snapshot      JSON         NOT NULL COMMENT '导出字段快照（白名单，永不含证件号）',
    masking_config      JSON         DEFAULT NULL COMMENT '脱敏配置',
    export_status       VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/PROCESSING/COMPLETED/FAILED/EXPIRED',
    requested_by        BIGINT       NOT NULL COMMENT '申请人',
    requested_at        DATETIME     NOT NULL COMMENT '申请时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '导出文件附件关系ID',
    expires_at          DATETIME     DEFAULT NULL COMMENT '下载有效期',
    failure_reason      VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    result_row_count    INT          NOT NULL DEFAULT 0 COMMENT '脱敏结果行数',
    result_snapshot     JSON         DEFAULT NULL COMMENT '脱敏结果快照（不含证件号明文，到期清空）',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_visitor_export_no (company_id, export_no),
    KEY idx_gad_visitor_export_status (company_id, export_status, requested_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD访客导出任务（禁止导出证件号明文，无例外）';
