-- 20261212_historical_balance_cost_remediation.sql
-- SM-5.10-003：历史库存余额零成本整改（候选成本回填 + 残余清单）。
-- 背景：克隆库 840/1,419 个有量余额 unit_cost=0，且无期初成本导入/估值重算记录。
-- 口径（需财务评审确认）：
--   1) 优先取该物料最近一张有效采购收货行的不含税单价（purchase_receipt_item.price）；
--   2) 无收货价的取最近生效标准成本（material_cost.cost_type='1'）；
--   3) 两者都没有的余额不自动回填，输出残余清单，由财务逐项估值。
-- 注意：历史 CNERP 收货行的 price 可能含税、币种/汇率可能未快照，本脚本按不含税 CNY 处理；
--       执行前必须由财务确认口径，并在隔离实例演练。
-- 执行前必须：1) 财务口径评审；2) 隔离实例演练；3) 经审批后执行；4) register-migration.sh 登记账本。
-- 可重复执行：备份表已存在的余额不会被覆盖，已回填的余额不再命中 unit_cost=0。
-- 回滚：
--   UPDATE inv_balance b JOIN inv_balance_cost_backup_20261212 k ON k.balance_id = b.id
--      SET b.unit_cost = k.old_unit_cost, b.update_by = 'migration-rollback',
--          b.update_time = NOW(), b.version = b.version + 1
--    WHERE b.unit_cost = k.new_unit_cost;

-- 0) 执行前快照
SELECT COUNT(*) AS zero_cost_balances
  FROM inv_balance
 WHERE on_hand_qty > 0 AND unit_cost = 0;

-- 1) 备份表：记录旧值、新值与来源，支持回滚与审计
CREATE TABLE IF NOT EXISTS `inv_balance_cost_backup_20261212`
(
  `balance_id`    BIGINT         NOT NULL COMMENT '库存余额ID',
  `material_id`   BIGINT         NOT NULL COMMENT '物料ID',
  `old_unit_cost` DECIMAL(18, 6) NOT NULL COMMENT '回填前单位成本',
  `new_unit_cost` DECIMAL(18, 6) NOT NULL COMMENT '回填后单位成本',
  `source_type`   VARCHAR(32)    NOT NULL COMMENT 'LAST_RECEIPT_PRICE / STANDARD_COST',
  `backup_time`   DATETIME       NOT NULL COMMENT '备份时间',
  PRIMARY KEY (`balance_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'SM-5.10-003 零成本回填备份';

-- 2) 候选成本：最近收货价 > 最近生效标准成本
DROP TEMPORARY TABLE IF EXISTS `tmp_inv_cost_candidate`;
CREATE TEMPORARY TABLE `tmp_inv_cost_candidate`
(
  `balance_id`     BIGINT         NOT NULL,
  `material_id`    BIGINT         NOT NULL,
  `old_unit_cost`  DECIMAL(18, 6) NOT NULL,
  `candidate_cost` DECIMAL(18, 6) NULL,
  `source_type`    VARCHAR(32)    NULL,
  PRIMARY KEY (`balance_id`)
);

INSERT INTO `tmp_inv_cost_candidate` (`balance_id`, `material_id`, `old_unit_cost`, `candidate_cost`, `source_type`)
SELECT b.`id`,
       b.`material_id`,
       b.`unit_cost`,
       COALESCE(recent_price.`price`, standard_cost.`unit_cost`),
       CASE
         WHEN recent_price.`price` IS NOT NULL AND recent_price.`price` > 0 THEN 'LAST_RECEIPT_PRICE'
         WHEN standard_cost.`unit_cost` IS NOT NULL AND standard_cost.`unit_cost` > 0 THEN 'STANDARD_COST'
         ELSE NULL
       END
  FROM `inv_balance` b
  LEFT JOIN (SELECT pri.`material_id`,
                    pri.`price`,
                    ROW_NUMBER() OVER (PARTITION BY pri.`material_id`
                                       ORDER BY pr.`receipt_date` DESC, pr.`id` DESC, pri.`id` DESC) AS rn
               FROM `purchase_receipt_item` pri
               JOIN `purchase_receipt` pr ON pr.`id` = pri.`receipt_id`
              WHERE pri.`price` > 0
                AND pr.`del_flag` = '0') recent_price
         ON recent_price.`material_id` = b.`material_id` AND recent_price.rn = 1
  LEFT JOIN (SELECT mc.`material_id`,
                    mc.`unit_cost`,
                    ROW_NUMBER() OVER (PARTITION BY mc.`material_id`
                                       ORDER BY mc.`effective_date` DESC, mc.`id` DESC) AS rn
               FROM `material_cost` mc
              WHERE mc.`cost_type` = '1'
                AND mc.`effective_date` <= CURDATE()
                AND mc.`unit_cost` > 0) standard_cost
         ON standard_cost.`material_id` = b.`material_id` AND standard_cost.rn = 1
 WHERE b.`on_hand_qty` > 0
   AND b.`unit_cost` = 0;

-- 3) 记录本次可回填明细（重复执行不覆盖历史备份）
INSERT IGNORE INTO `inv_balance_cost_backup_20261212`
  (`balance_id`, `material_id`, `old_unit_cost`, `new_unit_cost`, `source_type`, `backup_time`)
SELECT c.`balance_id`, c.`material_id`, c.`old_unit_cost`, c.`candidate_cost`, c.`source_type`, NOW()
  FROM `tmp_inv_cost_candidate` c
 WHERE c.`candidate_cost` IS NOT NULL
   AND c.`candidate_cost` > 0;

-- 4) 回填（仅本次备份且仍为零成本的余额）
UPDATE `inv_balance` b
  JOIN `inv_balance_cost_backup_20261212` k ON k.`balance_id` = b.`id`
   SET b.`unit_cost` = k.`new_unit_cost`,
       b.`update_by` = 'migration',
       b.`update_time` = NOW(),
       b.`version` = b.`version` + 1
 WHERE b.`unit_cost` = 0
   AND b.`on_hand_qty` > 0;

-- 5) 验证：本次可回填数量与来源分布
SELECT k.`source_type`, COUNT(*) AS balances, SUM(b.`on_hand_qty`) AS qty
  FROM `inv_balance_cost_backup_20261212` k
  JOIN `inv_balance` b ON b.`id` = k.`balance_id`
 GROUP BY k.`source_type`;

-- 6) 残余清单：无可信候选成本，需财务逐项估值（不得留白关闭）
SELECT b.`material_id`, b.`material_code`, b.`material_name`,
       COUNT(*) AS balances, SUM(b.`on_hand_qty`) AS qty
  FROM `inv_balance` b
  LEFT JOIN `inv_balance_cost_backup_20261212` k ON k.`balance_id` = b.`id`
 WHERE b.`on_hand_qty` > 0
   AND b.`unit_cost` = 0
   AND k.`balance_id` IS NULL
 GROUP BY b.`material_id`, b.`material_code`, b.`material_name`
 ORDER BY qty DESC;
