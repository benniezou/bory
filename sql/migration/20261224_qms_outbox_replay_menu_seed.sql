-- ============================================================================
-- 20261224_qms_outbox_replay_menu_seed.sql
-- C-12 权限对账缺口补齐：QMS 集成发件箱人工重投端点在代码里授权、sys_menu 里无行
--   判据来源：代码侧 bory-admin/src/main/java/com/bory/web/controller/monitor/ops/OutboxOpsController.java
--               dead:44（复用 monitor:server:list，无需补行）  replay:54（monitor:outbox:replay）
--             门禁侧 bash scripts/ops/perms-menu-audit.sh（本行落库前 R2 会把
--               monitor:outbox:replay 计为「代码在用、菜单无行」，落库后归零）
--   裁定：保留重投端点（N-182 剩余项，DEAD 事件唯一的非改库恢复手段），补菜单行使权限可授
--
-- 为什么只有 1 行、且是 F 型：
--   1) 只补代码真正引用的 perms。死信列表复用既有 monitor:server:list（与 N-183 指标出口同范式），
--      不新增只读权限点，避免同一能力两个口径；
--   2) bory-ui 里还没有发件箱运维页（死信列表/重投按钮），此刻插 C 行等于新增一个点开即白屏的菜单。
--      故本批作 F 型挂在既有 C 菜单「服务监控」（perms='monitor:server:list'，即 menu_id=112）下：
--      F 行不参与路由生成，权限即刻可授，等页面落地时再按文末注释块补 C 行并重新挂父。
--
-- 幂等：按 perms 判存在（与 R2 判据同一条），重复执行 0 新增
-- 前置自检（只读）：
--   SELECT menu_id,menu_name FROM sys_menu WHERE menu_id = 202612241300000101;
--     → 期望 0 行（本批显式 id，避开 sys_menu 已偏后的 AUTO_INCREMENT 计数器）
--   SELECT menu_id FROM sys_menu WHERE perms='monitor:server:list' AND menu_type='C';
--     → 期望恰好 1 行（=112 服务监控），为空或多行则下面的插入整体不执行
-- 回滚（确认无 sys_role_menu 引用后手工执行）：
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms = 'monitor:outbox:replay');
--   DELETE FROM sys_menu WHERE perms = 'monitor:outbox:replay';
-- 自校验（只读）：
--   SELECT menu_id,menu_name,parent_id,menu_type,perms FROM sys_menu WHERE perms='monitor:outbox:replay';
--     → 期望恰好 1 行、menu_type='F'、parent_id=112
-- ============================================================================
SET NAMES utf8mb4;

SET @PARENT = (SELECT menu_id FROM `sys_menu`
               WHERE `perms` = 'monitor:server:list' AND `menu_type` = 'C'
               LIMIT 1);

-- ---------- 1) 人工重投（写操作，可把 DEAD 事件放回消费队列）----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241300000101, '发件箱死信重投', @PARENT, 9, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', 'monitor:outbox:replay', '#', 'admin', NOW(),
       'QMS→ERP 集成发件箱运维：仅 target_system=ERP 且 publish_status=DEAD 的事件可重投；操作留痕走 sys_oper_log'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'monitor:outbox:replay');

-- ---------------------------------------------------------------------------
-- 待办（页面落地时再执行，本批有意不插，避免白屏菜单）：
--   INSERT INTO sys_menu (... menu_type='C' ...) VALUES ('发件箱监控', <@PARENT>, 'outbox', 'monitor/outbox/index', ...);
--   然后把上面的 F 行 parent_id 改挂到该 C 行：
--   UPDATE sys_menu SET parent_id = <新C行menu_id> WHERE perms = 'monitor:outbox:replay';
-- ---------------------------------------------------------------------------
