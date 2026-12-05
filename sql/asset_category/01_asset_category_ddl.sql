-- =====================================================================
-- 固定资产分类字典 V1.0 —— 数据库结构
-- 适用：MySQL 8+ / 本项目 aerps（RuoYi + MyBatis-Plus）
--
-- 与设计稿的字段级适配说明：
--   1. 设计稿表名 am_asset_category / am_asset_category_depreciation；
--      本仓资产模块统一使用 asset_* 前缀，实际表名改为
--      asset_category / asset_category_depreciation。
--   2. 设计稿假设资产主档为 am_asset；本仓实际表为 asset_info，
--      ALTER 语句按 asset_info 适配。
--   3. asset_info 已有 depreciation_method / useful_life_months / residual_rate，
--      本次不重复新增，只补充分类关联与折旧起算字段。
--   4. 主键统一雪花 ID，Java 实体使用 IdType.ASSIGN_ID，SQL 不预置业务数据 ID。
--
-- 幂等：表使用 CREATE TABLE IF NOT EXISTS；列/索引通过存储过程判存在后添加。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 资产分类主表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS asset_category
(
    id             BIGINT        NOT NULL COMMENT '主键，雪花ID',

    parent_id      BIGINT        NULL COMMENT '父级分类ID，根节点为空',

    category_code  VARCHAR(50)   NOT NULL COMMENT '分类编码',
    national_code  VARCHAR(20)   NULL COMMENT '国标分类编码（Excel「分类说明」列，企业补充细类为空）',
    category_name  VARCHAR(100)  NOT NULL COMMENT '分类名称',

    category_level INT           NOT NULL DEFAULT 1 COMMENT '分类层级，根节点为1',
    category_path  VARCHAR(1500) NOT NULL COMMENT '分类路径，存储祖先ID路径，如 /10001/10002/',

    is_leaf        TINYINT       NOT NULL DEFAULT 1 COMMENT '是否末级分类：1是，0否',
    sort_order     INT           NOT NULL DEFAULT 0 COMMENT '同级排序号',

    status         TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：1启用，0停用',

    description    VARCHAR(500)  NULL COMMENT '分类说明',
    remark         VARCHAR(500)  NULL COMMENT '备注',

    create_by      VARCHAR(64)   NULL COMMENT '创建人',
    create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    update_by      VARCHAR(64)   NULL COMMENT '更新人',
    update_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
                                 ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    del_flag       CHAR(1)       NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

    PRIMARY KEY (id),

    UNIQUE KEY uk_asset_category_code (category_code),

    KEY idx_asset_category_parent (parent_id),
    KEY idx_asset_category_path (category_path(191)),
    KEY idx_asset_category_status (status),
    KEY idx_asset_category_level (category_level),
    KEY idx_asset_category_leaf (is_leaf)

) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci
  COMMENT = '固定资产分类字典';

-- ---------------------------------------------------------------------
-- 2. 分类默认折旧规则表
--    仅保存「新建资产时的默认值」，资产档案保存自己的实际参数快照。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS asset_category_depreciation
(
    id                      BIGINT         NOT NULL COMMENT '主键，雪花ID',

    category_id             BIGINT         NOT NULL COMMENT '资产分类ID（末级分类）',

    depreciation_method     VARCHAR(30)    NOT NULL COMMENT '折旧方法：STRAIGHT_LINE等',
    useful_life_months      INT            NOT NULL COMMENT '预计使用年限，单位月',
    residual_rate           DECIMAL(8,4)   NOT NULL DEFAULT 0 COMMENT '预计净残值率，百分数形式，如5%保存为5.0000',
    annual_depreciation_rate DECIMAL(12,8) NULL COMMENT '年折旧率，小数形式，0.095=9.5%；=(1-净残值率)/最低折旧年限',

    depreciation_start_rule VARCHAR(30)    NOT NULL DEFAULT 'NEXT_MONTH' COMMENT '折旧起算规则：NEXT_MONTH/CURRENT_MONTH/MANUAL',

    enabled                 TINYINT        NOT NULL DEFAULT 1 COMMENT '是否启用默认折旧参数：1是，0否',

    remark                  VARCHAR(500)   NULL COMMENT '备注',

    create_by               VARCHAR(64)    NULL COMMENT '创建人',
    create_time             DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    update_by               VARCHAR(64)    NULL COMMENT '更新人',
    update_time             DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP
                                           ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (id),

    UNIQUE KEY uk_asset_category_depreciation (category_id),
    KEY idx_asset_category_depreciation_method (depreciation_method)

) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci
  COMMENT = '固定资产分类默认折旧规则';

-- ---------------------------------------------------------------------
-- 3. 资产主档补充分类关联与折旧起算字段
--    注意：asset_info.asset_category 是「资产大类」（EQUIPMENT/COMPUTER/...，
--    用于决定扩展表），与本次的资产分类字典不是同一概念，切勿混用。
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS bory_add_column_if_absent;
DELIMITER $$
CREATE PROCEDURE bory_add_column_if_absent(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS(SELECT 1
                  FROM information_schema.COLUMNS
                  WHERE TABLE_SCHEMA = DATABASE()
                    AND TABLE_NAME = p_table
                    AND COLUMN_NAME = p_column) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL bory_add_column_if_absent('asset_info', 'category_id',
    'BIGINT NULL COMMENT ''资产分类ID（末级）'' AFTER asset_category');
CALL bory_add_column_if_absent('asset_info', 'category_code',
    'VARCHAR(50) NULL COMMENT ''建档时分类编码快照'' AFTER category_id');
CALL bory_add_column_if_absent('asset_info', 'category_name',
    'VARCHAR(100) NULL COMMENT ''建档时分类名称快照'' AFTER category_code');
CALL bory_add_column_if_absent('asset_info', 'depreciation_start_rule',
    'VARCHAR(30) NULL COMMENT ''实际折旧起算规则'' AFTER depreciation_method');
CALL bory_add_column_if_absent('asset_info', 'depreciation_start_date',
    'DATE NULL COMMENT ''实际折旧开始日期'' AFTER depreciation_start_rule');

DROP PROCEDURE IF EXISTS bory_add_index_if_absent;
DELIMITER $$
CREATE PROCEDURE bory_add_index_if_absent(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns VARCHAR(255)
)
BEGIN
    IF NOT EXISTS(SELECT 1
                  FROM information_schema.STATISTICS
                  WHERE TABLE_SCHEMA = DATABASE()
                    AND TABLE_NAME = p_table
                    AND INDEX_NAME = p_index) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD INDEX `', p_index, '` (', p_columns, ')');
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL bory_add_index_if_absent('asset_info', 'idx_asset_info_category', 'category_id');

DROP PROCEDURE IF EXISTS bory_add_index_if_absent;
DROP PROCEDURE IF EXISTS bory_add_column_if_absent;
