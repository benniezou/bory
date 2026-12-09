-- ============================================================================
-- 制造业 ERP 项目管理 V1.0 —— 建库脚本（benerp 口径）
-- 基线：项目管理V1.0_数据库优化DDL.sql（borys 口径），按 benerp 房内规范转换：
--   gmt_create -> create_time ; gmt_modified -> update_time
--   is_active  -> active_flag（生成列表达式对齐 asset_* 的 if((is_deleted = 0),1,NULL)）
--   is_deleted char -> tinyint NOT NULL DEFAULT 0（0存在 2删除，语义不变）
--   每张可更新表补 update_by_name varchar(64)（MetaObjectHandler 严格填充）
--   显式 ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
--   乐观锁注释更正：本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效
-- 业务列名/类型/注释/唯一键/索引与基线一致，未增删业务字段。
-- 主键：雪花 BIGINT；API/JSON 输出序列化为字符串；不使用 Lombok。
-- 执行：一次性建库脚本（32 表 + 4 ALTER + 68 索引），执行前核对 pm_* 不存在。
-- ============================================================================

create table if not exists pm_file_access_log
(
    id               bigint        not null comment '主键'
        primary key,
    project_id       bigint        not null comment '项目ID',
    file_id          bigint        not null comment '文件ID',
    file_version_id  bigint        null comment '访问的文件版本',
    action_code      varchar(30)   not null comment '动作类型',
    operator_user_id bigint        not null comment '操作人',
    operated_at      datetime(3)   not null comment '操作时间',
    result_code      varchar(30)   not null comment '结果码',
    ip_address       varchar(45)   null comment '来源IP',
    trace_id         varchar(64)   null comment '链路追踪ID',
    create_by        varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    create_time       datetime      null comment '创建时间(文档字段 created_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by        varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time     datetime      null comment '更新时间(文档字段 updated_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    remark           varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    is_deleted       tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    version          int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)'
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目文件访问审计表';

create index idx_pm_file_access_log_action_code
    on pm_file_access_log (action_code);

create index idx_pm_file_access_log_file_id
    on pm_file_access_log (file_id);

create index idx_pm_file_access_log_file_version_id
    on pm_file_access_log (file_version_id);

create index idx_pm_file_access_log_opr_user
    on pm_file_access_log (operator_user_id);

create index idx_pm_file_access_log_proj
    on pm_file_access_log (project_id);

create index idx_pm_file_access_log_proj_file_id_operated_at
    on pm_file_access_log (project_id, file_id, operated_at);

create table if not exists pm_file_folder
(
    id               bigint        not null comment '主键'
        primary key,
    project_id       bigint        not null comment '项目ID',
    parent_folder_id bigint        null comment '父文件夹ID',
    folder_name      varchar(150)  not null comment '文件夹名称',
    folder_path      varchar(1000) null comment '目录路径',
    folder_type      varchar(30)   not null comment '目录类型',
    sort_order       int           not null comment '排序',
    create_by        varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time       datetime      null comment '创建时间(文档字段 created_at)',
    update_time     datetime      null comment '更新时间(文档字段 updated_at)',
    is_deleted       tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    update_by        varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by_name varchar(64) null comment '更新者姓名',
    remark           varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    version          int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)'
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目文件夹表';

create index idx_pm_file_folder_parent_folder_id
    on pm_file_folder (parent_folder_id);

create index idx_pm_file_folder_proj
    on pm_file_folder (project_id);

create table if not exists pm_file_object
(
    id                 bigint        not null comment '文件主键'
        primary key,
    project_id         bigint        not null comment '所属项目ID',
    folder_id          bigint        null comment '所属目录ID',
    file_name          varchar(255)  not null comment '展示文件名',
    file_ext           varchar(20)   null comment '扩展名',
    mime_type          varchar(120)  not null comment 'MIME类型',
    file_size          bigint        not null comment '文件大小字节',
    current_version_id bigint        null comment '当前版本ID',
    storage_provider   varchar(30)   not null comment '对象存储提供方',
    storage_key        varchar(500)  not null comment '对象存储Key',
    sha256             char(64)      not null comment 'SHA-256摘要',
    scan_status        varchar(20)   not null comment '安全扫描状态',
    file_status        varchar(20)   not null comment '文件状态',
    uploaded_by        bigint        not null comment '上传人',
    uploaded_at        datetime(3)   not null comment '上传时间',
    create_by          varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    create_time         datetime      null comment '创建时间(文档字段 created_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by          varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time       datetime      null comment '更新时间(文档字段 updated_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    remark             varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    is_deleted         tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    version            int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    active_flag          tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_file_object_storage_key_active
        unique (storage_key, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目文件对象表';

create index idx_pm_file_object_folder_id
    on pm_file_object (folder_id);

create index idx_pm_file_object_proj
    on pm_file_object (project_id);

create index idx_pm_file_object_proj_folder_id_file_status
    on pm_file_object (project_id, folder_id, file_status);

create index idx_pm_file_object_sha256
    on pm_file_object (sha256);

create table if not exists pm_file_permission
(
    id              bigint        not null comment '主键'
        primary key,
    project_id      bigint        not null comment '项目ID',
    target_type     varchar(20)   not null comment '授权对象类型',
    target_id       bigint        not null comment '授权对象ID',
    resource_type   varchar(20)   not null comment '资源类型',
    resource_id     bigint        not null comment '资源ID',
    permission_code varchar(30)   not null comment '权限码',
    granted_by      bigint        not null comment '授权人',
    granted_at      datetime(3)   not null comment '授权时间',
    expires_at      datetime(3)   null comment '授权有效期',
    create_by       varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time      datetime      null comment '创建时间(文档字段 created_at)',
    update_by       varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time    datetime      null comment '更新时间(文档字段 updated_at)',
    version         int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted      tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark          varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)'
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目文件权限表';

create index idx_pm_file_permission_proj
    on pm_file_permission (project_id);

create table if not exists pm_file_relation
(
    id            bigint        not null comment '主键'
        primary key,
    project_id    bigint        not null comment '项目ID',
    file_id       bigint        not null comment '文件ID',
    object_type   varchar(30)   not null comment '业务对象类型',
    object_id     bigint        not null comment '业务对象ID',
    relation_type varchar(30)   not null comment '文件关系类型',
    is_primary    tinyint       not null comment '是否主文件',
    linked_by     bigint        not null comment '关联人',
    linked_at     datetime(3)   not null comment '关联时间',
    remark        varchar(500)  null comment '备注',
    create_by     varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time    datetime      null comment '创建时间(文档字段 created_at)',
    update_by     varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time  datetime      null comment '更新时间(文档字段 updated_at)',
    version       int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted    tinyint          not null default 0 comment '删除标志(0存在 2删除)'
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目文件业务关联表';

create index idx_pm_file_relation_file_id
    on pm_file_relation (file_id);

create index idx_pm_file_relation_object_id
    on pm_file_relation (object_id);

create index idx_pm_file_relation_object_type
    on pm_file_relation (object_type);

create index idx_pm_file_relation_proj
    on pm_file_relation (project_id);

create table if not exists pm_file_version
(
    id             bigint        not null comment '主键'
        primary key,
    file_id        bigint        not null comment '文件ID',
    version_no     int           not null comment '版本序号',
    storage_key    varchar(500)  not null comment '版本存储Key',
    file_size      bigint        not null comment '版本大小',
    sha256         char(64)      not null comment '版本摘要',
    mime_type      varchar(120)  not null comment 'MIME类型',
    version_remark varchar(500)  null comment '版本说明',
    uploaded_by    bigint        not null comment '上传人',
    uploaded_at    datetime(3)   not null comment '上传时间',
    scan_status    varchar(20)   not null comment '安全扫描状态',
    create_by      varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    create_time     datetime      null comment '创建时间(文档字段 created_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by      varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time   datetime      null comment '更新时间(文档字段 updated_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    remark         varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    is_deleted     tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    version        int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    active_flag      tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_file_version_file_id_version_no_active
        unique (file_id, version_no, active_flag),
    constraint uk_pm_file_version_storage_key_active
        unique (storage_key, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目文件版本表';

create table if not exists pm_project
(
    id                  bigint        not null comment '项目主键（雪花ID）'
        primary key,
    company_id          bigint        not null comment '所属公司ID',
    project_no          varchar(40)   not null comment '项目编号',
    project_name        varchar(200)  not null comment '项目名称',
    project_type_code   varchar(40)   not null comment '项目分类编码（不拆三种项目流程）',
    project_source      varchar(30)   not null comment '项目来源',
    customer_id         bigint        not null comment '客户ID，项目必须关联客户',
    customer_code       varchar(50)   not null comment '客户编码快照',
    customer_name       varchar(200)  not null comment '客户名称快照',
    customer_contact_id bigint        null comment '客户联系人ID',
    product_id          bigint        null comment '项目产品/成品物料ID',
    product_code        varchar(80)   null comment '产品编码快照',
    product_name        varchar(200)  null comment '产品名称快照',
    owner_user_id       bigint        not null comment '项目负责人用户ID，允许跨部门',
    owner_dept_id       bigint        null comment '负责人所属部门快照，不作为限制',
    priority            varchar(20)   not null comment '优先级',
    status              varchar(30)   not null comment '项目状态',
    base_currency       varchar(10)   not null comment '项目核算本位币',
    plan_start_date     date          null comment '计划开始日期',
    plan_end_date       date          null comment '计划结束日期',
    actual_start_date   date          null comment '实际开始日期',
    actual_end_date     date          null comment '实际结束日期',
    progress_percent    decimal(5, 2) not null comment '项目进度0-100',
    description         text          null comment '项目描述',
    remark              varchar(500)  null comment '备注',
    create_by           varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time          datetime      null comment '创建时间(文档字段 created_at)',
    update_by           varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time        datetime      null comment '更新时间(文档字段 updated_at)',
    version             int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted          tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    active_flag           tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_co_project_no_active
        unique (company_id, project_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目主表';

create index idx_pm_project_co_status_owner_user_id
    on pm_project (company_id, status, owner_user_id);

create index idx_pm_project_customer_id
    on pm_project (customer_id);

create index idx_pm_project_customer_id_status
    on pm_project (customer_id, status);

create index idx_pm_project_owner_user_id
    on pm_project (owner_user_id);

create index idx_pm_project_project_name
    on pm_project (project_name);

create index idx_pm_project_status
    on pm_project (status);

create table if not exists pm_project_bom_history
(
    id                  bigint        not null comment '主键'
        primary key,
    project_id          bigint        not null comment '项目ID',
    bom_id              bigint        not null comment '唯一BOM主档ID',
    from_bom_version_id bigint        null comment '变更前版本',
    to_bom_version_id   bigint        not null comment '变更后版本',
    change_no           varchar(40)   null comment '关联项目变更单号',
    change_reason       varchar(1000) not null comment '版本变更原因',
    changed_by          bigint        not null comment '变更人',
    changed_at          datetime(3)   not null comment '变更时间',
    trace_id            varchar(64)   null comment '链路追踪ID',
    create_by           varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time          datetime      null comment '创建时间(文档字段 created_at)',
    update_by           varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time        datetime      null comment '更新时间(文档字段 updated_at)',
    version             int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted          tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark              varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)'
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目BOM版本履历表';

create index idx_pm_project_bom_history_bom_id
    on pm_project_bom_history (bom_id);

create index idx_pm_project_bom_history_proj
    on pm_project_bom_history (project_id);

create table if not exists pm_project_bom_link
(
    id              bigint        not null comment '主键'
        primary key,
    project_id      bigint        not null comment '项目ID',
    bom_id          bigint        not null comment '唯一BOM主档ID',
    bom_version_id  bigint        not null comment '当前使用BOM版本ID',
    relation_status varchar(20)   not null comment '关联状态',
    linked_at       datetime(3)   not null comment '关联时间',
    linked_by       bigint        not null comment '关联人',
    remark          varchar(500)  null comment '备注',
    create_by       varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time      datetime      null comment '创建时间(文档字段 created_at)',
    update_by       varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time    datetime      null comment '更新时间(文档字段 updated_at)',
    version         int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted      tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    active_flag       tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_bom_link_proj_active
        unique (project_id, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目唯一BOM关联表';

create index idx_pm_project_bom_link_bom_version_id
    on pm_project_bom_link (bom_version_id);

create table if not exists pm_project_budget
(
    id                  bigint         not null comment '主键'
        primary key,
    project_id          bigint         not null comment '项目ID',
    budget_no           varchar(40)    not null comment '预算编号',
    budget_version      int            not null comment '当前预算版本',
    currency            varchar(10)    not null comment '预算币种',
    total_budget_amount decimal(18, 4) not null comment '预算总额',
    approved_amount     decimal(18, 4) not null comment '已批准金额',
    status              varchar(30)    not null comment '预算状态',
    submitted_by        bigint         null comment '提交人',
    submitted_at        datetime(3)    null comment '提交时间',
    approved_by         bigint         null comment '批准人',
    approved_at         datetime(3)    null comment '批准时间',
    remark              varchar(500)   null comment '备注',
    create_by           varchar(64)    null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time          datetime       null comment '创建时间(文档字段 created_at)',
    update_by           varchar(64)    null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time        datetime       null comment '更新时间(文档字段 updated_at)',
    version             int default 0  not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted          tinyint           not null default 0 comment '删除标志(0存在 2删除)',
    active_flag           tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_budget_budget_no_active
        unique (budget_no, active_flag),
    constraint uk_pm_project_budget_proj_active
        unique (project_id, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目预算主表';

create index idx_pm_project_budget_status
    on pm_project_budget (status);

create table if not exists pm_project_budget_change
(
    id              bigint         not null comment '主键'
        primary key,
    project_id      bigint         not null comment '项目ID',
    budget_id       bigint         not null comment '预算ID',
    change_no       varchar(40)    not null comment '预算调整编号',
    from_version    int            not null comment '调整前版本',
    to_version      int            not null comment '调整后版本',
    before_amount   decimal(18, 4) not null comment '调整前金额',
    after_amount    decimal(18, 4) not null comment '调整后金额',
    change_reason   text           not null comment '预算调整原因',
    approval_status varchar(30)    not null comment '审批状态',
    approved_by     bigint         null comment '批准人',
    approved_at     datetime(3)    null comment '批准时间',
    create_by       varchar(64)    null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time      datetime       null comment '创建时间(文档字段 created_at)',
    update_by       varchar(64)    null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time    datetime       null comment '更新时间(文档字段 updated_at)',
    version         int default 0  not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted      tinyint           not null default 0 comment '删除标志(0存在 2删除)',
    remark          varchar(500)   null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag       tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_budget_change_proj_change_no_active
        unique (project_id, change_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目预算调整履历表';

create index idx_pm_project_budget_change_budget_id
    on pm_project_budget_change (budget_id);

create index idx_pm_project_budget_change_proj
    on pm_project_budget_change (project_id);

create table if not exists pm_project_budget_item
(
    id            bigint         not null comment '主键'
        primary key,
    budget_id     bigint         not null comment '预算主档ID',
    project_id    bigint         not null comment '项目ID',
    item_no       int            not null comment '预算行号',
    cost_category varchar(30)    not null comment '成本类别',
    item_name     varchar(150)   not null comment '预算项目名称',
    period_start  date           null comment '预算期间开始',
    period_end    date           null comment '预算期间结束',
    budget_qty    decimal(18, 4) null comment '预算数量',
    unit_price    decimal(18, 4) null comment '预算单价',
    budget_amount decimal(18, 4) not null comment '预算金额',
    remark        varchar(500)   null comment '备注',
    create_by     varchar(64)    null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time    datetime       null comment '创建时间(文档字段 created_at)',
    update_by     varchar(64)    null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time  datetime       null comment '更新时间(文档字段 updated_at)',
    version       int default 0  not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted    tinyint           not null default 0 comment '删除标志(0存在 2删除)',
    active_flag     tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_budget_item_budget_id_item_no_active
        unique (budget_id, item_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目预算明细表';

create index idx_pm_project_budget_item_budget_id
    on pm_project_budget_item (budget_id);

create index idx_pm_project_budget_item_cost_category
    on pm_project_budget_item (cost_category);

create index idx_pm_project_budget_item_proj
    on pm_project_budget_item (project_id);

create table if not exists pm_project_change
(
    id                     bigint        not null comment '主键'
        primary key,
    project_id             bigint        not null comment '项目ID',
    change_no              varchar(40)   not null comment '变更编号',
    change_type            varchar(30)   not null comment '变更类型',
    change_reason          text          not null comment '变更原因',
    before_data            json          null comment '变更前数据快照',
    after_data             json          null comment '变更后数据快照',
    impact_analysis        text          null comment '对交期、成本、品质和交付影响分析',
    applicant_user_id      bigint        not null comment '申请人',
    reviewer_user_id       bigint        null comment '审核人',
    approval_status        varchar(30)   not null comment '审批状态',
    effective_at           datetime(3)   null comment '生效时间',
    related_requirement_id bigint        null comment '关联需求记录',
    related_bom_version_id bigint        null comment '关联同一BOM版本',
    related_budget_id      bigint        null comment '关联预算',
    review_remark          varchar(1000) null comment '审核意见',
    create_by              varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time             datetime      null comment '创建时间(文档字段 created_at)',
    update_by              varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time           datetime      null comment '更新时间(文档字段 updated_at)',
    version                int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted             tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark                 varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag              tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_change_proj_change_no_active
        unique (project_id, change_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目变更表';

create index idx_pm_project_change_appr_stat
    on pm_project_change (approval_status);

create index idx_pm_project_change_proj
    on pm_project_change (project_id);

create table if not exists pm_project_cost_record
(
    id               bigint         not null comment '主键'
        primary key,
    project_id       bigint         not null comment '项目ID',
    cost_no          varchar(40)    not null comment '成本编号',
    cost_date        date           not null comment '成本发生日期',
    cost_category    varchar(30)    not null comment '成本类别',
    cost_source_type varchar(30)    not null comment '来源类型；本期MANUAL',
    source_doc_no    varchar(80)    null comment '外部费用凭证号文本',
    description      varchar(500)   not null comment '成本说明',
    quantity         decimal(18, 4) null comment '数量/工时',
    unit_code        varchar(20)    null comment '计量单位/工时单位',
    unit_price       decimal(18, 4) null comment '单价',
    amount           decimal(18, 4) not null comment '原币金额',
    currency         varchar(10)    not null comment '原币币种',
    fx_rate          decimal(18, 8) not null comment '折算项目本位币汇率',
    base_amount      decimal(18, 4) not null comment '本位币金额',
    approval_status  varchar(30)    not null comment '成本审核状态',
    submitted_by     bigint         null comment '提交人',
    approved_by      bigint         null comment '审核人',
    approved_at      datetime(3)    null comment '审核时间',
    evidence_file_id bigint         null comment '费用凭证文件ID',
    remark           varchar(500)   null comment '备注',
    create_by        varchar(64)    null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time       datetime       null comment '创建时间(文档字段 created_at)',
    update_by        varchar(64)    null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time     datetime       null comment '更新时间(文档字段 updated_at)',
    version          int default 0  not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted       tinyint           not null default 0 comment '删除标志(0存在 2删除)',
    active_flag        tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_cost_record_proj_cost_no_active
        unique (project_id, cost_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目实际成本记录表';

create index idx_pm_project_cost_record_appr_stat
    on pm_project_cost_record (approval_status);

create index idx_pm_project_cost_record_cost_category
    on pm_project_cost_record (cost_category);

create index idx_pm_project_cost_record_cost_date
    on pm_project_cost_record (cost_date);

create index idx_pm_project_cost_record_proj
    on pm_project_cost_record (project_id);

create index idx_pm_project_cost_record_proj_appr_stat_cost_date
    on pm_project_cost_record (project_id, approval_status, cost_date);

create table if not exists pm_project_deliverable
(
    id               bigint        not null comment '主键'
        primary key,
    project_id       bigint        not null comment '项目ID',
    phase_id         bigint        null comment '所属阶段',
    deliverable_code varchar(40)   not null comment '交付物编号',
    deliverable_name varchar(150)  not null comment '交付物名称',
    deliverable_type varchar(30)   not null comment '交付物类型',
    file_id          bigint        null comment '项目文件中心文件ID',
    version_no       varchar(30)   null comment '交付物业务版本',
    owner_user_id    bigint        null comment '责任人，可跨部门',
    review_status    varchar(30)   not null comment '审核状态',
    delivery_status  varchar(30)   not null comment '交付状态',
    delivered_at     datetime(3)   null comment '实际交付时间',
    remark           varchar(500)  null comment '备注',
    create_by        varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time       datetime      null comment '创建时间(文档字段 created_at)',
    update_by        varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time     datetime      null comment '更新时间(文档字段 updated_at)',
    version          int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted       tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    active_flag        tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_deliverable_proj_dlv_code_active
        unique (project_id, deliverable_code, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目交付物表';

create index idx_pm_project_deliverable_file_id
    on pm_project_deliverable (file_id);

create index idx_pm_project_deliverable_phase_id
    on pm_project_deliverable (phase_id);

create index idx_pm_project_deliverable_proj
    on pm_project_deliverable (project_id);

create table if not exists pm_project_issue
(
    id                  bigint        not null comment '主键'
        primary key,
    project_id          bigint        not null comment '项目ID',
    phase_id            bigint        null comment '关联阶段',
    task_id             bigint        null comment '关联任务',
    issue_no            varchar(40)   not null comment '问题编号',
    issue_type          varchar(30)   not null comment '问题类型',
    severity            varchar(20)   not null comment '严重程度',
    title               varchar(200)  not null comment '问题标题',
    description         text          not null comment '问题描述',
    impact_scope        varchar(500)  null comment '影响范围',
    temporary_action    text          null comment '临时措施',
    root_cause          text          null comment '根因分析',
    solution            text          null comment '解决方案',
    owner_user_id       bigint        not null comment '责任人，可跨部门',
    plan_resolve_date   date          null comment '计划解决日期',
    actual_resolve_date date          null comment '实际解决日期',
    status              varchar(30)   not null comment '问题状态',
    closed_by           bigint        null comment '关闭人',
    create_by           varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time          datetime      null comment '创建时间(文档字段 created_at)',
    update_by           varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time        datetime      null comment '更新时间(文档字段 updated_at)',
    version             int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted          tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark              varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag           tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_issue_proj_issue_no_active
        unique (project_id, issue_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目问题风险表';

create index idx_pm_project_issue_owner_user_id
    on pm_project_issue (owner_user_id);

create index idx_pm_project_issue_phase_id
    on pm_project_issue (phase_id);

create index idx_pm_project_issue_plan_resolve_date
    on pm_project_issue (plan_resolve_date);

create index idx_pm_project_issue_proj
    on pm_project_issue (project_id);

create index idx_pm_project_issue_severity
    on pm_project_issue (severity);

create index idx_pm_project_issue_status
    on pm_project_issue (status);

create index idx_pm_project_issue_task_id
    on pm_project_issue (task_id);

create table if not exists pm_project_member
(
    id             bigint        not null comment '主键'
        primary key,
    project_id     bigint        not null comment '项目ID',
    user_id        bigint        not null comment '成员用户ID',
    employee_id    bigint        null comment '员工ID快照',
    member_dept_id bigint        null comment '成员部门快照',
    role_code      varchar(40)   not null comment '项目角色编码',
    responsibility varchar(500)  null comment '职责说明',
    is_primary     tinyint       not null comment '是否主要成员',
    join_date      date          null comment '加入日期',
    leave_date     date          null comment '退出日期',
    member_status  varchar(20)   not null comment '成员状态',
    create_by      varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time     datetime      null comment '创建时间(文档字段 created_at)',
    update_by      varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time   datetime      null comment '更新时间(文档字段 updated_at)',
    version        int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted     tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark         varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag      tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_member_proj_user_id_role_code_active
        unique (project_id, user_id, role_code, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目成员表';

create index idx_pm_project_member_proj
    on pm_project_member (project_id);

create table if not exists pm_project_milestone
(
    id              bigint        not null comment '主键'
        primary key,
    project_id      bigint        not null comment '项目ID',
    phase_id        bigint        null comment '所属阶段',
    milestone_code  varchar(40)   not null comment '里程碑编码',
    milestone_name  varchar(150)  not null comment '里程碑名称',
    planned_date    date          null comment '计划日期',
    actual_date     date          null comment '实际完成日期',
    owner_user_id   bigint        null comment '责任人，可跨部门',
    status          varchar(30)   not null comment '状态',
    acceptance_desc text          null comment '完成判定标准',
    remark          varchar(500)  null comment '备注',
    create_by       varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time      datetime      null comment '创建时间(文档字段 created_at)',
    update_by       varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time    datetime      null comment '更新时间(文档字段 updated_at)',
    version         int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted      tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    active_flag       tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_milestone_proj_ms_code_active
        unique (project_id, milestone_code, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目里程碑表';

create index idx_pm_project_milestone_phase_id
    on pm_project_milestone (phase_id);

create index idx_pm_project_milestone_planned_date
    on pm_project_milestone (planned_date);

create index idx_pm_project_milestone_proj
    on pm_project_milestone (project_id);

create table if not exists pm_project_phase
(
    id                 bigint        not null comment '主键'
        primary key,
    project_id         bigint        not null comment '项目ID',
    phase_code         varchar(40)   not null comment '阶段编码',
    phase_name         varchar(100)  not null comment '阶段名称',
    phase_order        int           not null comment '阶段顺序',
    status             varchar(30)   not null comment '阶段状态',
    planned_start_date date          null comment '计划开始',
    planned_end_date   date          null comment '计划结束',
    actual_start_date  date          null comment '实际开始',
    actual_end_date    date          null comment '实际结束',
    owner_user_id      bigint        null comment '阶段负责人，可跨部门',
    progress_percent   decimal(5, 2) not null comment '阶段进度0-100',
    gate_required      tinyint       not null comment '是否需要阶段评审',
    gate_result        varchar(30)   null comment '阶段评审结果',
    gate_remark        varchar(1000) null comment '阶段评审说明',
    create_by          varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time         datetime      null comment '创建时间(文档字段 created_at)',
    update_by          varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time       datetime      null comment '更新时间(文档字段 updated_at)',
    version            int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted         tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark             varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag          tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_phase_proj_phase_code_active
        unique (project_id, phase_code, active_flag),
    constraint uk_pm_project_phase_proj_phase_order_active
        unique (project_id, phase_order, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目阶段表';

create index idx_pm_project_phase_proj
    on pm_project_phase (project_id);

create table if not exists pm_project_prototype
(
    id                       bigint         not null comment '主键'
        primary key,
    project_id               bigint         not null comment '项目ID',
    prototype_no             varchar(40)    not null comment '试制编号',
    prototype_round          int            not null comment '试制轮次',
    bom_id                   bigint         not null comment '项目唯一BOM主档',
    bom_version_id           bigint         not null comment '试制使用版本',
    planned_qty              decimal(18, 4) not null comment '计划样品数量',
    actual_qty               decimal(18, 4) null comment '实际完成数量',
    planned_date             date           null comment '计划完成日期',
    actual_date              date           null comment '实际完成日期',
    test_status              varchar(30)    not null comment '测试状态',
    customer_feedback_status varchar(30)    not null comment '客户反馈状态',
    result_summary           text           null comment '试制结果摘要',
    remark                   varchar(500)   null comment '备注',
    create_by                varchar(64)    null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time               datetime       null comment '创建时间(文档字段 created_at)',
    update_by                varchar(64)    null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time             datetime       null comment '更新时间(文档字段 updated_at)',
    version                  int default 0  not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted               tinyint           not null default 0 comment '删除标志(0存在 2删除)',
    active_flag                tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_prototype_proj_prototype_no_active
        unique (project_id, prototype_no, active_flag),
    constraint uk_pm_project_prototype_proj_prototype_round_active
        unique (project_id, prototype_round, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目样品试制表';

create index idx_pm_project_prototype_proj
    on pm_project_prototype (project_id);

create table if not exists pm_project_qa_link
(
    id           bigint        not null comment '主键'
        primary key,
    project_id   bigint        not null comment '项目ID',
    prototype_id bigint        not null comment '试制记录ID',
    insp_lot_id  bigint        not null comment '品质检验批次ID',
    link_type    varchar(30)   not null comment '检验关联类型',
    linked_at    datetime(3)   not null comment '关联时间',
    linked_by    bigint        not null comment '关联人',
    remark       varchar(500)  null comment '备注',
    create_by    varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time   datetime      null comment '创建时间(文档字段 created_at)',
    update_by    varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time datetime      null comment '更新时间(文档字段 updated_at)',
    version      int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted   tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_qa_link_proj_proto_id_lot_id_active
        unique (project_id, prototype_id, insp_lot_id, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目品质关联表';

create index idx_pm_project_qa_link_proj
    on pm_project_qa_link (project_id);

create index idx_pm_project_qa_link_proto_id
    on pm_project_qa_link (prototype_id);

create table if not exists pm_project_rd_profile
(
    id                        bigint         not null comment '主键'
        primary key,
    project_id                bigint         not null comment '项目ID',
    customer_request_no       varchar(80)    null comment '客户需求编号',
    customer_product_model    varchar(100)   null comment '客户产品型号',
    target_product_model      varchar(100)   null comment '内部目标型号',
    target_sample_qty         decimal(18, 4) null comment '目标样品数量',
    target_sample_date        date           null comment '目标样品日期',
    target_mass_date          date           null comment '目标量产日期',
    target_unit_price         decimal(18, 4) null comment '目标单价（非实际成本）',
    target_currency           varchar(10)    null comment '目标币种',
    product_spec_summary      text           null comment '产品规格摘要',
    technical_requirement     text           null comment '技术要求',
    test_requirement          text           null comment '测试要求',
    certification_requirement text           null comment '认证要求',
    rd_leader_user_id         bigint         null comment '研发负责人，可跨部门',
    customer_approval_status  varchar(30)    not null comment '客户确认状态',
    create_by                 varchar(64)    null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time                datetime       null comment '创建时间(文档字段 created_at)',
    update_by                 varchar(64)    null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time              datetime       null comment '更新时间(文档字段 updated_at)',
    version                   int default 0  not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted                tinyint           not null default 0 comment '删除标志(0存在 2删除)',
    remark                    varchar(500)   null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag                 tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_rd_profile_proj_active
        unique (project_id, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '研发项目扩展表';

create table if not exists pm_project_requirement
(
    id                  bigint        not null comment '主键'
        primary key,
    project_id          bigint        not null comment '项目ID',
    requirement_no      varchar(40)   not null comment '需求编号',
    requirement_type    varchar(40)   not null comment '需求类型',
    requirement_name    varchar(200)  not null comment '需求名称',
    requirement_desc    text          not null comment '需求内容',
    target_value        varchar(200)  null comment '目标值/规格',
    acceptance_criteria text          not null comment '验收标准',
    priority            varchar(20)   not null comment '优先级',
    source_type         varchar(30)   null comment '需求来源',
    version_no          int           not null comment '需求版本号',
    status              varchar(30)   not null comment '需求状态',
    confirmed_by        bigint        null comment '确认人用户ID',
    confirmed_at        datetime(3)   null comment '确认时间',
    change_reason       varchar(1000) null comment '版本变更原因',
    create_by           varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time          datetime      null comment '创建时间(文档字段 created_at)',
    update_by           varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time        datetime      null comment '更新时间(文档字段 updated_at)',
    version             int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted          tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark              varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag           tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_requirement_proj_req_no_version_no_active
        unique (project_id, requirement_no, version_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目需求表';

create index idx_pm_project_requirement_proj
    on pm_project_requirement (project_id);

create index idx_pm_project_requirement_status
    on pm_project_requirement (status);

create table if not exists pm_project_status_log
(
    id               bigint        not null comment '主键'
        primary key,
    project_id       bigint        not null comment '项目ID',
    from_status      varchar(30)   null comment '变更前状态',
    to_status        varchar(30)   not null comment '变更后状态',
    action_code      varchar(40)   not null comment '状态动作编码',
    reason           varchar(1000) null comment '变更原因',
    operator_user_id bigint        not null comment '操作人',
    operated_at      datetime(3)   not null comment '操作时间',
    trace_id         varchar(64)   null comment '链路追踪ID',
    create_by        varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    create_time       datetime      null comment '创建时间(文档字段 created_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by        varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time     datetime      null comment '更新时间(文档字段 updated_at)，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    remark           varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    is_deleted       tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    version          int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)'
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目状态履历表';

create index idx_pm_project_status_log_proj
    on pm_project_status_log (project_id);

create table if not exists pm_project_task
(
    id               bigint         not null comment '主键'
        primary key,
    project_id       bigint         not null comment '项目ID',
    phase_id         bigint         null comment '所属阶段ID',
    parent_task_id   bigint         null comment '父任务ID',
    task_no          varchar(40)    not null comment '任务编号',
    task_name        varchar(200)   not null comment '任务名称',
    task_type        varchar(30)    not null comment '任务类型',
    description      text           null comment '任务说明',
    owner_user_id    bigint         not null comment '任务负责人，可跨部门',
    planned_start_at datetime(3)    null comment '计划开始时间',
    planned_end_at   datetime(3)    null comment '计划结束时间',
    actual_start_at  datetime(3)    null comment '实际开始时间',
    actual_end_at    datetime(3)    null comment '实际结束时间',
    estimated_hours  decimal(10, 2) null comment '预计工时',
    actual_hours     decimal(10, 2) null comment '实际工时',
    weight           decimal(8, 2)  not null comment '进度计算权重',
    progress_percent decimal(5, 2)  not null comment '任务进度0-100',
    status           varchar(30)    not null comment '任务状态',
    blocked_reason   varchar(500)   null comment '阻塞原因',
    completed_remark varchar(1000)  null comment '完成说明',
    sort_order       int            not null comment '同级排序',
    create_by        varchar(64)    null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time       datetime       null comment '创建时间(文档字段 created_at)',
    update_by        varchar(64)    null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time     datetime       null comment '更新时间(文档字段 updated_at)',
    version          int default 0  not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted       tinyint           not null default 0 comment '删除标志(0存在 2删除)',
    remark           varchar(500)   null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag        tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_task_proj_task_no_active
        unique (project_id, task_no, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '项目任务表';

create index idx_pm_project_task_owner_user_id
    on pm_project_task (owner_user_id);

create index idx_pm_project_task_parent_task_id
    on pm_project_task (parent_task_id);

create index idx_pm_project_task_phase_id
    on pm_project_task (phase_id);

create index idx_pm_project_task_planned_end_at
    on pm_project_task (planned_end_at);

create index idx_pm_project_task_proj
    on pm_project_task (project_id);

create index idx_pm_project_task_proj_status_owner_user_id
    on pm_project_task (project_id, status, owner_user_id);

create index idx_pm_project_task_status
    on pm_project_task (status);

create table if not exists pm_project_task_dependency
(
    id                  bigint        not null comment '主键'
        primary key,
    project_id          bigint        not null comment '项目ID',
    predecessor_task_id bigint        not null comment '前置任务ID',
    successor_task_id   bigint        not null comment '后置任务ID',
    dependency_type     varchar(20)   not null comment '依赖类型',
    lag_days            int           not null comment '间隔天数',
    create_by           varchar(64)   null comment '创建者(文档字段 created_by；本库口径存账号字符串)',
    create_time          datetime      null comment '创建时间(文档字段 created_at)',
    update_by           varchar(64)   null comment '更新者(文档字段 updated_by；本库口径存账号字符串)',
    update_by_name varchar(64) null comment '更新者姓名',
    update_time        datetime      null comment '更新时间(文档字段 updated_at)',
    version             int default 0 not null comment '乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
    is_deleted          tinyint          not null default 0 comment '删除标志(0存在 2删除)',
    remark              varchar(500)  null comment '备注，文档未给本列，按本库公共列补齐(实体继承 BaseEntity 后缺列会 1054)',
    active_flag           tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
    constraint uk_pm_project_task_dependency_proj_pred_task_succ_task_active
        unique (project_id, predecessor_task_id, successor_task_id, active_flag)
)
    ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '任务依赖表';

create index idx_pm_project_task_dependency_proj
    on pm_project_task_dependency (project_id);

-- ============================================================================
-- V1.0 增量优化：以下 ALTER/CREATE 仅适用于尚未应用该补丁的基础库
-- ============================================================================
-- =========================================================
-- 制造业 ERP 项目管理 V1.0 数据库优化补丁
-- 基线：用户现有 pm_* DDL；MySQL 8.0+；雪花 bigint ID
-- 规则：无审批工作流 / 多任务负责人 / 总额+阶段+月度预算 / 严格结项
-- 执行前：备份数据库；在测试库验证；核对现有列和索引，避免重复执行
-- =========================================================

-- 1. 项目主档：增加结项控制信息。项目状态仍由 pm_project.status 管理。
ALTER TABLE pm_project
    ADD COLUMN closure_status varchar(20) NOT NULL DEFAULT 'NOT_STARTED'
    COMMENT '结项状态：NOT_STARTED/CHECKING/READY/CLOSED/REJECTED' AFTER progress_percent,
    ADD COLUMN closed_at datetime(3) NULL COMMENT '实际结项时间' AFTER closure_status,
    ADD COLUMN closed_by bigint NULL COMMENT '结项操作人' AFTER closed_at,
    ADD COLUMN closure_record_id bigint NULL COMMENT '当前有效结项记录ID' AFTER closed_by;

-- 2. 阶段：为阶段门评审增加完成条件说明；不引入审批工作流。
ALTER TABLE pm_project_phase
    ADD COLUMN completion_criteria text NULL COMMENT '阶段完成条件' AFTER gate_remark,
    ADD COLUMN allow_next_phase tinyint NOT NULL DEFAULT 1 COMMENT '阶段完成后是否允许进入下一阶段，由评审结果及业务规则计算' AFTER completion_criteria;

-- 3. 预算明细：明确费用类别明细与阶段分配关系。金额分配统一放在 allocation 表。
ALTER TABLE pm_project_budget_item
    ADD COLUMN phase_id bigint NULL COMMENT '预算明细默认归属阶段；为空表示项目级' AFTER project_id,
    ADD COLUMN allocation_required tinyint NOT NULL DEFAULT 0 COMMENT '是否要求阶段/月度分配' AFTER budget_amount;

-- 4. 成本汇率审计快照：历史成本不随汇率档案变化而重算。
ALTER TABLE pm_project_cost_record
    ADD COLUMN fx_rate_date date NULL COMMENT '采用的汇率日期' AFTER fx_rate,
    ADD COLUMN fx_source varchar(30) NULL COMMENT '汇率来源快照：API/MANUAL/IMPORT等' AFTER fx_rate_date,
    ADD COLUMN fx_archive_id bigint NULL COMMENT '汇率档案记录ID快照' AFTER fx_source,
    ADD COLUMN fx_rate_type varchar(30) NULL COMMENT '汇率类型快照' AFTER fx_archive_id;

-- 5. 任务多人共同责任表。pm_project_task.owner_user_id 保留作兼容/展示联系人字段，不再代表唯一负责人。
create table if not exists pm_project_task_member (
                                        id bigint NOT NULL COMMENT '雪花主键',
                                        project_id bigint NOT NULL COMMENT '项目ID',
                                        task_id bigint NOT NULL COMMENT '任务ID',
                                        user_id bigint NOT NULL COMMENT '共同负责人或协作人用户ID',
                                        role_code varchar(30) NOT NULL DEFAULT 'RESPONSIBLE' COMMENT 'RESPONSIBLE共同责任人/COLLABORATOR协作人',
                                        is_primary tinyint NOT NULL DEFAULT 0 COMMENT '是否主联系人：可选，同一任务最多一人；不要求必须存在',
                                        responsibility varchar(500) NULL COMMENT '个人职责/交付范围',
                                        assigned_by bigint NOT NULL COMMENT '分配人',
                                        assigned_at datetime(3) NOT NULL COMMENT '分配时间',
                                        member_status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/COMPLETED/WITHDRAWN',
                                        completed_at datetime(3) NULL COMMENT '个人责任完成时间',
                                        create_by varchar(64) NULL,
                                        create_time datetime NULL,
                                        update_by varchar(64) NULL,
                                        update_by_name varchar(64) null comment '更新者姓名',
                                        update_time datetime NULL,
                                        remark varchar(500) NULL,
                                        version int NOT NULL DEFAULT 0,
                                        is_deleted tinyint NOT NULL DEFAULT 0,
                                        active_flag tinyint AS (if(is_deleted = 0, 1, NULL)) STORED,
                                        primary_task_key bigint AS (if(is_deleted = 0 AND is_primary = 1, task_id, NULL)) STORED COMMENT '有效主联系人任务键；NULL允许无主联系人',
                                        PRIMARY KEY (id),
                                        UNIQUE KEY uk_pm_task_member_active (task_id, user_id, active_flag),
                                        UNIQUE KEY uk_pm_task_member_primary (primary_task_key),
                                        KEY idx_pm_task_member_project_user (project_id, user_id, member_status),
                                        KEY idx_pm_task_member_task_role (task_id, role_code, member_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT='项目任务多人共同责任及协作关系';

-- 6. 任务执行履历。记录状态、进度、负责人、阻塞等变更。
create table if not exists pm_project_task_log (
                                     id bigint NOT NULL COMMENT '雪花主键',
                                     project_id bigint NOT NULL,
                                     task_id bigint NOT NULL,
                                     action_code varchar(40) NOT NULL COMMENT 'CREATE/START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/ASSIGN/EDIT',
                                     from_status varchar(30) NULL,
                                     to_status varchar(30) NULL,
                                     from_progress decimal(5,2) NULL,
                                     to_progress decimal(5,2) NULL,
                                     action_remark varchar(1000) NULL,
                                     operator_user_id bigint NOT NULL,
                                     operated_at datetime(3) NOT NULL,
                                     trace_id varchar(64) NULL,
                                     create_by varchar(64) NULL,
                                     create_time datetime NULL,
                                     is_deleted tinyint NOT NULL DEFAULT 0,
                                     PRIMARY KEY (id),
                                     KEY idx_pm_task_log_task_time (task_id, operated_at),
                                     KEY idx_pm_task_log_project_time (project_id, operated_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT='项目任务执行履历';

-- 7. 工时明细。pm_project_task.actual_hours 由有效工时明细汇总，不直接作为原始凭证。
create table if not exists pm_project_worklog (
                                    id bigint NOT NULL COMMENT '雪花主键',
                                    project_id bigint NOT NULL,
                                    task_id bigint NOT NULL,
                                    user_id bigint NOT NULL COMMENT '工时所属员工',
                                    work_date date NOT NULL,
                                    work_hours decimal(10,2) NOT NULL COMMENT '工时，必须大于0',
                                    work_content varchar(1000) NOT NULL,
                                    work_type varchar(30) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/OVERTIME/REWORK等',
                                    record_status varchar(20) NOT NULL DEFAULT 'CONFIRMED' COMMENT 'DRAFT/CONFIRMED/VOID；无审批流，确认由权限控制',
                                    confirmed_by bigint NULL,
                                    confirmed_at datetime(3) NULL,
                                    source_type varchar(30) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/TIMER/IMPORT',
                                    create_by varchar(64) NULL,
                                    create_time datetime NULL,
                                    update_by varchar(64) NULL,
                                    update_by_name varchar(64) null comment '更新者姓名',
                                    update_time datetime NULL,
                                    remark varchar(500) NULL,
                                    version int NOT NULL DEFAULT 0,
                                    is_deleted tinyint NOT NULL DEFAULT 0,
                                    active_flag tinyint AS (if(is_deleted = 0, 1, NULL)) STORED,
                                    PRIMARY KEY (id),
                                    KEY idx_pm_worklog_project_date (project_id, work_date),
                                    KEY idx_pm_worklog_task_user_date (task_id, user_id, work_date),
                                    KEY idx_pm_worklog_user_date (user_id, work_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT='项目实际工时明细';

-- 8. 混合预算分配表。每条记录是某预算明细在某阶段、某月份的分配。
-- phase_id 为空表示不分阶段；period_month 为空表示不分月。
-- 同一预算明细可按阶段、按月或阶段+月份拆分；禁止把同一分配口径重复计入总额。
create table if not exists pm_project_budget_allocation (
                                              id bigint NOT NULL COMMENT '雪花主键',
                                              project_id bigint NOT NULL,
                                              budget_id bigint NOT NULL,
                                              budget_item_id bigint NOT NULL,
                                              phase_id bigint NULL COMMENT '阶段维度，NULL表示项目级分配',
                                              period_month char(7) NULL COMMENT '月份，格式YYYY-MM；NULL表示不按月拆分',
                                              allocation_amount decimal(18,4) NOT NULL COMMENT '分配金额，币种同预算主档',
                                              allocation_note varchar(500) NULL,
                                              create_by varchar(64) NULL,
                                              create_time datetime NULL,
                                              update_by varchar(64) NULL,
                                              update_by_name varchar(64) null comment '更新者姓名',
                                              update_time datetime NULL,
                                              remark varchar(500) NULL,
                                              version int NOT NULL DEFAULT 0,
                                              is_deleted tinyint NOT NULL DEFAULT 0,
                                              active_flag tinyint AS (if(is_deleted = 0, 1, NULL)) STORED,
                                              phase_key bigint AS (ifnull(phase_id, 0)) STORED COMMENT '唯一键辅助列，0代表不指定阶段',
                                              period_month_key char(7) AS (ifnull(period_month, '0000-00')) STORED COMMENT '唯一键辅助列，0000-00代表不指定月份',
                                              PRIMARY KEY (id),
                                              UNIQUE KEY uk_pm_budget_alloc_active (budget_item_id, phase_key, period_month_key, active_flag),
                                              KEY idx_pm_budget_alloc_project_phase_month (project_id, phase_id, period_month),
                                              KEY idx_pm_budget_alloc_budget (budget_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT='项目预算阶段及月度分配';

-- 9. 阶段评审履历。仅业务评审记录，不是审批工作流。
create table if not exists pm_project_gate_review (
                                        id bigint NOT NULL,
                                        project_id bigint NOT NULL,
                                        phase_id bigint NOT NULL,
                                        review_no varchar(40) NOT NULL,
                                        review_type varchar(30) NOT NULL COMMENT 'ENTRY/EXIT/ADHOC',
                                        review_result varchar(30) NOT NULL COMMENT 'PASS/CONDITIONAL_PASS/FAIL',
                                        review_summary text NULL,
                                        reviewer_user_id bigint NOT NULL,
                                        reviewed_at datetime(3) NOT NULL,
                                        condition_items json NULL COMMENT '有条件通过时的整改项',
                                        next_phase_allowed tinyint NOT NULL DEFAULT 0,
                                        create_by varchar(64) NULL,
                                        create_time datetime NULL,
                                        remark varchar(500) NULL,
                                        version int NOT NULL DEFAULT 0,
                                        is_deleted tinyint NOT NULL DEFAULT 0,
                                        active_flag tinyint AS (if(is_deleted = 0, 1, NULL)) STORED,
                                        PRIMARY KEY (id),
                                        UNIQUE KEY uk_pm_gate_review_no_active (project_id, review_no, active_flag),
                                        KEY idx_pm_gate_review_phase_time (phase_id, reviewed_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT='项目阶段评审履历';

-- 10. 严格结项记录。无审批工作流；校验通过后由具备结项权限的用户执行结项。
create table if not exists pm_project_closure (
                                    id bigint NOT NULL,
                                    project_id bigint NOT NULL,
                                    closure_no varchar(40) NOT NULL,
                                    closure_status varchar(20) NOT NULL COMMENT 'CHECKING/READY/CLOSED/REJECTED',
                                    checklist_snapshot json NOT NULL COMMENT '结项检查项及检查结果快照',
                                    deliverable_complete tinyint NOT NULL,
                                    unresolved_issue_count int NOT NULL DEFAULT 0,
                                    unconfirmed_cost_count int NOT NULL DEFAULT 0,
                                    budget_reconciled tinyint NOT NULL,
                                    bom_consistent tinyint NOT NULL,
                                    summary text NULL,
                                    lessons_learned text NULL,
                                    residual_risk text NULL,
                                    requested_by bigint NOT NULL,
                                    requested_at datetime(3) NOT NULL,
                                    closed_by bigint NULL,
                                    closed_at datetime(3) NULL,
                                    create_by varchar(64) NULL,
                                    create_time datetime NULL,
                                    update_by varchar(64) NULL,
                                    update_by_name varchar(64) null comment '更新者姓名',
                                    update_time datetime NULL,
                                    remark varchar(500) NULL,
                                    version int NOT NULL DEFAULT 0,
                                    is_deleted tinyint NOT NULL DEFAULT 0,
                                    active_flag tinyint AS (if(is_deleted = 0, 1, NULL)) STORED,
                                    PRIMARY KEY (id),
                                    UNIQUE KEY uk_pm_closure_no_active (project_id, closure_no, active_flag),
                                    KEY idx_pm_closure_project_status (project_id, closure_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT='项目严格结项记录';

-- 11. 数据一致性由 Service 层校验，以下为必须实施的规则：
-- a) 每个有分配人员的任务至少有一名有效 RESPONSIBLE；允许多名共同负责人；is_primary 主联系人可为0或1人。owner_user_id 保留为旧字段兼容/列表展示联系人，不作为唯一负责人来源。
-- b) task_member.project_id/task_id 必须属于同一项目。
-- c) worklog.task_id 必须属于 project_id；工时 > 0；确认后禁止直接修改，需冲销重录。
-- d) allocation 的预算、预算明细、阶段必须属于同一 project_id。
-- e) 预算分配金额不得超过对应预算明细金额；阶段/月度分配汇总不得超过预算明细金额。
-- f) 项目总预算 = 有效预算明细金额合计；阶段/月度分配是同一金额的不同切片，不可相加二次。
-- g) 严格结项：所有交付物已交付并通过审核；未关闭严重问题为0；
--    未确认成本为0；预算已核对；BOM关联一致；阶段/任务达到结项要求。
-- h) 结项通过后项目进入 CLOSED，禁止普通编辑；如需重开必须走受控管理员操作并记录状态履历。
-- i) 任务依赖不得形成环；依赖双方必须属于同一项目。
-- j) 所有 bigint ID 的 JSON 输出统一为字符串。
