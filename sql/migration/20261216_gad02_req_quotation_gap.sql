-- ============================================================
-- GAD-02 请购 / 供应商关联：按设计文档冻结条款补齐 schema 缺口
--
-- 依据（deploy/gad/01-设计文档，v1.1 冻结条款）：
--   02.1.3 §0 G1：明细 delivery_location_id 必填（主单仅作默认带出，不得据主单推断归属）
--   02.1.3 D05 ：明细 required_date 默认取主单、可逐行覆盖
--   02.1.3 D06/G9：明细 attachment_ids 附件引用
--   02.1.3 §变更：budget_absent_reason（预算未建档时的说明）
--   02.1.3 §留痕：gad_purchase_request_change 变更前后快照（ARCH-03 之外的独立变更表）
--   02.1.2 §5.1 Q5/Q6 + §5.2：报价作废 is_void/void_reason、更正 is_corrected/
--                corrected_from_id/correct_reason（更正链仅一层，原记录必须保留）
--   02.1.2 §有效报价取数：valid_to>=今日 AND is_confirmed=1 AND is_void=0 AND is_corrected=0
--
-- 现状：20261216_gad02_procurement_flow.sql 建表时只落了主单级同名列与报价基础列，
--   上述明细/报价列与变更表缺失，导致代码只能「作废=逻辑删除、更正=新增」降级实现，
--   与 G4「历史报价不得覆盖或删除」不符，故补本迁移。
-- 幂等：逐列/逐表判存在；四张目标表当前均为空表，加列无回填成本。
-- 回滚（仅回滚本批）：
--   ALTER TABLE gad_purchase_request_line DROP COLUMN delivery_location_id, DROP COLUMN required_date, DROP COLUMN attachment_ids;
--   ALTER TABLE gad_purchase_request DROP COLUMN budget_absent_reason;
--   ALTER TABLE gad_item_quotation DROP COLUMN is_confirmed, DROP COLUMN is_void, DROP COLUMN void_reason,
--         DROP COLUMN is_corrected, DROP COLUMN corrected_from_id, DROP COLUMN correct_reason;
--   DROP TABLE IF EXISTS gad_purchase_request_change;
-- ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------ 1) 请购明细三列
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_purchase_request_line' AND column_name = 'delivery_location_id');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_purchase_request_line ADD COLUMN delivery_location_id bigint DEFAULT NULL COMMENT ''本行交付地点（02.1.3 G1 必填，服务层裁决；默认取主单）'' AFTER preferred_supplier_id',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_purchase_request_line' AND column_name = 'required_date');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_purchase_request_line ADD COLUMN required_date date DEFAULT NULL COMMENT ''明细需求日期（D05：默认取主单 required_date，可覆盖）'' AFTER delivery_location_id',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_purchase_request_line' AND column_name = 'attachment_ids');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_purchase_request_line ADD COLUMN attachment_ids json DEFAULT NULL COMMENT ''明细附件引用（fileId 列表，D06/G9）'' AFTER remark',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------ 2) 请购主单预算说明
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_purchase_request' AND column_name = 'budget_absent_reason');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_purchase_request ADD COLUMN budget_absent_reason varchar(500) DEFAULT NULL COMMENT ''预算缺失说明（budget_state=BUDGET_MISSING 时必填）'' AFTER budget_ref',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------ 3) 报价作废/更正/确认列
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_quotation' AND column_name = 'is_confirmed');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_quotation ADD COLUMN is_confirmed tinyint NOT NULL DEFAULT 0 COMMENT ''是否已确认（0未确认 1已确认）；确认动作写 gad_review_record（Q4）'' AFTER source_type',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_quotation' AND column_name = 'is_void');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_quotation ADD COLUMN is_void tinyint NOT NULL DEFAULT 0 COMMENT ''是否作废（0否 1是）；作废不新增记录（02.1.2 §5.2）'' AFTER is_confirmed',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_quotation' AND column_name = 'void_reason');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_quotation ADD COLUMN void_reason varchar(500) DEFAULT NULL COMMENT ''作废原因（作废必填）'' AFTER is_void',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_quotation' AND column_name = 'is_corrected');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_quotation ADD COLUMN is_corrected tinyint NOT NULL DEFAULT 0 COMMENT ''是否已被更正（0否 1是）；原记录保留（G4）'' AFTER void_reason',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_quotation' AND column_name = 'corrected_from_id');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_quotation ADD COLUMN corrected_from_id bigint DEFAULT NULL COMMENT ''更正来源报价ID（更正链仅一层，Q6）'' AFTER is_corrected',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_quotation' AND column_name = 'correct_reason');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_quotation ADD COLUMN correct_reason varchar(500) DEFAULT NULL COMMENT ''更正原因（更正必填）'' AFTER corrected_from_id',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 当前有效报价取数索引（公司 + 物品 + 供应商 + 有效期）
SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_quotation' AND index_name = 'idx_gad_quotation_current');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_quotation ADD KEY idx_gad_quotation_current (company_id, item_id, supplier_id, valid_to)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------ 4) 请购变更留痕表
CREATE TABLE IF NOT EXISTS gad_purchase_request_change (
    id                BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id        BIGINT       NOT NULL COMMENT '所属公司ID',
    request_id        BIGINT       NOT NULL COMMENT '请购单ID（gad_purchase_request.id）',
    change_no         VARCHAR(64)  NOT NULL COMMENT '变更编号（GAD-PC-XXXXXX）',
    change_type       VARCHAR(32)  NOT NULL COMMENT '变更类型：QTY/PRICE/ITEM/DATE/LOCATION/OTHER，需重审类型见 02.1.3 §变更',
    before_snapshot   JSON         DEFAULT NULL COMMENT '变更前快照（主单+受影响明细）',
    after_snapshot    JSON         DEFAULT NULL COMMENT '变更后快照',
    change_reason     VARCHAR(500) NOT NULL COMMENT '变更原因（必填）',
    applicant_id      BIGINT       NOT NULL COMMENT '变更申请人',
    review_status     VARCHAR(24)  NOT NULL DEFAULT 'SUBMITTED' COMMENT '变更审核状态：SUBMITTED/APPROVED/REJECTED',
    review_record_id  BIGINT       DEFAULT NULL COMMENT '关联 gad_review_record.id（Q4 同口径留痕）',
    reviewer_id       BIGINT       DEFAULT NULL COMMENT '审核人',
    reviewed_at       DATETIME(3)  DEFAULT NULL COMMENT '审核时间',
    remark            VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by        BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by        BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at        DATETIME(3)  DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3),
    version_no        INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag          CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_pr_change_no (company_id, change_no),
    KEY idx_gad_pr_change_request (request_id, review_status),
    KEY idx_gad_pr_change_company (company_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD请购变更留痕（前后快照，02.1.3 §变更；历史不得覆盖删除）';

-- ------------------------------------------------------------ 5) 报价/变更发号规则
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT x.id, x.rule_code, x.rule_name, x.business_type, 1, 100, NULL,
       'NEVER', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, x.remark,
       'admin', NOW(), 'admin', NOW(), '0'
