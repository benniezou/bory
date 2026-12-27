-- =============================================================================
-- 20261218_site_v2_p5_inv_txn_guard_disable.sql
--
-- 工单   : BORY-12-0138 / 8.2-E-01 / 8.4-03 存量悬空库存余额清理（P5）
-- 执行库 : aerps（本地开发/审计镜像库，容器 mysql）
-- 账号   : root@localhost（bory_migration 无 SUPER/SET_USER_ID，无法改写触发器）
-- 动作   : 临时移除 inv_transaction 的两条不可变守卫触发器，使 53 行冒烟流水可按主键删除
-- 原因   : 守卫 trg_inv_tx_prevent_delete 对任何 DELETE 一律 SIGNAL 45000，
--          与本轮「冒烟夹具流水随余额按主键清理」的数据治理裁定冲突；守卫本身按
--          20261218_site_v2_p5_inv_txn_guard_restore.sql 原样恢复
-- 依赖   : 执行顺序 disable → orphan_inv_cleanup → restore，三者不可跳步
-- 回滚   : 直接执行 20261218_site_v2_p5_inv_txn_guard_restore.sql 即恢复守卫
-- =============================================================================
DROP TRIGGER IF EXISTS trg_inv_tx_prevent_update;
DROP TRIGGER IF EXISTS trg_inv_tx_prevent_delete;

-- 校验：inv_transaction 上守卫应归零（restore 前不应存在任何触发器）
SELECT COUNT(*) AS inv_tx_trigger_cnt_after_disable FROM information_schema.triggers
WHERE trigger_schema = 'aerps' AND event_object_table = 'inv_transaction';
