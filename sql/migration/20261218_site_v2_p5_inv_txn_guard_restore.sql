-- =============================================================================
-- 20261218_site_v2_p5_inv_txn_guard_restore.sql
--
-- 工单   : BORY-12-0138 / 8.2-E-01 / 8.4-03 存量悬空库存余额清理（P5）
-- 执行库 : aerps（本地开发/审计镜像库，容器 mysql）
-- 账号   : root@localhost（CREATE TRIGGER 指定非当前用户 definer 需 SUPER/SET_USER_ID）
-- 依赖   : 在 20261218_site_v2_p5_orphan_inv_cleanup.sql 执行完毕后运行
-- 动作   : 原样恢复 inv_transaction 的两条不可变守卫（definer root@localhost）
-- 回滚   : 执行 20261218_site_v2_p5_inv_txn_guard_disable.sql（守卫移除，数据不回退）
-- =============================================================================
SET SESSION sql_mode = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION';
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;

DROP TRIGGER IF EXISTS trg_inv_tx_prevent_update;
CREATE DEFINER = `root`@`localhost` TRIGGER trg_inv_tx_prevent_update
BEFORE UPDATE ON inv_transaction FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'inv_transaction is immutable and cannot be updated';

DROP TRIGGER IF EXISTS trg_inv_tx_prevent_delete;
CREATE DEFINER = `root`@`localhost` TRIGGER trg_inv_tx_prevent_delete
BEFORE DELETE ON inv_transaction FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'inv_transaction is immutable and cannot be deleted';

-- 校验：两条守卫在位且 definer 指向真实存在账号
SELECT trigger_name, definer, event_manipulation, action_timing
FROM information_schema.triggers
WHERE trigger_schema = 'aerps' AND event_object_table = 'inv_transaction'
ORDER BY event_manipulation;
