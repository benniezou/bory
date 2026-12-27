-- ============================================================================
-- 20261222_crm_11_file_business_ext.sql
-- BORY CRM 统一文件业务种子（P4 第二切片：报价 / 合同 / 应收回款 / 发票 / 服务单）
--
-- 一、用途
--   补全 CRM 在统一文件管理模块（ADM-01）中剩余 10 类业务类型与对应附件用途：
--     sys_file_business_type  10 条（id 9000104 ~ 9000113）
--     sys_file_attachment_type 10 条（id 9100104 ~ 9100113，每类业务挂 1 个 ATTACHMENT 通用附件类型）
--   与 20261222_crm_09_file_business.sql 已落地的 3 类（CRM_CUSTOMER / CRM_FOLLOWUP_PLAN /
--   CRM_CUSTOMER_ACTIVITY，id 9000101~9000103 / 9100101~9100103）共同覆盖 CRM 全部 13 类业务。
--
-- 二、口径依据
--   1) 20261222_crm_08_init.sql 头部列出的 13 条 CRM 业务编号规则编码（与统一文件业务类型一一对应）：
--      CRM_CUSTOMER / CRM_FOLLOWUP_PLAN / CRM_CUSTOMER_ACTIVITY（已在 09 落地）；
--      本次补齐 10 类：CRM_QUOTE、CRM_QUOTE_VERSION、CRM_CONTRACT、CRM_CONTRACT_CHANGE、
--      CRM_RECEIVABLE_PLAN、CRM_RECEIVABLE_ADJUSTMENT、CRM_PAYMENT、CRM_COLLECTION_FOLLOWUP、
--      CRM_INVOICE_APPLICATION、CRM_SERVICE_TICKET。
--   2) 表结构依据 20261220_unified_file_schema.sql：
--      sys_file_business_type(id, business_type, business_name, module_code, status,
--        max_file_count, max_file_size, allow_file_category)
--      sys_file_attachment_type(id, business_type, attachment_type, attachment_name,
--        status, max_count, sort_order)
--   3) 字段取值沿用 09 文件风格：module_code='CRM'、status='ENABLED'、
--      max_file_count=0、max_file_size=0、allow_file_category=''（不限制，沿用全局配置）；
--      附件用途统一 attachment_type='ATTACHMENT'、max_count=10、sort_order=1。
--
-- 三、ID 占用段
--   sys_file_business_type：9000104 ~ 9000113
--   sys_file_attachment_type：9100104 ~ 9100113
--   冲突核查：全 sql/ 既有迁移已占用 9000001~9000005（GAD 印章 / HRM 员工）、
--   9000101~9000103 与 9100101~9100103（CRM 第一切片），9100001~9100005（GAD / HRM）；
--   本文件所取 9000104~9000113、9100104~9100113 均未被占用，无主键/唯一键冲突。
--   唯一键：sys_file_business_type.uk_business_type(business_type)、
--          sys_file_attachment_type.uk_business_attachment(business_type, attachment_type)。
--
-- 四、幂等策略
--   全部使用 INSERT ... SELECT ... WHERE NOT EXISTS 双守卫，可重复执行，不产生第二行、不改动既有行：
--     - 业务类型：business_type 或 id 任一已存在则跳过；
--     - 附件类型：(business_type, attachment_type='ATTACHMENT') 或 id 任一已存在则跳过。
--
-- 五、回滚建议（确认无业务文件引用后手工执行，默认注释，不在本脚本执行）
--   DELETE FROM sys_file_attachment_type
--    WHERE (business_type, attachment_type) IN (
--      ('CRM_QUOTE', 'ATTACHMENT'), ('CRM_QUOTE_VERSION', 'ATTACHMENT'),
--      ('CRM_CONTRACT', 'ATTACHMENT'), ('CRM_CONTRACT_CHANGE', 'ATTACHMENT'),
--      ('CRM_RECEIVABLE_PLAN', 'ATTACHMENT'), ('CRM_RECEIVABLE_ADJUSTMENT', 'ATTACHMENT'),
--      ('CRM_PAYMENT', 'ATTACHMENT'), ('CRM_COLLECTION_FOLLOWUP', 'ATTACHMENT'),
--      ('CRM_INVOICE_APPLICATION', 'ATTACHMENT'), ('CRM_SERVICE_TICKET', 'ATTACHMENT')
--    )
--      OR id BETWEEN 9100104 AND 9100113;
--   DELETE FROM sys_file_business_type
--    WHERE business_type IN (
--      'CRM_QUOTE', 'CRM_QUOTE_VERSION', 'CRM_CONTRACT', 'CRM_CONTRACT_CHANGE',
--      'CRM_RECEIVABLE_PLAN', 'CRM_RECEIVABLE_ADJUSTMENT', 'CRM_PAYMENT',
--      'CRM_COLLECTION_FOLLOWUP', 'CRM_INVOICE_APPLICATION', 'CRM_SERVICE_TICKET'
--    )
--       OR id BETWEEN 9000104 AND 9000113;
--
-- 六、后置校验（只读，按需手工执行，不在本脚本执行）
--   SELECT id, business_type, business_name, module_code, status
--     FROM sys_file_business_type WHERE module_code = 'CRM' ORDER BY id;
--   预期：13 行（09 的 3 行 + 本次 10 行）。
--   SELECT id, business_type, attachment_type, attachment_name, status, max_count, sort_order
--     FROM sys_file_attachment_type
--    WHERE business_type LIKE 'CRM_%' ORDER BY id;
--   预期：13 行。
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) 统一文件业务类型（10 条：9000104 ~ 9000113）
-- ---------------------------------------------------------------------------
INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000104, 'CRM_QUOTE', 'CRM销售报价', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_QUOTE')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000104);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000105, 'CRM_QUOTE_VERSION', 'CRM报价版本', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_QUOTE_VERSION')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000105);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000106, 'CRM_CONTRACT', 'CRM销售合同', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_CONTRACT')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000106);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000107, 'CRM_CONTRACT_CHANGE', 'CRM合同变更', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_CONTRACT_CHANGE')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000107);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000108, 'CRM_RECEIVABLE_PLAN', 'CRM应收计划', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_RECEIVABLE_PLAN')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000108);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000109, 'CRM_RECEIVABLE_ADJUSTMENT', 'CRM应收调整', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_RECEIVABLE_ADJUSTMENT')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000109);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000110, 'CRM_PAYMENT', 'CRM付款申报', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_PAYMENT')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000110);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000111, 'CRM_COLLECTION_FOLLOWUP', 'CRM催收跟进', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_COLLECTION_FOLLOWUP')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000111);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000112, 'CRM_INVOICE_APPLICATION', 'CRM开票申请', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_INVOICE_APPLICATION')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000112);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000113, 'CRM_SERVICE_TICKET', 'CRM客户服务单', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_SERVICE_TICKET')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000113);