FROM (
    SELECT 202612161600000014 AS id, 'GAD_ITEM_QUOTATION' AS rule_code, 'GAD报价编号' AS rule_name,
           'GAD_ITEM_QUOTATION' AS business_type, 'GAD-QT-XXXXXX（02.1.2 报价登记）' AS remark
    UNION ALL SELECT 202612161600000015, 'GAD_PURCHASE_REQUEST_CHANGE', 'GAD请购变更编号',
           'GAD_PURCHASE_REQUEST_CHANGE', 'GAD-PC-XXXXXX（02.1.3 请购变更）'
) x
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = x.rule_code
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612161600000201 AS id, 'GAD_ITEM_QUOTATION' AS rule_code, 'qt_prefix' AS segment_code,
           '报价前缀' AS segment_name, 'FIXED' AS segment_type, 'GAD-QT' AS segment_value,
           1 AS segment_order, '固定前缀 GAD-QT' AS remark
    UNION ALL SELECT 202612161600000202, 'GAD_ITEM_QUOTATION', 'qt_seq', '报价流水号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612161600000203, 'GAD_PURCHASE_REQUEST_CHANGE', 'pc_prefix', '请购变更前缀',
           'FIXED', 'GAD-PC', 1, '固定前缀 GAD-PC'
    UNION ALL SELECT 202612161600000204, 'GAD_PURCHASE_REQUEST_CHANGE', 'pc_seq', '请购变更流水号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

-- ------------------------------------------------------------ 6) 自校验
SELECT (SELECT COUNT(*) FROM information_schema.columns
         WHERE table_schema = DATABASE()
           AND ((table_name = 'gad_purchase_request_line'
                   AND column_name IN ('delivery_location_id','required_date','attachment_ids'))
             OR (table_name = 'gad_purchase_request' AND column_name = 'budget_absent_reason')
             OR (table_name = 'gad_item_quotation'
                   AND column_name IN ('is_confirmed','is_void','void_reason',
                                        'is_corrected','corrected_from_id','correct_reason')))) AS cols_ok,
       (SELECT COUNT(*) FROM information_schema.tables
         WHERE table_schema = DATABASE() AND table_name = 'gad_purchase_request_change') AS change_table_ok,
       (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_ITEM_QUOTATION','GAD_PURCHASE_REQUEST_CHANGE')) AS rules_ok;
