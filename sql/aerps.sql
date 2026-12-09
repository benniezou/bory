create table QRTZ_CALENDARS
(
    sched_name    varchar(120) not null comment '调度名称',
    calendar_name varchar(200) not null comment '日历名称',
    calendar      blob         not null comment '存放持久化calendar对象',
    primary key (sched_name, calendar_name)
)
    comment '日历信息表';

create table QRTZ_FIRED_TRIGGERS
(
    sched_name        varchar(120) not null comment '调度名称',
    entry_id          varchar(95)  not null comment '调度器实例id',
    trigger_name      varchar(200) not null comment 'qrtz_triggers表trigger_name的外键',
    trigger_group     varchar(200) not null comment 'qrtz_triggers表trigger_group的外键',
    instance_name     varchar(200) not null comment '调度器实例名',
    fired_time        bigint       not null comment '触发的时间',
    sched_time        bigint       not null comment '定时器制定的时间',
    priority          int          not null comment '优先级',
    state             varchar(16)  not null comment '状态',
    job_name          varchar(200) null comment '任务名称',
    job_group         varchar(200) null comment '任务组名',
    is_nonconcurrent  varchar(1)   null comment '是否并发',
    requests_recovery varchar(1)   null comment '是否接受恢复执行',
    primary key (sched_name, entry_id)
)
    comment '已触发的触发器表';

create table QRTZ_JOB_DETAILS
(
    sched_name        varchar(120) not null comment '调度名称',
    job_name          varchar(200) not null comment '任务名称',
    job_group         varchar(200) not null comment '任务组名',
    description       varchar(250) null comment '相关介绍',
    job_class_name    varchar(250) not null comment '执行任务类名称',
    is_durable        varchar(1)   not null comment '是否持久化',
    is_nonconcurrent  varchar(1)   not null comment '是否并发',
    is_update_data    varchar(1)   not null comment '是否更新数据',
    requests_recovery varchar(1)   not null comment '是否接受恢复执行',
    job_data          blob         null comment '存放持久化job对象',
    primary key (sched_name, job_name, job_group)
)
    comment '任务详细信息表';

create table QRTZ_LOCKS
(
    sched_name varchar(120) not null comment '调度名称',
    lock_name  varchar(40)  not null comment '悲观锁名称',
    primary key (sched_name, lock_name)
)
    comment '存储的悲观锁信息表';

create table QRTZ_PAUSED_TRIGGER_GRPS
(
    sched_name    varchar(120) not null comment '调度名称',
    trigger_group varchar(200) not null comment 'qrtz_triggers表trigger_group的外键',
    primary key (sched_name, trigger_group)
)
    comment '暂停的触发器表';

create table QRTZ_SCHEDULER_STATE
(
    sched_name        varchar(120) not null comment '调度名称',
    instance_name     varchar(200) not null comment '实例名称',
    last_checkin_time bigint       not null comment '上次检查时间',
    checkin_interval  bigint       not null comment '检查间隔时间',
    primary key (sched_name, instance_name)
)
    comment '调度器状态表';

create table QRTZ_TRIGGERS
(
    sched_name     varchar(120) not null comment '调度名称',
    trigger_name   varchar(200) not null comment '触发器的名字',
    trigger_group  varchar(200) not null comment '触发器所属组的名字',
    job_name       varchar(200) not null comment 'qrtz_job_details表job_name的外键',
    job_group      varchar(200) not null comment 'qrtz_job_details表job_group的外键',
    description    varchar(250) null comment '相关介绍',
    next_fire_time bigint       null comment '上一次触发时间（毫秒）',
    prev_fire_time bigint       null comment '下一次触发时间（默认为-1表示不触发）',
    priority       int          null comment '优先级',
    trigger_state  varchar(16)  not null comment '触发器状态',
    trigger_type   varchar(8)   not null comment '触发器的类型',
    start_time     bigint       not null comment '开始时间',
    end_time       bigint       null comment '结束时间',
    calendar_name  varchar(200) null comment '日程表名称',
    misfire_instr  smallint     null comment '补偿执行的策略',
    job_data       blob         null comment '存放持久化job对象',
    primary key (sched_name, trigger_name, trigger_group),
    constraint QRTZ_TRIGGERS_ibfk_1
        foreign key (sched_name, job_name, job_group) references QRTZ_JOB_DETAILS (sched_name, job_name, job_group)
)
    comment '触发器详细信息表';

create table QRTZ_BLOB_TRIGGERS
(
    sched_name    varchar(120) not null comment '调度名称',
    trigger_name  varchar(200) not null comment 'qrtz_triggers表trigger_name的外键',
    trigger_group varchar(200) not null comment 'qrtz_triggers表trigger_group的外键',
    blob_data     blob         null comment '存放持久化Trigger对象',
    primary key (sched_name, trigger_name, trigger_group),
    constraint QRTZ_BLOB_TRIGGERS_ibfk_1
        foreign key (sched_name, trigger_name, trigger_group) references QRTZ_TRIGGERS (sched_name, trigger_name, trigger_group)
)
    comment 'Blob类型的触发器表';

create table QRTZ_CRON_TRIGGERS
(
    sched_name      varchar(120) not null comment '调度名称',
    trigger_name    varchar(200) not null comment 'qrtz_triggers表trigger_name的外键',
    trigger_group   varchar(200) not null comment 'qrtz_triggers表trigger_group的外键',
    cron_expression varchar(200) not null comment 'cron表达式',
    time_zone_id    varchar(80)  null comment '时区',
    primary key (sched_name, trigger_name, trigger_group),
    constraint QRTZ_CRON_TRIGGERS_ibfk_1
        foreign key (sched_name, trigger_name, trigger_group) references QRTZ_TRIGGERS (sched_name, trigger_name, trigger_group)
)
    comment 'Cron类型的触发器表';

create table QRTZ_SIMPLE_TRIGGERS
(
    sched_name      varchar(120) not null comment '调度名称',
    trigger_name    varchar(200) not null comment 'qrtz_triggers表trigger_name的外键',
    trigger_group   varchar(200) not null comment 'qrtz_triggers表trigger_group的外键',
    repeat_count    bigint       not null comment '重复的次数统计',
    repeat_interval bigint       not null comment '重复的间隔时间',
    times_triggered bigint       not null comment '已经触发的次数',
    primary key (sched_name, trigger_name, trigger_group),
    constraint QRTZ_SIMPLE_TRIGGERS_ibfk_1
        foreign key (sched_name, trigger_name, trigger_group) references QRTZ_TRIGGERS (sched_name, trigger_name, trigger_group)
)
    comment '简单触发器的信息表';

create table QRTZ_SIMPROP_TRIGGERS
(
    sched_name    varchar(120)   not null comment '调度名称',
    trigger_name  varchar(200)   not null comment 'qrtz_triggers表trigger_name的外键',
    trigger_group varchar(200)   not null comment 'qrtz_triggers表trigger_group的外键',
    str_prop_1    varchar(512)   null comment 'String类型的trigger的第一个参数',
    str_prop_2    varchar(512)   null comment 'String类型的trigger的第二个参数',
    str_prop_3    varchar(512)   null comment 'String类型的trigger的第三个参数',
    int_prop_1    int            null comment 'int类型的trigger的第一个参数',
    int_prop_2    int            null comment 'int类型的trigger的第二个参数',
    long_prop_1   bigint         null comment 'long类型的trigger的第一个参数',
    long_prop_2   bigint         null comment 'long类型的trigger的第二个参数',
    dec_prop_1    decimal(13, 4) null comment 'decimal类型的trigger的第一个参数',
    dec_prop_2    decimal(13, 4) null comment 'decimal类型的trigger的第二个参数',
    bool_prop_1   varchar(1)     null comment 'Boolean类型的trigger的第一个参数',
    bool_prop_2   varchar(1)     null comment 'Boolean类型的trigger的第二个参数',
    primary key (sched_name, trigger_name, trigger_group),
    constraint QRTZ_SIMPROP_TRIGGERS_ibfk_1
        foreign key (sched_name, trigger_name, trigger_group) references QRTZ_TRIGGERS (sched_name, trigger_name, trigger_group)
)
    comment '同步机制的行锁表';

create index sched_name
    on QRTZ_TRIGGERS (sched_name, job_name, job_group);

create table agreement
(
    id                   bigint                            not null comment '主键（雪花ID）'
        primary key,
    agreement_no         varchar(32)                       not null comment '合约编号（编码中心 AGREEMENT 规则）',
    agreement_name       varchar(200)                      not null comment '合约名称',
    agreement_type       varchar(24)   default 'FRAMEWORK' not null comment '合约类型（字典 erp_agreement_type）',
    supplier_id          bigint                            not null comment '供应商ID',
    external_contract_no varchar(64)                       null comment '双方商务合同编号',
    signed_date          date                              null comment '签署日期',
    effective_date       date                              not null comment '生效日期',
    expiry_date          date                              not null comment '终止日期',
    buyer_user_id        bigint                            null comment '采购负责人用户ID',
    currency             varchar(8)    default 'CNY'       not null comment '默认币别',
    payment_terms        varchar(100)                      null comment '付款条件（字典 supplier_payment_terms）',
    freight_pay          varchar(10)                       null comment '运费承担（字典 supplier_freight_pay）',
    delivery_terms       varchar(100)                      null comment '交货条件',
    tax_type             varchar(16)                       null comment '税别',
    tax_rate             decimal(9, 4) default 13.0000     not null comment '默认税率（13.0000 表示 13%）',
    status               varchar(20)   default 'DRAFT'     not null comment '合约状态（字典 erp_agreement_status）',
    version_no           int           default 1           not null comment '版本号',
    parent_id            bigint                            null comment '上一版本合约ID',
    remark               varchar(1000)                     null comment '备注',
    create_by            varchar(64)   default ''          null comment '创建者',
    create_time          datetime                          null comment '创建时间',
    update_by            varchar(64)   default ''          null comment '更新者',
    update_time          datetime                          null comment '更新时间',
    del_flag             char          default '0'         not null comment '删除标志（0存在 2删除）',
    unit_code            varchar(3)                        null comment 'CNERP币别原值（RMB/USD/JPY/NT/EUR；ISO 码见 currency）',
    payment_code         varchar(3)                        null comment 'CNERP付款条件代码（f180，如 160/900；字典码见 payment_terms）',
    source_status        char                              null comment 'CNERP状态原值（Y有效 D删除作废；删除行同时置 del_flag=2）',
    buyer_code           varchar(20)                       null comment 'CNERP采购员编号（sys_user 无对应账号时 buyer_user_id 留空，原值存此）',
    c_code               char                              null comment 'CNERP厂区代码',
    constraint uk_agreement_no
        unique (agreement_no)
)
    comment '厂商合约主档' charset = utf8mb4;

create index idx_parent_id
    on agreement (parent_id);

create index idx_supplier_status_date
    on agreement (supplier_id, status, effective_date, expiry_date);

create table agreement_change
(
    id            bigint                         not null comment '主键（雪花ID）'
        primary key,
    change_no     varchar(32)                    not null comment '变更单号（编码中心 AGREEMENT_CHANGE 规则）',
    agreement_id  bigint                         not null comment '厂商合约ID',
    change_type   varchar(24)                    not null comment '变更类型（字典 erp_agreement_change_type）',
    before_data   json                           null comment '变更前数据快照',
    after_data    json                           null comment '变更后数据快照',
    change_reason varchar(500)                   null comment '变更原因',
    status        varchar(16) default 'APPROVED' not null comment '变更状态：DRAFT/PENDING_APPROVAL/APPROVED/REJECTED',
    apply_by      bigint                         null comment '申请人用户ID',
    apply_time    datetime(3)                    null comment '申请时间',
    approve_by    bigint                         null comment '审核人用户ID',
    approve_time  datetime(3)                    null comment '审核时间',
    remark        varchar(500)                   null comment '备注',
    create_by     varchar(64) default ''         null comment '创建者',
    create_time   datetime                       null comment '创建时间',
    update_by     varchar(64) default ''         null comment '更新者',
    update_time   datetime                       null comment '更新时间',
    del_flag      char        default '0'        not null comment '删除标志（0存在 2删除）',
    constraint uk_change_no
        unique (change_no)
)
    comment '合约变更记录' charset = utf8mb4;

create index idx_agreement_status
    on agreement_change (agreement_id, status, del_flag);

create table agreement_item
(
    id                bigint                       not null comment '主键（雪花ID）'
        primary key,
    agreement_id      bigint                       not null comment '厂商合约ID',
    material_id       bigint                       not null comment '物料ID',
    material_code     varchar(64)                  not null comment '物料编码快照',
    material_name     varchar(200)                 not null comment '物料名称快照',
    spec_model        varchar(255)                 null comment '规格型号快照',
    item_status       varchar(16) default 'ACTIVE' not null comment '物料合约状态：ACTIVE生效 / INACTIVE停用',
    effective_date    date                         null comment '物料纳入合约日期',
    expiry_date       date                         null comment '物料退出合约日期',
    remark            varchar(500)                 null comment '备注',
    create_by         varchar(64) default ''       null comment '创建者',
    create_time       datetime                     null comment '创建时间',
    update_by         varchar(64) default ''       null comment '更新者',
    update_time       datetime                     null comment '更新时间',
    del_flag          char        default '0'      not null comment '删除标志（0存在 2删除）',
    contract_qty_text varchar(32)                  null comment 'CNERP合约数量原值（多为「20天」类交期文本，非可计算数量）'
)
    comment '合约覆盖物料范围' charset = utf8mb4;

create index idx_agreement_material
    on agreement_item (agreement_id, material_id, del_flag);

create index idx_material_status
    on agreement_item (material_id, item_status, del_flag);

create table asset_camera_info
(
    id                     bigint                                   not null comment '主键ID'
        primary key,
    company_id             bigint      default 0                    not null comment '公司ID',
    factory_id             bigint      default 0                    not null comment '工厂ID',
    plant_code             varchar(32) default ''                   not null comment '工厂编码',
    asset_id               bigint                                   null comment '关联统一资产主表ID(asset_info.id, 允许为空)',
    surveillance_device_id bigint                                   null comment '所属NVR/DVR监控主机ID(asset_surveillance_device.id)',
    camera_code            varchar(64)                              not null comment '摄像头编号',
    camera_name            varchar(128)                             not null comment '摄像头点位名称',
    camera_type            varchar(32)                              null comment '摄像头类型(BULLET-枪机/DOME-半球/PTZ-球机/FISHEYE-全景)',
    brand                  varchar(64)                              null comment '品牌',
    model                  varchar(128)                             null comment '型号',
    channel_no             int                                      null comment 'NVR绑定通道号',
    ip_address             varchar(64)                              null comment '摄像头IP地址',
    installation_location  varchar(128)                             null comment '监控点位物理位置',
    stream_protocol        varchar(32)                              null comment '视频流协议(RTSP/GB28181/HLS/FLV)',
    stream_resource_key    varchar(255)                             null comment '流媒体资源标识/国标通道编码',
    snapshot_address       varchar(500)                             null comment '最新抓拍截图地址',
    recording_enabled      tinyint     default 1                    not null comment '是否开启录像(1-开启, 0-关闭)',
    camera_status          varchar(32) default 'ONLINE'             not null comment '摄像头状态(ONLINE-在线/OFFLINE-离线/FAULT-故障/SCRAPPED-报废)',
    remark                 varchar(500)                             null comment '备注',
    create_by              varchar(64)                              null comment '创建人',
    create_time            datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by              varchar(64)                              null comment '更新人',
    update_time            datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name         varchar(64)                              null comment '更新人姓名快照',
    is_deleted             tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag            tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version                int         default 0                    not null comment '乐观锁版本号',
    constraint uk_camera_asset_active
        unique (asset_id, active_flag),
    constraint uk_camera_code_active
        unique (camera_code, active_flag)
)
    comment '摄像头设备台账表' collate = utf8mb4_unicode_ci;

create index idx_camera_device
    on asset_camera_info (surveillance_device_id);

create index idx_camera_org
    on asset_camera_info (company_id, factory_id);

create table asset_camera_snapshot
(
    id                   bigint                                   not null comment '主键ID'
        primary key,
    company_id           bigint      default 0                    not null comment '公司ID',
    factory_id           bigint      default 0                    not null comment '工厂ID',
    plant_code           varchar(32) default ''                   not null comment '工厂编码',
    camera_id            bigint                                   not null comment '摄像头ID(asset_camera_info.id)',
    snapshot_url         varchar(500)                             not null comment '截图存储URL',
    snapshot_time        datetime    default CURRENT_TIMESTAMP    not null comment '抓拍时间',
    file_size            bigint                                   null comment '文件大小(字节)',
    snapshot_source      varchar(32)                              null comment '抓拍来源(MANUAL-手动抓拍/SCHEDULED-定时巡检/ALARM-告警联动)',
    inspection_record_id bigint                                   null comment '关联点检记录ID(asset_inspection_record.id)',
    remark               varchar(500)                             null comment '备注',
    create_by            varchar(64)                              null comment '创建人',
    create_time          datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by            varchar(64)                              null comment '更新人',
    update_time          datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name       varchar(64)                              null comment '更新人姓名快照',
    is_deleted           tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag          tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version              int         default 0                    not null comment '乐观锁版本号'
)
    comment '摄像头抓拍截图流水表' collate = utf8mb4_unicode_ci;

create index idx_cam_snap_camera
    on asset_camera_snapshot (camera_id, snapshot_time);

create index idx_cam_snap_insp
    on asset_camera_snapshot (inspection_record_id);

create table asset_capitalization
(
    id                bigint                           not null comment '主键（雪花ID）'
        primary key,
    company_id        bigint         default 1         not null comment '公司ID（V1固定1）',
    capitalization_no varchar(64)                      not null comment '待转固单号（编码中心 ASSET_CAPITALIZATION 发号）',
    receipt_id        bigint                           not null comment '采购收货单ID（purchase_receipt.id）',
    receipt_no        varchar(64)                      not null comment '收货单号快照',
    receipt_item_id   bigint                           not null comment '收货明细行ID（幂等根，purchase_receipt_item.id）',
    po_id             bigint                           null comment '采购订单ID（purchase_order.id）',
    po_no             varchar(64)                      null comment '采购订单号快照',
    po_item_id        bigint                           null comment '采购订单明细行ID（purchase_order_item.id）',
    supplier_id       bigint                           null comment '供应商ID',
    supplier_name     varchar(128)                     null comment '供应商名称快照',
    material_id       bigint                           not null comment '物料ID（material.id）',
    material_code     varchar(64)                      null comment '物料编码快照',
    material_name     varchar(128)                     null comment '物料名称快照',
    spec_model        varchar(255)                     null comment '规格型号快照',
    unit_name         varchar(32)                      null comment '计量单位名（如「台」）',
    asset_category    varchar(32)                      null comment '资产大类快照：字典 erp_asset_category',
    qualified_qty     decimal(18, 4) default 0.0000    not null comment '本行合格可转固总量',
    capitalized_qty   decimal(18, 4) default 0.0000    not null comment '已转固累计量',
    unit_price        decimal(18, 4) default 0.0000    not null comment '来源单价（取订单行单价，资产原值口径）',
    receipt_date      date                             null comment '验收日期',
    capital_status    varchar(20)    default 'PENDING' not null comment '状态：字典 erp_asset_capital_status',
    last_asset_id     bigint                           null comment '最近生成的资产卡ID',
    discard_reason    varchar(500)                     null comment '放弃转固原因',
    update_by_name    varchar(64)    default ''        null comment '更新人姓名快照',
    create_by         varchar(64)    default ''        null comment '创建者',
    create_time       datetime(3)                      null comment '创建时间',
    update_by         varchar(64)    default ''        null comment '更新者',
    update_time       datetime(3)                      null comment '更新时间',
    remark            varchar(500)                     null comment '备注',
    constraint uk_cap_no
        unique (company_id, capitalization_no),
    constraint uk_cap_receipt_item
        unique (company_id, receipt_item_id)
)
    comment '待转固资产池' charset = utf8mb4;

create index idx_cap_material
    on asset_capitalization (material_id);

create index idx_cap_receipt
    on asset_capitalization (company_id, receipt_id);

create index idx_cap_status
    on asset_capitalization (company_id, capital_status);

create table asset_category
(
    id             bigint                             not null comment '主键，雪花ID'
        primary key,
    parent_id      bigint                             null comment '父级分类ID，根节点为空',
    category_code  varchar(50)                        not null comment '分类编码',
    national_code  varchar(20)                        null comment '国标分类编码（Excel 分类说明列，企业补充细类为空）',
    category_name  varchar(100)                       not null comment '分类名称',
    category_level int      default 1                 not null comment '分类层级，根节点为1',
    category_path  varchar(1500)                      not null comment '分类路径，存储祖先ID路径，如 /10001/10002/',
    is_leaf        tinyint  default 1                 not null comment '是否末级分类：1是，0否',
    sort_order     int      default 0                 not null comment '同级排序号',
    status         tinyint  default 1                 not null comment '状态：1启用，0停用',
    description    varchar(500)                       null comment '分类说明',
    remark         varchar(500)                       null comment '备注',
    create_by      varchar(64)                        null comment '创建人',
    create_time    datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    update_by      varchar(64)                        null comment '更新人',
    update_time    datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    del_flag       char     default '0'               not null comment '删除标志：0正常，2删除',
    constraint uk_asset_category_code
        unique (category_code)
)
    comment '固定资产分类字典';

create index idx_asset_category_leaf
    on asset_category (is_leaf);

create index idx_asset_category_level
    on asset_category (category_level);

create index idx_asset_category_parent
    on asset_category (parent_id);

create index idx_asset_category_path
    on asset_category (category_path(191));

create index idx_asset_category_status
    on asset_category (status);

create table asset_category_depreciation
(
    id                       bigint                                  not null comment '主键，雪花ID'
        primary key,
    category_id              bigint                                  not null comment '资产分类ID（末级分类）',
    depreciation_method      varchar(30)                             not null comment '折旧方法：STRAIGHT_LINE等',
    useful_life_months       int                                     not null comment '预计使用年限，单位月',
    residual_rate            decimal(8, 4) default 0.0000            not null comment '预计净残值率，百分数形式，如5%保存为5.0000',
    annual_depreciation_rate decimal(12, 8)                          null comment '年折旧率（税法口径，小数形式，0.095=9.5%）',
    depreciation_start_rule  varchar(30)   default 'NEXT_MONTH'      not null comment '折旧起算规则：NEXT_MONTH/CURRENT_MONTH/MANUAL',
    enabled                  tinyint       default 1                 not null comment '是否启用默认折旧参数：1是，0否',
    remark                   varchar(500)                            null comment '备注',
    create_by                varchar(64)                             null comment '创建人',
    create_time              datetime      default CURRENT_TIMESTAMP not null comment '创建时间',
    update_by                varchar(64)                             null comment '更新人',
    update_time              datetime      default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    constraint uk_asset_category_depreciation
        unique (category_id)
)
    comment '固定资产分类默认折旧规则';

create index idx_asset_category_depreciation_method
    on asset_category_depreciation (depreciation_method);

create table asset_change_record
(
    id                    bigint                 not null comment '主键（雪花ID）'
        primary key,
    company_id            bigint      default 1  not null comment '公司ID（V1固定1）',
    change_no             varchar(64)            not null comment '变更单号（编码中心 ASSET_CHANGE 发号）',
    asset_id              bigint                 not null comment '资产ID（asset_info.id）',
    asset_code            varchar(64)            null comment '资产编号快照',
    asset_name            varchar(128)           null comment '资产名称快照',
    change_type           varchar(32)            not null comment '变更类型：字典 erp_asset_change_type',
    before_dept_id        bigint                 null comment '变更前部门ID',
    before_dept_name      varchar(64)            null comment '变更前部门名称快照',
    after_dept_id         bigint                 null comment '变更后部门ID',
    after_dept_name       varchar(64)            null comment '变更后部门名称快照',
    before_custodian_id   bigint                 null comment '变更前保管人ID',
    before_custodian_name varchar(64)            null comment '变更前保管人姓名快照',
    after_custodian_id    bigint                 null comment '变更后保管人ID',
    after_custodian_name  varchar(64)            null comment '变更后保管人姓名快照',
    before_site_id        bigint                 null comment '变更前存放地点ID（site.id）',
    before_site_name      varchar(255)           null comment '变更前存放地点全路径快照',
    after_site_id         bigint                 null comment '变更后存放地点ID（site.id）',
    after_site_name       varchar(255)           null comment '变更后存放地点全路径快照',
    change_reason         varchar(500)           null comment '变更原因',
    create_by             varchar(64) default '' null comment '创建者',
    create_time           datetime(3)            null comment '创建时间',
    update_by             varchar(64) default '' null comment '更新者',
    update_time           datetime(3)            null comment '更新时间',
    remark                varchar(500)           null comment '备注',
    constraint uk_asset_change_no
        unique (company_id, change_no)
)
    comment '资产变更记录' charset = utf8mb4;

create index idx_change_asset_id
    on asset_change_record (asset_id, create_time);

create table asset_computer_config_history
(
    id             bigint                                   not null comment '主键ID'
        primary key,
    company_id     bigint      default 0                    not null comment '公司ID',
    factory_id     bigint      default 0                    not null comment '工厂ID',
    plant_code     varchar(32) default ''                   not null comment '工厂编码',
    computer_id    bigint                                   not null comment '电脑台账ID(asset_computer_info.id)',
    change_time    datetime    default CURRENT_TIMESTAMP    not null comment '变更时间',
    before_config  json                                     null comment '变更前配置JSON快照',
    after_config   json                                     not null comment '变更后配置JSON快照',
    change_reason  varchar(255)                             null comment '变更原因说明',
    operator_id    bigint                                   null comment '变更操作人ID',
    remark         varchar(500)                             null comment '备注',
    create_by      varchar(64)                              null comment '创建人',
    create_time    datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by      varchar(64)                              null comment '更新人',
    update_time    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name varchar(64)                              null comment '更新人姓名快照',
    is_deleted     tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version        int         default 0                    not null comment '乐观锁版本号'
)
    comment '电脑配置变更历史表' collate = utf8mb4_unicode_ci;

create index idx_comp_hist_computer
    on asset_computer_config_history (computer_id, change_time);

create table asset_computer_info
(
    id                bigint                                   not null comment '主键ID'
        primary key,
    company_id        bigint      default 0                    not null comment '公司ID',
    factory_id        bigint      default 0                    not null comment '工厂ID',
    plant_code        varchar(32) default ''                   not null comment '工厂编码',
    asset_id          bigint                                   not null comment '关联统一资产主表ID(asset_info.id)',
    computer_code     varchar(64)                              not null comment '电脑编号',
    computer_name     varchar(128)                             null comment '电脑名称/主机名',
    computer_type     varchar(32)                              not null comment '电脑类型(DESKTOP-台式机/LAPTOP-笔记本/WORKSTATION-工作站/IPC-工控机)',
    cpu_model         varchar(128)                             null comment 'CPU型号',
    memory_size       varchar(64)                              null comment '内存规格(如 16GB DDR4)',
    disk_info         varchar(255)                             null comment '硬盘配置说明',
    graphics_card     varchar(128)                             null comment '显卡型号',
    motherboard       varchar(128)                             null comment '主板型号',
    operating_system  varchar(128)                             null comment '操作系统版本',
    ip_address        varchar(64)                              null comment 'IP地址',
    mac_address       varchar(64)                              null comment 'MAC地址',
    computer_user     varchar(64)                              null comment '当前使用人',
    computer_location varchar(128)                             null comment '物理放置位置',
    install_date      date                                     null comment '装机/启用日期',
    antivirus_status  varchar(32)                              null comment '杀毒/安全策略状态(INSTALLED/UNINSTALLED/ABNORMAL)',
    computer_status   varchar(32) default 'IN_USE'             not null comment '电脑状态(IDLE-闲置/IN_USE-在用/REPAIRING-维修中/SCRAPPED-报废)',
    remark            varchar(500)                             null comment '备注',
    create_by         varchar(64)                              null comment '创建人',
    create_time       datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by         varchar(64)                              null comment '更新人',
    update_time       datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name    varchar(64)                              null comment '更新人姓名快照',
    is_deleted        tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag       tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列(用于唯一索引过滤)',
    version           int         default 0                    not null comment '乐观锁版本号',
    constraint uk_computer_asset_active
        unique (asset_id, active_flag),
    constraint uk_computer_code_active
        unique (computer_code, active_flag)
)
    comment '电脑信息台账表' collate = utf8mb4_unicode_ci;

create index idx_computer_ip
    on asset_computer_info (ip_address);

create index idx_computer_org
    on asset_computer_info (company_id, factory_id);

create index idx_computer_status
    on asset_computer_info (computer_status);

create table asset_computer_repair_record
(
    id                 bigint                                      not null comment '主键ID'
        primary key,
    company_id         bigint         default 0                    not null comment '公司ID',
    factory_id         bigint         default 0                    not null comment '工厂ID',
    plant_code         varchar(32)    default ''                   not null comment '工厂编码',
    repair_no          varchar(64)                                 not null comment '维修单号',
    computer_id        bigint                                      not null comment '电脑台账ID(asset_computer_info.id)',
    asset_id           bigint                                      not null comment '关联统一资产主表ID(asset_info.id)',
    report_user_id     bigint                                      not null comment '报修人ID',
    report_date        datetime       default CURRENT_TIMESTAMP    not null comment '报修时间',
    fault_type         varchar(64)                                 null comment '故障类型(HARDWARE-硬件/SYSTEM-系统/NETWORK-网络/PERIPHERAL-外设)',
    fault_description  varchar(1000)                               not null comment '故障现象描述',
    fault_image        varchar(1000)                               null comment '故障现场图片URL(多张逗号分隔)',
    repair_method      varchar(1000)                               null comment '维修处理方案与过程',
    repair_user_id     bigint                                      null comment '维修工程师ID',
    repair_start_time  datetime                                    null comment '维修开始时间',
    repair_end_time    datetime                                    null comment '维修完成时间',
    repair_cost        decimal(12, 2) default 0.00                 null comment '维修费用(元)',
    replacement_parts  varchar(500)                                null comment '更换配件清单',
    repair_result      varchar(32)                                 null comment '维修结果(FIXED-已修复/UNREPAIRABLE-无法修复/OUTSOURCED-委外)',
    repair_status      varchar(32)    default 'PENDING'            not null comment '单据状态(PENDING-待处理/IN_PROGRESS-维修中/COMPLETED-已完工/ACCEPTED-已验收)',
    acceptance_user_id bigint                                      null comment '验收人ID',
    acceptance_time    datetime                                    null comment '验收时间',
    remark             varchar(500)                                null comment '备注',
    create_by          varchar(64)                                 null comment '创建人',
    create_time        datetime(3)    default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by          varchar(64)                                 null comment '更新人',
    update_time        datetime(3)    default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name     varchar(64)                                 null comment '更新人姓名快照',
    is_deleted         tinyint        default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag        tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version            int            default 0                    not null comment '乐观锁版本号',
    constraint uk_comp_repair_no_active
        unique (repair_no, active_flag)
)
    comment '电脑维修记录表' collate = utf8mb4_unicode_ci;

create index idx_comp_repair_computer
    on asset_computer_repair_record (computer_id);

create index idx_comp_repair_status
    on asset_computer_repair_record (repair_status, report_date);

create table asset_depreciation
(
    id                        bigint                           not null comment '主键（雪花ID）'
        primary key,
    company_id                bigint         default 1         not null comment '公司ID（V1固定1）',
    period_month              varchar(7)                       not null comment '计提期间（yyyy-MM）',
    batch_no                  varchar(64)                      not null comment '批次号（编码中心 ASSET_DEPRECIATION 发号）',
    asset_count               int            default 0         not null comment '计提资产数',
    asset_total               int            default 0         not null comment '本批应处理资产数（快照）',
    processed_count           int            default 0         not null comment '已处理数（分批进度）',
    last_asset_id             bigint                           null comment '处理进度游标（本页最后一个资产ID）',
    start_time                datetime(3)                      null comment '执行开始时间',
    finish_time               datetime(3)                      null comment '执行结束时间',
    cost_millis               bigint                           null comment '耗时（毫秒）',
    error_message             varchar(500)                     null comment '失败原因',
    reversal_of_id            bigint                           null comment '冲销批次指向被冲销批次',
    reversed_by_id            bigint                           null comment '被冲销批次回指冲销批次',
    total_depreciation_amount decimal(18, 2) default 0.00      not null comment '本期折旧合计',
    batch_status              varchar(20)    default 'RUNNING' not null comment '批次状态：字典 erp_asset_depreciation_status',
    batch_type                varchar(20)    default 'NORMAL'  not null comment '批次类型：字典 erp_asset_depreciation_batch_type',
    trigger_source            varchar(20)    default 'MANUAL'  not null comment '触发来源：MANUAL/SCHEDULED',
    job_id                    bigint                           null comment '触发它的 sys_job.job_id',
    create_by                 varchar(64)    default ''        null comment '创建者',
    create_time               datetime(3)                      null comment '创建时间',
    update_by                 varchar(64)    default ''        null comment '更新者',
    update_time               datetime(3)                      null comment '更新时间',
    remark                    varchar(500)                     null comment '备注',
    period_active_key         varchar(32) as (if(
            ((`batch_type` = _utf8mb4'NORMAL') and (`batch_status` in (_utf8mb4'RUNNING', _utf8mb4'POSTED'))),
            concat(`company_id`, _utf8mb4':', `period_month`), NULL)) stored comment '账期闸门（仅活着的正常批次有值）',
    constraint uk_dep_reversal_of
        unique (reversal_of_id),
    constraint uk_depreciation_active_period
        unique (period_active_key)
)
    comment '折旧批次' charset = utf8mb4;

create index idx_dep_batch_type_status
    on asset_depreciation (batch_type, batch_status);

create table asset_depreciation_detail
(
    id                        bigint                       not null comment '主键（雪花ID）'
        primary key,
    company_id                bigint      default 1        not null comment '公司ID（V1固定1）',
    depreciation_id           bigint                       not null comment '折旧批次ID（asset_depreciation.id）',
    period_month              varchar(7)                   not null comment '计提期间（yyyy-MM）',
    asset_id                  bigint                       not null comment '资产ID（asset_info.id）',
    asset_code                varchar(64)                  null comment '资产编号快照',
    asset_name                varchar(128)                 null comment '资产名称快照',
    original_value            decimal(18, 2)               null comment '原值快照',
    month_depreciation_amount decimal(18, 2)               null comment '本月折旧额',
    entry_type                varchar(20) default 'CHARGE' not null comment '分录类型：字典 erp_asset_depreciation_entry',
    reversal_of_detail_id     bigint                       null comment '冲销行指向被冲销的 CHARGE 行',
    accumulated_after         decimal(18, 2)               null comment '计提后累计折旧',
    net_value_after           decimal(18, 2)               null comment '计提后净值',
    create_by                 varchar(64) default ''       null comment '创建者',
    create_time               datetime(3)                  null comment '创建时间',
    update_by                 varchar(64) default ''       null comment '更新者',
    update_time               datetime(3)                  null comment '更新时间',
    remark                    varchar(500)                 null comment '备注',
    constraint uk_dep_detail_batch_asset
        unique (depreciation_id, asset_id)
)
    comment '折旧明细' charset = utf8mb4;

create index idx_dep_detail_batch_id
    on asset_depreciation_detail (depreciation_id);

create index idx_dep_detail_reversal_of
    on asset_depreciation_detail (reversal_of_detail_id);

create table asset_equipment_info
(
    id                  bigint                                   not null comment '主键ID'
        primary key,
    company_id          bigint      default 0                    not null comment '公司ID',
    factory_id          bigint      default 0                    not null comment '工厂ID',
    plant_code          varchar(32) default ''                   not null comment '工厂编码',
    asset_id            bigint                                   not null comment '关联统一资产主表ID(asset_info.id)',
    equipment_code      varchar(64)                              not null comment '生产设备编号',
    equipment_name      varchar(128)                             not null comment '生产设备名称',
    equipment_type      varchar(64)                              null comment '设备类别(CNC-加工中心/INJECTION-注塑机/STAMPING-冲压机/ASSEMBLY-装配线/TEST-检测设备)',
    equipment_model     varchar(128)                             null comment '设备规格型号',
    manufacturer        varchar(128)                             null comment '制造厂商',
    serial_number       varchar(128)                             null comment '出厂序列号(S/N)',
    workshop_id         bigint                                   null comment '所属车间ID',
    production_line_id  bigint                                   null comment '所属产线ID',
    workcenter_id       bigint                                   null comment '关联工作中心ID',
    rated_power         decimal(10, 2)                           null comment '额定功率(kW)',
    voltage_spec        varchar(64)                              null comment '电源电压规格(如 380V 3相)',
    capacity_spec       varchar(128)                             null comment '设计产能规格',
    key_parameters      json                                     null comment '关键工艺技术参数JSON',
    equipment_status    varchar(32) default 'RUNNING'            not null comment '设备运行状态(RUNNING-运行/IDLE-待机/MAINTENANCE-保养中/REPAIR-故障维修/SCRAPPED-报废)',
    commission_date     date                                     null comment '调试验收投产日期',
    responsible_user_id bigint                                   null comment '设备责任人ID',
    remark              varchar(500)                             null comment '备注',
    create_by           varchar(64)                              null comment '创建人',
    create_time         datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by           varchar(64)                              null comment '更新人',
    update_time         datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name      varchar(64)                              null comment '更新人姓名快照',
    is_deleted          tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag         tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version             int         default 0                    not null comment '乐观锁版本号',
    constraint uk_equip_asset_active
        unique (asset_id, active_flag),
    constraint uk_equip_code_active
        unique (equipment_code, active_flag)
)
    comment '生产设备扩展台账表' collate = utf8mb4_unicode_ci;

create index idx_equip_line
    on asset_equipment_info (workshop_id, production_line_id, workcenter_id);

create index idx_equip_org
    on asset_equipment_info (company_id, factory_id);

create table asset_equipment_inspection_binding
(
    id               bigint                                   not null comment '主键ID'
        primary key,
    company_id       bigint      default 0                    not null comment '公司ID',
    factory_id       bigint      default 0                    not null comment '工厂ID',
    plant_code       varchar(32) default ''                   not null comment '工厂编码',
    equipment_id     bigint                                   not null comment '生产设备ID(asset_equipment_info.id)',
    template_id      bigint                                   not null comment '点检模板ID(asset_inspection_template.id)',
    inspection_cycle varchar(32)                              null comment '执行周期(SHIFT-每班/DAILY-每日/WEEKLY-每周/MONTHLY-每月)',
    is_default       tinyint     default 0                    not null comment '是否默认点检模板(1-是, 0-否)',
    status           tinyint     default 1                    not null comment '状态(1-启用, 0-停用)',
    remark           varchar(500)                             null comment '备注',
    create_by        varchar(64)                              null comment '创建人',
    create_time      datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by        varchar(64)                              null comment '更新人',
    update_time      datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name   varchar(64)                              null comment '更新人姓名快照',
    is_deleted       tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag      tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version          int         default 0                    not null comment '乐观锁版本号'
)
    comment '生产设备点检模板绑定关系表' collate = utf8mb4_unicode_ci;

create index idx_equip_insp_bind_equip
    on asset_equipment_inspection_binding (equipment_id);

create index idx_equip_insp_bind_tpl
    on asset_equipment_inspection_binding (template_id);

create table asset_equipment_product_relation
(
    id                         bigint                                   not null comment '主键ID'
        primary key,
    company_id                 bigint      default 0                    not null comment '公司ID',
    factory_id                 bigint      default 0                    not null comment '工厂ID',
    plant_code                 varchar(32) default ''                   not null comment '工厂编码',
    equipment_id               bigint                                   not null comment '生产设备ID(asset_equipment_info.id)',
    product_id                 bigint                                   not null comment '产品/物料ID',
    product_code               varchar(64)                              null comment '产品/物料编码',
    product_name               varchar(128)                             null comment '产品/物料名称',
    process_id                 bigint                                   null comment '工序ID',
    process_code               varchar(64)                              null comment '工序编码',
    process_name               varchar(128)                             null comment '工序名称',
    standard_cycle_time        decimal(10, 2)                           null comment '标准单件节拍CT(秒)',
    standard_capacity_per_hour decimal(12, 2)                           null comment '标准小时产能UPH(件/小时)',
    mold_id                    bigint                                   null comment '配套模具ID(可选)',
    priority_level             int         default 10                   not null comment '排产优先级(数值越小优先级越高)',
    status                     tinyint     default 1                    not null comment '状态(1-启用, 0-停用)',
    remark                     varchar(500)                             null comment '备注',
    create_by                  varchar(64)                              null comment '创建人',
    create_time                datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by                  varchar(64)                              null comment '更新人',
    update_time                datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name             varchar(64)                              null comment '更新人姓名快照',
    is_deleted                 tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag                tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version                    int         default 0                    not null comment '乐观锁版本号'
)
    comment '生产设备与产品工艺产能映射表' collate = utf8mb4_unicode_ci;

create index idx_equip_prod_equip
    on asset_equipment_product_relation (equipment_id);

create index idx_equip_prod_product
    on asset_equipment_product_relation (product_id, process_id);

create table asset_info
(
    id                       bigint                                 not null comment '主键（雪花ID）'
        primary key,
    company_id               bigint         default 1               not null comment '公司ID（V1固定1）',
    asset_code               varchar(64)                            not null comment '资产编号',
    asset_name               varchar(128)                           not null comment '资产名称',
    asset_category           varchar(32)                            not null comment '资产大类：字典 erp_asset_category',
    category_id              bigint                                 null comment '资产分类ID（末级）',
    category_code            varchar(50)                            null comment '建档时分类编码快照',
    category_name            varchar(100)                           null comment '建档时分类名称快照',
    spec_model               varchar(128)                           null comment '规格型号',
    serial_no                varchar(64)                            null comment '序列号',
    brand                    varchar(64)                            null comment '品牌',
    unit                     varchar(20)    default '台'            not null comment '计量单位',
    purchase_date            date                                   null comment '购置日期',
    enable_date              date                                   null comment '启用日期',
    acquisition_type         varchar(20)                            not null comment '取得方式：字典 erp_asset_source_type（内购/外购/投入）',
    original_value           decimal(18, 2) default 0.00            not null comment '原值',
    residual_rate            decimal(5, 2)  default 5.00            not null comment '预计净残值率(%)',
    residual_value           decimal(18, 2) default 0.00            not null comment '预计净残值',
    accumulated_depreciation decimal(18, 2) default 0.00            not null comment '累计折旧',
    net_value                decimal(18, 2) default 0.00            not null comment '净值',
    useful_life_months       int            default 60              not null comment '使用寿命(月)',
    depreciation_method      varchar(32)    default 'STRAIGHT_LINE' not null comment '折旧方法：字典 erp_asset_depreciation_method',
    depreciation_start_rule  varchar(30)                            null comment '实际折旧起算规则',
    depreciation_start_date  date                                   null comment '实际折旧开始日期',
    dept_id                  bigint                                 null comment '使用部门ID',
    dept_name                varchar(64)                            null comment '使用部门快照',
    custodian_id             bigint                                 null comment '保管人ID',
    custodian_name           varchar(64)                            null comment '保管人快照',
    site_id                  bigint                                 null comment '存放地点ID（site.id）',
    site_name                varchar(255)                           null comment '存放地点全路径快照（site 名称按层级拼接）',
    asset_status             varchar(20)    default 'IDLE'          not null comment '状态：字典 erp_asset_status',
    update_by_name           varchar(64)    default ''              null comment '更新人姓名快照',
    del_flag                 char           default '0'             not null comment '删除标志（0存在 2删除）',
    create_by                varchar(64)    default ''              null comment '创建者',
    create_time              datetime(3)                            null comment '创建时间',
    update_by                varchar(64)    default ''              null comment '更新者',
    update_time              datetime(3)                            null comment '更新时间',
    remark                   varchar(500)                           null comment '备注',
    constraint uk_asset_code
        unique (company_id, asset_code)
)
    comment '资产主表' charset = utf8mb4;

create index idx_asset_category_status
    on asset_info (company_id, asset_category, asset_status);

create index idx_asset_custodian
    on asset_info (company_id, custodian_id);

create index idx_asset_info_category
    on asset_info (category_id);

create index idx_asset_site
    on asset_info (company_id, site_id);

create table asset_inspection_item
(
    id             bigint                                   not null comment '主键ID'
        primary key,
    company_id     bigint      default 0                    not null comment '公司ID',
    factory_id     bigint      default 0                    not null comment '工厂ID',
    plant_code     varchar(32) default ''                   not null comment '工厂编码',
    item_code      varchar(64)                              not null comment '点检项目编码',
    item_name      varchar(128)                             not null comment '点检项目名称',
    item_category  varchar(64)                              null comment '项目分类(APPEARANCE-外观/ELECTRICAL-电气/TEMPERATURE-温湿度/NETWORK-网络/SAFETY-安全)',
    check_method   varchar(64)                              not null comment '检查方式(VISUAL-目视/INSTRUMENT-仪表测量/SYSTEM_CMD-系统指令/MANUAL_TEST-手动测试)',
    standard_value varchar(255)                             null comment '标准值/合格判定描述',
    min_value      decimal(14, 4)                           null comment '数值下限(定量检查用)',
    max_value      decimal(14, 4)                           null comment '数值上限(定量检查用)',
    unit           varchar(32)                              null comment '计量单位(如 ℃, V, A, %)',
    required       tinyint     default 1                    not null comment '是否默认必检(1-是, 0-否)',
    status         tinyint     default 1                    not null comment '状态(1-启用, 0-停用)',
    remark         varchar(500)                             null comment '备注',
    create_by      varchar(64)                              null comment '创建人',
    create_time    datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by      varchar(64)                              null comment '更新人',
    update_time    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name varchar(64)                              null comment '更新人姓名快照',
    is_deleted     tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version        int         default 0                    not null comment '乐观锁版本号',
    constraint uk_insp_item_code_active
        unique (item_code, active_flag)
)
    comment '点检标准项目库表' collate = utf8mb4_unicode_ci;

create index idx_insp_item_org
    on asset_inspection_item (company_id, factory_id);

create table asset_inspection_record
(
    id                bigint                                   not null comment '主键ID'
        primary key,
    company_id        bigint      default 0                    not null comment '公司ID',
    factory_id        bigint      default 0                    not null comment '工厂ID',
    plant_code        varchar(32) default ''                   not null comment '工厂编码',
    inspection_no     varchar(64)                              not null comment '点检单号',
    business_type     varchar(32)                              not null comment '点检业务类型(EQUIPMENT/SERVER/COMPUTER/SURVEILLANCE)',
    business_id       bigint                                   not null comment '业务扩展台账ID(如设备/服务器/电脑/监控ID)',
    asset_id          bigint                                   null comment '关联统一资产主表ID(asset_info.id)',
    template_id       bigint                                   not null comment '使用的点检模板ID(asset_inspection_template.id)',
    template_version  int         default 1                    not null comment '点检时模板版本号快照',
    inspection_date   datetime    default CURRENT_TIMESTAMP    not null comment '点检执行时间',
    inspector_id      bigint                                   not null comment '点检执行人ID',
    inspection_status varchar(32) default 'DRAFT'              not null comment '点检单状态(DRAFT-草稿/SUBMITTED-已提交/CONFIRMED-已复核)',
    abnormal_count    int         default 0                    not null comment '异常项数量',
    inspection_result varchar(32) default 'PASS'               not null comment '整单点检结论(PASS-正常/ABNORMAL-存在异常)',
    remark            varchar(500)                             null comment '总结备注',
    submitted_at      datetime                                 null comment '提交时间',
    create_by         varchar(64)                              null comment '创建人',
    create_time       datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by         varchar(64)                              null comment '更新人',
    update_time       datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name    varchar(64)                              null comment '更新人姓名快照',
    is_deleted        tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag       tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version           int         default 0                    not null comment '乐观锁版本号',
    constraint uk_insp_rec_no_active
        unique (inspection_no, active_flag)
)
    comment '点检执行记录主表' collate = utf8mb4_unicode_ci;

create index idx_insp_rec_biz
    on asset_inspection_record (business_type, business_id);

create index idx_insp_rec_date
    on asset_inspection_record (inspection_date);

create table asset_inspection_record_detail
(
    id                   bigint                                   not null comment '主键ID'
        primary key,
    company_id           bigint      default 0                    not null comment '公司ID',
    factory_id           bigint      default 0                    not null comment '工厂ID',
    plant_code           varchar(32) default ''                   not null comment '工厂编码',
    record_id            bigint                                   not null comment '点检记录主表ID(asset_inspection_record.id)',
    item_id              bigint                                   null comment '点检项目ID快照',
    item_code            varchar(64)                              null comment '点检项目编码快照',
    item_name            varchar(128)                             not null comment '点检项目名称快照',
    check_method         varchar(64)                              not null comment '检查方式快照',
    standard_value       varchar(255)                             null comment '标准值快照',
    actual_value         varchar(255)                             null comment '实际检查结果/测量值',
    result               varchar(32) default 'PASS'               not null comment '单项结论(PASS-正常/ABNORMAL-异常/NA-不适用)',
    abnormal_description varchar(500)                             null comment '异常情况描述',
    attachment_ids       varchar(500)                             null comment '现场照片/附件ID列表(逗号分隔)',
    remark               varchar(500)                             null comment '备注',
    create_by            varchar(64)                              null comment '创建人',
    create_time          datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by            varchar(64)                              null comment '更新人',
    update_time          datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name       varchar(64)                              null comment '更新人姓名快照',
    is_deleted           tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag          tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version              int         default 0                    not null comment '乐观锁版本号'
)
    comment '点检执行记录明细表' collate = utf8mb4_unicode_ci;

create index idx_insp_det_record
    on asset_inspection_record_detail (record_id);

create table asset_inspection_template
(
    id               bigint                                   not null comment '主键ID'
        primary key,
    company_id       bigint      default 0                    not null comment '公司ID',
    factory_id       bigint      default 0                    not null comment '工厂ID',
    plant_code       varchar(32) default ''                   not null comment '工厂编码',
    template_code    varchar(64)                              not null comment '点检模板编码',
    template_name    varchar(128)                             not null comment '点检模板名称',
    business_type    varchar(32)                              not null comment '适用业务类型(EQUIPMENT-生产设备/SERVER-服务器/COMPUTER-电脑/SURVEILLANCE-监控)',
    inspection_type  varchar(32)                              not null comment '点检类型(DAILY-日常点检/WEEKLY-周检/MONTHLY-月检/SPECIAL-专项点检)',
    template_version int         default 1                    not null comment '模板业务版本号',
    description      varchar(500)                             null comment '模板适用范围与说明',
    status           varchar(32) default 'ACTIVE'             not null comment '模板状态(DRAFT-草稿/ACTIVE-启用/DISABLED-停用)',
    remark           varchar(500)                             null comment '备注',
    create_by        varchar(64)                              null comment '创建人',
    create_time      datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by        varchar(64)                              null comment '更新人',
    update_time      datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name   varchar(64)                              null comment '更新人姓名快照',
    is_deleted       tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag      tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version          int         default 0                    not null comment '乐观锁版本号',
    constraint uk_insp_tpl_code_active
        unique (template_code, active_flag)
)
    comment '点检模板主表' collate = utf8mb4_unicode_ci;

create index idx_insp_tpl_type
    on asset_inspection_template (business_type, inspection_type);

create table asset_inspection_template_item
(
    id             bigint                                   not null comment '主键ID'
        primary key,
    company_id     bigint      default 0                    not null comment '公司ID',
    factory_id     bigint      default 0                    not null comment '工厂ID',
    plant_code     varchar(32) default ''                   not null comment '工厂编码',
    template_id    bigint                                   not null comment '点检模板ID(asset_inspection_template.id)',
    item_id        bigint                                   not null comment '点检项目ID(asset_inspection_item.id)',
    sort_order     int         default 1                    not null comment '展示排序号',
    required       tinyint     default 1                    not null comment '模板内是否必检(1-是, 0-否)',
    standard_value varchar(255)                             null comment '模板覆盖标准值(为空则继承项目库标准)',
    min_value      decimal(14, 4)                           null comment '模板覆盖数值下限',
    max_value      decimal(14, 4)                           null comment '模板覆盖数值上限',
    remark         varchar(500)                             null comment '备注',
    create_by      varchar(64)                              null comment '创建人',
    create_time    datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by      varchar(64)                              null comment '更新人',
    update_time    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name varchar(64)                              null comment '更新人姓名快照',
    is_deleted     tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version        int         default 0                    not null comment '乐观锁版本号'
)
    comment '点检模板明细关联表' collate = utf8mb4_unicode_ci;

create index idx_insp_tpl_item_item
    on asset_inspection_template_item (item_id);

create index idx_insp_tpl_item_tpl
    on asset_inspection_template_item (template_id, sort_order);

create table asset_place_bak_20261203
(
    id             bigint                                  not null comment '主键（雪花ID）',
    company_id     bigint                      default 1   not null comment '公司ID（V1固定1）',
    parent_id      bigint                      default 0   not null comment '上级区域ID（0=根）',
    place_code     varchar(64) charset utf8mb4             not null comment '区域编码',
    place_name     varchar(128) charset utf8mb4            not null comment '区域名称',
    full_path_name varchar(255) charset utf8mb4            not null comment '全路径名称（父路径/名称）',
    sort_order     int                         default 0   not null comment '同级排序',
    del_flag       char charset utf8mb4        default '0' not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64) charset utf8mb4 default ''  null comment '创建者',
    create_time    datetime(3)                             null comment '创建时间',
    update_by      varchar(64) charset utf8mb4 default ''  null comment '更新者',
    update_time    datetime(3)                             null comment '更新时间',
    remark         varchar(500) charset utf8mb4            null comment '备注'
);

create table asset_purchase_relation
(
    id                   bigint                 not null comment '主键（雪花ID）'
        primary key,
    company_id           bigint      default 1  not null comment '公司ID（V1固定1）',
    asset_id             bigint                 not null comment '资产ID（asset_info.id）',
    purchase_order_id    bigint                 null comment '采购订单ID（快照，不建外键）',
    purchase_order_no    varchar(64)            null comment '采购订单号快照',
    receipt_id           bigint                 null comment '采购收货单ID（快照）',
    receipt_no           varchar(64)            null comment '采购收货单号快照',
    receipt_item_id      bigint                 null comment '收货明细行ID',
    capitalization_id    bigint                 null comment '待转固池行ID',
    supplier_id          bigint                 null comment '供应商ID（快照）',
    supplier_name        varchar(128)           null comment '供应商名称快照',
    warranty_expire_date date                   null comment '质保到期日',
    unit_price           decimal(18, 4)         null comment '来源单价（= 资产原值口径）',
    create_by            varchar(64) default '' null comment '创建者',
    create_time          datetime(3)            null comment '创建时间',
    update_by            varchar(64) default '' null comment '更新者',
    update_time          datetime(3)            null comment '更新时间',
    remark               varchar(500)           null comment '备注',
    constraint uk_asset_purchase_asset
        unique (company_id, asset_id)
)
    comment '资产采购关联' charset = utf8mb4;

create index idx_apr_capitalization
    on asset_purchase_relation (capitalization_id);

create index idx_apr_receipt_item
    on asset_purchase_relation (receipt_item_id);

create table asset_repair_part
(
    id            bigint                        not null comment '主键（雪花ID）'
        primary key,
    company_id    bigint         default 1      not null comment '公司ID（V1固定1）',
    repair_id     bigint                        not null comment '维修工单ID（asset_repair_record.id）',
    asset_id      bigint                        not null comment '资产ID（asset_info.id），冗余用于按设备聚合备件成本',
    line_no       int                           not null comment '工单内备件行号（10/20/30…，不与 inv_issue_item.line_no 对齐）',
    material_id   bigint                        not null comment '物料ID（material.id）',
    material_code varchar(64)                   null comment '物料编码快照',
    material_name varchar(128)                  null comment '物料名称快照',
    spec_model    varchar(255)                  null comment '规格型号快照',
    unit_id       bigint                        null comment '基本单位ID',
    unit_name     varchar(32)                   null comment '基本单位名',
    plan_qty      decimal(18, 4) default 0.0000 not null comment '计划领用量',
    issue_id      bigint                        null comment '该行归属的出库单ID（可多张：已过账的锁定、新行进新草稿）',
    create_by     varchar(64)    default ''     null comment '创建者',
    create_time   datetime(3)                   null comment '创建时间',
    update_by     varchar(64)    default ''     null comment '更新者',
    update_time   datetime(3)                   null comment '更新时间',
    remark        varchar(500)                  null comment '备注',
    constraint uk_repair_part_line
        unique (repair_id, line_no)
)
    comment '维修工单备件行（不存数量与成本，查询时 join 出库明细）' charset = utf8mb4;

create index idx_repair_part_asset
    on asset_repair_part (asset_id);

create index idx_repair_part_issue
    on asset_repair_part (issue_id);

create table asset_repair_record
(
    id                 bigint                           not null comment '主键（雪花ID）'
        primary key,
    company_id         bigint         default 1         not null comment '公司ID（V1固定1）',
    repair_no          varchar(64)                      not null comment '维修单号（编码中心 ASSET_REPAIR 发号）',
    asset_id           bigint                           not null comment '资产ID（asset_info.id）',
    asset_code         varchar(64)                      null comment '资产编号快照',
    asset_name         varchar(128)                     null comment '资产名称快照',
    source_type        varchar(20)    default 'MANUAL'  not null comment '来源：字典 erp_asset_repair_source',
    source_id          bigint                           null comment '来源单据ID（点检记录ID）',
    fault_type         varchar(64)                      null comment '故障类型(字典erp_eam_fault_type)',
    fault_desc         varchar(500)                     not null comment '故障描述',
    repair_status      varchar(20)    default 'PENDING' not null comment '维修状态：字典 erp_asset_repair_status',
    repair_person_name varchar(64)                      null comment '维修人姓名',
    repair_cost        decimal(18, 2) default 0.00      not null comment '维修费用',
    other_cost         decimal(18, 2) default 0.00      not null comment '人工/外包等非备件费用',
    solution_desc      varchar(500)                     null comment '处理方案',
    completed_time     datetime(3)                      null comment '完结时间',
    update_by_name     varchar(64)    default ''        null comment '更新人姓名快照',
    create_by          varchar(64)    default ''        null comment '创建者',
    create_time        datetime(3)                      null comment '创建时间',
    update_by          varchar(64)    default ''        null comment '更新者',
    update_time        datetime(3)                      null comment '更新时间',
    remark             varchar(500)                     null comment '备注',
    start_time         datetime(3)                      null comment '开始维修时间',
    downtime_minutes   int            default 0         not null comment '停机分钟(finish_time-start_time)',
    constraint uk_asset_repair_no
        unique (company_id, repair_no)
)
    comment '维修工单' charset = utf8mb4;

create index idx_repair_asset_status
    on asset_repair_record (asset_id, repair_status);

create table asset_scrap_record
(
    id                 bigint                           not null comment '主键（雪花ID）'
        primary key,
    company_id         bigint         default 1         not null comment '公司ID（V1固定1）',
    scrap_no           varchar(64)                      not null comment '报废单号（编码中心 ASSET_SCRAP 发号）',
    asset_id           bigint                           not null comment '资产ID（asset_info.id）',
    asset_code         varchar(64)                      null comment '资产编号快照',
    asset_name         varchar(128)                     null comment '资产名称快照',
    scrap_date         date                             not null comment '报废日期',
    scrap_reason       varchar(500)                     not null comment '报废原因',
    net_value_at_scrap decimal(18, 2) default 0.00      not null comment '报废时净值快照',
    salvage_income     decimal(18, 2) default 0.00      not null comment '残值收入',
    disposal_site_id   bigint                           null comment '处置去向地点ID（site.id）',
    disposal_site_name varchar(255)                     null comment '处置去向全路径快照',
    approval_status    varchar(20)    default 'PENDING' not null comment '审批状态：字典 erp_asset_scrap_approval',
    create_by          varchar(64)    default ''        null comment '创建者',
    create_time        datetime(3)                      null comment '创建时间',
    update_by          varchar(64)    default ''        null comment '更新者',
    update_time        datetime(3)                      null comment '更新时间',
    remark             varchar(500)                     null comment '备注',
    constraint uk_asset_scrap_no
        unique (company_id, scrap_no),
    constraint uk_scrap_asset_id
        unique (asset_id)
)
    comment '报废记录' charset = utf8mb4;

create index idx_scrap_disposal_site
    on asset_scrap_record (disposal_site_id);

create table asset_server_config_history
(
    id             bigint                                   not null comment '主键ID'
        primary key,
    company_id     bigint      default 0                    not null comment '公司ID',
    factory_id     bigint      default 0                    not null comment '工厂ID',
    plant_code     varchar(32) default ''                   not null comment '工厂编码',
    server_id      bigint                                   not null comment '服务器ID(asset_server_info.id)',
    change_time    datetime    default CURRENT_TIMESTAMP    not null comment '变更时间',
    before_config  json                                     null comment '变更前配置JSON快照',
    after_config   json                                     not null comment '变更后配置JSON快照',
    change_reason  varchar(255)                             null comment '变更原因说明',
    operator_id    bigint                                   null comment '变更操作人ID',
    remark         varchar(500)                             null comment '备注',
    create_by      varchar(64)                              null comment '创建人',
    create_time    datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by      varchar(64)                              null comment '更新人',
    update_time    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name varchar(64)                              null comment '更新人姓名快照',
    is_deleted     tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version        int         default 0                    not null comment '乐观锁版本号'
)
    comment '服务器配置变更历史表' collate = utf8mb4_unicode_ci;

create index idx_srv_hist_server
    on asset_server_config_history (server_id, change_time);

create table asset_server_disk
(
    id             bigint                                   not null comment '主键ID'
        primary key,
    company_id     bigint      default 0                    not null comment '公司ID',
    factory_id     bigint      default 0                    not null comment '工厂ID',
    plant_code     varchar(32) default ''                   not null comment '工厂编码',
    server_id      bigint                                   not null comment '所属服务器ID(asset_server_info.id)',
    disk_name      varchar(64)                              not null comment '磁盘名称/盘符(如 /dev/sda, /dev/nvme0n1, D:)',
    disk_type      varchar(32)                              null comment '介质类型(NVME/SSD/SAS/SATA)',
    capacity_gb    decimal(12, 2)                           null comment '容量(GB)',
    raid_level     varchar(32)                              null comment 'RAID级别(RAID0/RAID1/RAID5/RAID10/NONE)',
    mount_point    varchar(128)                             null comment '挂载点路径(如 /data)',
    remark         varchar(500)                             null comment '备注',
    create_by      varchar(64)                              null comment '创建人',
    create_time    datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by      varchar(64)                              null comment '更新人',
    update_time    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name varchar(64)                              null comment '更新人姓名快照',
    is_deleted     tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version        int         default 0                    not null comment '乐观锁版本号'
)
    comment '服务器磁盘明细子表' collate = utf8mb4_unicode_ci;

create index idx_srv_disk_server
    on asset_server_disk (server_id);

create table asset_server_info
(
    id                bigint                                   not null comment '主键ID'
        primary key,
    company_id        bigint      default 0                    not null comment '公司ID',
    factory_id        bigint      default 0                    not null comment '工厂ID',
    plant_code        varchar(32) default ''                   not null comment '工厂编码',
    asset_id          bigint                                   not null comment '关联统一资产主表ID(asset_info.id)',
    server_code       varchar(64)                              not null comment '服务器编号',
    server_name       varchar(128)                             not null comment '服务器名称',
    server_type       varchar(32)                              not null comment '服务器类型(PHYSICAL-物理机/VM-虚拟机/CLOUD-云服务器/BLADE-刀片机)',
    manufacturer      varchar(64)                              null comment '厂商(Dell/HPE/Huawei/Inspur等)',
    server_model      varchar(128)                             null comment '服务器型号',
    cpu_model         varchar(128)                             null comment 'CPU型号',
    cpu_cores         int                                      null comment 'CPU总核数',
    memory_size       varchar(64)                              null comment '总内存容量(如 128GB ECC)',
    disk_config       varchar(255)                             null comment '磁盘阵列与总容量摘要',
    operating_system  varchar(128)                             null comment '操作系统(如 Rocky Linux 9.4 / Windows Server 2022)',
    ip_address        varchar(64)                              null comment '主业务IP地址',
    management_ip     varchar(64)                              null comment '带外管理IP(iDRAC/iLO/BMC)',
    hostname          varchar(128)                             null comment '操作系统主机名',
    rack_location     varchar(128)                             null comment '机房与机柜U位(如 A机房-03柜-U12)',
    server_purpose    varchar(255)                             null comment '服务器用途说明',
    service_status    varchar(32) default 'RUNNING'            not null comment '运行状态(RUNNING-运行中/STANDBY-备用/MAINTENANCE-维护中/OFFLINE-已下线)',
    online_date       date                                     null comment '上线投运日期',
    warranty_end_date date                                     null comment '原厂维保到期日期',
    remark            varchar(500)                             null comment '备注',
    create_by         varchar(64)                              null comment '创建人',
    create_time       datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by         varchar(64)                              null comment '更新人',
    update_time       datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name    varchar(64)                              null comment '更新人姓名快照',
    is_deleted        tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag       tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version           int         default 0                    not null comment '乐观锁版本号',
    constraint uk_server_asset_active
        unique (asset_id, active_flag),
    constraint uk_server_code_active
        unique (server_code, active_flag)
)
    comment '服务器信息主表' collate = utf8mb4_unicode_ci;

create index idx_server_ip
    on asset_server_info (ip_address);

create index idx_server_org
    on asset_server_info (company_id, factory_id);

create index idx_server_status
    on asset_server_info (service_status);

create table asset_server_network
(
    id             bigint                                   not null comment '主键ID'
        primary key,
    company_id     bigint      default 0                    not null comment '公司ID',
    factory_id     bigint      default 0                    not null comment '工厂ID',
    plant_code     varchar(32) default ''                   not null comment '工厂编码',
    server_id      bigint                                   not null comment '所属服务器ID(asset_server_info.id)',
    nic_name       varchar(64)                              null comment '网卡名称(如 eth0, ens192, bond0)',
    ip_address     varchar(64)                              not null comment '网卡IP地址',
    subnet_mask    varchar(64)                              null comment '子网掩码',
    gateway        varchar(64)                              null comment '默认网关',
    mac_address    varchar(64)                              null comment 'MAC地址',
    vlan_id        int                                      null comment 'VLAN ID',
    purpose        varchar(64)                              null comment '网络用途(BUSINESS-业务网/STORAGE-存储网/HEARTBEAT-心跳网/MGMT-管理网)',
    remark         varchar(500)                             null comment '备注',
    create_by      varchar(64)                              null comment '创建人',
    create_time    datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by      varchar(64)                              null comment '更新人',
    update_time    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name varchar(64)                              null comment '更新人姓名快照',
    is_deleted     tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version        int         default 0                    not null comment '乐观锁版本号'
)
    comment '服务器网卡明细子表' collate = utf8mb4_unicode_ci;

create index idx_srv_net_ip
    on asset_server_network (ip_address);

create index idx_srv_net_server
    on asset_server_network (server_id);

create table asset_server_service
(
    id                  bigint                                   not null comment '主键ID'
        primary key,
    company_id          bigint      default 0                    not null comment '公司ID',
    factory_id          bigint      default 0                    not null comment '工厂ID',
    plant_code          varchar(32) default ''                   not null comment '工厂编码',
    server_id           bigint                                   not null comment '所属服务器ID(asset_server_info.id)',
    service_name        varchar(128)                             not null comment '服务/中间件名称(如 MySQL 8.0 / Redis / bory-admin)',
    service_code        varchar(64)                              null comment '服务标识编码',
    port                int                                      null comment '监听端口号',
    environment         varchar(32)                              null comment '部署环境(PROD-生产/STAGING-预发/TEST-测试/DEV-开发)',
    service_status      varchar(32) default 'RUNNING'            null comment '服务状态(RUNNING-运行中/STOPPED-已停止)',
    owner_department_id bigint                                   null comment '负责部门ID',
    remark              varchar(500)                             null comment '备注',
    create_by           varchar(64)                              null comment '创建人',
    create_time         datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by           varchar(64)                              null comment '更新人',
    update_time         datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name      varchar(64)                              null comment '更新人姓名快照',
    is_deleted          tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag         tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version             int         default 0                    not null comment '乐观锁版本号'
)
    comment '服务器部署服务明细子表' collate = utf8mb4_unicode_ci;

create index idx_srv_svc_server
    on asset_server_service (server_id);

create table asset_surveillance_device
(
    id                    bigint                                   not null comment '主键ID'
        primary key,
    company_id            bigint      default 0                    not null comment '公司ID',
    factory_id            bigint      default 0                    not null comment '工厂ID',
    plant_code            varchar(32) default ''                   not null comment '工厂编码',
    asset_id              bigint                                   null comment '关联统一资产主表ID(asset_info.id, 允许为空)',
    device_code           varchar(64)                              not null comment '监控设备编号',
    device_name           varchar(128)                             not null comment '监控设备名称',
    device_type           varchar(32)                              not null comment '设备类型(NVR-网络录像机/DVR-硬盘录像机/MATRIX-视频矩阵/PLATFORM-流媒体服务器)',
    brand                 varchar(64)                              null comment '品牌(海康威视/大华/宇视等)',
    model                 varchar(128)                             null comment '设备型号',
    ip_address            varchar(64)                              null comment 'IP地址',
    port                  int                                      null comment '服务端口号',
    channel_count         int                                      null comment '支持最大通道数',
    storage_capacity      varchar(64)                              null comment '存储总容量(如 32TB)',
    installation_location varchar(128)                             null comment '安装位置',
    device_status         varchar(32) default 'ONLINE'             not null comment '设备状态(ONLINE-在线/OFFLINE-离线/FAULT-故障/SCRAPPED-报废)',
    remark                varchar(500)                             null comment '备注',
    create_by             varchar(64)                              null comment '创建人',
    create_time           datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by             varchar(64)                              null comment '更新人',
    update_time           datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name        varchar(64)                              null comment '更新人姓名快照',
    is_deleted            tinyint     default 0                    not null comment '逻辑删除标志(0-正常, 1-已删除)',
    active_flag           tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version               int         default 0                    not null comment '乐观锁版本号',
    constraint uk_surv_dev_asset_active
        unique (asset_id, active_flag),
    constraint uk_surv_dev_code_active
        unique (device_code, active_flag)
)
    comment '监控主机(NVR/DVR)台账表' collate = utf8mb4_unicode_ci;

create index idx_surv_dev_org
    on asset_surveillance_device (company_id, factory_id);

create table auth_corp
(
    id          bigint           not null comment '主键（雪花ID，ApCorp.id）'
        primary key,
    corp_name   varchar(128)     not null comment '公司名称',
    corp_id     varchar(64)      null comment '三方平台企业标识（授权码入参，ApServiceImpl.getApiCode）',
    base_url    varchar(255)     null comment 'API基础地址，与 ap_definition.api_url 拼接成完整请求地址',
    api_type    varchar(32)      null comment '接口类型：WECHAT-微信 DINGTALK-钉钉 WEAVER-泛微',
    deleted     bigint default 0 not null comment '逻辑删除：0-正常 1-已删除（@TableLogic(0,1)）',
    create_by   bigint           null comment '创建人用户ID（SecurityUtils.getUserId()）',
    create_time datetime         null comment '创建时间',
    update_by   bigint           null comment '更新人用户ID',
    update_time datetime         null comment '更新时间'
)
    comment '接入公司/组织，接口层级顶层';

create index idx_corp_corp_id
    on auth_corp (corp_id);

create table auth_dashboard
(
    id             bigint                                   not null comment '主键（雪花ID）'
        primary key,
    company_id     bigint      default 0                    not null comment '公司ID：法人主体维度',
    factory_id     bigint      default 0                    not null comment '工厂ID：业务数据的归属维度',
    plant_code     varchar(16) default ''                   not null comment '工厂编码：报表与对账快照，不参与关联',
    code           varchar(64)                              not null comment '看板编码（人工登记，服务层判重）',
    name           varchar(64)                              not null comment '看板名称',
    ip_address     varchar(64) default ''                   not null comment '绑定终端IP（可空串，登记期后补）',
    mac_address    varchar(32) default ''                   not null comment '绑定终端MAC（可空串，同上）',
    first_link_url varchar(500)                             not null comment '首次链接地址（大屏打开的URL）',
    status         char        default '0'                  not null comment '状态：0=正常 1=停用',
    sort_order     int         default 0                    not null comment '显示顺序',
    remark         varchar(500)                             null comment '备注',
    create_by      bigint                                   null comment '创建人ID',
    create_name    varchar(64)                              null comment '创建人姓名（快照）',
    create_time    datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by      bigint                                   null comment '更新人ID',
    update_name    varchar(64)                              null comment '更新人姓名（快照）',
    update_time    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    is_deleted     tinyint     default 0                    not null comment '软删除：0=有效，1=已删除',
    active_flag    tinyint as (if((`is_deleted` = 0), 1, NULL)) stored comment '活行标记，仅供活行唯一约束使用',
    version        int         default 0                    not null comment '乐观锁版本号',
    constraint uk_auth_dashboard_code
        unique (code, active_flag)
)
    comment '看板登记';

create index idx_auth_dashboard_status
    on auth_dashboard (status);

create table auth_definition
(
    id             bigint                    not null comment '主键（雪花ID，ApDefinition.id）'
        primary key,
    api_name       varchar(128)              not null comment '接口名称',
    app_id         bigint                    not null comment '所属应用ID，关联 ap_app.id',
    api_url        varchar(255)              null comment '接口相对路径，拼接在 ap_corp.base_url 之后',
    request_method varchar(16) default 'GET' not null comment '请求方式：GET/POST/PUT/DELETE',
    status         varchar(2)  default 'Y'   not null comment '是否启用：Y-启用 N-停用（dict sys_yes_no）',
    deleted        bigint      default 0     not null comment '逻辑删除：0-正常 1-已删除（@TableLogic(0,1)）',
    create_by      bigint                    null comment '创建人用户ID',
    create_time    datetime                  null comment '创建时间',
    update_by      bigint                    null comment '更新人用户ID',
    update_time    datetime                  null comment '更新时间',
    constraint uk_definition_app_id_api_name
        unique (app_id, api_name, deleted)
)
    comment '接口定义，归属应用，下挂接口参数；新增前按 (app_id,api_name) 物理清除软删同名行以让唯一键';

create table auth_info
(
    id             bigint           not null comment '主键（雪花ID，ApApp.id）'
        primary key,
    app_name       varchar(128)     not null comment '应用名称',
    app_key        varchar(64)      null comment '应用Key，换取访问令牌入参',
    app_secret     varchar(255)     null comment '应用Secret，与 app_key 配对',
    secret_version bigint default 0 not null comment '密钥版本号，用于密钥轮换',
    encrypt_type   varchar(16)      null comment '加密方式：NO-不加密 AES RSA',
    auth_config    varchar(1000)    null comment '扩展认证配置，JSON 文本',
    corp_id        bigint           null comment '所属公司ID，关联 ap_corp.id',
    remark         varchar(500)     null comment '备注（继承 BaseEntity.remark）',
    deleted        bigint default 0 not null comment '逻辑删除：0-正常 1-已删除（@TableLogic(0,1)）',
    create_by      varchar(64)      null comment '创建人用户名（BaseEntity.createBy 是 String，Service 写 getUsername()）',
    create_time    datetime         null comment '创建时间',
    update_by      varchar(64)      null comment '更新人用户名',
    update_time    datetime         null comment '更新时间'
)
    comment '应用信息，归属公司，持有认证密钥；无 gmt_create/gmt_modified（实体 excludeProperty 排掉）';

create index idx_app_app_key
    on auth_info (app_key);

create index idx_app_corp_id
    on auth_info (corp_id);

create table auth_param
(
    id             bigint                   not null comment '主键（雪花ID，ApParam.id）'
        primary key,
    api_id         bigint                   not null comment '接口定义ID，关联 ap_definition.id',
    param_name     varchar(128)             not null comment '参数名称',
    param_location varchar(16)              null comment '参数位置：HEADER/QUERY/BODY/FORM_DATA/PATH',
    default_value  varchar(500) default ''  not null comment '参数默认值（实体 Java 默认 ""）',
    param_type     varchar(16)  default ''  not null comment '参数类型：STRING/INT/LONG/DOUBLE/BOOLEAN/JSON（实体 Java 默认 ""）',
    sort_order     bigint       default 0   not null comment '排序号，升序展示（实体 Java 默认 0）',
    required       varchar(2)   default 'N' not null comment '是否必填：Y/N（实体 Java 默认 "0"，与 UI 的 Y/N 不一致，待代码收敛）',
    deleted        bigint       default 0   not null comment '逻辑删除：0-正常 1-已删除（更新接口走先物理删后批量插）'
)
    comment '接口请求参数，归属接口定义；本表无审计列（实体与 insertBatch XML 都没有）';

create index idx_param_api_id
    on auth_param (api_id);

create table cnerp_borrow_opening
(
    id               bigint                          not null comment '主键（雪花ID）'
        primary key,
    c_code           varchar(4)                      not null comment '厂区代码（源 c_code）',
    syear            char(4)                         not null comment '西元年（源 ym）',
    smonth           tinyint unsigned                not null comment '月份 1-12（由 vqtyNN 列名还原）',
    borrow_dept_code varchar(20)                     not null comment '借料部门（源 line）',
    part             varchar(64)                     not null comment '材料编号（源 part，去首尾空白）',
    vqty             decimal(18, 6) default 0.000000 not null comment '当月期初借料数（源 vqtyNN）',
    ke               varchar(4)                      null comment '品料类别（源 ke）',
    conflict_flag    char           default '0'      not null comment '同键行值冲突标记（1存在冲突，原行均保留）',
    src_row_no       int                             not null comment '源表行序号（1 起，保留同键多行）',
    create_by        varchar(64)    default 'CNERP'  null comment '创建者',
    create_time      datetime                        null comment '创建时间',
    remark           varchar(500)                    null comment '备注',
    constraint uk_cnerp_borrow_opening
        unique (c_code, syear, smonth, borrow_dept_code, part, src_row_no)
)
    comment 'CNERP F12s 部门借料期初档（年月规范化归档）' charset = utf8mb4;

create index idx_cnerp_borrow_opening_conflict
    on cnerp_borrow_opening (conflict_flag);

create index idx_cnerp_borrow_opening_key
    on cnerp_borrow_opening (syear, smonth, part);

create table cnerp_stock_opening
(
    id            bigint                          not null comment '主键（雪花ID）'
        primary key,
    c_code        varchar(4)                      not null comment '厂区代码（源 c_code）',
    syear         char(4)                         not null comment '西元年（源 ym）',
    smonth        tinyint unsigned                not null comment '月份 1-12（由 NN 列名还原）',
    part          varchar(64)                     not null comment '材料编号（源 part，去首尾空白）',
    ke            varchar(4)                      null comment '品料类别（源 ke）',
    bqty          decimal(18, 6) default 0.000000 not null comment '当月仓库数量（源 bqtyNN）',
    bamt          decimal(18, 6) default 0.000000 not null comment '当月仓库金额（源 bamtNN）',
    vqty          decimal(18, 6) default 0.000000 not null comment '当月借料数量（源 vqtyNN）',
    vamt          decimal(18, 6) default 0.000000 not null comment '当月借料金额（源 vamtNN）',
    conflict_flag char           default '0'      not null comment '同键行值冲突标记（1存在冲突，原行均保留）',
    src_row_no    int                             not null comment '源表行序号（1 起，保留同键多行）',
    create_by     varchar(64)    default 'CNERP'  null comment '创建者',
    create_time   datetime                        null comment '创建时间',
    remark        varchar(500)                    null comment '备注',
    constraint uk_cnerp_stock_opening
        unique (c_code, syear, smonth, part, src_row_no)
)
    comment 'CNERP F13s 期初库存档（年月规范化归档）' charset = utf8mb4;

create index idx_cnerp_stock_opening_conflict
    on cnerp_stock_opening (conflict_flag);

create index idx_cnerp_stock_opening_key
    on cnerp_stock_opening (syear, smonth, part);

create table cnerp_stock_opening_area
(
    id            bigint                          not null comment '主键（雪花ID）'
        primary key,
    c_code        varchar(4)                      not null comment '厂区代码（源 c_code）',
    syear         char(4)                         not null comment '西元年（源 ym）',
    smonth        tinyint unsigned                not null comment '月份 1-12（由 NN 列名还原）',
    part          varchar(64)                     not null comment '材料编号（源 part，去首尾空白）',
    area          varchar(8)                      not null comment '仓别（源 area）',
    bqty          decimal(18, 6) default 0.000000 not null comment '当月仓库数量（源 bqtyNN）',
    bamt          decimal(18, 6) default 0.000000 not null comment '当月仓库金额（源 bamtNN）',
    conflict_flag char           default '0'      not null comment '同键行值冲突标记（1存在冲突，原行均保留）',
    src_row_no    int                             not null comment '源表行序号（1 起，保留同键多行）',
    create_by     varchar(64)    default 'CNERP'  null comment '创建者',
    create_time   datetime                        null comment '创建时间',
    remark        varchar(500)                    null comment '备注',
    constraint uk_cnerp_stock_opening_area
        unique (c_code, syear, smonth, part, area, src_row_no)
)
    comment 'CNERP F13as 期初分库档（年月规范化归档）' charset = utf8mb4;

create index idx_cnerp_stock_opening_area_conflict
    on cnerp_stock_opening_area (conflict_flag);

create index idx_cnerp_stock_opening_area_key
    on cnerp_stock_opening_area (syear, smonth, part, area);

create table customer
(
    id                        bigint                         not null comment '主键（雪花ID）'
        primary key,
    customer_code             varchar(64)                    not null comment '客户编码',
    customer_name             varchar(128)                   not null comment '客户全称',
    short_name                varchar(64)                    null comment '客户简称',
    customer_type             char(2)        default '1'     not null comment '客户类型（1终端制造 2渠道代理 3贸易商 4科研院校）',
    customer_level            char           default 'B'     not null comment '客户分级（A核心 B重点 C普通 D潜在）',
    industry                  varchar(64)                    null comment '所属行业',
    credit_code               varchar(64)                    null comment '统一社会信用代码',
    credit_limit              decimal(18, 2) default 0.00    not null comment '授信额度',
    currency                  varchar(16)    default 'CNY'   not null comment '默认交易币种',
    owner_user_id             bigint                         null comment '归属销售员ID（NULL表示在公海池）',
    pool_status               char           default '1'     not null comment '归属状态（0公海池 1私海跟进中 2已成交）',
    status                    char           default '0'     not null comment '状态（0正常 1冻结 2流失）',
    del_flag                  char           default '0'     not null comment '删除标志（0存在 2删除）',
    create_by                 varchar(64)    default ''      null comment '创建者',
    create_time               datetime                       null comment '创建时间',
    update_by                 varchar(64)    default ''      null comment '更新者',
    update_time               datetime                       null comment '更新时间',
    remark                    varchar(500)                   null comment '备注',
    invoice_title             varchar(160)                   null comment '开票抬头',
    tax_rate                  decimal(5, 2)  default 13.00   not null comment '默认税率(%)',
    payment_term              varchar(16)    default 'NET30' not null comment '付款条件/账期(字典 erp_customer_payment_term)',
    default_warehouse_site_id bigint                         null comment '默认发货地点ID(site.id, 用途 WAREHOUSE)',
    is_also_supplier          char           default '0'     not null comment '客商同体: 0否 1是',
    linked_supplier_id        bigint                         null comment '关联供应商ID(supplier.id)',
    constraint uk_customer_code
        unique (customer_code)
)
    comment '客户主表' charset = utf8mb4;

create index idx_customer_name
    on customer (customer_name);

create index idx_owner_user
    on customer (owner_user_id);

create index idx_status_type
    on customer (status, customer_type);

create table customer_address
(
    id                          bigint                  not null comment '主键（雪花ID）'
        primary key,
    customer_id                 bigint                  not null comment '客户ID',
    address_type                char        default '1' not null comment '地址类型（1收货地址 2开票注册地址 3发票邮寄地址）',
    receiver_name               varchar(64)             not null comment '收件/收货人',
    receiver_mobile             varchar(32)             null comment '收货人手机号',
    province                    varchar(32)             null comment '省',
    city                        varchar(32)             null comment '市',
    district                    varchar(32)             null comment '区/县',
    detail_address              varchar(255)            not null comment '详细地址',
    is_default                  char        default '0' not null comment '是否默认地址（0否 1是）',
    create_by                   varchar(64) default ''  null comment '创建者',
    create_time                 datetime                null comment '创建时间',
    update_by                   varchar(64) default ''  null comment '更新者',
    update_time                 datetime                null comment '更新时间',
    remark                      varchar(500)            null comment '备注',
    postal_code                 varchar(16)             null comment '邮政编码',
    internal_site_id            bigint                  null comment '内部地点ID(site.id, 寄售/驻厂场景)',
    status                      char        default '0' not null comment '状态: 0启用 1停用',
    del_flag                    char        default '0' not null comment '删除标志: 0存在 2删除',
    active_default_customer_id  bigint as (if(((`del_flag` = _utf8mb4'0') and (`is_default` = _utf8mb4'1')),
                                              `customer_id`, NULL)) stored comment '默认地址唯一守卫-客户',
    active_default_address_type char as (if(((`del_flag` = _utf8mb4'0') and (`is_default` = _utf8mb4'1')),
                                            `address_type`, NULL)) stored comment '默认地址唯一守卫-类型',
    constraint uk_address_default
        unique (active_default_customer_id, active_default_address_type)
)
    comment '客户地址簿表' charset = utf8mb4;

create index idx_customer_id
    on customer_address (customer_id);

create table customer_bank
(
    id                         bigint                    not null comment '主键ID(雪花ID)'
        primary key,
    customer_id                bigint                    not null comment '客户ID(customer.id)',
    account_name               varchar(200)              not null comment '开户名称',
    bank_name                  varchar(150)              not null comment '开户银行',
    bank_branch                varchar(150)              null comment '开户支行',
    bank_account_ciphertext    varbinary(512)            not null comment '银行账号密文(AES-256-GCM: IV||密文||认证标签)',
    bank_account_last4         char(4)                   null comment '银行账号末四位',
    bank_account_hash          char(64)                  null comment '账号指纹(HMAC-SHA256, 重复校验)',
    bank_code                  varchar(20)               null comment '银行行号/联行号',
    swift_code                 varchar(32)               null comment 'SWIFT代码',
    currency                   char(3)     default 'CNY' not null comment '账户币种',
    is_default                 char        default '0'   not null comment '默认账户: 0否 1是',
    status                     char        default '0'   not null comment '状态: 0启用 1停用',
    remark                     varchar(500)              null comment '备注',
    create_by                  varchar(64) default ''    null comment '创建人',
    create_time                datetime                  null comment '创建时间',
    update_by                  varchar(64) default ''    null comment '更新人',
    update_time                datetime                  null comment '更新时间',
    del_flag                   char        default '0'   not null comment '删除标志: 0存在 2删除',
    active_default_customer_id bigint as (if(((`del_flag` = _utf8mb4'0') and (`is_default` = _utf8mb4'1')),
                                             `customer_id`, NULL)) stored comment '默认账户唯一守卫(生成列)',
    constraint uk_bank_default
        unique (active_default_customer_id)
)
    comment '客户银行账户表' charset = utf8mb4;

create index idx_bank_customer
    on customer_bank (customer_id, status);

create index idx_bank_hash
    on customer_bank (customer_id, bank_account_hash);

create table customer_change_log
(
    id              bigint                       not null comment '主键ID(雪花ID)'
        primary key,
    customer_id     bigint                       not null comment '客户ID(customer.id)',
    customer_code   varchar(64)                  not null comment '客户编码快照',
    module_type     varchar(24) default 'MASTER' not null comment '模块: MASTER/CONTACT/ADDRESS/BANK/OWNER/TAG',
    operation_type  varchar(24)                  not null comment '操作: CREATE/UPDATE/DELETE/ASSIGN/DEFAULT/STATUS 等',
    before_snapshot json                         null comment '变更前快照(敏感字段已掩码)',
    after_snapshot  json                         null comment '变更后快照(敏感字段已掩码)',
    change_reason   varchar(255)                 null comment '变更原因',
    operator        varchar(64)                  not null comment '操作人账号',
    operate_time    datetime                     not null comment '操作时间'
)
    comment '客户变更审计日志表' charset = utf8mb4;

create index idx_log_customer
    on customer_change_log (customer_id, operate_time);

create index idx_log_module
    on customer_change_log (module_type, operation_type, operate_time);

create definer = root@`%` trigger trg_customer_change_log_no_delete
    before delete
on customer_change_log
    for each row
    signal sqlstate '45000' set message_text = 'customer_change_log is immutable: delete is forbidden';

create definer = root@`%` trigger trg_customer_change_log_no_update
    before update
                      on customer_change_log
                      for each row
                      signal sqlstate '45000' set message_text = 'customer_change_log is immutable: update is forbidden';

create table customer_contact
(
    id                         bigint                  not null comment '主键（雪花ID）'
        primary key,
    customer_id                bigint                  not null comment '客户ID',
    contact_name               varchar(64)             not null comment '联系人姓名',
    role_type                  char        default '1' not null comment '角色定位（1关键决策人 2采购经办 3技术研发 4财务收货）',
    position                   varchar(64)             null comment '职位',
    mobile                     varchar(32)             null comment '手机号',
    wechat                     varchar(64)             null comment '微信号',
    email                      varchar(128)            null comment '邮箱',
    is_default                 char        default '0' not null comment '是否首要联系人（0否 1是）',
    create_by                  varchar(64) default ''  null comment '创建者',
    create_time                datetime                null comment '创建时间',
    update_by                  varchar(64) default ''  null comment '更新者',
    update_time                datetime                null comment '更新时间',
    remark                     varchar(500)            null comment '备注',
    gender                     varchar(8)              null comment '性别',
    department                 varchar(64)             null comment '部门',
    status                     char        default '0' not null comment '状态: 0启用 1停用',
    del_flag                   char        default '0' not null comment '删除标志: 0存在 2删除',
    active_default_customer_id bigint as (if(((`del_flag` = _utf8mb4'0') and (`is_default` = _utf8mb4'1')),
                                             `customer_id`, NULL)) stored comment '默认联系人唯一守卫(生成列)',
    constraint uk_contact_default
        unique (active_default_customer_id)
)
    comment '客户联系人表' charset = utf8mb4;

create index idx_customer_id
    on customer_contact (customer_id);

create table customer_contract
(
    id                 bigint                        not null comment '主键ID（雪花）'
        primary key,
    system_code        varchar(48)                   not null comment '系统合约流水号（CC-YYYYMM-XXXXX，编码中心发号）',
    contract_no        varchar(64)                   null comment '客户外部合同编号（可空，同一客户有效记录唯一）',
    contract_no_active varchar(140) as (if(
            ((`del_flag` = _utf8mb4'0') and (`contract_no` is not null) and (`contract_no` <> _utf8mb4'')),
            concat(`customer_id`, _utf8mb4'#', `contract_no`), NULL)) stored comment '活跃外部合同号唯一键生成列',
    customer_id        bigint                        not null comment '客户ID（customer.id）',
    customer_code      varchar(64)                   not null comment '客户编码快照',
    customer_name      varchar(128)                  not null comment '客户名称快照',
    salesperson_name   varchar(64)                   null comment '签约销售员',
    sign_date          date                          not null comment '签约日期',
    valid_from         date                          not null comment '生效开始日期',
    valid_to           date                          not null comment '生效截止日期',
    currency           varchar(16)   default 'CNY'   not null comment '结算币种',
    payment_term       varchar(64)                   null comment '付款条件',
    delivery_term      varchar(128)                  null comment '交货与运费条款',
    tax_rate           decimal(6, 2) default 13.00   not null comment '默认合同税率（百分比，13.00 = 13%）',
    contract_status    varchar(24)   default 'DRAFT' not null comment '合约状态：DRAFT草稿/ACTIVE生效中/EXPIRED已到期/TERMINATED已终止',
    c_code             varchar(1)                    null comment 'CNERP厂区代码（导入单固定1，手工单为空）',
    ticket             varchar(12)                   null comment 'CNERP合约流水号（与c_code联合唯一）',
    cont_no_src        varchar(15)                   null comment '源合约编号（contract_no因同客户重复被加#后缀时保留原值）',
    sales_code         varchar(10)                   null comment '销售员编号（CNERP SALES）',
    payment_code       varchar(3)                    null comment '付款条件代码（f180.payment）',
    freight_code       varchar(2)                    null comment '运费条件代码（CNERP freight）',
    delivery_code      varchar(2)                    null comment '交货条件代码（CNERP delivery）',
    tax_type           varchar(2)                    null comment '税别代码（CNERP taxtype）',
    taxrate_src        varchar(2)                    null comment '源税点文本（与tax_rate数值列对照）',
    source_status      varchar(1)                    null comment '源状态：Y有效/D作废/空',
    delr               varchar(1)                    null comment '源删除记号（X为已删除）',
    up_rc              varchar(1)                    null comment '源更改记录',
    up_dt              varchar(8)                    null comment '源更改日期',
    up_nm              varchar(20)                   null comment '源更改人员代号',
    remark             varchar(500)                  null comment '合约备注',
    del_flag           char          default '0'     not null comment '删除标志（0存在 2删除）',
    create_by          varchar(64)   default ''      null comment '创建人',
    create_time        datetime                      null comment '创建时间',
    update_by          varchar(64)   default ''      null comment '修改人',
    update_time        datetime                      null comment '修改时间',
    constraint uk_cc_cnerp
        unique (c_code, ticket),
    constraint uk_cc_contract_no_active
        unique (customer_id, contract_no_active),
    constraint uk_cc_system_code
        unique (system_code),
    constraint chk_cc_valid_date
        check (`valid_to` >= `valid_from`)
)
    comment '客户销售合约主表';

create index idx_cc_customer
    on customer_contract (customer_id, contract_status);

create table customer_contract_change
(
    id             bigint                                not null comment '主键ID（雪花）'
        primary key,
    contract_id    bigint                                not null comment '合约主ID（customer_contract.id）',
    contract_code  varchar(48)                           not null comment '系统合约号快照（customer_contract.system_code，冗余免 join）',
    line_id        bigint                                null comment '合约明细ID（明细级变更记录，主档级为空）',
    line_no        int                                   null comment '明细行号快照（10/20/30，主档级为空）',
    change_type    varchar(24)                           not null comment '变更类型（字典 erp_contract_change_type）：CREATE/UPDATE/ACTIVATE/TERMINATE/EXPIRE/DELETE',
    before_status  varchar(24)                           null comment '变更前合约状态（状态类变更必填）',
    after_status   varchar(24)                           null comment '变更后合约状态（状态类变更必填）',
    before_data    json                                  null comment '变更前数据快照（头/行关键字段，状态类可为空）',
    after_data     json                                  null comment '变更后数据快照（头/行关键字段，状态类可为空）',
    change_summary varchar(500)                          null comment '变更摘要（人可读，如「合约状态 DRAFT → ACTIVE」）',
    change_reason  varchar(500)                          null comment '变更原因（终止/删除建议必填，由前端弹窗收集）',
    operator       varchar(64)                           null comment '操作人登录名（业务口径，独立于审计列）',
    operate_time   datetime    default CURRENT_TIMESTAMP not null comment '操作时间（业务口径，时间线排序依据）',
    remark         varchar(500)                          null comment '备注',
    del_flag       char        default '0'               not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64) default ''                null comment '创建人',
    create_time    datetime                              null comment '创建时间',
    update_by      varchar(64) default ''                null comment '修改人',
    update_time    datetime                              null comment '修改时间'
)
    comment '客户合约变更记录（随操作自动写入的审计流水，业务侧只读）';

create index idx_ccc_code_type
    on customer_contract_change (contract_code, change_type);

create index idx_ccc_contract_time
    on customer_contract_change (contract_id, operate_time);

create index idx_ccc_type_time
    on customer_contract_change (change_type, operate_time);

create table customer_contract_line
(
    id              bigint                  not null comment '主键ID（雪花）'
        primary key,
    contract_id     bigint                  not null comment '合约主ID（customer_contract.id）',
    line_no         int                     not null comment '行号（10/20/30 步进）',
    material_id     bigint                  not null comment '物料ID（material.id）',
    material_code   varchar(64)             not null comment '物料编码快照',
    material_name   varchar(128)            not null comment '物料名称快照',
    spec_model      varchar(120)            null comment '规格型号快照',
    base_unit_id    bigint                  null comment '基本计量单位ID（字典 erp_material_unit）',
    base_uom        varchar(32)             null comment '基本单位名称快照',
    contract_qty    decimal(18, 4)          not null comment '合约约定总数量（必须大于0）',
    contract_price  decimal(18, 6)          not null comment '合约单价（含税/未税由 is_tax_included 标记）',
    is_tax_included char        default '0' not null comment '单价含税标记（0未税 1含税）',
    c_code          varchar(1)              null comment 'CNERP厂区代码（导入行固定1，手工行为空）',
    ticket          varchar(12)             null comment 'CNERP合约流水号',
    item_src        varchar(20)             null comment '源成品编号原值（material_code为去星号清洗后的值）',
    citem           varchar(20)             null comment '客户料号（源CITEM）',
    sales_code      varchar(10)             null comment '销售员编号',
    unit_src        varchar(3)              null comment '源币别代码（与主档currency对照）',
    um1             varchar(2)              null comment '源数量单位（PC/套/KG等）',
    includetax      varchar(1)              null comment '源含税标记（Y含税，空默认未税）',
    co_qty_src      decimal(30, 6)          null comment '源合约数量原值（超decimal(18,4)上限或<=0时不落contract_qty）',
    price_src       decimal(30, 6)          null comment '源合约单价原值',
    cont_qty_src    decimal(30, 6)          null comment '源自定义1 cont_qty',
    mod_price_src   decimal(30, 6)          null comment '源自定义2 mod_price',
    up_rc           varchar(1)              null comment '源更改记录',
    up_dt           varchar(8)              null comment '源更改日期',
    up_nm           varchar(20)             null comment '源更改人员代号',
    remark          varchar(255)            null comment '行备注',
    del_flag        char        default '0' not null comment '删除标志（0存在 2删除）',
    create_by       varchar(64) default ''  null comment '创建人',
    create_time     datetime                null comment '创建时间',
    update_by       varchar(64) default ''  null comment '修改人',
    update_time     datetime                null comment '修改时间',
    constraint uk_ccl_line
        unique (contract_id, line_no, del_flag),
    constraint chk_ccl_price_nonneg
        check (`contract_price` >= 0),
    constraint chk_ccl_qty_pos
        check (`contract_qty` > 0)
)
    comment '客户销售合约明细表（接单量由销售订单动态实时聚合）';

create index idx_ccl_cnerp
    on customer_contract_line (c_code, ticket);

create index idx_ccl_material
    on customer_contract_line (material_id);

create table customer_external_ref
(
    id                  bigint                  not null comment '主键ID(雪花ID)'
        primary key,
    customer_id         bigint                  not null comment '客户ID(customer.id)',
    source_system       varchar(32)             not null comment '来源系统: CNERP/CRM/OTHER',
    external_id         varchar(64)             not null comment '来源系统主键',
    external_code       varchar(64)             null comment '来源系统编码',
    remark              varchar(500)            null comment '备注',
    create_by           varchar(64) default ''  null comment '创建人',
    create_time         datetime                null comment '创建时间',
    update_by           varchar(64) default ''  null comment '更新人',
    update_time         datetime                null comment '更新时间',
    del_flag            char        default '0' not null comment '删除标志: 0存在 2删除',
    active_external_key varchar(110) as (if((`del_flag` = _utf8mb4'0'),
                                            concat(`source_system`, _utf8mb4':', `external_id`),
                                            NULL)) stored comment '来源系统+外部ID唯一守卫(生成列)',
    constraint uk_ext_system_id
        unique (active_external_key)
)
    comment '客户外部系统映射表' charset = utf8mb4;

create index idx_ext_customer
    on customer_external_ref (customer_id);

create table customer_owner
(
    id                         bigint                  not null comment '主键ID(雪花ID)'
        primary key,
    customer_id                bigint                  not null comment '客户ID(customer.id)',
    owner_user_id              bigint                  not null comment '负责人用户ID(sys_user.user_id)',
    owner_user_name            varchar(64)             not null comment '负责人姓名快照',
    owner_dept_name            varchar(80)             null comment '负责人部门快照',
    is_current                 char        default '1' not null comment '是否在任: 0否 1是',
    start_time                 datetime                not null comment '接任时间',
    end_time                   datetime                null comment '移交时间',
    handover_reason            varchar(255)            null comment '移交给出原因',
    remark                     varchar(500)            null comment '备注',
    create_by                  varchar(64) default ''  null comment '创建人',
    create_time                datetime                null comment '创建时间',
    update_by                  varchar(64) default ''  null comment '更新人',
    update_time                datetime                null comment '更新时间',
    del_flag                   char        default '0' not null comment '删除标志: 0存在 2删除',
    active_current_customer_id bigint as (if(((`del_flag` = _utf8mb4'0') and (`is_current` = _utf8mb4'1')),
                                             `customer_id`, NULL)) stored comment '在任负责人唯一守卫(生成列)',
    constraint uk_owner_current
        unique (active_current_customer_id)
)
    comment '客户负责人履历表' charset = utf8mb4;

create index idx_owner_customer
    on customer_owner (customer_id, start_time);

create index idx_owner_user
    on customer_owner (owner_user_id, is_current);

create table customer_tag
(
    id              bigint                        not null comment '主键ID(雪花ID)'
        primary key,
    tag_code        varchar(32)                   not null comment '标签编码',
    tag_name        varchar(64)                   not null comment '标签名称',
    tag_group       varchar(32) default 'GENERAL' not null comment '标签分组: GENERAL/CREDIT/INDUSTRY/REGION',
    color_hex       varchar(16) default '#1E3A5F' not null comment '展示色值',
    status          char        default '0'       not null comment '状态: 0启用 1停用',
    sort_order      int         default 0         not null comment '排序',
    remark          varchar(500)                  null comment '备注',
    create_by       varchar(64) default ''        null comment '创建人',
    create_time     datetime                      null comment '创建时间',
    update_by       varchar(64) default ''        null comment '更新人',
    update_time     datetime                      null comment '更新时间',
    del_flag        char        default '0'       not null comment '删除标志: 0存在 2删除',
    active_tag_code varchar(32) as (if((`del_flag` = _utf8mb4'0'), `tag_code`, NULL)) stored comment '标签编码唯一守卫(生成列)',
    constraint uk_tag_code
        unique (active_tag_code)
)
    comment '客户标签字典表' charset = utf8mb4;

create table customer_tag_rel
(
    id          bigint                 not null comment '主键ID(雪花ID)'
        primary key,
    customer_id bigint                 not null comment '客户ID(customer.id)',
    tag_id      bigint                 not null comment '标签ID(customer_tag.id)',
    create_by   varchar(64) default '' null comment '创建人',
    create_time datetime               null comment '创建时间',
    constraint uk_tag_rel
        unique (customer_id, tag_id)
)
    comment '客户标签关系表' charset = utf8mb4;

create index idx_tag_rel_tag
    on customer_tag_rel (tag_id);

create table dispatch_data_standard
(
    id          bigint       not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    name        varchar(200) not null comment '标准项名称（树节点显示）（原列名 std_name）',
    source_id   bigint       null comment '关联数据源ID(dispatch_source.id)',
    source_type varchar(20)  null comment '数据源类型（MYSQL/ORACLE/SQLSERVER）',
    db_schema   varchar(100) null comment '数据库/模式名',
    status      char         null comment '状态（0正常 1停用）',
    sort_order  int          null comment '排序号',
    is_deleted  char         not null comment '删除标志(0存在 2删除)',
    create_by   varchar(64)  null comment '创建者',
    create_time datetime     null comment '创建时间',
    update_by   varchar(64)  null comment '更新者',
    update_time datetime     null comment '更新时间',
    remark      varchar(500) null comment '备注'
)
    comment '数据标准项表(查询树节点)';

create index idx_dispatch_data_standard_source_id
    on dispatch_data_standard (source_id);

create table dispatch_function
(
    id          bigint       not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    name        varchar(64)  not null comment '函数名称（原列名 func_name）',
    code        varchar(64)  not null comment '函数编码(唯一;BUILTIN时对应内置规则)（原列名 func_code）',
    func_type   varchar(16)  not null comment '类型(BUILTIN内置 EXPRESSION表达式)',
    expression  varchar(500) null comment '表达式模板(EXPRESSION用,占位 {VALUE} 或 {字段名})',
    category    varchar(32)  null comment '分类(文本/数值/日期/加密等)',
    description varchar(255) null comment '说明',
    is_enabled  char         not null comment '是否启用(1启用 0停用)',
    is_deleted  char         not null comment '删除标志(0存在 2删除)',
    order_num   int          not null comment '显示顺序',
    remark      varchar(500) null comment '备注',
    create_by   varchar(64)  null comment '创建者',
    create_time datetime     null comment '创建时间',
    update_by   varchar(64)  null comment '更新者',
    update_time datetime     null comment '更新时间'
)
    comment '字段处理函数库表';

create index idx_dispatch_function_code
    on dispatch_function (code);

create table dispatch_group
(
    id          bigint       not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    name        varchar(100) not null comment '分组名称（原列名 group_name）',
    parent_id   bigint       not null comment '上级分组ID(0=顶级)',
    order_num   int          not null comment '显示顺序',
    status      char         not null comment '状态(0正常 1停用)',
    is_deleted  char         not null comment '删除标志(0存在 2删除)',
    remark      varchar(500) null comment '备注',
    create_by   varchar(64)  null comment '创建者',
    create_time datetime     null comment '创建时间',
    update_by   varchar(64)  null comment '更新者',
    update_time datetime     null comment '更新时间'
)
    comment '调度分组树';

create index idx_dispatch_group_parent_id
    on dispatch_group (parent_id);

create table dispatch_info
(
    id                 bigint        not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    name               varchar(100)  not null comment '映射配置名称（原列名 mapping_name）',
    group_id           bigint        null comment '所属分组ID(dispatch_group.id)',
    source_name        varchar(50)   not null comment '源数据源',
    source_database    varchar(100)  null comment '源数据库',
    source_table       varchar(100)  null comment '源表名',
    target_source_name varchar(50)   not null comment '目标数据源',
    target_database    varchar(100)  null comment '目标数据库',
    target_table       varchar(100)  not null comment '目标表名',
    field_rules        text          not null comment '字段规则JSON',
    operation_type     varchar(20)   not null comment '操作类型(INSERT/UPDATE/UPSERT)',
    update_key         varchar(100)  null comment '更新条件字段',
    source_out_key     varchar(100)  null comment '源端业务主键(用于匹配目标行)',
    cron_expression    varchar(100)  null comment '定时执行表达式',
    status             varchar(10)   not null comment '状态(0正常 1暂停)',
    is_deleted         char          not null comment '删除标志(0存在 2删除)',
    create_by          varchar(64)   null comment '创建者',
    create_time        datetime      null comment '创建时间',
    update_by          varchar(64)   null comment '更新者',
    update_time        datetime      null comment '更新时间',
    remark             varchar(500)  null comment '备注',
    code               varchar(32)   null comment '传输申请单号（原列名 dispatch_no，由编码中心 DATA_DISPATCH 规则发号）',
    applicant          varchar(64)   null comment '申请人',
    source_type        varchar(16)   null comment '源类型:STANDARD=数据标准整表,VIEW=数据开发SQL视图',
    source_id          bigint        null comment '数据源ID(dispatch_source.id)',
    source_table_id    bigint        null comment '数据标准登记表ID(dispatch_source_table.id)',
    source_view_id     bigint        null comment '源SQL视图ID(dispatch_sql_view.id)',
    filter_expr        varchar(1000) null comment '取数条件(源查询结果的 WHERE 片段，只同步满足条件的行；空=整表搬)',
    sync_mode          varchar(10)   not null comment '同步模式: FULL全量/INCR增量(只搬水位之后的数据)',
    wm_column          varchar(64)   null comment '增量水位列(源端列名, 通常为更新时间/自增号/单号)',
    wm_data_type       varchar(16)   null comment '水位列类型: AUTO自动判定/TIME时间/NUMBER数值/TEXT文本',
    wm_init            varchar(255)  null comment '...',
    wm_current         varchar(255)  null comment '...',
    wm_safe_lag_sec    int           not null comment '增量安全回看秒数(>0 时按 >= 回捞边界行, 防同秒并发写入漏行)',
    batch_size         int           not null comment '单批读取/写入行数(流式游标每攒够这么多行提交一次)',
    max_rows_per_run   int           not null comment '单次执行行数上限(0=不限, 用于限流试跑)',
    auto_add_column    char          not null comment '目标表缺列时自动ALTER补列: 0关闭(推荐, 缺失即报错) 1开启',
    last_sync_time     datetime      null comment '上次成功执行时间',
    config_version     int           not null comment '配置版本，保存即 +1 并追加 dat_dispatch_version'
)
    comment '数据调度配置表';

create index idx_dispatch_info_code
    on dispatch_info (code);

create index idx_dispatch_info_group_id
    on dispatch_info (group_id);

create index idx_dispatch_info_source_name
    on dispatch_info (source_name);

create index idx_dispatch_info_target_table
    on dispatch_info (target_table);

create table dispatch_run_error
(
    id            bigint        not null comment '主键(雪花ID)'
        primary key,
    run_log_id    bigint        not null comment '关联 dispatch_run_log.id(批次号)',
    row_key       varchar(255)  not null comment '判重键列值拼成的行定位串',
    error_type    varchar(20)   not null comment 'SOURCE_QUERY/TYPE_MISMATCH/DATE_INVALID/WIDTH_OVERFLOW/REQUIRED_NULL/UK_CONFLICT/WRITE_ERROR [字典 dat_error_type]',
    error_msg     varchar(1000) not null comment '源库/入库原话',
    row_snapshot  json          null comment '只存判重键列与出错列，单值截 200 字符，永不含口令',
    replay_log_id bigint        null comment '重放批次；NULL 表示未重放',
    create_by     varchar(64)   null comment '创建者',
    create_time   datetime      null comment '创建时间',
    update_by     varchar(64)   null comment '更新者',
    update_time   datetime      null comment '更新时间',
    remark        varchar(500)  null comment '备注'
)
    comment '数据调度失败行明细表';

create index idx_dispatch_run_error_replay_log_id
    on dispatch_run_error (replay_log_id);

create index idx_dispatch_run_error_run_log_id
    on dispatch_run_error (run_log_id);

create table dispatch_run_log
(
    id               bigint                        not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    dispatch_id      bigint                        not null comment '调度配置ID(dispatch_info.id)；手动映射写虚拟值',
    dispatch_name    varchar(200)                  not null comment '映射名称(冗余快照)',
    source_name      varchar(50)                   not null comment '源数据源',
    target_name      varchar(50)                   not null comment '目标数据源',
    target_table     varchar(100)                  not null comment '目标表',
    operation_type   varchar(20)                   not null comment '操作类型(INSERT/UPDATE/UPSERT)',
    success_count    int         default 0         not null comment '成功行数',
    fail_count       int         default 0         not null comment '失败行数',
    total_count      int         default 0         not null comment '总行数',
    status           varchar(10)                   not null comment '状态(0成功 1失败 2运行中 3已取消)',
    error_msg        varchar(2000)                 null comment '错误信息',
    execute_time     bigint                        null comment '执行耗时(毫秒)',
    start_time       datetime                      not null comment '开始时间(查询过滤列)',
    end_time         datetime                      null comment '结束时间',
    rows_read        int         default 0         not null comment '本批从源端实际读取行数(与写入数分离, 可发现转换丢行)',
    batch_count      int         default 0         not null comment '提交批次数',
    wm_from          varchar(255)                  null comment '...',
    wm_to            varchar(255)                  null comment '...',
    phase            varchar(20)                   not null comment '执行阶段(PREPARING/READING/WRITING/DONE/PARTIAL/CANCELED/FAILED)',
    config_version   int         default 0         not null comment '写日志时的配置版本快照',
    trigger_source   varchar(20)                   null comment '触发来源：MANUAL/JOB/API/REPLAY',
    operator_id      bigint                        null comment '触发人ID(sys_user.user_id)',
    sync_mode        varchar(10)                   null comment '本次同步模式：FULL/INCR',
    is_wm_advanced   char        default '0'       not null comment '水位是否推进(0否 1是)：失败批次不推水位',
    source_snapshot  text                          null comment '取数定义快照 JSON',
    written_count    int         default 0         not null comment '实际写入目标库行数',
    skipped_count    int         default 0         not null comment '转换后被跳过行数',
    reconcile_status varchar(20) default 'PENDING' not null comment '对账状态：PASS/DIFF/PENDING',
    reconcile_msg    varchar(1000)                 null comment '对账差异说明',
    create_by        varchar(64)                   null comment '创建者',
    create_time      datetime                      null comment '创建时间',
    update_by        varchar(64)                   null comment '更新者',
    update_time      datetime                      null comment '更新时间',
    remark           varchar(500)                  null comment '备注'
)
    comment '数据映射执行日志表';

create index idx_dispatch_run_log_dispatch_id
    on dispatch_run_log (dispatch_id);

create index idx_dispatch_run_log_start_time
    on dispatch_run_log (start_time);

create index idx_dispatch_run_log_status
    on dispatch_run_log (status);

create table dispatch_source
(
    id               bigint        not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    code             varchar(32)   not null comment '数据源编码(唯一标识,如: ERP_SAP01, OA_ECOLOGY, MES_01)（原列名 source_code，由编码中心 DATA_SOURCE 规则发号）',
    name             varchar(100)  not null comment '数据源名称(显示用)（原列名 source_name）',
    source_category  varchar(20)   not null comment '数据源分类: ERP/MES/OA/WMS/API/DB/OTHER',
    db_type          varchar(20)   not null comment '数据库类型: MYSQL/SQLSERVER/ORACLE/POSTGRESQL/DAMENG/API/NONE',
    host             varchar(200)  null comment '主机地址(IP或域名)',
    port             int           null comment '端口号(MySQL:3306, SQLServer:1433, Oracle:1521, PG:5432)',
    database_name    varchar(100)  null comment '数据库名/服务名',
    user_name        varchar(100)  null comment '用户名',
    password         varchar(500)  null comment '密码(加密存储)',
    jdbc_url         varchar(1000) null comment '完整JDBC连接串(优先使用,为空则自动拼接)',
    db_link_name     varchar(100)  null comment 'SQL Server链接服务器名',
    pool_init_size   int           not null comment '初始连接数',
    pool_min_size    int           not null comment '最小空闲连接数',
    pool_max_size    int           not null comment '最大连接数',
    connect_params   json          null comment '连接参数(JSON): 如 {"charset":"utf8mb4","connectTimeout":5000,"socketTimeout":30000}',
    status           char          not null comment '状态: 0=停用, 1=启用',
    last_test_time   datetime      null comment '最近测试连接时间',
    last_test_result char          null comment '最近测试结果: S=成功, F=失败',
    last_test_msg    varchar(500)  null comment '最近测试返回信息',
    heartbeat_time   datetime      null comment '最近心跳成功时间',
    create_by        varchar(64)   null comment '创建人',
    create_time      datetime      null comment '创建时间',
    update_by        varchar(64)   null comment '更新人',
    update_time      datetime      null comment '更新时间',
    remark           varchar(500)  null comment '备注',
    is_deleted       char          not null comment '删除标志(0存在 2删除)'
)
    comment '数据源配置表';

create index idx_dispatch_source_category
    on dispatch_source (source_category);

create index idx_dispatch_source_code
    on dispatch_source (code);

create index idx_dispatch_source_db_type
    on dispatch_source (db_type);

create index idx_dispatch_source_status
    on dispatch_source (status);

create table dispatch_source_column
(
    id             bigint       not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    table_id       bigint       not null comment '数据源表ID(dispatch_source_table.id)',
    code           varchar(100) not null comment '源列名（原列名 column_name）',
    name           varchar(200) null comment '列显示名称（原列名 column_display）',
    source_type    varchar(50)  null comment '源数据类型',
    target_column  varchar(100) null comment '目标列名',
    target_type    varchar(50)  null comment '目标数据类型',
    transform_expr varchar(500) null comment '转换表达式',
    default_value  varchar(200) null comment '默认值',
    is_pk          int          null comment '是否主键列(0否/1是)',
    is_required    int          null comment '是否必填(0否/1是)',
    is_enabled     int          null comment '是否启用(0否/1是)',
    sort_order     int          null comment '排序号',
    create_by      varchar(64)  null comment '创建者',
    create_time    datetime     null comment '创建时间',
    update_by      varchar(64)  null comment '更新者',
    update_time    datetime     null comment '更新时间',
    remark         varchar(500) null comment '备注',
    column_comment varchar(500) null comment '字段业务注释',
    data_length    int          null comment '数据长度',
    is_deleted     char         not null comment '删除标志(0存在 2删除)'
)
    comment '数据源列转换表';

create index idx_dispatch_source_column_code
    on dispatch_source_column (code);

create index idx_dispatch_source_column_table_id
    on dispatch_source_column (table_id);

create table dispatch_source_table
(
    id               bigint        not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    source_id        bigint        null comment '源数据源ID(dispatch_source.id)',
    target_source_id bigint        null comment '目标数据源ID(dispatch_source.id)',
    code             varchar(100)  not null comment '源表名（原列名 table_name）',
    name             varchar(200)  null comment '表显示名称（原列名 table_display）',
    target_table     varchar(100)  null comment '目标表名',
    sync_enabled     int           null comment '是否启用同步(0否/1是)',
    sync_direction   varchar(10)   null comment '同步方向(I入/O出/B双向)',
    where_condition  varchar(1000) null comment '过滤条件(WHERE子句,不含WHERE关键字)',
    last_sync_time   datetime      null comment '最后同步时间(只同步该时间之前的数据)',
    is_deleted       char          not null comment '删除标志(0存在 2删除)',
    create_by        varchar(64)   null comment '创建者',
    create_time      datetime      null comment '创建时间',
    update_by        varchar(64)   null comment '更新者',
    update_time      datetime      null comment '更新时间',
    remark           varchar(500)  null comment '备注',
    group_id         bigint        null comment '所属数据组ID(dispatch_group.id)',
    std_id           bigint        null comment '数据标准项ID(dispatch_data_standard.id)',
    source_database  varchar(100)  null comment '源数据库/服务名(五级树第3级)',
    sync_cron        varchar(100)  null comment '表级同步周期cron(建单时自动带出)',
    pk_column        varchar(100)  null comment '主键列名',
    table_comment    varchar(500)  null comment '表注释'
)
    comment '数据源表登记表';

create index idx_dispatch_source_table_code
    on dispatch_source_table (code);

create index idx_dispatch_source_table_source_id
    on dispatch_source_table (source_id);

create index idx_dispatch_source_table_target_source_id
    on dispatch_source_table (target_source_id);

create table dispatch_sql_template
(
    id            bigint       not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    name          varchar(100) not null comment '模板名称（原列名 template_name）',
    category      varchar(50)  null comment '分类',
    source_name   varchar(50)  null comment '数据源名称',
    database_name varchar(100) null comment '数据库名称',
    sql_content   text         not null comment 'SQL语句',
    description   varchar(500) null comment '模板描述',
    is_public     tinyint      null comment '是否公开(0=私有,1=公开)',
    sort_order    int          null comment '排序',
    is_deleted    char         not null comment '删除标志(0存在 2删除)',
    create_by     varchar(64)  null comment '创建者',
    create_time   datetime     null comment '创建时间',
    update_by     varchar(64)  null comment '更新者',
    update_time   datetime     null comment '更新时间',
    remark        varchar(500) null comment '备注'
)
    comment 'SQL模板表';

create index idx_dispatch_sql_template_category
    on dispatch_sql_template (category);

create table dispatch_sql_view
(
    id            bigint       not null comment '主键(雪花ID，MP ASSIGN_ID，不用自增)'
        primary key,
    name          varchar(100) not null comment '视图名称（原列名 view_name）',
    group_id      bigint       null comment '所属分组ID(dispatch_group.id)',
    source_name   varchar(50)  not null comment '数据源编码(关联 dispatch_source.code；本库没有 master/slave/erp 别名)',
    database_name varchar(100) null comment '数据库名',
    sql_content   text         not null comment 'SQL语句(支持#{param}占位符)',
    param_config  text         null comment '参数配置JSON',
    description   varchar(500) null comment '描述',
    is_public     int          not null comment '是否公开(0否 1是)',
    sort_order    int          not null comment '排序号',
    is_deleted    char         not null comment '删除标志(0存在 2删除)',
    create_by     varchar(64)  null comment '创建者',
    create_time   datetime     null comment '创建时间',
    update_by     varchar(64)  null comment '更新者',
    update_time   datetime     null comment '更新时间',
    remark        varchar(500) null comment '备注'
)
    comment 'SQL视图开发表';

create index idx_dispatch_sql_view_group_id
    on dispatch_sql_view (group_id);

create index idx_dispatch_sql_view_source_name
    on dispatch_sql_view (source_name);

create table dispatch_version
(
    id             bigint       not null comment '主键(雪花ID)'
        primary key,
    dispatch_id    bigint       not null comment '关联 dispatch_info.id(保留列名，类型跟主键拓宽)',
    config_version int          not null comment '版本号，与 dispatch_info.config_version 对应',
    snapshot       json         null comment '该版本的 field_rules/判重键/取数条件/目标表/Cron',
    name           varchar(100) not null comment '保存时的调度名称快照',
    create_by      varchar(64)  null comment '创建者',
    create_time    datetime     null comment '创建时间',
    update_by      varchar(64)  null comment '更新者',
    update_time    datetime     null comment '更新时间',
    remark         varchar(500) null comment '备注'
)
    comment '调度配置版本表(只追加)';

create index idx_dispatch_version_dispatch_id
    on dispatch_version (dispatch_id);

create table eam_calibration_record
(
    id                       bigint                                   not null comment '主键ID'
        primary key,
    company_id               bigint      default 0                    not null comment '公司ID',
    factory_id               bigint      default 0                    not null comment '工厂ID',
    plant_code               varchar(32) default ''                   not null comment '工厂编码',
    equip_id                 bigint                                   not null comment '设备ID(eam_equipment.id)',
    equip_code               varchar(64)                              null comment '设备编码快照',
    equip_name               varchar(128)                             null comment '设备名称快照',
    cert_no                  varchar(64)                              not null comment '校准证书编号',
    accuracy_class           varchar(64)                              null comment '精度等级/允许误差',
    calibration_cycle_months int         default 12                   not null comment '校准周期(月)',
    last_cal_date            date                                     not null comment '上次校准日期',
    next_cal_date            date                                     not null comment '下次到期日期',
    agency                   varchar(128)                             null comment '校准/检定机构',
    remark                   varchar(500)                             null comment '备注',
    create_by                varchar(64)                              null comment '创建人',
    create_time              datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by                varchar(64)                              null comment '更新人',
    update_time              datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name           varchar(64)                              null comment '更新人姓名快照',
    is_deleted               tinyint     default 0                    not null comment '逻辑删除标志(0-正常,1-已删除)',
    active_flag              tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version                  int         default 0                    not null comment '乐观锁版本号',
    constraint uk_cal_equip_active
        unique (equip_id, active_flag)
)
    comment '设备校准台账表' collate = utf8mb4_unicode_ci;

create index idx_cal_next_date
    on eam_calibration_record (next_cal_date);

create table eam_equipment
(
    id                 bigint                                   not null comment '主键ID'
        primary key,
    company_id         bigint      default 0                    not null comment '公司ID',
    factory_id         bigint      default 0                    not null comment '工厂ID',
    plant_code         varchar(32) default ''                   not null comment '工厂编码',
    asset_id           bigint                                   not null comment '关联固定资产asset_info.id',
    equip_code         varchar(64)                              not null comment '设备编码(=资产编号快照)',
    asset_name         varchar(128)                             not null comment '资产名称快照',
    category_id        bigint                                   null comment '固定资产分类ID快照',
    category_code      varchar(64)                              null comment '分类编码快照',
    category_name      varchar(128)                             null comment '分类名称快照',
    model_spec         varchar(200)                             null comment '规格型号快照',
    manufacturer       varchar(128)                             null comment '厂商/品牌快照',
    serial_no          varchar(128)                             null comment '序列号快照',
    unit               varchar(32)                              null comment '计量单位快照',
    enable_date        date                                     null comment '启用日期快照(优先asset_equipment_info.commission_date,否则资产enable_date/purchase_date)',
    asset_value        decimal(14, 2)                           null comment '资产原值快照',
    workshop           varchar(100)                             null comment '所属车间',
    line_name          varchar(100)                             null comment '产线/工位',
    responsible_person varchar(64)                              null comment '责任人(默认资产保管人)',
    status             varchar(32) default 'RUNNING'            not null comment '设备状态(RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED)',
    remark             varchar(500)                             null comment '备注',
    create_by          varchar(64)                              null comment '创建人',
    create_time        datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by          varchar(64)                              null comment '更新人',
    update_time        datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name     varchar(64)                              null comment '更新人姓名快照',
    is_deleted         tinyint     default 0                    not null comment '逻辑删除标志(0-正常,1-已删除)',
    active_flag        tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version            int         default 0                    not null comment '乐观锁版本号',
    constraint uk_equip_asset_active
        unique (asset_id, active_flag),
    constraint uk_equip_code_active
        unique (equip_code, active_flag)
)
    comment '设备档案表' collate = utf8mb4_unicode_ci;

create index idx_equip_category
    on eam_equipment (category_id);

create index idx_equip_workshop_status
    on eam_equipment (workshop, status);

create table eam_maintenance_task
(
    id                 bigint                                     not null comment '主键ID'
        primary key,
    company_id         bigint        default 0                    not null comment '公司ID',
    factory_id         bigint        default 0                    not null comment '工厂ID',
    plant_code         varchar(32)   default ''                   not null comment '工厂编码',
    task_no            varchar(64)                                not null comment '任务号(编码引擎EAM_MAINTENANCE)',
    equip_id           bigint                                     not null comment '设备ID(eam_equipment.id)',
    equip_code         varchar(64)                                null comment '设备编码快照',
    equip_name         varchar(128)                               null comment '设备名称快照',
    level              varchar(32)                                not null comment '保养级别(LEVEL_1/LEVEL_2/OVERHAUL)',
    plan_date          date                                       not null comment '计划保养日期',
    actual_finish_time datetime(3)                                null comment '实际完工时间',
    executor           varchar(64)                                null comment '执行人',
    status             varchar(32)   default 'SCHEDULED'          not null comment '状态(SCHEDULED/EXECUTING/COMPLETED)',
    work_hours         decimal(6, 2) default 0.00                 not null comment '工时(小时)',
    checklist_summary  varchar(1000)                              null comment '作业标准与项目清单',
    remark             varchar(500)                               null comment '备注',
    create_by          varchar(64)                                null comment '创建人',
    create_time        datetime(3)   default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by          varchar(64)                                null comment '更新人',
    update_time        datetime(3)   default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    update_by_name     varchar(64)                                null comment '更新人姓名快照',
    is_deleted         tinyint       default 0                    not null comment '逻辑删除标志(0-正常,1-已删除)',
    active_flag        tinyint as (if((`is_deleted` = 0), 1, NULL)) comment '有效记录生成列',
    version            int           default 0                    not null comment '乐观锁版本号',
    constraint uk_task_no_active
        unique (task_no, active_flag)
)
    comment '设备保养任务表' collate = utf8mb4_unicode_ci;

create index idx_task_equip_plan
    on eam_maintenance_task (equip_id, plan_date);

create index idx_task_status
    on eam_maintenance_task (status);

create table inv_balance
(
    id                bigint                             not null comment '主键（雪花ID）'
        primary key,
    material_id       bigint                             not null comment '物料ID（material.id）',
    material_code     varchar(64)                        not null comment '物料编码快照',
    material_name     varchar(200)                       not null comment '物料名称快照',
    spec_model        varchar(255)                       null comment '规格型号快照',
    base_unit_id      bigint                             null comment '基本计量单位ID（字典 erp_material_unit 的 dict_code）',
    base_uom          varchar(32)                        not null comment '基本计量单位名称快照',
    warehouse_site_id bigint                             not null comment '仓库ID（site.id，usage=WAREHOUSE）',
    warehouse_name    varchar(120)                       null comment '仓库名称快照',
    zone_site_id      bigint                             not null comment '库区ID（site.id，usage=ZONE）',
    zone_name         varchar(120)                       null comment '库区名称快照',
    location_site_id  bigint                             not null comment '库位ID（site.id，usage=BIN）',
    location_code     varchar(48)                        null comment '库位编码快照',
    location_name     varchar(120)                       null comment '库位名称快照',
    lot_id            bigint         default 0           not null comment '批次ID（无批次物料为0）',
    lot_no            varchar(64)    default ''          not null comment '批次号（无批次物料为空串）',
    stock_status      varchar(20)    default 'AVAILABLE' not null comment '库存状态：字典 erp_inv_stock_status',
    on_hand_qty       decimal(18, 6) default 0.000000    not null comment '在库数量（基本单位）',
    reserved_qty      decimal(18, 6) default 0.000000    not null comment '预留数量（基本单位）',
    frozen_qty        decimal(18, 6) default 0.000000    not null comment '冻结数量（基本单位）',
    available_qty     decimal(18, 6) default 0.000000    not null comment '可用数量（=在库-预留-冻结）',
    unit_cost         decimal(18, 6) default 0.000000    not null comment '移动加权单位成本',
    last_source_type  varchar(24)                        null comment '最近来源业务类型',
    last_source_no    varchar(64)                        null comment '最近来源单据号',
    version           int            default 0           not null comment '版本号（每次过账 +1，用于排查并发覆盖）',
    create_by         varchar(64)    default ''          null comment '创建者',
    create_time       datetime                           null comment '创建时间',
    update_by         varchar(64)    default ''          null comment '更新者',
    update_time       datetime                           null comment '更新时间',
    remark            varchar(500)                       null comment '备注',
    constraint uk_inv_balance
        unique (material_id, warehouse_site_id, zone_site_id, location_site_id, lot_no, stock_status)
)
    comment '即时库存余额' charset = utf8mb4;

create index idx_inv_bal_material
    on inv_balance (material_code, stock_status, on_hand_qty);

create index idx_inv_bal_wh_loc
    on inv_balance (warehouse_site_id, zone_site_id, location_site_id, stock_status);

create table inv_borrow_balance
(
    id               bigint                          not null comment '主键（雪花ID）'
        primary key,
    c_code           varchar(4)     default '1'      not null comment '厂区代码（CNERP f120.c_code）',
    borrow_dept_code varchar(20)                     not null comment '借料部门代码（CNERP f120.line）',
    borrow_dept_name varchar(64)                     null comment '借料部门名称（sys_dept.dept_code 命中时回填）',
    dept_id          bigint                          null comment '部门ID（sys_dept.dept_id，未命中为空）',
    material_id      bigint                          not null comment '物料ID（material.id）',
    material_code    varchar(64)                     not null comment '物料编码快照',
    material_name    varchar(128)                    not null comment '物料名称快照',
    spec_model       varchar(255)                    null comment '规格型号快照',
    base_uom         varchar(32)    default ''       not null comment '基本计量单位名称快照',
    qty              decimal(18, 6) default 0.000000 not null comment '借料数量（当前结存）',
    max_qty          decimal(18, 6) default 0.000000 not null comment '生产线最大可容许借料数量（源 max_qty，源数据全为 0）',
    line_loc         varchar(32)                     null comment '站别（源 loc1，源数据全空）',
    source_up_rc     varchar(8)                      null comment '源更新模式 up_rc',
    source_up_dt     varchar(16)                     null comment '源更新日期 up_dt',
    source_up_nm     varchar(32)                     null comment '源更新人员 up_nm',
    source_up_tm     varchar(16)                     null comment '源更新时间 up_tm',
    source_tem       decimal(18, 6)                  null comment '源自定义列 tem（启航科技）',
    create_by        varchar(64)    default ''       null comment '创建者',
    create_time      datetime                        null comment '创建时间',
    update_by        varchar(64)    default ''       null comment '更新者',
    update_time      datetime                        null comment '更新时间',
    remark           varchar(500)                    null comment '备注',
    constraint uk_inv_borrow
        unique (c_code, borrow_dept_code, material_id)
)
    comment '部门借料余额（CNERP F120 迁移）' charset = utf8mb4;

create index idx_inv_borrow_dept
    on inv_borrow_balance (borrow_dept_code, qty);

create index idx_inv_borrow_material
    on inv_borrow_balance (material_code);

create table inv_count
(
    id                bigint                             not null comment '主键（雪花ID）'
        primary key,
    count_no          varchar(64)                        not null comment '盘点单号（编码中心 STOCK_COUNT 发号）',
    count_scope       varchar(24)    default 'WAREHOUSE' not null comment '盘点范围：WAREHOUSE整仓/ZONE库区',
    is_blind          tinyint        default 0           not null comment '是否盲盘：0明盘 1盲盘（隐藏账面数）',
    warehouse_site_id bigint                             not null comment '盘点仓库ID（site.id）',
    warehouse_name    varchar(120)                       null comment '仓库名称快照',
    zone_site_id      bigint                             null comment '盘点库区ID（按库区盘点时必填）',
    zone_name         varchar(120)                       null comment '库区名称快照',
    count_date        date                               not null comment '盘点基准日期',
    status            varchar(24)    default 'DRAFT'     not null comment '状态：字典 erp_inv_count_status',
    total_gain_qty    decimal(18, 6) default 0.000000    not null comment '盘盈数量合计',
    total_loss_qty    decimal(18, 6) default 0.000000    not null comment '盘亏数量合计',
    posted_by         varchar(64)                        null comment '过账人',
    posted_time       datetime                           null comment '过账时间',
    post_request_id   varchar(64)                        null comment '过账幂等请求号',
    del_flag          char           default '0'         not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64)    default ''          null comment '创建者',
    create_time       datetime                           null comment '创建时间',
    update_by         varchar(64)    default ''          null comment '更新者',
    update_time       datetime                           null comment '更新时间',
    remark            varchar(500)                       null comment '备注',
    constraint uk_inv_count_no
        unique (count_no),
    constraint uk_inv_count_post
        unique (post_request_id)
)
    comment '库存盘点单主档' charset = utf8mb4;

create index idx_inv_count_status
    on inv_count (warehouse_site_id, status, count_date, del_flag);

create table inv_count_item
(
    id                bigint                             not null comment '主键（雪花ID）'
        primary key,
    count_id          bigint                             not null comment '盘点单主ID',
    line_no           int            default 1           not null comment '行号',
    balance_id        bigint                             not null comment '账面库存余额ID（inv_balance.id）',
    material_id       bigint                             not null comment '物料ID（material.id）',
    material_code     varchar(64)                        not null comment '物料编码快照',
    material_name     varchar(200)                       not null comment '物料名称快照',
    spec_model        varchar(255)                       null comment '规格型号快照',
    base_unit_id      bigint                             null comment '基本计量单位ID',
    base_uom          varchar(32)                        not null comment '基本单位名称快照',
    warehouse_site_id bigint                             not null comment '仓库ID（site.id）',
    zone_site_id      bigint                             not null comment '库区ID（site.id）',
    location_site_id  bigint                             not null comment '库位ID（site.id）',
    location_code     varchar(48)                        null comment '库位编码快照',
    lot_no            varchar(64)    default ''          not null comment '批次号',
    stock_status      varchar(20)    default 'AVAILABLE' not null comment '库存状态',
    book_qty          decimal(18, 6) default 0.000000    not null comment '账面冻结快照数量',
    actual_qty        decimal(18, 6)                     null comment '实盘录入数量（未盘为空）',
    diff_qty          decimal(18, 6) as ((coalesce(`actual_qty`, 0) - `book_qty`)) stored comment '盈亏差异（实盘-账面，正盈负亏）',
    unit_cost         decimal(18, 6) default 0.000000    not null comment '账面成本单价快照',
    counter_name      varchar(64)                        null comment '盘点人',
    del_flag          char           default '0'         not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64)    default ''          null comment '创建者',
    create_time       datetime                           null comment '创建时间',
    update_by         varchar(64)    default ''          null comment '更新者',
    update_time       datetime                           null comment '更新时间',
    remark            varchar(500)                       null comment '差异原因说明',
    constraint uk_inv_count_item_line
        unique (count_id, line_no)
)
    comment '库存盘点单明细' charset = utf8mb4;

create index idx_inv_count_item_balance
    on inv_count_item (balance_id);

create index idx_inv_count_item_count
    on inv_count_item (count_id, del_flag);

create table inv_issue
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    issue_no          varchar(64)                     not null comment '出库单号（编码中心 STOCK_ISSUE 发号）',
    issue_type        varchar(24)                     not null comment '出库类型：字典 erp_inv_issue_type',
    source_doc_type   varchar(24)                     null comment '来源单据类型',
    source_doc_id     bigint                          null comment '来源单据ID',
    source_doc_no     varchar(64)                     null comment '来源单据号',
    receiving_dept    varchar(120)                    null comment '领用部门/客户名称',
    warehouse_site_id bigint                          not null comment '出库仓库ID（site.id）',
    warehouse_name    varchar(120)                    null comment '仓库名称快照',
    issue_date        date                            not null comment '出库日期',
    handler_name      varchar(64)                     not null comment '经手人/领料人',
    doc_status        varchar(20)    default 'DRAFT'  not null comment '单据状态：字典 erp_inv_doc_status',
    total_qty         decimal(18, 6) default 0.000000 not null comment '总出库数量（基本单位）',
    posted_by         varchar(64)                     null comment '过账人',
    posted_time       datetime                        null comment '过账时间',
    post_request_id   varchar(64)                     null comment '过账幂等请求号',
    del_flag          char           default '0'      not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_inv_issue_no
        unique (issue_no),
    constraint uk_inv_issue_post
        unique (post_request_id)
)
    comment '出库单主档（生产领料/销售出库/其他出库）' charset = utf8mb4;

create index idx_inv_issue_source
    on inv_issue (source_doc_type, source_doc_no);

create index idx_inv_issue_status
    on inv_issue (issue_type, doc_status, issue_date, del_flag);

create table inv_issue_item
(
    id               bigint                             not null comment '主键（雪花ID）'
        primary key,
    issue_id         bigint                             not null comment '出库单主ID',
    line_no          int            default 1           not null comment '行号',
    source_line_id   bigint                             null comment '来源单据明细行ID',
    material_id      bigint                             not null comment '物料ID（material.id）',
    material_code    varchar(64)                        not null comment '物料编码快照',
    material_name    varchar(200)                       not null comment '物料名称快照',
    spec_model       varchar(255)                       null comment '规格型号快照',
    base_unit_id     bigint                             null comment '基本计量单位ID（字典 erp_material_unit）',
    base_uom         varchar(32)                        not null comment '基本单位名称快照',
    issue_qty        decimal(18, 6)                     not null comment '出库数量（基本单位）',
    lot_no           varchar(64)    default ''          not null comment '批次号',
    stock_status     varchar(20)    default 'AVAILABLE' not null comment '库存状态：字典 erp_inv_stock_status',
    zone_site_id     bigint                             not null comment '出库库区ID（site.id）',
    location_site_id bigint                             not null comment '出库库位ID（site.id，必填）',
    reservation_id   bigint                             null comment '核销预占ID（inv_reservation.id，可空）',
    unit_cost        decimal(18, 6) default 0.000000    not null comment '出库记账成本单价（过账时按余额取）',
    del_flag         char           default '0'         not null comment '删除标志（0存在 2删除）',
    create_by        varchar(64)    default ''          null comment '创建者',
    create_time      datetime                           null comment '创建时间',
    update_by        varchar(64)    default ''          null comment '更新者',
    update_time      datetime                           null comment '更新时间',
    remark           varchar(500)                       null comment '备注',
    constraint uk_inv_issue_item_line
        unique (issue_id, line_no)
)
    comment '出库单明细' charset = utf8mb4;

create index idx_inv_issue_item_issue
    on inv_issue_item (issue_id, del_flag);

create index idx_inv_issue_item_material
    on inv_issue_item (material_id, del_flag);

create index idx_inv_issue_item_reservation
    on inv_issue_item (reservation_id);

create table inv_lot
(
    id              bigint                       not null comment '主键（雪花ID）'
        primary key,
    lot_no          varchar(64)                  not null comment '系统批次号',
    material_id     bigint                       not null comment '物料ID（material.id）',
    material_code   varchar(64)                  not null comment '物料编码快照',
    supplier_id     bigint                       null comment '供应商ID',
    supplier_lot_no varchar(64)                  null comment '供应商批号',
    production_date date                         null comment '生产日期',
    expiry_date     date                         null comment '有效期至',
    source_doc_type varchar(24)                  null comment '首次来源单据类型',
    source_doc_no   varchar(64)                  null comment '首次来源单据号',
    status          varchar(16) default 'NORMAL' not null comment '批次状态：字典 erp_inv_lot_status',
    del_flag        char        default '0'      not null comment '删除标志（0存在 2删除）',
    create_by       varchar(64) default ''       null comment '创建者',
    create_time     datetime                     null comment '创建时间',
    update_by       varchar(64) default ''       null comment '更新者',
    update_time     datetime                     null comment '更新时间',
    remark          varchar(500)                 null comment '备注',
    constraint uk_inv_lot
        unique (material_id, lot_no)
)
    comment '库存批次档案' charset = utf8mb4;

create index idx_inv_lot_expiry
    on inv_lot (expiry_date, status, del_flag);

create table inv_outside_stock
(
    id                bigint                          not null
        primary key,
    warehouse_site_id bigint                          not null,
    supplier_id       bigint                          not null,
    material_id       bigint                          not null,
    material_code     varchar(64)                     null,
    material_name     varchar(128)                    null,
    spec_model        varchar(128)                    null,
    unit_id           bigint                          null,
    unit_name         varchar(32)                     null,
    lot_no            varchar(64)    default ''       not null,
    location_site_id  bigint         default 0        not null comment '库位ID（site.id；0=不限库位）',
    qty               decimal(18, 6) default 0.000000 not null,
    unit_cost         decimal(18, 6) default 0.000000 not null,
    inbound_time      datetime                        not null,
    last_txn_no       varchar(64)                     null,
    version           int            default 0        not null,
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_outside_stock
        unique (warehouse_site_id, supplier_id, material_id, lot_no, location_site_id)
)
    comment '外协仓批次库存余额表' charset = utf8mb4;

create index idx_outside_stock_fifo
    on inv_outside_stock (warehouse_site_id, supplier_id, material_id, inbound_time);

create table inv_outside_transaction
(
    id                bigint                          not null
        primary key,
    idempotent_key    varchar(255)                    not null,
    txn_type          varchar(24)                     not null comment 'ISSUE_IN/BACKFLUSH_OUT/RETURN_OUT/REPLENISH_IN/ADJUST_IN/ADJUST_OUT',
    direction         varchar(8)                      not null comment 'IN/OUT',
    warehouse_site_id bigint                          not null,
    supplier_id       bigint                          not null,
    material_id       bigint                          not null,
    material_code     varchar(64)                     null,
    material_name     varchar(128)                    null,
    lot_no            varchar(64)                     null,
    location_site_id  bigint                          null,
    qty               decimal(18, 6)                  not null,
    unit_cost         decimal(18, 6) default 0.000000 not null,
    before_qty        decimal(18, 6) default 0.000000 not null,
    after_qty         decimal(18, 6) default 0.000000 not null,
    biz_type          varchar(32)                     not null,
    biz_no            varchar(64)                     not null,
    doc_id            bigint                          null,
    doc_line_id       bigint                          null,
    operator          varchar(64)                     null,
    txn_time          datetime                        not null,
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_outside_txn_idem
        unique (idempotent_key)
)
    comment '外协仓库存事务流水表' charset = utf8mb4;

create index idx_outside_txn_biz
    on inv_outside_transaction (biz_no);

create index idx_outside_txn_mat
    on inv_outside_transaction (warehouse_site_id, supplier_id, material_id, txn_time);

create table inv_receipt
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    receipt_no        varchar(64)                     not null comment '入库单号（编码中心 STOCK_RECEIPT 发号）',
    receipt_type      varchar(24)                     not null comment '入库类型：字典 erp_inv_receipt_type',
    source_doc_type   varchar(24)                     null comment '来源单据类型',
    source_doc_id     bigint                          null comment '来源单据ID',
    source_doc_no     varchar(64)                     null comment '来源单据号',
    supplier_id       bigint                          null comment '供应商ID（退料入库可为空）',
    warehouse_site_id bigint                          not null comment '入库仓库ID（site.id）',
    warehouse_name    varchar(120)                    null comment '仓库名称快照',
    receipt_date      date                            not null comment '入库日期',
    handler_name      varchar(64)                     not null comment '经手人',
    doc_status        varchar(20)    default 'DRAFT'  not null comment '单据状态：字典 erp_inv_doc_status',
    total_qty         decimal(18, 6) default 0.000000 not null comment '总入库数量（基本单位）',
    posted_by         varchar(64)                     null comment '过账人',
    posted_time       datetime                        null comment '过账时间',
    post_request_id   varchar(64)                     null comment '过账幂等请求号',
    del_flag          char           default '0'      not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_inv_receipt_no
        unique (receipt_no),
    constraint uk_inv_receipt_post
        unique (post_request_id)
)
    comment '入库单主档' charset = utf8mb4;

create index idx_inv_receipt_source
    on inv_receipt (source_doc_type, source_doc_no);

create index idx_inv_receipt_status
    on inv_receipt (doc_status, receipt_date, del_flag);

create table inv_receipt_item
(
    id                  bigint                             not null comment '主键（雪花ID）'
        primary key,
    receipt_id          bigint                             not null comment '入库单主ID',
    line_no             int            default 1           not null comment '行号',
    source_line_id      bigint                             null comment '来源单据明细行ID',
    material_id         bigint                             not null comment '物料ID（material.id）',
    material_code       varchar(64)                        not null comment '物料编码快照',
    material_name       varchar(200)                       not null comment '物料名称快照',
    spec_model          varchar(255)                       null comment '规格型号快照',
    input_qty           decimal(18, 6)                     not null comment '录入数量',
    input_uom           varchar(32)                        not null comment '录入单位',
    conversion_rate     decimal(18, 6) default 1.000000    not null comment '单位换算系数（转基本单位）',
    base_qty            decimal(18, 6)                     not null comment '基本单位数量（=录入数量×换算系数）',
    base_unit_id        bigint                             null comment '基本计量单位ID（字典 erp_material_unit）',
    base_uom            varchar(32)                        not null comment '基本单位名称快照',
    lot_managed         tinyint        default 0           not null comment '是否启用批次管理：0否 1是',
    lot_no              varchar(64)    default ''          not null comment '批次号',
    supplier_lot_no     varchar(64)                        null comment '供应商批号',
    production_date     date                               null comment '生产日期',
    expiry_date         date                               null comment '有效期至',
    zone_site_id        bigint                             not null comment '目标库区ID（site.id）',
    location_site_id    bigint                             not null comment '目标库位ID（site.id，必填）',
    iqc_required        tinyint        default 0           not null comment '是否需要品质检验：0免检 1需检',
    target_stock_status varchar(20)    default 'AVAILABLE' not null comment '目标库存状态',
    unit_price_tax_excl decimal(18, 6) default 0.000000    null comment '不含税单价快照',
    del_flag            char           default '0'         not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64)    default ''          null comment '创建者',
    create_time         datetime                           null comment '创建时间',
    update_by           varchar(64)    default ''          null comment '更新者',
    update_time         datetime                           null comment '更新时间',
    remark              varchar(500)                       null comment '备注',
    constraint uk_inv_item_line
        unique (receipt_id, line_no)
)
    comment '入库单明细' charset = utf8mb4;

create index idx_inv_item_material
    on inv_receipt_item (material_id, del_flag);

create index idx_inv_item_receipt
    on inv_receipt_item (receipt_id, del_flag);

create table inv_reservation
(
    id                bigint                             not null comment '主键（雪花ID）'
        primary key,
    reservation_no    varchar(64)                        not null comment '预占单号（编码中心 STOCK_RESERVATION 发号）',
    source_doc_type   varchar(32)                        not null comment '来源单据类型（SALES_ORDER/PRODUCTION_ORDER/MANUAL）',
    source_doc_id     bigint                             null comment '来源单据主ID',
    source_doc_no     varchar(64)                        not null comment '来源单据号快照',
    source_line_id    bigint                             null comment '来源单据行ID',
    balance_id        bigint                             not null comment '关联库存余额ID（inv_balance.id）',
    material_id       bigint                             not null comment '物料ID',
    material_code     varchar(64)                        not null comment '物料编码快照',
    warehouse_site_id bigint                             not null comment '仓库ID（site.id）',
    zone_site_id      bigint                             not null comment '库区ID（site.id）',
    location_site_id  bigint                             not null comment '库位ID（site.id）',
    lot_no            varchar(64)    default ''          not null comment '批次号',
    stock_status      varchar(20)    default 'AVAILABLE' not null comment '库存状态',
    reserved_qty      decimal(18, 6)                     not null comment '预占数量（基本单位）',
    fulfilled_qty     decimal(18, 6) default 0.000000    not null comment '已核销出库数量',
    status            varchar(24)    default 'ACTIVE'    not null comment '预占状态：字典 erp_inv_reservation_status',
    del_flag          char           default '0'         not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64)    default ''          null comment '创建者',
    create_time       datetime                           null comment '创建时间',
    update_by         varchar(64)    default ''          null comment '更新者',
    update_time       datetime                           null comment '更新时间',
    remark            varchar(500)                       null comment '备注',
    constraint uk_inv_reservation_no
        unique (reservation_no)
)
    comment '库存预占明细' charset = utf8mb4;

create index idx_inv_reservation_balance
    on inv_reservation (balance_id, status, del_flag);

create index idx_inv_reservation_source
    on inv_reservation (source_doc_type, source_line_id, status);

create table inv_transaction
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    tx_no             varchar(40)                     not null comment '库存流水号',
    idempotent_key    varchar(120)                    not null comment '幂等防重键（单据类型:单据号:行ID:动作）',
    biz_type          varchar(24)                     not null comment '业务类型：字典 erp_inv_tx_type',
    doc_type          varchar(24)                     not null comment '单据类型：PURCHASE_RECEIPT/STOCK_RECEIPT/…',
    doc_id            bigint                          not null comment '业务单据主ID',
    doc_no            varchar(64)                     not null comment '业务单据号',
    doc_line_id       bigint                          null comment '业务单据明细行ID',
    source_doc_no     varchar(64)                     null comment '上游来源单据号（如采购订单号）',
    balance_id        bigint                          not null comment '库存余额ID',
    material_id       bigint                          not null comment '物料ID',
    material_code     varchar(64)                     not null comment '物料编码',
    warehouse_site_id bigint                          not null comment '仓库ID（site.id）',
    zone_site_id      bigint                          not null comment '库区ID（site.id）',
    location_site_id  bigint                          not null comment '库位ID（site.id）',
    lot_no            varchar(64)    default ''       not null comment '批次号',
    stock_status      varchar(20)                     not null comment '库存状态',
    direction         varchar(8)                      not null comment '方向：IN增加/OUT减少',
    before_qty        decimal(18, 6)                  not null comment '变动前在库数量',
    change_qty        decimal(18, 6)                  not null comment '本次变动数量（正数）',
    after_qty         decimal(18, 6)                  not null comment '变动后在库数量',
    base_uom          varchar(32)                     not null comment '基本单位',
    unit_cost         decimal(18, 6) default 0.000000 not null comment '本次记账单价（移动加权）',
    change_amount     decimal(18, 2) default 0.00     not null comment '本次变动金额',
    operator          varchar(64)                     not null comment '过账操作人',
    tx_time           datetime                        not null comment '过账时间',
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_inv_tx_idem
        unique (idempotent_key),
    constraint uk_inv_tx_no
        unique (tx_no)
)
    comment '库存变动流水' charset = utf8mb4;

create index idx_inv_tx_balance
    on inv_transaction (balance_id, tx_time);

create index idx_inv_tx_doc
    on inv_transaction (doc_no);

create index idx_inv_tx_material
    on inv_transaction (material_id, tx_time);

create definer = root@`%` trigger trg_inv_tx_prevent_delete
    before delete
on inv_transaction
    for each row
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'inv_transaction is immutable and cannot be deleted';

create definer = root@`%` trigger trg_inv_tx_prevent_update
    before update
                      on inv_transaction
                      for each row
                      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'inv_transaction is immutable and cannot be updated';

create table inv_transfer
(
    id                     bigint                                   not null comment '主键（雪花ID）'
        primary key,
    transfer_no            varchar(64)                              not null comment '调拨单号（编码中心 STOCK_TRANSFER 发号）',
    transfer_type          varchar(24)    default 'INTER_WAREHOUSE' not null comment '调拨类型：字典 erp_inv_transfer_type',
    from_warehouse_site_id bigint                                   not null comment '调出仓库ID（site.id）',
    from_warehouse_name    varchar(120)                             null comment '调出仓库名称快照',
    to_warehouse_site_id   bigint                                   not null comment '调入仓库ID（site.id）',
    to_warehouse_name      varchar(120)                             null comment '调入仓库名称快照',
    transfer_date          date                                     not null comment '调拨日期',
    handler_name           varchar(64)                              not null comment '经手人',
    status                 varchar(24)    default 'DRAFT'           not null comment '状态：字典 erp_inv_transfer_status',
    total_qty              decimal(18, 6) default 0.000000          not null comment '总调拨数量（基本单位）',
    posted_by              varchar(64)                              null comment '过账人',
    posted_time            datetime                                 null comment '过账时间',
    post_request_id        varchar(64)                              null comment '过账幂等请求号',
    del_flag               char           default '0'               not null comment '删除标志（0存在 2删除）',
    create_by              varchar(64)    default ''                null comment '创建者',
    create_time            datetime                                 null comment '创建时间',
    update_by              varchar(64)    default ''                null comment '更新者',
    update_time            datetime                                 null comment '更新时间',
    remark                 varchar(500)                             null comment '备注',
    constraint uk_inv_transfer_no
        unique (transfer_no),
    constraint uk_inv_transfer_post
        unique (post_request_id)
)
    comment '库存调拨单主档' charset = utf8mb4;

create index idx_inv_transfer_status
    on inv_transfer (status, transfer_date, del_flag);

create index idx_inv_transfer_wh
    on inv_transfer (from_warehouse_site_id, to_warehouse_site_id);

create table inv_transfer_item
(
    id                    bigint                             not null comment '主键（雪花ID）'
        primary key,
    transfer_id           bigint                             not null comment '调拨单主ID',
    line_no               int            default 1           not null comment '行号',
    material_id           bigint                             not null comment '物料ID（material.id）',
    material_code         varchar(64)                        not null comment '物料编码快照',
    material_name         varchar(200)                       not null comment '物料名称快照',
    spec_model            varchar(255)                       null comment '规格型号快照',
    base_unit_id          bigint                             null comment '基本计量单位ID',
    base_uom              varchar(32)                        not null comment '基本单位名称快照',
    transfer_qty          decimal(18, 6)                     not null comment '调拨数量（基本单位）',
    lot_no                varchar(64)    default ''          not null comment '批次号',
    stock_status          varchar(20)    default 'AVAILABLE' not null comment '库存状态',
    from_zone_site_id     bigint                             not null comment '调出库区ID（site.id）',
    from_location_site_id bigint                             not null comment '调出库位ID（site.id）',
    to_zone_site_id       bigint                             not null comment '调入库区ID（site.id）',
    to_location_site_id   bigint                             not null comment '调入库位ID（site.id）',
    unit_cost             decimal(18, 6) default 0.000000    not null comment '调拨记账成本单价（按调出余额取）',
    del_flag              char           default '0'         not null comment '删除标志（0存在 2删除）',
    create_by             varchar(64)    default ''          null comment '创建者',
    create_time           datetime                           null comment '创建时间',
    update_by             varchar(64)    default ''          null comment '更新者',
    update_time           datetime                           null comment '更新时间',
    remark                varchar(500)                       null comment '备注',
    constraint uk_inv_transfer_item_line
        unique (transfer_id, line_no)
)
    comment '库存调拨单明细' charset = utf8mb4;

create index idx_inv_transfer_item_material
    on inv_transfer_item (material_id, del_flag);

create index idx_inv_transfer_item_transfer
    on inv_transfer_item (transfer_id, del_flag);

create table material
(
    id            bigint                  not null comment '主键（雪花ID）'
        primary key,
    material_code varchar(64)             not null comment '物料编码（全局唯一，一物一码）',
    material_name varchar(128)            not null comment '物料名称',
    spec_model    varchar(255)            null comment '规格型号',
    category_id   bigint                  not null comment '物料分类ID',
    material_type char(2)     default '1' not null comment '物料属性（1原材料 2半成品 3产成品 4辅料）',
    base_unit_id  bigint                  not null comment '基本计量单位ID',
    is_batch      char        default '0' not null comment '是否启用批次管理（0否 1是）',
    is_serial     char        default '0' not null comment '是否启用序列号管理（0否 1是）',
    status        char        default '0' not null comment '状态（0正常 1停用 2淘汰）',
    del_flag      char        default '0' not null comment '删除标志（0存在 2删除）',
    create_by     varchar(64) default ''  null comment '创建者',
    create_time   datetime                null comment '创建时间',
    update_by     varchar(64) default ''  null comment '更新者',
    update_time   datetime                null comment '更新时间',
    remark        varchar(500)            null comment '备注',
    constraint uk_material_code
        unique (material_code)
)
    comment '物料主表' charset = utf8mb4;

create index idx_category_id
    on material (category_id);

create table material_bom
(
    id                 bigint                          not null comment '主键（雪花ID）'
        primary key,
    bom_no             varchar(64)                     not null comment 'BOM单据流水号',
    parent_material_id bigint                          not null comment '父项物料ID（关联 material.id）',
    bom_type           char           default '1'      not null comment 'BOM类型（1制造BOM 2工程BOM 3成本BOM）',
    bom_version        varchar(32)    default 'V1.0'   not null comment '版本号（如 V1.0、V1.1）',
    base_qty           decimal(18, 6) default 1.000000 not null comment '基准产出数量（通常为1）',
    is_default         char           default '0'      not null comment '是否当前默认生效版本（0否 1是）',
    bom_status         char           default '0'      not null comment '状态（0草稿 1审核中 2已发布 3已归档）',
    effective_time     datetime                        null comment '发布生效时间',
    del_flag           char           default '0'      not null comment '删除标志（0存在 2删除）',
    create_by          varchar(64)    default ''       null comment '创建者',
    create_time        datetime                        null comment '创建时间',
    update_by          varchar(64)    default ''       null comment '更新者',
    update_time        datetime                        null comment '更新时间',
    remark             varchar(500)                    null comment '备注',
    constraint uk_bom_no
        unique (bom_no),
    constraint uk_mat_type_ver
        unique (parent_material_id, bom_type, bom_version)
)
    comment 'BOM主表' charset = utf8mb4;

create index idx_parent_default
    on material_bom (parent_material_id, is_default, bom_status);

create table material_bom_ecn_log
(
    id                 bigint                  not null comment '主键（雪花ID）'
        primary key,
    ecn_no             varchar(64)             not null comment '工程变更单号（ECN）',
    parent_material_id bigint                  not null comment '父项物料ID',
    source_bom_id      bigint                  not null comment '变更前原BOM主表ID',
    target_bom_id      bigint                  not null comment '变更后新BOM主表ID',
    change_reason      varchar(255)            not null comment '变更原因摘要',
    change_detail      text                    null comment '变更明细对比（JSON格式记录增删改行）',
    approve_status     char        default '0' not null comment '审批状态（0待审 1通过 2驳回）',
    create_by          varchar(64) default ''  null comment '申请人',
    create_time        datetime                null comment '申请时间',
    update_by          varchar(64) default ''  null comment '审批人',
    update_time        datetime                null comment '审批时间',
    remark             varchar(500)            null comment '备注',
    constraint uk_ecn_no
        unique (ecn_no)
)
    comment 'BOM工程变更记录表' charset = utf8mb4;

create index idx_parent_material
    on material_bom_ecn_log (parent_material_id);

create table material_bom_item
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    bom_id            bigint                          not null comment '所属BOM主表ID（关联 material_bom.id）',
    line_no           int                             not null comment '行号（必填，建议10递增，允许同料不同行）',
    child_material_id bigint                          not null comment '子件物料ID（关联 material.id）',
    unit_id           bigint                          not null comment '发料计量单位ID',
    numerator_qty     decimal(18, 6) default 1.000000 not null comment '用量分子（基础用量）',
    denominator_qty   decimal(18, 6) default 1.000000 not null comment '用量分母（支持比例配比，如1/100）',
    scrap_rate        decimal(8, 4)  default 0.0000   not null comment '工艺损耗率（%，如 2.5000 代表 2.5%）',
    operation_seq     varchar(32)                     null comment '装配工序号（如 OP10、OP20）',
    position_no       varchar(255)                    null comment '装配位号（如 PCB 元件位号 R1,R2,C5）',
    supply_type       char           default '1'      not null comment '供应方式（1正常领料 2倒冲扣料 3虚拟件展开 4客供料）',
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_bom_line_no
        unique (bom_id, line_no)
)
    comment 'BOM子件明细表' charset = utf8mb4;

create index idx_child_material
    on material_bom_item (child_material_id);

create table material_bom_substitute
(
    id              bigint                          not null comment '主键（雪花ID）'
        primary key,
    bom_item_id     bigint                          not null comment '关联BOM子件行ID（关联 material_bom_item.id）',
    sub_material_id bigint                          not null comment '替代物料ID（关联 material.id）',
    replace_group   varchar(16)    default 'A'      not null comment '替代组编码（同组内按优先级替换）',
    priority        int            default 1        not null comment '替代优先级（数字越小优先级越高）',
    replace_ratio   decimal(18, 6) default 1.000000 not null comment '替代用量系数（1单位原物料 = N单位替代料）',
    effective_date  date                            not null comment '生效日期',
    expire_date     date                            null comment '失效日期（NULL表示长期有效）',
    create_by       varchar(64)    default ''       null comment '创建者',
    create_time     datetime                        null comment '创建时间',
    update_by       varchar(64)    default ''       null comment '更新者',
    update_time     datetime                        null comment '更新时间',
    remark          varchar(500)                    null comment '备注',
    constraint uk_item_sub_mat
        unique (bom_item_id, sub_material_id)
)
    comment 'BOM替代料表' charset = utf8mb4;

create index idx_sub_material
    on material_bom_substitute (sub_material_id);

create table material_cost
(
    id             bigint                          not null comment '主键（雪花ID）'
        primary key,
    material_id    bigint                          not null comment '物料ID',
    cost_type      char           default '1'      not null comment '成本类型（1标准成本 2最新采购价 3移动加权平均）',
    currency       varchar(16)    default 'CNY'    not null comment '币种（如 CNY、USD）',
    unit_cost      decimal(18, 6) default 0.000000 not null comment '单位成本金额',
    effective_date date                            not null comment '生效日期',
    create_by      varchar(64)    default ''       null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)    default ''       null comment '更新者',
    update_time    datetime                        null comment '更新时间',
    remark         varchar(500)                    null comment '备注',
    constraint uk_mat_cost_curr
        unique (material_id, cost_type, currency)
)
    comment '物料标准成本表' charset = utf8mb4;

create table material_drawing
(
    id              bigint                      not null comment '主键（雪花ID）'
        primary key,
    material_id     bigint                      not null comment '关联物料主表ID（material.id）',
    drawing_no      varchar(64)                 not null comment '图纸编号',
    drawing_name    varchar(128)                not null comment '图纸名称',
    drawing_type    char        default '1'     not null comment '图纸类型（1二维工程图 2三维模型图 3装配图 4规格书/检具图）',
    drawing_version varchar(32) default 'A0'    not null comment '图纸版本（如 A0、A1、V1.0）',
    is_current      char        default '1'     not null comment '是否当前生效版本（0否 1是）',
    status          char        default '0'     not null comment '状态（0草稿 1生效 2已作废/归档）',
    effective_date  date                        null comment '生效日期',
    file_name       varchar(255)                not null comment '原始文件名',
    file_ext        varchar(32)                 null comment '文件扩展名（如 pdf、dwg、step、stp、png）',
    file_size       bigint      default 0       not null comment '文件大小（字节）',
    storage_type    varchar(16) default 'MINIO' not null comment '存储方式（LOCAL本地 MINIO OSS S3）',
    bucket_name     varchar(128)                null comment '存储桶/根目录标识',
    file_key        varchar(512)                not null comment '对象存储路径/Key或相对路径',
    file_md5        varchar(64)                 null comment '文件MD5校验值（防重复与完整性校验）',
    del_flag        char        default '0'     not null comment '删除标志（0存在 2删除）',
    create_by       varchar(64) default ''      null comment '创建者',
    create_time     datetime                    null comment '创建时间',
    update_by       varchar(64) default ''      null comment '更新者',
    update_time     datetime                    null comment '更新时间',
    remark          varchar(500)                null comment '备注',
    constraint uk_mat_drawing_ver
        unique (material_id, drawing_no, drawing_version)
)
    comment '物料图纸档案表' charset = utf8mb4;

create index idx_drawing_no
    on material_drawing (drawing_no);

create index idx_material_current
    on material_drawing (material_id, is_current, status);

create table material_quality
(
    id              bigint                  not null comment '主键（雪花ID）'
        primary key,
    material_id     bigint                  not null comment '物料主表ID（1:1）',
    inspect_mode    char        default '1' not null comment '检验方式（0免检 1抽检 2全检）',
    shelf_life_days int         default 0   not null comment '保质期天数（0为无限制）',
    rohs_status     char        default '0' not null comment 'RoHS状态（0未知 1符合 2不符合 3不适用）',
    reach_status    char        default '0' not null comment 'REACH状态（0未知 1符合 2不符合 3不适用）',
    create_by       varchar(64) default ''  null comment '创建者',
    create_time     datetime                null comment '创建时间',
    update_by       varchar(64) default ''  null comment '更新者',
    update_time     datetime                null comment '更新时间',
    remark          varchar(500)            null comment '备注',
    constraint uk_material_id
        unique (material_id)
)
    comment '物料质量与合规属性表' charset = utf8mb4;

create table material_unit_conv
(
    id             bigint                 not null comment '主键（雪花ID）'
        primary key,
    material_id    bigint                 not null comment '物料ID',
    from_unit_id   bigint                 not null comment '源单位ID（业务辅单位）',
    to_unit_id     bigint                 not null comment '目标单位ID（基准单位）',
    conv_rate      decimal(18, 8)         not null comment '换算率（1源单位 = N目标单位）',
    effective_date date                   not null comment '生效日期',
    expire_date    date                   null comment '失效日期（NULL为长期有效）',
    create_by      varchar(64) default '' null comment '创建者',
    create_time    datetime               null comment '创建时间',
    update_by      varchar(64) default '' null comment '更新者',
    update_time    datetime               null comment '更新时间',
    remark         varchar(500)           null comment '备注',
    constraint uk_mat_unit_date
        unique (material_id, from_unit_id, to_unit_id, effective_date)
)
    comment '物料单位换算表' charset = utf8mb4;

create table mold
(
    id                 bigint                         not null comment '主键（雪花ID）'
        primary key,
    mold_code          varchar(64)                    not null comment '模具编号',
    mold_name          varchar(150)                   not null comment '模具名称',
    type_code          varchar(30)                    not null comment '模具类型编码',
    mold_category      varchar(50)                    null comment '模具分类',
    specification      varchar(200)                   null comment '规格型号',
    mold_model         varchar(100)                   null comment '模具型号',
    drawing_no         varchar(100)                   null comment '图纸编号',
    ownership_type     varchar(20)                    not null comment '所有权：COMPANY/CUSTOMER/SUPPLIER/LEASED',
    owner_party_type   varchar(20)                    null comment '所有方类型：SUPPLIER/CUSTOMER（C12，非COMPANY必填）',
    owner_party_id     bigint                         null comment '所有方ID（逻辑关联客户/供应商）',
    owner_party_name   varchar(150)                   null comment '所有方名称快照',
    lease_start_date   date                           null comment '租赁开始日期',
    lease_end_date     date                           null comment '租赁结束日期',
    contract_no        varchar(100)                   null comment '合同编号',
    asset_id           bigint                         null comment '固定资产ID（仅COMPANY允许非空，C03不重复折旧）',
    supplier_id        bigint                         null comment '制造商/采购供应商ID',
    manufacturer       varchar(150)                   null comment '制造商名称',
    purchase_date      date                           null comment '采购日期',
    acceptance_date    date                           null comment '验收日期',
    life_method        varchar(30)                    not null comment '寿命方式：COUNTER/OUTPUT_QTY',
    life_unit          varchar(20)    default '次'    not null comment '寿命单位',
    design_life        decimal(18, 3) default 0.000   not null comment '设计寿命（Service校验>0）',
    warning_life       decimal(18, 3)                 null comment '提醒寿命值（空则按类型阈值推算）',
    current_life       decimal(18, 3) default 0.000   not null comment '累计已使用寿命',
    remaining_life     decimal(18, 3) default 0.000   not null comment '剩余寿命',
    life_rate          decimal(8, 4)  default 0.0000  not null comment '寿命使用比例(%)',
    life_release_qty   decimal(18, 3) default 0.000   not null comment '超寿命放行累计额度',
    life_warning_level varchar(20)    default 'NONE'  not null comment '预警等级：NONE/WARNING/ALARM/CRITICAL',
    cavity_count       int            default 1       not null comment '穴数/工位数',
    status             varchar(30)    default 'DRAFT' not null comment '状态：DRAFT/PENDING_ACCEPTANCE/AVAILABLE/IN_USE/MAINTENANCE/REPAIRING/LOCKED/SCRAPPED',
    enabled            tinyint        default 1       not null comment '是否启用：1是/0否',
    site_id            bigint                         null comment '存放地点ID（C01，替代warehouse/location）',
    site_name          varchar(255)                   null comment '存放地点全路径快照',
    storage_position   varchar(150)                   null comment '具体存放位置描述',
    weight             decimal(12, 3)                 null comment '重量',
    weight_unit        varchar(20)                    null comment '重量单位',
    remark             varchar(1000)                  null comment '备注',
    create_by          varchar(64)    default ''      null comment '创建者',
    create_time        datetime(3)                    null comment '创建时间',
    update_by          varchar(64)    default ''      null comment '更新者',
    update_time        datetime(3)                    null comment '更新时间',
    del_flag           char           default '0'     not null comment '删除标志（0存在 2删除）',
    mold_code_active   varchar(64) as (if((`del_flag` = _utf8mb4'0'), `mold_code`, NULL)) stored comment '软删守卫生成列',
    constraint uk_mold_code_active
        unique (mold_code_active)
)
    comment '模具主档' charset = utf8mb4;

create index idx_asset_id
    on mold (asset_id);

create index idx_life_rate
    on mold (life_rate);

create index idx_ownership
    on mold (ownership_type, owner_party_type, owner_party_id);

create index idx_site
    on mold (site_id);

create index idx_supplier_id
    on mold (supplier_id);

create index idx_type_status
    on mold (type_code, status);

create index idx_update_time
    on mold (update_time);

create table mold_component
(
    id             bigint                          not null comment '主键（雪花ID）'
        primary key,
    mold_id        bigint                          not null comment '所属模具ID',
    component_code varchar(64)                     not null comment '组件编号',
    component_name varchar(150)                    not null comment '组件名称',
    component_type varchar(50)                     null comment '组件类型（模仁/镶件/顶针/滑块等）',
    material_id    bigint                          null comment '对应备件物料ID（V1仅记录，不扣库存）',
    specification  varchar(200)                    null comment '规格',
    quantity       decimal(12, 3) default 1.000    not null comment '数量',
    life_method    varchar(30)                     null comment '组件寿命方式',
    design_life    decimal(18, 3)                  null comment '设计寿命',
    current_life   decimal(18, 3) default 0.000    not null comment '当前累计寿命',
    status         varchar(20)    default 'NORMAL' not null comment '状态：NORMAL/REPLACED/DISABLED',
    remark         varchar(500)                    null comment '备注',
    create_by      varchar(64)    default ''       null comment '创建者',
    create_time    datetime(3)                     null comment '创建时间',
    update_by      varchar(64)    default ''       null comment '更新者',
    update_time    datetime(3)                     null comment '更新时间',
    constraint uk_mold_component
        unique (mold_id, component_code)
)
    comment '模具组件档案' charset = utf8mb4;

create index idx_component_material
    on mold_component (material_id);

create index idx_component_status
    on mold_component (mold_id, status);

create table mold_file
(
    id            bigint                 not null comment '主键（雪花ID）'
        primary key,
    mold_id       bigint                 not null comment '模具ID',
    file_name     varchar(255)           not null comment '文件名称',
    file_url      varchar(1000)          not null comment '文件存储地址',
    file_type     varchar(50)            null comment '扩展名/MIME',
    file_category varchar(30)            null comment '分类：DRAWING/PHOTO/MANUAL/OTHER',
    file_size     bigint                 null comment '文件大小(字节)',
    version_no    varchar(50)            null comment '文件版本号',
    remark        varchar(500)           null comment '备注',
    create_by     varchar(64) default '' null comment '上传人',
    create_time   datetime(3)            null comment '上传时间'
)
    comment '模具文件' charset = utf8mb4;

create index idx_mold_file
    on mold_file (mold_id, file_category);

create table mold_life_record
(
    id          bigint                 not null comment '主键（雪花ID）'
        primary key,
    mold_id     bigint                 not null comment '模具ID',
    usage_id    bigint                 null comment '关联使用记录ID',
    idem_key    varchar(128)           not null comment '幂等键：INIT/USAGE/REVERSAL/ADJUST/OUTSOURCE（C07）',
    change_type varchar(30)            not null comment '变动类型：INITIAL/USAGE/ADJUST/REVERSAL',
    source_type varchar(30)            null comment '来源：USAGE/MANUAL/OUTSOURCE',
    source_ref  varchar(100)           null comment '来源单号或业务引用',
    change_qty  decimal(18, 3)         not null comment '寿命变化量（消耗为负）',
    before_life decimal(18, 3)         not null comment '变化前累计寿命',
    after_life  decimal(18, 3)         not null comment '变化后累计寿命',
    life_method varchar(30)            not null comment '寿命方式：COUNTER/OUTPUT_QTY',
    reason      varchar(500)           null comment '变化原因',
    operator_id bigint                 null comment '操作人ID',
    create_by   varchar(64) default '' null comment '创建人',
    create_time datetime(3)            null comment '创建时间',
    constraint uk_life_idem
        unique (idem_key)
)
    comment '模具寿命变化台账（只追加）' charset = utf8mb4;

create index idx_change_type
    on mold_life_record (change_type, create_time);

create index idx_mold_time
    on mold_life_record (mold_id, create_time);

create index idx_source_ref
    on mold_life_record (source_type, source_ref);

create index idx_usage_id
    on mold_life_record (usage_id);

create table mold_location_log
(
    id               bigint                 not null comment '主键（雪花ID）'
        primary key,
    mold_id          bigint                 not null comment '模具ID',
    before_site_id   bigint                 null comment '原地点ID',
    before_site_name varchar(255)           null comment '原地点全路径快照',
    after_site_id    bigint                 null comment '新地点ID',
    after_site_name  varchar(255)           null comment '新地点全路径快照',
    change_reason    varchar(500)           null comment '变更原因',
    source_type      varchar(30)            null comment '来源业务类型',
    source_id        bigint                 null comment '来源单据ID',
    operator_id      bigint                 null comment '操作人ID',
    create_by        varchar(64) default '' null comment '创建人',
    create_time      datetime(3)            null comment '变更时间'
)
    comment '模具位置变更记录（只追加）' charset = utf8mb4;

create index idx_after_site
    on mold_location_log (after_site_id);

create index idx_mold_time
    on mold_location_log (mold_id, create_time);

create table mold_maintenance_order
(
    id                  bigint                           not null comment '主键（雪花ID）'
        primary key,
    order_no            varchar(64)                      not null comment '保养工单号（编码中心 MW）',
    mold_id             bigint                           not null comment '模具ID',
    plan_id             bigint                           null comment '来源保养计划ID',
    idempotent_key      varchar(128)                     not null comment '幂等键：planId:CAL:yyyyMMdd / planId:LIFE:n / MANUAL:雪花',
    trigger_type        varchar(30)                      not null comment '触发方式：CALENDAR/COUNTER/OUTPUT_QTY/MANUAL',
    priority            varchar(20)    default 'NORMAL'  not null comment '优先级：LOW/NORMAL/HIGH',
    planned_time        datetime                         null comment '计划执行时间',
    start_time          datetime                         null comment '实际开始时间',
    finish_time         datetime                         null comment '实际完成时间',
    responsible_id      bigint                           null comment '负责人ID',
    executor_id         bigint                           null comment '执行人ID',
    status              varchar(20)    default 'PENDING' not null comment '状态：PENDING/PROCESSING/WAIT_ACCEPT/COMPLETED/CANCELLED',
    maintenance_content varchar(2000)                    null comment '保养内容',
    result              varchar(2000)                    null comment '保养结果',
    acceptor_id         bigint                           null comment '验收人ID',
    accept_time         datetime                         null comment '验收时间',
    cost_amount         decimal(18, 2) default 0.00      not null comment '保养费用',
    remark              varchar(1000)                    null comment '备注',
    create_by           varchar(64)    default ''        null comment '创建者',
    create_time         datetime(3)                      null comment '创建时间',
    update_by           varchar(64)    default ''        null comment '更新者',
    update_time         datetime(3)                      null comment '更新时间',
    del_flag            char           default '0'       not null comment '删除标志（0存在 2删除）',
    constraint uk_maint_idem
        unique (idempotent_key),
    constraint uk_order_no
        unique (order_no)
)
    comment '模具保养工单' charset = utf8mb4;

create index idx_mold_status
    on mold_maintenance_order (mold_id, status);

create index idx_plan_id
    on mold_maintenance_order (plan_id);

create index idx_planned_status
    on mold_maintenance_order (status, planned_time);

create table mold_maintenance_plan
(
    id                  bigint                  not null comment '主键（雪花ID）'
        primary key,
    plan_code           varchar(64)             not null comment '保养计划编号（编码中心 MP）',
    mold_id             bigint                  not null comment '模具ID',
    plan_name           varchar(150)            not null comment '计划名称',
    trigger_type        varchar(30)             not null comment '触发方式：CALENDAR/COUNTER/OUTPUT_QTY/MANUAL',
    interval_value      decimal(18, 3)          null comment '触发间隔值',
    interval_unit       varchar(20)             null comment '间隔单位：DAY/COUNTER/PIECE',
    last_maintenance_at datetime                null comment '上次保养时间',
    last_life_value     decimal(18, 3)          null comment '上次保养时累计寿命',
    next_maintenance_at datetime                null comment '下次计划保养时间',
    next_life_value     decimal(18, 3)          null comment '下次计划保养寿命值',
    responsible_id      bigint                  null comment '责任人ID',
    enabled             tinyint     default 1   not null comment '是否启用：1是/0否',
    remark              varchar(500)            null comment '备注',
    create_by           varchar(64) default ''  null comment '创建者',
    create_time         datetime(3)             null comment '创建时间',
    update_by           varchar(64) default ''  null comment '更新者',
    update_time         datetime(3)             null comment '更新时间',
    del_flag            char        default '0' not null comment '删除标志（0存在 2删除）',
    plan_code_active    varchar(64) as (if((`del_flag` = _utf8mb4'0'), `plan_code`, NULL)) stored comment '软删守卫生成列',
    constraint uk_plan_code_active
        unique (plan_code_active)
)
    comment '模具保养计划' charset = utf8mb4;

create index idx_mold_enabled
    on mold_maintenance_plan (mold_id, enabled);

create index idx_next_life
    on mold_maintenance_plan (enabled, next_life_value);

create index idx_next_maintenance
    on mold_maintenance_plan (enabled, next_maintenance_at);

create table mold_product
(
    id                  bigint                 not null comment '主键（雪花ID）'
        primary key,
    mold_id             bigint                 not null comment '模具ID',
    material_id         bigint                 not null comment '物料ID（逻辑关联 material）',
    bom_id              bigint                 null comment 'BOM ID（逻辑关联 material_bom）',
    bom_key             bigint as (ifnull(`bom_id`, 0)) stored comment 'C05：NULL归一，保证三元唯一键生效',
    cavity_count        int         default 1  not null comment '该产品使用穴数',
    standard_cycle_time decimal(12, 3)         null comment '标准循环时间(秒)',
    standard_output     decimal(12, 3)         null comment '标准单次循环产量',
    is_default          tinyint     default 0  not null comment '是否默认适用模具：1是/0否',
    effective_date      date                   null comment '生效日期',
    expiry_date         date                   null comment '失效日期',
    enabled             tinyint     default 1  not null comment '是否启用：1是/0否',
    remark              varchar(500)           null comment '备注',
    create_by           varchar(64) default '' null comment '创建者',
    create_time         datetime(3)            null comment '创建时间',
    update_by           varchar(64) default '' null comment '更新者',
    update_time         datetime(3)            null comment '更新时间',
    constraint uk_mold_material_bom
        unique (mold_id, material_id, bom_key)
)
    comment '模具适用产品关系表' charset = utf8mb4;

create index idx_bom_id
    on mold_product (bom_id);

create index idx_material_id
    on mold_product (material_id);

create index idx_mold_enabled
    on mold_product (mold_id, enabled);

create table mold_repair_order
(
    id                  bigint                           not null comment '主键（雪花ID）'
        primary key,
    repair_no           varchar(64)                      not null comment '维修单号（编码中心 MR）',
    mold_id             bigint                           not null comment '模具ID',
    repair_type         varchar(30)                      not null comment '维修方式：INTERNAL/OUTSOURCED',
    fault_time          datetime                         not null comment '故障发生时间',
    report_time         datetime                         not null comment '报修时间',
    fault_category      varchar(50)                      null comment '故障分类',
    fault_description   varchar(2000)                    not null comment '故障描述',
    production_order_id bigint                           null comment '关联生产工单ID',
    equipment_code      varchar(64)                      null comment '关联设备编码',
    equipment_name      varchar(128)                     null comment '关联设备名称快照',
    reporter_id         bigint                           null comment '报修人ID',
    responsible_id      bigint                           null comment '维修负责人ID',
    repair_supplier_id  bigint                           null comment '外部维修供应商ID（委外必填）',
    repair_content      varchar(2000)                    null comment '维修内容',
    replaced_parts      varchar(2000)                    null comment '更换配件说明',
    start_time          datetime                         null comment '维修开始时间',
    finish_time         datetime                         null comment '维修完成时间',
    repair_cost         decimal(18, 2) default 0.00      not null comment '维修费用',
    status              varchar(20)    default 'PENDING' not null comment '状态：PENDING/PROCESSING/WAIT_ACCEPT/COMPLETED/REJECTED/CANCELLED',
    acceptor_id         bigint                           null comment '验收人ID',
    accept_time         datetime                         null comment '验收时间',
    accept_result       varchar(1000)                    null comment '验收结果',
    remark              varchar(1000)                    null comment '备注',
    create_by           varchar(64)    default ''        null comment '创建者',
    create_time         datetime(3)                      null comment '创建时间',
    update_by           varchar(64)    default ''        null comment '更新者',
    update_time         datetime(3)                      null comment '更新时间',
    del_flag            char           default '0'       not null comment '删除标志（0存在 2删除）',
    constraint uk_repair_no
        unique (repair_no)
)
    comment '模具维修单' charset = utf8mb4;

create index idx_mold_status
    on mold_repair_order (mold_id, status);

create index idx_production_order
    on mold_repair_order (production_order_id);

create index idx_report_time
    on mold_repair_order (report_time);

create index idx_supplier
    on mold_repair_order (repair_supplier_id);

create table mold_status_log
(
    id            bigint                 not null comment '主键（雪花ID）'
        primary key,
    mold_id       bigint                 not null comment '模具ID',
    before_status varchar(30)            null comment '原状态',
    after_status  varchar(30)            not null comment '新状态',
    source_type   varchar(30)            null comment '来源：USAGE/MAINTENANCE/REPAIR/MANUAL',
    source_id     bigint                 null comment '来源单据ID',
    change_reason varchar(500)           null comment '变更原因（含旧→新/放行量）',
    operator_id   bigint                 null comment '操作人ID',
    create_by     varchar(64) default '' null comment '创建人',
    create_time   datetime(3)            null comment '变更时间'
)
    comment '模具状态历史（只追加）' charset = utf8mb4;

create index idx_mold_time
    on mold_status_log (mold_id, create_time);

create index idx_source
    on mold_status_log (source_type, source_id);

create table mold_type_config
(
    id                   bigint                                     not null comment '主键（雪花ID）'
        primary key,
    type_code            varchar(30)                                not null comment '类型编码：INJECTION/STAMPING/DIE_CASTING/OTHER_MOLD/FIXTURE',
    type_name            varchar(100)                               not null comment '类型名称',
    life_method          varchar(30)                                not null comment '默认寿命方式：COUNTER/OUTPUT_QTY',
    allowed_life_methods varchar(64)   default 'COUNTER,OUTPUT_QTY' not null comment '允许的寿命方式，逗号串（C11：不用JSON列）',
    life_unit            varchar(20)   default '次'                 not null comment '默认寿命单位',
    warning_rate         decimal(5, 2) default 70.00                not null comment '提醒比例(%)',
    alarm_rate           decimal(5, 2) default 85.00                not null comment '预警比例(%)',
    critical_rate        decimal(5, 2) default 95.00                not null comment '高风险比例(%)',
    enabled              tinyint       default 1                    not null comment '是否启用：1启用/0停用',
    sort_no              int           default 0                    not null comment '排序号',
    remark               varchar(500)                               null comment '备注',
    create_by            varchar(64)   default ''                   null comment '创建者',
    create_time          datetime(3)                                null comment '创建时间',
    update_by            varchar(64)   default ''                   null comment '更新者',
    update_time          datetime(3)                                null comment '更新时间',
    constraint uk_type_code
        unique (type_code)
)
    comment '模具类型配置表' charset = utf8mb4;

create index idx_enabled_sort
    on mold_type_config (enabled, sort_no);

create table mold_usage
(
    id                  bigint                              not null comment '主键（雪花ID）'
        primary key,
    usage_no            varchar(64)                         not null comment '使用单号（编码中心 MU）',
    usage_type          varchar(20)    default 'PRODUCTION' not null comment '使用类型：PRODUCTION/TRIAL/DEBUG（C04）',
    mold_id             bigint                              not null comment '模具ID',
    material_id         bigint                              null comment '生产物料ID（TRIAL/DEBUG可空）',
    bom_id              bigint                              null comment '生产BOM ID',
    production_order_id bigint                              null comment '生产工单ID（试模可空）',
    operation_seq       int                                 null comment '工序号快照（C02，替代production_task_id）',
    equipment_code      varchar(64)                         null comment '设备编码（C02，替代equipment_id）',
    equipment_name      varchar(128)                        null comment '设备名称快照',
    operator_id         bigint                              null comment '操作人ID',
    operator_name       varchar(64)                         null comment '操作人姓名快照',
    life_method         varchar(30)                         not null comment '本次计量方式：COUNTER/OUTPUT_QTY',
    start_time          datetime                            not null comment '上模时间',
    end_time            datetime                            null comment '下模时间',
    start_counter       decimal(18, 3)                      null comment '开始计数器读数',
    end_counter         decimal(18, 3)                      null comment '结束计数器读数',
    start_baseline_qty  decimal(18, 3) default 0.000        not null comment '上模时工单累计报工（合格+报废）',
    auto_output_qty     decimal(18, 3) default 0.000        not null comment '下模时系统自动产量（基线差）',
    output_qty          decimal(18, 3) default 0.000        not null comment '车间确认产量（寿命以此为准）',
    adjust_reason       varchar(500)                        null comment '确认值≠自动值时必填',
    qualified_qty       decimal(18, 3) default 0.000        not null comment '合格数量快照',
    scrap_qty           decimal(18, 3) default 0.000        not null comment '不良数量快照',
    actual_cycles       decimal(18, 3) default 0.000        not null comment '实际循环/冲次',
    life_consumption    decimal(18, 3) default 0.000        not null comment '本次寿命消耗量',
    status              varchar(20)    default 'USING'      not null comment '状态：USING/COMPLETED/CANCELLED',
    remark              varchar(1000)                       null comment '备注',
    create_by           varchar(64)    default ''           null comment '创建者',
    create_time         datetime(3)                         null comment '创建时间',
    update_by           varchar(64)    default ''           null comment '更新者',
    update_time         datetime(3)                         null comment '更新时间',
    del_flag            char           default '0'          not null comment '删除标志（0存在 2删除）',
    active_mold_id      bigint as (if((`status` = _utf8mb4'USING'), `mold_id`, NULL)) stored comment 'C06：库级防重复上模',
    constraint uk_mold_active
        unique (active_mold_id),
    constraint uk_usage_no
        unique (usage_no)
)
    comment '模具生产使用记录' charset = utf8mb4;

create index idx_equipment_time
    on mold_usage (equipment_code, start_time);

create index idx_mold_time
    on mold_usage (mold_id, start_time);

create index idx_order
    on mold_usage (production_order_id);

create index idx_usage_status
    on mold_usage (status, start_time);

create table mrp_allocation
(
    id             bigint                          not null comment '主键ID（雪花）'
        primary key,
    plan_run_id    bigint                          not null comment '运算批次ID（mrp_plan_run.id）',
    requirement_id bigint                          not null comment '需求行ID（mrp_requirement.id）',
    supply_id      bigint                          not null comment '供应池行ID（mrp_supply.id）',
    material_id    bigint                          not null comment '物料ID（冗余，便于按物料汇总查询）',
    qty            decimal(18, 6) default 0.000000 not null comment '分配数量',
    remark         varchar(500)                    null comment '备注',
    create_by      varchar(64)    default ''       null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)    default ''       null comment '更新者',
    update_time    datetime                        null comment '更新时间'
)
    comment 'MRP分配明细（按批次重建）';

create index idx_mrp_alloc_run_req
    on mrp_allocation (plan_run_id, requirement_id);

create index idx_mrp_alloc_run_supply
    on mrp_allocation (plan_run_id, supply_id);

create table mrp_plan
(
    id             bigint                         not null comment '主键ID（雪花）'
        primary key,
    plan_no        varchar(48)                    not null comment '计划编号（MP-YYYYMM-XXXXX，编码中心 MRP_PLAN 发号）',
    plan_name      varchar(128)                   not null comment '计划名称',
    plan_type      varchar(20) default 'STANDARD' not null comment '计划类型（预留，本期固定 STANDARD）',
    horizon_start  date                           null comment '展望期开始（预留，可空）',
    horizon_end    date                           null comment '展望期结束（预留，可空）',
    running_run_id bigint                         null comment '正在执行的批次ID（mrp_plan_run.id，非空即运算中，作并发闸门）',
    latest_run_id  bigint                         null comment '最近一次成功批次ID（mrp_plan_run.id）',
    status         varchar(20) default 'ACTIVE'   not null comment '状态：ACTIVE启用 / INACTIVE停用（字典 erp_mrp_plan_status）',
    remark         varchar(500)                   null comment '备注',
    del_flag       char        default '0'        not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64) default ''         null comment '创建者',
    create_time    datetime                       null comment '创建时间',
    update_by      varchar(64) default ''         null comment '更新者',
    update_time    datetime                       null comment '更新时间',
    active_flag    tinyint as ((case
                                    when ((`status` = _utf8mb4'ACTIVE') and (`del_flag` = _utf8mb4'0')) then 1
                                    else NULL end)) comment 'ACTIVE 唯一性生成列（启用且未删除为1，否则NULL）',
    constraint uk_plan_active
        unique (active_flag),
    constraint uk_plan_no
        unique (plan_no, del_flag)
)
    comment 'MRP计划';

create index idx_plan_status
    on mrp_plan (status, create_time);

create table mrp_plan_run
(
    id                          bigint                        not null comment '主键ID（雪花）'
        primary key,
    plan_id                     bigint                        not null comment '所属MRP计划ID（mrp_plan.id）',
    run_no                      varchar(48)                   not null comment '批次号（MR-YYYYMM-XXXXX，编码中心 MRP_RUN 发号）',
    run_type                    varchar(20) default 'MANUAL'  not null comment '触发方式：MANUAL手动 / SCHEDULED定时（字典 erp_mrp_run_type）',
    run_mode                    varchar(20) default 'FULL'    not null comment '运算模式：FULL全量（预留增量，本期只有 FULL）',
    trigger_source              varchar(64)                   null comment '触发来源：MANUAL/MO_RELEASE/MO_VOID/MO_COMPLETE',
    trigger_biz_no              varchar(128)                  null comment '触发业务单号',
    affected_items              varchar(1000)                 null comment '受影响物料编码（JSON数组，联动重算留痕）',
    status                      varchar(20) default 'RUNNING' not null comment '批次状态：RUNNING/SUCCESS/FAILED（字典 erp_mrp_run_status）',
    mo_count                    int         default 0         not null comment '参与运算的未结案工单数',
    material_count              int         default 0         not null comment '参与运算的需求物料数',
    shortage_material_count     int         default 0         not null comment '存在净缺口的物料数',
    created_count               int         default 0         not null comment '本次新增建议数',
    production_suggestion_count int         default 0         not null comment '本次产出/变更的生产建议数',
    cost_millis                 bigint      default 0         not null comment '运算耗时（毫秒）',
    error_message               varchar(1000)                 null comment '失败原因（异常 message 截断 1000）',
    start_time                  datetime                      null comment '开始时间',
    finish_time                 datetime                      null comment '结束时间',
    remark                      varchar(500)                  null comment '备注',
    del_flag                    char        default '0'       not null comment '删除标志（0存在 2删除，批次无删除入口）',
    create_by                   varchar(64) default ''        null comment '创建者',
    create_time                 datetime                      null comment '创建时间',
    update_by                   varchar(64) default ''        null comment '更新者',
    update_time                 datetime                      null comment '更新时间',
    constraint uk_run_no
        unique (run_no, del_flag)
)
    comment 'MRP运算批次';

create index idx_run_plan
    on mrp_plan_run (plan_id, start_time);

create index idx_run_status
    on mrp_plan_run (status);

create table mrp_production_suggestion
(
    id                   bigint                                   not null comment '主键ID（雪花）'
        primary key,
    suggestion_no        varchar(48)                              not null comment '建议号（MPS-YYYYMM-XXXXX）',
    plan_run_id          bigint                                   null comment '来源MRP运算批次ID',
    requirement_id       bigint                                   null comment '来源需求快照行ID',
    parent_suggestion_id bigint                                   null comment '父建议ID（BOM父子链路）',
    bom_level            int            default 0                 not null comment 'BOM层级（0=顶层）',
    root_mo_id           bigint                                   null comment '来源根工单ID',
    root_mo_no           varchar(48)                              null comment '来源根工单号',
    material_id          bigint                                   not null comment '物料ID',
    material_code        varchar(64)                              not null comment '物料编码快照',
    material_name        varchar(128)                             not null comment '物料名称快照',
    base_unit_id         bigint                                   null comment '基本单位ID',
    base_uom             varchar(32)                              null comment '基本单位名称快照',
    gross_req_qty        decimal(18, 6) default 0.000000          not null comment '毛需求',
    net_qty              decimal(18, 6) default 0.000000          not null comment '净需求',
    suggested_qty        decimal(18, 6) default 0.000000          not null comment '建议生产数量（=净需求）',
    required_date        date                                     null comment '需求日期',
    lead_time_days       int            default 1                 not null comment '提前期天数（物料未维护时默认1）',
    workshop_site_id     bigint                                   null comment '建议生产车间ID（继承来源工单）',
    workshop_site_name   varchar(128)                             null comment '建议生产车间名称',
    status               varchar(24)    default 'OPEN'            not null comment '状态：OPEN待处理/CONVERTED已下推/IGNORED已忽略',
    production_order_id  bigint                                   null comment '已下推工单ID',
    production_order_no  varchar(48)                              null comment '已下推工单号',
    remark               varchar(500)                             null comment '备注',
    del_flag             char           default '0'               not null comment '删除标志（0存在 2删除）',
    create_by            varchar(64)    default ''                null comment '创建者',
    create_time          datetime       default CURRENT_TIMESTAMP null comment '创建时间',
    update_by            varchar(64)    default ''                null comment '更新者',
    update_time          datetime       default CURRENT_TIMESTAMP null on update CURRENT_TIMESTAMP comment '更新时间',
    constraint uk_mps_no
        unique (suggestion_no, del_flag)
)
    comment 'MRP生产建议表';

create index idx_mps_material
    on mrp_production_suggestion (material_id);

create index idx_mps_parent
    on mrp_production_suggestion (parent_suggestion_id);

create index idx_mps_run
    on mrp_production_suggestion (plan_run_id);

create index idx_mps_status
    on mrp_production_suggestion (status);

create table mrp_purchase_suggestion
(
    id                  bigint                        not null comment '主键ID（雪花）'
        primary key,
    suggestion_no       varchar(48)                   not null comment '建议单号（MRP-YYYYMM-XXXXX）',
    source_mo_id        bigint                        null comment '触发缺口的工单ID',
    source_mo_no        varchar(48)                   null comment '触发缺口的工单号',
    plan_run_id         bigint                        null comment '来源运算批次ID（P4a 起回填，历史行为空）',
    material_id         bigint                        not null comment '缺料物料ID',
    material_code       varchar(64)                   not null comment '物料编码快照',
    material_name       varchar(128)                  not null comment '物料名称快照',
    base_unit_id        bigint                        null comment '基本计量单位ID',
    base_uom            varchar(32)                   null comment '基本单位名称快照',
    gross_req_qty       decimal(18, 4)                not null comment '毛需求量',
    available_stock_qty decimal(18, 4) default 0.0000 not null comment '算料时可用库存',
    shortage_qty        decimal(18, 4)                not null comment '净缺口建议采购量',
    required_date       date                          not null comment '最晚需求到料日',
    status              varchar(24)    default 'OPEN' not null comment '状态：OPEN待转采购/CONVERTED已转采购单/IGNORED已忽略',
    requisition_id      bigint                        null comment '转生成的采购申请ID（purchase_requisition.id）',
    requisition_no      varchar(48)                   null comment '转生成的采购申请单号（PR-YYYYMM-XXXXX）',
    remark              varchar(500)                  null comment '备注',
    del_flag            char           default '0'    not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64)    default ''     null comment '创建人',
    create_time         datetime                      null comment '创建时间',
    update_by           varchar(64)    default ''     null comment '修改人',
    update_time         datetime                      null comment '修改时间',
    constraint uk_mrp_no
        unique (suggestion_no, del_flag)
)
    comment 'MRP物料净缺口采购建议表';

create index idx_mrp_mat_status
    on mrp_purchase_suggestion (material_id, status);

create index idx_mrp_requisition
    on mrp_purchase_suggestion (requisition_id);

create index idx_mrp_run
    on mrp_purchase_suggestion (plan_run_id);

create table mrp_requirement
(
    id             bigint                          not null comment '主键ID（雪花）'
        primary key,
    plan_run_id    bigint                          not null comment '运算批次ID（mrp_plan_run.id）',
    parent_id      bigint                          null comment '上层需求行ID（mrp_requirement.id，顶层为空）',
    root_mo_id     bigint                          null comment '来源工单ID（production_order.id，顶层行必填）',
    root_mo_no     varchar(48)                     null comment '来源工单号',
    material_level int            default 0        not null comment '展开层级（顶层=0）',
    material_id    bigint                          not null comment '物料ID',
    material_code  varchar(64)                     not null comment '物料编码快照',
    material_name  varchar(128)                    not null comment '物料名称快照',
    base_unit_id   bigint                          null comment '基本单位ID',
    base_uom       varchar(32)                     null comment '基本单位名称快照',
    supply_type    varchar(24)    default 'BUY'    not null comment '需求属性：BUY采购 / MAKE自制 / PHANTOM虚拟件展开 / CUSTOMER_SUPPLIED客供',
    bom_state      varchar(24)    default 'LEAF'   not null comment '展开状态：LEAF叶子 / EXPANDED已展开 / BUY_FALLBACK无BOM回退采购 / CYCLE_CUT环截断 / DEPTH_CUT超深度截断 / CUSTOMER_SUPPLIED客供不采购',
    bom_id         bigint                          null comment '命中的默认已发布BOM ID（mrp_requirement.expand 时回填）',
    gross_qty      decimal(18, 6) default 0.000000 not null comment '毛需求',
    allocated_qty  decimal(18, 6) default 0.000000 not null comment '已分配供应量',
    net_qty        decimal(18, 6) default 0.000000 not null comment '净需求 = max(毛需求 − 已分配, 0)',
    required_date  date                            null comment '需求日期（顶层取最早计划完工日，子件继承父行）',
    path           varchar(512)                    null comment '物料ID路径（从顶层到本行，逗号分隔，用于防环）',
    remark         varchar(500)                    null comment '备注',
    create_by      varchar(64)    default ''       null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)    default ''       null comment '更新者',
    update_time    datetime                        null comment '更新时间'
)
    comment 'MRP需求快照（按批次重建）';

create index idx_mrp_req_run_date
    on mrp_requirement (plan_run_id, required_date);

create index idx_mrp_req_run_material
    on mrp_requirement (plan_run_id, material_id);

create index idx_mrp_req_run_parent
    on mrp_requirement (plan_run_id, parent_id);

create table mrp_run_lock
(
    id             tinyint  not null comment '固定主键，恒为 1（单行锁）'
        primary key,
    holder_run_id  bigint   null comment '当前持有闸门的批次ID（mrp_plan_run.id，NULL 表示空闲）',
    holder_plan_id bigint   null comment '当前持有闸门的计划ID（mrp_plan.id）',
    acquired_time  datetime null comment '闸门获取时间',
    update_time    datetime null comment '更新时间'
)
    comment 'MRP全局运算闸门（固定单行）';

create table mrp_shortage
(
    id             bigint                          not null comment '主键ID（雪花）'
        primary key,
    plan_run_id    bigint                          not null comment '运算批次ID（mrp_plan_run.id）',
    requirement_id bigint                          not null comment '需求行ID（mrp_requirement.id）',
    material_id    bigint                          not null comment '物料ID',
    material_code  varchar(64)                     not null comment '物料编码快照',
    material_name  varchar(128)                    not null comment '物料名称快照',
    base_unit_id   bigint                          null comment '基本单位ID',
    base_uom       varchar(32)                     null comment '基本单位名称快照',
    shortage_qty   decimal(18, 6) default 0.000000 not null comment '缺口数量 = 本行净需求',
    required_date  date                            null comment '需求日期',
    bom_state      varchar(24)    default 'LEAF'   not null comment '缺口成因：LEAF正常叶子 / BUY_FALLBACK无BOM回退 / CYCLE_CUT环截断 / DEPTH_CUT超深度截断',
    remark         varchar(500)                    null comment '备注',
    create_by      varchar(64)    default ''       null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)    default ''       null comment '更新者',
    update_time    datetime                        null comment '更新时间'
)
    comment 'MRP缺口快照（按批次重建）';

create index idx_mrp_shortage_run_material
    on mrp_shortage (plan_run_id, material_id);

create table mrp_supply
(
    id             bigint                          not null comment '主键ID（雪花）'
        primary key,
    plan_run_id    bigint                          not null comment '运算批次ID（mrp_plan_run.id）',
    supply_type    varchar(24)                     not null comment '供应类型：STOCK即时可用库存 / RESERVATION工单有效预占 / PO在途采购 / SUGGESTION已占用建议',
    material_id    bigint                          not null comment '物料ID',
    material_code  varchar(64)                     null comment '物料编码快照',
    material_name  varchar(128)                    null comment '物料名称快照',
    qty            decimal(18, 6) default 0.000000 not null comment '供应数量',
    available_date date                            null comment '可用日期（库存/预占为空=立即可用；PO取最早到货日；建议取最早需求日）',
    source_no      varchar(256)                    null comment '来源摘要（PO批次号范围/建议号范围等，分析用）',
    remark         varchar(500)                    null comment '备注',
    create_by      varchar(64)    default ''       null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)    default ''       null comment '更新者',
    update_time    datetime                        null comment '更新时间'
)
    comment 'MRP供应快照（按批次重建）';

create index idx_mrp_supply_run_material
    on mrp_supply (plan_run_id, material_id, available_date);

create table os_alert_log
(
    id              bigint                          not null
        primary key,
    alert_no        varchar(64)                     not null,
    alert_type      varchar(32)                     not null,
    alert_level     varchar(16) default 'WARN'      not null,
    alert_key       varchar(160)                    not null,
    order_id        bigint                          null,
    order_detail_id bigint                          null,
    supplier_id     bigint                          null,
    alert_message   varchar(500)                    null,
    alert_date      date                            not null,
    handle_status   varchar(20) default 'UNHANDLED' not null,
    handled_by      varchar(64)                     null,
    handled_time    datetime                        null,
    create_by       varchar(64) default ''          null comment '创建者',
    create_time     datetime                        null comment '创建时间',
    update_by       varchar(64) default ''          null comment '更新者',
    update_time     datetime                        null comment '更新时间',
    remark          varchar(500)                    null comment '备注',
    constraint uk_os_alert_key
        unique (alert_key),
    constraint uk_os_alert_no
        unique (alert_no)
)
    comment '委外异常与预警日志表' charset = utf8mb4;

create index idx_os_alert_status
    on os_alert_log (handle_status, alert_date);

create table os_cost_record
(
    id                bigint                                not null
        primary key,
    cost_no           varchar(64)                           not null,
    order_id          bigint                                not null,
    order_detail_id   bigint                                not null,
    receipt_detail_id bigint                                null,
    supplier_id       bigint                                not null,
    fee_type          varchar(24)                           not null comment 'PROCESSING_FEE/MATERIAL_DEDUCT/ADJUSTMENT',
    qty               decimal(18, 6) default 0.000000       not null,
    unit_price        decimal(18, 6) default 0.000000       not null,
    amount            decimal(18, 2) default 0.00           not null,
    untaxed_amount    decimal(18, 2) default 0.00           not null,
    duty_party        varchar(20)                           null,
    biz_date          date                                  not null,
    reconcile_status  varchar(20)    default 'UNRECONCILED' not null,
    reconcile_no      varchar(64)                           null,
    create_by         varchar(64)    default ''             null comment '创建者',
    create_time       datetime                              null comment '创建时间',
    update_by         varchar(64)    default ''             null comment '更新者',
    update_time       datetime                              null comment '更新时间',
    remark            varchar(500)                          null comment '备注',
    constraint uk_os_cost_no
        unique (cost_no),
    constraint uk_os_cost_receipt_fee
        unique (receipt_detail_id, fee_type),
    constraint chk_os_cost_receipt_fee
        check ((`fee_type` = _utf8mb4\'ADJUSTMENT\') or (`receipt_detail_id` is not null))
)
    comment '委外费用/对账明细表' charset=utf8mb4;

create index idx_os_cost_reconcile
    on os_cost_record (reconcile_no);

create index idx_os_cost_supplier
    on os_cost_record (supplier_id, reconcile_status, biz_date);

create table os_material_issue
(
    id               bigint                      not null
        primary key,
    issue_no         varchar(64)                 not null,
    order_id         bigint                      not null,
    supplier_id      bigint                      not null,
    out_warehouse_id bigint                      not null,
    issue_date       date                        not null,
    issue_status     varchar(20) default 'DRAFT' not null,
    confirmed_by     varchar(64)                 null,
    confirmed_time   datetime                    null,
    del_flag         char        default '0'     not null,
    create_by        varchar(64) default ''      null comment '创建者',
    create_time      datetime                    null comment '创建时间',
    update_by        varchar(64) default ''      null comment '更新者',
    update_time      datetime                    null comment '更新时间',
    remark           varchar(500)                null comment '备注',
    constraint uk_os_issue_no
        unique (issue_no)
)
    comment '委外发料单主表' charset = utf8mb4;

create index idx_os_issue_order
    on os_material_issue (order_id, issue_status);

create table os_material_issue_detail
(
    id                bigint                          not null
        primary key,
    issue_id          bigint                          not null,
    line_no           int                             not null,
    order_material_id bigint                          not null,
    material_id       bigint                          not null,
    material_code     varchar(64)                     null,
    material_name     varchar(128)                    null,
    spec_model        varchar(128)                    null,
    warehouse_site_id bigint                          not null,
    warehouse_name    varchar(128)                    null,
    zone_site_id      bigint                          null,
    location_site_id  bigint                          not null,
    location_name     varchar(128)                    null,
    lot_no            varchar(64)                     null,
    qty               decimal(18, 6)                  not null,
    unit_cost         decimal(18, 6) default 0.000000 not null,
    outside_txn_id    bigint                          null,
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_os_issue_detail_line
        unique (issue_id, line_no)
)
    comment '委外发料单明细表' charset = utf8mb4;

create table os_material_return
(
    id                   bigint                      not null
        primary key,
    return_no            varchar(64)                 not null,
    order_id             bigint                      not null,
    supplier_id          bigint                      not null,
    return_type          varchar(24)                 not null comment 'REMAIN_RETURN/DEFECT_RETURN/REPLENISH_ISSUE',
    warehouse_id         bigint                      not null,
    outside_warehouse_id bigint                      null,
    return_date          date                        not null,
    return_status        varchar(20) default 'DRAFT' not null,
    confirmed_by         varchar(64)                 null,
    confirmed_time       datetime                    null,
    del_flag             char        default '0'     not null,
    create_by            varchar(64) default ''      null comment '创建者',
    create_time          datetime                    null comment '创建时间',
    update_by            varchar(64) default ''      null comment '更新者',
    update_time          datetime                    null comment '更新时间',
    remark               varchar(500)                null comment '备注',
    constraint uk_os_return_no
        unique (return_no)
)
    comment '委外退料/补料单主表' charset = utf8mb4;

create index idx_os_return_order
    on os_material_return (order_id, return_status);

create table os_material_return_detail
(
    id                bigint                          not null
        primary key,
    return_id         bigint                          not null,
    line_no           int                             not null,
    order_material_id bigint                          not null,
    material_id       bigint                          not null,
    material_code     varchar(64)                     null,
    material_name     varchar(128)                    null,
    spec_model        varchar(128)                    null,
    warehouse_site_id bigint                          null,
    zone_site_id      bigint                          null,
    location_site_id  bigint                          null,
    lot_no            varchar(64)                     null,
    qty               decimal(18, 6)                  not null,
    unit_cost         decimal(18, 6) default 0.000000 not null,
    outside_txn_id    bigint                          null,
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_os_return_detail_line
        unique (return_id, line_no)
)
    comment '委外退料/补料单明细表' charset = utf8mb4;

create table os_mold_transfer
(
    id            bigint                 not null
        primary key,
    transfer_no   varchar(64)            not null,
    order_id      bigint                 not null,
    order_mold_id bigint                 not null,
    asset_id      bigint                 not null,
    transfer_type varchar(20)            not null comment 'OUT/RETURN',
    transfer_date date                   not null,
    shots_before  int         default 0  not null,
    shots_after   int                    null,
    receiver      varchar(64)            null,
    handle_by     varchar(64)            null,
    create_by     varchar(64) default '' null comment '创建者',
    create_time   datetime               null comment '创建时间',
    update_by     varchar(64) default '' null comment '更新者',
    update_time   datetime               null comment '更新时间',
    remark        varchar(500)           null comment '备注',
    constraint uk_os_mold_transfer_no
        unique (transfer_no)
)
    comment '委外模具外发与归还流转单表' charset = utf8mb4;

create index idx_os_mold_transfer_order
    on os_mold_transfer (order_id, transfer_type);

create table os_order
(
    id               bigint                           not null comment '主键（雪花ID）'
        primary key,
    order_no         varchar(64)                      not null comment '委外订单号',
    supplier_id      bigint                           not null comment '供应商ID',
    supplier_name    varchar(128)                     null comment '供应商名称快照',
    source_type      varchar(32)    default 'MANUAL'  not null comment 'PRODUCTION_ORDER/MRP_SUGGESTION/MANUAL',
    source_ref_no    varchar(64)                      null comment '来源单号快照',
    order_type       varchar(20)    default 'PROCESS' not null comment 'PROCESS/PRODUCT/MIXED',
    out_warehouse_id bigint                           not null comment '外协仓 site.id',
    in_warehouse_id  bigint                           not null comment '收货仓 site.id，usage=WAREHOUSE',
    order_date       date                             not null comment '订单日期',
    expected_date    date                             null comment '期望交付日期',
    currency_code    varchar(8)     default 'CNY'     not null,
    tax_rate         decimal(6, 4)  default 0.1300    not null,
    total_amount     decimal(18, 2) default 0.00      not null comment '含税总额',
    untaxed_amount   decimal(18, 2) default 0.00      not null comment '未税总额',
    order_status     varchar(20)    default 'DRAFT'   not null,
    audit_by         varchar(64)                      null,
    audit_time       datetime                         null,
    close_by         varchar(64)                      null,
    close_time       datetime                         null,
    del_flag         char           default '0'       not null comment '0存在 2删除',
    create_by        varchar(64)    default ''        null comment '创建者',
    create_time      datetime                         null comment '创建时间',
    update_by        varchar(64)    default ''        null comment '更新者',
    update_time      datetime                         null comment '更新时间',
    remark           varchar(500)                     null comment '备注',
    constraint uk_os_order_no
        unique (order_no)
)
    comment '委外订单主表' charset = utf8mb4;

create index idx_os_order_expected
    on os_order (expected_date);

create index idx_os_order_source
    on os_order (source_type, source_ref_no);

create index idx_os_order_supplier_status
    on os_order (supplier_id, order_status);

create table os_order_change
(
    id              bigint                      not null
        primary key,
    change_no       varchar(96)                 not null comment '订单号-C+序号，列宽预留拼接长度',
    order_id        bigint                      not null,
    change_type     varchar(20)                 not null comment 'QTY/DELIVERY/PRICE/MATERIAL/MIXED',
    before_snapshot json                        null,
    after_snapshot  json                        null,
    change_reason   varchar(500)                null,
    audit_status    varchar(20) default 'DRAFT' not null,
    audit_by        varchar(64)                 null,
    audit_time      datetime                    null,
    del_flag        char        default '0'     not null,
    create_by       varchar(64) default ''      null comment '创建者',
    create_time     datetime                    null comment '创建时间',
    update_by       varchar(64) default ''      null comment '更新者',
    update_time     datetime                    null comment '更新时间',
    remark          varchar(500)                null comment '备注',
    constraint uk_os_change_no
        unique (change_no)
)
    comment '委外订单变更记录表' charset = utf8mb4;

create index idx_os_change_order
    on os_order_change (order_id, audit_status);

create table os_order_detail
(
    id                 bigint                            not null
        primary key,
    order_id           bigint                            not null,
    line_no            int                               not null,
    subcontract_mode   varchar(20)                       not null comment 'PROCESS/PRODUCT',
    material_id        bigint                            not null,
    material_code      varchar(64)                       null,
    material_name      varchar(128)                      null,
    spec_model         varchar(128)                      null,
    process_id         bigint                            null,
    process_name       varchar(128)                      null,
    wo_id              bigint                            null,
    wo_no              varchar(64)                       null,
    wo_routing_id      bigint                            null,
    bom_id             bigint                            null,
    unit_id            bigint                            null,
    unit_name          varchar(32)                       null,
    plan_qty           decimal(18, 6) default 0.000000   not null,
    received_qty       decimal(18, 6) default 0.000000   not null,
    qualified_qty      decimal(18, 6) default 0.000000   not null,
    rejected_qty       decimal(18, 6) default 0.000000   not null,
    scrap_qty          decimal(18, 6) default 0.000000   not null,
    pricing_basis      varchar(20)    default 'PER_UNIT' not null,
    unit_price         decimal(18, 6) default 0.000000   not null,
    untaxed_unit_price decimal(18, 6) default 0.000000   not null,
    tax_rate           decimal(6, 4)  default 0.1300     not null,
    amount             decimal(18, 2) default 0.00       not null,
    untaxed_amount     decimal(18, 2) default 0.00       not null,
    expected_date      date                              null,
    line_status        varchar(20)    default 'PENDING'  not null,
    del_flag           char           default '0'        not null,
    create_by          varchar(64)    default ''         null comment '创建者',
    create_time        datetime                          null comment '创建时间',
    update_by          varchar(64)    default ''         null comment '更新者',
    update_time        datetime                          null comment '更新时间',
    remark             varchar(500)                      null comment '备注',
    constraint uk_os_detail_line
        unique (order_id, line_no)
)
    comment '委外订单明细表' charset = utf8mb4;

create index idx_os_detail_material
    on os_order_detail (material_id);

create index idx_os_detail_order
    on os_order_detail (order_id, subcontract_mode);

create index idx_os_detail_status
    on os_order_detail (line_status);

create table os_order_material
(
    id              bigint                          not null
        primary key,
    order_id        bigint                          not null,
    order_detail_id bigint                          not null,
    line_no         int                             not null,
    supply_mode     varchar(20)                     not null comment 'COMPANY/SUPPLIER',
    material_id     bigint                          not null,
    material_code   varchar(64)                     null,
    material_name   varchar(128)                    null,
    spec_model      varchar(128)                    null,
    unit_id         bigint                          null,
    unit_name       varchar(32)                     null,
    per_qty         decimal(18, 6) default 1.000000 not null,
    loss_rate       decimal(8, 6)  default 0.000000 not null,
    plan_qty        decimal(18, 6) default 0.000000 not null,
    issued_qty      decimal(18, 6) default 0.000000 not null,
    returned_qty    decimal(18, 6) default 0.000000 not null,
    consumed_qty    decimal(18, 6) default 0.000000 not null,
    scrap_qty       decimal(18, 6) default 0.000000 not null,
    unit_cost       decimal(18, 6) default 0.000000 not null,
    del_flag        char           default '0'      not null,
    create_by       varchar(64)    default ''       null comment '创建者',
    create_time     datetime                        null comment '创建时间',
    update_by       varchar(64)    default ''       null comment '更新者',
    update_time     datetime                        null comment '更新时间',
    remark          varchar(500)                    null comment '备注',
    constraint uk_os_material_line
        unique (order_detail_id, line_no)
)
    comment '委外用料清单表' charset = utf8mb4;

create index idx_os_material_order
    on os_order_material (order_id, supply_mode);

create table os_order_mold
(
    id                bigint                           not null
        primary key,
    order_id          bigint                           not null,
    order_detail_id   bigint                           null,
    asset_id          bigint                           not null,
    asset_code        varchar(64)                      null,
    asset_name        varchar(128)                     null,
    mold_owner        varchar(20) default 'COMPANY'    not null,
    cavity_count      int         default 1            not null,
    life_shots        int         default 0            not null,
    accumulated_shots int         default 0            not null,
    mold_status       varchar(20) default 'AT_COMPANY' not null,
    del_flag          char        default '0'          not null,
    create_by         varchar(64) default ''           null comment '创建者',
    create_time       datetime                         null comment '创建时间',
    update_by         varchar(64) default ''           null comment '更新者',
    update_time       datetime                         null comment '更新时间',
    remark            varchar(500)                     null comment '备注'
)
    comment '委外订单模具关联表' charset = utf8mb4;

create index idx_os_mold_asset
    on os_order_mold (asset_id);

create index idx_os_mold_order
    on os_order_mold (order_id, order_detail_id);

create table os_order_operation
(
    id               bigint                           not null
        primary key,
    order_id         bigint                           not null,
    order_detail_id  bigint                           not null,
    operation_seq    int                              not null,
    operation_code   varchar(64)                      null,
    operation_name   varchar(128)                     not null,
    plan_qty         decimal(18, 6) default 0.000000  not null,
    completed_qty    decimal(18, 6) default 0.000000  not null,
    unit_price       decimal(18, 6) default 0.000000  not null,
    amount           decimal(18, 2) default 0.00      not null,
    tech_requirement varchar(500)                     null,
    status           varchar(20)    default 'PENDING' not null,
    del_flag         char           default '0'       not null,
    create_by        varchar(64)    default ''        null comment '创建者',
    create_time      datetime                         null comment '创建时间',
    update_by        varchar(64)    default ''        null comment '更新者',
    update_time      datetime                         null comment '更新时间',
    remark           varchar(500)                     null comment '备注',
    constraint uk_os_operation_seq
        unique (order_detail_id, operation_seq)
)
    comment '委外工序明细表' charset = utf8mb4;

create index idx_os_operation_order
    on os_order_operation (order_id);

create table os_outside_warehouse
(
    id                bigint                        not null
        primary key,
    supplier_id       bigint                        not null,
    supplier_name     varchar(128)                  null,
    warehouse_site_id bigint                        not null,
    warehouse_name    varchar(128)                  null,
    status            varchar(20) default 'ENABLED' not null,
    del_flag          char        default '0'       not null,
    create_by         varchar(64) default ''        null comment '创建者',
    create_time       datetime                      null comment '创建时间',
    update_by         varchar(64) default ''        null comment '更新者',
    update_time       datetime                      null comment '更新时间',
    remark            varchar(500)                  null comment '备注',
    constraint uk_os_outside_supplier
        unique (supplier_id),
    constraint uk_os_outside_warehouse
        unique (warehouse_site_id)
)
    comment '供应商外协仓映射表' charset = utf8mb4;

create table os_qc_record
(
    id                bigint                           not null
        primary key,
    qc_no             varchar(96)                      not null comment '收货单号-QC-行号，列宽预留拼接长度',
    receipt_id        bigint                           not null,
    receipt_detail_id bigint                           not null,
    order_id          bigint                           not null,
    order_detail_id   bigint                           not null,
    baseline_id       bigint                           null,
    material_id       bigint                           not null,
    material_code     varchar(64)                      null,
    material_name     varchar(128)                     null,
    inspection_qty    decimal(18, 6)                   not null,
    qualified_qty     decimal(18, 6) default 0.000000  not null,
    rejected_qty      decimal(18, 6) default 0.000000  not null,
    scrap_qty         decimal(18, 6) default 0.000000  not null,
    duty_party        varchar(20)                      null comment 'COMPANY/SUPPLIER',
    dispose_method    varchar(20)                      null comment 'REWORK/CONCESSION/SCRAP',
    qc_result         varchar(20)    default 'PENDING' not null,
    inspect_by        varchar(64)                      null,
    inspect_time      datetime                         null,
    create_by         varchar(64)    default ''        null comment '创建者',
    create_time       datetime                         null comment '创建时间',
    update_by         varchar(64)    default ''        null comment '更新者',
    update_time       datetime                         null comment '更新时间',
    remark            varchar(500)                     null comment '备注',
    constraint uk_os_qc_no
        unique (qc_no),
    constraint uk_os_qc_receipt_detail
        unique (receipt_detail_id)
)
    comment '委外质检记录表' charset = utf8mb4;

create index idx_os_qc_order
    on os_qc_record (order_id, qc_result);

create table os_receipt
(
    id             bigint                      not null
        primary key,
    receipt_no     varchar(64)                 not null,
    order_id       bigint                      not null,
    supplier_id    bigint                      not null,
    warehouse_id   bigint                      not null,
    receipt_date   date                        not null,
    receipt_status varchar(20) default 'DRAFT' not null,
    confirmed_by   varchar(64)                 null,
    confirmed_time datetime                    null,
    del_flag       char        default '0'     not null,
    create_by      varchar(64) default ''      null comment '创建者',
    create_time    datetime                    null comment '创建时间',
    update_by      varchar(64) default ''      null comment '更新者',
    update_time    datetime                    null comment '更新时间',
    remark         varchar(500)                null comment '备注',
    constraint uk_os_receipt_no
        unique (receipt_no)
)
    comment '委外收货单主表' charset = utf8mb4;

create index idx_os_receipt_order
    on os_receipt (order_id, receipt_status);

create table os_receipt_detail
(
    id                 bigint                           not null
        primary key,
    receipt_id         bigint                           not null,
    line_no            int                              not null,
    order_detail_id    bigint                           not null,
    order_operation_id bigint                           null,
    material_id        bigint                           not null,
    material_code      varchar(64)                      null,
    material_name      varchar(128)                     null,
    spec_model         varchar(128)                     null,
    unit_id            bigint                           null,
    unit_name          varchar(32)                      null,
    qty                decimal(18, 6)                   not null comment '报检量',
    qualified_qty      decimal(18, 6) default 0.000000  not null,
    rejected_qty       decimal(18, 6) default 0.000000  not null,
    scrap_qty          decimal(18, 6) default 0.000000  not null,
    lot_no             varchar(64)                      null,
    location_site_id   bigint                           not null,
    backflush_status   varchar(20)    default 'PENDING' not null,
    qc_required        char           default '0'       not null,
    qc_record_id       bigint                           null,
    create_by          varchar(64)    default ''        null comment '创建者',
    create_time        datetime                         null comment '创建时间',
    update_by          varchar(64)    default ''        null comment '更新者',
    update_time        datetime                         null comment '更新时间',
    remark             varchar(500)                     null comment '备注',
    constraint uk_os_receipt_detail_line
        unique (receipt_id, line_no)
)
    comment '委外收货单明细表' charset = utf8mb4;

create index idx_os_receipt_detail_order
    on os_receipt_detail (order_detail_id);

create table os_reconcile_statement
(
    id               bigint                         not null
        primary key,
    statement_no     varchar(64)                    not null,
    supplier_id      bigint                         not null,
    supplier_name    varchar(128)                   null,
    period varchar (7) not null comment 'yyyy-MM',
    total_amount     decimal(18, 2) default 0.00    not null,
    deduct_amount    decimal(18, 2) default 0.00    not null,
    adjust_amount    decimal(18, 2) default 0.00    not null,
    payable_amount   decimal(18, 2) default 0.00    not null,
    invoice_no       varchar(64)                    null,
    invoice_date     date                           null,
    paid_amount      decimal(18, 2) default 0.00    not null,
    statement_status varchar(20)    default 'DRAFT' not null,
    confirmed_by     varchar(64)                    null,
    confirmed_time   datetime                       null,
    del_flag         char           default '0'     not null,
    create_by        varchar(64)    default ''      null comment '创建者',
    create_time      datetime                       null comment '创建时间',
    update_by        varchar(64)    default ''      null comment '更新者',
    update_time      datetime                       null comment '更新时间',
    remark           varchar(500)                   null comment '备注',
    constraint uk_os_statement_no
        unique (statement_no),
    constraint uk_os_statement_supplier_period
        unique (supplier_id, period)
)
    comment '委外月度对账单主表' charset = utf8mb4;

create table prod_insp_plan
(
    id                  bigint                         not null comment '主键（雪花ID）'
        primary key,
    plan_code           varchar(64)                    not null comment '计划编号（编码中心 PROD_INSP_PLAN 发号）',
    plan_name           varchar(128)                   not null comment '计划名称',
    plan_type           varchar(20) default 'PRODUCT'  not null comment '计划类型：字典 prod_insp_plan_type（PRODUCT/EQUIPMENT/MAINTENANCE）',
    target_type         varchar(32)                    not null comment '巡检对象类型：字典 prod_insp_target_type（PROD_ORDER/MATERIAL）',
    target_id           bigint                         not null comment '巡检对象主ID（生产工单ID/物料ID）',
    target_code         varchar(64)                    not null comment '巡检对象编码快照',
    target_name         varchar(128)                   not null comment '巡检对象名称快照',
    material_id         bigint                         null comment '关联产品/物料ID（material.id）',
    material_code       varchar(64)                    null comment '物料编码快照',
    material_name       varchar(128)                   null comment '物料名称快照',
    prod_order_id       bigint                         null comment '关联生产工单ID（production_order.id）',
    prod_order_no       varchar(64)                    null comment '生产工单号快照',
    process_id          bigint                         null comment '预留：生产工序ID（V1 无工序主档，不填）',
    process_name        varchar(64)                    null comment '预留：生产工序名称快照',
    baseline_id         bigint                         not null comment '关联检验标准ID（quality_baseline.id）',
    baseline_name       varchar(128)                   not null comment '检验标准名称快照',
    rule_type           varchar(20)                    not null comment '时间规则：字典 prod_insp_rule_type（INTERVAL/FIXED_TIME/SHIFT）',
    interval_value      int                            null comment '固定间隔数值（rule_type=INTERVAL 必填）',
    interval_unit       varchar(16) default 'MINUTE'   null comment '间隔单位：字典 prod_insp_interval_unit（MINUTE/HOUR/DAY）',
    fixed_times         varchar(255)                   null comment '每日固定时间点 JSON 数组（rule_type=FIXED_TIME 必填）',
    shift_codes         varchar(255)                   null comment '班次编码 JSON 数组（rule_type=SHIFT 必填）',
    exec_condition      varchar(20) default 'CALENDAR' not null comment '执行条件：CALENDAR 自然时间',
    first_exec_time     datetime(3)                    not null comment '首次执行基准时间',
    effective_start     date                           not null comment '计划生效开始日期',
    effective_end       date                           null comment '计划生效结束日期（空=长期有效）',
    allow_delay_minutes int         default 30         not null comment '允许延迟分钟数（超过标记逾期）',
    assign_mode         varchar(20) default 'USER'     not null comment '任务分配方式：字典 prod_insp_assign_mode（USER/ROLE）',
    owner_id            bigint                         not null comment '计划/默认执行负责人ID（sys_user.user_id）',
    owner_name          varchar(64)                    not null comment '负责人姓名快照',
    overdue_policy      varchar(20) default 'REMIND'   not null comment '逾期策略：字典 prod_insp_overdue_policy（REMIND/ESCALATE）',
    plan_status         varchar(20) default 'DRAFT'    not null comment '计划状态：字典 prod_insp_plan_status（DRAFT/ENABLED/DISABLED）',
    last_scheduled_at   datetime(3)                    null comment '最近一次已排程生成到的时间点',
    next_scheduled_at   datetime(3)                    null comment '预计下一次执行时间',
    remark              varchar(500)                   null comment '备注',
    del_flag            char        default '0'        not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64) default ''         null comment '创建者',
    create_time         datetime(3)                    null comment '创建时间',
    update_by           varchar(64) default ''         null comment '更新者',
    update_time         datetime(3)                    null comment '更新时间',
    constraint uk_prod_insp_plan_code
        unique (plan_code)
)
    comment '生产巡检计划主表';

create index idx_prod_insp_plan_owner
    on prod_insp_plan (owner_id);

create index idx_prod_insp_plan_schedule
    on prod_insp_plan (plan_status, effective_start, effective_end);

create table prod_insp_plan_history
(
    id            bigint                 not null comment '主键（雪花ID）'
        primary key,
    plan_id       bigint                 not null comment '关联计划ID（prod_insp_plan.id）',
    version_no    int                    not null comment '变更版本号（同计划内自增）',
    change_type   varchar(32)            not null comment '变更动作：CREATE/UPDATE/ENABLE/DISABLE',
    snapshot_json json                   not null comment '变更后计划完整配置快照',
    operator_by   varchar(64) default '' null comment '操作人',
    remark        varchar(500)           null comment '备注',
    create_by     varchar(64) default '' null comment '创建者',
    create_time   datetime(3)            null comment '记录时间',
    update_by     varchar(64) default '' null comment '更新者',
    update_time   datetime(3)            null comment '更新时间'
)
    comment '巡检计划变更历史快照表';

create index idx_prod_insp_plan_hist
    on prod_insp_plan_history (plan_id, version_no);

create table prod_insp_task
(
    id                  bigint                        not null comment '主键（雪花ID）'
        primary key,
    task_no             varchar(64)                   not null comment '任务编号（编码中心 PROD_INSP_TASK 发号）',
    schedule_unique_key varchar(128)                  not null comment '排程唯一防重键（{plan_id}_{yyyyMMddHHmm}）',
    plan_id             bigint                        not null comment '来源巡检计划ID（prod_insp_plan.id）',
    plan_code           varchar(64)                   not null comment '计划编号快照',
    plan_name           varchar(128)                  not null comment '计划名称快照',
    plan_snapshot_json  json                          not null comment '任务生成时的计划规则与对象快照',
    task_type           varchar(20) default 'PRODUCT' not null comment '任务类型：字典 prod_insp_plan_type',
    material_id         bigint                        null comment '产品/物料ID',
    material_code       varchar(64)                   null comment '产品编码快照',
    material_name       varchar(128)                  null comment '产品名称快照',
    prod_order_id       bigint                        null comment '生产工单ID',
    prod_order_no       varchar(64)                   null comment '生产工单号快照',
    process_id          bigint                        null comment '预留：生产工序ID',
    process_name        varchar(64)                   null comment '预留：生产工序名称快照',
    baseline_id         bigint                        not null comment '检验标准ID（quality_baseline.id）',
    scheduled_at        datetime(3)                   not null comment '计划执行时间',
    deadline_at         datetime(3)                   not null comment '最晚允许完成时间（scheduled_at + allow_delay_minutes）',
    is_overdue          char        default '0'       not null comment '是否逾期（独立于生命周期状态：0正常 1已逾期）',
    inspector_id        bigint                        null comment '指定/当前执行人ID',
    inspector_name      varchar(64)                   null comment '执行人姓名',
    task_status         varchar(20) default 'PENDING' not null comment '任务状态：字典 prod_insp_task_status（PENDING/IN_PROGRESS/COMPLETED/CANCELLED）',
    started_at          datetime(3)                   null comment '实际开始执行时间',
    completed_at        datetime(3)                   null comment '实际提交完成时间',
    biz_result          varchar(20) default 'NONE'    null comment '业务结论：字典 prod_insp_biz_result（NONE/PASS/FAIL）',
    qc_insp_id          bigint                        null comment '预留：关联质量检验批ID（IPQC 不落 quality_insp_lot）',
    qc_insp_no          varchar(64)                   null comment '预留：关联质量检验单号快照',
    qc_ncr_id           bigint                        null comment '不合格时关联NCR单据ID（quality_ncr.id）',
    qc_ncr_no           varchar(64)                   null comment '关联NCR单号快照',
    exec_remark         varchar(500)                  null comment '现场执行备注/异常总述',
    remark              varchar(500)                  null comment '备注',
    del_flag            char        default '0'       not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64) default ''        null comment '创建者',
    create_time         datetime(3)                   null comment '任务生成时间',
    update_by           varchar(64) default ''        null comment '更新者',
    update_time         datetime(3)                   null comment '更新时间',
    constraint uk_prod_insp_task_no
        unique (task_no),
    constraint uk_prod_insp_task_schedule
        unique (schedule_unique_key)
)
    comment '生产巡检任务主表';

create index idx_prod_insp_task_inspector
    on prod_insp_task (inspector_id, task_status);

create index idx_prod_insp_task_plan_time
    on prod_insp_task (plan_id, scheduled_at);

create index idx_prod_insp_task_status
    on prod_insp_task (task_status, is_overdue, scheduled_at);

create table prod_insp_task_item
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    task_id           bigint                          not null comment '关联巡检任务ID（prod_insp_task.id）',
    baseline_item_id  bigint                          not null comment '关联检验标准项目ID（quality_item.id）',
    item_code         varchar(64)                     not null comment '检验项目编码快照',
    item_name         varchar(128)                    not null comment '检验项目名称快照',
    value_type        varchar(16) default 'NUMERIC'   not null comment '值类型：字典 prod_insp_value_type（NUMERIC/BOOLEAN/TEXT）',
    standard_val      decimal(18, 6)                  null comment '标准值快照',
    upper_limit       decimal(18, 6)                  null comment '上限值 USL 快照',
    lower_limit       decimal(18, 6)                  null comment '下限值 LSL 快照',
    unit              varchar(32)                     null comment '计量单位快照',
    inspection_method varchar(500)                    null comment '检测标准描述快照',
    is_mandatory      char        default '1'         not null comment '是否必检项：1是 0否',
    measured_val      decimal(18, 6)                  null comment '实际测量数值（定量有效）',
    qualitative_val   varchar(20)                     null comment '定性结果：字典 prod_insp_qualitative_val（NORMAL/ABNORMAL/NA）',
    item_result       varchar(16) default 'UNCHECKED' null comment '单项判定：字典 prod_insp_item_result（UNCHECKED/PASS/FAIL）',
    defect_desc       varchar(500)                    null comment '异常现象描述（不合格时必填）',
    attachment_urls   varchar(1000)                   null comment '现场拍照附件URL（逗号分隔）',
    sort_order        int         default 0           not null comment '排序号',
    remark            varchar(500)                    null comment '备注',
    create_by         varchar(64) default ''          null comment '创建者',
    create_time       datetime(3)                     null comment '创建时间',
    update_by         varchar(64) default ''          null comment '更新者',
    update_time       datetime(3)                     null comment '更新时间'
)
    comment '巡检任务现场实测明细表';

create index idx_prod_insp_item_task
    on prod_insp_task_item (task_id, sort_order);

create table production_order
(
    id                       bigint                              not null comment '主键ID（雪花）'
        primary key,
    mo_no                    varchar(48)                         not null comment '生产工单号（MO-YYYYMM-XXXXX）',
    mo_type                  varchar(24)    default 'STANDARD'   not null comment '类型：STANDARD标准/REWORK返工/TRIAL试产',
    source_type              varchar(24)    default 'MANUAL'     not null comment '来源：SALES_ORDER销售驱动/MRP_PLAN计划/MANUAL手工',
    source_order_id          bigint                              null comment '来源销售订单ID',
    source_order_no          varchar(48)                         null comment '来源销售订单号',
    mrp_batch_no             varchar(64)                         null comment '关联MRP运算批次号',
    mrp_suggestion_id        bigint                              null comment '关联MRP生产建议ID（合单时记录主建议）',
    parent_order_id          bigint                              null comment '父生产工单ID（顶级为NULL）',
    parent_order_no          varchar(48)                         null comment '父生产工单号快照',
    bom_level                int            default 0            not null comment 'BOM层级（0=顶层）',
    time_fence_locked        tinyint(1)     default 0            not null comment '是否需求冻结期锁定：0否 1是',
    source_line_id           bigint                              null comment '来源销售订单行ID',
    product_id               bigint                              not null comment '产成品物料ID',
    product_code             varchar(64)                         not null comment '产品编码',
    product_name             varchar(128)                        not null comment '产品名称',
    spec_model               varchar(120)                        null comment '规格型号',
    base_unit_id             bigint                              null comment '基本计量单位ID',
    base_uom                 varchar(32)                         null comment '基本单位名称快照',
    bom_id                   bigint                              null comment 'BOM ID（material_bom.id）',
    bom_version              varchar(32)                         null comment 'BOM 版本号',
    workshop_site_id         bigint                              null comment '车间/产线地点ID（site.id）',
    workshop_site_code       varchar(48)                         null comment '产线编码快照',
    workshop_site_name       varchar(120)                        null comment '产线名称快照',
    target_warehouse_site_id bigint                              null comment '成品入库仓库ID（site 仓库节点）',
    target_warehouse_name    varchar(120)                        null comment '成品入库仓库名称快照',
    target_zone_site_id      bigint                              null comment '默认成品库区ID',
    target_location_site_id  bigint                              null comment '默认成品库位ID',
    target_location_code     varchar(48)                         null comment '默认成品库位编码快照',
    plan_qty                 decimal(18, 4)                      not null comment '计划生产数量',
    completed_qty            decimal(18, 4) default 0.0000       not null comment '已完工合格数量',
    scrap_qty                decimal(18, 4) default 0.0000       not null comment '已报废数量',
    plan_start_date          date                                not null comment '计划开工日期',
    plan_end_date            date                                not null comment '计划完工日期',
    actual_start_time        datetime                            null comment '实际开工时间',
    actual_end_time          datetime                            null comment '实际完工时间',
    mo_status                varchar(24)    default 'DRAFT'      not null comment '状态：DRAFT/RELEASED已下达锁料/IN_PROGRESS/PARTIAL_COMPLETED/COMPLETED/CANCELLED',
    material_reserve_status  varchar(24)    default 'UNRESERVED' not null comment '齐套状态：UNRESERVED未锁料/PARTIAL部分缺料/RESERVED全部齐套',
    kitting_shortage_count   int            default 0            not null comment '缺料子件种类数（0=齐套）',
    kitting_released_time    datetime                            null comment '齐套释放时间',
    void_reason              varchar(255)                        null comment '作废原因',
    void_time                datetime                            null comment '作废时间',
    void_by                  varchar(64)                         null comment '作废操作人',
    version                  int            default 0            not null comment '乐观锁版本号',
    last_idempotency_key     varchar(128)                        null comment '最近一次状态流转幂等键',
    priority                 int            default 5            not null comment '优先级（1-9）',
    remark                   varchar(500)                        null comment '备注',
    del_flag                 char           default '0'          not null comment '删除标志（0存在 2删除）',
    create_by                varchar(64)    default ''           null comment '创建人',
    create_time              datetime                            null comment '创建时间',
    update_by                varchar(64)    default ''           null comment '修改人',
    update_time              datetime                            null comment '修改时间',
    constraint uk_mo_no
        unique (mo_no, del_flag),
    constraint chk_mo_plan_qty
        check (`plan_qty` > 0)
)
    comment '生产工单主表';

create index idx_mo_idempotency
    on production_order (last_idempotency_key);

create index idx_mo_mrp_batch
    on production_order (mrp_batch_no);

create index idx_mo_parent
    on production_order (parent_order_id);

create index idx_mo_product
    on production_order (product_id, mo_status);

create index idx_mo_status_kit
    on production_order (mo_status, material_reserve_status);

create table production_order_material
(
    id                      bigint                        not null comment '主键ID（雪花）'
        primary key,
    mo_id                   bigint                        not null comment '生产工单ID（production_order.id）',
    line_no                 int                           not null comment '行号',
    material_id             bigint                        not null comment '原料ID',
    material_code           varchar(64)                   not null comment '原料编码快照',
    material_name           varchar(128)                  not null comment '原料名称快照',
    spec_model              varchar(120)                  null comment '规格型号',
    base_unit_id            bigint                        null comment '基本计量单位ID',
    base_uom                varchar(32)                   null comment '基本单位名称快照',
    unit_usage_qty          decimal(18, 6)                not null comment '单耗定额（每 1 单位产成品用量）',
    scrap_rate              decimal(6, 4)  default 0.0000 not null comment '工艺损耗率（%，与 material_bom_item.scrap_rate 同口径，2.5000 代表 2.5%）',
    required_qty            decimal(18, 4)                not null comment '需求总量',
    reserved_qty            decimal(18, 4) default 0.0000 not null comment '已锁料预占量',
    issued_qty              decimal(18, 4) default 0.0000 not null comment '已领料出库量',
    returned_qty            decimal(18, 4) default 0.0000 not null comment '已退料量',
    issue_warehouse_site_id bigint                        null comment '发料仓库ID（site 仓库节点）',
    issue_warehouse_name    varchar(120)                  null comment '发料仓库名称快照',
    supply_type             varchar(24)    default 'PICK' not null comment '供料方式：PICK领料/BACKFLUSH倒冲',
    remark                  varchar(255)                  null comment '备注',
    del_flag                char           default '0'    not null comment '删除标志（0存在 2删除）',
    create_by               varchar(64)    default ''     null comment '创建人',
    create_time             datetime                      null comment '创建时间',
    update_by               varchar(64)    default ''     null comment '修改人',
    update_time             datetime                      null comment '修改时间',
    constraint uk_mom_line
        unique (mo_id, line_no, del_flag)
)
    comment '生产工单BOM展开用料需求表';

create index idx_mom_material
    on production_order_material (material_id);

create table production_order_mrp_rel
(
    id              bigint                                   not null comment '主键ID（雪花）'
        primary key,
    order_id        bigint                                   not null comment '生产工单ID',
    order_no        varchar(48)                              not null comment '生产工单号',
    plan_run_id     bigint                                   null comment 'MRP运算批次ID',
    mrp_batch_no    varchar(64)                              null comment 'MRP批次号',
    suggestion_id   bigint                                   not null comment '生产建议ID',
    suggestion_no   varchar(48)                              null comment '生产建议号',
    bom_level       int            default 0                 not null comment 'BOM层级',
    suggested_qty   decimal(18, 6) default 0.000000          not null comment '并入本工单的建议数量',
    idempotency_key varchar(128)                             null comment '下推幂等键',
    create_by       varchar(64)    default ''                null comment '创建者',
    create_time     datetime       default CURRENT_TIMESTAMP null comment '创建时间',
    constraint uk_pomr_suggestion
        unique (suggestion_id)
)
    comment '生产工单与MRP生产建议关联表';

create index idx_pomr_batch
    on production_order_mrp_rel (mrp_batch_no);

create index idx_pomr_order
    on production_order_mrp_rel (order_id);

create table production_order_state_log
(
    id                   bigint                                not null comment '主键ID（雪花）'
        primary key,
    order_id             bigint                                not null comment '生产工单ID',
    order_no             varchar(48)                           not null comment '生产工单号',
    event_code           varchar(64)                           not null comment '事件编码：RELEASE/PICK/REPORT/COMPLETE/VOID/MRP_PUSH_CREATE/MRP_RECALC_TRIGGER',
    from_mo_status       varchar(32)                           null comment '变更前工单状态',
    to_mo_status         varchar(32)                           null comment '变更后工单状态',
    from_kit_status      varchar(32)                           null comment '变更前齐套状态',
    to_kit_status        varchar(32)                           null comment '变更后齐套状态',
    idempotency_key      varchar(128)                          null comment '幂等键',
    mrp_recalc_triggered tinyint(1)  default 0                 not null comment '是否触发MRP重算：0否 1是',
    mrp_batch_no         varchar(64)                           null comment '触发或关联的MRP批次号',
    ext_payload          json                                  null comment '扩展上下文',
    operator             varchar(64) default ''                null comment '操作人',
    operate_time         datetime    default CURRENT_TIMESTAMP not null comment '操作时间',
    constraint uk_mosl_order_key
        unique (order_id, idempotency_key)
)
    comment '生产工单状态流转与MRP联动审计日志表';

create index idx_mosl_order
    on production_order_state_log (order_id);

create index idx_mosl_time
    on production_order_state_log (operate_time);

create table production_work_report
(
    id                    bigint                        not null comment '主键ID（雪花）'
        primary key,
    report_no             varchar(48)                   not null comment '报工单号（RPT-YYYYMM-XXXXX，编码中心 WORK_REPORT 发号）',
    mo_id                 bigint                        not null comment '生产工单ID（production_order.id）',
    mo_no                 varchar(48)                   not null comment '生产工单号快照',
    operation_seq         int            default 10     not null comment '工序序号（同 BOM 行号口径，10 步进）',
    operation_name        varchar(64)                   null comment '工序名称',
    workstation_site_id   bigint                        null comment '工位/产线地点ID（site.id）',
    workstation_site_name varchar(120)                  null comment '工位名称快照',
    equipment_code        varchar(64)                   null comment '设备编码（CNERP 设备台账口径，可空）',
    operator_name         varchar(64)                   null comment '报工人',
    qualified_qty         decimal(18, 4) default 0.0000 not null comment '本次合格数量',
    scrap_qty             decimal(18, 4) default 0.0000 not null comment '本次报废数量',
    work_hours            decimal(10, 2) default 0.00   not null comment '实际工时（小时）',
    report_time           datetime                      not null comment '报工时间',
    remark                varchar(500)                  null comment '备注',
    del_flag              char           default '0'    not null comment '删除标志（0存在 2删除）',
    create_by             varchar(64)    default ''     null comment '创建人',
    create_time           datetime                      null comment '创建时间',
    update_by             varchar(64)    default ''     null comment '修改人',
    update_time           datetime                      null comment '修改时间',
    constraint uk_pwr_report_no
        unique (report_no, del_flag),
    constraint chk_pwr_qty_nonneg
        check ((`qualified_qty` >= 0) and (`scrap_qty` >= 0))
)
    comment '生产工序报工记录表';

create index idx_pwr_mo
    on production_work_report (mo_id, operation_seq);

create table purchase_order
(
    id             bigint                       not null comment '主键（雪花ID）'
        primary key,
    po_no          varchar(64)                  not null comment '采购订单号',
    supplier_id    bigint                       not null comment '供应商ID（supplier.id）',
    buyer_user_id  bigint                       null comment '采购员用户ID',
    order_date     date                         not null comment '下单日期',
    delivery_date  date                         null comment '约定交货日期（CNERP历史单按发单日期+交期天数推算，条件码或空值为空）',
    currency       varchar(16)    default 'CNY' not null comment '结算币种',
    tax_rate       decimal(6, 2)  default 13.00 not null comment '税率（%）',
    untaxed_amount decimal(18, 2) default 0.00  not null comment '不含税总金额',
    tax_amount     decimal(18, 2) default 0.00  not null comment '税额合计',
    total_amount   decimal(18, 2) default 0.00  not null comment '含税总金额',
    payment_days   int            default 30    not null comment '结算账期（天）',
    audit_status   char           default '0'   not null comment '审批状态（0草稿 1审批中 2已生效 3已驳回）',
    po_status      char           default '0'   not null comment '执行状态（0待执行 1部分到货 2已完成 3已关闭）',
    del_flag       char           default '0'   not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64)    default ''    null comment '创建者',
    create_time    datetime                     null comment '创建时间',
    update_by      varchar(64)    default ''    null comment '更新者',
    update_time    datetime                     null comment '更新时间',
    remark         varchar(500)                 null comment '备注',
    version        int            default 0     not null comment '乐观锁版本号',
    c_code         char                         null comment 'CNERP厂区代码',
    buyer_code     varchar(10)                  null comment 'CNERP采购员编号',
    unit_code      varchar(3)                   null comment 'CNERP币别原值',
    payment_code   varchar(3)                   null comment 'CNERP付款条件代码',
    cont_no        varchar(15)                  null comment '合约编号',
    source_status  char                         null comment 'CNERP状态（Y有效 P处理中 D删除 X作废）',
    outsource      char                         null comment '是否外包（Y是）',
    freight_code   varchar(2)                   null comment '运费条件',
    delivery_code  varchar(2)                   null comment '交货条件',
    tax_type       varchar(2)                   null comment '税别',
    im_ticket      varchar(12)                  null comment '工单编号',
    mrptype        char                         null comment 'MRP采购单（Y是）',
    up_rc          char                         null comment '更改记录',
    up_dt          varchar(8)                   null comment '更改日期（源YYYYMMDD）',
    up_nm          varchar(20)                  null comment '更改人员',
    constraint uk_po_no
        unique (po_no)
)
    comment '采购订单主表' charset = utf8mb4;

create index idx_create_time
    on purchase_order (create_time, id);

create index idx_delivery_date
    on purchase_order (delivery_date);

create index idx_order_date
    on purchase_order (order_date);

create index idx_supplier_id
    on purchase_order (supplier_id);

create table purchase_order_item
(
    id             bigint                          not null comment '主键（雪花ID）'
        primary key,
    po_id          bigint                          not null comment '采购订单主表ID（purchase_order.id）',
    pr_item_id     bigint                          null comment '来源采购申请明细ID（purchase_requisition_item.id）',
    line_no        int                             not null comment '行号',
    material_id    bigint                          not null comment '物料ID（material.id）',
    unit_id        bigint                          not null comment '采购计量单位ID',
    order_qty      decimal(18, 6)                  not null comment '订购数量',
    unit_price     decimal(18, 6) default 0.000000 not null comment '含税单价',
    tax_rate       decimal(6, 2)  default 13.00    not null comment '行税率（%）',
    untaxed_amount decimal(18, 2) default 0.00     not null comment '行不含税金额',
    tax_amount     decimal(18, 2) default 0.00     not null comment '行税额',
    total_amount   decimal(18, 2) default 0.00     not null comment '行含税金额',
    delivery_date  date                            null comment '行交货日期',
    received_qty   decimal(18, 6) default 0.000000 not null comment '累计已收货数量',
    qualified_qty  decimal(18, 6) default 0.000000 not null comment '累计合格入库数量',
    line_status    char           default '0'      not null comment '行状态（0待到货 1部分到货 2已完成 3已关闭）',
    asset_flag     char           default '0'      not null comment '资产类采购（1是 0否）',
    asset_category varchar(32)                     null comment '资产大类：字典 erp_asset_category',
    create_by      varchar(64)    default ''       null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)    default ''       null comment '更新者',
    update_time    datetime                        null comment '更新时间',
    remark         varchar(500)                    null comment '备注',
    source_price   decimal(18, 6)                  null comment 'CNERP采购单价原值（未税/含税见includetax）',
    vc_price       decimal(18, 6)                  null comment 'CNERP验收单价',
    w_price        decimal(18, 6)                  null comment 'CNERP未税单价',
    um_code        varchar(2)                      null comment 'CNERP计量单位原值',
    um1_code       varchar(2)                      null comment 'CNERP第二计量单位原值',
    includetax     char                            null comment 'CNERP单价是否含税（Y是）',
    po_qty1        decimal(18, 6)                  null comment '第二单位订购数量',
    ship1          decimal(18, 6)                  null comment '第二单位累计已交数量',
    bal            decimal(18, 6)                  null comment 'CNERP结余数量',
    bal1           decimal(18, 6)                  null comment '第二单位结余数量',
    vc_ticket      varchar(12)                     null comment 'CNERP验收单号',
    im_ticket      varchar(12)                     null comment 'CNERP工单编号',
    set4           decimal(18, 6)                  null comment 'CNERP扩展数值字段',
    constraint uk_po_line
        unique (po_id, line_no)
)
    comment '采购订单明细表' charset = utf8mb4;

create index idx_material_id
    on purchase_order_item (material_id);

create index idx_po_item_asset
    on purchase_order_item (asset_flag, asset_category);

create index idx_po_mat
    on purchase_order_item (po_id, material_id);

create index idx_pr_item_id
    on purchase_order_item (pr_item_id);

create table purchase_receipt
(
    id               bigint                  not null comment '主键（雪花ID）'
        primary key,
    receipt_no       varchar(64)             not null comment '采购收货单号',
    po_id            bigint                  null comment '采购订单主表ID（单订单收料；跨单/无明细的历史单为空）',
    supplier_id      bigint                  not null comment '供应商ID（supplier.id）',
    receipt_date     date                    not null comment '收货日期',
    delivery_note_no varchar(64)             null comment '供应商送货单号',
    receipt_status   char        default '0' not null comment '单据状态（0草稿 1待质检/待入库 2已入库 3已作废）',
    del_flag         char        default '0' not null comment '删除标志（0存在 2删除）',
    create_by        varchar(64) default ''  null comment '创建者',
    create_time      datetime                null comment '创建时间',
    update_by        varchar(64) default ''  null comment '更新者',
    update_time      datetime                null comment '更新时间',
    remark           varchar(500)            null comment '备注',
    c_code           char                    null comment 'CNERP厂区代码（非空表示历史导入单）',
    source_code      varchar(2)              null comment 'CNERP单据代码（RA收料 RE退货）',
    unit_code        varchar(3)              null comment 'CNERP币别原值（RMB/USD/JPY/EUR）',
    currency         char(3)                 null comment '币别（RMB折算CNY）',
    exchange_rate    decimal(18, 6)          null comment '汇率（主档为空时取明细唯一汇率）',
    tax_rate         decimal(8, 2)           null comment '税点',
    tax_type         varchar(2)              null comment '税率代码',
    orig_amount      decimal(18, 2)          null comment '原币金额（源oamt，未税）',
    orig_tax_amount  decimal(18, 2)          null comment '原币税额（源otax）',
    untaxed_amount   decimal(18, 2)          null comment '本币未税金额（源amt）',
    tax_amount       decimal(18, 2)          null comment '本币税额（源tax）',
    total_amount     decimal(18, 2)          null comment '本币价税合计（amt+tax）',
    includetax       char                    null comment '是否含税（Y是）',
    outsource        char                    null comment '是否外包（Y是）',
    payment_code     varchar(3)              null comment '付款条件代码',
    freight_code     varchar(2)              null comment '运费条件',
    delivery_code    varchar(2)              null comment '交货条件',
    source_status    char                    null comment 'CNERP状态（Y有效 D/X作废 空=作废）',
    up_dt            varchar(8)              null comment '更改日期（源YYYYMMDD）',
    up_nm            varchar(20)             null comment '更改人员',
    constraint uk_receipt_no
        unique (receipt_no)
)
    comment '采购到货收货单主表' charset = utf8mb4;

create index idx_c_code_create
    on purchase_receipt (c_code, create_time, id);

create index idx_po_id
    on purchase_receipt (po_id);

create index idx_receipt_date
    on purchase_receipt (receipt_date);

create index idx_supplier_id
    on purchase_receipt (supplier_id);

create table purchase_receipt_item
(
    id              bigint                          not null comment '主键（雪花ID）'
        primary key,
    receipt_id      bigint                          not null comment '采购收货单主表ID（purchase_receipt.id）',
    po_item_id      bigint                          null comment '采购订单明细ID（源订单行已删除/无匹配时为空）',
    line_no         int                             not null comment '行号',
    material_id     bigint                          not null comment '物料ID（material.id）',
    unit_id         bigint                          not null comment '计量单位ID',
    arrival_qty     decimal(18, 6)                  not null comment '本次到货数量',
    qualified_qty   decimal(18, 6) default 0.000000 not null comment '合格数量',
    unqualified_qty decimal(18, 6) default 0.000000 not null comment '不合格数量',
    rejected_qty    decimal(18, 6) default 0.000000 not null comment '拒收/退回数量',
    warehouse_id    bigint                          null comment '入库仓库ID',
    location_id     bigint                          null comment '入库库位ID',
    batch_no        varchar(64)                     null comment '批次号',
    create_by       varchar(64)    default ''       null comment '创建者',
    create_time     datetime                        null comment '创建时间',
    update_by       varchar(64)    default ''       null comment '更新者',
    update_time     datetime                        null comment '更新时间',
    remark          varchar(500)                    null comment '备注',
    po_ticket       varchar(12)                     null comment 'CNERP采购订单编号（明细行归属，跨单收料以此为准）',
    source_code     varchar(2)                      null comment 'CNERP单据代码（RA收料 RE退货）',
    rp_ticket       varchar(12)                     null comment '验收单号',
    datt            varchar(8)                      null comment '收料日期（源YYYYMMDD）',
    pdatt           varchar(8)                      null comment '验收日期（源YYYYMMDD）',
    dat             varchar(8)                      null comment '订单交期（源YYYYMMDD）',
    im_ticket       varchar(12)                     null comment '工令编号',
    in_no           varchar(50)                     null comment '进口报单编号',
    area            varchar(5)                      null comment '仓别',
    um_code         varchar(2)                      null comment 'CNERP计量单位原值（um1）',
    unit_code       varchar(3)                      null comment 'CNERP币别原值',
    invoice_no      varchar(10)                     null comment '发票编号',
    includetax      char                            null comment '是否含税（Y是）',
    outsource       char                            null comment '是否外包（Y是）',
    price           decimal(18, 6)                  null comment '源单价（原币）',
    vc_price        decimal(18, 6)                  null comment '合约单价',
    po_price        decimal(18, 6)                  null comment '采购单价',
    ra_price        decimal(18, 6)                  null comment '进料单价',
    qty1            decimal(18, 6)                  null comment '收料换算数量',
    pass1           decimal(18, 6)                  null comment '验收换算数量',
    npass1          decimal(18, 6)                  null comment '退货换算数量',
    bal             decimal(18, 6)                  null comment '未收数量',
    bal1            decimal(18, 6)                  null comment '未收换算数量',
    rate            decimal(18, 6)                  null comment '汇率（明细行实际使用值）',
    taxrate         decimal(8, 2)                   null comment '税点',
    oamt            decimal(18, 2)                  null comment '原币金额',
    otax            decimal(18, 2)                  null comment '原币税额',
    amt             decimal(18, 2)                  null comment '本币金额',
    tax             decimal(18, 2)                  null comment '本币税额',
    up_rc           char                            null comment '更改记录',
    up_dt           varchar(8)                      null comment '更改日期（源YYYYMMDD）',
    up_nm           varchar(20)                     null comment '更改人员',
    up_tm           varchar(11)                     null comment '更改时间',
    constraint uk_receipt_line
        unique (receipt_id, line_no)
)
    comment '采购到货收货明细表' charset = utf8mb4;

create index idx_material_id
    on purchase_receipt_item (material_id);

create index idx_po_item_id
    on purchase_receipt_item (po_item_id);

create index idx_po_ticket
    on purchase_receipt_item (po_ticket);

create index idx_receipt_mat
    on purchase_receipt_item (receipt_id, material_id);

create table purchase_requisition
(
    id                bigint                  not null comment '主键（雪花ID）'
        primary key,
    pr_no             varchar(64)             not null comment '采购申请单号',
    req_dept_id       bigint                  null comment '申请部门ID',
    applicant_user_id bigint                  null comment '申请人用户ID',
    apply_date        date                    not null comment '申请日期',
    required_date     date                    not null comment '期望到货日期',
    source_type       char        default '1' not null comment '来源类型（1手工申请 2BOM需求试算 3补货预警）',
    source_ref_no     varchar(64)             null comment '来源单据号（如BOM单号/计划单号）',
    audit_status      char        default '0' not null comment '审批状态（0草稿 1审批中 2已通过 3已驳回）',
    pr_status         char        default '0' not null comment '单据状态（0待处理 1部分转单 2已转订单 3已关闭）',
    del_flag          char        default '0' not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64) default ''  null comment '创建者',
    create_time       datetime                null comment '创建时间',
    update_by         varchar(64) default ''  null comment '更新者',
    update_time       datetime                null comment '更新时间',
    remark            varchar(500)            null comment '备注',
    constraint uk_pr_no
        unique (pr_no)
)
    comment '采购申请主表' charset = utf8mb4;

create index idx_apply_date
    on purchase_requisition (apply_date);

create index idx_required_date
    on purchase_requisition (required_date);

create table purchase_requisition_item
(
    id                  bigint                          not null comment '主键（雪花ID）'
        primary key,
    pr_id               bigint                          not null comment '采购申请主表ID（purchase_requisition.id）',
    line_no             int                             not null comment '行号',
    material_id         bigint                          not null comment '物料ID（material.id）',
    unit_id             bigint                          not null comment '计量单位ID',
    apply_qty           decimal(18, 6)                  not null comment '申请数量',
    ordered_qty         decimal(18, 6) default 0.000000 not null comment '已转采购订单数量',
    estimated_price     decimal(18, 6) default 0.000000 null comment '预计含税单价',
    suggest_supplier_id bigint                          null comment '建议供应商ID（supplier.id）',
    required_date       date                            null comment '行期望到货日期',
    line_status         char           default '0'      not null comment '行状态（0待转单 1部分转单 2已完成 3已关闭）',
    create_by           varchar(64)    default ''       null comment '创建者',
    create_time         datetime                        null comment '创建时间',
    update_by           varchar(64)    default ''       null comment '更新者',
    update_time         datetime                        null comment '更新时间',
    remark              varchar(500)                    null comment '备注',
    constraint uk_pr_line
        unique (pr_id, line_no)
)
    comment '采购申请明细表' charset = utf8mb4;

create index idx_material_id
    on purchase_requisition_item (material_id);

create index idx_pr_mat
    on purchase_requisition_item (pr_id, material_id);

create table quality_baseline
(
    id             bigint                                not null comment '主键（雪花ID）'
        primary key,
    baseline_code  varchar(64)                           not null comment '检验标准编码',
    baseline_name  varchar(128)                          not null comment '检验标准名称',
    insp_type      varchar(20)                           not null comment '检验类型：IQC/IPQC/FQC/OQC/RQC',
    material_id    bigint                                null comment '适用物料ID（空=不限）',
    material_code  varchar(64)                           null comment '适用物料编码快照',
    category_id    bigint                                null comment '适用物料分类ID（空=不限）',
    supplier_id    bigint                                null comment '特定供应商ID（空=不限）',
    version        varchar(20)   default 'V1.0'          not null comment '版本号',
    sampling_plan  varchar(32)   default 'GB2828_NORMAL' not null comment '抽样方案：FULL/GB2828_NORMAL/GB2828_TIGHT/GB2828_RELAXED/FIXED',
    aql_major      decimal(8, 4) default 1.0000          null comment '主要缺陷 AQL',
    aql_minor      decimal(8, 4) default 2.5000          null comment '次要缺陷 AQL',
    status         char          default '0'             not null comment '状态：0正常 1停用 2草稿',
    effective_date date                                  null comment '生效日期',
    expiry_date    date                                  null comment '失效日期',
    remark         varchar(500)                          null comment '备注',
    del_flag       char          default '0'             not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64)   default ''              null comment '创建者',
    create_time    datetime                              null comment '创建时间',
    update_by      varchar(64)   default ''              null comment '更新者',
    update_time    datetime                              null comment '更新时间',
    constraint uk_baseline_code_ver
        unique (baseline_code, version)
)
    comment 'QC检验标准基线主表' charset = utf8mb4;

create index idx_baseline_match
    on quality_baseline (insp_type, material_id, supplier_id, status);

create table quality_capa
(
    id                  bigint                           not null comment '主键（雪花ID）'
        primary key,
    capa_no             varchar(64)                      not null comment 'CAPA编号（CAPA + yyyyMM + 4位流水）',
    ncr_id              bigint                           null comment '关联不合格品单ID（quality_ncr.id）',
    capa_type           varchar(16) default 'CORRECTIVE' not null comment '措施类型：CORRECTIVE/PREVENTIVE',
    problem_desc        varchar(1000)                    not null comment '问题描述与背景',
    root_cause_analysis varchar(2000)                    null comment '根本原因深度分析',
    containment_action  varchar(1000)                    null comment '围堵/临时遏制措施',
    corrective_action   varchar(1000)                    null comment '长期纠正/预防行动计划',
    owner_id            bigint                           null comment '责任人ID',
    owner_name          varchar(64)                      null comment '责任人姓名',
    dept_id             bigint                           null comment '责任部门ID',
    supplier_id         bigint                           null comment '责任供应商ID',
    due_date            date                             null comment '计划完成日期',
    actual_finish_date  date                             null comment '实际完成日期',
    verification_result varchar(1000)                    null comment '效果验证结论',
    verifier_id         bigint                           null comment '验证人ID',
    verified_at         datetime                         null comment '验证时间',
    capa_status         varchar(20) default 'OPEN'       not null comment '状态：OPEN/IN_PROGRESS/VERIFYING/CLOSED',
    remark              varchar(500)                     null comment '备注',
    del_flag            char        default '0'          not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64) default ''           null comment '创建者',
    create_time         datetime                         null comment '创建时间',
    update_by           varchar(64) default ''           null comment '更新者',
    update_time         datetime                         null comment '更新时间',
    constraint uk_capa_no
        unique (capa_no)
)
    comment 'QC纠正与预防措施表(CAPA)' charset = utf8mb4;

create index idx_capa_ncr
    on quality_capa (ncr_id);

create index idx_capa_status
    on quality_capa (capa_status, due_date);

create table quality_insp_lot
(
    id                  bigint                                not null comment '主键（雪花ID）'
        primary key,
    insp_no             varchar(64)                           not null comment '检验单号（IQC + yyyyMMdd + 4位流水）',
    insp_type           varchar(20)                           not null comment '检验类型：IQC/IPQC/FQC/OQC/RQC',
    inspection_round    int            default 1              not null comment '检验轮次（V1 固定 1，复检递增）',
    baseline_id         bigint                                null comment '匹配的标准基线ID',
    source_type         varchar(32)                           not null comment '来源单据类型：PURCHASE_RECEIPT/PROD_ORDER/SALES_DELIVERY/STOCK_RECHECK',
    source_id           bigint                                not null comment '来源单据主表ID',
    source_no           varchar(64)                           not null comment '来源单据编号快照',
    source_line_id      bigint                                not null comment '来源单据明细ID',
    source_line_no      varchar(32)                           null comment '来源单据行号快照',
    supplier_id         bigint                                null comment '供应商ID（IQC 场景）',
    supplier_name       varchar(128)                          null comment '供应商名称快照',
    material_id         bigint                                not null comment '物料ID',
    material_code       varchar(64)                           not null comment '物料编码快照',
    material_name       varchar(128)                          not null comment '物料名称快照',
    unit                varchar(32)                           not null comment '计量单位',
    warehouse_id        bigint                                not null comment '仓库ID（site.id，usage=WAREHOUSE）',
    wh_code             varchar(64)                           not null comment '仓库编码快照',
    location_id         bigint                                null comment '主收货库位ID（site.id，usage=BIN）',
    inventory_lot_id    bigint                                not null comment '仓库批次ID（inv_lot.id，无批次为0）',
    batch_no            varchar(64)    default ''             not null comment '批次号快照',
    total_qty           decimal(18, 6) default 0.000000       not null comment '报检总数量',
    sample_qty          decimal(18, 6) default 0.000000       not null comment '应抽检数量',
    qty_pass            decimal(18, 6) default 0.000000       not null comment '判定合格数量',
    qty_rej             decimal(18, 6) default 0.000000       not null comment '判定不合格数量',
    release_qty         decimal(18, 6) default 0.000000       not null comment '已通知仓库实际放行总数',
    insp_status         varchar(20)    default 'PENDING'      not null comment '检验单状态：PENDING/IN_PROGRESS/COMPLETED/CANCELLED',
    insp_result         varchar(20)    default 'NONE'         null comment '质量判定结论：NONE/PASS/PARTIAL_PASS/REJECT/CONCESSION',
    expected_release_at datetime                              null comment '预计检验完成放行时间（供 MRP 未来供应）',
    release_status      varchar(20)    default 'NOT_RELEASED' not null comment '库存放行状态：NOT_RELEASED/PARTIAL_RELEASED/RELEASED/FAILED',
    last_release_at     datetime                              null comment '最近一次执行库存放行时间',
    inspector_id        bigint                                null comment '检验员ID',
    inspector_name      varchar(64)                           null comment '检验员姓名',
    inspected_at        datetime                              null comment '检验完成判定时间',
    idempotency_key     varchar(64)                           not null comment '来源业务触发幂等键（防重复建批）',
    remark              varchar(500)                          null comment '备注',
    del_flag            char           default '0'            not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64)    default ''             null comment '创建者',
    create_time         datetime                              null comment '创建时间',
    update_by           varchar(64)    default ''             null comment '更新者',
    update_time         datetime                              null comment '更新时间',
    constraint uk_insp_lot_idempotency
        unique (idempotency_key),
    constraint uk_insp_no
        unique (insp_no)
)
    comment 'QC检验批主表' charset = utf8mb4;

create index idx_insp_lot_inv_lot
    on quality_insp_lot (inventory_lot_id);

create index idx_insp_lot_material
    on quality_insp_lot (material_id, insp_status);

create index idx_insp_lot_mrp_supply
    on quality_insp_lot (release_status, expected_release_at);

create index idx_insp_lot_source
    on quality_insp_lot (source_type, source_id, source_line_id);

create table quality_insp_result
(
    id              bigint                           not null comment '主键（雪花ID）'
        primary key,
    insp_id         bigint                           not null comment '检验批ID（quality_insp_lot.id）',
    item_id         bigint                           not null comment '检验项目ID（quality_item.id）',
    item_code       varchar(64)                      not null comment '检验项目编码快照',
    item_name       varchar(128)                     not null comment '检验项目名称快照',
    sample_seq      int            default 1         not null comment '样本序号（汇总记录为0）',
    value_type      varchar(16)    default 'NUMERIC' not null comment '值类型：NUMERIC/BOOLEAN/TEXT',
    measured_val    decimal(18, 6)                   null comment '实测数值',
    measured_text   varchar(255)                     null comment '实测文本/外观描述',
    standard_val    decimal(18, 6)                   null comment '标准值快照',
    upper_limit     decimal(18, 6)                   null comment '上限值快照',
    lower_limit     decimal(18, 6)                   null comment '下限值快照',
    item_result     varchar(16)    default 'PASS'    not null comment '单项判定：PASS/FAIL',
    defect_qty      decimal(18, 6) default 0.000000  not null comment '该项发现不良数量',
    defect_code     varchar(64)                      null comment '不良现象代码',
    defect_desc     varchar(500)                     null comment '不良现象描述',
    attachment_urls varchar(1000)                    null comment '检测图片/附件URL',
    remark          varchar(500)                     null comment '备注',
    create_by       varchar(64)    default ''        null comment '创建者',
    create_time     datetime                         null comment '创建时间',
    update_by       varchar(64)    default ''        null comment '更新者',
    update_time     datetime                         null comment '更新时间'
)
    comment 'QC检验实测结果记录表' charset = utf8mb4;

create index idx_result_insp_item
    on quality_insp_result (insp_id, item_id, sample_seq);

create table quality_insp_stock_link
(
    id               bigint                           not null comment '主键（雪花ID）'
        primary key,
    insp_id          bigint                           not null comment 'QC检验批ID（quality_insp_lot.id）',
    stock_id         bigint                           not null comment '仓库库存余额ID（inv_balance.id）',
    warehouse_id     bigint                           not null comment '仓库ID（site.id）',
    location_id      bigint                           not null comment '库位ID（site.id）',
    inventory_lot_id bigint                           not null comment '仓库批次ID（inv_lot.id）',
    qty_source       decimal(18, 6) default 0.000000  not null comment '初始关联待检数量',
    qty_released     decimal(18, 6) default 0.000000  not null comment '已放行转合格数量',
    qty_rejected     decimal(18, 6) default 0.000000  not null comment '已判不合格数量',
    qty_hold         decimal(18, 6) default 0.000000  not null comment '已冻结隔离数量',
    status           varchar(20)    default 'PENDING' not null comment '处理状态：PENDING/PARTIAL/COMPLETED',
    remark           varchar(500)                     null comment '备注',
    create_by        varchar(64)    default ''        null comment '创建者',
    create_time      datetime                         null comment '创建时间',
    update_by        varchar(64)    default ''        null comment '更新者',
    update_time      datetime                         null comment '更新时间',
    constraint uk_insp_stock
        unique (insp_id, stock_id)
)
    comment 'QC检验批与库存余额关联表' charset = utf8mb4;

create index idx_link_lot_id
    on quality_insp_stock_link (inventory_lot_id);

create index idx_link_stock_id
    on quality_insp_stock_link (stock_id);

create table quality_item
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    baseline_id       bigint                          not null comment '所属检验标准ID（quality_baseline.id）',
    item_code         varchar(64)                     not null comment '检验项目编码',
    item_name         varchar(128)                    not null comment '检验项目名称',
    item_category     varchar(32) default 'DIMENSION' null comment '项目分类：APPEARANCE/DIMENSION/FUNCTION/CHEMICAL/PACKAGING',
    defect_level      varchar(16) default 'MAJOR'     not null comment '缺陷等级：CR/MAJOR/MINOR',
    value_type        varchar(16) default 'NUMERIC'   not null comment '值类型：NUMERIC/BOOLEAN/TEXT',
    standard_val      decimal(18, 6)                  null comment '标准值（定量有效）',
    upper_limit       decimal(18, 6)                  null comment '上限值 USL',
    lower_limit       decimal(18, 6)                  null comment '下限值 LSL',
    unit              varchar(32)                     null comment '计量单位',
    inspection_tool   varchar(64)                     null comment '检测工具/仪器',
    inspection_method varchar(500)                    null comment '检测方法与判定标准描述',
    is_mandatory      char        default '1'         not null comment '是否必检项：1是 0否',
    sort_order        int         default 0           not null comment '显示排序',
    remark            varchar(500)                    null comment '备注',
    del_flag          char        default '0'         not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64) default ''          null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64) default ''          null comment '更新者',
    update_time       datetime                        null comment '更新时间'
)
    comment 'QC检验标准项目明细表' charset = utf8mb4;

create index idx_item_baseline
    on quality_item (baseline_id, sort_order);

create table quality_ncr
(
    id                  bigint                           not null comment '主键（雪花ID）'
        primary key,
    ncr_no              varchar(64)                      not null comment '不合格品单号（NCR + yyyyMMdd + 4位流水）',
    insp_id             bigint                           null comment '关联检验批ID（quality_insp_lot.id）',
    source_stock_id     bigint                           null comment '来源库存余额ID（inv_balance.id，多库位时为空）',
    source_type         varchar(32)                      not null comment '来源环节：IQC/IPQC/FQC/CUSTOMER/STOCK',
    material_id         bigint                           not null comment '物料ID',
    material_code       varchar(64)                      not null comment '物料编码快照',
    material_name       varchar(128)                     not null comment '物料名称快照',
    inventory_lot_id    bigint                           null comment '仓库批次ID（inv_lot.id）',
    batch_no            varchar(64)                      null comment '批次号快照',
    warehouse_id        bigint                           null comment '所在仓库ID（site.id）',
    location_id         bigint                           null comment '所在库位ID（site.id）',
    supplier_id         bigint                           null comment '责任供应商ID',
    qty_ng              decimal(18, 6) default 0.000000  not null comment '不合格总数量',
    qty_hold            decimal(18, 6) default 0.000000  not null comment '当前已冻结隔离数量',
    qty_disposed        decimal(18, 6) default 0.000000  not null comment '已完成处置数量',
    defect_level        varchar(16)    default 'MAJOR'   not null comment '严重程度：CR/MAJOR/MINOR',
    defect_summary      varchar(500)                     not null comment '不合格现象描述',
    root_cause_type     varchar(32)                      null comment '原因归类：SUPPLIER/MATERIAL/PROCESS/EQUIPMENT/HUMAN',
    root_cause_desc     varchar(1000)                    null comment '根本原因分析',
    disposition_type    varchar(24)    default 'PENDING' null comment '处置方式：PENDING/RTV/REWORK/CONCESSION/SCRAP/DOWNGRADE',
    disposition_opinion varchar(1000)                    null comment 'MRB评审意见',
    ncr_status          varchar(20)    default 'OPEN'    not null comment '单据状态：OPEN/REVIEWING/DISPOSING/CLOSED',
    handler_id          bigint                           null comment '当前处理人ID',
    handler_name        varchar(64)                      null comment '当前处理人姓名',
    closed_at           datetime                         null comment '关闭时间',
    remark              varchar(500)                     null comment '备注',
    del_flag            char           default '0'       not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64)    default ''        null comment '创建者',
    create_time         datetime                         null comment '创建时间',
    update_by           varchar(64)    default ''        null comment '更新者',
    update_time         datetime                         null comment '更新时间',
    constraint uk_ncr_no
        unique (ncr_no)
)
    comment 'QC不合格品管理表(NCR)' charset = utf8mb4;

create index idx_ncr_insp
    on quality_ncr (insp_id);

create index idx_ncr_lot
    on quality_ncr (inventory_lot_id);

create index idx_ncr_status
    on quality_ncr (ncr_status);

create index idx_ncr_stock
    on quality_ncr (source_stock_id);

create table sales_delivery
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    delivery_no       varchar(64)                     not null comment '发货单号（编码中心 SALES_DELIVERY 发号）',
    order_id          bigint                          not null comment '销售订单ID',
    order_no          varchar(64)                     not null comment '销售订单号快照',
    customer_id       bigint                          not null comment '客户ID',
    customer_code     varchar(64)                     not null comment '客户编码快照',
    customer_name     varchar(200)                    not null comment '客户名称快照',
    warehouse_site_id bigint                          not null comment '发货仓库ID（site.id）',
    warehouse_name    varchar(120)                    null comment '仓库名称快照',
    receiver_name     varchar(64)                     null comment '收货人快照',
    receiver_phone    varchar(32)                     null comment '收货电话快照',
    shipping_address  varchar(500)                    null comment '收货地址全文快照',
    carrier_name      varchar(80)                     null comment '承运商',
    tracking_no       varchar(80)                     null comment '运单号',
    planned_ship_date date                            null comment '计划发货日期',
    actual_ship_time  datetime                        null comment '实际出库时间',
    stock_doc_id      bigint                          null comment '库存出库单ID（inv_issue.id）',
    stock_doc_no      varchar(64)                     null comment '库存出库单号快照',
    delivery_status   varchar(24)    default 'DRAFT'  not null comment '发货单状态：字典 erp_delivery_status',
    total_ship_qty    decimal(18, 6) default 0.000000 not null comment '发货总数量（基本单位）',
    del_flag          char           default '0'      not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_sales_delivery_no
        unique (delivery_no),
    constraint uk_sales_delivery_stock_doc
        unique (stock_doc_id)
)
    comment '销售发货单主档' charset = utf8mb4;

create index idx_sales_delivery_customer
    on sales_delivery (customer_id, del_flag);

create index idx_sales_delivery_order
    on sales_delivery (order_id, delivery_status, del_flag);

create table sales_delivery_line
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    delivery_id       bigint                          not null comment '发货单主ID',
    line_no           int         default 10          not null comment '行号（10/20/30 步进）',
    order_line_id     bigint                          not null comment '销售订单明细行ID',
    material_id       bigint                          not null comment '物料ID（material.id）',
    material_code     varchar(64)                     not null comment '物料编码快照',
    material_name     varchar(200)                    not null comment '物料名称快照',
    spec_model        varchar(255)                    null comment '规格型号快照',
    base_unit_id      bigint                          null comment '基本计量单位ID',
    base_uom          varchar(32)                     null comment '基本单位名称快照',
    warehouse_site_id bigint                          not null comment '发货仓库ID（site.id）',
    zone_site_id      bigint                          not null comment '拣货库区ID（site.id，必填）',
    zone_name         varchar(120)                    null comment '库区名称快照',
    location_site_id  bigint                          not null comment '拣货库位ID（site.id，必填）',
    location_code     varchar(48)                     null comment '库位编码快照',
    location_name     varchar(120)                    null comment '库位名称快照',
    lot_no            varchar(64) default ''          not null comment '批次号（无批次物料为空串）',
    stock_status      varchar(20) default 'AVAILABLE' not null comment '库存状态：字典 erp_inv_stock_status',
    reservation_id    bigint                          null comment '关联库存预占ID（inv_reservation.id）',
    ship_qty          decimal(18, 6)                  not null comment '本次发货数量（基本单位）',
    del_flag          char        default '0'         not null comment '删除标志（0存在 2删除）',
    create_by         varchar(64) default ''          null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64) default ''          null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_sales_delivery_line
        unique (delivery_id, line_no)
)
    comment '销售发货单明细' charset = utf8mb4;

create index idx_sales_delivery_line_material
    on sales_delivery_line (material_id, del_flag);

create index idx_sales_delivery_line_order
    on sales_delivery_line (order_line_id, del_flag);

create table sales_order
(
    id                    bigint                              not null comment '主键（雪花ID）'
        primary key,
    order_no              varchar(64)                         not null comment '销售订单号（编码中心 SALES_ORDER 发号）',
    order_type            varchar(24)    default 'STANDARD'   not null comment '订单类型：STANDARD标准订单',
    contract_id           bigint                              null comment '关联客户合约ID（customer_contract.id，可空）',
    contract_no           varchar(64)                         null comment '客户合约号快照',
    customer_id           bigint                              not null comment '客户ID（customer.id）',
    customer_code         varchar(64)                         not null comment '客户编码快照',
    customer_name         varchar(200)                        not null comment '客户名称快照',
    contact_id            bigint                              null comment '客户联系人ID（customer_contact.id）',
    contact_name          varchar(64)                         null comment '联系人快照',
    contact_phone         varchar(32)                         null comment '联系人电话快照',
    shipping_address_id   bigint                              null comment '收货地址ID（customer_address.id）',
    receiver_name         varchar(64)                         null comment '收货人快照',
    receiver_phone        varchar(32)                         null comment '收货电话快照',
    shipping_address      varchar(500)                        null comment '收货地址全文快照',
    warehouse_site_id     bigint                              not null comment '发货仓库ID（site.id，usage=WAREHOUSE）',
    warehouse_name        varchar(120)                        null comment '仓库名称快照',
    order_date            date                                not null comment '订单日期',
    delivery_date         date                                not null comment '要求交付日期',
    currency              varchar(16)    default 'CNY'        not null comment '币种',
    tax_rate              decimal(5, 2)  default 0.00         not null comment '默认税率（百分比）',
    payment_term          varchar(16)                         null comment '付款条件（COD/NET30/NET60/NET90）',
    salesperson           varchar(64)                         null comment '销售员',
    total_qty             decimal(18, 6) default 0.000000     not null comment '总数量（基本单位）',
    total_amount_excl_tax decimal(18, 2) default 0.00         not null comment '不含税总额',
    total_tax_amount      decimal(18, 2) default 0.00         not null comment '税额合计',
    total_amount_incl_tax decimal(18, 2) default 0.00         not null comment '价税合计',
    order_status          varchar(24)    default 'DRAFT'      not null comment '订单状态：字典 erp_so_status',
    reserve_status        varchar(24)    default 'UNRESERVED' not null comment '预占状态：字典 erp_so_reserve_status',
    approved_by           varchar(64)                         null comment '审核人',
    approved_time         datetime                            null comment '审核时间',
    del_flag              char           default '0'          not null comment '删除标志（0存在 2删除）',
    create_by             varchar(64)    default ''           null comment '创建者',
    create_time           datetime                            null comment '创建时间',
    update_by             varchar(64)    default ''           null comment '更新者',
    update_time           datetime                            null comment '更新时间',
    remark                varchar(500)                        null comment '备注',
    constraint uk_sales_order_no
        unique (order_no)
)
    comment '销售订单主档' charset = utf8mb4;

create index idx_sales_order_customer
    on sales_order (customer_id, order_status, del_flag);

create index idx_sales_order_status
    on sales_order (order_status, order_date, del_flag);

create index idx_so_contract
    on sales_order (contract_id);

create table sales_order_line
(
    id                  bigint                          not null comment '主键（雪花ID）'
        primary key,
    order_id            bigint                          not null comment '销售订单主ID',
    line_no             int            default 10       not null comment '行号（10/20/30 步进）',
    contract_line_id    bigint                          null comment '关联合约明细行ID（customer_contract_line.id）',
    material_id         bigint                          not null comment '物料ID（material.id）',
    material_code       varchar(64)                     not null comment '物料编码快照',
    material_name       varchar(200)                    not null comment '物料名称快照',
    spec_model          varchar(255)                    null comment '规格型号快照',
    base_unit_id        bigint                          null comment '基本计量单位ID（字典 erp_material_unit）',
    base_uom            varchar(32)                     null comment '基本单位名称快照',
    order_qty           decimal(18, 6)                  not null comment '订购数量（基本单位）',
    reserved_qty        decimal(18, 6) default 0.000000 not null comment '已预占数量',
    delivered_qty       decimal(18, 6) default 0.000000 not null comment '已发货数量',
    unit_price_excl_tax decimal(18, 6) default 0.000000 not null comment '不含税单价',
    tax_rate            decimal(5, 2)  default 0.00     not null comment '税率（百分比）',
    unit_price_incl_tax decimal(18, 6) default 0.000000 not null comment '含税单价',
    amount_excl_tax     decimal(18, 2) default 0.00     not null comment '不含税金额',
    tax_amount          decimal(18, 2) default 0.00     not null comment '税额',
    amount_incl_tax     decimal(18, 2) default 0.00     not null comment '含税金额',
    line_delivery_date  date                            null comment '行要求交付日期',
    line_status         varchar(24)    default 'OPEN'   not null comment '行状态：字典 erp_so_line_status',
    del_flag            char           default '0'      not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64)    default ''       null comment '创建者',
    create_time         datetime                        null comment '创建时间',
    update_by           varchar(64)    default ''       null comment '更新者',
    update_time         datetime                        null comment '更新时间',
    remark              varchar(500)                    null comment '备注',
    constraint uk_sales_order_line
        unique (order_id, line_no)
)
    comment '销售订单明细' charset = utf8mb4;

create index idx_sales_order_line_material
    on sales_order_line (material_id, del_flag);

create index idx_sol_contract_line
    on sales_order_line (contract_line_id);

create table site
(
    id            bigint auto_increment comment '地点主键ID'
        primary key,
    site_code     varchar(48)                        not null comment '地点编码（全局唯一）',
    site_name     varchar(120)                       not null comment '地点名称',
    parent_id     bigint           default 0         not null comment '父节点ID，根节点为0',
    node_path     varchar(512)     default '/0/'     not null comment '物化路径，格式如 /0/1/5/',
    node_level    tinyint unsigned default '1'       not null comment '树层级（1厂区/2楼宇/3库区产线房间/4库位工位点位）',
    sort_order    int              default 10        not null comment '同级排序号',
    primary_usage varchar(32)      default 'GENERAL' not null comment '主要用途（字典 erp_site_usage）',
    address       varchar(255)                       null comment '物理地址或位置描述',
    manager_name  varchar(64)                        null comment '负责人',
    status        varchar(16)      default 'ENABLED' not null comment '状态（字典 erp_site_status：ENABLED启用/DISABLED停用）',
    del_flag      char             default '0'       not null comment '删除标志（0存在 2删除）',
    code_active   varchar(48) as (if((`del_flag` = _utf8mb4'0'), `site_code`, NULL)) stored comment '有效行编码唯一守卫（删除后为NULL，唯一索引允许多条NULL）',
    create_by     varchar(64)      default ''        null comment '创建者',
    create_time   datetime                           null comment '创建时间',
    update_by     varchar(64)      default ''        null comment '更新者',
    update_time   datetime                           null comment '更新时间',
    remark        varchar(500)                       null comment '备注',
    constraint uk_site_code
        unique (code_active)
)
    comment '公司地点库树形主表' charset = utf8mb4;

create index idx_site_node_path
    on site (node_path(255));

create index idx_site_parent
    on site (parent_id, del_flag);

create index idx_site_usage_status
    on site (primary_usage, status, del_flag);

create table site_change_log
(
    id              bigint auto_increment comment '日志主键ID'
        primary key,
    site_id         bigint                             not null comment '地点ID',
    site_code       varchar(48)                        not null comment '地点编码快照',
    operation_type  varchar(24)                        not null comment '操作类型（CREATE/UPDATE/MOVE/ENABLE/DISABLE/DELETE/USAGE_CHANGE）',
    before_snapshot json                               null comment '变更前快照（JSON）',
    after_snapshot  json                               null comment '变更后快照（JSON）',
    change_reason   varchar(255)                       null comment '变更原因',
    operator        varchar(64)                        not null comment '操作人',
    operate_time    datetime default CURRENT_TIMESTAMP not null comment '操作时间'
)
    comment '地点变更审计日志表（只追加，禁止UPDATE/DELETE）' charset = utf8mb4;

create index idx_site_log_op_time
    on site_change_log (operation_type, operate_time);

create index idx_site_log_time
    on site_change_log (site_id, operate_time);

create definer = root@`%` trigger trg_site_change_log_prevent_delete
    before delete
on site_change_log
    for each row
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'site_change_log is immutable and cannot be deleted';

create definer = root@`%` trigger trg_site_change_log_prevent_update
    before update
                      on site_change_log
                      for each row
                      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'site_change_log is immutable and cannot be updated';

create table site_usage
(
    id                 bigint auto_increment comment '主键ID'
        primary key,
    site_id            bigint                        not null comment '地点ID（关联 site.id）',
    usage_code         varchar(32)                   not null comment '用途编码（字典 erp_site_usage）',
    is_primary         tinyint     default 0         not null comment '是否主要用途（1是 0否）',
    primary_guard      bigint                        not null comment '主用途唯一守卫键（主用途固定1，非主用途取业务唯一值）',
    status             varchar(16) default 'ENABLED' not null comment '状态（字典 erp_site_status）',
    del_flag           char        default '0'       not null comment '删除标志（0存在 2删除）',
    usage_active_key   varchar(64) as (if((`del_flag` = _utf8mb4'0'), concat(`site_id`, _utf8mb4':', `usage_code`),
                                          NULL)) stored comment '有效行用途唯一守卫（删除后为NULL）',
    primary_active_key varchar(64) as (if((`del_flag` = _utf8mb4'0'), concat(`site_id`, _utf8mb4':', `primary_guard`),
                                          NULL)) stored comment '有效行主用途唯一守卫（删除后为NULL）',
    create_by          varchar(64) default ''        null comment '创建者',
    create_time        datetime                      null comment '创建时间',
    update_by          varchar(64) default ''        null comment '更新者',
    update_time        datetime                      null comment '更新时间',
    remark             varchar(500)                  null comment '备注',
    constraint uk_site_single_primary
        unique (primary_active_key),
    constraint uk_site_usage
        unique (usage_active_key)
)
    comment '地点用途配置表' charset = utf8mb4;

create index idx_site_usage_site
    on site_usage (site_id, status);

create table supplier
(
    id                          bigint                                   not null comment '雪花主键'
        primary key,
    supplier_code               varchar(32)                              not null comment '供应商编码，系统生成且永久唯一',
    supplier_name               varchar(200)                             not null comment '供应商法定全称',
    short_name                  varchar(100)                             null comment '供应商简称',
    supplier_type               varchar(30)                              null comment '供应商类型：MANUFACTURER/DISTRIBUTOR/SERVICE/LOGISTICS/OTHER',
    supplier_level              varchar(20)                              null comment '供应商等级：按系统字典维护',
    credit_code                 varchar(18)                              null comment '统一社会信用代码',
    company_status              varchar(30)                              null comment '企业登记状态',
    established_date            date                                     null comment '成立日期',
    registered_capital          decimal(18, 2)                           null comment '注册资本金额',
    registered_capital_currency char(3)     default 'CNY'                null comment '注册资本币种',
    reg_address                 varchar(500)                             null comment '营业执照注册地址',
    office_address              varchar(500)                             null comment '实际办公/经营地址',
    website                     varchar(255)                             null comment '官方网站',
    zip_code                    varchar(12)                              null comment '邮政编码',
    country_code                char(3)     default 'ROC'                null comment '国家/地区代码：字典 supplier_region',
    taxpayer_id                 varchar(30)                              null comment '纳税人识别号',
    taxpayer_type               varchar(30)                              null comment '纳税人类型：GENERAL/SMALL_SCALE/OTHER',
    settlement_currency         char(3)     default 'CNY'                not null comment '默认结算币种',
    payment_terms               varchar(100)                             null comment '付款条件，例如月结30天',
    freight_pay                 varchar(10)                              null comment '运费支付方式：字典 supplier_freight_pay',
    transport_mode              varchar(10)                              null comment '运输方式：字典 supplier_transport',
    trade_terms                 varchar(20)                              null comment '贸易条款，例如EXW/FOB/CIF/DDP',
    material_categories         json                                     null comment '供应物料类别JSON数组，当前阶段不单独建设分类模块',
    core_products_desc          text                                     null comment '主要产品或服务描述',
    delivery_lead_time          int                                      null comment '标准交货周期，单位：天',
    status                      char        default '0'                  not null comment '供应商状态：0启用，1停用',
    remark                      varchar(1000)                            null comment '备注',
    create_by                   bigint                                   null comment '创建人用户ID',
    create_time                 datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by                   bigint                                   null comment '修改人用户ID',
    update_time                 datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '修改时间',
    is_deleted                  tinyint     default 0                    not null comment '删除标记：0正常，1已删除',
    active_credit_code          varchar(18) as ((case
                                                     when ((`is_deleted` = 0) and (`credit_code` is not null) and
                                                           (`credit_code` <> _utf8mb4'')) then `credit_code`
                                                     else NULL end)) stored comment '有效记录信用代码，用于唯一约束',
    version                     int         default 0                    not null comment '乐观锁版本号',
    constraint uk_supplier_code
        unique (supplier_code),
    constraint uk_supplier_credit_code
        unique (active_credit_code)
)
    comment '供应商基本信息主表' charset = utf8mb4;

create index idx_supplier_create_time
    on supplier (create_time);

create index idx_supplier_level
    on supplier (supplier_level);

create index idx_supplier_name
    on supplier (supplier_name);

create index idx_supplier_short_name
    on supplier (short_name);

create index idx_supplier_status_deleted
    on supplier (status, is_deleted);

create index idx_supplier_type
    on supplier (supplier_type);

create table supplier_bank_account
(
    id                         bigint                                   not null comment '雪花主键'
        primary key,
    supplier_id                bigint                                   not null comment '供应商ID，关联supplier.id',
    account_name               varchar(200)                             not null comment '银行账户名称，通常为供应商对公名称',
    bank_name                  varchar(150)                             not null comment '开户银行名称',
    bank_branch                varchar(150)                             null comment '开户支行',
    bank_account_ciphertext    varbinary(512)                           not null comment '银行账号密文，由应用层加密',
    bank_account_last4         char(4)                                  null comment '银行账号末四位，用于识别展示',
    bank_account_hash          char(64)                                 null comment '账号HMAC-SHA256，用于重复校验，不存明文哈希',
    bank_code                  varchar(20)                              null comment '银行联行号/清算代码',
    currency                   char(3)     default 'CNY'                not null comment '账户币种',
    is_default                 tinyint     default 0                    not null comment '是否默认结算账户：0否，1是',
    account_status             char        default '0'                  not null comment '账户状态：0启用，1停用',
    remark                     varchar(500)                             null comment '备注',
    create_by                  bigint                                   null comment '创建人用户ID',
    create_name                varchar(64)                              null comment '创建人姓名快照',
    create_time                datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by                  bigint                                   null comment '修改人用户ID',
    update_name                varchar(64)                              null comment '修改人姓名快照',
    update_time                datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '修改时间',
    is_deleted                 tinyint     default 0                    not null comment '删除标记：0正常，1已删除',
    active_default_supplier_id bigint as ((case
                                               when ((`is_deleted` = 0) and (`account_status` = _utf8mb4'0') and
                                                     (`is_default` = 1)) then `supplier_id`
                                               else NULL end)) stored comment '每个供应商最多一个有效默认账户',
    version                    int         default 0                    not null comment '乐观锁版本号',
    constraint uk_bank_default
        unique (active_default_supplier_id),
    constraint fk_bank_supplier
        foreign key (supplier_id) references supplier (id)
)
    comment '供应商银行账户表' charset = utf8mb4;

create index idx_bank_hash
    on supplier_bank_account (supplier_id, bank_account_hash);

create index idx_bank_supplier
    on supplier_bank_account (supplier_id, is_deleted);

create table supplier_capability
(
    id                   bigint                                not null comment '主键（雪花ID）'
        primary key,
    supplier_id          bigint                                not null comment '供应商ID',
    material_id          bigint                                not null comment '物料ID',
    supplier_part_no     varchar(64)                           null comment '厂商料号',
    purchase_uom         varchar(16)    default 'PC'           not null comment '采购单位（字典 erp_material_unit 的 dict_value）',
    lead_time            int            default 0              not null comment '标准采购前置天数',
    lead_time_type       varchar(16)    default 'CALENDAR_DAY' not null comment '前置期类型（字典 erp_lead_time_type）',
    min_order_qty        decimal(18, 6) default 0.000000       not null comment '最低采购量 MOQ',
    order_multiple       decimal(18, 6) default 1.000000       not null comment '采购倍数',
    eoq                  decimal(18, 6)                        null comment '经济订购量',
    monthly_capacity     decimal(18, 6)                        null comment '月供应能力',
    capacity_uom         varchar(16)                           null comment '产能单位',
    source_place         varchar(32)                           null comment '材料来源地',
    weight_pricing       tinyint        default 0              not null comment '是否重量计价：0否 1是',
    qualification_status varchar(16)    default 'PENDING_EVAL' not null comment '供货资格状态（字典 erp_supplier_qual_status）',
    preferred_flag       tinyint        default 0              not null comment '是否优选供应商：0否 1是',
    remark               varchar(500)                          null comment '备注',
    create_by            varchar(64)    default ''             null comment '创建者',
    create_time          datetime                              null comment '创建时间',
    update_by            varchar(64)    default ''             null comment '更新者',
    update_time          datetime                              null comment '更新时间',
    del_flag             char           default '0'            not null comment '删除标志（0存在 2删除）',
    source_lead_time     int                                   null comment 'CNERP前置日数原值（lt，异常大值已截断到 lead_time）',
    active_key           varchar(64) as (if((`del_flag` = _utf8mb4'0'),
                                            concat(`supplier_id`, _utf8mb4'-', `material_id`),
                                            NULL)) stored comment '有效行唯一键（生成列）',
    constraint uk_capability_active
        unique (active_key)
)
    comment '供应商物料供货能力' charset = utf8mb4;

create index idx_material_qual
    on supplier_capability (material_id, qualification_status, del_flag);

create index idx_supplier
    on supplier_capability (supplier_id, del_flag);

create table supplier_contact
(
    id                         bigint                                   not null comment '雪花主键'
        primary key,
    supplier_id                bigint                                   not null comment '供应商ID，关联supplier.id',
    contact_name               varchar(80)                              not null comment '联系人姓名',
    contact_position           varchar(80)                              null comment '职务',
    contact_role               varchar(30)                              null comment '联系人角色：PURCHASE/QUALITY/FINANCE/SALES/GENERAL/OTHER',
    department_name            varchar(100)                             null comment '所属部门',
    phone                      varchar(30)                              null comment '联系电话',
    mobile                     varchar(30)                              null comment '手机号码',
    email                      varchar(120)                             null comment '电子邮箱',
    fax                        varchar(30)                              null comment '传真',
    is_primary                 tinyint     default 0                    not null comment '是否主要联系人：0否，1是',
    contact_status             char        default '0'                  not null comment '联系人状态：0启用，1停用',
    remark                     varchar(500)                             null comment '备注',
    create_by                  bigint                                   null comment '创建人用户ID',
    create_name                varchar(64)                              null comment '创建人姓名快照',
    create_time                datetime(3) default CURRENT_TIMESTAMP(3) not null comment '创建时间',
    update_by                  bigint                                   null comment '修改人用户ID',
    update_name                varchar(64)                              null comment '修改人姓名快照',
    update_time                datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3) comment '修改时间',
    is_deleted                 tinyint     default 0                    not null comment '删除标记：0正常，1已删除',
    active_primary_supplier_id bigint as ((case
                                               when ((`is_deleted` = 0) and (`contact_status` = _utf8mb4'0') and
                                                     (`is_primary` = 1)) then `supplier_id`
                                               else NULL end)) stored comment '每个供应商最多一个有效主要联系人',
    version                    int         default 0                    not null comment '乐观锁版本号',
    constraint uk_contact_primary
        unique (active_primary_supplier_id),
    constraint fk_contact_supplier
        foreign key (supplier_id) references supplier (id)
)
    comment '供应商联系人表' charset = utf8mb4;

create index idx_contact_mobile
    on supplier_contact (mobile);

create index idx_contact_name
    on supplier_contact (contact_name);

create index idx_contact_supplier
    on supplier_contact (supplier_id, is_deleted);

create table supplier_material
(
    id                bigint                          not null comment '主键（雪花ID）'
        primary key,
    supplier_id       bigint                          not null comment '供应商ID',
    material_id       bigint                          not null comment '物料ID',
    supplier_mat_code varchar(64)                     null comment '供应商物料编码',
    currency          varchar(16)    default 'CNY'    not null comment '报价币种',
    unit_price        decimal(18, 6) default 0.000000 not null comment '含税协议单价',
    min_order_qty     decimal(18, 6) default 1.000000 not null comment '最小起订量（MOQ）',
    lead_time_days    int            default 7        not null comment '采购提前期（天）',
    effective_date    date                            not null comment '价格生效日期',
    expire_date       date                            null comment '价格失效日期',
    is_approved       char           default '1'      not null comment '是否合格供方（0暂停 1合格）',
    create_by         varchar(64)    default ''       null comment '创建者',
    create_time       datetime                        null comment '创建时间',
    update_by         varchar(64)    default ''       null comment '更新者',
    update_time       datetime                        null comment '更新时间',
    remark            varchar(500)                    null comment '备注',
    constraint uk_sup_mat_date
        unique (supplier_id, material_id, currency, effective_date)
)
    comment '物料供应商准入及报价履历表' charset = utf8mb4;

create index idx_material_id
    on supplier_material (material_id);

create table supplier_price
(
    id                   bigint                             not null comment '主键（雪花ID）'
        primary key,
    supplier_material_id bigint                             not null comment '供货关系ID（supplier_material.id）',
    agreement_id         bigint                             null comment '来源合约ID（可为空）',
    agreement_item_id    bigint                             null comment '来源合约物料行ID（可为空）',
    price_type           varchar(16)    default 'AGREEMENT' not null comment '价格类型（字典 erp_price_type）',
    currency             varchar(8)     default 'CNY'       not null comment '币别',
    price                decimal(18, 6)                     not null comment '采购单价（按计价数量基数）',
    price_uom            varchar(16)    default 'PC'        not null comment '价格计价单位',
    price_unit_qty       decimal(18, 6) default 1.000000    not null comment '计价数量基数（100 表示每 100 单位报价）',
    tax_included         tinyint        default 1           not null comment '是否含税：0不含税 1含税',
    tax_rate             decimal(9, 4)  default 13.0000     not null comment '税率',
    min_qty              decimal(18, 6) default 0.000000    not null comment '阶梯适用最小数量',
    max_qty              decimal(18, 6)                     null comment '阶梯适用最大数量（NULL 表示无上限）',
    effective_date       date                               not null comment '生效日期',
    expiry_date          date                               not null comment '失效日期',
    price_status         varchar(20)    default 'DRAFT'     not null comment '价格状态（字典 erp_price_status）',
    change_reason        varchar(500)                       null comment '调价原因',
    create_by            varchar(64)    default ''          null comment '创建者',
    create_time          datetime                           null comment '创建时间',
    update_by            varchar(64)    default ''          null comment '更新者',
    update_time          datetime                           null comment '更新时间',
    del_flag             char           default '0'         not null comment '删除标志（0存在 2删除）',
    remark               varchar(500)                       null comment '备注',
    source_tax_flag      char                               null comment 'CNERP价格含税原值（includetax：Y含税，空为未标注）'
)
    comment '供应商采购价格' charset = utf8mb4;

create index idx_agreement_item
    on supplier_price (agreement_id, agreement_item_id, del_flag);

create index idx_sm_status_date
    on supplier_price (supplier_material_id, price_status, effective_date, expiry_date, del_flag);

create table supplier_source_rule
(
    id                   bigint                             not null comment '主键（雪花ID）'
        primary key,
    material_id          bigint                             not null comment '物料ID',
    supplier_material_id bigint                             not null comment '供货关系ID',
    allocation_group     varchar(32)   default 'DEFAULT'    not null comment '分配策略组',
    priority             int           default 1            not null comment '采购优先级（数字越小优先级越高）',
    allocation_rate      decimal(9, 4) default 0.0000       not null comment '分配比例（60.0000 表示 60%）',
    allocation_mode      varchar(16)   default 'FIXED_RATE' not null comment '分配模式（字典 erp_allocation_mode）',
    effective_date       date                               not null comment '生效日期',
    expiry_date          date                               not null comment '结束日期',
    status               varchar(16)   default 'ACTIVE'     not null comment '策略状态：ACTIVE生效 / INACTIVE停用 / EXPIRED过期',
    remark               varchar(500)                       null comment '备注',
    create_by            varchar(64)   default ''           null comment '创建者',
    create_time          datetime                           null comment '创建时间',
    update_by            varchar(64)   default ''           null comment '更新者',
    update_time          datetime                           null comment '更新时间',
    del_flag             char          default '0'          not null comment '删除标志（0存在 2删除）',
    active_key           varchar(96) as (if((`del_flag` = _utf8mb4'0'),
                                            concat(`material_id`, _utf8mb4'-', `allocation_group`, _utf8mb4'-',
                                                   `supplier_material_id`),
                                            NULL)) stored comment '有效行唯一键（生成列）',
    constraint uk_rule_active
        unique (active_key)
)
    comment '供应商分配策略' charset = utf8mb4;

create index idx_material_group_date
    on supplier_source_rule (material_id, allocation_group, status, effective_date, expiry_date, del_flag);

create index idx_supplier_material
    on supplier_source_rule (supplier_material_id, del_flag);

create table sys_code_rule
(
    id              bigint                                not null comment '雪花主键'
        primary key,
    rule_code       varchar(50)                           not null comment '规则标识',
    rule_name       varchar(100)                          not null comment '规则名称',
    prefix          varchar(30)                           not null comment '编码前缀',
    date_format     varchar(30) default 'yyyyMM'          not null comment '日期段格式',
    sequence_length int         default 5                 not null comment '流水位数',
    reset_type      varchar(20) default 'MONTH'           not null comment '重置周期 NEVER/YEAR/MONTH/DAY',
    status          char        default '0'               not null comment '0启用 1停用',
    create_time     datetime    default CURRENT_TIMESTAMP null comment '创建时间',
    update_time     datetime    default CURRENT_TIMESTAMP null comment '更新时间',
    constraint uk_code_rule
        unique (rule_code)
)
    comment '业务编码规则表';

create table sys_code_sequence
(
    id            bigint                             not null comment '雪花主键'
        primary key,
    rule_code     varchar(50)                        not null comment '规则标识',
    period_key    varchar(20)                        not null comment '周期键 202611/20261126/ALL',
    current_value bigint   default 0                 not null comment '当前流水（已发出的号）',
    update_time   datetime default CURRENT_TIMESTAMP null comment '更新时间',
    constraint uk_rule_period
        unique (rule_code, period_key)
)
    comment '业务编码流水表';

create table sys_config
(
    config_id    int auto_increment comment '参数主键'
        primary key,
    config_name  varchar(100) default ''  null comment '参数名称',
    config_key   varchar(100) default ''  null comment '参数键名',
    config_value varchar(500) default ''  null comment '参数键值',
    config_type  char         default 'N' null comment '系统内置（Y是 N否）',
    create_by    varchar(64)  default ''  null comment '创建者',
    create_time  datetime                 null comment '创建时间',
    update_by    varchar(64)  default ''  null comment '更新者',
    update_time  datetime                 null comment '更新时间',
    remark       varchar(500)             null comment '备注'
)
    comment '参数配置表';

create table sys_dept
(
    dept_id      bigint auto_increment comment '部门id'
        primary key,
    parent_id    bigint      default 0   null comment '父部门id',
    ancestors    varchar(50) default ''  null comment '祖级列表',
    dept_name    varchar(30) default ''  null comment '部门名称',
    dept_code    varchar(30)             null comment '部门编号',
    order_num    int         default 0   null comment '显示顺序',
    leader       varchar(20)             null comment '负责人',
    phone        varchar(11)             null comment '联系电话',
    email        varchar(50)             null comment '邮箱',
    status       char        default '0' null comment '部门状态（0正常 1停用）',
    del_flag     char        default '0' null comment '删除标志（0代表存在 2代表删除）',
    create_by    varchar(64) default ''  null comment '创建者',
    create_time  datetime                null comment '创建时间',
    update_by    varchar(64) default ''  null comment '更新者',
    update_time  datetime                null comment '更新时间',
    remark       varchar(500)            null comment '备注',
    gmt_create   varchar(200)            null,
    gmt_modified varchar(200)            null,
    constraint uk_dept_code
        unique (dept_code)
)
    comment '部门表';

create table sys_dict_data
(
    dict_code   bigint auto_increment comment '字典编码'
        primary key,
    dict_sort   int          default 0   null comment '字典排序',
    dict_label  varchar(100) default ''  null comment '字典标签',
    dict_value  varchar(100) default ''  null comment '字典键值',
    dict_type   varchar(100) default ''  null comment '字典类型',
    css_class   varchar(100)             null comment '样式属性（其他样式扩展）',
    list_class  varchar(100)             null comment '表格回显样式',
    is_default  char         default 'N' null comment '是否默认（Y是 N否）',
    status      char         default '0' null comment '状态（0正常 1停用）',
    create_by   varchar(64)  default ''  null comment '创建者',
    create_time datetime                 null comment '创建时间',
    update_by   varchar(64)  default ''  null comment '更新者',
    update_time datetime                 null comment '更新时间',
    remark      varchar(500)             null comment '备注',
    constraint uk_dict_type_value
        unique (dict_type, dict_value)
)
    comment '字典数据表';

create table sys_dict_type
(
    dict_id     bigint auto_increment comment '字典主键'
        primary key,
    dict_name   varchar(100) default ''  null comment '字典名称',
    dict_type   varchar(100) default ''  null comment '字典类型',
    status      char         default '0' null comment '状态（0正常 1停用）',
    create_by   varchar(64)  default ''  null comment '创建者',
    create_time datetime                 null comment '创建时间',
    update_by   varchar(64)  default ''  null comment '更新者',
    update_time datetime                 null comment '更新时间',
    remark      varchar(500)             null comment '备注',
    constraint dict_type
        unique (dict_type)
)
    comment '字典类型表';

create table sys_job
(
    job_id          bigint auto_increment comment '任务ID',
    job_name        varchar(64)  default ''        not null comment '任务名称',
    job_group       varchar(64)  default 'DEFAULT' not null comment '任务组名',
    invoke_target   varchar(500)                   not null comment '调用目标字符串',
    cron_expression varchar(255) default ''        null comment 'cron执行表达式',
    misfire_policy  varchar(20)  default '3'       null comment '计划执行错误策略（1立即执行 2执行一次 3放弃执行）',
    concurrent      char         default '1'       null comment '是否并发执行（0允许 1禁止）',
    status          char         default '0'       null comment '状态（0正常 1暂停）',
    create_by       varchar(64)  default ''        null comment '创建者',
    create_time     datetime                       null comment '创建时间',
    update_by       varchar(64)  default ''        null comment '更新者',
    update_time     datetime                       null comment '更新时间',
    remark          varchar(500) default ''        null comment '备注信息',
    primary key (job_id, job_name, job_group)
)
    comment '定时任务调度表';

create table sys_job_log
(
    job_log_id     bigint auto_increment comment '任务日志ID'
        primary key,
    job_name       varchar(64)               not null comment '任务名称',
    job_group      varchar(64)               not null comment '任务组名',
    invoke_target  varchar(500)              not null comment '调用目标字符串',
    job_message    varchar(500)              null comment '日志信息',
    status         char          default '0' null comment '执行状态（0正常 1失败）',
    exception_info varchar(2000) default ''  null comment '异常信息',
    start_time     datetime                  null comment '执行开始时间',
    end_time       datetime                  null comment '执行结束时间',
    create_time    datetime                  null comment '创建时间'
)
    comment '定时任务调度日志表';

create table sys_logininfor
(
    info_id        bigint auto_increment comment '访问ID'
        primary key,
    user_name      varchar(50)  default ''  null comment '用户账号',
    ipaddr         varchar(128) default ''  null comment '登录IP地址',
    login_location varchar(255) default ''  null comment '登录地点',
    browser        varchar(50)  default ''  null comment '浏览器类型',
    os             varchar(50)  default ''  null comment '操作系统',
    status         char         default '0' null comment '登录状态（0成功 1失败）',
    msg            varchar(255) default ''  null comment '提示消息',
    login_time     datetime                 null comment '访问时间'
)
    comment '系统访问记录';

create index idx_sys_logininfor_lt
    on sys_logininfor (login_time);

create index idx_sys_logininfor_s
    on sys_logininfor (status);

create table sys_menu
(
    menu_id     bigint auto_increment comment '菜单ID'
        primary key,
    menu_name   varchar(50)              not null comment '菜单名称',
    parent_id   bigint       default 0   null comment '父菜单ID',
    order_num   int          default 0   null comment '显示顺序',
    path        varchar(200) default ''  null comment '路由地址',
    component   varchar(255)             null comment '组件路径',
    query       varchar(255)             null comment '路由参数',
    route_name  varchar(50)  default ''  null comment '路由名称',
    is_frame    int          default 1   null comment '是否为外链（0是 1否）',
    is_cache    int          default 0   null comment '是否缓存（0缓存 1不缓存）',
    menu_type   char         default ''  null comment '菜单类型（M目录 C菜单 F按钮）',
    visible     char         default '0' null comment '菜单状态（0显示 1隐藏）',
    status      char         default '0' null comment '菜单状态（0正常 1停用）',
    perms       varchar(100)             null comment '权限标识',
    icon        varchar(100) default '#' null comment '菜单图标',
    create_by   varchar(64)  default ''  null comment '创建者',
    create_time datetime                 null comment '创建时间',
    update_by   varchar(64)  default ''  null comment '更新者',
    update_time datetime                 null comment '更新时间',
    remark      varchar(500) default ''  null comment '备注'
)
    comment '菜单权限表';

create table sys_notice
(
    notice_id      int auto_increment comment '公告ID'
        primary key,
    notice_title   varchar(50)             not null comment '公告标题',
    notice_type    char                    not null comment '公告类型（1通知 2公告）',
    notice_content longblob                null comment '公告内容',
    status         char        default '0' null comment '公告状态（0正常 1关闭）',
    create_by      varchar(64) default ''  null comment '创建者',
    create_time    datetime                null comment '创建时间',
    update_by      varchar(64) default ''  null comment '更新者',
    update_time    datetime                null comment '更新时间',
    remark         varchar(255)            null comment '备注'
)
    comment '通知公告表';

create table sys_notice_read
(
    read_id   bigint auto_increment comment '已读主键'
        primary key,
    notice_id int      not null comment '公告id',
    user_id   bigint   not null comment '用户id',
    read_time datetime not null comment '阅读时间',
    constraint uk_user_notice
        unique (user_id, notice_id) comment '同一用户同一公告只记录一次'
)
    comment '公告已读记录表';

create table sys_number_log
(
    id               bigint                             not null comment '主键，雪花ID'
        primary key,
    rule_id          bigint                             not null comment '使用的规则版本ID',
    rule_code        varchar(64)                        not null comment '规则标识',
    rule_version     int                                not null comment '规则版本',
    business_type    varchar(64)                        not null comment '业务类型',
    business_id      bigint                             null comment '业务数据雪花ID（取号时业务尚未落库可为空）',
    business_code    varchar(150)                       not null comment '生成的业务编码',
    sequence_value   bigint                             null comment '本次分配的流水号',
    sequence_key     varchar(200)                       null comment '流水范围',
    period_key       varchar(30)                        null comment '流水周期',
    context_snapshot json                               null comment '生成时业务上下文快照',
    create_time      datetime default CURRENT_TIMESTAMP not null comment '生成时间',
    constraint uk_business_code
        unique (business_type, business_code)
)
    comment '统一业务编码生成日志';

create index idx_business_id
    on sys_number_log (business_type, business_id);

create index idx_code
    on sys_number_log (business_code);

create index idx_rule_time
    on sys_number_log (rule_id, create_time);

create table sys_number_rule
(
    id               bigint                                not null comment '主键，雪花ID'
        primary key,
    rule_code        varchar(64)                           not null comment '规则唯一标识',
    rule_name        varchar(100)                          not null comment '规则名称',
    business_type    varchar(64)                           not null comment '业务类型，如 PURCHASE_ORDER',
    version          int         default 1                 not null comment '规则版本',
    priority         int         default 100               not null comment '匹配优先级，数字越小优先级越高',
    condition_config json                                  null comment '业务条件配置JSON，空=无条件匹配',
    reset_type       varchar(20) default 'MONTHLY'         not null comment '重置周期 NEVER/DAILY/MONTHLY/YEARLY',
    sequence_scope   varchar(20) default 'GLOBAL'          not null comment '流水范围 GLOBAL/COMPANY/SITE/CATEGORY/CUSTOM',
    scope_fields     json                                  null comment '自定义流水范围字段 {"fields":["companyCode"]}',
    sequence_start   bigint      default 1                 not null comment '流水起始值（首个分配值）',
    sequence_step    int         default 1                 not null comment '流水递增步长',
    sequence_length  int         default 4                 not null comment '流水号最小显示长度（不足补零）',
    sequence_max     bigint                                null comment '流水号最大值，NULL 表示不限制',
    overflow_policy  varchar(20) default 'ERROR'           not null comment '超长/超限处理 ERROR=报错 EXPAND=不补零直接扩展位',
    effective_time   datetime                              null comment '生效时间，NULL=立即生效',
    expire_time      datetime                              null comment '失效时间，NULL=长期有效',
    status           tinyint     default 0                 not null comment '0草稿 1启用 2停用',
    remark           varchar(500)                          null comment '备注',
    create_by        varchar(64)                           null comment '创建人',
    create_time      datetime    default CURRENT_TIMESTAMP not null comment '创建时间',
    update_by        varchar(64)                           null comment '修改人',
    update_time      datetime    default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '修改时间',
    del_flag         char        default '0'               not null comment '删除标记 0存在 2删除',
    constraint uk_rule_version
        unique (rule_code, version)
)
    comment '统一业务编码规则主表';

create index idx_business_status
    on sys_number_rule (business_type, status, priority);

create index idx_effective_time
    on sys_number_rule (effective_time, expire_time);

create table sys_number_rule_segment
(
    id             bigint                             not null comment '主键，雪花ID'
        primary key,
    rule_id        bigint                             not null comment '编码规则ID（sys_number_rule.id）',
    segment_code   varchar(64)                        not null comment '片段标识（规则内唯一）',
    segment_name   varchar(100)                       not null comment '片段名称',
    segment_type   varchar(30)                        not null comment '片段类型 FIXED/DATE/COMPANY/SITE/DEPARTMENT/FIELD/CATEGORY/MAPPING/SEQUENCE/SEPARATOR',
    segment_value  varchar(200)                       null comment '固定文本或配置值（FIXED 文本 / SEPARATOR 分隔符）',
    source_field   varchar(100)                       null comment '业务字段标识（FIELD/COMPANY/SITE/DEPARTMENT/CATEGORY/MAPPING）',
    format_pattern varchar(100)                       null comment '格式化表达式（DATE 日期格式 / SEQUENCE 保留）',
    mapping_config json                               null comment '映射配置 {"RAW":"RAW","EQUIPMENT":"EQP"}',
    segment_order  int                                not null comment '排列顺序（从 1 开始，决定拼接次序）',
    enabled        tinyint  default 1                 not null comment '是否启用 1启用 0停用',
    remark         varchar(500)                       null comment '备注',
    create_time    datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    constraint uk_rule_segment
        unique (rule_id, segment_code)
)
    comment '统一业务编码规则片段表';

create index idx_rule_order
    on sys_number_rule_segment (rule_id, segment_order);

create table sys_number_sequence
(
    id            bigint                                not null comment '主键，雪花ID'
        primary key,
    rule_id       bigint                                not null comment '规则版本ID（sys_number_rule.id）',
    sequence_key  varchar(200)                          not null comment '流水号范围唯一标识（GLOBAL 或 FIELD=value|... 规范化串）',
    period_key    varchar(30) default 'ALL'             not null comment '周期标识 ALL/yyyy/yyyyMM/yyyyMMdd',
    current_value bigint                                not null comment '当前已分配的流水值',
    version       bigint      default 0                 not null comment '版本号（每次递增 +1）',
    create_time   datetime    default CURRENT_TIMESTAMP not null comment '创建时间',
    update_time   datetime    default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    constraint uk_rule_sequence_period
        unique (rule_id, sequence_key, period_key)
)
    comment '统一业务编码流水号状态表';

create table sys_oper_log
(
    oper_id        bigint auto_increment comment '日志主键'
        primary key,
    title          varchar(50)   default '' null comment '模块标题',
    business_type  int           default 0  null comment '业务类型（0其它 1新增 2修改 3删除）',
    method         varchar(200)  default '' null comment '方法名称',
    request_method varchar(10)   default '' null comment '请求方式',
    operator_type  int           default 0  null comment '操作类别（0其它 1后台用户 2手机端用户）',
    oper_name      varchar(50)   default '' null comment '操作人员',
    dept_name      varchar(50)   default '' null comment '部门名称',
    oper_url       varchar(255)  default '' null comment '请求URL',
    oper_ip        varchar(128)  default '' null comment '主机地址',
    oper_location  varchar(255)  default '' null comment '操作地点',
    oper_param     varchar(2000) default '' null comment '请求参数',
    json_result    varchar(2000) default '' null comment '返回参数',
    status         int           default 0  null comment '操作状态（0正常 1异常）',
    error_msg      varchar(2000) default '' null comment '错误消息',
    oper_time      datetime                 null comment '操作时间',
    cost_time      bigint        default 0  null comment '消耗时间'
)
    comment '操作日志记录';

create index idx_sys_oper_log_bt
    on sys_oper_log (business_type);

create index idx_sys_oper_log_ot
    on sys_oper_log (oper_time);

create index idx_sys_oper_log_s
    on sys_oper_log (status);

create table sys_post
(
    post_id     bigint auto_increment comment '岗位ID'
        primary key,
    post_code   varchar(64)            not null comment '岗位编码',
    post_name   varchar(50)            not null comment '岗位名称',
    post_sort   int                    not null comment '显示顺序',
    status      char                   not null comment '状态（0正常 1停用）',
    create_by   varchar(64) default '' null comment '创建者',
    create_time datetime               null comment '创建时间',
    update_by   varchar(64) default '' null comment '更新者',
    update_time datetime               null comment '更新时间',
    remark      varchar(500)           null comment '备注'
)
    comment '岗位信息表';

create table sys_role
(
    role_id             bigint auto_increment comment '角色ID'
        primary key,
    role_name           varchar(30)             not null comment '角色名称',
    role_key            varchar(100)            not null comment '角色权限字符串',
    role_sort           int                     not null comment '显示顺序',
    data_scope          char        default '1' null comment '数据范围（1：全部数据权限 2：自定数据权限 3：本部门数据权限 4：本部门及以下数据权限 5：仅本人数据权限）',
    menu_check_strictly tinyint(1)  default 1   null comment '菜单树选择项是否关联显示',
    dept_check_strictly tinyint(1)  default 1   null comment '部门树选择项是否关联显示',
    status              char                    not null comment '角色状态（0正常 1停用）',
    del_flag            char        default '0' null comment '删除标志（0代表存在 2代表删除）',
    create_by           varchar(64) default ''  null comment '创建者',
    create_time         datetime                null comment '创建时间',
    update_by           varchar(64) default ''  null comment '更新者',
    update_time         datetime                null comment '更新时间',
    remark              varchar(500)            null comment '备注'
)
    comment '角色信息表';

create table sys_role_dept
(
    role_id bigint not null comment '角色ID',
    dept_id bigint not null comment '部门ID',
    primary key (role_id, dept_id)
)
    comment '角色和部门关联表';

create table sys_role_menu
(
    role_id bigint not null comment '角色ID',
    menu_id bigint not null comment '菜单ID',
    primary key (role_id, menu_id)
)
    comment '角色和菜单关联表';

create table sys_user
(
    user_id         bigint auto_increment comment '用户ID'
        primary key,
    dept_id         bigint                    null comment '部门ID',
    user_name       varchar(30)               not null comment '用户账号',
    job_code        varchar(30)               null comment '用户工号',
    cn_name         varchar(30)               not null comment '中文名',
    user_type       varchar(2)   default '00' null comment '用户类型（00系统用户）',
    email           varchar(50)  default ''   null comment '用户邮箱',
    phone_number    varchar(11)  default ''   null comment '手机号码',
    sex             char         default '0'  null comment '用户性别（0男 1女 2未知）',
    avatar          varchar(100) default ''   null comment '头像地址',
    password        varchar(100) default ''   null comment '密码',
    status          char         default '0'  null comment '账号状态（0正常 1停用）',
    del_flag        char         default '0'  null comment '删除标志（0代表存在 2代表删除）',
    login_ip        varchar(128) default ''   null comment '最后登录IP',
    login_date      datetime                  null comment '最后登录时间',
    pwd_update_date datetime                  null comment '密码最后更新时间',
    create_by       varchar(64)  default ''   null comment '创建者',
    create_time     datetime                  null comment '创建时间',
    update_by       varchar(64)  default ''   null comment '更新者',
    update_time     datetime                  null comment '更新时间',
    remark          varchar(500)              null comment '备注',
    constraint uk_job_code
        unique (job_code)
)
    comment '用户信息表';

create table sys_user_post
(
    user_id bigint not null comment '用户ID',
    post_id bigint not null comment '岗位ID',
    primary key (user_id, post_id)
)
    comment '用户与岗位关联表';

create table sys_user_role
(
    user_id bigint not null comment '用户ID',
    role_id bigint not null comment '角色ID',
    primary key (user_id, role_id)
)
    comment '用户和角色关联表';

