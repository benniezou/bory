-- 20261213_q090_prod_employee_team.sql
-- Q090 / BORY-12-0169：生产人员扩展 + 班组主数据建表 + 报工落 operator_id + 统一编码中心
--   PROD_EMPLOYEE / PROD_TEAM 发号规则 + 菜单权限登记 + 存量报工 operator_id 回填（DML）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 备份（执行前必做，沿用 backups/ 目录惯例）：
--   mysqldump --single-transaction aerps production_work_report sys_menu sys_number_rule \
--     sys_number_rule_segment | gzip > backups/20261213_q090_pre_tables.sql.gz
--   （prod_employee / prod_employee_skill / prod_team / prod_team_member 为新表，无存量备份需求）
--
-- 原因：审计确认「mes_dispatch_team 0 行零代码；无员工/技能/资质表；报工 operator_name
--   自由文本（19/19=admin）无 operator_id」（phase8/out/ISSUE-8.5-01_production_issues.md
--   8.5-03）。本脚本复用 sys_user 建生产人员扩展主档 prod_employee（工种/状态，一人一档）
--   与明细 prod_employee_skill（技能/资质/有效期/状态，字典清单属业务决策不预置），
--   建班组主数据 prod_team 与成员历史 prod_team_member，给 production_work_report
--   补报工人员列 operator_id（sys_user.user_id）并回填可唯一映射的存量行。
--
-- 幂等：CREATE TABLE IF NOT EXISTS；加列/加索引按 information_schema 守卫；
--   编码规则与菜单 INSERT 均带 NOT EXISTS 守卫，重复执行为 0 行空操作；
--   回填 UPDATE 带 operator_id IS NULL 守卫，重放不覆盖已落值。
-- 回滚：
--   ALTER TABLE aerps.production_work_report DROP INDEX idx_wr_operator, DROP COLUMN operator_id;
--   DROP TABLE IF EXISTS aerps.prod_team_member;
--   DROP TABLE IF EXISTS aerps.prod_team;
--   DROP TABLE IF EXISTS aerps.prod_employee_skill;
--   DROP TABLE IF EXISTS aerps.prod_employee;
--   DELETE s FROM aerps.sys_number_rule_segment s JOIN aerps.sys_number_rule r ON r.id=s.rule_id
--     WHERE r.rule_code IN ('PROD_EMPLOYEE','PROD_TEAM') AND r.version=1;
--   DELETE FROM aerps.sys_number_rule WHERE rule_code IN ('PROD_EMPLOYEE','PROD_TEAM');
--   DELETE FROM aerps.sys_menu WHERE perms LIKE 'production:employee:%'
--      OR perms LIKE 'production:team:%';
--   （回填的 operator_id 如需清除：UPDATE aerps.production_work_report SET operator_id=NULL
--     WHERE operator_id IS NOT NULL —— 仅在确认回滚代码分支时执行；operator_name 从未被本脚本改写。）
-- 执行后：按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。

SET NAMES utf8mb4;

