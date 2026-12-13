-- =============================================================================
-- 20261213_q135_inv_txn_guard_restore.sql
--
-- 工单   : Q135 / BORY-12-0115（aerps 第九阶段 e2e 冒烟残留清理）的收尾 DDL
-- 执行库 : aerps（容器 mysql）
-- 账号   : root@localhost（CREATE TRIGGER 指定非当前用户 definer 需 SUPER/SET_USER_ID）
-- 依赖   : 在 20261213_q135_smoke_data_cleanup.sql 执行完毕后运行
-- 动作   : 原样恢复 inv_transaction 的两条不可变守卫，并修正一处库内缺陷：
--          原 DEFINER=`root`@`%` 在 mysql.user 中不存在（仅有 root@localhost），
--          导致守卫实际抛 ERROR 1449「definer does not exist」而非设计意图的
--          SQLSTATE 45000 文案；操作者看到的错误与被保护的语义不符。
--          触发体（SIGNAL 文案）、sql_mode、字符集与 collation 保持 2026-11-30 原值不变。
-- 回滚   : 执行 20261213_q135_inv_txn_guard_disable.sql（守卫移除，数据不回退）
-- 顺带登记 : site_change_log / customer_change_log 四条守卫触发器仍是 root@% 的失效 definer，
--            且全仓无对应 sql/migration 来源，本轮不改，见 claims/2026-12-13-round24.md §残留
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

-- 校验：两条守卫在位且 definer 已指向真实存在的账号
SELECT trigger_name, definer, event_manipulation, action_timing
FROM information_schema.triggers
WHERE trigger_schema = 'aerps' AND event_object_table = 'inv_transaction'
ORDER BY event_manipulation;

-- 校验：库内仍存在失效 definer 守卫的表（本轮范围外，登记备查）
SELECT trigger_name, event_object_table, definer
FROM information_schema.triggers
WHERE trigger_schema = 'aerps' AND definer = 'root@%'
ORDER BY event_object_table, trigger_name;
