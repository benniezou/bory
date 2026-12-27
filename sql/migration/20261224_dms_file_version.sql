-- ============================================================================
-- 20261224_dms_file_version.sql
-- N-61（外部第三轮复核重编号为 "N-206 DMS 根本没有版本能力"）：统一文件（DMS）引入版本链
--   根因（实测，非推测）：DMS 没有版本表/列（`grep -riE 'version_no|versionNo|revision|@Version|
--         parent_file_id|version_seq|is_current' bory-dms/src/main` = 0 命中；`SysFile.java:22-60`
--         16 个字段无任何版本语义），且生命周期三处判据**只看有没有 ACTIVE 绑定**：
--         ① `SysFileMapper.java:46-49` selectOrphanCandidates：`file_status='ACTIVE'` 且
--            `NOT EXISTS(ACTIVE relation)` 即列为孤儿；
--         ② `FileLifecycleTxService.java:67-71` markOrphanDeleting 复核同一条件后置 DELETING；
--         ③ 同文件 DELETING→DELETED 后，无存活逻辑文件引用的物理对象被标记删除、落盘对象移除。
--         因此"换版=上传新文件 + 旧 relation 置 REMOVED"之后，旧版在 orphanRetentionDays 天后
--         被回收，**原版内容物理消失**——合同、质量记录换版后不可回溯。
--   方案（本脚本）：单文件锚 + 追加式版本表。`sys_file.id` 作为版本链锚点保持不变，
--         每次换版插一行 `sys_file_version(file_id, version_no, blob_id)`，当前版 = MAX(version_no)，
--         内容指针沿用既有 `sys_file.blob_id`（新增列会与之构成循环外键，故不加 current_version_id）。
--   不采用 parent_file_id + version_seq + is_current 三列内联方案，理由见下方"设计裁定"。
--   执行库：主库 aerps。**本脚本尚未执行**（DDL 需授权窗口），仅登记待执行。
--   幂等：CREATE TABLE IF NOT EXISTS；回填按 uk_company_file_version 键 NOT EXISTS 守卫，可重复执行。
--   回滚（确认无业务引用时手工执行）：DROP TABLE IF EXISTS sys_file_version;
--   ⚠ 生效边界：本脚本只建表与回填 v1，**不改任何回收行为**。版本能力真正生效必须同批上代码
--         （见文末"必须同批的代码改动"）；只跑本脚本 = 有表无链，旧版仍会被回收。
-- ============================================================================
SET NAMES utf8mb4;

-- ============ 设计裁定（写进脚本，避免后续轮次重复讨论） ============
-- 1) 不加 `is_current`：它与 MAX(version_no) 及 sys_file.blob_id 三重表达同一事实，两处真相必然漂移；
--    且同内容重传时新旧版本 blob_id 相同（`uk_company_hash_size` 内容寻址复用），按 blob 判"当前"会失效。
-- 2) 不加 `parent_file_id` 自引用链：那要求每版一个新 `sys_file` 行，而 `sys_file_relation` 外键
--    （fk_relation_file_company → sys_file(id, company_id)）与下载六层鉴权都以 file_id 为锚
--    （`FileContentService:L97 canAccess`：无 ACTIVE relation 直接拒绝）。每换一版都要迁移/复制 relation，
--    改动面覆盖上传、下载、回收三处；单锚点方案把换版收敛为"插一行 + 更新 sys_file.blob_id"。
-- 3) 不冗余 file_hash / file_size：二者是 `sys_file_blob` 的既有列，内容寻址且被 fk_version_blob_company
--    RESTRICT 锁住不可变，join 即得，冗余只会带来不一致。
-- 4) 字段名对齐 PLM 既有实现（`sql/pm/01_pm_v1_ddl.sql:159-183` pm_file_version）：
--    version_no INT / version_remark→change_remark / uploaded_by / uploaded_at DATETIME(3)，不另造词汇。

