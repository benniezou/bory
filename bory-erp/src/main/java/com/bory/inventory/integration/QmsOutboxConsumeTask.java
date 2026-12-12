package com.bory.inventory.integration;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.QmsOutboxEvent;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.domain.dto.QcTransitionLine;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.QmsOutboxMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * QMS 质量冻结发件箱消费者（ERP 库存侧）
 * <p>
 * 把 QUALITY_HOLD / QUALITY_RELEASE 事件转换为余额状态搬运：HOLD 从 AVAILABLE
 * （或 IQC_PENDING）转入 HOLD，RELEASE 从 HOLD 转回 AVAILABLE（应用前须通过
 * “已冻结量”校验，见 assertReleaseWithinHeldQty）；过账幂等键复用
 * QC_INSP 机制，消费状态回写 qm_integration_outbox。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class QmsOutboxConsumeTask
{
    private static final Logger log = LoggerFactory.getLogger(QmsOutboxConsumeTask.class);

    private static final String EVENT_HOLD = "QUALITY_HOLD";

    private static final String EVENT_RELEASE = "QUALITY_RELEASE";

    private static final String STATUS_AVAILABLE = "AVAILABLE";

    private static final String STATUS_IQC_PENDING = "IQC_PENDING";

    private static final String STATUS_HOLD = "HOLD";

    private static final String SYNC_OPERATOR = "QMS_SYNC";

    /** 单次消费上限 */
    private static final int BATCH_SIZE = 20;

    /** 失败后重试上限 */
    private static final int MAX_RETRY = 5;

    /** PROCESSING 超过该时长视为消费中断，可回收重试 */
    private static final long STALE_MINUTES = 5;

    /** 失败重试间隔 */
    private static final long RETRY_DELAY_MINUTES = 5;

    @Autowired
    private QmsOutboxMapper outboxMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private IInventoryPostingService postingService;

    @Scheduled(fixedDelayString = "${qms.outbox.sync-delay-ms:60000}",
            initialDelayString = "${qms.outbox.sync-initial-delay-ms:60000}")
    public void consume()
    {
        Date staleBefore = minutesAgo(STALE_MINUTES);
        List<QmsOutboxEvent> events = outboxMapper.selectConsumable(MAX_RETRY, staleBefore, BATCH_SIZE);
        for (QmsOutboxEvent event : events)
        {
            if (outboxMapper.claim(event.getId(), staleBefore) == 0)
            {
                continue;
            }
            try
            {
                sync(event);
                outboxMapper.markSuccess(event.getId());
            }
            catch (Exception e)
            {
                log.warn("QMS 库存联动失败：outbox={} type={} error={}",
                        event.getId(), event.getEventType(), e.getMessage());
                outboxMapper.markFailed(event.getId(),
                        StringUtils.substring(String.valueOf(e.getMessage()), 0, 2000),
                        new Date(System.currentTimeMillis() + RETRY_DELAY_MINUTES * 60_000L));
            }
        }
    }

    private void sync(QmsOutboxEvent event)
    {
        JSONObject payload = JSONObject.parseObject(event.getPayloadJson());
        if (payload == null)
        {
            throw new ServiceException("质量冻结事件内容为空");
        }
        Long holdId = longValue(payload.getString("holdId"));
        String holdNo = payload.getString("holdNo");
        Long materialId = longValue(payload.getString("materialId"));
        String batchNo = payload.getString("batchNo");
        Long warehouseId = longValue(payload.getString("warehouseId"));
        Long locationId = longValue(payload.getString("locationId"));
        BigDecimal qty = decimalValue(payload.getString("qty"));
        if (holdId == null || !StringUtils.hasText(holdNo))
        {
            throw new ServiceException("质量冻结事件缺少冻结单标识");
        }
        if (materialId == null)
        {
            throw new ServiceException("质量冻结事件缺少物料ID");
        }
        if (qty.signum() <= 0)
        {
            return;
        }
        if (outboxMapper.countAppliedTransition(holdId, holdNo, String.valueOf(event.getId())) > 0)
        {
            return;
        }

        boolean hold = EVENT_HOLD.equals(event.getEventType());
        List<InventoryBalance> candidates;
        String fromStatus;
        String releaseStatus = STATUS_AVAILABLE;
        BigDecimal total;
        if (hold)
        {
            candidates = listCandidates(materialId, batchNo, warehouseId, locationId, STATUS_AVAILABLE);
            total = sumOnHand(candidates);
            fromStatus = STATUS_AVAILABLE;
            if (total.compareTo(qty) < 0)
            {
                List<InventoryBalance> pending = listCandidates(materialId, batchNo, warehouseId,
                        locationId, STATUS_IQC_PENDING);
                BigDecimal pendingTotal = sumOnHand(pending);
                if (pendingTotal.compareTo(qty) >= 0)
                {
                    candidates = pending;
                    total = pendingTotal;
                    fromStatus = STATUS_IQC_PENDING;
                }
                else
                {
                    throw new ServiceException("冻结失败：物料[" + materialId + "]批次[" + text(batchNo)
                            + "]可冻结库存不足，需 " + qty.toPlainString() + "，可用 "
                            + total.toPlainString() + "、待检 " + pendingTotal.toPlainString());
                }
            }
        }
        else
        {
            assertReleaseWithinHeldQty(holdId, holdNo, qty);
            candidates = listCandidates(materialId, batchNo, warehouseId, locationId, STATUS_HOLD);
            if (candidates.isEmpty())
            {
                // 冻结动作未落到库存（如事件早于入库），释放时无库存可搬，直接完成
                return;
            }
            total = sumOnHand(candidates);
            fromStatus = STATUS_HOLD;
            // 按冻结时的源状态原路放回：IQC_PENDING 冻结释放后仍是待检，不能变成可用
            String sourceStatus = outboxMapper.selectHoldSourceStatus(holdId);
            if (STATUS_IQC_PENDING.equals(sourceStatus))
            {
                releaseStatus = STATUS_IQC_PENDING;
            }
        }

        QcTransitionCommand command = new QcTransitionCommand();
        command.setInspId(holdId);
        command.setInspNo(holdNo);
        command.setEventKey(String.valueOf(event.getId()));
        command.setOperator(SYNC_OPERATOR);
        BigDecimal remaining = hold ? qty : qty.min(total);
        int lineNo = 0;
        for (InventoryBalance balance : candidates)
        {
            if (remaining.signum() <= 0)
            {
                break;
            }
            BigDecimal onHand = balance.getOnHandQty() == null ? BigDecimal.ZERO : balance.getOnHandQty();
            BigDecimal alloc = onHand.min(remaining);
            if (alloc.signum() <= 0)
            {
                continue;
            }
            QcTransitionLine line = new QcTransitionLine();
            line.setLineNo(++lineNo);
            line.setSourceBalanceId(balance.getId());
            line.setFromStatus(fromStatus);
            line.setToStatus(hold ? STATUS_HOLD : releaseStatus);
            line.setQty(alloc);
            line.setRemark("质量冻结事件同步：" + event.getEventKey());
            command.getLines().add(line);
            remaining = remaining.subtract(alloc);
        }
        if (command.getLines().isEmpty())
        {
            return;
        }
        postingService.postQcStatusTransition(command);
    }

    /**
     * 释放前校验已冻结量：只允许释放同冻结单成功 HOLD 累计冻结、且尚未成功释放的数量，
     * 防止 RELEASE 作用于未成功冻结（如 HOLD 库存不足 FAILED）或已超额释放的冻结单。
     */
    private void assertReleaseWithinHeldQty(Long holdId, String holdNo, BigDecimal releaseQty)
    {
        BigDecimal heldQty = BigDecimal.ZERO;
        BigDecimal releasedQty = BigDecimal.ZERO;
        boolean hasHeldEvent = false;
        for (QmsOutboxEvent applied : outboxMapper.selectSuccessByHoldId(holdId))
        {
            if (EVENT_HOLD.equals(applied.getEventType()))
            {
                hasHeldEvent = true;
                heldQty = heldQty.add(appliedEventQty(applied));
            }
            else if (EVENT_RELEASE.equals(applied.getEventType()))
            {
                releasedQty = releasedQty.add(appliedEventQty(applied));
            }
        }
        if (!hasHeldEvent)
        {
            throw new ServiceException("冻结单无成功冻结记录，不允许释放：冻结单号[" + holdNo + "]");
        }
        BigDecimal releasable = heldQty.subtract(releasedQty);
        if (releaseQty.compareTo(releasable) > 0)
        {
            throw new ServiceException("释放数量超已冻结量：冻结单号[" + holdNo + "]已冻结 "
                    + heldQty.toPlainString() + "，已释放 " + releasedQty.toPlainString()
                    + "，本次释放 " + releaseQty.toPlainString());
        }
    }

    /**
     * 已消费事件的数量：与 sync 相同口径取 payload.qty；缺失或无法解析按 0 计入——
     * 此类事件消费时未搬运库存，跳过计数只会收紧、不会放宽释放守卫。
     */
    private BigDecimal appliedEventQty(QmsOutboxEvent applied)
    {
        try
        {
            JSONObject appliedPayload = JSONObject.parseObject(applied.getPayloadJson());
            return appliedPayload == null ? BigDecimal.ZERO : decimalValue(appliedPayload.getString("qty"));
        }
        catch (RuntimeException e)
        {
            log.warn("QMS 已消费事件数量解析失败，按 0 计入：outbox={} error={}", applied.getId(), e.getMessage());
            return BigDecimal.ZERO;
        }
    }

    private List<InventoryBalance> listCandidates(Long materialId, String batchNo, Long warehouseId,
            Long locationId, String stockStatus)
    {
        return balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getMaterialId, materialId)
                .eq(InventoryBalance::getStockStatus, stockStatus)
                .gt(InventoryBalance::getOnHandQty, BigDecimal.ZERO)
                .eq(warehouseId != null, InventoryBalance::getWarehouseSiteId, warehouseId)
                .eq(locationId != null, InventoryBalance::getLocationSiteId, locationId)
                .eq(StringUtils.hasText(batchNo), InventoryBalance::getLotNo, batchNo)
                .orderByAsc(InventoryBalance::getGmtCreate)
                .orderByAsc(InventoryBalance::getId));
    }

    private BigDecimal sumOnHand(List<InventoryBalance> balances)
    {
        BigDecimal total = BigDecimal.ZERO;
        for (InventoryBalance balance : balances)
        {
            if (balance.getOnHandQty() != null)
            {
                total = total.add(balance.getOnHandQty());
            }
        }
        return total;
    }

    private Long longValue(String value)
    {
        return StringUtils.hasText(value) ? Long.valueOf(value) : null;
    }

    private BigDecimal decimalValue(String value)
    {
        return StringUtils.hasText(value) ? new BigDecimal(value) : BigDecimal.ZERO;
    }

    private String text(String value)
    {
        return StringUtils.hasText(value) ? value : "-";
    }

    private Date minutesAgo(long minutes)
    {
        return new Date(System.currentTimeMillis() - minutes * 60_000L);
    }
}
