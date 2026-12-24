package com.bory.mes.production.service;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderStateLog;
import com.bory.mes.production.mapper.ProductionOrderStateLogMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 生产工单状态日志写入器
 * <p>
 * 只追加不修改，与工单状态流转同事务：主流程回滚则日志一起回滚，
 * 保证「有日志必有过变更」。幂等键默认留空（状态机本身已保证同一跳只发生一次），
 * 由外部重放场景显式传入时才落到唯一键 uk_mosl_order_key 上做并发兜底。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Component
public class ProductionOrderStateLogWriter
{
    /** 事件编码 */
    public static final String EVENT_RELEASE = "RELEASE";

    public static final String EVENT_PICK = "PICK";

    public static final String EVENT_REPORT = "REPORT";

    public static final String EVENT_COMPLETE = "COMPLETE";

    public static final String EVENT_VOID = "VOID";

    /** 暂停（Q096：在途工单 → PAUSED，原因落 ext_payload） */
    public static final String EVENT_PAUSE = "PAUSE";

    /** 恢复（Q096：PAUSED → 按实况推导的在途状态） */
    public static final String EVENT_RESUME = "RESUME";

    /** 关闭（Q096：→ CLOSED，原因落 ext_payload） */
    public static final String EVENT_CLOSE = "CLOSE";

    public static final String EVENT_MRP_PUSH_CREATE = "MRP_PUSH_CREATE";

    public static final String EVENT_MRP_RECALC = "MRP_RECALC_TRIGGER";

    @Autowired
    private ProductionOrderStateLogMapper stateLogMapper;

    /**
     * 写一条状态流转日志（幂等键留空）。
     */
    public void write(ProductionOrder order, String eventCode, String fromMoStatus, String toMoStatus,
            String fromKitStatus, String toKitStatus, String operator)
    {
        write(order, eventCode, fromMoStatus, toMoStatus, fromKitStatus, toKitStatus, null, null, null, operator);
    }

    /**
     * 写一条状态流转日志。
     *
     * @param recalcTriggered 是否触发了联动重算（1 是，0 否）
     * @param mrpBatchNo      关联的 MRP 批次号，可空
     * @param extPayload      扩展上下文（JSON 字符串），可空
     * @param idempotencyKey  幂等键，可空；非空时受 uk_mosl_order_key 约束
     */
    public void write(ProductionOrder order, String eventCode, String fromMoStatus, String toMoStatus,
            String fromKitStatus, String toKitStatus, Integer recalcTriggered, String mrpBatchNo,
            String extPayload, String operator)
    {
        if (order == null || order.getId() == null)
        {
            return;
        }
        ProductionOrderStateLog log = new ProductionOrderStateLog();
        log.setId(IdWorker.getId());
        log.setOrderId(order.getId());
        log.setOrderNo(order.getMoNo());
        log.setEventCode(eventCode);
        log.setFromMoStatus(fromMoStatus);
        log.setToMoStatus(toMoStatus);
        log.setFromKitStatus(fromKitStatus);
        log.setToKitStatus(toKitStatus);
        log.setMrpRecalcTriggered(recalcTriggered == null ? 0 : recalcTriggered);
        log.setMrpBatchNo(mrpBatchNo);
        log.setExtPayload(extPayload);
        log.setOperator(StringUtils.hasText(operator) ? operator : "system");
        log.setOperateTime(LocalDateTime.now());
        stateLogMapper.insert(log);
    }
}
