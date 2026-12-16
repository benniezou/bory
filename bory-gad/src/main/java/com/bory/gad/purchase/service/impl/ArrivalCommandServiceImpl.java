package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.domain.Arrival;
import com.bory.gad.purchase.domain.ArrivalItem;
import com.bory.gad.purchase.dto.ArrivalItemInput;
import com.bory.gad.purchase.dto.ArrivalUpsertRequest;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import com.bory.gad.purchase.service.ArrivalCommandService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 到货登记写侧编排（GAD-02.1.6 §4/§5）。
 *
 * <p>到货是「实到事实」的登记，不做库存动作、不改请购进度；请购侧的已验收/已入库量由
 * 验收与入库切片回写，本切片只负责到货明细与其快照。
 * 单号由统一编码引擎发号（GAD_ARRIVAL → GAD-RC-XXXXXX），不接受前端传值。
 */
@Service
public class ArrivalCommandServiceImpl implements ArrivalCommandService {

    private static final String BIZ = ArrivalTxService.BIZ;

    private static final String LABEL = "到货登记";

    private static final int MAX_LINES = 200;

    private final ArrivalMapper arrivalMapper;

    private final ArrivalTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public ArrivalCommandServiceImpl(ArrivalMapper arrivalMapper, ArrivalTxService txService,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver,
                                     BusinessNumberGenerator numberGenerator) {
        this.arrivalMapper = arrivalMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    @Override
    public String create(ArrivalUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint("CREATE", companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return ValueFormats.id(replayed);
        }
        Arrival arrival = new Arrival();
        arrival.setCompanyId(companyId);
        anchorFromExecution(arrival, request, companyId);
        applyHeader(arrival, request, operator);
        arrival.setArrivalNo(nextArrivalNo());
        List<ArrivalItem> items = buildItems(arrival, request.getItems(), companyId);
        arrival.setArrivedQtyTotal(total(items));
        try {
            return ValueFormats.id(txService.create(arrival, items, operator, key, fingerprint));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("到货单号并发冲突，请刷新后重试");
        }
    }

    @Override
    public void update(ArrivalUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Arrival current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!Arrival.STATUS_REGISTERED.equals(current.getStatus())) {
            throw new ServiceException("仅已登记且未进入验收的到货单可修改，当前状态：" + current.getStatus());
        }
        if (arrivalMapper.countActiveReceipts(companyId, current.getId()) > 0) {
            throw new ServiceException("该到货登记已被验收单引用，不允许修改明细，请新建到货登记");
        }
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Arrival patch = new Arrival();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        if (request.getExecutionId() != null && !request.getExecutionId().equals(current.getExecutionId())) {
            anchorFromExecution(patch, request, companyId);
        } else {
            patch.setTaskId(current.getTaskId());
            patch.setExecutionId(current.getExecutionId());
            patch.setRequestId(current.getRequestId());
            patch.setSupplierId(current.getSupplierId());
            patch.setSupplierNameSnapshot(current.getSupplierNameSnapshot());
        }
        applyHeader(patch, request, operator);
        patch.setArrivalNo(current.getArrivalNo());
        patch.setStatus(current.getStatus());
        List<ArrivalItem> items = buildItems(patch, request.getItems(), companyId);
        patch.setArrivedQtyTotal(total(items));
        txService.update(patch, items, current.getStatus(), operator, key, fingerprint,
                ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
    }

    @Override
    public void cancel(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Arrival current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!current.getVersionNo().equals(version)) {
            throw new ServiceException("到货登记已被他人更新，请刷新后重试");
        }
        if (!Arrival.STATUS_REGISTERED.equals(current.getStatus())) {
            throw new ServiceException("仅已登记状态可作废；已进入验收的到货单请通过验收驳回处理");
        }
        if (arrivalMapper.countActiveReceipts(companyId, id) > 0) {
            throw new ServiceException("存在未作废的验收单，不能作废到货登记");
        }
        String text = ValueFormats.requireText(reason, "作废原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.cancel(current, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------------ 装配

    /** 到货必须挂在已确认的采购执行单上，任务/请购/供应商由服务端反查（不接受前端传值）。 */
    private void anchorFromExecution(Arrival arrival, ArrivalUpsertRequest request, Long companyId) {
        Long executionId = ValueFormats.requireId(request.getExecutionId(), "采购执行单");
        Map<String, Object> anchor = arrivalMapper.selectExecutionAnchor(companyId, executionId);
        if (anchor == null) {
            throw new ServiceException("采购执行单不存在或无权访问");
        }
        if (!"CONFIRMED".equals(str(anchor.get("executionStatus")))) {
            throw new ServiceException("仅已确认的采购执行单可登记到货，当前状态："
                    + str(anchor.get("executionStatus")));
        }
        Long taskId = asLong(anchor.get("taskId"));
        Long requestId = asLong(anchor.get("requestId"));
        if (request.getTaskId() != null && !request.getTaskId().equals(taskId)) {
            throw new ServiceException("采购任务与执行单不匹配");
        }
        if (taskId == null || requestId == null) {
            throw new ServiceException("执行单缺少关联的采购任务或请购单，无法登记到货");
        }
        if (arrivalMapper.countRequest(companyId, requestId) <= 0) {
            throw new ServiceException("关联请购单不存在或无权访问");
        }
        arrival.setTaskId(taskId);
        arrival.setExecutionId(executionId);
        arrival.setRequestId(requestId);
        arrival.setSupplierId(asLong(anchor.get("supplierId")));
        arrival.setSupplierNameSnapshot(str(anchor.get("supplierNameSnapshot")));
    }

    private void applyHeader(Arrival arrival, ArrivalUpsertRequest request, OperatorContext operator) {
        arrival.setArrivalDate(ArrivalTxService.orNow(request.getArrivalDate(), "到货时间"));
        arrival.setReceiverId(operator.getOperatorId());
        arrival.setReceiverDeptId(request.getReceiverDeptId());
        arrival.setDeliveryLocationId(request.getDeliveryLocationId());
        arrival.setDeliveryAddressSnapshot(ValueFormats.trimToNull(request.getDeliveryAddressSnapshot(), 500, "收货地址"));
        arrival.setAttachmentRefs(normalizeAttachmentRefs(request.getAttachmentRefs()));
        arrival.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
    }

    /** 明细装配：快照字段全部由服务端按请购明细/执行明细回填，并做行间去重校验。 */
    private List<ArrivalItem> buildItems(Arrival arrival, List<ArrivalItemInput> inputs, Long companyId) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请至少录入一条到货明细");
        }
        if (inputs.size() > MAX_LINES) {
            throw new ServiceException("到货明细最多 " + MAX_LINES + " 行");
        }
        List<ArrivalItem> items = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int lineNo = 1;
        for (ArrivalItemInput input : inputs) {
            final int row = lineNo++;
            Long requestLineId = ValueFormats.requireId(input.getRequestLineId(), "请购明细");
            Long itemId = ValueFormats.requireId(input.getItemId(), "行政物品");
            BigDecimal qty = ValueFormats.requirePositive(input.getArrivedQty(), "到货数量");
            if (qty.scale() > 6) {
                throw new ServiceException("到货数量小数位不能超过 6 位");
            }
            Map<String, Object> line = arrivalMapper.selectRequestLineAnchor(companyId, requestLineId);
            if (line == null) {
                throw new ServiceException("第 " + row + " 行请购明细不存在或无权访问");
            }
            if (!itemId.equals(asLong(line.get("itemId")))) {
                throw new ServiceException("第 " + row + " 行物品与请购明细不一致");
            }
            if (line.get("requestId") != null && arrival.getRequestId() != null
                    && !arrival.getRequestId().equals(asLong(line.get("requestId")))) {
                throw new ServiceException("第 " + row + " 行请购明细不属于本到货单的请购单");
            }
            Long executionItemId = input.getExecutionItemId();
            if (executionItemId != null) {
                Map<String, Object> executionLine = arrivalMapper.selectExecutionItemAnchor(companyId, executionItemId);
                if (executionLine == null) {
                    throw new ServiceException("第 " + row + " 行采购执行明细不存在或无权访问");
                }
                if (arrival.getExecutionId() != null
                        && !arrival.getExecutionId().equals(asLong(executionLine.get("executionId")))) {
                    throw new ServiceException("第 " + row + " 行执行明细不属于本到货单的执行单");
                }
            }
            String lotNo = lotNo(input.getLotNo());
            if (!seen.add(requestLineId + "|" + lotNo)) {
                throw new ServiceException("第 " + row + " 行与前面明细重复（同请购明细同批次请合并数量）");
            }
            ArrivalItem item = new ArrivalItem();
            item.setArrivalLineNo(row);
            item.setExecutionItemId(executionItemId);
            item.setRequestLineId(requestLineId);
            item.setItemId(itemId);
            item.setItemCodeSnapshot(requireSnapshot(line.get("itemCodeSnapshot"), "物品编码", row));
            item.setItemNameSnapshot(requireSnapshot(line.get("itemNameSnapshot"), "物品名称", row));
            item.setUnitCode(requireSnapshot(line.get("unitCode"), "计量单位", row));
            item.setArrivedQty(qty);
            item.setLotNo(lotNo);
            items.add(item);
        }
        return items;
    }

