package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealReversal;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalQuery;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealReversalMapper;
import com.bory.gad.canteen.meal.service.ICanteenMealReversalService;
import com.bory.gad.canteen.meal.vo.CanteenMealReversalVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 就餐消费冲销编排：编号由规则生成；仅 NORMAL 就餐记录可冲销；冲销金额 > 0 且不超过原记录原始金额；
 * 新建即确认（CONFIRMED），确认人不得为申请人本人或原就餐记录制单人。
 */
@Service
public class CanteenMealReversalServiceImpl implements ICanteenMealReversalService {

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_REVERSAL;

    private final CanteenMealReversalTxService txService;

    private final CanteenMealReversalMapper reversalMapper;

    private final CanteenMealRecordMapper recordMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMealReversalServiceImpl(CanteenMealReversalTxService txService,
                                          CanteenMealReversalMapper reversalMapper,
                                          CanteenMealRecordMapper recordMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.reversalMapper = reversalMapper;
        this.recordMapper = recordMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMealReversalVO> page(CanteenMealReversalQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenMealSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenMealSupport.pageNum(query.getPageNum());
        long pageSize = CanteenMealSupport.pageSize(query.getPageSize());
        String reversalStatus = CanteenMealSupport.normalizeOptionalOrNull(query.getReversalStatus(),
                CanteenMealConstants.REVERSAL_STATUSES, "冲销状态");
        var wrapper = Wrappers.<CanteenMealReversal>lambdaQuery()
                .eq(CanteenMealReversal::getCompanyId, companyId)
                .eq(query.getMealRecordId() != null, CanteenMealReversal::getMealRecordId,
                        query.getMealRecordId())
                .eq(reversalStatus != null, CanteenMealReversal::getReversalStatus, reversalStatus)
                .orderByDesc(CanteenMealReversal::getCreatedAt)
                .orderByDesc(CanteenMealReversal::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenMealReversal::getReversalNo, keyword)
                    .or().like(CanteenMealReversal::getReversalReason, keyword));
        }
        IPage<CanteenMealReversal> source = reversalMapper.selectPage(new Page<>(pageNum, pageSize),
                wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMealReversalVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenMealReversal> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMealReversalVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        Long reversalId = ValueFormats.requireId(id, "冲销记录ID");
        CanteenMealReversal reversal = reversalMapper.selectById(reversalId);
        if (reversal == null || !resolvedCompanyId.equals(reversal.getCompanyId())) {
            throw new ServiceException("冲销记录不存在或无权访问");
        }
        return toVO(reversal);
    }

    @Override
    public String create(CanteenMealReversalCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long mealRecordId = ValueFormats.requireId(request.getMealRecordId(), "就餐记录ID");
        BigDecimal reversalAmount = CanteenMealSupport.requireAmount(request.getReversalAmount(),
                "冲销金额");
        if (reversalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("冲销金额必须大于 0");
        }
        String reversalReason = CanteenMealSupport.requireReason(request.getReversalReason(), "冲销原因");
        String reversalStatus = CanteenMealSupport.normalizeOptionalOrNull(request.getReversalStatus(),
                CanteenMealConstants.REVERSAL_STATUSES, "冲销状态");
        if (reversalStatus != null
                && !CanteenMealConstants.REVERSAL_STATUS_CONFIRMED.equals(reversalStatus)) {
            throw new ServiceException("冲销记录新建状态仅支持 CONFIRMED");
        }
        Long confirmedBy = ValueFormats.requireId(request.getConfirmedBy(), "确认人ID");
        if (confirmedBy.equals(operator.getOperatorId())) {
            throw new ServiceException("确认人不得为申请人本人");
        }
        String requestedCurrency = StringUtils.hasText(request.getCurrencyCode())
                ? CanteenMealSupport.requireCurrency(request.getCurrencyCode()) : null;
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_REVERSE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_CREATE, CanteenMealSupport.str(companyId),
                CanteenMealSupport.str(mealRecordId), CanteenMealSupport.str(reversalAmount),
                requestedCurrency, reversalReason, reversalStatus,
                CanteenMealSupport.str(confirmedBy), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        CanteenMealRecord record = recordMapper.selectById(mealRecordId);
        if (record == null || !companyId.equals(record.getCompanyId())) {
            throw new ServiceException("就餐记录不存在或无权访问");
        }
        if (CanteenMealConstants.RECORD_STATUS_REVERSED.equals(record.getRecordStatus())) {
            throw new ServiceException("就餐记录已冲销，不允许重复冲销");
        }
        if (CanteenMealConstants.RECORD_STATUS_VOID.equals(record.getRecordStatus())) {
            throw new ServiceException("已作废的就餐记录不允许冲销");
        }
        if (!CanteenMealConstants.RECORD_STATUS_NORMAL.equals(record.getRecordStatus())) {
            throw new ServiceException("仅正常状态就餐记录允许冲销");
        }
        if (confirmedBy.equals(record.getRecordedBy())) {
            throw new ServiceException("确认人不得为原就餐记录制单人");
        }
        BigDecimal gross = record.getGrossAmount() == null ? BigDecimal.ZERO
                : record.getGrossAmount();
        if (reversalAmount.compareTo(gross) > 0) {
            throw new ServiceException("冲销金额不得超过原就餐记录原始金额");
        }
        String currencyCode = requestedCurrency == null ? record.getCurrencyCode()
                : requestedCurrency;
        if (!currencyCode.equals(record.getCurrencyCode())) {
            throw new ServiceException("冲销币种必须与就餐记录一致");
        }
        CanteenMealReversal reversal = new CanteenMealReversal();
        reversal.setCompanyId(companyId);
        reversal.setMealRecordId(mealRecordId);
        reversal.setReversalAmount(reversalAmount);
        reversal.setCurrencyCode(currencyCode);
        reversal.setReversalReason(reversalReason);
        reversal.setReversalStatus(CanteenMealConstants.REVERSAL_STATUS_CONFIRMED);
        reversal.setConfirmedBy(confirmedBy);
        reversal.setCreatedBy(operator.getOperatorId());
        String beforeRecordJson = CanteenMealSupport.mealRecordSnapshot(record);
        CanteenMealRecord recordAfter = CanteenMealSupport.copyMealRecord(record);
        recordAfter.setRecordStatus(CanteenMealConstants.RECORD_STATUS_REVERSED);
        String afterRecordJson = CanteenMealSupport.mealRecordSnapshot(recordAfter);
        return String.valueOf(txService.create(reversal, record, beforeRecordJson, afterRecordJson,
                reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 内部

    private CanteenMealReversalVO toVO(CanteenMealReversal reversal) {
        CanteenMealReversalVO vo = new CanteenMealReversalVO();
        vo.setId(ValueFormats.id(reversal.getId()));
        vo.setCompanyId(ValueFormats.id(reversal.getCompanyId()));
        vo.setReversalNo(reversal.getReversalNo());
        vo.setMealRecordId(ValueFormats.id(reversal.getMealRecordId()));
        vo.setReversalAmount(ValueFormats.decimal(reversal.getReversalAmount()));
        vo.setCurrencyCode(reversal.getCurrencyCode());
        vo.setReversalReason(reversal.getReversalReason());
        vo.setReversalStatus(reversal.getReversalStatus());
        vo.setConfirmedBy(ValueFormats.id(reversal.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(reversal.getConfirmedAt()));
        vo.setCreatedBy(ValueFormats.id(reversal.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(reversal.getCreatedAt()));
        return vo;
    }
}
