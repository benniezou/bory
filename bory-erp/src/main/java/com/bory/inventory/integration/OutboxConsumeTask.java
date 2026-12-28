package com.bory.inventory.integration;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.bory.common.json.BoryJson;
import tools.jackson.databind.JsonNode;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.OutboxEvent;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.domain.dto.QcTransitionLine;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.OutboxMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * QMS 质量发件箱消费者（ERP 库存侧）
 * <p>
 * QUALITY_HOLD / QUALITY_RELEASE：HOLD 从 AVAILABLE（或 IQC_PENDING）转入 HOLD，
 * RELEASE 从 HOLD 转回 AVAILABLE（应用前须通过“已冻结量”校验，见
 * assertReleaseWithinHeldQty）。
 * INSPECTION_RESULT（BORY-12-0155）：仅消费 IQC 检验结果，PASS 按 passQty 把
 * IQC_PENDING 搬运到 AVAILABLE，FAIL 按 failQty 搬运到 REJECTED；特采（CONCESSION）
 * 与其余检验类型一律失败留痕，不自动搬库存。
 * NCR_CLOSED：仅当不合格单全部已完成处置均为 SCRAP 时按处置数量把 REJECTED 搬运到
 * SCRAP；退供/返工等需人工单据处理，一律失败留痕。
 * 新事件与 HOLD/RELEASE 的取数状态互斥（分别从 IQC_PENDING / HOLD / REJECTED 起搬），
 * 同一余额数量不会被两条链路重复移动；找不到来源即失败，不做猜测性搬运。
 * 过账幂等键复用 QC_INSP 机制（inspNo + outbox 事件 id + 行号 + 目标状态），
 * 消费状态回写 qm_integration_outbox。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class OutboxConsumeTask
{
    private static final Logger log = LoggerFactory.getLogger(OutboxConsumeTask.class);

    private static final String EVENT_HOLD = "QUALITY_HOLD";

    private static final String EVENT_RELEASE = "QUALITY_RELEASE";

    private static final String EVENT_INSPECTION_RESULT = "INSPECTION_RESULT";

    private static final String EVENT_NCR_CLOSED = "NCR_CLOSED";

    private static final String RESULT_PASS = "PASS";

    private static final String RESULT_FAIL = "FAIL";

    private static final String RESULT_CONCESSION = "CONCESSION";

    private static final String INSPECTION_TYPE_IQC = "IQC";

    private static final String DISPOSITION_SCRAP = "SCRAP";

    private static final String STATUS_AVAILABLE = "AVAILABLE";

    private static final String STATUS_IQC_PENDING = "IQC_PENDING";

    private static final String STATUS_HOLD = "HOLD";

    private static final String STATUS_REJECTED = "REJECTED";

    private static final String STATUS_SCRAP = "SCRAP";

    private static final String SYNC_OPERATOR = "QMS_SYNC";

    /** 单次消费上限 */
    private static final int BATCH_SIZE = 20;

    /** 失败后重试上限 */
    private static final int MAX_RETRY = 5;

    /** PROCESSING 超过该时长视为消费中断，可回收重试 */
    private static final long STALE_MINUTES = 5;

    /** 失败重试间隔 */
    private static final long RETRY_DELAY_MINUTES = 5;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    @Autowired
    private OutboxMapper outboxMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private IInventoryPostingService postingService;

    @Scheduled(fixedDelayString = "${qms.outbox.sync-delay-ms:60000}",
            initialDelayString = "${qms.outbox.sync-initial-delay-ms:60000}")
    public void consume()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        Date staleBefore = minutesAgo(STALE_MINUTES);
        List<OutboxEvent> events = outboxMapper.selectConsumable(MAX_RETRY, staleBefore, BATCH_SIZE);
        for (OutboxEvent event : events)
        {
            if (outboxMapper.claim(event.getId(), staleBefore, MAX_RETRY) == 0)
            {
                continue;
            }
            try
            {
                sync(event);
                if (outboxMapper.markSuccess(event.getId()) == 0)
                {
                    log.warn("QMS 事件已搬运但租约易手，成功状态未回写（由持有租约的实例收尾）：outbox={}, type={}",
                            event.getId(), event.getEventType());
                }
            }
            catch (Exception e)
            {
                log.warn("QMS 库存联动失败，已回写重试状态（触顶由 SQL 转 DEAD）：outbox={}, type={}",
                        event.getId(), event.getEventType(), e);
                if (outboxMapper.markFailed(event.getId(),
                        StringUtils.substring(String.valueOf(e.getMessage()), 0, 2000),
                        new Date(System.currentTimeMillis() + RETRY_DELAY_MINUTES * 60_000L), MAX_RETRY) == 0)
                {
                    log.warn("QMS 事件回写失败状态时租约已失，本次失败不计入重试：outbox={}, type={}",
                            event.getId(), event.getEventType());
                }
            }
        }
    }

    private void sync(OutboxEvent event)
    {
        String eventType = event.getEventType();
        if (EVENT_INSPECTION_RESULT.equals(eventType))
        {
            syncInspectionResult(event);
            return;
        }
        if (EVENT_NCR_CLOSED.equals(eventType))
        {
            syncNcrClosed(event);
            return;
        }
        if (!EVENT_HOLD.equals(eventType) && !EVENT_RELEASE.equals(eventType))
        {
            throw new ServiceException("未知质量事件类型，拒绝消费：" + text(eventType));
        }
        syncHoldOrRelease(event);
    }

    /**
     * 检验结果消费：PASS 把 passQty 从 IQC_PENDING 搬到 AVAILABLE，FAIL 把 failQty
     * 搬到 REJECTED。只认 IQC 类型；CONCESSION（特采）等未落地子项一律抛错走 markFailed，
     * 绝不猜测搬运。来源仅取 IQC_PENDING：与 HOLD（AVAILABLE/IQC_PENDING→HOLD）若争同一批
     * 待检量，则本事件失败留痕由人工判断，不会出现双链路重复搬运。
     */
    private void syncInspectionResult(OutboxEvent event)
    {
        JsonNode payload = parsePayload(event, "检验结果事件");
        String inspectionType = payloadText(payload, "inspectionType");
        if (!INSPECTION_TYPE_IQC.equals(inspectionType))
        {
            throw new ServiceException("检验类型[" + text(inspectionType)
                    + "]暂不支持自动库存联动（仅消费 IQC），请人工处理");
        }
        String overallResult = payloadText(payload, "overallResult");
        Long inspId = longValue(payloadText(payload, "orderId"));
        if (inspId == null)
        {
            inspId = event.getAggregateId();
        }
        String inspNo = payloadText(payload, "inspectionNo");
        Long materialId = longValue(payloadText(payload, "materialId"));
        String batchNo = payloadText(payload, "batchNo");
        if (inspId == null || !StringUtils.hasText(inspNo))
        {
            throw new ServiceException("检验结果事件缺少检验单标识");
        }
        if (materialId == null)
        {
            throw new ServiceException("检验结果事件缺少物料ID");
        }
        if (!StringUtils.hasText(batchNo))
        {
            throw new ServiceException("检验结果事件缺少批次号");
        }
        BigDecimal qty;
        String toStatus;
        if (RESULT_PASS.equals(overallResult))
        {
            qty = payloadQty(payloadText(payload, "passQty"), "合格数量");
            toStatus = STATUS_AVAILABLE;
        }
        else if (RESULT_FAIL.equals(overallResult))
        {
            qty = payloadQty(payloadText(payload, "failQty"), "不合格数量");
            toStatus = STATUS_REJECTED;
        }
        else if (RESULT_CONCESSION.equals(overallResult))
        {
            throw new ServiceException("检验结论为特采（CONCESSION），让步接收未在 ERP 落地，"
                    + "需人工处理：检验单[" + inspNo + "]");
        }
        else
        {
            throw new ServiceException("检验结论[" + text(overallResult) + "]非法或未完成判定，不自动搬运库存");
        }
        if (qty.signum() <= 0)
        {
            throw new ServiceException("检验结果事件数量非法：结论[" + text(overallResult)
                    + "]对应数量 " + qty.toPlainString() + "，检验单[" + inspNo + "]");
        }
        if (outboxMapper.countAppliedTransition(inspId, inspNo, String.valueOf(event.getId())) > 0)
        {
            return;
        }

        List<InventoryBalance> candidates = listCandidates(materialId, batchNo, null, null, STATUS_IQC_PENDING);
        BigDecimal total = sumOnHand(candidates);
        if (total.compareTo(qty) < 0)
        {
            BigDecimal already = sumOnHand(listCandidates(materialId, batchNo, null, null, toStatus));
            if (already.compareTo(qty) >= 0)
            {
                // 结果状态已满足（如入库直接落 AVAILABLE / 前次已搬运），无需重复搬运
                return;
            }
            throw new ServiceException("检验结果搬运失败：物料[" + materialId + "]批次[" + text(batchNo)
                    + "]待检库存不足，结论[" + overallResult + "]需 " + qty.toPlainString()
                    + "，IQC_PENDING 仅 " + total.toPlainString() + "，目标状态[" + toStatus + "]仅 "
                    + already.toPlainString() + "（可能已被质量冻结搬走，需人工核对）");
        }
        postStatusMove(event, inspId, inspNo, STATUS_IQC_PENDING, toStatus, qty, candidates);
    }

    /**
     * NCR 关闭消费：payload 不携带处置方式，直查 qm_nonconformance_disposition 已完成记录。
     * 仅全部完成处置均为 SCRAP 时把对应数量 REJECTED→SCRAP；含 RETURN（退供）/REWORK 等
     * 任何非报废方式一律抛错留痕，由人工按退供单等单据处理。
     */
    private void syncNcrClosed(OutboxEvent event)
    {
        JsonNode payload = parsePayload(event, "NCR 关闭事件");
        Long ncrId = longValue(payloadText(payload, "ncrId"));
        if (ncrId == null)
        {
            ncrId = event.getAggregateId();
        }
        String ncrNo = payloadText(payload, "ncrNo");
        Long materialId = longValue(payloadText(payload, "materialId"));
        String batchNo = payloadText(payload, "batchNo");
        BigDecimal defectQty = payloadQty(payloadText(payload, "defectQty"), "不合格数量");
        if (ncrId == null || !StringUtils.hasText(ncrNo))
        {
            throw new ServiceException("NCR 关闭事件缺少不合格单标识");
        }
        if (materialId == null)
        {
            throw new ServiceException("NCR 关闭事件缺少物料ID");
        }
        if (!StringUtils.hasText(batchNo))
        {
            throw new ServiceException("NCR 关闭事件缺少批次号");
        }
        if (defectQty.signum() <= 0)
        {
            throw new ServiceException("NCR 关闭事件不合格数量非法：" + defectQty.toPlainString());
        }
        if (outboxMapper.countAppliedTransition(ncrId, ncrNo, String.valueOf(event.getId())) > 0)
        {
            return;
        }

        List<String> dispositionTypes = outboxMapper.selectCompletedDispositionTypes(ncrId);
        if (dispositionTypes.isEmpty())
        {
            throw new ServiceException("不合格单[" + ncrNo + "]无已完成处置记录，不自动处置库存");
        }
        List<String> nonScrap = new ArrayList<>();
        for (String type : dispositionTypes)
        {
            if (!DISPOSITION_SCRAP.equals(type))
            {
                nonScrap.add(type);
            }
        }
        if (!nonScrap.isEmpty())
        {
            throw new ServiceException("不合格单[" + ncrNo + "]含非报废处置" + nonScrap
                    + "（退供/返工等需人工单据处理），不自动搬运库存");
        }
        BigDecimal scrapQty = outboxMapper.selectCompletedScrapQty(ncrId);
        if (scrapQty == null || scrapQty.signum() <= 0)
        {
            throw new ServiceException("不合格单[" + ncrNo + "]报废处置数量非法："
                    + (scrapQty == null ? "null" : scrapQty.toPlainString()));
        }
        if (scrapQty.compareTo(defectQty) != 0)
        {
            throw new ServiceException("不合格单[" + ncrNo + "]报废处置数量["
                    + scrapQty.toPlainString() + "]与不合格数量[" + defectQty.toPlainString()
                    + "]不一致，需人工核对");
        }

        List<InventoryBalance> candidates = listCandidates(materialId, batchNo, null, null, STATUS_REJECTED);
        BigDecimal total = sumOnHand(candidates);
        if (total.compareTo(scrapQty) < 0)
        {
            BigDecimal already = sumOnHand(listCandidates(materialId, batchNo, null, null, STATUS_SCRAP));
            if (already.compareTo(scrapQty) >= 0)
            {
                // 报废数量此前已落 SCRAP（如人工处置过），不重复搬运
                return;
            }
            throw new ServiceException("NCR 报废处置失败：物料[" + materialId + "]批次[" + text(batchNo)
                    + "]不合格库存不足，需 " + scrapQty.toPlainString() + "，REJECTED 仅 "
                    + total.toPlainString() + "（可能 INSPECTION_RESULT 尚未消费，待重试）");
        }
        postStatusMove(event, ncrId, ncrNo, STATUS_REJECTED, STATUS_SCRAP, scrapQty, candidates);
    }

    /**
     * 新事件专用搬运：按候选余额行拆分数量并整单过账；行数不足或拆不完一律抛错，
     * 不允许部分搬运后 markSuccess 吞事件。
     */
    private void postStatusMove(OutboxEvent event, Long inspId, String inspNo,
            String fromStatus, String toStatus, BigDecimal qty, List<InventoryBalance> candidates)
    {
        QcTransitionCommand command = new QcTransitionCommand();
        command.setInspId(inspId);
        command.setInspNo(inspNo);
        command.setEventKey(String.valueOf(event.getId()));
        command.setOperator(SYNC_OPERATOR);
        BigDecimal remaining = qty;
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
            line.setToStatus(toStatus);
            line.setQty(alloc);
            line.setRemark("QMS 事件同步：" + event.getEventKey());
            command.getLines().add(line);
            remaining = remaining.subtract(alloc);
        }
        if (command.getLines().isEmpty() || remaining.signum() > 0)
        {
            throw new ServiceException("QMS 事件库存搬运不完整：event=" + event.getEventKey()
                    + "，需 " + qty.toPlainString() + "，可搬 " + qty.subtract(remaining).toPlainString());
        }
        postingService.postQcStatusTransition(command);
    }

    private JsonNode parsePayload(OutboxEvent event, String label)
    {
        JsonNode payload;
        try
        {
            payload = BoryJson.wire().readTree(event.getPayloadJson());
        }
        catch (RuntimeException e)
        {
            throw new ServiceException(label + "内容不是合法 JSON：" + e.getMessage());
        }
        if (payload == null)
        {
            throw new ServiceException(label + "内容为空");
        }
        return payload;
    }

    // B5：JsonNode 取文本，语义对齐原 getString（缺键/null 返 null，数字转文本）
    private static String payloadText(JsonNode payload, String field)
    {
        return payload == null ? null : payload.path(field).asString(null);
    }

    /** payload 数量字段：缺失按 0，非法数字直接抛错（防吞事件、防猜数量） */
    private BigDecimal payloadQty(String value, String field)
    {
        if (!StringUtils.hasText(value))
        {
            return BigDecimal.ZERO;
        }
        try
        {
            return new BigDecimal(value.trim());
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException(field + "不是合法数量：" + value);
        }
    }

    private void syncHoldOrRelease(OutboxEvent event)
    {
        JsonNode payload = BoryJson.wire().readTree(event.getPayloadJson());
        if (payload == null)
        {
            throw new ServiceException("质量冻结事件内容为空");
        }
        Long holdId = longValue(payloadText(payload, "holdId"));
        String holdNo = payloadText(payload, "holdNo");
        Long materialId = longValue(payloadText(payload, "materialId"));
        String batchNo = payloadText(payload, "batchNo");
        Long warehouseId = longValue(payloadText(payload, "warehouseId"));
        Long locationId = longValue(payloadText(payload, "locationId"));
        BigDecimal qty = decimalValue(payloadText(payload, "qty"));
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
            line.setToStatus(hold ? STATUS_HOLD : STATUS_AVAILABLE);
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
        for (OutboxEvent applied : outboxMapper.selectSuccessByHoldId(holdId))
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
    private BigDecimal appliedEventQty(OutboxEvent applied)
    {
        try
        {
            JsonNode appliedPayload = BoryJson.wire().readTree(applied.getPayloadJson());
            return appliedPayload == null ? BigDecimal.ZERO : decimalValue(payloadText(appliedPayload, "qty"));
        }
        catch (RuntimeException e)
        {
            log.warn("QMS 已消费事件数量解析失败，按 0 计入：outbox={}", applied.getId(), e);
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
