-- ============================================================================
-- 20261224_qms_outbox_dead_status.sql
-- N-182：QMS 集成发件箱（qm_integration_outbox）引入「重试耗尽」终态 DEAD
--   背景：消费侧上限一直存在（OutboxMapper.selectConsumable 的 retry_count < maxRetry），
--         但耗尽的行仍停在 FAILED，只是被过滤器隐藏，与「还能重试」的 FAILED 无法区分。
--   前置：后端已上含 markFailed CASE 判定的版本；代码先上、本脚本后跑互不阻塞
--         （新代码写 DEAD 不依赖注释变更，本脚本只补语义与存量对账）。
--   内容：① publish_status 列注释补 DEAD；② 存量 retry_count 已达上限却仍为 FAILED 的行回填 DEAD。
--   口径：5 = bory-erp OutboxConsumeTask.MAX_RETRY，改上限必须同时改本脚本回填条件。
--   幂等：MODIFY 同值重复执行无差异；回填带 publish_status='FAILED' 谓词，二次执行 0 行变更。
--   回滚：UPDATE qm_integration_outbox SET publish_status='FAILED' WHERE publish_status='DEAD';
--         列注释回滚为 '状态：PENDING/PROCESSING/SUCCESS/FAILED'。
--   注意：不改列类型与长度（varchar(20) 容纳 'DEAD'），只改注释 + 数据取值；
--         查询走既有 idx_qm_outbox_dispatch(publish_status,next_retry_at,created_at)。
-- ============================================================================
SET NAMES utf8mb4;

ALTER TABLE `qm_integration_outbox`
MODIFY COLUMN `publish_status` varchar(20) NOT NULL DEFAULT 'PENDING'
COMMENT '状态：PENDING/PROCESSING/SUCCESS/FAILED/DEAD（重试耗尽，需人工处置）';

UPDATE `qm_integration_outbox`
SET `publish_status` = 'DEAD', `next_retry_at` = NULL
WHERE `publish_status` = 'FAILED'
  AND `retry_count` >= 5;

-- 自校验（只读）：failed_over_cap 必须为 0，dead 为回填后总量
-- SELECT CONCAT('pending=', SUM(publish_status='PENDING'),
--               ' processing=', SUM(publish_status='PROCESSING'),
--               ' success=', SUM(publish_status='SUCCESS'),
--               ' failed=', SUM(publish_status='FAILED'),
--               ' dead=', SUM(publish_status='DEAD'),
--               ' failed_over_cap=', SUM(publish_status='FAILED' AND retry_count>=5)) AS outbox_state
-- FROM qm_integration_outbox;
