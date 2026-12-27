-- =====================================================================
-- 20261220_insp_unified_engine_schema.sql
-- ADM 行政巡检 + EAM 设备点检 + EAM 设备保养 统一引擎完整 DDL（修订版）
--
-- 基线：附件《ADM / EAM 统一巡检与点检引擎完整 DDL》34 表草稿（2026-12-20）
-- 修订：按 DDL 复核冻结项修订，并新增 1 张结果附件关系表，共 35 张表。
--   A. 统一项目/模板/API 配置：7 张
--   B. 对象配置与计划排程：6 张
--   C. 任务、结果、API 日志、生成日志、结果附件：7 张
--   D. 统一异常整改与复查：4 张
--   E. EAM 设备保养：11 张
--
-- 冻结口径（与 2026-12-20 复核确认一致）：
--   1. 当前 BORY 为单公司模式，本批 35 张表不建 company_id；所有唯一键不再含公司列。
--   2. 地点对象 LOCATION → gad_site.id（现有地点主档 gad_site，不存在 md_location）；
--      设备对象 EQUIPMENT → md_equipment.id（bory-gad 的 EAM 设备档案）。
--      object_id / object_location_id / location_id 均为逻辑多态引用，不建物理外键。
--   3. 逻辑删除统一：del_flag CHAR(1) NOT NULL DEFAULT '0'（0存在 2删除）；
--      需要业务编码唯一复用的表附 STORED 生成列 active_flag（有效1/删除NULL），
--      唯一键统一带 active_flag，软删后允许重建同编码。
--      任务/结果/履历/日志/附件等只追加表不设 del_flag，生命周期由状态机终止。
--   4. 审计字段统一：create_by / update_by 使用 BIGINT（人员ID），
--      create_time / update_time 使用 DATETIME(3)；全表均包含这 4 列。
--      所有时间列由应用按 Asia/Shanghai 写入，不使用 CURRENT_TIMESTAMP 数据库默认值。
--   5. 字符集统一 utf8mb4，排序规则统一 utf8mb4_0900_ai_ci（与 gad_site 及库内多数表一致；
--      与 md_equipment 的 utf8mb4_unicode_ci 联表按主键ID进行，不直接比较字符串）。
--   6. EAM 保养接入共享项目库/模板/规则：eam_maintenance_standard 可关联 insp_template，
--      标准项目与任务项目引用 insp_item.id，并保存 data_type/field_config/rule 快照。
--   7. 统一字典（尽量收敛值域，全部大写）：
--      business_domain：ADM / EAM
--      object_type：LOCATION / EQUIPMENT
--      item_usage：INSPECTION（巡检/点检）/ SPECIAL（专项）/ MAINTENANCE（保养）
--      data_type：BOOLEAN / NUMBER / SINGLE_SELECT / MULTI_SELECT / TEXT / DATE / DATETIME / FILE
--      data_source：MANUAL / API / SYSTEM
--      collection_strategy：READ_ONLY / EDITABLE
--      abnormal_level：LOW / MEDIUM / HIGH
--      result_status：PASS / FAIL / NOT_APPLICABLE
--      record_result：PASS / FAIL / CONDITIONAL
--      item_status：PENDING / COMPLETED / FAILED / NOT_APPLICABLE
--      task_status：PENDING / IN_PROGRESS / PENDING_ACCEPTANCE / COMPLETED / CANCELLED
--      plan_status：DRAFT / ACTIVE / SUSPENDED / CLOSED
--      config_source：TEMPLATE / OBJECT / CUSTOM
--      rectification_status：PENDING / IN_PROGRESS / PENDING_REVIEW / CLOSED / CANCELLED
--      review_result：PASS / FAIL
--      source_type（整改来源）：INSPECTION / MAINTENANCE
--      file_role：RESULT / RECTIFICATION / REVIEW / BEFORE / AFTER / OTHER
--      rule_type：OPTION / NUMBER / EXPRESSION
--      maintenance_type：ROUTINE / PREVENTIVE / OVERHAUL
--      trigger_mode：CALENDAR / RUN_HOURS / PRODUCTION_QTY / COMBINED / MANUAL
--
-- 旧表迁移与切换顺序（DML 迁移脚本另行编写，不包含在本 DDL 内；本脚本不 DROP 旧表）：
--   1) 执行本 DDL 仅创建 35 张新表，不修改、不删除任何既有表。
--   2) 旧写入口下线或切为只读，禁止新旧双写；如过渡期必须双写，只能由应用层幂等写。
--   3) 执行独立 DML 迁移脚本，旧→新映射：
--        gad_admin_inspection_plan        → insp_plan / insp_plan_schedule
--        gad_admin_inspection_item        → insp_item / insp_template / insp_template_item
--        gad_admin_inspection_record      → insp_task / insp_task_item
--        gad_admin_inspection_result      → insp_task_item / insp_result / insp_result_history
--        gad_admin_inspection_rectification
--                                          → insp_rectification / insp_rectification_log
--                                            / insp_rectification_review / insp_rectification_file
--        md_equipment_inspection*         → insp_item / insp_template / insp_plan
--                                            / insp_task / insp_task_item / insp_result
--        md_equipment_maintenance_task    → eam_maintenance_standard / eam_maintenance_plan
--                                            / eam_maintenance_task / eam_maintenance_task_item
--                                            / eam_maintenance_record / eam_maintenance_history
--        md_equipment_repair              保留为维修工单主表；整改 linked_repair_order_id
--                                            → md_equipment_repair.id，不用整改替代维修工单。
--   4) 代码与新接口切换到新表并灰度；校验迁移数量、状态、附件、幂等键后再验收。
--   5) 旧表保留只读观察期并完成备份后，由单独审批的迁移脚本下线，禁止本脚本直接 DROP。
--
-- 编号规则（须在执行 DDL 后通过现有编号引擎补登记，本 DDL 不插入 sys_number_rule）：
--   INSP_ITEM_CODE                 固定前缀 II + yyyyMMdd + 4 位日流水
--   INSP_PLAN_CODE                 固定前缀 IP + yyyyMMdd + 4 位日流水
--   INSP_TASK_CODE                 固定前缀 IT + yyyyMMdd + 5 位日流水
--   INSP_RECTIFICATION_CODE        固定前缀 IR + yyyyMMdd + 4 位日流水
--   EAM_MAINTENANCE_STANDARD_CODE  固定前缀 MS + yyyyMM + 4 位月流水
--   EAM_MAINTENANCE_PLAN_CODE      固定前缀 MP + yyyyMMdd + 4 位日流水
--   EAM_MAINTENANCE_TASK_CODE      固定前缀 PM + yyyyMM + 5 位月流水（延续既有 EAM 保养单格式）
--
-- 幂等/权限/快照应用约束：
--   - 任务生成幂等：generation_key 非空且唯一；insp_task 另加计划对象+日期+执行槽唯一键；
--     Redis 锁只是性能优化，数据库唯一键为最终防线。
--   - 对象校验：LOCATION 查 gad_site（有效、未删除）；EQUIPMENT 查 md_equipment（未删除、在用/可检查）；
--     对象快照在任务生成时固化，后续主档改名/移动不影响历史任务。
--   - 结果更正：先写 insp_result_history 再更新 insp_result；提交版本使用 result_version 乐观校验。
--   - 一异常一整改：source_type + source_task_item_id 唯一，取消后不可重复生成同一来源整改。
--   - API 凭据只存 credential_ref；请求/响应摘要脱敏，严禁存明文密钥或敏感业务数据。
--   - 文件统一引用 sys_upload_file.file_id；库存流水/领料必须调用现有库存业务服务，写入 inv_transaction.id。
--   - 本 DDL 不创建/修改既有主数据：gad_site、md_equipment、md_equipment_repair、material、inv_transaction、sys_upload_file。
--
-- 执行前必须：1) 隔离库演练；2) 备份 aerps；3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚：本脚本仅新增表；回滚按 A→E 逆序 DROP 本批 35 张表，执行前确认无业务数据或已备份。
-- =====================================================================

SET NAMES utf8mb4;

-- =====================================================================
-- A. 统一检查项目、模板与 API 数据源配置（7 张）
-- =====================================================================

