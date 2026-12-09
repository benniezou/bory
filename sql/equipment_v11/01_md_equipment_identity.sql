-- 设备管理 V1.1 · 01 身份层建表（裁定①：新建 md_equipment，不是把 eam_equipment 转正）
--
-- 形状取自《设备管理 V1.1 最终数据库设计》§8.1/§8.2，逐列未改，两点说明：
--   1. active_flag / active_asset_id 用 STORED 生成列 —— 与现库约定（eam_equipment /
--      asset_equipment_info 均为 VIRTUAL）不一致，属文档原样；改 VIRTUAL 需另行裁定。
--   2. uk_equipment_asset_active(active_asset_id) 之所以有效，是因为 asset_id 为空时
--      生成列也是 NULL（MySQL 唯一键放过多个 NULL），而两个有效设备指向同一资产时
--      两行都非 NULL → 被拦。直接对可空的 asset_id 建唯一键则会整条失效。
--
-- 幂等：全部 CREATE TABLE IF NOT EXISTS，重复执行只报 1050 前的 skip（无副作用）。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS md_equipment (
    id                  BIGINT NOT NULL COMMENT '主键，雪花ID',
    company_id          BIGINT NOT NULL COMMENT '公司ID',
    factory_id          BIGINT NULL COMMENT '工厂ID，兼容工厂维度',
    plant_code          VARCHAR(32) NULL COMMENT '工厂编码',
    equipment_code      VARCHAR(64) NOT NULL COMMENT '设备运营编号，独立编码',
    equipment_name      VARCHAR(128) NOT NULL COMMENT '设备名称',
    equipment_type      VARCHAR(32) NOT NULL COMMENT '设备类型：PRODUCTION/COMPUTER/SERVER/NETWORK/SURVEILLANCE/INSPECTION/OFFICE/TRANSPORT/AUXILIARY/OTHER（TRANSPORT/AUXILIARY 为 2026-12-09 按现网数据补，见 00_README）',
    equipment_category  VARCHAR(64) NULL COMMENT '设备分类',
    equipment_model     VARCHAR(128) NULL COMMENT '规格型号',
    manufacturer        VARCHAR(128) NULL COMMENT '制造商',
    brand               VARCHAR(64) NULL COMMENT '品牌',
    serial_number       VARCHAR(128) NULL COMMENT '出厂序列号',
    asset_id            BIGINT NULL COMMENT '关联固定资产ID，asset_info.id',
    asset_code          VARCHAR(64) NULL
                        COMMENT '来源固定资产编号快照（只读冗余，供台账按资产编号检索；新建档的设备编号是 EQP- 口径，与它不同）',
    workshop_id         BIGINT NULL COMMENT '车间ID',
    production_line_id  BIGINT NULL COMMENT '产线ID',
    workcenter_id       BIGINT NULL COMMENT '工作中心ID',
    location_id         BIGINT NULL COMMENT '设备位置ID',
    department_id       BIGINT NULL COMMENT '使用部门ID',
    responsible_user_id BIGINT NULL COMMENT '设备责任人ID',
    install_date        DATE NULL COMMENT '安装日期',
    commission_date     DATE NULL COMMENT '投产日期',
    equipment_status    VARCHAR(32) NOT NULL DEFAULT 'IDLE'
                        COMMENT '状态：IDLE/RUNNING/STOPPED/MAINTENANCE/REPAIR/SCRAPPED',
    management_source   VARCHAR(32) NOT NULL DEFAULT 'MANUAL'
                        COMMENT '建档来源：MANUAL/ASSET_IMPORT/ERP_SYNC',
    is_deleted          TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常，1删除',
    active_flag         TINYINT GENERATED ALWAYS AS
                        (IF(is_deleted = 0, 1, NULL)) STORED,
    active_asset_id     BIGINT GENERATED ALWAYS AS
                        (IF(is_deleted = 0, asset_id, NULL)) STORED,
    version             INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by           VARCHAR(64) NULL,
    create_time         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    update_by           VARCHAR(64) NULL,
    update_time         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                        ON UPDATE CURRENT_TIMESTAMP(3),
    remark              VARCHAR(500) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_equipment_code_active
        (company_id, equipment_code, active_flag),
    UNIQUE KEY uk_equipment_asset_active (active_asset_id),
    KEY idx_equipment_type_status
        (company_id, equipment_type, equipment_status),
    KEY idx_equipment_line
        (production_line_id, workcenter_id),
    KEY idx_equipment_serial (serial_number),
    KEY idx_equipment_asset_code (asset_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci COMMENT='统一设备运营身份主表';

CREATE TABLE IF NOT EXISTS md_equipment_migration_map (
    id              BIGINT NOT NULL COMMENT '主键，雪花ID',
    source_table    VARCHAR(64) NOT NULL COMMENT '旧表名称',
    source_id       BIGINT NOT NULL COMMENT '旧表主键',
    source_asset_id BIGINT NULL COMMENT '旧固定资产ID',
    equipment_id    BIGINT NOT NULL COMMENT '新设备ID',
    equipment_code  VARCHAR(64) NOT NULL COMMENT '设备编号快照',
    migrate_status  VARCHAR(24) NOT NULL DEFAULT 'PENDING'
                    COMMENT 'PENDING/SUCCESS/FAILED/VERIFIED',
    error_message   VARCHAR(1000) NULL COMMENT '迁移异常信息',
    create_time     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    update_time     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_migration_source (source_table, source_id),
    UNIQUE KEY uk_migration_equipment (equipment_id),
    KEY idx_migration_asset (source_asset_id),
    KEY idx_migration_status (migrate_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci COMMENT='设备身份迁移映射表';
