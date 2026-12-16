package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.StockReversal;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.dto.StockReversalQuery;
import com.bory.gad.purchase.dto.StockReversalUpsertRequest;
import com.bory.gad.purchase.mapper.StockReversalMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import com.bory.gad.purchase.service.StockReversalService;
import com.bory.gad.purchase.vo.StockReversalVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 库存业务冲销编排（GAD-02.2.7）。
 *
 * <p>状态机：DRAFT → SUBMITTED → APPROVED/REJECTED → POSTED；过账人不得是申请人或审核人；
 * 全额冲销调拨/报废流水后，将原业务单据标记为 REVERSED。
 */
@Service
public class StockReversalServiceImpl implements StockReversalService {

    private static final String BIZ = StockReversalTxService.BIZ;

    private static final List<String> BLOCKING_STATUSES = Arrays.asList(
            StockReversal.STATUS_SUBMITTED, StockReversal.STATUS_APPROVED, StockReversal.STATUS_POSTED);

    private final StockReversalMapper reversalMapper;

    private final StockTransactionMapper transactionMapper;

    private final StockReversalTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockReversalServiceImpl(StockReversalMapper reversalMapper, StockTransactionMapper transactionMapper,
                                    StockReversalTxService txService, IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver,
                                    BusinessNumberGenerator numberGenerator) {
        this.reversalMapper = reversalMapper;
        this.transactionMapper = transactionMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockReversalVO> page(StockReversalQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockReversal> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockReversal>lambdaQuery()
                .eq(StockReversal::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockReversal::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getOriginalType()), StockReversal::getOriginalType, trim(query.getOriginalType()))
                .orderByDesc(StockReversal::getCreatedAt)
                .orderByDesc(StockReversal::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockReversal::getReversalNo, kw)
                    .or().like(StockReversal::getReversalReason, kw));
        }
        IPage<StockReversal> source = reversalMapper.selectPage(page, wrapper);
        Page<StockReversalVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(reversal -> toVO(reversal, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockReversalVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockReversal reversal = require(company, id);
        return toVO(reversal, OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockReversal reversal = require(company, id);
        return actionsOf(reversal, OperatorContext.current());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(StockReversalUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getOriginalTransactionId() == null) {
            throw new ServiceException("缺少原库存流水ID");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CREATE", str(companyId),
                str(request.getOriginalTransactionId()),
                request.getReversalQty() == null ? "" : request.getReversalQty().toPlainString(),
                trim(request.getReversalReason())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        StockTransaction original = transactionMapper.selectOne(Wrappers.<StockTransaction>lambdaQuery()
                .eq(StockTransaction::getId, request.getOriginalTransactionId())
                .eq(StockTransaction::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (original == null) {
            throw new ServiceException("原库存流水不存在或无权访问");
        }
        BigDecimal originalQty = original.getQuantity() == null ? BigDecimal.ZERO : original.getQuantity();
        if (originalQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("原库存流水数量无效，不能冲销");
        }
        BigDecimal qty = request.getReversalQty() == null ? originalQty : request.getReversalQty();
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("冲销数量必须大于 0");
        }
        if (qty.compareTo(originalQty) > 0) {
            throw new ServiceException("冲销数量不能超过原流水数量 " + originalQty.toPlainString());
        }
        Long active = reversalMapper.selectCount(Wrappers.<StockReversal>lambdaQuery()
                .eq(StockReversal::getCompanyId, companyId)
                .eq(StockReversal::getOriginalTransactionId, original.getId())
                .in(StockReversal::getStatus, BLOCKING_STATUSES));
        if (active != null && active > 0) {
            throw new ServiceException("该流水已存在处理中或已过账的冲销单");
        }
        String reason = requireText(request.getReversalReason(), "冲销原因", 500);
        StockReversal reversal = new StockReversal();
        reversal.setCompanyId(companyId);
        reversal.setReversalNo(numberGenerator.next(StockReversalTxService.NUMBER_BIZ, null));
        reversal.setOriginalType(original.getBusinessType());
        reversal.setOriginalBusinessId(original.getBusinessId());
        reversal.setOriginalLineId(original.getBusinessLineId());
        reversal.setOriginalTransactionId(original.getId());
        reversal.setReversalReason(reason);
        reversal.setReversalType(qty.compareTo(originalQty) == 0 ? StockReversal.TYPE_FULL : StockReversal.TYPE_PARTIAL);
        reversal.setReversalQty(qty);
        reversal.setStatus(StockReversal.STATUS_DRAFT);
        reversal.setApplicantId(operator.getOperatorId());
        return String.valueOf(txService.create(reversal, operator, key, fingerprint));
    }

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReversal current = require(companyId, id);
        if (!StockReversal.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿冲销单可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUBMIT", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockReversal patch = new StockReversal();
        patch.setStatus(StockReversal.STATUS_SUBMITTED);
        patch.setReversalNo(current.getReversalNo());
        txService.transition(companyId, id, StockReversal.STATUS_DRAFT, patch, SupplyActions.SUBMIT,
                null, null, null, current.getReversalNo(), operator, key, fingerprint);
    }

    @Override
    public void approve(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReversal current = require(companyId, id);
        if (!StockReversal.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的冲销单可审批，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("不能由申请人本人审批，请交由他人处理");
        }
        String text = trimToNull(comment, 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "APPROVE", str(companyId), str(id),
                trim(requestText(comment))));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockReversal patch = new StockReversal();
        patch.setStatus(StockReversal.STATUS_APPROVED);
        patch.setReversalNo(current.getReversalNo());
        patch.setReviewResult(StockReversal.REVIEW_APPROVED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockReversal.STATUS_SUBMITTED, patch, SupplyActions.CONFIRM,
                current.getReviewResult(), StockReversal.REVIEW_APPROVED, text,
                current.getReversalNo(), operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReversal current = require(companyId, id);
        if (!StockReversal.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的冲销单可驳回，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("不能由申请人本人驳回，请交由他人处理");
        }
        String text = requireText(reason, "驳回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockReversal patch = new StockReversal();
        patch.setStatus(StockReversal.STATUS_REJECTED);
        patch.setReversalNo(current.getReversalNo());
        patch.setReviewResult(StockReversal.REVIEW_REJECTED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockReversal.STATUS_SUBMITTED, patch, SupplyActions.REJECT,
                current.getReviewResult(), StockReversal.REVIEW_REJECTED, text,
                current.getReversalNo(), operator, key, fingerprint);
    }

    /** 过账：过账人不得是申请人或审核人。 */
    @Override
    public void post(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReversal current = require(companyId, id);
        if (!StockReversal.STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审批通过的冲销单可过账，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getApplicantId(), operator.getOperatorId())
                || Objects.equals(current.getReviewerId(), operator.getOperatorId())) {
            throw new ServiceException("过账人不能是申请人或审核人本人，请由其他人员执行");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "POST", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.post(companyId, current, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReversal current = require(companyId, id);
        String status = current.getStatus();
        boolean cancellable = StockReversal.STATUS_DRAFT.equals(status) || StockReversal.STATUS_SUBMITTED.equals(status)
                || StockReversal.STATUS_REJECTED.equals(status) || StockReversal.STATUS_APPROVED.equals(status);
        if (!cancellable) {
            throw new ServiceException("已过账或已取消的冲销单不能取消，当前状态：" + status);
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockReversal patch = new StockReversal();
        patch.setStatus(StockReversal.STATUS_CANCELLED);
        patch.setReversalNo(current.getReversalNo());
        txService.transition(companyId, id, status, patch, SupplyActions.CANCEL,
                null, null, text, current.getReversalNo(), operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private List<String> actionsOf(StockReversal reversal, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        Long op = operator.getOperatorId();
        boolean self = Objects.equals(reversal.getApplicantId(), op);
        String status = reversal.getStatus();
        if (StockReversal.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.SUBMIT, SupplyActions.CANCEL));
        } else if (StockReversal.STATUS_SUBMITTED.equals(status)) {
            if (!self) {
                actions.addAll(Arrays.asList(SupplyActions.CONFIRM, SupplyActions.REJECT));
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockReversal.STATUS_APPROVED.equals(status)) {
            if (!self && !Objects.equals(reversal.getReviewerId(), op)) {
                actions.add(SupplyActions.POST);
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockReversal.STATUS_REJECTED.equals(status)) {
            actions.add(SupplyActions.CANCEL);
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockReversalVO toVO(StockReversal reversal, OperatorContext operator) {
        StockReversalVO vo = new StockReversalVO();
        vo.setId(String.valueOf(reversal.getId()));
        vo.setCompanyId(String.valueOf(reversal.getCompanyId()));
        vo.setReversalNo(reversal.getReversalNo());
        vo.setOriginalType(reversal.getOriginalType());
        vo.setOriginalBusinessId(id(reversal.getOriginalBusinessId()));
        vo.setOriginalLineId(id(reversal.getOriginalLineId()));
        vo.setOriginalTransactionId(id(reversal.getOriginalTransactionId()));
        vo.setReversalReason(reversal.getReversalReason());
        vo.setReversalType(reversal.getReversalType());
        vo.setReversalQty(decimal(reversal.getReversalQty()));
        vo.setStatus(reversal.getStatus());
        vo.setApplicantId(id(reversal.getApplicantId()));
        vo.setReviewerId(id(reversal.getReviewerId()));
        vo.setReviewedAt(dateTime(reversal.getReviewedAt()));
        vo.setReviewResult(reversal.getReviewResult());
        vo.setPostedAt(dateTime(reversal.getPostedAt()));
        vo.setReversalTransactionId(id(reversal.getReversalTransactionId()));
        vo.setCreatedAt(dateTime(reversal.getCreatedAt()));
        vo.setAvailableActions(actionsOf(reversal, operator));
        return vo;
    }

    private StockReversal require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少冲销单ID");
        }
        StockReversal current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("冲销单不存在或无权访问");
        }
        return current;
    }

    private static String requestText(String value) {
        return value == null ? "" : value.trim();
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String id(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String dateTime(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength);
    }
}
