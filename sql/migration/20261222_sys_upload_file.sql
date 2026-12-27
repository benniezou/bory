-- 20261222_sys_upload_file.sql
-- BORY-12-0066（Q025）通用上传/下载越权收敛：上传文件登记表（增量方案）。
-- 现状：/common/upload(s) 不记录归属，/common/download/resource 任意认证用户可按
--       服务端路径直取 profile 目录（含上传目录）任意文件（横向越权）。
-- 方案：新增 sys_upload_file，上传时登记 file_id/资源路径/原始名/归属人/部门/业务类型；
--       通用下载端点按登记结果授权（归属人或管理员），未登记文件拒绝路径直取。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 执行库：主库 aerps（application-druid.yml 默认数据源；从库不单独执行）。
-- 备份：新表为纯增量，无既有数据改动；执行前按 DDL 评审要求完成目标库当日备份即可。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例演练；
--           3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚：DROP TABLE IF EXISTS sys_upload_file;
-- 注意：先执行本 DDL 再发布应用代码，否则通用上传将因登记失败返回错误（设计为显式失败，
--       不静默产生不可下载文件）。

CREATE TABLE IF NOT EXISTS `sys_upload_file` (
  `file_id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `resource_path` varchar(500) NOT NULL COMMENT '资源访问路径（含 /profile 前缀的服务端相对路径）',
  `original_name` varchar(255) DEFAULT NULL COMMENT '上传原始文件名',
  `business_type` varchar(64) NOT NULL DEFAULT 'common' COMMENT '业务类型：common=通用暂存，业务域接入后细化',
  `owner_user_id` bigint NOT NULL COMMENT '归属用户ID（上传者）',
  `owner_dept_id` bigint DEFAULT NULL COMMENT '归属部门ID',
  `create_by` varchar(64) DEFAULT NULL COMMENT '登记人账号',
  `create_time` datetime DEFAULT NULL COMMENT '登记时间',
  PRIMARY KEY (`file_id`),
  UNIQUE KEY `uk_sys_upload_file_path` (`resource_path`),
  KEY `idx_sys_upload_file_owner` (`owner_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通用上传文件登记（下载授权依据，只增不改）';

-- 存量数据（本表建立前经 /common/upload 上传的文件）无归属信息，无法自动回填：
-- 应用侧口径为「未登记 → 仅管理员可经通用端点下载」。若业务确认可按
-- 资源目录前缀批量认领（如按 sys_user.avatar、业务附件表引用反查 owner），
-- 需另行评审后补 DML，见工单回报「阻塞待确认」项。