-- ============ 1) 版本表 ============
CREATE TABLE IF NOT EXISTS `sys_file_version` (
    `id` BIGINT NOT NULL COMMENT '文件版本ID，Snowflake；回填的 v1 基线行复用其 file_id',
    `company_id` BIGINT NOT NULL COMMENT '所属公司ID',
    `file_id` BIGINT NOT NULL COMMENT '逻辑文件锚点 sys_file.id，版本链内不变',
    `version_no` INT UNSIGNED NOT NULL COMMENT '版本序号，同一 file_id 内自 1 连续递增；当前版取最大值',
    `blob_id` BIGINT NOT NULL COMMENT '该版本指向的物理对象ID（快照，不随 sys_file.blob_id 后续变更）',
    `change_remark` VARCHAR(500) DEFAULT NULL COMMENT '换版说明，v1 基线行为迁移说明',
    `uploaded_by` BIGINT NOT NULL COMMENT '换版操作人ID',
    `uploaded_at` DATETIME(3) NOT NULL COMMENT '换版时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_id_company` (`id`, `company_id`),
    UNIQUE KEY `uk_company_file_version` (`company_id`, `file_id`, `version_no`),
    KEY `idx_version_blob` (`blob_id`, `company_id`),
    CONSTRAINT `fk_version_file_company` FOREIGN KEY (`file_id`, `company_id`) REFERENCES `sys_file` (`id`, `company_id`) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT `fk_version_blob_company` FOREIGN KEY (`blob_id`, `company_id`) REFERENCES `sys_file_blob` (`id`, `company_id`) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT `chk_version_no` CHECK (`version_no` >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件版本表（版本留证与回收豁免依据）';

-- ============ 2) 存量基线：给"仍在用"的文件补 v1 ============
-- 谓词刻意收窄为「ACTIVE 文件 + 有 ACTIVE 绑定」：
--   只给真正的在用附件建基线版本，使这些文件在将来被解绑（换版）时因持有版本行而免回收；
--   无 ACTIVE 绑定的历史文件保持可回收，否则本脚本会把临时/废弃文件全部豁免，孤儿清理当场失效。
INSERT INTO `sys_file_version`
    (`id`, `company_id`, `file_id`, `version_no`, `blob_id`, `change_remark`, `uploaded_by`, `uploaded_at`)
SELECT f.`id`, f.`company_id`, f.`id`, 1, f.`blob_id`,
       '迁移基线版本（建表前已在用的当前内容，无更早留证）',
       f.`upload_user_id`, f.`upload_time`
  FROM `sys_file` f
 WHERE f.`file_status` = 'ACTIVE'
   AND EXISTS (SELECT 1 FROM `sys_file_relation` r
                WHERE r.`file_id` = f.`id` AND r.`company_id` = f.`company_id`
                  AND r.`relation_status` = 'ACTIVE')
   AND NOT EXISTS (SELECT 1 FROM `sys_file_version` v
                    WHERE v.`company_id` = f.`company_id` AND v.`file_id` = f.`id`
                      AND v.`version_no` = 1);

-- ============ 3) 自校验（只读） ============
-- 3.1 表已建：tbl_cnt = 1
-- SELECT COUNT(*) AS tbl_cnt FROM information_schema.TABLES
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_file_version';
--
-- 3.2 索引与外键齐全：idx_cnt = 3，fk_cnt = 2
-- SELECT COUNT(*) AS idx_cnt FROM information_schema.STATISTICS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_file_version';
-- SELECT COUNT(*) AS fk_cnt FROM information_schema.REFERENTIAL_CONSTRAINTS
--  WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_file_version';
--
-- 3.3 基线覆盖：missing_v1 必须为 0
-- SELECT COUNT(*) AS missing_v1 FROM sys_file f
--  WHERE f.file_status = 'ACTIVE'
--    AND EXISTS (SELECT 1 FROM sys_file_relation r WHERE r.file_id = f.id
--                AND r.company_id = f.company_id AND r.relation_status = 'ACTIVE')
--    AND NOT EXISTS (SELECT 1 FROM sys_file_version v WHERE v.company_id = f.company_id
--                    AND v.file_id = f.id AND v.version_no = 1);
--
-- 3.4 不跳号：gapped 必须为 0（同 file 内 MAX(version_no) = 行数）
-- SELECT COUNT(*) AS gapped FROM (
--   SELECT company_id, file_id, MAX(version_no) AS mx, COUNT(*) AS cnt
--     FROM sys_file_version GROUP BY company_id, file_id) t WHERE t.mx <> t.cnt;
--
-- 3.5 当前版指向一致：current_mismatch 必须为 0（最新版 blob_id = sys_file.blob_id）
-- SELECT COUNT(*) AS current_mismatch FROM sys_file f
--   JOIN (SELECT company_id, file_id, MAX(version_no) AS mx FROM sys_file_version
--          GROUP BY company_id, file_id) g ON g.company_id = f.company_id AND g.file_id = f.id
--   JOIN sys_file_version v ON v.company_id = g.company_id AND v.file_id = g.file_id
--    AND v.version_no = g.mx
--  WHERE f.file_status = 'ACTIVE' AND v.blob_id <> f.blob_id;
--
-- 3.6 二次执行无新增：重跑本脚本后 version_rows 不变
-- SELECT COUNT(*) AS version_rows FROM sys_file_version;

