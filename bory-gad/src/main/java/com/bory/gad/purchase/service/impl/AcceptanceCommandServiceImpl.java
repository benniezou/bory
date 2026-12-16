package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.domain.Acceptance;
import com.bory.gad.purchase.domain.AcceptanceLine;
import com.bory.gad.purchase.domain.Arrival;
import com.bory.gad.purchase.dto.AcceptanceLineInput;
import com.bory.gad.purchase.dto.AcceptanceUpsertRequest;
import com.bory.gad.purchase.mapper.AcceptanceLineMapper;
import com.bory.gad.purchase.mapper.AcceptanceMapper;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import com.bory.gad.purchase.service.AcceptanceCommandService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 验收写侧编排（GAD-02.1.6 §6，矩阵 02.5.3.2.4）。
 *
 * <p>本类只做「取值 + 校验 + 装配」，所有落库与留痕在 {@link AcceptanceTxService} 同事务完成。
 *
 * <p>三条硬口径：
 * <ol>
 *   <li>到货与验收是两条独立事实链，验收单只能由到货登记派生（明细必须挂 arrival_item）；</li>
 *   <li>{@code 实收 = 合格 + 不合格} 服务端强校验，不等即拒绝；超收量记 {@code excess_qty}
 *       且不回写已采购/已验收链；不合格量 {@code return_type = ACCEPTANCE_RETURN}，
 *       与领用退库的 {@code STOCK_RETURN} 严格区分（后者不属本切片，直接拒绝）；</li>
 *   <li>复核通过前不存在任何库存事实，入库侧再以状态谓词二次校验（02.5.3.2.5 C-218）。</li>
 * </ol>
 */
@Service
public class AcceptanceCommandServiceImpl implements AcceptanceCommandService {

    private static final String BIZ = AcceptanceTxService.BIZ;

    private static final String LABEL = "验收单";

    private static final int MAX_LINES = 200;

    private static final Set<String> DISPOSITIONS = new HashSet<>(Arrays.asList(
            AcceptanceLine.DISPOSITION_WAREHOUSE, AcceptanceLine.DISPOSITION_DIRECT));

    private final AcceptanceMapper acceptanceMapper;

    private final AcceptanceLineMapper acceptanceLineMapper;

    private final ArrivalMapper arrivalMapper;

