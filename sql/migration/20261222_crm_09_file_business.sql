-- ============================================================================
-- CRM 统一文件业务种子（P4 第一切片：客户 / 跟进计划 / 客户活动）
-- 说明：
--   1) 仅在隔离库验证，未登记 deploy/scripts/register-migration.sh，未在生产库执行；
--   2) 幂等：business_type 与 id 双重 NOT EXISTS，重复执行不产生第二行、不改动既有行；
--   3) 每类业务各挂一个通用附件类型 ATTACHMENT（不影响后续细分扩展）。
-- ============================================================================

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000101, 'CRM_CUSTOMER', 'CRM客户', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_CUSTOMER')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000101);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000102, 'CRM_FOLLOWUP_PLAN', 'CRM跟进计划', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_FOLLOWUP_PLAN')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000102);

INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000103, 'CRM_CUSTOMER_ACTIVITY', 'CRM客户活动', 'CRM', 'ENABLED', 0, 0, ''
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'CRM_CUSTOMER_ACTIVITY')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000103);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100101, 'CRM_CUSTOMER', 'ATTACHMENT', '客户附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_CUSTOMER' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100101);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100102, 'CRM_FOLLOWUP_PLAN', 'ATTACHMENT', '跟进计划附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_FOLLOWUP_PLAN' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100102);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100103, 'CRM_CUSTOMER_ACTIVITY', 'ATTACHMENT', '客户活动附件', 'ENABLED', 10, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'CRM_CUSTOMER_ACTIVITY' AND attachment_type = 'ATTACHMENT'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100103);
