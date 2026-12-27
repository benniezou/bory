-- ============================================================================
-- 20261224_outbound_perms_menu_seed.sql
-- C-12 权限对账缺口补齐（R2 第五批）：外呼网关运维端点在代码里授权、sys_menu 里无行
--   判据来源：bash scripts/ops/perms-menu-audit.sh（2026-12-24 复跑 R2=5，全在 dataproc 域）
--             /tmp/recheck_perms_audit.log
--   代码侧：bory-admin/src/main/java/com/bory/web/controller/dataproc/outbound/ApiOutboundTaskController.java
--             list:63,71,84,92  submit:111  execute:125  replay:150  cancel:165
--   裁定：保留五个运维端点（不作下架），补菜单行使权限可授
--
-- 为什么只有 5 行、且全是 F 型：
--   1) 只补代码真正引用的 perms。交付文档 v2 里另有 query/export/allowlist 三项，
--      当前 Controller 未使用，落库会直接变成 R4（菜单有、代码无）的新冗余；
--   2) bory-ui 里还没有 system/outbound/index 这个运维页（现库 442 个可解析 C 菜单 +
--      5 个 status='1' 的未解析旧行），此刻插 C 行等于新增一个点开即白屏的菜单。
--      故本批全部作 F 型挂在既有目录「数据调度」(menu_id=2000, menu_type='M') 下：
--      F 行不参与路由生成，权限即刻可授，等页面落地时再按文末注释块补 C 行并重新挂父。
--
-- 幂等：按 perms 判存在（与 R2 判据同一条），重复执行 0 新增
-- 前置自检（只读）：
--   SELECT menu_id,menu_name FROM sys_menu WHERE menu_id BETWEEN 202612241200000101 AND 202612241200000199;
--     → 期望 0 行（本批显式 id，避开 sys_menu 已偏后的 AUTO_INCREMENT 计数器）
--   SELECT menu_id FROM sys_menu WHERE menu_name='数据调度' AND parent_id=1 AND menu_type='M';
--     → 期望恰好 1 行（=2000），为空则下面的插入整体不执行
-- 回滚（确认无 sys_role_menu 引用后手工执行）：
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms LIKE 'system:outbound:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'system:outbound:%';
-- ============================================================================
SET NAMES utf8mb4;

SET @PARENT = (SELECT menu_id FROM `sys_menu`
               WHERE `menu_name` = '数据调度' AND `parent_id` = 1 AND `menu_type` = 'M'
               LIMIT 1);

-- ---------- 1) 任务列表 / 详情 / 轨迹 / 状态分布（只读面）----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000101, '外呼任务查询', @PARENT, 9, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', 'system:outbound:list', '#', 'admin', NOW(),
       '外呼网关运维只读面：列表/详情/尝试轨迹/状态分布；列表不分租户，故必须显式授权'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'system:outbound:list');

-- ---------- 2) 异步投递（可让服务器向外部地址发请求）----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000102, '外呼异步投递', @PARENT, 10, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', 'system:outbound:submit', '#', 'admin', NOW(),
       '运维补发场景；返回体只给 taskId 字符串，雪花 19 位走数字会被 JSON.parse 改掉末位'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'system:outbound:submit');

-- ---------- 3) 立即执行（SSRF 入口，授权必须比 list 严格）----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000103, '外呼立即执行', @PARENT, 11, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', 'system:outbound:execute', '#', 'admin', NOW(),
       '仅授管理员/运维角色：拿到即可以白名单内真实目标发起外呼'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'system:outbound:execute');

-- ---------- 4) 死信重推（按 execution_id 幂等键去重）----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000104, '外呼死信重推', @PARENT, 12, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', 'system:outbound:replay', '#', 'admin', NOW(),
       '只对 DEAD_LETTER 生效；同一 execution_id 重推不得重复打到对端'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'system:outbound:replay');

-- ---------- 5) 取消任务（只标记，已发出的请求无法真正撤回）----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000105, '外呼任务取消', @PARENT, 13, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', 'system:outbound:cancel', '#', 'admin', NOW(),
       '已发出请求只能置 CANCELLED 并忽略回执'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'system:outbound:cancel');

-- ---------- 6) 自校验（只读；执行前后各跑一次）----------
-- 期望：执行前 rows=0、R2 仍 5 条；执行后 rows=5、R2=0、R3 不因本批变化（5 行全 status='0'）
-- SELECT menu_id,menu_name,parent_id,menu_type,visible,status,perms FROM sys_menu
--   WHERE perms LIKE 'system:outbound:%' ORDER BY menu_id;
-- SELECT COUNT(*) AS rows_seeded FROM sys_menu WHERE perms LIKE 'system:outbound:%';

-- ---------- 7) 待运维页入库后再执行（本轮刻意不做）----------
-- bory-ui/src/views/system/outbound/index.vue 落地后：
-- INSERT INTO `sys_menu`
--   (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
--    `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
-- SELECT '外呼任务', 2000, 9, 'outbound', 'system/outbound/index', NULL, '',
--        1, 0, 'C', '0', '0', '', 'international', 'admin', NOW(), '外部 API 动态外呼任务监控'
-- FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `component` = 'system/outbound/index');
--
-- SET @C = (SELECT menu_id FROM `sys_menu` WHERE `component` = 'system/outbound/index' LIMIT 1);
-- UPDATE `sys_menu` SET `parent_id` = @C, `order_num` = menu_id - 202612241200000100
--   WHERE `perms` LIKE 'system:outbound:%' AND `menu_type` = 'F';
--
-- 并把 system:outbound:list 的承载行改成 C（删除本批那条 F 的 perms，避免同 perms 两行）：
--   → 由菜单管理页人工处理，本脚本不自动做，以免把角色授权关系误删。