    private final AcceptanceTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public AcceptanceCommandServiceImpl(AcceptanceMapper acceptanceMapper,
                                        AcceptanceLineMapper acceptanceLineMapper,
                                        ArrivalMapper arrivalMapper, AcceptanceTxService txService,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.acceptanceMapper = acceptanceMapper;
        this.acceptanceLineMapper = acceptanceLineMapper;
        this.arrivalMapper = arrivalMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public String create(AcceptanceUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Arrival arrival = requireArrival(companyId, request.getArrivalId());
        if (!Arrival.STATUS_REGISTERED.equals(arrival.getStatus())
                && !Arrival.STATUS_PARTIAL_ACCEPTED.equals(arrival.getStatus())) {
            throw new ServiceException("该到货登记当前状态不允许验收：" + arrival.getStatus());
        }
        String fingerprint = fingerprint("CREATE", companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return ValueFormats.id(replayed);
        }
        Acceptance acceptance = new Acceptance();
        acceptance.setCompanyId(companyId);
        acceptance.setSourceType(Acceptance.SOURCE_PURCHASE);
        acceptance.setArrivalId(arrival.getId());
        acceptance.setTaskId(arrival.getTaskId());
        acceptance.setExecutionId(arrival.getExecutionId());
        acceptance.setRequestId(arrival.getRequestId());
        acceptance.setSupplierId(arrival.getSupplierId());
        acceptance.setReceiptType(receiptType(request.getReceiptType()));
        applyHeader(acceptance, request, arrival, operator);
        List<AcceptanceLine> lines = buildLines(acceptance, arrival, request.getLines(), companyId);
        applyTotals(acceptance, lines);
        acceptance.setReceiptNo(nextReceiptNo(companyId, arrival.getArrivalNo(), arrival.getId()));
        try {
            return ValueFormats.id(txService.create(acceptance, lines, operator, key, fingerprint));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("验收单号并发冲突，请刷新后重试");
        }
    }

    @Override
    public void update(AcceptanceUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Acceptance current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!Acceptance.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿验收单可修改，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Arrival arrival = requireArrival(companyId, current.getArrivalId());
        Acceptance patch = new Acceptance();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setReceiptNo(current.getReceiptNo());
        patch.setArrivalId(current.getArrivalId());
        patch.setTaskId(current.getTaskId());
        patch.setRequestId(current.getRequestId());
        patch.setExecutionId(current.getExecutionId());
        patch.setSupplierId(current.getSupplierId());
        patch.setSourceType(current.getSourceType());
        patch.setReceiverId(current.getReceiverId());
        patch.setReceiverDeptId(request.getReceiverDeptId());
        patch.setReceiptDate(ArrivalTxService.orNow(request.getReceiptDate(), "验收日期"));
        patch.setReceiptType(receiptType(request.getReceiptType()));
        patch.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
        List<AcceptanceLine> lines = buildLines(patch, arrival, request.getLines(), companyId);
        applyTotals(patch, lines);
        txService.update(patch, lines, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Acceptance current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!Acceptance.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿验收单可提交复核，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUBMIT", str(companyId), str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<AcceptanceLine> lines = txService.linesOf(id);
        if (lines.isEmpty()) {
            throw new ServiceException("验收明细为空，不能提交复核");
        }
        assertQtyEquation(id, lines);
        txService.submit(current, operator.getOperatorId(), operator, key, fingerprint);
    }

    @Override
    public void approve(Long companyId, Long id, Integer version, String comment, String reviewResult,
                        String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Acceptance current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!Acceptance.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅待复核验收单可通过，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "复核通过");
        List<AcceptanceLine> lines = txService.linesOf(id);
        if (lines.isEmpty()) {
            throw new ServiceException("验收明细缺失，无法复核");
        }
        assertQtyEquation(id, lines);
        BigDecimal total = sum(lines, AcceptanceLine::getReceivedQty);
        BigDecimal accepted = sum(lines, AcceptanceLine::getQualifiedQty);
        BigDecimal rejected = sum(lines, AcceptanceLine::getUnqualifiedQty);
        String conclusion = conclude(reviewResult, accepted, rejected);
        String opinion = ValueFormats.requireText(comment, "验收意见", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "APPROVE", str(companyId), str(id),
                str(version), conclusion, opinion));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.approve(current, lines, conclusion, opinion, total, accepted, rejected,
                operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Acceptance current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!Acceptance.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅待复核验收单可驳回，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "驳回");
        String text = ValueFormats.requireText(reason, "驳回原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.reject(current, txService.linesOf(id), text, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Acceptance current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!Acceptance.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("已提交的验收单不允许作废，请通过复核给出结论");
        }
        String text = ValueFormats.requireText(reason, "作废原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.cancel(current, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------------ 装配与校验

    private void applyHeader(Acceptance acceptance, AcceptanceUpsertRequest request, Arrival arrival,
                             OperatorContext operator) {
        acceptance.setReceiptDate(ArrivalTxService.orNow(request.getReceiptDate(), "验收日期"));
        acceptance.setReceiverId(operator.getOperatorId());
        acceptance.setReceiverDeptId(request.getReceiverDeptId() != null
                ? request.getReceiverDeptId() : arrival.getReceiverDeptId());
        acceptance.setReceiptType(receiptType(request.getReceiptType()));
        acceptance.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
        // 采购来源验收一律需非本人复核：库里 need_review 是复核人约束的开关，缺 1 会绕过自审禁止
        acceptance.setNeedReview("1");
    }

    /** 单头量能只由明细汇总（前端传值不参与）。 */
    private void applyTotals(Acceptance acceptance, List<AcceptanceLine> lines) {
        acceptance.setTotalQty(sum(lines, AcceptanceLine::getReceivedQty));
        acceptance.setAcceptedQty(sum(lines, AcceptanceLine::getQualifiedQty));
        acceptance.setRejectedQty(sum(lines, AcceptanceLine::getUnqualifiedQty));
    }

    private List<AcceptanceLine> buildLines(Acceptance acceptance, Arrival arrival,
                                            List<AcceptanceLineInput> inputs, Long companyId) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请至少录入一条验收明细");
        }
        if (inputs.size() > MAX_LINES) {
            throw new ServiceException("验收明细最多 " + MAX_LINES + " 行");
        }
        List<AcceptanceLine> lines = new ArrayList<>();
        Set<Long> usedArrivalItems = new HashSet<>();
        int lineNo = 1;
        for (AcceptanceLineInput input : inputs) {
            final int row = lineNo++;
            Long arrivalItemId = ValueFormats.requireId(input.getArrivalItemId(), "到货明细");
            if (!usedArrivalItems.add(arrivalItemId)) {
                throw new ServiceException("第 " + row + " 行重复引用同一条到货明细");
            }
            Map<String, Object> anchor = acceptanceLineMapper.selectArrivalItemAnchor(companyId, arrivalItemId);
            if (anchor == null) {
                throw new ServiceException("第 " + row + " 行到货明细不存在或无权访问");
            }
            if (!Objects.equals(arrival.getId(), asLong(anchor.get("arrivalId")))) {
                throw new ServiceException("第 " + row + " 行到货明细不属于来源到货登记");
            }
            BigDecimal received = ValueFormats.requirePositive(input.getReceivedQty(), "第 " + row + " 行实收数量");
            BigDecimal qualified = ValueFormats.requireNotNegative(input.getQualifiedQty(), "合格数量");
            BigDecimal unqualified = ValueFormats.requireNotNegative(input.getUnqualifiedQty(), "不合格数量");
            // 规则 2：actual = qualified + unqualified，不等直接拒绝（02.5.3.2.4 ACC-E03）
            if (qualified.add(unqualified).compareTo(received) != 0) {
                throw new ServiceException("第 " + row + " 行实收数量必须等于合格数量加不合格数量");
            }
            BigDecimal remaining = nvl(asDecimal(anchor.get("arrivedQty")))
                    .subtract(nvl(asDecimal(anchor.get("acceptedQty"))))
                    .subtract(nvl(asDecimal(anchor.get("unacceptedQty"))));
            if (received.compareTo(remaining) > 0) {
                throw new ServiceException("第 " + row + " 行实收数量超过到货未验数量 " + remaining.toPlainString());
            }
            AcceptanceLine line = new AcceptanceLine();
            line.setLineNo(row);
            line.setArrivalItemId(arrivalItemId);
            line.setRequestLineId(asLong(anchor.get("requestLineId")));
            line.setExecutionItemId(asLong(anchor.get("executionItemId")));
            line.setTaskId(arrival.getTaskId());
            line.setItemId(ValueFormats.requireId(asLong(anchor.get("itemId")), "行政物品"));
            line.setItemCodeSnapshot(String.valueOf(anchor.get("itemCodeSnapshot")));
            line.setItemNameSnapshot(String.valueOf(anchor.get("itemNameSnapshot")));
            line.setUnitCode(String.valueOf(anchor.get("unitCode")));
            line.setLotNo(lotNo(input.getLotNo(), String.valueOf(anchor.get("lotNo"))));
            line.setReceivedQty(received);
            line.setQualifiedQty(qualified);
            line.setUnqualifiedQty(unqualified);
            line.setAcceptedQty(qualified);
            line.setRejectedQty(unqualified);
            line.setExcessQty(excessQty(companyId, line.getRequestLineId(), received));
            line.setReturnType(unqualified.signum() > 0
                    ? AcceptanceLine.RETURN_ACCEPTANCE : AcceptanceLine.RETURN_NONE);
            line.setLineStatus(AcceptanceLine.LINE_PENDING);
            line.setInventoryQty(BigDecimal.ZERO);
            String disposition = disposition(input.getDisposition());
            line.setDisposition(disposition);
            line.setDirectDeliveryQty(AcceptanceLine.DISPOSITION_DIRECT.equals(disposition)
                    ? received : BigDecimal.ZERO);
            line.setTargetLocationId(arrival.getDeliveryLocationId());
            BigDecimal price = input.getUnitPrice() == null ? null
                    : ValueFormats.requireNotNegative(input.getUnitPrice(), "验收单价");
            line.setUnitPrice(price);
            line.setAmount(price == null ? null
                    : price.multiply(received).setScale(6, RoundingMode.HALF_UP));
            line.setQualityResult(qualityResult(input.getQualityResult(), qualified, unqualified));
            line.setRemark(ValueFormats.trimToNull(input.getRemark(), 500, "明细备注"));
            lines.add(line);
        }
        return lines;
    }