-- ============================================================
-- 1) 生产人员扩展主档（复用 sys_user，一人一档）
-- ============================================================
CREATE TABLE IF NOT EXISTS prod_employee (
    id          BIGINT NOT NULL COMMENT '主键，雪花ID',
    emp_code    VARCHAR(64) NOT NULL COMMENT '人员档案编码（PE-YYYYMM-XXXXX，统一编码中心 PROD_EMPLOYEE 发号，创建后不可改）',
    user_id     BIGINT NOT NULL COMMENT '系统用户ID（sys_user.user_id，账号与姓名事实源，建档后不可改）',
    emp_name    VARCHAR(128) NOT NULL COMMENT '姓名快照（建档取 sys_user.cn_name，缺省回退 user_name，改名不回刷）',
    job_type    VARCHAR(64) NULL COMMENT '工种（文本描述，如 贴片工/焊接工；字典清单属业务决策不预置）',
    status      VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 启用 / DISABLED 停用（停用后不可被报工/入组新引用，口径同 work_center）',
    del_flag    CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    create_by   VARCHAR(64) NULL COMMENT '创建者',
    create_time DATETIME NULL COMMENT '创建时间',
    update_by   VARCHAR(64) NULL COMMENT '更新者',
    update_time DATETIME NULL COMMENT '更新时间',
    remark      VARCHAR(500) NULL COMMENT '备注',
    PRIMARY KEY (id),
    UNIQUE KEY uk_emp_code (emp_code, del_flag),
    UNIQUE KEY uk_emp_user (user_id, del_flag),
    KEY idx_emp_status (status, del_flag),
    KEY idx_emp_name (emp_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='生产人员扩展主档（Q090，复用 sys_user）';

-- ============================================================
-- 2) 人员技能/资质明细（一人多条，含有效期与状态）
-- ============================================================
CREATE TABLE IF NOT EXISTS prod_employee_skill (
    id          BIGINT NOT NULL COMMENT '主键，雪花ID',
    employee_id BIGINT NOT NULL COMMENT '人员档案ID（prod_employee.id，明细不随编辑换人）',
    skill_type  VARCHAR(16) NOT NULL DEFAULT 'SKILL' COMMENT '明细类型：SKILL 技能 / QUALIFICATION 资质',
    skill_name  VARCHAR(128) NOT NULL COMMENT '技能/资质名称（文本录入，字典清单属业务决策不预置）',
    cert_no     VARCHAR(64) NULL COMMENT '证书编号（资质类可空）',
    valid_from  DATE NULL COMMENT '有效期起始（可空）',
    valid_until DATE NULL COMMENT '有效期截止（可空 = 长期有效；过期由维护方停用，报工不拦截）',
    status      VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 有效 / DISABLED 停用',
    del_flag    CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    create_by   VARCHAR(64) NULL COMMENT '创建者',
    create_time DATETIME NULL COMMENT '创建时间',
    update_by   VARCHAR(64) NULL COMMENT '更新者',
    update_time DATETIME NULL COMMENT '更新时间',
    remark      VARCHAR(500) NULL COMMENT '备注',
    PRIMARY KEY (id),
    KEY idx_skill_emp (employee_id, del_flag),
    KEY idx_skill_valid (valid_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='生产人员技能/资质明细（Q090）';

-- ============================================================
-- 3) 班组主档
-- ============================================================
CREATE TABLE IF NOT EXISTS prod_team (
    id               BIGINT NOT NULL COMMENT '主键，雪花ID',
    team_code        VARCHAR(64) NOT NULL COMMENT '班组编码（PT-YYYYMM-XXXXX，统一编码中心 PROD_TEAM 发号，创建后不可改）',
    team_name        VARCHAR(128) NOT NULL COMMENT '班组名称',
    workshop_site_id BIGINT NULL COMMENT '所属车间地点ID（site.id，可空；填了必须存在且启用）',
    work_center_id   BIGINT NULL COMMENT '挂靠工作中心ID（work_center.id，可空；填了必须存在且启用，Q089 口径）',
    leader_user_id   BIGINT NULL COMMENT '班组长用户ID（sys_user.user_id，可空）',
    leader_name      VARCHAR(128) NULL COMMENT '班组长姓名快照（保存时按 sys_user 中文名称写入，改名不回刷）',
    status           VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 启用 / DISABLED 停用（停用后不可新增成员，口径同 work_center）',
    del_flag         CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    create_by        VARCHAR(64) NULL COMMENT '创建者',
    create_time      DATETIME NULL COMMENT '创建时间',
    update_by        VARCHAR(64) NULL COMMENT '更新者',
    update_time      DATETIME NULL COMMENT '更新时间',
    remark           VARCHAR(500) NULL COMMENT '备注',
    PRIMARY KEY (id),
    UNIQUE KEY uk_team_code (team_code, del_flag),
    KEY idx_team_site_status (workshop_site_id, status, del_flag),
    KEY idx_team_wc (work_center_id),
    KEY idx_team_name (team_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='班组主档（Q090）';

-- ============================================================
-- 4) 班组成员历史（一行一段履历：leave_time 空 = 当前在组）
-- ============================================================
CREATE TABLE IF NOT EXISTS prod_team_member (
    id          BIGINT NOT NULL COMMENT '主键，雪花ID',
    team_id     BIGINT NOT NULL COMMENT '班组ID（prod_team.id）',
    employee_id BIGINT NOT NULL COMMENT '生产人员档案ID（prod_employee.id；未建档人员不能进班组）',
    emp_name    VARCHAR(128) NULL COMMENT '姓名快照（入组时按 prod_employee 写入，档案改名不回刷）',
    job_type    VARCHAR(64) NULL COMMENT '工种快照（入组时按 prod_employee 写入）',
    join_time   DATETIME NULL COMMENT '入组时间',
    leave_time  DATETIME NULL COMMENT '离组时间（空 = 当前在组；离组只写时间不删行，历史可追溯）',
    del_flag    CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    create_by   VARCHAR(64) NULL COMMENT '创建者',
    create_time DATETIME NULL COMMENT '创建时间',
    update_by   VARCHAR(64) NULL COMMENT '更新者',
    update_time DATETIME NULL COMMENT '更新时间',
    remark      VARCHAR(500) NULL COMMENT '备注',
    PRIMARY KEY (id),
    KEY idx_member_team_active (team_id, leave_time, del_flag),
    KEY idx_member_emp_active (employee_id, leave_time, del_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='班组成员历史（Q090）';

-- ============================================================
-- 5) 报工落人员ID（information_schema 守卫，重放空操作）
-- ============================================================
SET @add_op_id := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'operator_id'),
              'SELECT ''operator_id 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN operator_id BIGINT NULL COMMENT ''报工人用户ID（sys_user.user_id，Q090 人员事实源，可空 = 历史/自由文本报工）'' AFTER equipment_code')
);
PREPARE st FROM @add_op_id; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_op_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND index_name = 'idx_wr_operator'),
              'SELECT ''idx_wr_operator 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE production_work_report ADD KEY idx_wr_operator (operator_id)')
);
PREPARE st FROM @add_op_idx; EXECUTE st; DEALLOCATE PREPARE st;

