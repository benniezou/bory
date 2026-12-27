-- ============================================================================
-- 20261222_crm_10_menu_permissions.sql
-- BORY CRM 菜单与权限种子（只写 sys_menu，共 20 条：1 根目录 + 8 页面 + 11 按钮）
--
-- 一、用途
--   为 BORY CRM 初始化左侧菜单树与权限标识：CRM 根目录、8 个业务页面菜单（C）、
--   11 个操作按钮权限（F），覆盖 CRM-09.6 全部 18 个权限编码。
--   本文件只生成菜单与权限，不写 sys_role_menu，不改变任何既有角色授权；
--   角色授权由后续独立迁移或后台配置。
--
-- 二、口径依据
--   CRM-09.6《后端与前端开发基线设计》§四 权限设计、§五 前端菜单与页面结构；
--   页面 component 与 09.6 前端目录 src/views/crm/* 对齐（页面路由为 crm/<模块>/index）。
--   - 根目录（M）：CRM客户关系管理，parent_id=0，order_num=80，path='crm'，component=NULL
--   - 页面菜单（C，order_num 1..8，父级为 CRM 根目录）：
--       客户管理   path=customer    component=crm/customer/index    perms=crm:customer:list
--       客户跟进   path=followup    component=crm/followup/index    perms=crm:customer:list
--       销售报价   path=quote       component=crm/quote/index       perms=crm:quote:list
--       销售合同   path=contract    component=crm/contract/index    perms=crm:contract:list
--       应收与回款 path=receivable  component=crm/receivable/index  perms=crm:receivable:list
--       发票管理   path=invoice     component=crm/invoice/index     perms=crm:invoice:list
--       客户服务   path=service     component=crm/service/index     perms=crm:service:list
--       经营分析   path=analysis    component=crm/analysis/index    perms=crm:analysis:view
--   - 按钮菜单（F，order_num 在每个页面下递增，父级为对应页面菜单）：
--       客户管理：客户新增 crm:customer:add、客户修改 crm:customer:edit、客户停用 crm:customer:status
--       销售报价：报价提交 crm:quote:submit、报价确认 crm:quote:confirm
--       销售合同：合同审批 crm:contract:approve、合同变更 crm:contract:change
--       应收与回款：应收调整 crm:receivable:adjust
--       发票管理：发票审批 crm:invoice:approve
--       客户服务：服务分派 crm:service:assign、服务处理 crm:service:process
--   说明：按 BORY 菜单范式，页面菜单（C）承载 list/view 权限码，按钮菜单（F）承载其余操作权限码；
--         09.6 §四 的 18 个权限码在 C+F 中全部存在且与 09.6 完全一致，不新增未定义权限码。
--         crm:customer:list 由「客户管理」「客户跟进」两个页面共用（09.6 客户跟进复用客户查询权限，
--         与后端 CrmFollowupController 使用 crm:customer:list/edit 的现状一致）。
--
-- 三、菜单 ID 占用段
--   202612221600100001 ~ 202612221600100801（18 位 BIGINT，与 08_init 编号种子同前缀段）：
--     - 202612221600100001                              根目录（M）
--     - 202612221600100101/201/301/401/501/601/701/801  页面（C）
--     - 202612221600100111~113 / 311~312 / 411~412 / 511 / 611 / 711~712  按钮（F）
--   冲突核查（对全 sql/ 既有迁移与备份结构核对）：
--     - 2026122216001xxxxx 段此前未被占用；08_init 编号规则占用 202612221600000101~202612221600001305；
--     - sys_menu 既有低位 menu_id（<= 7959 等）与 2026122216001xxxxx 不冲突；
--     - 权限码 crm、crm:* 与 2026122216001xxxxx 段在既有 sql/ 菜单种子中均未出现；route_name 统一留空 ''，无冲突；
--     - 8 个页面 path（customer/followup/quote/contract/receivable/invoice/service/analysis）
--       挂在新建 CRM 根目录（path=crm）下，完整路由为 /crm/<path>；
--       既有菜单仅在其它父目录下使用过 contract 等同名路径，父级不同不构成冲突。
--
-- 四、幂等策略
--   全部使用 INSERT ... SELECT ... WHERE NOT EXISTS 守卫，可重复执行，不产生重复行、不报主键冲突：
--     - 根目录：menu_id 或 perms='crm' 或 (parent_id=0 AND path='crm' AND menu_type='M') 已存在则跳过；
--     - 页面：menu_id 或 (parent_id + path + menu_type='C') 已存在则跳过
--       （客户跟进与客户管理共用 crm:customer:list，故页面不以 perms 单独判重）；
--     - 按钮：menu_id 或 perms 已存在则跳过。
--
-- 五、回滚建议（人工确认无角色授权引用后手工执行，默认注释，不在本脚本执行）
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 202612221600100001 AND 202612221600100801;
--   DELETE FROM sys_menu
--    WHERE menu_id BETWEEN 202612221600100001 AND 202612221600100801
--      AND (perms = 'crm' OR perms LIKE 'crm:%');
--
-- 六、后置校验（只读，按需手工执行，不在本脚本执行）
--   SELECT menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon
--     FROM sys_menu
--    WHERE menu_id BETWEEN 202612221600100001 AND 202612221600100801
--    ORDER BY menu_id;
--   预期：20 行（1 M + 8 C + 11 F），09.6 的 18 个权限码全部出现。
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) 根目录：CRM客户关系管理（M）
-- ---------------------------------------------------------------------------
SET @crm_root_menu_id := 202612221600100001;

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
     is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT @crm_root_menu_id, 'CRM客户关系管理', 0, 80, 'crm', NULL, NULL, '',
       1, 0, 'M', '0', '0', 'crm', 'peoples', 'admin', NOW(), 'CRM客户关系管理目录'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_menu m
    WHERE m.menu_id = @crm_root_menu_id
       OR m.perms = 'crm'
       OR (m.parent_id = 0 AND m.path = 'crm' AND m.menu_type = 'M')
);

SET @crm_dir := (SELECT menu_id FROM sys_menu WHERE perms = 'crm' LIMIT 1);

-- ---------------------------------------------------------------------------
-- 2) 页面菜单（C）：8 个业务页面（父级为 CRM 根目录）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
     is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, @crm_dir, x.order_num, x.path, x.component, NULL, '',
       1, 0, 'C', '0', '0', x.perms, x.icon, 'admin', NOW(), x.remark
FROM (
    SELECT 202612221600100101 AS menu_id, '客户管理' AS menu_name, 1 AS order_num,
           'customer' AS path, 'crm/customer/index' AS component,
           'crm:customer:list' AS perms, 'people' AS icon,
           'CRM客户档案、联系人与地址' AS remark
    UNION ALL SELECT 202612221600100201, '客户跟进', 2, 'followup', 'crm/followup/index',
           'crm:customer:list', 'guide', 'CRM跟进计划与客户活动（复用客户查询权限）'
    UNION ALL SELECT 202612221600100301, '销售报价', 3, 'quote', 'crm/quote/index',
           'crm:quote:list', 'form', 'CRM销售报价与报价版本'
    UNION ALL SELECT 202612221600100401, '销售合同', 4, 'contract', 'crm/contract/index',
           'crm:contract:list', 'clipboard', 'CRM销售合同、合同变更与审批'
    UNION ALL SELECT 202612221600100501, '应收与回款', 5, 'receivable', 'crm/receivable/index',
           'crm:receivable:list', 'money', 'CRM应收计划、调整、付款申报、催收与ERP到账'
    UNION ALL SELECT 202612221600100601, '发票管理', 6, 'invoice', 'crm/invoice/index',
           'crm:invoice:list', 'documentation', 'CRM开票申请与ERP发票'
    UNION ALL SELECT 202612221600100701, '客户服务', 7, 'service', 'crm/service/index',
           'crm:service:list', 'message', 'CRM客户服务单、分派与处理'
    UNION ALL SELECT 202612221600100801, '经营分析', 8, 'analysis', 'crm/analysis/index',
           'crm:analysis:view', 'chart', 'CRM经营驾驶舱与统计分析'
) x
WHERE @crm_dir IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM sys_menu m
      WHERE m.menu_id = x.menu_id
         OR (m.parent_id = @crm_dir AND m.path = x.path AND m.menu_type = 'C')
  );

-- 解析页面菜单 ID（供按钮菜单挂接父级，兼容重复执行/既有根目录 ID 不同的场景）
SET @crm_customer_menu   := (SELECT menu_id FROM sys_menu WHERE parent_id = @crm_dir AND path = 'customer' AND menu_type = 'C' LIMIT 1);
SET @crm_quote_menu      := (SELECT menu_id FROM sys_menu WHERE parent_id = @crm_dir AND path = 'quote' AND menu_type = 'C' LIMIT 1);
SET @crm_contract_menu   := (SELECT menu_id FROM sys_menu WHERE parent_id = @crm_dir AND path = 'contract' AND menu_type = 'C' LIMIT 1);
SET @crm_receivable_menu := (SELECT menu_id FROM sys_menu WHERE parent_id = @crm_dir AND path = 'receivable' AND menu_type = 'C' LIMIT 1);
SET @crm_invoice_menu    := (SELECT menu_id FROM sys_menu WHERE parent_id = @crm_dir AND path = 'invoice' AND menu_type = 'C' LIMIT 1);
SET @crm_service_menu    := (SELECT menu_id FROM sys_menu WHERE parent_id = @crm_dir AND path = 'service' AND menu_type = 'C' LIMIT 1);

-- ---------------------------------------------------------------------------
-- 3) 按钮菜单（F）：11 个操作权限（父级为对应页面菜单）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
     is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 202612221600100111 AS menu_id, '客户新增' AS menu_name,
           @crm_customer_menu AS parent_id, 1 AS order_num,
           'crm:customer:add' AS perms, 'CRM客户新增' AS remark
    UNION ALL SELECT 202612221600100112, '客户修改', @crm_customer_menu, 2,
           'crm:customer:edit', 'CRM客户修改'
    UNION ALL SELECT 202612221600100113, '客户停用', @crm_customer_menu, 3,
           'crm:customer:status', 'CRM客户启用/停用'
    UNION ALL SELECT 202612221600100311, '报价提交', @crm_quote_menu, 1,
           'crm:quote:submit', 'CRM报价提交'
    UNION ALL SELECT 202612221600100312, '报价确认', @crm_quote_menu, 2,
           'crm:quote:confirm', 'CRM报价客户确认'
    UNION ALL SELECT 202612221600100411, '合同审批', @crm_contract_menu, 1,
           'crm:contract:approve', 'CRM合同审批'
    UNION ALL SELECT 202612221600100412, '合同变更', @crm_contract_menu, 2,
           'crm:contract:change', 'CRM合同变更'
    UNION ALL SELECT 202612221600100511, '应收调整', @crm_receivable_menu, 1,
           'crm:receivable:adjust', 'CRM应收计划调整'
    UNION ALL SELECT 202612221600100611, '发票审批', @crm_invoice_menu, 1,
           'crm:invoice:approve', 'CRM开票申请审批'
    UNION ALL SELECT 202612221600100711, '服务分派', @crm_service_menu, 1,
           'crm:service:assign', 'CRM服务单分派'
    UNION ALL SELECT 202612221600100712, '服务处理', @crm_service_menu, 2,
           'crm:service:process', 'CRM服务单处理'
) x
WHERE x.parent_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM sys_menu m
      WHERE m.menu_id = x.menu_id OR m.perms = x.perms
  );
