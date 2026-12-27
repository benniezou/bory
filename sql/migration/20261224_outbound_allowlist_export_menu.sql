-- ============================================================================
-- 20261224_outbound_allowlist_export_menu.sql
-- 补齐出网白名单与台账导出两条按钮权限（代码已引用，库里缺行 = 非 admin 授不到）
--   上游：sql/migration/20261224_outbound_console_menu.sql（C 承载行 202612241200000200）
--   代码：bory-admin/.../web/controller/dataproc/outbound/ApiOutboundTaskController.java
--         system:outbound:allowlist → /outbound/task/allowlist/** 增删改查与刷新缓存
--         system:outbound:export    → /outbound/task/export 与 /outbound/task/allowlist/export
--   前端：bory-ui/src/views/dataproc/outbound/allowlist.vue（「出网白名单」Tab，v-hasPermi 同名）
--   判据来源（2026-12-24 实测，只读）：
--     SELECT perms FROM aerps.sys_menu WHERE perms LIKE 'system:outbound:%';
--       → list(C 行 202612241200000200) / submit / execute / replay / cancel 共 5 行，
--         代码引用的 allowlist、export 两行缺失
--     SELECT menu_id FROM aerps.sys_menu WHERE menu_id BETWEEN 202612241200000106 AND 202612241200000107; → 0 行
--
-- 刻意不做：
--   1) 不给任何角色授权。allowlist 等于让持有者放开服务器出网目标（SSRF 面的钥匙），
--      export 会把对端 URL 与错误文案整表带出系统，两者授给谁是权限决策，须需求方拍板后另出脚本；
--   2) 不补 seed 文档 v2 里的 system:outbound:query —— 控制器详情接口用的是 list，
--      插一条代码永不引用的 perms 只会让权限对账多出孤儿行。
--
-- 幂等：按 perms 判存在，重复执行 0 变更
-- 前置自检（只读，执行前跑）：
--   SELECT COUNT(*) FROM sys_menu WHERE perms IN ('system:outbound:allowlist','system:outbound:export'); -- 期望 0
--   SELECT menu_id FROM sys_menu WHERE component = 'dataproc/outbound/index';                            -- 期望 1 行
-- 回滚：
--   DELETE FROM sys_menu WHERE menu_id IN (202612241200000106, 202612241200000107)
--     AND perms IN ('system:outbound:allowlist','system:outbound:export');
--   —— 本批不写 sys_role_menu，删除无需连带清授权
-- ============================================================================
SET NAMES utf8mb4;

-- 父级取运维页 C 行，不写死 menu_id：菜单被人工挪动或重建后仍挂得对
SET @C = (SELECT `menu_id` FROM `sys_menu`
          WHERE `component` = 'dataproc/outbound/index' AND `menu_type` = 'C'
          LIMIT 1);

-- ---------- 1) 出网白名单管理 ----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000106, '外呼白名单管理', @C, 5,
       '', '', NULL, '', 1, 0, 'F', '0', '0', 'system:outbound:allowlist', '#', 'admin', NOW(),
       '维护租户出网域名白名单（增删改查、启停、失效判定缓存）；放开出网目标即扩大 SSRF 面，授谁需谨慎'
FROM DUAL
WHERE @C IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'system:outbound:allowlist');

-- ---------- 2) 台账与白名单导出 ----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000107, '外呼台账导出', @C, 6,
       '', '', NULL, '', 1, 0, 'F', '0', '0', 'system:outbound:export', '#', 'admin', NOW(),
       '导出外呼任务台账与白名单；导出件含对端 URL、请求头摘要与错误文案，按敏感数据外带口径管理'
FROM DUAL
WHERE @C IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'system:outbound:export');

-- ---------- 3) 自校验（只读；执行前后各跑一次）----------
-- 期望：执行后 perms LIKE 'system:outbound:%' 共 7 行（1 条 C + 6 条 F），全部 parent_id=@C 或 C 行的父目录，
--       visible/status 均为 '0'，且没有任何 sys_role_menu 引用（本轮不授权）
-- SELECT menu_id,parent_id,menu_name,order_num,menu_type,perms FROM sys_menu
--   WHERE perms LIKE 'system:outbound:%' ORDER BY menu_id;
-- SELECT COUNT(*) AS orphan_grants FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id
--   WHERE m.perms IN ('system:outbound:allowlist','system:outbound:export');
