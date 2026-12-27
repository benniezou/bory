-- 20261221_unify_post_to_hrm_position.sql
-- 岗位统一：以 HRM hr_position 作为唯一岗位主档，system 用户岗位关联（sys_user_post.post_id）
-- 改为引用 hr_position.id。原有 sys_post 4 条种子岗位保留原 ID 迁入 hr_position，
-- 因此 sys_user_post 无需改值；随后删除 system 岗位菜单/权限并移除 sys_post 表。
-- 幂等：hr_position 按主键/编码 NOT EXISTS 判存在；菜单按权限/组件删除；DROP TABLE IF EXISTS。
-- 回滚（需先按原 DDL 重建 sys_post 并恢复数据/菜单）：
--   （本脚本不保留 sys_post 表，回滚前请使用备份）
SET NAMES utf8mb4;

-- 1. sys_post 存量岗位迁入 hr_position（保留原 post_id 作为 hr_position.id，单公司 company_id=1）
INSERT INTO hr_position (
    id,
    company_id,
    position_code,
    position_name,
    position_category,
    job_level_id,
    parent_position_id,
    description,
    qualification_required,
    status,
    remark,
    create_by,
    create_time,
    update_by,
    update_time,
    del_flag
)
SELECT
    p.post_id,
    1,
    p.post_code,
    p.post_name,
    NULL,
    NULL,
    NULL,
    NULL,
    0,
    CASE p.status WHEN '0' THEN 'ACTIVE' ELSE 'INACTIVE' END,
    p.remark,
    COALESCE(
        CASE WHEN p.create_by REGEXP '^[0-9]+$' THEN CAST(p.create_by AS UNSIGNED) END,
        (SELECT user_id FROM sys_user WHERE user_name = 'admin' LIMIT 1)
    ),
    COALESCE(p.create_time, NOW()),
    COALESCE(
        CASE WHEN p.update_by REGEXP '^[0-9]+$' THEN CAST(p.update_by AS UNSIGNED) END,
        (SELECT user_id FROM sys_user WHERE user_name = 'admin' LIMIT 1)
    ),
    COALESCE(p.update_time, p.create_time, NOW()),
    '0'
FROM sys_post p
WHERE NOT EXISTS (
    SELECT 1
    FROM hr_position hp
    WHERE hp.id = p.post_id
       OR (hp.company_id = 1 AND BINARY hp.position_code = BINARY p.post_code AND hp.del_flag = '0')
);

-- 2. 移除系统管理下的重复岗位管理菜单及其按钮、角色授权（保留人事管理 hrm:position:*）
DELETE rm
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
LEFT JOIN sys_menu p ON p.menu_id = m.parent_id
WHERE m.perms LIKE 'system:post:%'
   OR p.perms = 'system:post:list'
   OR m.component IN ('system/post/index', 'system/org/post/index');

DELETE FROM sys_menu
WHERE parent_id IN (
    SELECT menu_id FROM (
        SELECT menu_id
        FROM sys_menu
        WHERE perms = 'system:post:list'
           OR component IN ('system/post/index', 'system/org/post/index')
    ) t
);

DELETE FROM sys_menu
WHERE perms LIKE 'system:post:%'
   OR component IN ('system/post/index', 'system/org/post/index');

-- 3. 用户岗位关联改指 hr_position.id（存量值与原 sys_post.post_id 一致，无需重映射）
ALTER TABLE sys_user_post
    MODIFY COLUMN post_id BIGINT NOT NULL COMMENT '岗位ID（引用 hr_position.id）';

-- 4. 删除重复的 system 岗位表
DROP TABLE IF EXISTS sys_post;