    /**
     * 超收量：相对请购明细「订购量 − 已验收量」的超出部分，仅登记不计入已采购链
     * （02.1.6 §11.3 A2）。请购明细无订购量时按 0 处理。
     */
    private BigDecimal excessQty(Long companyId, Long requestLineId, BigDecimal received) {
        if (requestLineId == null) {
            return BigDecimal.ZERO;
        }
        Map<String, Object> line = arrivalMapper.selectRequestLineAnchor(companyId, requestLineId);
        if (line == null || line.get("orderedQty") == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal ordered = nvl(asDecimal(line.get("orderedQty")));
        BigDecimal already = nvl(asDecimal(line.get("lineReceivedQty")));
        return received.subtract(ordered.subtract(already)).max(BigDecimal.ZERO);
    }

    /** 明细落库后必须自洽：库里出现不等（异常写入）时禁止任何推进动作。 */
    private void assertQtyEquation(Long receiptId, List<AcceptanceLine> lines) {
        if (acceptanceLineMapper.countBrokenQtyEquation(receiptId) > 0) {
            throw new ServiceException("验收明细数量不满足「实收 = 合格 + 不合格」，请联系管理员核查");
        }
        for (AcceptanceLine line : lines) {
            if (nvl(line.getReceivedQty()).compareTo(nvl(line.getQualifiedQty()).add(nvl(line.getUnqualifiedQty()))) != 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行实收数量不等于合格加不合格数量");
            }
        }
    }

    /** 自审禁止：复核人不得是建单人、验收人或提交人（need_review=1 的库表口径）。 */
    private void assertNotSelfReview(Acceptance current, OperatorContext operator, String action) {
        Long me = operator.getOperatorId();
        if (Objects.equals(current.getCreatedBy(), me) || Objects.equals(current.getInspectorId(), me)
                || Objects.equals(current.getSubmittedBy(), me)) {
            throw new ServiceException("不能由验收人本人" + action + "，请交由其他复核人处理");
        }
    }

    private static String conclude(String requested, BigDecimal accepted, BigDecimal rejected) {
        String derived;
        if (accepted.signum() <= 0) {
            derived = Acceptance.REVIEW_REJECTED;
        } else if (rejected.signum() > 0) {
            derived = Acceptance.REVIEW_PARTIAL;
        } else {
            derived = Acceptance.REVIEW_ACCEPTED;
        }
        if (Acceptance.REVIEW_REJECTED.equals(derived)) {
            throw new ServiceException("全部不合格请改用驳回动作，不通过验收复核");
        }
        String text = requested == null ? null : requested.trim().toUpperCase();
        if (text == null || text.isEmpty()) {
            return derived;
        }
        if (!derived.equals(text)) {
            throw new ServiceException("验收结论与明细数量不一致，应为 " + derived);
        }
        return text;
    }

    /** 验收单号派生：本批未播种验收发号规则，按「到货单号-V序号」顺延，唯一索引兜底并发。 */
    private String nextReceiptNo(Long companyId, String arrivalNo, Long arrivalId) {
        long seq = acceptanceMapper.countByArrival(companyId, arrivalId) + 1L;
        for (int attempt = 0; attempt < 8; attempt++, seq++) {
            String candidate = arrivalNo + "-V" + seq;
            if (acceptanceMapper.countByReceiptNo(companyId, candidate) == 0) {
                return candidate;
            }
        }
        throw new ServiceException("验收单号派生失败，请刷新后重试");
    }

    private Arrival requireArrival(Long companyId, Long arrivalId) {
        Long id = ValueFormats.requireId(arrivalId, "来源到货登记");
        Arrival arrival = arrivalMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers
                .<Arrival>lambdaQuery()
                .eq(Arrival::getId, id)
                .eq(Arrival::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (arrival == null) {
            throw new ServiceException("来源到货登记不存在或无权访问");
        }
        return arrival;
    }

    private Acceptance require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或验收单ID");
        }
        Acceptance acceptance = txService.selectInCompany(companyId, id);
        if (acceptance == null) {
            throw new ServiceException("验收单不存在或无权访问");
        }
        return acceptance;
    }