-- operator_name 列语义升级为「姓名快照」：按 information_schema 现有类型/可空性原样重建，
-- 仅刷新列注释，不改类型不动数据（重放安全）
SET @op_name_comment := (
    SELECT CONCAT('ALTER TABLE production_work_report MODIFY COLUMN operator_name ',
                  COLUMN_TYPE,
                  IF(IS_NULLABLE = 'YES', ' NULL', ' NOT NULL'),
                  ' COMMENT ''报工人姓名快照（传 operator_id 时服务端按 sys_user 覆盖；未传保留自由文本旧口径）''')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
      AND column_name = 'operator_name'
);
SET @op_name_comment := IFNULL(@op_name_comment,
    'SELECT ''operator_name 列不存在，模式异常，请人工核查'' AS missing_column');
PREPARE st FROM @op_name_comment; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 6) 统一编码中心发号规则（PE/PT-YYYYMM-XXXXX，口径对齐 Q089 WORK_CENTER：
--    MONTHLY 重置、GLOBAL 流水、5 位补零、起始 1 步长 1、status=1、version=1）
-- ============================================================
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT x.id, x.rule_code, x.rule_name, x.business_type, 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 5,
       NULL, 'EXPAND', NULL, NULL, 1, x.remark,
       'admin', NOW(), 'admin', NOW(), '0'
FROM (
    SELECT 202612130910000001 AS id, 'PROD_EMPLOYEE' AS rule_code, '生产人员档案编码' AS rule_name,
           'PROD_EMPLOYEE' AS business_type, 'Q090 生产人员扩展主档发号（PE-YYYYMM-XXXXX）' AS remark
    UNION ALL
    SELECT 202612130910000002, 'PROD_TEAM', '班组编码', 'PROD_TEAM', 'Q090 班组主档发号（PT-YYYYMM-XXXXX）'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r
                   WHERE r.rule_code = x.rule_code AND r.version = 1 AND r.del_flag = '0');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field,
     format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value, NULL,
       x.format_pattern, NULL, x.segment_order, 1, NULL, NOW()
FROM (
    SELECT 202612130910000101 AS id, 'PROD_EMPLOYEE' AS rule_code, 'emp_prefix' AS segment_code,
           '固定前缀' AS segment_name, 'FIXED' AS segment_type, 'PE' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order
    UNION ALL SELECT 202612130910000102, 'PROD_EMPLOYEE', 'emp_sep1', '分隔符', 'SEPARATOR', '-', NULL, 2
    UNION ALL SELECT 202612130910000103, 'PROD_EMPLOYEE', 'emp_date', '业务月份', 'DATE', NULL, 'yyyyMM', 3
    UNION ALL SELECT 202612130910000104, 'PROD_EMPLOYEE', 'emp_sep2', '分隔符', 'SEPARATOR', '-', NULL, 4
    UNION ALL SELECT 202612130910000105, 'PROD_EMPLOYEE', 'emp_seq', '流水号', 'SEQUENCE', NULL, NULL, 5
    UNION ALL
    SELECT 202612130910000201, 'PROD_TEAM', 'team_prefix', '固定前缀', 'FIXED', 'PT', NULL, 1
    UNION ALL SELECT 202612130910000202, 'PROD_TEAM', 'team_sep1', '分隔符', 'SEPARATOR', '-', NULL, 2
    UNION ALL SELECT 202612130910000203, 'PROD_TEAM', 'team_date', '业务月份', 'DATE', NULL, 'yyyyMM', 3
    UNION ALL SELECT 202612130910000204, 'PROD_TEAM', 'team_sep2', '分隔符', 'SEPARATOR', '-', NULL, 4
    UNION ALL SELECT 202612130910000205, 'PROD_TEAM', 'team_seq', '流水号', 'SEQUENCE', NULL, NULL, 5
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code AND r.version = 1 AND r.del_flag = '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s
                   WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============================================================
-- 7) 菜单权限：生产人员档案 / 班组（挂在「工作中心」同级目录下，Q089 纪律）
-- ============================================================
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time)
SELECT m.menu_name, m.parent_id, m.order_num + 6, 'employee', 'production/employee/index', '', '',
       1, 0, 'C', '0', '0', 'production:employee:list', '#',
       'admin', NOW()
