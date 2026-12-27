-- ============================================================================
-- 20261224_outbound_console_menu.sql
-- 外呼网关运维页落地后的菜单收口：补 C 承载行 + 把按钮重挂到页面下
--   上游：sql/migration/20261224_outbound_perms_menu_seed.sql 第 7 段「待运维页入库后再执行」
--   页面：bory-ui/src/views/dataproc/outbound/index.vue（component 按后端模块归目录，
--         控制器实际在 bory-admin/.../web/controller/dataproc/outbound/，故不是 seed 注释里猜的 system/outbound/index）
--   判据来源：SELECT menu_id,menu_name,parent_id,menu_type,visible,status FROM aerps.sys_menu
--             WHERE perms LIKE 'system:outbound:%'  → 2026-12-24 实测 5 行全是 F 型挂在目录 2000(数据调度, menu_type='M') 下，
--             即权限可授但无任何路由承载，非 admin 角色点不到运维页
--
-- 本批做三件事：
--   1) 插 C 行「外呼任务」→ path=outbound, component=dataproc/outbound/index，perms 用 system:outbound:list；
--   2) 删掉 seed 里那条同 perms 的 F 行(202612241200000101)，避免「同一 perms 两行」让 R2 对账重复计数；
--      仅在它没有任何 sys_role_menu 引用时才删（2026-12-24 实测 refs=0），否则保留 C 行不删 F，交由人工处置；
--   3) 其余 4 条按钮（submit/execute/replay/cancel）重挂到新 C 行，order_num 顺排 1~4。
--
-- 明确不做：不给任何角色授权。submit/execute 等于让服务器向外部地址发请求（SSRF 面），
--           授给谁是权限决策，须由需求方拍板后另出一支 sys_role_menu 脚本。
--
-- 幂等：C 行按 component 判存在；UPDATE 重挂带 parent_id 条件；DELETE 带 role_menu 反查。重复执行 0 变更
-- 前置自检（只读，执行前跑）：
--   SELECT menu_id FROM sys_menu WHERE menu_id BETWEEN 202612241200000200 AND 202612241200000299;  -- 期望 0 行
--   SELECT component FROM sys_menu WHERE component = 'dataproc/outbound/index';                    -- 期望 0 行
--   SELECT COUNT(*) FROM sys_menu WHERE perms = 'system:outbound:list';                            -- 期望 1
-- 回滚（本页无角色引用时）：
--   UPDATE sys_menu SET parent_id = 2000, order_num = menu_id - 202612241200000100
--     WHERE perms LIKE 'system:outbound:%' AND menu_type = 'F';
--   DELETE FROM sys_menu WHERE menu_id = 202612241200000200;
--   —— 被删的那条 list-F 行按 seed 脚本原样重插即可
-- ============================================================================
SET NAMES utf8mb4;

SET @PARENT = (SELECT menu_id FROM `sys_menu`
               WHERE `menu_name` = '数据调度' AND `parent_id` = 1 AND `menu_type` = 'M'
               LIMIT 1);

-- ---------- 1) C 承载行（页面入口）----------
INSERT INTO `sys_menu`
  (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,
   `is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT 202612241200000200, '外呼任务', @PARENT, 9, 'outbound', 'dataproc/outbound/index', NULL, '',
       1, 0, 'C', '0', '0', 'system:outbound:list', 'international', 'admin', NOW(),
       '动态外呼网关运维页：状态分布/列表/尝试轨迹/投递-立即执行-重推-取消'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`component` = 'dataproc/outbound/index');

SET @C = (SELECT menu_id FROM `sys_menu` WHERE `component` = 'dataproc/outbound/index' LIMIT 1);

-- ---------- 2) 摘掉与 C 行同 perms 的旧 F 行（有角色引用时保留，交人工处置）----------
DELETE FROM `sys_menu`
WHERE `menu_id` = 202612241200000101
  AND `perms` = 'system:outbound:list'
  AND @C IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.`menu_id` = 202612241200000101);

-- ---------- 3) 四个按钮重挂到页面下 ----------
UPDATE `sys_menu`
SET `parent_id` = @C,
    `order_num` = CASE `perms`
                    WHEN 'system:outbound:submit'  THEN 1
                    WHEN 'system:outbound:execute' THEN 2
                    WHEN 'system:outbound:replay'  THEN 3
                    WHEN 'system:outbound:cancel'  THEN 4
                    ELSE `order_num`
                  END
WHERE @C IS NOT NULL
  AND `menu_type` = 'F'
  AND `perms` IN ('system:outbound:submit', 'system:outbound:execute',
                  'system:outbound:replay', 'system:outbound:cancel')
  AND `parent_id` <> @C;

-- ---------- 4) 自校验（只读；执行后期望：C 行 1 条、F 行 4 条且 parent_id=新 C、perms=list 只剩 1 行）----------
-- SELECT menu_id,menu_name,parent_id,order_num,menu_type,path,component,perms,visible,status
--   FROM sys_menu WHERE perms LIKE 'system:outbound:%' OR component = 'dataproc/outbound/index'
--   ORDER BY menu_type, order_num;
-- SELECT perms, COUNT(*) c FROM sys_menu WHERE perms LIKE 'system:outbound:%' GROUP BY perms HAVING c > 1;  -- 期望空
-- bash scripts/ops/perms-menu-audit.sh   -- 期望 R2 仍 0（本批只搬父级，不新增/下架 perms）