    private static void assertVersion(Acceptance current, Integer version) {
        if (current.getVersionNo() == null || !current.getVersionNo().equals(version)) {
            throw new ServiceException("验收单已被他人更新，请刷新后重试");
        }
    }

    private String fingerprint(String action, Long companyId, Long id, AcceptanceUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getVersion()), str(request.getArrivalId()),
                request.getReceiptDate() == null ? "" : request.getReceiptDate(),
                request.getReceiptType() == null ? "" : request.getReceiptType()));
        if (request.getLines() != null) {
            for (AcceptanceLineInput input : request.getLines()) {
                parts.add(Arrays.asList(str(input.getArrivalItemId()), plain(input.getReceivedQty()),
                        plain(input.getQualifiedQty()), plain(input.getUnqualifiedQty()),
                        input.getLotNo() == null ? "" : input.getLotNo().trim()).toString());
            }
        }
        return RequestFingerprint.of(parts);
    }

    private static BigDecimal sum(List<AcceptanceLine> lines,
                                  java.util.function.Function<AcceptanceLine, BigDecimal> getter) {
        BigDecimal total = BigDecimal.ZERO;
        for (AcceptanceLine line : lines) {
            total = total.add(nvl(getter.apply(line)));
        }
        return total;
    }

    private static String receiptType(String value) {
        String text = value == null || value.trim().isEmpty() ? Acceptance.TYPE_WAREHOUSE : value.trim().toUpperCase();
        if (!Acceptance.TYPE_WAREHOUSE.equals(text) && !Acceptance.TYPE_DIRECT.equals(text)
                && !Acceptance.TYPE_MIXED.equals(text)) {
            throw new ServiceException("验收类型仅支持 WAREHOUSE/DIRECT_DELIVERY/MIXED");
        }
        return text;
    }

    private static String disposition(String value) {
        String text = value == null || value.trim().isEmpty()
                ? AcceptanceLine.DISPOSITION_WAREHOUSE : value.trim().toUpperCase();
        if (!DISPOSITIONS.contains(text)) {
            throw new ServiceException("处置方式仅支持 WAREHOUSE/DIRECT_DELIVERY；"
                    + "不合格量由系统标记 ACCEPTANCE_RETURN，退库业务请走退库单");
        }
        return text;
    }

    private static String qualityResult(String value, BigDecimal qualified, BigDecimal unqualified) {
        String text = value == null ? null : value.trim().toUpperCase();
        if (text != null && !text.isEmpty()) {
            if (!"QUALIFIED".equals(text) && !"UNQUALIFIED".equals(text) && !"WAIVED".equals(text)) {
                throw new ServiceException("质量结论仅支持 QUALIFIED/UNQUALIFIED/WAIVED");
            }
            return text;
        }
        // 部分合格以「存在合格量」为准判定，不合格部分由 unqualified_qty / return_type 表达
        return qualified.signum() > 0 ? "QUALIFIED" : "UNQUALIFIED";
    }

    private static String lotNo(String input, String fallback) {
        String text = input == null || input.trim().isEmpty() ? fallback : input.trim();
        if (text == null || "null".equals(text) || text.trim().isEmpty()) {
            return "";
        }
        String normalized = text.trim();
        if (normalized.length() > 100) {
            throw new ServiceException("批次号超长，最多 100 字符");
        }
        return normalized;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal asDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        return new BigDecimal(String.valueOf(value).trim());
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

    private static String plain(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
