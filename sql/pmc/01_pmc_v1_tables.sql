-- ============================================================================
-- 制造业 ERP PMC 生产计划管理中心 V1.0 —— 建表脚本（benerp 口径）
-- 范围：需求池 / MPS / 排程 / 齐套 / 监控 / 变更 共 14 张表。
-- 不含：MRP 相关表（复用现有 mrp_plan / mrp_plan_run / mrp_requirement /
--       mrp_supply / mrp_allocation / mrp_shortage / mrp_purchase_suggestion /
--       mrp_production_suggestion），缺料与建议一律读 MRP 现有数据。
-- 房内规范（对齐 bory-production，与 bory-pm 的 is_deleted 口径不同，理由见下）：
--   主键雪花 BIGINT；删除标志 del_flag char default '0'（0存在 2删除），实体侧 @TableLogic；
--   审计列 create_by/create_time/update_by/update_time 由 BaseEntity + BoryMetaObjectHandler 兜底填充；
--   物料信息按仓库惯例做快照列（material_code/name/spec_model/base_unit_id/base_uom），
--   供列表与历史追溯使用，不随物料主档改名而漂移。
--   不加 update_by_name：本仓 BoryMetaObjectHandler 只对实体上标了 @TableField(fill=...) 的字段生效，
--   BaseEntity 未声明 updateByName，生产模块实体也未声明，故不加该列（加了也没有写入方）。
--   不加 is_deleted：全局未设 logic-delete-field，逻辑删除按实体逐个 @TableLogic 启用。
-- 索引全部内联进 CREATE TABLE：配合 if not exists 使整份脚本可重复执行。
-- 依赖：sales_order / sales_order_line（需求来源）、pm_project（项目档案：需求行的物料与数量
--       由计划员手工录入，pm_project_requirement 是软件需求条目表、无物料无数量，不作为来源）、
--       production_order / production_order_material（齐套对象）、os_order / os_order_detail（委外在途）、
--       site（车间产线）、inv_*（供应）。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 一、需求池
-- 补 MRP 的缺口：现有 MRP 没有需求表，需求输入是「未结案工单待领料行」。
-- PMC 需求池负责把销售订单行 / 项目需求 / 手工预测统一纳管，再交给 MPS。
-- ----------------------------------------------------------------------------

