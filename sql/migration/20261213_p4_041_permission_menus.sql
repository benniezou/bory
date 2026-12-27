-- P4-041：为 34 个无菜单权限串补 F 按钮菜单（D-041：全部补菜单，不批量授权，不删除端点）
-- 幂等：按 perms 判重，可重复执行；不写 sys_role_menu，不改变任何角色授权。
-- menu_id 取 4510-4543（aerps 当前最大 4503，无冲突）。

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT v.menu_id, v.menu_name, v.parent_id, v.order_num, '', NULL, NULL, NULL,
       1, 0, 'F', '0', '0', v.perms, '#', 'phase4', NOW()
FROM (
    SELECT 4510 AS menu_id, '电脑台账列表' AS menu_name, 4048 AS parent_id, 10 AS order_num, 'asset:computer:list' AS perms
    UNION ALL SELECT 4511, '电脑台账查询', 4048, 11, 'asset:computer:query'
    UNION ALL SELECT 4512, '电脑台账新增', 4048, 12, 'asset:computer:add'
    UNION ALL SELECT 4513, '电脑台账修改', 4048, 13, 'asset:computer:edit'
    UNION ALL SELECT 4514, '电脑台账删除', 4048, 14, 'asset:computer:remove'
    UNION ALL SELECT 4515, '电脑维修列表', 4048, 15, 'asset:computerRepair:list'
    UNION ALL SELECT 4516, '电脑维修查询', 4048, 16, 'asset:computerRepair:query'
    UNION ALL SELECT 4517, '电脑维修新增', 4048, 17, 'asset:computerRepair:add'
    UNION ALL SELECT 4518, '电脑维修修改', 4048, 18, 'asset:computerRepair:edit'
    UNION ALL SELECT 4519, '电脑维修删除', 4048, 19, 'asset:computerRepair:remove'
    UNION ALL SELECT 4520, '服务器台账列表', 4050, 10, 'asset:server:list'
    UNION ALL SELECT 4521, '服务器台账查询', 4050, 11, 'asset:server:query'
    UNION ALL SELECT 4522, '服务器台账新增', 4050, 12, 'asset:server:add'
    UNION ALL SELECT 4523, '服务器台账修改', 4050, 13, 'asset:server:edit'
    UNION ALL SELECT 4524, '服务器台账删除', 4050, 14, 'asset:server:remove'
    UNION ALL SELECT 4525, '设备台账列表', 3667, 10, 'asset:equipment:list'
    UNION ALL SELECT 4526, '设备台账查询', 3667, 11, 'asset:equipment:query'
    UNION ALL SELECT 4527, '设备台账新增', 3667, 12, 'asset:equipment:add'
    UNION ALL SELECT 4528, '设备台账修改', 3667, 13, 'asset:equipment:edit'
    UNION ALL SELECT 4529, '设备台账删除', 3667, 14, 'asset:equipment:remove'
    UNION ALL SELECT 4530, '安防设备列表', 4047, 10, 'asset:surveillance:list'
    UNION ALL SELECT 4531, '安防设备查询', 4047, 11, 'asset:surveillance:query'
    UNION ALL SELECT 4532, '安防设备新增', 4047, 12, 'asset:surveillance:add'
    UNION ALL SELECT 4533, '安防设备修改', 4047, 13, 'asset:surveillance:edit'
    UNION ALL SELECT 4534, '安防设备删除', 4047, 14, 'asset:surveillance:remove'
    UNION ALL SELECT 4535, '摄像头列表', 4047, 15, 'asset:camera:list'
    UNION ALL SELECT 4536, '摄像头查询', 4047, 16, 'asset:camera:query'
    UNION ALL SELECT 4537, '摄像头新增', 4047, 17, 'asset:camera:add'
    UNION ALL SELECT 4538, '摄像头修改', 4047, 18, 'asset:camera:edit'
    UNION ALL SELECT 4539, '摄像头删除', 4047, 19, 'asset:camera:remove'
    UNION ALL SELECT 4540, '生成凭证', 4114, 10, 'fms:voucher:generate'
    UNION ALL SELECT 4541, '总账报表查询', 4063, 10, 'fms:report:list'
    UNION ALL SELECT 4542, '发货修改', 3152, 10, 'sales:delivery:edit'
    UNION ALL SELECT 4543, '发货反审核', 3152, 11, 'sales:delivery:reverse'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perms);