    private static BigDecimal total(List<ArrivalItem> items) {
        BigDecimal sum = BigDecimal.ZERO;
        for (ArrivalItem item : items) {
            sum = sum.add(item.getArrivedQty());
        }
        return sum;
    }

    /** 编码引擎发号；唯一索引 uk_gad_arrival_no 兜底并发。 */
    private String nextArrivalNo() {
        return numberGenerator.next(BIZ, null);
    }

    private static String normalizeAttachmentRefs(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String text = raw.trim();
        if (text.length() > 2000) {
            throw new ServiceException("附件引用过长，最多 2000 字符");
        }
        if (!text.startsWith("[") && !text.startsWith("{")) {
            throw new ServiceException("附件引用需为 JSON 数组或对象");
        }
        return text;
    }

    private Arrival require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或到货登记ID");
        }
        Arrival arrival = txService.selectInCompany(companyId, id);
        if (arrival == null) {
            throw new ServiceException("到货登记不存在或无权访问");
        }
        return arrival;
    }

    private String fingerprint(String action, Long companyId, Long id, ArrivalUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getVersion()), str(request.getExecutionId()), str(request.getTaskId()),
                request.getArrivalDate() == null ? "" : request.getArrivalDate()));
        if (request.getItems() != null) {
            for (ArrivalItemInput input : request.getItems()) {
                parts.add(Arrays.asList(str(input.getRequestLineId()), str(input.getItemId()),
                        input.getArrivedQty() == null ? "" : input.getArrivedQty().toPlainString(),
                        input.getLotNo() == null ? "" : input.getLotNo().trim()).toString());
            }
        }
        return RequestFingerprint.of(parts);
    }

    private static String requireSnapshot(Object value, String label, int row) {
        String text = value == null ? null : String.valueOf(value).trim();
        if (text == null || text.isEmpty()) {
            throw new ServiceException("第 " + row + " 行" + label + "快照缺失，无法登记到货");
        }
        return text;
    }

    private static String lotNo(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "";
        }
        String text = value.trim();
        if (text.length() > 100) {
            throw new ServiceException("批次号超长，最多 100 字符");
        }
        return text;
    }

    private static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : Long.valueOf(text);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }
}