create table if not exists pmc_demand
(
    id              bigint                       not null comment '主键ID（雪花）' primary key,
    demand_no       varchar(48)                  not null comment '需求单号（DEM-YYYYMM-XXXXX，编码中心 PMC_DEMAND 发号）',
    source_type     varchar(24) default 'MANUAL' not null comment '需求来源：SALES_ORDER销售订单/PROJECT项目（物料行手工录入）/MANUAL手工/FORECAST预测（字典 erp_pmc_demand_source）',
    source_doc_id   bigint                       null comment '来源单据ID（sales_order.id / pm_project.id；手工与预测为空）',
    source_doc_no   varchar(64)                  null comment '来源单据号快照',
    source_doc_date date                         null comment '来源单据日期快照（销售订单 order_date / 项目立项日）',
    priority        int         default 5        not null comment '需求优先级（1-9，1最高）',
    required_date   date                         null comment '需求交期（明细行最早需求日期，便于列表筛选）',
    status          varchar(24) default 'DRAFT'  not null comment '需求状态：DRAFT草稿/OPEN待计划/PLANNING计划中/PLANNED已排产/CLOSED已关闭/CANCELLED已取消（字典 erp_pmc_demand_status）',
    remark          varchar(500)                 null comment '备注',
    del_flag        char        default '0'      not null comment '删除标志（0存在 2删除）',
    create_by       varchar(64) default ''       null comment '创建者',
    create_time     datetime                     null comment '创建时间',
    update_by       varchar(64) default ''       null comment '更新者',
    update_time     datetime                     null comment '更新时间',
    constraint uk_pmc_demand_no unique (demand_no, del_flag),
    index idx_pmc_demand_source (source_type, source_doc_id),
    index idx_pmc_demand_status (status, required_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC需求池主表';

-- 不落 planned_qty：已排产量 = SUM(pmc_mps_demand_rel.allocated_qty)，可由现有数据组合，
-- 按「能组合就不新增字段」的口径不重复存，避免 MPS 重排后与关系表漂移。
-- 客户信息同理不落列：销售来源经 source_doc_id 关联 sales_order 取客户，列表由 Mapper JOIN 得出。
create table if not exists pmc_demand_line
(
    id             bigint                          not null comment '主键ID（雪花）' primary key,
    demand_id      bigint                          not null comment '需求单ID（pmc_demand.id）',
    line_no        int                             not null comment '行号（10步进）',
    source_line_id bigint                          null comment '来源明细行ID（销售来源=sales_order_line.id；项目/手工/预测无上游行，为空）',
    material_id    bigint                          not null comment '物料ID',
    material_code  varchar(64)                     not null comment '物料编码快照',
    material_name  varchar(200)                    not null comment '物料名称快照',
    spec_model     varchar(255)                    null comment '规格型号快照',
    base_unit_id   bigint                          null comment '基本计量单位ID',
    base_uom       varchar(32)                     null comment '基本单位名称快照',
    demand_qty     decimal(18, 6) default 0.000000 not null comment '需求数量（基本单位）',
    required_date  date                            not null comment '需求交期',
    line_status    varchar(24)   default 'OPEN'    not null comment '行状态：OPEN待计划/PARTIAL部分排产/PLANNED已排产/CLOSED已关闭（字典 erp_pmc_demand_line_status；由 MPS 分配服务单点维护，非读时派生）',
    remark         varchar(500)                    null comment '备注',
    del_flag       char          default '0'       not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64)   default ''        null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)   default ''        null comment '更新者',
    update_time    datetime                        null comment '更新时间',
    constraint uk_pmc_demand_line unique (demand_id, line_no, del_flag),
    index idx_pmc_demand_line_material (material_id, required_date),
    index idx_pmc_demand_line_source (source_line_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC需求池明细';

-- ----------------------------------------------------------------------------
-- 二、主生产计划 MPS
-- MPS 是产销平衡层：净需求口径与 MRP 不同。
-- MRP 故意只把 mrp_suggestion_id 非空的工单算作可分配供应（销售/手工工单产出属履约交付），
-- 因此 MPS 的 supply_qty 必须自己算：库存可用 + 在途采购 + 全部未结案工单剩余产出 + 已占 MPS 量。
-- gross/supply/net 三列是运算时点快照，用于审计「这个计划当时凭什么这么排」，不随库存变化实时刷新。
-- ----------------------------------------------------------------------------

create table if not exists pmc_mps_plan
(
    id            bigint                       not null comment '主键ID（雪花）' primary key,
    plan_no       varchar(48)                  not null comment 'MPS计划号（MPS-YYYYMM-XXXXX，编码中心 PMC_MPS_PLAN 发号）',
    plan_name     varchar(128)                 not null comment '计划名称',
    period_type   varchar(16) default 'MONTH'  not null comment '计划期间类型：WEEK周/MONTH月（字典 erp_pmc_mps_period_type）',
    horizon_start date                         not null comment '展望期开始日期',
    horizon_end   date                         not null comment '展望期结束日期',
    status        varchar(24) default 'DRAFT'  not null comment '计划状态：DRAFT草稿/APPROVED已审核/RELEASED已下达/CLOSED已关闭/CANCELLED已取消（字典 erp_pmc_mps_plan_status）',
    approved_by   varchar(64)                  null comment '审核人',
    approved_time datetime                     null comment '审核时间',
    remark        varchar(500)                 null comment '备注',
    del_flag      char        default '0'      not null comment '删除标志（0存在 2删除）',
    create_by     varchar(64) default ''       null comment '创建者',
    create_time   datetime                     null comment '创建时间',
    update_by     varchar(64) default ''       null comment '更新者',
    update_time   datetime                     null comment '更新时间',
    constraint uk_pmc_mps_plan_no unique (plan_no, del_flag),
    index idx_pmc_mps_plan_status (status, horizon_start)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC主生产计划';

create table if not exists pmc_mps_line
(
    id               bigint                          not null comment '主键ID（雪花）' primary key,
    plan_id          bigint                          not null comment 'MPS计划ID（pmc_mps_plan.id）',
    line_no          int                             not null comment '行号（10步进）',
    material_id      bigint                          not null comment '物料ID',
    material_code    varchar(64)                     not null comment '物料编码快照',
    material_name    varchar(200)                    not null comment '物料名称快照',
    spec_model       varchar(255)                    null comment '规格型号快照',
    base_unit_id     bigint                          null comment '基本计量单位ID',
    base_uom         varchar(32)                     null comment '基本单位名称快照',
    period_start     date                            not null comment '计划期间开始',
    period_end       date                            not null comment '计划期间结束',
    gross_demand_qty decimal(18, 6) default 0.000000 not null comment '毛需求（运算时点该期间需求合计）',
    supply_qty       decimal(18, 6) default 0.000000 not null comment '可用供应（运算时点：库存可用+在途采购+全部未结案工单剩余产出+已占MPS量）',
    net_qty          decimal(18, 6) default 0.000000 not null comment '净需求 = max(毛需求 − 可用供应, 0)',
    plan_qty         decimal(18, 6) default 0.000000 not null comment '计划生产数量（默认=净需求，允许计划员调整）',
    required_date    date                            null comment '期间内最早需求交期',
    line_status      varchar(24)   default 'DRAFT'   not null comment '行状态：DRAFT草稿/APPROVED已审核/SCHEDULED已排程/ORDERED已建工单/CLOSED已关闭（字典 erp_pmc_mps_line_status）',
    remark           varchar(500)                    null comment '备注',
    del_flag         char          default '0'       not null comment '删除标志（0存在 2删除）',
    create_by        varchar(64)   default ''        null comment '创建者',
    create_time      datetime                        null comment '创建时间',
    update_by        varchar(64)   default ''        null comment '更新者',
    update_time      datetime                        null comment '更新时间',
    constraint uk_pmc_mps_line unique (plan_id, material_id, period_start, del_flag),
    index idx_pmc_mps_line_material (material_id, period_start)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC主生产计划明细';

-- 需求挂钩关系（pegging）：回答「这批计划量是为哪张订单排的」，支撑订单交付跟踪与变更影响分析。
-- 无 del_flag：MPS 重排时按 mps_line_id 整批物理替换，与 production_order_mrp_rel 同口径。
create table if not exists pmc_mps_demand_rel
(
    id             bigint                          not null comment '主键ID（雪花）' primary key,
    mps_line_id    bigint                          not null comment 'MPS明细行ID（pmc_mps_line.id）',
    demand_line_id bigint                          not null comment '需求明细行ID（pmc_demand_line.id）',
    allocated_qty  decimal(18, 6) default 0.000000 not null comment '本MPS行分配给该需求行的数量',
    create_by      varchar(64)   default ''        null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)   default ''        null comment '更新者',
    update_time    datetime                        null comment '更新时间',
    constraint uk_pmc_mps_demand_rel unique (mps_line_id, demand_line_id),
    index idx_pmc_mps_rel_demand (demand_line_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC MPS与需求明细关联表';

-- ----------------------------------------------------------------------------
-- 三、生产排程
-- 仓库现有无工作日历/班次表（只有 Quartz 自带 QRTZ_CALENDARS），日历为全新建设。
-- 排程任务落 production_order_id：MPS → 排程 → 建 DRAFT 工单 → PMC 决定何时下达。
-- 必须停在 DRAFT：MRP 只消费 RELEASED/IN_PROGRESS/PARTIAL_COMPLETED 的工单，
-- 而下达会立刻按行锁库存，所以「何时下达」是排程层的决策，不由 MPS 直接下达。
-- ----------------------------------------------------------------------------

create table if not exists pmc_schedule_plan
(
    id             bigint                       not null comment '主键ID（雪花）' primary key,
    plan_no        varchar(48)                  not null comment '排程计划号（SCH-YYYYMM-XXXXX，编码中心 PMC_SCHEDULE_PLAN 发号）',
    plan_name      varchar(128)                 not null comment '排程计划名称',
    mps_plan_id    bigint                       null comment '来源MPS计划ID（pmc_mps_plan.id；空=独立排程）',
    horizon_start  date                         not null comment '排程展望期开始',
    horizon_end    date                         not null comment '排程展望期结束',
    status         varchar(24) default 'DRAFT'  not null comment '排程状态：DRAFT草稿/PUBLISHED已发布/CLOSED已关闭（字典 erp_pmc_schedule_plan_status）',
    published_by   varchar(64)                  null comment '发布人',
    published_time datetime                     null comment '发布时间',
    remark         varchar(500)                 null comment '备注',
    del_flag       char        default '0'      not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64) default ''       null comment '创建者',
    create_time    datetime                     null comment '创建时间',
    update_by      varchar(64) default ''       null comment '更新者',
    update_time    datetime                     null comment '更新时间',
    constraint uk_pmc_schedule_plan_no unique (plan_no, del_flag),
    index idx_pmc_schedule_plan_status (status, horizon_start)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC排程计划';

create table if not exists pmc_schedule_task
(
    id                  bigint                          not null comment '主键ID（雪花）' primary key,
    plan_id             bigint                          not null comment '排程计划ID（pmc_schedule_plan.id）',
    line_no             int                             not null comment '行号（10步进）',
    mps_line_id         bigint                          null comment '来源MPS明细行ID（pmc_mps_line.id）',
    material_id         bigint                          not null comment '物料ID',
    material_code       varchar(64)                     not null comment '物料编码快照',
    material_name       varchar(200)                    not null comment '物料名称快照',
    spec_model          varchar(255)                    null comment '规格型号快照',
    base_unit_id        bigint                          null comment '基本计量单位ID',
    base_uom            varchar(32)                     null comment '基本单位名称快照',
    schedule_qty        decimal(18, 6) default 0.000000 not null comment '排程数量',
    workshop_site_id    bigint                          not null comment '车间/产线地点ID（site.id，primary_usage=PRODUCTION）',
    workshop_site_code  varchar(48)                     null comment '车间/产线编码快照',
    workshop_site_name  varchar(120)                    null comment '车间/产线名称快照',
    plan_start_date     date                            not null comment '计划开工日期',
    plan_end_date       date                            not null comment '计划完工日期',
    sequence_no         int            default 10        not null comment '同产线同日的排程顺序号（10步进）',
    priority            int            default 5         not null comment '排程优先级（1-9，1最高）',
    production_order_id bigint                          null comment '已建生产工单ID（production_order.id）',
    production_order_no varchar(48)                     null comment '已建生产工单号快照',
    task_status         varchar(24)   default 'PENDING' not null comment '任务状态：PENDING待建单/ORDERED已建单/RELEASED已下达/IN_PROGRESS进行中/COMPLETED已完工/CANCELLED已取消（字典 erp_pmc_schedule_task_status）',
    remark              varchar(500)                    null comment '备注',
    del_flag            char          default '0'       not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64)   default ''        null comment '创建者',
    create_time         datetime                        null comment '创建时间',
    update_by           varchar(64)   default ''        null comment '更新者',
    update_time         datetime                        null comment '更新时间',
    constraint uk_pmc_schedule_task unique (plan_id, line_no, del_flag),
    index idx_pmc_task_site_date (workshop_site_id, plan_start_date, sequence_no),
    index idx_pmc_task_order (production_order_id),
    index idx_pmc_task_mps_line (mps_line_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC生产任务排程';

create table if not exists pmc_schedule_calendar
(
    id            bigint                          not null comment '主键ID（雪花）' primary key,
    site_id       bigint                          not null comment '车间/产线地点ID（site.id，primary_usage=PRODUCTION）',
    site_code     varchar(48)                     not null comment '车间/产线编码快照',
    site_name     varchar(120)                    not null comment '车间/产线名称快照',
    calendar_date date                            not null comment '日历日期',
    shift_code    varchar(24)   default 'DAY'     not null comment '班次编码（字典 erp_pmc_shift_code，默认 DAY 白班）',
    day_type      varchar(16)   default 'WORK'    not null comment '日期类型：WORK工作日/REST休息日/HOLIDAY节假日（字典 erp_pmc_calendar_day_type）',
    capacity_qty  decimal(18, 6) default 0.000000 not null comment '本班次标准产能（基本单位，0=不排产）',
    remark        varchar(500)                    null comment '备注',
    del_flag      char          default '0'       not null comment '删除标志（0存在 2删除）',
    create_by     varchar(64)   default ''        null comment '创建者',
    create_time   datetime                        null comment '创建时间',
    update_by     varchar(64)   default ''        null comment '更新者',
    update_time   datetime                        null comment '更新时间',
    constraint uk_pmc_calendar unique (site_id, calendar_date, shift_code, del_flag),
    index idx_pmc_calendar_date (calendar_date, day_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC工作日历';

-- ----------------------------------------------------------------------------
-- 四、齐套检查
-- 与 MRP 缺料、releaseMo 锁料三者的边界：
--   MRP 缺口 = 计划层（按批次重建的物料净缺口快照）；
--   releaseMo = 执行层锁料（单工单 FIFO 预占库存，先到先得，不看别的工单）；
--   PMC 齐套 = 执行层模拟（不锁料，按优先级+交期把供应依次分给多张待下达工单，
--             回答「按这个顺序排下去，哪些工单能齐套、缺多少」）。
-- 检查对象是已建工单的 production_order_material 用料行，因此不做 BOM 展开（展开归 MRP）。
-- 供应口径比 MRP 多一类：委外（os_order），MRP 供应池不含委外。
-- ----------------------------------------------------------------------------

create table if not exists pmc_kit_check
(
    id                      bigint                           not null comment '主键ID（雪花）' primary key,
    check_no                varchar(48)                      not null comment '齐套检查单号（KIT-YYYYMM-XXXXX，编码中心 PMC_KIT_CHECK 发号）',
    check_type              varchar(24) default 'SIMULATION' not null comment '检查类型：SIMULATION模拟齐套（不锁料）/RELEASE下达复核（字典 erp_pmc_kit_check_type）',
    scope_type              varchar(24) default 'ALL'        not null comment '检查范围：ALL全部待下达工单/SITE按车间/SCHEDULE按排程计划（字典 erp_pmc_kit_scope）',
    scope_ref_id            bigint                           null comment '范围引用ID（site.id 或 pmc_schedule_plan.id；ALL为空）',
    scope_ref_no            varchar(64)                      null comment '范围引用编码快照',
    order_count             int         default 0            not null comment '参与检查的工单数',
    kitted_count            int         default 0            not null comment '可齐套工单数',
    shortage_count          int         default 0            not null comment '缺料工单数',
    shortage_material_count int         default 0            not null comment '缺料物料种类数',
    check_time              datetime                         not null comment '检查时点',
    status                  varchar(24) default 'COMPLETED'  not null comment '检查状态：RUNNING检查中/COMPLETED已完成/FAILED失败（字典 erp_pmc_kit_check_status）',
    error_message           varchar(1000)                    null comment '失败原因',
    remark                  varchar(500)                     null comment '备注',
    del_flag                char        default '0'          not null comment '删除标志（0存在 2删除）',
    create_by               varchar(64) default ''           null comment '创建者',
    create_time             datetime                         null comment '创建时间',
    update_by               varchar(64) default ''           null comment '更新者',
    update_time             datetime                         null comment '更新时间',
    constraint uk_pmc_kit_check_no unique (check_no, del_flag),
    index idx_pmc_kit_check_time (check_time, check_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC齐套检查主表';

-- 只落 allocated_qty / shortage_qty 汇总口径；供应构成（库存/在途/建议/委外各占多少）
-- 由明细接口按当前时点重算返回，不落列，避免检查单与库存实况漂移。
create table if not exists pmc_kit_check_line
(
    id                  bigint                          not null comment '主键ID（雪花）' primary key,
    check_id            bigint                          not null comment '齐套检查单ID（pmc_kit_check.id）',
    line_no             int                             not null comment '行号（10步进）',
    production_order_id bigint                          not null comment '生产工单ID（production_order.id）',
    production_order_no varchar(48)                     not null comment '生产工单号快照',
    mo_material_id      bigint                          not null comment '工单用料行ID（production_order_material.id）',
    material_id         bigint                          not null comment '物料ID',
    material_code       varchar(64)                     not null comment '物料编码快照',
    material_name       varchar(200)                    not null comment '物料名称快照',
    base_unit_id        bigint                          null comment '基本计量单位ID',
    base_uom            varchar(32)                     null comment '基本单位名称快照',
    required_qty        decimal(18, 6) default 0.000000 not null comment '待领需求量（required − issued + returned，与 MRP 口径一致）',
    allocated_qty       decimal(18, 6) default 0.000000 not null comment '本次模拟分配到的供应量',
    shortage_qty        decimal(18, 6) default 0.000000 not null comment '缺口 = max(待领需求 − 模拟分配, 0)',
    required_date       date                            null comment '需求日期（取工单计划完工日）',
    line_status         varchar(24)   default 'KITTING' not null comment '行状态：KITTING可齐套/SHORTAGE缺料（字典 erp_pmc_kit_line_status）',
    remark              varchar(500)                    null comment '备注',
    del_flag            char          default '0'       not null comment '删除标志（0存在 2删除）',
    create_by           varchar(64)   default ''        null comment '创建者',
    create_time         datetime                        null comment '创建时间',
    update_by           varchar(64)   default ''        null comment '更新者',
    update_time         datetime                        null comment '更新时间',
    constraint uk_pmc_kit_line unique (check_id, mo_material_id, del_flag),
    index idx_pmc_kit_line_order (production_order_id),
    index idx_pmc_kit_line_material (material_id, line_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC齐套检查明细';

-- ----------------------------------------------------------------------------
-- 五、计划执行监控
-- 快照是时点冻结的派生值（天然可由工单/任务现算），落表只为留存趋势，
-- 由每日定时任务生成，不允许业务侧手工改写。
-- ----------------------------------------------------------------------------

create table if not exists pmc_monitor_snapshot
(
    id             bigint                          not null comment '主键ID（雪花）' primary key,
    snapshot_date  date                            not null comment '快照日期',
    site_id        bigint        default 0         not null comment '车间/产线地点ID（0=全厂汇总）',
    site_name      varchar(120)                    null comment '车间/产线名称快照（0时为「全厂」）',
    task_total     int           default 0         not null comment '排程任务总数',
    task_ordered   int           default 0         not null comment '已建工单任务数',
    task_released  int           default 0         not null comment '已下达任务数',
    task_completed int           default 0         not null comment '已完工任务数',
    task_delayed   int           default 0         not null comment '延期任务数（计划完工日已过且未完工）',
    order_shortage int           default 0         not null comment '缺料工单数（production_order.material_reserve_status=PARTIAL）',
    plan_qty       decimal(18, 6) default 0.000000 not null comment '计划数量合计',
    completed_qty  decimal(18, 6) default 0.000000 not null comment '已完工数量合计',
    create_by      varchar(64)   default ''        null comment '创建者',
    create_time    datetime                        null comment '创建时间',
    update_by      varchar(64)   default ''        null comment '更新者',
    update_time    datetime                        null comment '更新时间',
    constraint uk_pmc_snapshot unique (snapshot_date, site_id),
    index idx_pmc_snapshot_site (site_id, snapshot_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC生产计划执行快照';

create table if not exists pmc_monitor_alert
(
    id             bigint                       not null comment '主键ID（雪花）' primary key,
    alert_no       varchar(48)                  not null comment '预警单号（ALT-YYYYMM-XXXXX，编码中心 PMC_ALERT 发号）',
    alert_type     varchar(24)                  not null comment '预警类型：SHORTAGE缺料/DELAY延期/CAPACITY产能/QTY偏差（字典 erp_pmc_alert_type）',
    severity       varchar(16) default 'MEDIUM' not null comment '严重程度：HIGH高/MEDIUM中/LOW低（字典 erp_pmc_alert_severity）',
    biz_type       varchar(32)                  not null comment '关联对象类型：SCHEDULE_TASK/PRODUCTION_ORDER/MPS_LINE',
    biz_id         bigint                       not null comment '关联对象ID',
    biz_no         varchar(64)                  null comment '关联对象单号快照',
    material_id    bigint                       null comment '相关物料ID（缺料类预警必填）',
    material_code  varchar(64)                  null comment '物料编码快照',
    material_name  varchar(200)                 null comment '物料名称快照',
    alert_title    varchar(200)                 not null comment '预警标题',
    alert_content  varchar(1000)                null comment '预警明细',
    alert_status   varchar(24) default 'OPEN'   not null comment '预警状态：OPEN待处理/ACKED已确认/CLOSED已关闭（字典 erp_pmc_alert_status）',
    ack_by         varchar(64)                  null comment '确认人',
    ack_time       datetime                     null comment '确认时间',
    close_by       varchar(64)                  null comment '关闭人',
    close_time     datetime                     null comment '关闭时间',
    handle_remark  varchar(500)                 null comment '处理说明',
    del_flag       char        default '0'      not null comment '删除标志（0存在 2删除）',
    create_by      varchar(64) default ''       null comment '创建者',
    create_time    datetime                     null comment '创建时间',
    update_by      varchar(64) default ''       null comment '更新者',
    update_time    datetime                     null comment '更新时间',
    constraint uk_pmc_alert_no unique (alert_no, del_flag),
    index idx_pmc_alert_status (alert_status, alert_type, severity),
    index idx_pmc_alert_biz (biz_type, biz_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC生产异常预警';

-- ----------------------------------------------------------------------------
-- 六、计划变更
-- 变更单审核通过后才允许生效（effect_status），生效动作逐行记录结果，
-- 便于「改了什么、生效了没有」追溯；变更行是审计记录，不做逻辑删除。
-- ----------------------------------------------------------------------------

create table if not exists pmc_change_order
(
    id              bigint                       not null comment '主键ID（雪花）' primary key,
    change_no       varchar(48)                  not null comment '变更单号（CHG-YYYYMM-XXXXX，编码中心 PMC_CHANGE 发号）',
    change_type     varchar(24)                  not null comment '变更类型：MPS计划变更/SCHEDULE排程变更/QTY数量变更/DATE交期变更/CANCEL取消（字典 erp_pmc_change_type）',
    source_doc_type varchar(32)                  null comment '被变更对象类型：MPS_PLAN/MPS_LINE/SCHEDULE_TASK',
    source_doc_id   bigint                       null comment '被变更对象ID',
    source_doc_no   varchar(64)                  null comment '被变更对象单号快照',
    change_reason   varchar(500)                 not null comment '变更原因',
    apply_by        varchar(64)                  null comment '申请人',
    apply_time      datetime                     null comment '申请时间',
    audit_status    varchar(24) default 'DRAFT'  not null comment '审核状态：DRAFT草稿/PENDING待审核/APPROVED已审核/REJECTED已驳回（字典 erp_pmc_audit_status）',
    audit_by        varchar(64)                  null comment '审核人',
    audit_time      datetime                     null comment '审核时间',
    audit_remark    varchar(500)                 null comment '审核意见',
    effect_status   varchar(24) default 'PENDING' not null comment '生效状态：PENDING待生效/APPLIED已生效/FAILED生效失败（字典 erp_pmc_effect_status）',
    effect_time     datetime                     null comment '生效时间',
    effect_message  varchar(1000)                null comment '生效结果说明',
    remark          varchar(500)                 null comment '备注',
    del_flag        char        default '0'      not null comment '删除标志（0存在 2删除）',
    create_by       varchar(64) default ''       null comment '创建者',
    create_time     datetime                     null comment '创建时间',
    update_by       varchar(64) default ''       null comment '更新者',
    update_time     datetime                     null comment '更新时间',
    constraint uk_pmc_change_no unique (change_no, del_flag),
    index idx_pmc_change_audit (audit_status, effect_status, apply_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC计划变更单';

create table if not exists pmc_change_line
(
    id           bigint        not null comment '主键ID（雪花）' primary key,
    change_id    bigint        not null comment '变更单ID（pmc_change_order.id）',
    line_no      int           not null comment '行号（10步进）',
    biz_type     varchar(32)   not null comment '被变更对象类型：MPS_LINE/SCHEDULE_TASK',
    biz_id       bigint        not null comment '被变更对象ID',
    biz_no       varchar(64)   null comment '被变更对象单号快照',
    field_name   varchar(64)   not null comment '变更字段名（实体属性名，如 planQty / planStartDate）',
    field_label  varchar(64)   null comment '变更字段中文名',
    old_value    varchar(255)  null comment '变更前值（文本快照）',
    new_value    varchar(255)  null comment '变更后值（文本快照）',
    applied_flag tinyint(1)    default 0 not null comment '是否已生效：0否 1是',
    apply_time   datetime      null comment '生效时间',
    apply_result varchar(500)  null comment '生效结果',
    create_by    varchar(64)   default '' null comment '创建者',
    create_time  datetime      null comment '创建时间',
    constraint uk_pmc_change_line unique (change_id, line_no),
    index idx_pmc_change_line_biz (biz_type, biz_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'PMC计划变更明细';