CREATE TABLE IF NOT EXISTS insp_item (
  id BIGINT NOT NULL COMMENT '雪花主键',
  item_code VARCHAR(64) NOT NULL COMMENT '项目编码（统一编号引擎 INSP_ITEM_CODE 生成）',
  item_name VARCHAR(128) NOT NULL COMMENT '项目名称',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  item_usage VARCHAR(24) NOT NULL COMMENT '用途：INSPECTION巡检点检/SPECIAL专项/MAINTENANCE保养',
  category_code VARCHAR(64) DEFAULT NULL COMMENT '项目分类编码',
  data_type VARCHAR(24) NOT NULL COMMENT '数据类型：BOOLEAN/NUMBER/SINGLE_SELECT/MULTI_SELECT/TEXT/DATE/DATETIME/FILE',
  data_source VARCHAR(16) NOT NULL DEFAULT 'MANUAL' COMMENT '数据来源：MANUAL/API/SYSTEM',
  collection_strategy VARCHAR(24) NOT NULL DEFAULT 'READ_ONLY' COMMENT '采集策略：READ_ONLY/EDITABLE',
  unit VARCHAR(32) DEFAULT NULL COMMENT '计量单位',
  default_value JSON DEFAULT NULL COMMENT '默认值',
  field_config JSON DEFAULT NULL COMMENT '控件配置、校验配置（TEXT多行/图片accept等在此表达）',
  description VARCHAR(500) DEFAULT NULL COMMENT '项目说明',
  is_required TINYINT NOT NULL DEFAULT 1 COMMENT '是否必填：0否1是',
  allow_na TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许不适用：0否1是',
  require_remark_on_abnormal TINYINT NOT NULL DEFAULT 1 COMMENT '异常时必须填说明：0否1是',
  require_photo_on_abnormal TINYINT NOT NULL DEFAULT 0 COMMENT '异常时必须传照片：0否1是',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  version_no INT NOT NULL DEFAULT 1 COMMENT '项目配置版本号',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_item_code (item_code, active_flag),
  KEY idx_insp_item_domain_usage (business_domain, item_usage, status),
  KEY idx_insp_item_category (category_code, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一检查项目库（ADM巡检/EAM点检/EAM保养共用）';

CREATE TABLE IF NOT EXISTS insp_item_option (
  id BIGINT NOT NULL COMMENT '雪花主键',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  option_code VARCHAR(64) NOT NULL COMMENT '选项编码',
  option_label VARCHAR(128) NOT NULL COMMENT '选项显示名',
  option_value VARCHAR(256) NOT NULL COMMENT '选项值',
  is_abnormal TINYINT NOT NULL DEFAULT 0 COMMENT '是否异常选项：0否1是',
  is_default TINYINT NOT NULL DEFAULT 0 COMMENT '是否默认选项：0否1是',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_item_option (item_id, option_code, active_flag),
  KEY idx_insp_item_option_item (item_id, status, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查项目选项';

CREATE TABLE IF NOT EXISTS insp_item_rule (
  id BIGINT NOT NULL COMMENT '雪花主键',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  rule_code VARCHAR(64) NOT NULL COMMENT '规则编码',
  rule_name VARCHAR(128) NOT NULL COMMENT '规则名称',
  rule_type VARCHAR(24) NOT NULL COMMENT '规则类型：OPTION选项判定/NUMBER数值范围/EXPRESSION表达式',
  rule_expression JSON NOT NULL COMMENT '规则参数JSON；后端解释执行，禁止直接执行任意SQL/脚本',
  result_level VARCHAR(16) NOT NULL DEFAULT 'MEDIUM' COMMENT '异常级别：LOW/MEDIUM/HIGH',
  priority_no INT NOT NULL DEFAULT 100 COMMENT '优先级（数值越小越先）',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否1是',
  effective_from DATETIME(3) DEFAULT NULL COMMENT '生效时间',
  effective_to DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_item_rule_code (item_id, rule_code, active_flag),
  KEY idx_insp_item_rule_enabled (item_id, enabled, priority_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查项目判断规则';

CREATE TABLE IF NOT EXISTS insp_api_config (
  id BIGINT NOT NULL COMMENT '雪花主键',
  api_code VARCHAR(64) NOT NULL COMMENT 'API配置编码',
  api_name VARCHAR(128) NOT NULL COMMENT 'API配置名称',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  endpoint_type VARCHAR(16) NOT NULL DEFAULT 'HTTP' COMMENT '端点类型：HTTP',
  http_method VARCHAR(12) NOT NULL DEFAULT 'GET' COMMENT 'HTTP方法：GET/POST',
  endpoint_url VARCHAR(1000) NOT NULL COMMENT '接口地址',
  auth_type VARCHAR(24) NOT NULL DEFAULT 'NONE' COMMENT '认证方式：NONE/BEARER/API_KEY',
  credential_ref VARCHAR(256) DEFAULT NULL COMMENT '凭据引用（密钥存安全配置，不存明文）',
  request_config JSON DEFAULT NULL COMMENT '请求参数配置',
  response_config JSON DEFAULT NULL COMMENT '响应解析配置',
  timeout_ms INT NOT NULL DEFAULT 10000 COMMENT '超时毫秒',
  retry_times TINYINT NOT NULL DEFAULT 1 COMMENT '失败重试次数',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否1是',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_api_code (api_code, active_flag),
  KEY idx_insp_api_domain_enabled (business_domain, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查API数据源配置';

CREATE TABLE IF NOT EXISTS insp_api_mapping (
  id BIGINT NOT NULL COMMENT '雪花主键',
  api_config_id BIGINT NOT NULL COMMENT 'API配置ID，insp_api_config.id',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  target_field VARCHAR(64) NOT NULL DEFAULT 'value' COMMENT '映射目标字段（默认value）',
  request_mapping JSON DEFAULT NULL COMMENT '请求参数映射',
  response_path VARCHAR(500) NOT NULL COMMENT '响应取值路径',
  value_transform JSON DEFAULT NULL COMMENT '值转换配置',
  null_policy VARCHAR(16) NOT NULL DEFAULT 'ERROR' COMMENT '空值策略：ERROR/EMPTY/DEFAULT',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否1是',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_api_mapping (api_config_id, item_id, target_field, active_flag),
  KEY idx_insp_api_mapping_item (item_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='API字段映射（支持同一项目多目标字段）';

CREATE TABLE IF NOT EXISTS insp_template (
  id BIGINT NOT NULL COMMENT '雪花主键',
  template_code VARCHAR(64) NOT NULL COMMENT '模板编码',
  template_name VARCHAR(128) NOT NULL COMMENT '模板名称',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  item_usage VARCHAR(24) NOT NULL COMMENT '用途：INSPECTION/SPECIAL/MAINTENANCE',
  applicable_object_types JSON NOT NULL COMMENT '适用对象类型JSON数组：["LOCATION"]或["EQUIPMENT"]',
  description VARCHAR(500) DEFAULT NULL COMMENT '模板说明',
  version_no INT NOT NULL DEFAULT 1 COMMENT '模板版本号',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/ACTIVE/INACTIVE',
  effective_from DATETIME(3) DEFAULT NULL COMMENT '生效时间',
  effective_to DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_template_code (template_code, version_no, active_flag),
  KEY idx_insp_template_domain (business_domain, item_usage, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一检查模板（ADM巡检/EAM点检/EAM保养标准共用）';

CREATE TABLE IF NOT EXISTS insp_template_item (
  id BIGINT NOT NULL COMMENT '雪花主键',
  template_id BIGINT NOT NULL COMMENT '模板ID，insp_template.id',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  item_version_no INT NOT NULL DEFAULT 1 COMMENT '项目版本号快照',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  is_required TINYINT NOT NULL DEFAULT 1 COMMENT '是否必填：0否1是',
  allow_na TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许不适用：0否1是',
  require_photo TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求照片：0否1是',
  require_remark TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求备注：0否1是',
  item_override JSON DEFAULT NULL COMMENT '模板级项目配置覆盖',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_template_item (template_id, item_id, active_flag),
  KEY idx_insp_template_item_sort (template_id, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查模板项目明细';

-- =====================================================================
-- B. 业务对象配置与计划排程（6 张）
-- =====================================================================

CREATE TABLE IF NOT EXISTS insp_object_config (
  id BIGINT NOT NULL COMMENT '雪花主键',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  item_usage VARCHAR(24) NOT NULL COMMENT '用途：INSPECTION/SPECIAL/MAINTENANCE',
  object_type VARCHAR(24) NOT NULL COMMENT '对象类型：LOCATION→gad_site.id / EQUIPMENT→md_equipment.id',
  object_id BIGINT NOT NULL COMMENT '对象ID：LOCATION=gad_site.id；EQUIPMENT=md_equipment.id',
  object_code_snapshot VARCHAR(64) NOT NULL COMMENT '对象编码快照',
  object_name_snapshot VARCHAR(128) NOT NULL COMMENT '对象名称快照',
  template_id BIGINT DEFAULT NULL COMMENT '模板ID，insp_template.id',
  config_source VARCHAR(16) NOT NULL DEFAULT 'TEMPLATE' COMMENT '配置来源：TEMPLATE/CUSTOM',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否1是',
  effective_from DATE DEFAULT NULL COMMENT '生效日期',
  effective_to DATE DEFAULT NULL COMMENT '失效日期',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_object_config (business_domain, item_usage, object_type, object_id, active_flag),
  KEY idx_insp_object_config_template (template_id, enabled),
  KEY idx_insp_object_config_object (object_type, object_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务对象检查配置（按对象+用途支持多套配置）';

CREATE TABLE IF NOT EXISTS insp_object_item (
  id BIGINT NOT NULL COMMENT '雪花主键',
  object_config_id BIGINT NOT NULL COMMENT '对象配置ID，insp_object_config.id',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  config_action VARCHAR(12) NOT NULL DEFAULT 'ADD' COMMENT '动作：ADD新增/OVERRIDE覆盖/REMOVE移除',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  is_required TINYINT NOT NULL DEFAULT 1 COMMENT '是否必填：0否1是',
  allow_na TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许不适用：0否1是',
  require_photo TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求照片：0否1是',
  require_remark TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求备注：0否1是',
  item_override JSON DEFAULT NULL COMMENT '对象级项目配置覆盖',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_object_item (object_config_id, item_id, active_flag),
  KEY idx_insp_object_item_sort (object_config_id, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务对象检查项目配置';

CREATE TABLE IF NOT EXISTS insp_plan (
  id BIGINT NOT NULL COMMENT '雪花主键',
  plan_code VARCHAR(64) NOT NULL COMMENT '计划编号（统一编号引擎 INSP_PLAN_CODE 生成）',
  plan_name VARCHAR(128) NOT NULL COMMENT '计划名称',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  item_usage VARCHAR(24) NOT NULL COMMENT '用途：INSPECTION/SPECIAL',
  template_id BIGINT DEFAULT NULL COMMENT '默认模板ID，insp_template.id',
  schedule_mode VARCHAR(16) NOT NULL DEFAULT 'CALENDAR' COMMENT '排程模式：CALENDAR/MANUAL',
  start_date DATE NOT NULL COMMENT '开始日期',
  end_date DATE DEFAULT NULL COMMENT '结束日期',
  default_assignee_id BIGINT DEFAULT NULL COMMENT '默认执行人ID',
  overdue_policy VARCHAR(16) NOT NULL DEFAULT 'KEEP_OPEN' COMMENT '逾期策略：仅KEEP_OPEN（逾期保留可继续，取消走手动取消）',
  generation_enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否自动生成任务：0否1是',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/ACTIVE/SUSPENDED/CLOSED',
  description VARCHAR(500) DEFAULT NULL COMMENT '计划说明',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_plan_code (plan_code, active_flag),
  KEY idx_insp_plan_generation (status, generation_enabled, start_date, end_date),
  KEY idx_insp_plan_domain (business_domain, item_usage)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一检查计划';

CREATE TABLE IF NOT EXISTS insp_plan_object (
  id BIGINT NOT NULL COMMENT '雪花主键',
  plan_id BIGINT NOT NULL COMMENT '计划ID，insp_plan.id',
  object_type VARCHAR(24) NOT NULL COMMENT '对象类型：LOCATION→gad_site.id / EQUIPMENT→md_equipment.id',
  object_id BIGINT NOT NULL COMMENT '对象ID：LOCATION=gad_site.id；EQUIPMENT=md_equipment.id',
  object_code_snapshot VARCHAR(64) NOT NULL COMMENT '对象编码快照',
  object_name_snapshot VARCHAR(128) NOT NULL COMMENT '对象名称快照',
  object_location_id BIGINT DEFAULT NULL COMMENT '对象所在地点ID，gad_site.id（地点对象可与object_id相同）',
  template_id BIGINT DEFAULT NULL COMMENT '对象级模板ID，insp_template.id',
  assignee_id BIGINT DEFAULT NULL COMMENT '该对象指定执行人ID',
  config_source VARCHAR(16) NOT NULL DEFAULT 'TEMPLATE' COMMENT '配置来源：TEMPLATE/OBJECT/CUSTOM',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否1是',
  effective_from DATE DEFAULT NULL COMMENT '生效日期',
  effective_to DATE DEFAULT NULL COMMENT '失效日期',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_plan_object (plan_id, object_type, object_id, active_flag),
  KEY idx_insp_plan_object_object (object_type, object_id, enabled),
  KEY idx_insp_plan_object_assignee (assignee_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查计划适用对象';

CREATE TABLE IF NOT EXISTS insp_plan_schedule (
  id BIGINT NOT NULL COMMENT '雪花主键',
  plan_id BIGINT NOT NULL COMMENT '计划ID，insp_plan.id',
  schedule_type VARCHAR(20) NOT NULL COMMENT '排程类型：DAILY/WEEKLY/MONTHLY/INTERVAL/ONCE',
  interval_value INT DEFAULT NULL COMMENT '间隔值（INTERVAL使用）',
  weekdays JSON DEFAULT NULL COMMENT '周几执行（WEEKLY使用）',
  month_days JSON DEFAULT NULL COMMENT '每月几号执行（MONTHLY使用）',
  execution_time TIME NOT NULL DEFAULT '09:00:00' COMMENT '执行时刻',
  execution_slot VARCHAR(32) NOT NULL DEFAULT 'DEFAULT' COMMENT '执行槽位（同计划内唯一）',
  grace_minutes INT NOT NULL DEFAULT 0 COMMENT '宽限分钟',
  timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Shanghai' COMMENT '时区',
  effective_from DATE NOT NULL COMMENT '生效日期',
  effective_to DATE DEFAULT NULL COMMENT '失效日期',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否1是',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_plan_schedule_slot (plan_id, execution_slot, active_flag),
  KEY idx_insp_plan_schedule (plan_id, enabled, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查计划排程规则';

CREATE TABLE IF NOT EXISTS insp_plan_object_item (
  id BIGINT NOT NULL COMMENT '雪花主键',
  plan_object_id BIGINT NOT NULL COMMENT '计划对象ID，insp_plan_object.id',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  config_action VARCHAR(12) NOT NULL DEFAULT 'ADD' COMMENT '动作：ADD新增/OVERRIDE覆盖/REMOVE移除',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  is_required TINYINT NOT NULL DEFAULT 1 COMMENT '是否必填：0否1是',
  allow_na TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许不适用：0否1是',
  require_photo TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求照片：0否1是',
  require_remark TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求备注：0否1是',
  item_override JSON DEFAULT NULL COMMENT '计划对象级项目配置覆盖',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_plan_object_item (plan_object_id, item_id, active_flag),
  KEY idx_insp_plan_object_item_sort (plan_object_id, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='计划对象项目覆盖配置';

-- =====================================================================
-- C. 任务、任务项目、结果、结果历史、API日志、生成日志、结果附件（7 张）
-- =====================================================================

CREATE TABLE IF NOT EXISTS insp_task (
  id BIGINT NOT NULL COMMENT '雪花主键',
  task_code VARCHAR(64) NOT NULL COMMENT '任务编号（统一编号引擎 INSP_TASK_CODE 生成）',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  item_usage VARCHAR(24) NOT NULL COMMENT '用途：INSPECTION/SPECIAL',
  plan_id BIGINT DEFAULT NULL COMMENT '计划ID，insp_plan.id；手动任务为空',
  plan_object_id BIGINT DEFAULT NULL COMMENT '计划对象ID，insp_plan_object.id；手动任务为空',
  object_type VARCHAR(24) NOT NULL COMMENT '对象类型：LOCATION→gad_site.id / EQUIPMENT→md_equipment.id',
  object_id BIGINT NOT NULL COMMENT '对象ID：LOCATION=gad_site.id；EQUIPMENT=md_equipment.id',
  object_code_snapshot VARCHAR(64) NOT NULL COMMENT '对象编码快照（生成时固化）',
  object_name_snapshot VARCHAR(128) NOT NULL COMMENT '对象名称快照（生成时固化）',
  object_location_id BIGINT DEFAULT NULL COMMENT '对象所在地点ID，gad_site.id（生成时固化）',
  object_snapshot JSON NOT NULL COMMENT '对象快照JSON（名称/编码/位置/责任人等，生成时固化）',
  template_id BIGINT DEFAULT NULL COMMENT '模板ID，insp_template.id',
  template_version_no INT DEFAULT NULL COMMENT '模板版本号快照',
  assignee_id BIGINT DEFAULT NULL COMMENT '执行人ID',
  assignee_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '执行人姓名快照',
  department_id BIGINT DEFAULT NULL COMMENT '执行部门ID',
  department_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '执行部门名称快照',
  scheduled_date DATE NOT NULL COMMENT '计划执行日期',
  scheduled_at DATETIME(3) NOT NULL COMMENT '计划执行时间（Asia/Shanghai）',
  due_at DATETIME(3) NOT NULL COMMENT '截止时间（Asia/Shanghai）',
  execution_slot VARCHAR(32) NOT NULL DEFAULT 'DEFAULT' COMMENT '执行槽位',
  task_status VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/IN_PROGRESS/PENDING_ACCEPTANCE/COMPLETED/CANCELLED；逾期看is_overdue',
  is_overdue TINYINT NOT NULL DEFAULT 0 COMMENT '是否逾期：0否1是',
  overdue_at DATETIME(3) DEFAULT NULL COMMENT '首次逾期时间',
  overdue_minutes BIGINT NOT NULL DEFAULT 0 COMMENT '逾期分钟数',
  started_at DATETIME(3) DEFAULT NULL COMMENT '开始执行时间',
  submitted_at DATETIME(3) DEFAULT NULL COMMENT '提交完成时间',
  completed_at DATETIME(3) DEFAULT NULL COMMENT '最终完成时间',
  cancelled_at DATETIME(3) DEFAULT NULL COMMENT '取消时间',
  cancel_reason VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
  generation_key VARCHAR(160) NOT NULL COMMENT '幂等键：计划任务GEN:planId:planObjectId:date:slot；手动任务MANUAL:UUID',
  task_snapshot JSON DEFAULT NULL COMMENT '任务生成时配置快照',
  submit_version INT NOT NULL DEFAULT 0 COMMENT '提交版本（乐观校验）',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_task_code (task_code, active_flag),
  UNIQUE KEY uk_insp_task_generation (generation_key, active_flag),
  UNIQUE KEY uk_insp_task_slot (plan_object_id, scheduled_date, execution_slot, active_flag),
  KEY idx_insp_task_assignee (assignee_id, task_status, scheduled_at),
  KEY idx_insp_task_object (object_type, object_id, scheduled_date),
  KEY idx_insp_task_plan (plan_id, scheduled_date),
  KEY idx_insp_task_status_due (task_status, due_at),
  KEY idx_insp_task_domain_date (business_domain, scheduled_date, task_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一检查任务（巡检/点检）';

CREATE TABLE IF NOT EXISTS insp_task_item (
  id BIGINT NOT NULL COMMENT '雪花主键',
  task_id BIGINT NOT NULL COMMENT '任务ID，insp_task.id',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  item_code_snapshot VARCHAR(64) NOT NULL COMMENT '项目编码快照',
  item_name_snapshot VARCHAR(128) NOT NULL COMMENT '项目名称快照',
  item_version_no INT NOT NULL DEFAULT 1 COMMENT '项目版本号快照',
  data_type_snapshot VARCHAR(24) NOT NULL COMMENT '数据类型快照：BOOLEAN/NUMBER/SINGLE_SELECT/MULTI_SELECT/TEXT/DATE/DATETIME/FILE',
  data_source_snapshot VARCHAR(16) NOT NULL COMMENT '数据来源快照：MANUAL/API/SYSTEM',
  collection_strategy_snapshot VARCHAR(24) NOT NULL COMMENT '采集策略快照：READ_ONLY/EDITABLE',
  field_config_snapshot JSON DEFAULT NULL COMMENT '字段/控件配置快照',
  rule_snapshot JSON DEFAULT NULL COMMENT '规则快照（后续项目/规则修改不影响历史任务）',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  is_required TINYINT NOT NULL DEFAULT 1 COMMENT '是否必填：0否1是',
  allow_na TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许不适用：0否1是',
  require_photo TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求照片：0否1是',
  require_remark TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求备注：0否1是',
  item_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '项目状态：PENDING/COMPLETED/FAILED/NOT_APPLICABLE',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_task_item (task_id, item_id),
  KEY idx_insp_task_item_task_sort (task_id, sort_no),
  KEY idx_insp_task_item_item (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务项目快照（不可随模板变更）';

CREATE TABLE IF NOT EXISTS insp_result (
  id BIGINT NOT NULL COMMENT '雪花主键',
  task_id BIGINT NOT NULL COMMENT '任务ID，insp_task.id',
  task_item_id BIGINT NOT NULL COMMENT '任务项目ID，insp_task_item.id',
  result_status VARCHAR(20) NOT NULL COMMENT '结果：PASS/FAIL/NOT_APPLICABLE',
  value_json JSON DEFAULT NULL COMMENT '结构化结果值',
  value_text TEXT COMMENT '文本结果值',
  numeric_value DECIMAL(20,6) DEFAULT NULL COMMENT '数值结果值',
  unit_snapshot VARCHAR(32) DEFAULT NULL COMMENT '计量单位快照',
  is_abnormal TINYINT NOT NULL DEFAULT 0 COMMENT '是否异常：0否1是',
  abnormal_level VARCHAR(16) DEFAULT NULL COMMENT '异常级别：LOW/MEDIUM/HIGH',
  abnormal_reason VARCHAR(1000) DEFAULT NULL COMMENT '异常/问题描述',
  remark VARCHAR(1000) DEFAULT NULL COMMENT '备注',
  source_type VARCHAR(16) NOT NULL DEFAULT 'MANUAL' COMMENT '来源：MANUAL/API/SYSTEM',
  source_log_id BIGINT DEFAULT NULL COMMENT '来源API日志ID，insp_api_log.id',
  collected_at DATETIME(3) DEFAULT NULL COMMENT '采集时间',
  collected_by BIGINT DEFAULT NULL COMMENT '采集人ID',
  collected_by_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '采集人姓名快照',
  latitude DECIMAL(10,7) DEFAULT NULL COMMENT '纬度',
  longitude DECIMAL(10,7) DEFAULT NULL COMMENT '经度',
  location_accuracy DECIMAL(10,2) DEFAULT NULL COMMENT '定位精度（米）',
  result_version INT NOT NULL DEFAULT 1 COMMENT '结果版本号',
  submitted TINYINT NOT NULL DEFAULT 0 COMMENT '是否已提交：0否1是',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_result_task_item (task_item_id),
  KEY idx_insp_result_task (task_id, result_status),
  KEY idx_insp_result_abnormal (is_abnormal, abnormal_level, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查结果当前记录（更正先写insp_result_history）';

CREATE TABLE IF NOT EXISTS insp_result_history (
  id BIGINT NOT NULL COMMENT '雪花主键',
  result_id BIGINT NOT NULL COMMENT '结果ID，insp_result.id',
  task_id BIGINT NOT NULL COMMENT '任务ID，insp_task.id',
  task_item_id BIGINT NOT NULL COMMENT '任务项目ID，insp_task_item.id',
  version_no INT NOT NULL COMMENT '结果版本号',
  before_data JSON DEFAULT NULL COMMENT '变更前数据',
  after_data JSON NOT NULL COMMENT '变更后数据',
  change_reason VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
  change_type VARCHAR(20) NOT NULL COMMENT '变更类型：CREATE/UPDATE/SUBMIT/CORRECTION',
  operator_id BIGINT DEFAULT NULL COMMENT '操作人ID',
  operator_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '操作人姓名快照',
  operated_at DATETIME(3) NOT NULL COMMENT '操作时间（Asia/Shanghai）',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_result_history_version (result_id, version_no),
  KEY idx_insp_result_history_task (task_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查结果历史（只追加）';

CREATE TABLE IF NOT EXISTS insp_api_log (
  id BIGINT NOT NULL COMMENT '雪花主键',
  task_id BIGINT NOT NULL COMMENT '任务ID，insp_task.id',
  task_item_id BIGINT NOT NULL COMMENT '任务项目ID，insp_task_item.id',
  api_config_id BIGINT NOT NULL COMMENT 'API配置ID，insp_api_config.id',
  api_mapping_id BIGINT DEFAULT NULL COMMENT 'API映射ID，insp_api_mapping.id',
  request_summary JSON DEFAULT NULL COMMENT '脱敏后的请求摘要',
  response_summary JSON DEFAULT NULL COMMENT '脱敏后的响应摘要',
  response_value JSON DEFAULT NULL COMMENT '脱敏后的提取值',
  request_at DATETIME(3) NOT NULL COMMENT '请求时间（Asia/Shanghai）',
  response_at DATETIME(3) DEFAULT NULL COMMENT '响应时间',
  duration_ms INT DEFAULT NULL COMMENT '耗时毫秒',
  http_status INT DEFAULT NULL COMMENT 'HTTP状态码',
  call_status VARCHAR(16) NOT NULL COMMENT '调用状态：SUCCESS/FAILED/TIMEOUT',
  error_message VARCHAR(1000) DEFAULT NULL COMMENT '脱敏后的错误信息',
  retry_no TINYINT NOT NULL DEFAULT 0 COMMENT '重试序号',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  KEY idx_insp_api_log_task_item (task_id, task_item_id, create_time),
  KEY idx_insp_api_log_status (call_status, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查API调用日志（只追加、需脱敏）';

CREATE TABLE IF NOT EXISTS insp_task_generation_log (
  id BIGINT NOT NULL COMMENT '雪花主键',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  plan_id BIGINT NOT NULL COMMENT '计划ID，insp_plan.id',
  plan_object_id BIGINT DEFAULT NULL COMMENT '计划对象ID，insp_plan_object.id',
  generation_key VARCHAR(160) NOT NULL COMMENT '生成幂等键',
  scheduled_date DATE NOT NULL COMMENT '计划执行日期',
  execution_slot VARCHAR(32) NOT NULL COMMENT '执行槽位',
  generation_status VARCHAR(16) NOT NULL COMMENT '生成状态：SUCCESS/SKIPPED/FAILED',
  task_id BIGINT DEFAULT NULL COMMENT '生成的任务ID，insp_task.id',
  error_message VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
  started_at DATETIME(3) NOT NULL COMMENT '开始时间',
  finished_at DATETIME(3) DEFAULT NULL COMMENT '结束时间',
  retry_count INT NOT NULL DEFAULT 0 COMMENT '重试次数',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_generation_log_key (generation_key),
  KEY idx_insp_generation_log_plan (plan_id, scheduled_date, generation_status),
  KEY idx_insp_generation_log_domain (business_domain, scheduled_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查任务生成日志（失败隔离、可重试）';

CREATE TABLE IF NOT EXISTS insp_result_file (
  id BIGINT NOT NULL COMMENT '雪花主键',
  result_id BIGINT NOT NULL COMMENT '结果ID，insp_result.id',
  task_id BIGINT NOT NULL COMMENT '任务ID，insp_task.id',
  task_item_id BIGINT NOT NULL COMMENT '任务项目ID，insp_task_item.id',
  file_id BIGINT NOT NULL COMMENT '统一上传文件ID，sys_upload_file.file_id',
  file_role VARCHAR(20) NOT NULL DEFAULT 'RESULT' COMMENT '文件角色：RESULT',
  file_name_snapshot VARCHAR(255) DEFAULT NULL COMMENT '文件名快照',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  KEY idx_insp_result_file_result (result_id, sort_no),
  KEY idx_insp_result_file_task_item (task_id, task_item_id),
  KEY idx_insp_result_file_ref (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查结果附件关联（照片/文件，引用sys_upload_file.file_id）';

-- =====================================================================
-- D. 统一异常整改与复查（4 张）
-- =====================================================================

CREATE TABLE IF NOT EXISTS insp_rectification (
  id BIGINT NOT NULL COMMENT '雪花主键',
  rectification_code VARCHAR(64) NOT NULL COMMENT '整改编号（统一编号引擎 INSP_RECTIFICATION_CODE 生成）',
  business_domain VARCHAR(16) NOT NULL COMMENT '业务域：ADM/EAM',
  source_type VARCHAR(20) NOT NULL DEFAULT 'INSPECTION' COMMENT '来源类型：INSPECTION→insp_task；MAINTENANCE→eam_maintenance_task',
  source_task_id BIGINT NOT NULL COMMENT '来源任务ID：INSPECTION=insp_task.id；MAINTENANCE=eam_maintenance_task.id',
  source_task_item_id BIGINT NOT NULL COMMENT '来源项目ID：INSPECTION=insp_task_item.id；MAINTENANCE=eam_maintenance_task_item.id',
  source_result_id BIGINT DEFAULT NULL COMMENT '来源结果ID：INSPECTION=insp_result.id；MAINTENANCE=eam_maintenance_record.id（可空）',
  item_id BIGINT NOT NULL COMMENT '项目ID，insp_item.id',
  item_code_snapshot VARCHAR(64) NOT NULL COMMENT '项目编码快照',
  item_name_snapshot VARCHAR(128) NOT NULL COMMENT '项目名称快照',
  object_type VARCHAR(24) NOT NULL COMMENT '对象类型：LOCATION→gad_site.id / EQUIPMENT→md_equipment.id',
  object_id BIGINT NOT NULL COMMENT '对象ID：LOCATION=gad_site.id；EQUIPMENT=md_equipment.id',
  object_code_snapshot VARCHAR(64) NOT NULL COMMENT '对象编码快照',
  object_name_snapshot VARCHAR(128) NOT NULL COMMENT '对象名称快照',
  object_location_id BIGINT DEFAULT NULL COMMENT '对象所在地点ID，gad_site.id',
  object_location_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '对象所在地点名称快照',
  abnormal_level VARCHAR(16) NOT NULL COMMENT '异常级别：LOW/MEDIUM/HIGH',
  abnormal_title VARCHAR(200) NOT NULL COMMENT '异常标题',
  abnormal_description TEXT COMMENT '异常描述',
  responsible_department_id BIGINT DEFAULT NULL COMMENT '责任部门ID',
  responsible_department_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '责任部门名称快照',
  responsible_user_id BIGINT DEFAULT NULL COMMENT '整改责任人ID',
  responsible_user_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '整改责任人姓名快照',
  reviewer_user_id BIGINT DEFAULT NULL COMMENT '复查人ID',
  reviewer_user_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '复查人姓名快照',
  original_due_at DATETIME(3) DEFAULT NULL COMMENT '原定截止时间',
  current_due_at DATETIME(3) DEFAULT NULL COMMENT '当前截止时间',
  due_change_reason VARCHAR(500) DEFAULT NULL COMMENT '延期原因',
  rectification_requirement VARCHAR(1000) DEFAULT NULL COMMENT '整改要求',
  rectification_measure VARCHAR(1000) DEFAULT NULL COMMENT '整改措施',
  completion_description VARCHAR(1000) DEFAULT NULL COMMENT '整改完成说明',
  rectification_status VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/IN_PROGRESS/PENDING_REVIEW/CLOSED/CANCELLED',
  previous_rectification_id BIGINT DEFAULT NULL COMMENT '上次同对象同项目整改ID（复发关联）',
  linked_repair_order_id BIGINT DEFAULT NULL COMMENT '关联维修工单ID，md_equipment_repair.id（不替代维修工单）',
  assigned_at DATETIME(3) DEFAULT NULL COMMENT '分派时间',
  submitted_at DATETIME(3) DEFAULT NULL COMMENT '整改完成提交时间',
  closed_at DATETIME(3) DEFAULT NULL COMMENT '复查通过关闭时间',
  cancelled_at DATETIME(3) DEFAULT NULL COMMENT '取消时间',
  cancel_reason VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_rectification_code (rectification_code),
  UNIQUE KEY uk_insp_rectification_source (source_type, source_task_item_id),
  KEY idx_insp_rectification_status (business_domain, rectification_status, current_due_at),
  KEY idx_insp_rectification_responsible (responsible_user_id, rectification_status),
  KEY idx_insp_rectification_object (object_type, object_id, create_time),
  KEY idx_insp_rectification_recurrence (business_domain, object_type, object_id, item_id, create_time),
  KEY idx_insp_rectification_source_ref (source_task_id, source_result_id),
  KEY idx_insp_rectification_previous (previous_rectification_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一异常整改主表（一异常一整改：source_type+source_task_item_id唯一）';

CREATE TABLE IF NOT EXISTS insp_rectification_log (
  id BIGINT NOT NULL COMMENT '雪花主键',
  rectification_id BIGINT NOT NULL COMMENT '整改ID，insp_rectification.id',
  action_type VARCHAR(24) NOT NULL COMMENT '动作：ASSIGN/UPDATE/SUBMIT/REVIEW/CANCEL',
  before_data JSON DEFAULT NULL COMMENT '操作前数据',
  after_data JSON DEFAULT NULL COMMENT '操作后数据',
  action_remark VARCHAR(1000) DEFAULT NULL COMMENT '操作备注',
  operator_id BIGINT DEFAULT NULL COMMENT '操作人ID',
  operator_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '操作人姓名快照',
  operated_at DATETIME(3) NOT NULL COMMENT '操作时间（Asia/Shanghai）',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  KEY idx_insp_rectification_log (rectification_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='异常整改操作日志（只追加）';

CREATE TABLE IF NOT EXISTS insp_rectification_review (
  id BIGINT NOT NULL COMMENT '雪花主键',
  rectification_id BIGINT NOT NULL COMMENT '整改ID，insp_rectification.id',
  review_no INT NOT NULL COMMENT '复查轮次',
  review_result VARCHAR(16) NOT NULL COMMENT '复查结果：PASS/FAIL',
  review_remark VARCHAR(1000) DEFAULT NULL COMMENT '复查说明',
  reviewer_user_id BIGINT NOT NULL COMMENT '复查人ID（不得为整改责任人本人）',
  reviewer_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '复查人姓名快照',
  reviewed_at DATETIME(3) NOT NULL COMMENT '复查时间（Asia/Shanghai）',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_insp_rectification_review_no (rectification_id, review_no),
  KEY idx_insp_rectification_review (reviewer_user_id, reviewed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='异常整改复查记录（只追加）';

CREATE TABLE IF NOT EXISTS insp_rectification_file (
  id BIGINT NOT NULL COMMENT '雪花主键',
  rectification_id BIGINT NOT NULL COMMENT '整改ID，insp_rectification.id',
  review_id BIGINT DEFAULT NULL COMMENT '复查记录ID，insp_rectification_review.id',
  file_id BIGINT NOT NULL COMMENT '统一上传文件ID，sys_upload_file.file_id',
  file_role VARCHAR(20) NOT NULL DEFAULT 'RECTIFICATION' COMMENT '文件角色：RESULT/RECTIFICATION/REVIEW',
  file_name_snapshot VARCHAR(255) DEFAULT NULL COMMENT '文件名快照',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  KEY idx_insp_rectification_file (rectification_id, file_role, sort_no),
  KEY idx_insp_rectification_file_review (review_id),
  KEY idx_insp_rectification_file_ref (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='异常整改附件关联（引用sys_upload_file.file_id）';

-- =====================================================================
-- E. EAM 设备保养：标准、计划、工单、项目、物料、工时、记录、履历、附件（11 张）
--    保养项目/模板复用统一 insp_item / insp_template / insp_item_rule 体系。
-- =====================================================================

CREATE TABLE IF NOT EXISTS eam_maintenance_standard (
  id BIGINT NOT NULL COMMENT '雪花主键',
  standard_code VARCHAR(64) NOT NULL COMMENT '保养标准编码（统一编号引擎 EAM_MAINTENANCE_STANDARD_CODE 生成）',
  standard_name VARCHAR(128) NOT NULL COMMENT '保养标准名称',
  template_id BIGINT DEFAULT NULL COMMENT '共享检查模板ID，insp_template.id（item_usage=MAINTENANCE）',
  equipment_category_id BIGINT DEFAULT NULL COMMENT '设备分类ID（按现有EAM设备分类主数据核对）',
  equipment_model VARCHAR(128) DEFAULT NULL COMMENT '设备型号',
  maintenance_type VARCHAR(24) NOT NULL COMMENT '保养类型：ROUTINE/PREVENTIVE/OVERHAUL',
  standard_version INT NOT NULL DEFAULT 1 COMMENT '标准版本号',
  estimated_minutes INT DEFAULT NULL COMMENT '预计工时（分钟）',
  safety_requirement TEXT COMMENT '安全要求',
  tool_requirement JSON DEFAULT NULL COMMENT '工具要求',
  material_requirement JSON DEFAULT NULL COMMENT '物料要求',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/ACTIVE/INACTIVE',
  effective_from DATE DEFAULT NULL COMMENT '生效日期',
  effective_to DATE DEFAULT NULL COMMENT '失效日期',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_standard (standard_code, standard_version, active_flag),
  KEY idx_eam_maintenance_standard_category (equipment_category_id, maintenance_type, status),
  KEY idx_eam_maintenance_standard_template (template_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备保养标准（可关联共享模板）';

CREATE TABLE IF NOT EXISTS eam_maintenance_standard_item (
  id BIGINT NOT NULL COMMENT '雪花主键',
  standard_id BIGINT NOT NULL COMMENT '保养标准ID，eam_maintenance_standard.id',
  item_id BIGINT NOT NULL COMMENT '共享项目ID，insp_item.id（item_usage=MAINTENANCE）',
  item_version_no INT NOT NULL DEFAULT 1 COMMENT '项目版本号',
  operation_type VARCHAR(24) NOT NULL COMMENT '作业类型：CHECK/CLEAN/LUBRICATE/REPLACE/ADJUST/TEST/OTHER',
  operation_description TEXT COMMENT '作业说明',
  acceptance_criteria VARCHAR(1000) DEFAULT NULL COMMENT '验收标准',
  estimated_minutes INT DEFAULT NULL COMMENT '预计工时（分钟）',
  is_required TINYINT NOT NULL DEFAULT 1 COMMENT '是否必做：0否1是',
  require_photo TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求照片：0否1是',
  safety_notice VARCHAR(1000) DEFAULT NULL COMMENT '安全提示',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  item_override JSON DEFAULT NULL COMMENT '保养标准级项目配置覆盖',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_standard_item (standard_id, item_id, active_flag),
  KEY idx_eam_maintenance_standard_item_sort (standard_id, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备保养标准作业项目（引用共享insp_item）';

CREATE TABLE IF NOT EXISTS eam_maintenance_plan (
  id BIGINT NOT NULL COMMENT '雪花主键',
  plan_code VARCHAR(64) NOT NULL COMMENT '保养计划编号（统一编号引擎 EAM_MAINTENANCE_PLAN_CODE 生成）',
  plan_name VARCHAR(128) NOT NULL COMMENT '保养计划名称',
  standard_id BIGINT NOT NULL COMMENT '保养标准ID，eam_maintenance_standard.id',
  maintenance_type VARCHAR(24) NOT NULL COMMENT '保养类型：ROUTINE/PREVENTIVE/OVERHAUL',
  trigger_mode VARCHAR(24) NOT NULL COMMENT '触发方式：CALENDAR/RUN_HOURS/PRODUCTION_QTY/COMBINED/MANUAL',
  calendar_interval_value INT DEFAULT NULL COMMENT '日历间隔值',
  calendar_interval_unit VARCHAR(12) DEFAULT NULL COMMENT '日历间隔单位：DAY/WEEK/MONTH',
  run_hours_interval DECIMAL(16,2) DEFAULT NULL COMMENT '运行小时间隔',
  production_qty_interval DECIMAL(20,4) DEFAULT NULL COMMENT '产量间隔',
  combined_policy VARCHAR(12) DEFAULT NULL COMMENT '组合策略：ANY/ALL',
  lead_time_hours INT NOT NULL DEFAULT 0 COMMENT '提前生成小时数',
  start_date DATE NOT NULL COMMENT '开始日期',
  end_date DATE DEFAULT NULL COMMENT '结束日期',
  default_assignee_id BIGINT DEFAULT NULL COMMENT '默认执行人ID',
  require_shutdown TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求停机：0否1是',
  generation_enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否自动生成任务：0否1是',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/ACTIVE/SUSPENDED/CLOSED',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_plan_code (plan_code, active_flag),
  KEY idx_eam_maintenance_plan_generation (status, generation_enabled, start_date, end_date),
  KEY idx_eam_maintenance_plan_standard (standard_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备保养计划';

CREATE TABLE IF NOT EXISTS eam_maintenance_plan_equipment (
  id BIGINT NOT NULL COMMENT '雪花主键',
  plan_id BIGINT NOT NULL COMMENT '保养计划ID，eam_maintenance_plan.id',
  equipment_id BIGINT NOT NULL COMMENT '设备ID，md_equipment.id',
  equipment_code_snapshot VARCHAR(64) NOT NULL COMMENT '设备编码快照',
  equipment_name_snapshot VARCHAR(128) NOT NULL COMMENT '设备名称快照',
  location_id BIGINT DEFAULT NULL COMMENT '设备位置ID，gad_site.id',
  last_maintenance_at DATETIME(3) DEFAULT NULL COMMENT '上次保养时间',
  last_maintenance_run_hours DECIMAL(16,2) DEFAULT NULL COMMENT '上次保养累计运行小时',
  last_maintenance_production_qty DECIMAL(20,4) DEFAULT NULL COMMENT '上次保养累计产量',
  next_due_at DATETIME(3) DEFAULT NULL COMMENT '下次到期时间',
  next_due_run_hours DECIMAL(16,2) DEFAULT NULL COMMENT '下次到期运行小时',
  next_due_production_qty DECIMAL(20,4) DEFAULT NULL COMMENT '下次到期产量',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否1是',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_plan_equipment (plan_id, equipment_id, active_flag),
  KEY idx_eam_maintenance_equipment_due (equipment_id, enabled, next_due_at),
  KEY idx_eam_maintenance_plan_equipment (plan_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='保养计划适用设备范围';

CREATE TABLE IF NOT EXISTS eam_maintenance_task (
  id BIGINT NOT NULL COMMENT '雪花主键',
  task_code VARCHAR(64) NOT NULL COMMENT '保养工单号（统一编号引擎 EAM_MAINTENANCE_TASK_CODE 生成）',
  plan_id BIGINT DEFAULT NULL COMMENT '保养计划ID，eam_maintenance_plan.id',
  plan_equipment_id BIGINT DEFAULT NULL COMMENT '计划设备ID，eam_maintenance_plan_equipment.id',
  standard_id BIGINT NOT NULL COMMENT '保养标准ID，eam_maintenance_standard.id',
  standard_version INT NOT NULL COMMENT '保养标准版本号快照',
  template_id BIGINT DEFAULT NULL COMMENT '共享检查模板ID，insp_template.id',
  template_version_no INT DEFAULT NULL COMMENT '模板版本号快照',
  equipment_id BIGINT NOT NULL COMMENT '设备ID，md_equipment.id',
  equipment_code_snapshot VARCHAR(64) NOT NULL COMMENT '设备编码快照',
  equipment_name_snapshot VARCHAR(128) NOT NULL COMMENT '设备名称快照',
  equipment_location_id BIGINT DEFAULT NULL COMMENT '设备位置ID，gad_site.id',
  equipment_snapshot JSON NOT NULL COMMENT '设备快照JSON（生成时固化）',
  maintenance_type VARCHAR(24) NOT NULL COMMENT '保养类型：ROUTINE/PREVENTIVE/OVERHAUL',
  trigger_source VARCHAR(24) NOT NULL COMMENT '触发来源：CALENDAR/RUN_HOURS/PRODUCTION_QTY/MANUAL',
  trigger_value_snapshot JSON DEFAULT NULL COMMENT '触发值快照（运行小时/产量/日期等）',
  assigned_user_id BIGINT DEFAULT NULL COMMENT '执行人ID',
  assigned_user_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '执行人姓名快照',
  planned_start_at DATETIME(3) DEFAULT NULL COMMENT '计划开始时间',
  planned_finish_at DATETIME(3) DEFAULT NULL COMMENT '计划完成时间',
  is_overdue TINYINT NOT NULL DEFAULT 0 COMMENT '是否逾期：0否1是',
  overdue_at DATETIME(3) DEFAULT NULL COMMENT '首次逾期时间',
  overdue_minutes BIGINT NOT NULL DEFAULT 0 COMMENT '逾期分钟数',
  actual_start_at DATETIME(3) DEFAULT NULL COMMENT '实际开始时间',
  actual_finish_at DATETIME(3) DEFAULT NULL COMMENT '实际完成时间',
  task_status VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/IN_PROGRESS/PENDING_ACCEPTANCE/COMPLETED/CANCELLED；逾期看is_overdue',
  require_shutdown TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求停机：0否1是',
  shutdown_started_at DATETIME(3) DEFAULT NULL COMMENT '停机开始时间',
  shutdown_finished_at DATETIME(3) DEFAULT NULL COMMENT '停机结束时间',
  actual_run_hours DECIMAL(16,2) DEFAULT NULL COMMENT '实际运行小时',
  actual_production_qty DECIMAL(20,4) DEFAULT NULL COMMENT '实际产量',
  acceptance_inspection_task_id BIGINT DEFAULT NULL COMMENT '仅关联验收检查任务，insp_task.id（不承载保养作业内容）',
  generation_key VARCHAR(160) NOT NULL COMMENT '幂等键：计划任务GEN:planEquipmentId:dueAt:slot；手动任务MANUAL:UUID',
  task_snapshot JSON DEFAULT NULL COMMENT '计划/标准生成时配置快照',
  work_summary TEXT COMMENT '作业总结',
  acceptance_user_id BIGINT DEFAULT NULL COMMENT '验收人ID',
  acceptance_user_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '验收人姓名快照',
  accepted_at DATETIME(3) DEFAULT NULL COMMENT '验收时间',
  cancel_reason VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = '0', 1, NULL)) STORED COMMENT '有效行唯一守卫（删除后为NULL）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_task_code (task_code, active_flag),
  UNIQUE KEY uk_eam_maintenance_task_generation (generation_key, active_flag),
  UNIQUE KEY uk_eam_maintenance_task_slot (plan_equipment_id, planned_start_at, active_flag),
  KEY idx_eam_maintenance_task_equipment (equipment_id, task_status, planned_start_at),
  KEY idx_eam_maintenance_task_plan (plan_id, task_status),
  KEY idx_eam_maintenance_task_assignee (assigned_user_id, task_status),
  KEY idx_eam_maintenance_task_acceptance_inspection (acceptance_inspection_task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备保养工单（独立业务单据，复用共享项目模板）';

CREATE TABLE IF NOT EXISTS eam_maintenance_task_item (
  id BIGINT NOT NULL COMMENT '雪花主键',
  maintenance_task_id BIGINT NOT NULL COMMENT '保养工单ID，eam_maintenance_task.id',
  standard_item_id BIGINT DEFAULT NULL COMMENT '保养标准项目ID，eam_maintenance_standard_item.id',
  item_id BIGINT NOT NULL COMMENT '共享项目ID，insp_item.id',
  item_code_snapshot VARCHAR(64) NOT NULL COMMENT '项目编码快照',
  item_name_snapshot VARCHAR(128) NOT NULL COMMENT '项目名称快照',
  item_version_no INT NOT NULL DEFAULT 1 COMMENT '项目版本号快照',
  data_type_snapshot VARCHAR(24) NOT NULL COMMENT '数据类型快照：BOOLEAN/NUMBER/SINGLE_SELECT/MULTI_SELECT/TEXT/DATE/DATETIME/FILE',
  data_source_snapshot VARCHAR(16) NOT NULL COMMENT '数据来源快照：MANUAL/API/SYSTEM',
  collection_strategy_snapshot VARCHAR(24) NOT NULL COMMENT '采集策略快照：READ_ONLY/EDITABLE',
  field_config_snapshot JSON DEFAULT NULL COMMENT '字段/控件配置快照',
  rule_snapshot JSON DEFAULT NULL COMMENT '规则快照',
  operation_type VARCHAR(24) NOT NULL COMMENT '作业类型：CHECK/CLEAN/LUBRICATE/REPLACE/ADJUST/TEST/OTHER',
  operation_description_snapshot TEXT COMMENT '作业说明快照',
  acceptance_criteria_snapshot VARCHAR(1000) DEFAULT NULL COMMENT '验收标准快照',
  is_required TINYINT NOT NULL DEFAULT 1 COMMENT '是否必做：0否1是',
  require_photo TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求照片：0否1是',
  item_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '项目状态：PENDING/COMPLETED/FAILED/NOT_APPLICABLE',
  result_status VARCHAR(20) DEFAULT NULL COMMENT '结果状态：PASS/FAIL/NOT_APPLICABLE',
  execution_result JSON DEFAULT NULL COMMENT '执行结果值（按共享field_config结构存储）',
  actual_minutes INT DEFAULT NULL COMMENT '实际工时（分钟）',
  executor_id BIGINT DEFAULT NULL COMMENT '执行人ID',
  executor_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '执行人姓名快照',
  executed_at DATETIME(3) DEFAULT NULL COMMENT '执行时间',
  remark VARCHAR(1000) DEFAULT NULL COMMENT '备注',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_task_item (maintenance_task_id, item_id),
  KEY idx_eam_maintenance_task_item_sort (maintenance_task_id, sort_no),
  KEY idx_eam_maintenance_task_item_status (maintenance_task_id, item_status),
  KEY idx_eam_maintenance_task_item_ref (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='保养工单作业项目快照（引用并快照共享项目/规则）';

CREATE TABLE IF NOT EXISTS eam_maintenance_material (
  id BIGINT NOT NULL COMMENT '雪花主键',
  maintenance_task_id BIGINT NOT NULL COMMENT '保养工单ID，eam_maintenance_task.id',
  maintenance_task_item_id BIGINT DEFAULT NULL COMMENT '保养工单项目ID，eam_maintenance_task_item.id',
  material_id BIGINT NOT NULL COMMENT '物料ID，material.id',
  material_code_snapshot VARCHAR(64) NOT NULL COMMENT '物料编码快照',
  material_name_snapshot VARCHAR(128) NOT NULL COMMENT '物料名称快照',
  specification_snapshot VARCHAR(255) DEFAULT NULL COMMENT '规格型号快照',
  warehouse_id BIGINT DEFAULT NULL COMMENT '仓库ID，gad_site.id',
  quantity DECIMAL(20,6) NOT NULL COMMENT '耗用数量',
  unit VARCHAR(32) NOT NULL COMMENT '单位',
  unit_cost DECIMAL(20,6) DEFAULT NULL COMMENT '单位成本',
  amount DECIMAL(20,6) DEFAULT NULL COMMENT '金额',
  inventory_transaction_id BIGINT DEFAULT NULL COMMENT '库存流水ID，inv_transaction.id（由库存业务服务生成）',
  issue_status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '领料状态：PENDING/ISSUED/RETURNED',
  issued_at DATETIME(3) DEFAULT NULL COMMENT '发料时间',
  issued_by BIGINT DEFAULT NULL COMMENT '发料人ID',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (id),
  KEY idx_eam_maintenance_material_task (maintenance_task_id),
  KEY idx_eam_maintenance_material_material (material_id),
  KEY idx_eam_maintenance_material_inventory (inventory_transaction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='保养工单物料耗用（领料走库存业务服务）';

CREATE TABLE IF NOT EXISTS eam_maintenance_labor (
  id BIGINT NOT NULL COMMENT '雪花主键',
  maintenance_task_id BIGINT NOT NULL COMMENT '保养工单ID，eam_maintenance_task.id',
  employee_id BIGINT NOT NULL COMMENT '员工ID（按现有HRM人员主数据口径确认）',
  employee_name_snapshot VARCHAR(128) NOT NULL COMMENT '员工姓名快照',
  labor_role VARCHAR(24) NOT NULL DEFAULT 'EXECUTOR' COMMENT '角色：EXECUTOR/ASSISTANT/SUPERVISOR',
  work_start_at DATETIME(3) DEFAULT NULL COMMENT '开始时间',
  work_end_at DATETIME(3) DEFAULT NULL COMMENT '结束时间',
  labor_minutes INT NOT NULL DEFAULT 0 COMMENT '工时（分钟）',
  hourly_rate DECIMAL(20,6) DEFAULT NULL COMMENT '时薪',
  labor_cost DECIMAL(20,6) DEFAULT NULL COMMENT '人工成本',
  remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (id),
  KEY idx_eam_maintenance_labor_task (maintenance_task_id),
  KEY idx_eam_maintenance_labor_employee (employee_id, work_start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='保养工单人员工时';

CREATE TABLE IF NOT EXISTS eam_maintenance_record (
  id BIGINT NOT NULL COMMENT '雪花主键',
  maintenance_task_id BIGINT NOT NULL COMMENT '保养工单ID，eam_maintenance_task.id',
  equipment_id BIGINT NOT NULL COMMENT '设备ID，md_equipment.id',
  maintenance_type VARCHAR(24) NOT NULL COMMENT '保养类型：ROUTINE/PREVENTIVE/OVERHAUL',
  completed_at DATETIME(3) NOT NULL COMMENT '完成时间',
  result_status VARCHAR(16) NOT NULL COMMENT '结果：PASS/FAIL/CONDITIONAL',
  actual_run_hours DECIMAL(16,2) DEFAULT NULL COMMENT '实际运行小时',
  actual_production_qty DECIMAL(20,4) DEFAULT NULL COMMENT '实际产量',
  downtime_minutes INT NOT NULL DEFAULT 0 COMMENT '停机分钟数',
  findings TEXT COMMENT '保养发现',
  follow_up_required TINYINT NOT NULL DEFAULT 0 COMMENT '是否需要后续整改：0否1是',
  follow_up_rectification_id BIGINT DEFAULT NULL COMMENT '后续整改ID，insp_rectification.id',
  total_material_cost DECIMAL(20,6) DEFAULT NULL COMMENT '物料成本合计',
  total_labor_cost DECIMAL(20,6) DEFAULT NULL COMMENT '人工成本合计',
  total_cost DECIMAL(20,6) DEFAULT NULL COMMENT '总成本',
  executor_summary JSON DEFAULT NULL COMMENT '执行人汇总',
  accepted_by BIGINT DEFAULT NULL COMMENT '验收人ID',
  accepted_at DATETIME(3) DEFAULT NULL COMMENT '验收时间',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_record_task (maintenance_task_id),
  KEY idx_eam_maintenance_record_equipment (equipment_id, completed_at),
  KEY idx_eam_maintenance_record_status (result_status, completed_at),
  KEY idx_eam_maintenance_record_rectification (follow_up_rectification_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备保养执行记录';

CREATE TABLE IF NOT EXISTS eam_maintenance_history (
  id BIGINT NOT NULL COMMENT '雪花主键',
  equipment_id BIGINT NOT NULL COMMENT '设备ID，md_equipment.id',
  maintenance_task_id BIGINT NOT NULL COMMENT '保养工单ID，eam_maintenance_task.id',
  maintenance_record_id BIGINT NOT NULL COMMENT '保养记录ID，eam_maintenance_record.id',
  event_type VARCHAR(24) NOT NULL DEFAULT 'MAINTENANCE' COMMENT '履历类型：MAINTENANCE/OVERHAUL',
  event_at DATETIME(3) NOT NULL COMMENT '事件时间',
  event_summary VARCHAR(1000) DEFAULT NULL COMMENT '事件摘要',
  standard_code_snapshot VARCHAR(64) DEFAULT NULL COMMENT '保养标准编码快照',
  standard_name_snapshot VARCHAR(128) DEFAULT NULL COMMENT '保养标准名称快照',
  result_status VARCHAR(16) DEFAULT NULL COMMENT '结果：PASS/FAIL/CONDITIONAL',
  cost_amount DECIMAL(20,6) DEFAULT NULL COMMENT '成本金额',
  source_snapshot JSON DEFAULT NULL COMMENT '来源快照',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eam_maintenance_history_task (maintenance_task_id),
  KEY idx_eam_maintenance_history_equipment (equipment_id, event_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备保养履历（只追加）';

CREATE TABLE IF NOT EXISTS eam_maintenance_file (
  id BIGINT NOT NULL COMMENT '雪花主键',
  maintenance_task_id BIGINT NOT NULL COMMENT '保养工单ID，eam_maintenance_task.id',
  maintenance_task_item_id BIGINT DEFAULT NULL COMMENT '保养工单项目ID，eam_maintenance_task_item.id',
  file_id BIGINT NOT NULL COMMENT '统一上传文件ID，sys_upload_file.file_id',
  file_role VARCHAR(20) NOT NULL DEFAULT 'OTHER' COMMENT '文件角色：BEFORE/AFTER/OTHER',
  file_name_snapshot VARCHAR(255) DEFAULT NULL COMMENT '文件名快照',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME(3) DEFAULT NULL COMMENT '创建时间（应用按Asia/Shanghai写入）',
  update_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  update_time DATETIME(3) DEFAULT NULL COMMENT '更新时间（应用按Asia/Shanghai写入）',
  PRIMARY KEY (id),
  KEY idx_eam_maintenance_file_task (maintenance_task_id, file_role, sort_no),
  KEY idx_eam_maintenance_file_item (maintenance_task_item_id),
  KEY idx_eam_maintenance_file_ref (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备保养工单附件（引用sys_upload_file.file_id）';

-- =====================================================================
-- 附：实施前应用层校验清单
-- 1. 所有查询不得再使用 company_id；对象权限按数据范围/地点/设备/负责人/执行人/整改责任人裁剪。
-- 2. object_type/object_id 必须后端校验：LOCATION→gad_site（未删除且有效→启用状态）；
--    EQUIPMENT→md_equipment（is_deleted=0）；object_location_id 指向 gad_site.id。
-- 3. 任务生成幂等：generation_key 必填；唯一键与 Redis 锁共同防重；已存在则跳过并记生成日志。
-- 4. 模板/项目/规则修改不影响历史任务：任务项目保存快照，任务对象保存 object_snapshot/equipment_snapshot。
-- 5. 结果更正：先写 insp_result_history，再更新 insp_result，并校验 result_version/submit_version。
-- 6. 异常结果处理：一异常一整改；source_type+source_task_item_id 唯一；复查人不得为责任人本人。
-- 7. 文件统一从 sys_upload_file 取 file_id；下载鉴权按文件归属与业务单据双重校验。
-- 8. API凭据只保存 credential_ref；request/response 日志脱敏；禁止记录密钥、令牌、敏感个人信息。
-- 9. 保养领料必须调用现有库存业务服务生成 inv_transaction，禁止直接改库存余额/流水表。
-- 10. 修改/新增主数据表后同步更新 deploy/audit/phase2/out/field_mapping.tsv（若该映射仍为门禁依据）。
-- 11. 执行前：隔离库演练 → 备份 → 审批 → 执行 → register-migration.sh 登记；执行后运行字段规范检查。
-- 12. 本 DDL 不含菜单/角色/字典/编号规则种子；编号规则按头部约定通过现有编号引擎补登记。
-- =====================================================================