FROM sys_menu m
WHERE m.perms = 'production:workcenter:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'production:employee:list')
LIMIT 1;

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time)
SELECT m.menu_name, m.parent_id, m.order_num + 7, 'team', 'production/team/index', '', '',
       1, 0, 'C', '0', '0', 'production:team:list', '#',
       'admin', NOW()
FROM sys_menu m
WHERE m.perms = 'production:workcenter:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'production:team:list')
LIMIT 1;

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time)
SELECT b.menu_name, c.menu_id, b.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', b.perms, '#',
       'admin', NOW()
FROM (
    SELECT '生产人员查询' AS menu_name, 1 AS order_num, 'production:employee:query' AS perms,
           'production:employee:list' AS parent_perms
    UNION ALL SELECT '生产人员新增', 2, 'production:employee:add', 'production:employee:list'
    UNION ALL SELECT '生产人员修改', 3, 'production:employee:edit', 'production:employee:list'
    UNION ALL SELECT '生产人员删除', 4, 'production:employee:remove', 'production:employee:list'
    UNION ALL SELECT '班组查询', 1, 'production:team:query', 'production:team:list'
    UNION ALL SELECT '班组新增', 2, 'production:team:add', 'production:team:list'
    UNION ALL SELECT '班组修改（含成员入组/离组）', 3, 'production:team:edit', 'production:team:list'
    UNION ALL SELECT '班组删除', 4, 'production:team:remove', 'production:team:list'
) b
JOIN sys_menu c ON c.perms = b.parent_perms AND c.menu_type = 'C'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu x
                   WHERE x.parent_id = c.menu_id AND x.perms = b.perms);

-- ============================================================
-- 8) 存量报工 operator_id 回填（DML，幂等：只补 operator_id IS NULL 的行）
--    映射口径：operator_name 与 sys_user 的 user_name 或 cn_name 精确同名且全局唯一
--    （同名仅指向一个用户）才回填；无法唯一映射的历史自由文本（如重名、外协工）
--    保留原 operator_name、operator_id 置空不强挂 —— 宁缺勿错挂。
--    注意：审计证据「19/19=admin」预期命中 admin 账号唯一映射回填。
-- ============================================================
UPDATE production_work_report r
JOIN (
    SELECT x.name, MIN(x.user_id) AS user_id
    FROM (
        SELECT u.user_name AS name, u.user_id
        FROM sys_user u
        WHERE u.del_flag = '0' AND u.user_name IS NOT NULL AND u.user_name <> ''
        UNION ALL
        SELECT u.cn_name, u.user_id
        FROM sys_user u
        WHERE u.del_flag = '0' AND u.cn_name IS NOT NULL AND u.cn_name <> ''
    ) x
    GROUP BY x.name
    HAVING COUNT(DISTINCT x.user_id) = 1
) m ON m.name = r.operator_name
SET r.operator_id = m.user_id
WHERE r.del_flag = '0' AND r.operator_id IS NULL;

-- ============================================================
-- 9) 落库后自证（只读）
-- ============================================================
-- [V1] 应返回 4 行新表
-- SELECT table_name FROM information_schema.tables
--  WHERE table_schema = DATABASE()
--    AND table_name IN ('prod_employee','prod_employee_skill','prod_team','prod_team_member');
-- [V2] 应返回 1 行 operator_id
-- SELECT column_name FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
--    AND column_name = 'operator_id';
-- [V3] 应返回 2 行规则 × 各 5 片段
-- SELECT r.rule_code, COUNT(s.id) AS segments
--   FROM sys_number_rule r LEFT JOIN sys_number_rule_segment s ON s.rule_id = r.id
--  WHERE r.rule_code IN ('PROD_EMPLOYEE','PROD_TEAM') AND r.del_flag = '0'
--  GROUP BY r.rule_code;
-- [V4] 应返回 2 + 8 行菜单
-- SELECT menu_id, menu_name, menu_type, perms FROM sys_menu
--  WHERE perms LIKE 'production:employee:%' OR perms LIKE 'production:team:%'
--  ORDER BY perms, menu_type DESC, order_num;
-- [V5] 回填核对：未命中行数应等于「operator_name 无法唯一映射」的行数（审计库预期 0）
-- SELECT COUNT(*) AS unmapped FROM production_work_report
--  WHERE del_flag = '0' AND operator_id IS NULL;
