-- 20261213_q118_plm_bom_qa_snapshot.sql
-- Q118 / BORY-12-0334：PLM 跨模块引用守卫配套快照列。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 原因：linkBom 此前仅校验 bomId/bomVersionId 为正整数，inspLotId 仅校验 >0，
--   均不校验 bory-md material_bom / bory-qms qm_inspection_task 侧存在性与状态，
--   可产生悬空引用。修复后引用落库前强制校验，并快照关键字段（BOM 单号/版本号、
--   检验任务单号），使履历与关联在源侧改名/删除后仍可判读。
--
-- 幂等：加列按 information_schema 守卫，重复执行为 0 行空操作。
-- 回滚：
--   ALTER TABLE pm_project_bom_link DROP COLUMN bom_no, DROP COLUMN bom_version;
--   ALTER TABLE pm_project_bom_history DROP COLUMN bom_no, DROP COLUMN from_bom_version, DROP COLUMN to_bom_version;
--   ALTER TABLE pm_project_qa_link DROP COLUMN insp_task_no;
--   （快照列均可空，历史行不回刷；亦可先备份相关三表。）
-- 执行后：按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。
-- 注意：代码侧 link/履历写入已引用新列，本脚本须先于新版本发布执行。

SET NAMES utf8mb4;

-- ============================================================
-- 1) pm_project_bom_link：BOM 单号/版本号快照（关联时按已发布版本行写入）
-- ============================================================
SET @add_bl_bom_no := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_bom_link'
                        AND column_name = 'bom_no'),
              'SELECT ''pm_project_bom_link.bom_no 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE pm_project_bom_link ADD COLUMN bom_no VARCHAR(64) NULL COMMENT ''BOM单号快照（关联时自 material_bom.bom_no 写入，Q118，可空）'' AFTER bom_version_id')
);
PREPARE st FROM @add_bl_bom_no; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_bl_bom_ver := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_bom_link'
                        AND column_name = 'bom_version'),
              'SELECT ''pm_project_bom_link.bom_version 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE pm_project_bom_link ADD COLUMN bom_version VARCHAR(32) NULL COMMENT ''BOM版本号快照（关联时自 material_bom.bom_version 写入，Q118，可空）'' AFTER bom_no')
);
PREPARE st FROM @add_bl_bom_ver; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 2) pm_project_bom_history：履历两侧版本可读快照
-- ============================================================
SET @add_bh_bom_no := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_bom_history'
                        AND column_name = 'bom_no'),
              'SELECT ''pm_project_bom_history.bom_no 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE pm_project_bom_history ADD COLUMN bom_no VARCHAR(64) NULL COMMENT ''BOM单号快照（按变更后版本行写入，悬空时为空，Q118，可空）'' AFTER to_bom_version_id')
);
PREPARE st FROM @add_bh_bom_no; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_bh_from_ver := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_bom_history'
                        AND column_name = 'from_bom_version'),
              'SELECT ''pm_project_bom_history.from_bom_version 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE pm_project_bom_history ADD COLUMN from_bom_version VARCHAR(32) NULL COMMENT ''变更前BOM版本号快照（源版本已删时为空，Q118，可空）'' AFTER bom_no')
);
PREPARE st FROM @add_bh_from_ver; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_bh_to_ver := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_bom_history'
                        AND column_name = 'to_bom_version'),
              'SELECT ''pm_project_bom_history.to_bom_version 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE pm_project_bom_history ADD COLUMN to_bom_version VARCHAR(32) NULL COMMENT ''变更后BOM版本号快照（Q118，可空）'' AFTER from_bom_version')
);
PREPARE st FROM @add_bh_to_ver; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 3) pm_project_qa_link：检验任务单号快照
-- ============================================================
SET @add_qa_task_no := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_qa_link'
                        AND column_name = 'insp_task_no'),
              'SELECT ''pm_project_qa_link.insp_task_no 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE pm_project_qa_link ADD COLUMN insp_task_no VARCHAR(64) NULL COMMENT ''检验任务单号快照（关联时自 qm_inspection_task.task_no 写入，Q118，可空）'' AFTER link_type')
);
PREPARE st FROM @add_qa_task_no; EXECUTE st; DEALLOCATE PREPARE st;