-- ============================================================================
-- 必须同批的代码改动（本脚本不自行生效，登记为 N-61 整改步骤 2）：
--   A. 写入版本行（已完成，`bory-dms` 的 `FileVersionService`）：
--      · 首次绑定：`FileRelationService.bind` 在 TEMPORARY→ACTIVE 之后调
--        `ensureBaseline(fileId, companyId, operatorId)`，链空时写 v1，blob_id = 当时 sys_file.blob_id；
--        幂等重复绑定不写版本行。
--      · 换版：`replace(fileId, incomingFileId, changeRemark)` 先给无链的历史文件补 v1（旧 blob），
--        再追加 version_no = MAX+1 且 blob_id = **新**内容的 blob_id，最后 `updateBlobId` 移动指针。
--        原文写的「旧当前版落一行」是反的：旧内容由既有版本行承载，追加行必须指向新内容，
--        否则 MAX(version_no) 与 sys_file.blob_id 指向不同对象，自校验 3.5 恒红。
--   B. 回收豁免（已完成，实测落在 6 处而非 3 处，漏任一处旧版仍被删）：
--      1) `SysFileMapper.selectOrphanCandidates`  2) `SysFileMapper.countOrphanFiles`
--      3) `mapper/file/SysFileMapper.xml` 的 scope='ORPHAN' 过滤  4) 同文件 selectStats 的 orphanFiles CASE
--         —— 3/4 缺失时管理端"孤儿文件"列表与统计卡片仍会把已豁免文件列为待清理，候选集 ≠ 展示集。
--      5) `SysFileBlobMapper.selectUnreferencedBlobs` 按 blob_id 豁免
--         —— 缺这一处时旧版内容只被 sys_file_version 引用，物理对象仍会被 GC 删除，换版留证直接失效。
--      6) `FileLifecycleTxService` 三处行锁复核：markOrphanDeleting（按 file_id）、
--         markFileDeletedAndDetachBlob 与 detachUnreferencedBlob（按 blob_id）。
--      谓词统一为 `NOT EXISTS (SELECT 1 FROM sys_file_version v WHERE v.<key> = ... AND v.company_id = ...)`，
--      file_id 侧走 uk_company_file_version 最左前缀，blob_id 侧走 idx_version_blob。
--   C. 接口面（已完成）：`POST /api/common/v1/files/{fileId}/versions`（换版，沿用 common:file:bind）、
--      `GET  /api/common/v1/files/{fileId}/versions`（列表，沿用 common:file:query）、
--      `GET  /api/common/v1/files/{fileId}/versions/{versionNo}/content`（历史版下载，沿用 common:file:download）；
--      未新增权限点，也未新增 OperationType 枚举值（`chk_file_operation_type` 只允许既有 8 值，
--      换版审计按 UPLOAD 记录，操作人与时间落在 sys_file_version 行上）。
--   D. 执行顺序：本脚本必须先于放量执行。表不存在时 bind() 事务内的 ensureBaseline 会抛错并让
--      整个绑定回滚（对外表现为 FILE_007 文件绑定失败），因此「只上代码不跑 DDL」不可用于线上。
--   E. 验收用例：单测侧已覆盖（FileVersionServiceTest 19、FileVersionRecycleGuardTest 7、
--      FileRelationServiceBaselineTest 4、FileContentServiceVersionTest 3、FileVersionEndpointContractTest 4）；
--      隔离库实测「上传→绑定→换版→解绑→跑孤儿清理」后旧版物理对象仍在、版本行数 = 2、
--      MAX(version_no) 指向新 blob，并补反向用例证明无版本行的废弃文件仍被回收——留到发版窗口执行。
-- ============================================================================