-- ---------------------------------------------------------------------------
-- 2) 统一文件附件用途（10 条：9100104 ~ 9100113，每类业务一个 ATTACHMENT 通用附件）
-- ---------------------------------------------------------------------------
INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100104, 'CRM_QUOTE', 'ATTACHMENT', '报价单附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_QUOTE' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100104);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100105, 'CRM_QUOTE_VERSION', 'ATTACHMENT', '报价版本附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_QUOTE_VERSION' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100105);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100106, 'CRM_CONTRACT', 'ATTACHMENT', '合同文件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_CONTRACT' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100106);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100107, 'CRM_CONTRACT_CHANGE', 'ATTACHMENT', '合同变更附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_CONTRACT_CHANGE' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100107);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100108, 'CRM_RECEIVABLE_PLAN', 'ATTACHMENT', '应收计划附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_RECEIVABLE_PLAN' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100108);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100109, 'CRM_RECEIVABLE_ADJUSTMENT', 'ATTACHMENT', '应收调整附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_RECEIVABLE_ADJUSTMENT' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100109);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100110, 'CRM_PAYMENT', 'ATTACHMENT', '付款凭证', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_PAYMENT' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100110);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100111, 'CRM_COLLECTION_FOLLOWUP', 'ATTACHMENT', '催收附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_COLLECTION_FOLLOWUP' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100111);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100112, 'CRM_INVOICE_APPLICATION', 'ATTACHMENT', '开票申请附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_INVOICE_APPLICATION' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100112);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100113, 'CRM_SERVICE_TICKET', 'ATTACHMENT', '服务单附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_SERVICE_TICKET' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100113);
