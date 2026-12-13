package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.service.ICurrencyService;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmAuxiliaryItem;
import com.bory.fms.domain.FmAuxiliaryType;
import com.bory.fms.domain.FmCashFlowItem;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlSubjectAuxRule;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.domain.FmGlVoucherLineAux;
import com.bory.fms.domain.FmGlVoucherSource;
import com.bory.fms.domain.dto.VoucherDetail;
import com.bory.fms.domain.dto.VoucherSaveRequest;
import com.bory.fms.mapper.FmAuxiliaryItemMapper;
import com.bory.fms.mapper.FmAuxiliaryTypeMapper;
import com.bory.fms.mapper.FmCashFlowItemMapper;
import com.bory.fms.mapper.FmGlSubjectAuxRuleMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.mapper.FmGlVoucherLineAuxMapper;
import com.bory.fms.mapper.FmGlVoucherLineMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import com.bory.fms.mapper.FmGlVoucherSourceMapper;
import com.bory.fms.service.IFmPeriodService;
import com.bory.fms.service.IFmVoucherService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.fms.support.FmsPeriodUtils;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmVoucherServiceImpl implements IFmVoucherService
{
    private final FmGlVoucherMapper voucherMapper;
    private final FmGlVoucherLineMapper lineMapper;
    private final FmGlVoucherLineAuxMapper auxMapper;
    private final FmGlVoucherSourceMapper sourceMapper;
    private final FmGlSubjectMapper subjectMapper;
    private final FmGlSubjectAuxRuleMapper subjectAuxRuleMapper;
    private final FmCashFlowItemMapper cashFlowItemMapper;
    private final FmAuxiliaryItemMapper auxiliaryItemMapper;
    private final FmAuxiliaryTypeMapper auxiliaryTypeMapper;
    private final IFmPeriodService periodService;
    private final ICurrencyService currencyService;
    private final BusinessNumberService businessNumberService;
    private final VoucherPostingSupport postingSupport;
    private final ISysDeleteLogService deleteLogService;

    public FmVoucherServiceImpl(FmGlVoucherMapper voucherMapper, FmGlVoucherLineMapper lineMapper,
            FmGlVoucherLineAuxMapper auxMapper, FmGlVoucherSourceMapper sourceMapper,
            FmGlSubjectMapper subjectMapper, FmGlSubjectAuxRuleMapper subjectAuxRuleMapper,
            FmCashFlowItemMapper cashFlowItemMapper, FmAuxiliaryItemMapper auxiliaryItemMapper,
            FmAuxiliaryTypeMapper auxiliaryTypeMapper, IFmPeriodService periodService,
            ICurrencyService currencyService, BusinessNumberService businessNumberService,
            VoucherPostingSupport postingSupport, ISysDeleteLogService deleteLogService)
    {
        this.voucherMapper = voucherMapper;
        this.lineMapper = lineMapper;
        this.auxMapper = auxMapper;
        this.sourceMapper = sourceMapper;
        this.subjectMapper = subjectMapper;
        this.subjectAuxRuleMapper = subjectAuxRuleMapper;
        this.cashFlowItemMapper = cashFlowItemMapper;
        this.auxiliaryItemMapper = auxiliaryItemMapper;
        this.auxiliaryTypeMapper = auxiliaryTypeMapper;
        this.periodService = periodService;
        this.currencyService = currencyService;
        this.businessNumberService = businessNumberService;
        this.postingSupport = postingSupport;
        this.deleteLogService = deleteLogService;
    }

    @Override
    public IPage<FmGlVoucher> selectPage(Page<FmGlVoucher> page, FmGlVoucher query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<FmGlVoucher> wrapper = new LambdaQueryWrapper<FmGlVoucher>()
                .like(StringUtils.isNotEmpty(query.getVoucherNo()), FmGlVoucher::getVoucherNo, query.getVoucherNo())
                .eq(query.getPeriodId() != null, FmGlVoucher::getPeriodId, query.getPeriodId())
                .eq(StringUtils.isNotEmpty(query.getStatus()), FmGlVoucher::getStatus, query.getStatus())
                .eq(StringUtils.isNotEmpty(query.getVoucherType()), FmGlVoucher::getVoucherType,
                        query.getVoucherType())
                .eq(StringUtils.isNotEmpty(query.getSourceType()), FmGlVoucher::getSourceType,
                        query.getSourceType())
                .ge(beginDate != null, FmGlVoucher::getVoucherDate, beginDate)
                .le(endDate != null, FmGlVoucher::getVoucherDate, endDate)
                .orderByDesc(FmGlVoucher::getVoucherDate)
                .orderByDesc(FmGlVoucher::getVoucherNo);
        IPage<FmGlVoucher> result = voucherMapper.selectPage(page, wrapper);
        enrichPeriodAndCount(result.getRecords());
        return result;
    }

    @Override
    public VoucherDetail selectDetail(Long id)
    {
        FmGlVoucher voucher = requireVoucher(id);
        List<FmGlVoucherLine> lines = lineMapper.selectList(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getVoucherId, id)
                .orderByAsc(FmGlVoucherLine::getLineNo));
        fillSubjectAndAux(lines);
        voucher.setPeriodName(FmsPeriodUtils.label(periodService.selectById(voucher.getPeriodId())));
        voucher.setLineCount(lines.size());
        VoucherDetail detail = new VoucherDetail();
        detail.setVoucher(voucher);
        detail.setLines(lines);
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(VoucherSaveRequest request)
    {
        return saveInternal(request, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveBusinessVoucher(VoucherSaveRequest request)
    {
        return saveInternal(request, true);
    }

    private Long saveInternal(VoucherSaveRequest request, boolean businessSource)
    {
        validateHeader(request);
        FmGlPeriod period = periodService.findByDate(request.getVoucherDate());
        if (!FmsConstants.PERIOD_OPEN.equals(period.getPeriodStatus()))
        {
            throw new ServiceException(String.format("会计期间 %s 当前状态为 %s，不能录入凭证",
                    FmsPeriodUtils.label(period), period.getPeriodStatus()));
        }
        PreparedVoucher prepared = prepareLines(request);
        if (request.getId() == null)
        {
            return createVoucher(request, period, prepared, businessSource);
        }
        updateVoucher(request, period, prepared, businessSource);
        return request.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        FmGlVoucher voucher = requireVoucher(id);
        if (!FmsConstants.VOUCHER_DRAFT.equals(voucher.getStatus()))
        {
            throw new ServiceException("只有草稿凭证可以删除；已审核凭证请先弃审，已过账凭证请使用红字冲销");
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", voucher.getId());
        snapshot.put("voucherNo", voucher.getVoucherNo());
        snapshot.put("voucherDate", voucher.getVoucherDate());
        snapshot.put("periodId", voucher.getPeriodId());
        snapshot.put("summary", voucher.getSummary());
        snapshot.put("totalDebit", voucher.getTotalDebit());
        snapshot.put("totalCredit", voucher.getTotalCredit());
        snapshot.put("status", voucher.getStatus());
        deleteLogService.record("FMS", "VOUCHER", voucher.getId(), voucher.getVoucherNo(),
                snapshot, null, null);
        List<FmGlVoucherLine> lines = lineMapper.selectList(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getVoucherId, id));
        if (!lines.isEmpty())
        {
            List<Long> lineIds = lines.stream().map(FmGlVoucherLine::getId).toList();
            auxMapper.delete(new LambdaQueryWrapper<FmGlVoucherLineAux>()
                    .in(FmGlVoucherLineAux::getVoucherLineId, lineIds));
        }
        lineMapper.delete(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getVoucherId, id));
        sourceMapper.delete(new LambdaQueryWrapper<FmGlVoucherSource>()
                .eq(FmGlVoucherSource::getVoucherId, id));
        voucherMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id)
    {
        requireVoucher(id);
        int updated = voucherMapper.update(null, Wrappers.<FmGlVoucher>lambdaUpdate()
                .eq(FmGlVoucher::getId, id)
                .eq(FmGlVoucher::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmGlVoucher::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmGlVoucher::getReviewerId, FmsAuditSupport.currentUserId())
                .set(FmGlVoucher::getReviewedAt, LocalDateTime.now())
                .set(FmGlVoucher::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmGlVoucher::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有草稿凭证可以审核，凭证状态可能已被他人变更");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unreview(Long id)
    {
        requireVoucher(id);
        int updated = voucherMapper.update(null, Wrappers.<FmGlVoucher>lambdaUpdate()
                .eq(FmGlVoucher::getId, id)
                .eq(FmGlVoucher::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmGlVoucher::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmGlVoucher::getReviewerId, null)
                .set(FmGlVoucher::getReviewedAt, null)
                .set(FmGlVoucher::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmGlVoucher::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有已审核未过账的凭证可以弃审");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        FmGlVoucher voucher = requireVoucher(id);
        if (!FmsConstants.VOUCHER_REVIEWED.equals(voucher.getStatus()))
        {
            throw new ServiceException("只有已审核凭证可以过账");
        }
        FmGlPeriod period = postingSupport.lockOpenPeriod(voucher.getPeriodId());
        postingSupport.ensurePriorPeriodsClosed(period);
        List<FmGlVoucherLine> lines = lineMapper.selectList(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getVoucherId, id)
                .orderByAsc(FmGlVoucherLine::getLineNo));
        if (lines.size() < 2)
        {
            throw new ServiceException("凭证明细不完整，不能过账");
        }
        postingSupport.post(voucher, lines);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, String reason)
    {
        FmGlVoucher original = requireVoucher(id);
        if (!FmsConstants.VOUCHER_POSTED.equals(original.getStatus()))
        {
            throw new ServiceException("只有已过账凭证可以红字冲销");
        }
        if (original.getReversalVoucherId() != null)
        {
            throw new ServiceException("该凭证已存在冲销凭证，不能重复冲销");
        }
        FmGlPeriod period = postingSupport.lockOpenPeriod(original.getPeriodId());
        postingSupport.ensurePriorPeriodsClosed(period);
        List<FmGlVoucherLine> originalLines = lineMapper.selectList(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getVoucherId, id)
                .orderByAsc(FmGlVoucherLine::getLineNo));
        if (originalLines.isEmpty())
        {
            throw new ServiceException("原始凭证没有分录，无法冲销");
        }
        fillSubjectAndAux(originalLines);

        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", original.getVoucherDate());
        String reversalNo = businessNumberService.generate(FmsConstants.NUMBER_VOUCHER, numberContext);

        FmGlVoucher reversal = new FmGlVoucher();
        reversal.setVoucherNo(reversalNo);
        reversal.setVoucherDate(original.getVoucherDate());
        reversal.setPeriodId(original.getPeriodId());
        reversal.setVoucherType(original.getVoucherType());
        reversal.setSummary(StringUtils.isEmpty(reason)
                ? "红字冲销 " + original.getVoucherNo()
                : "红字冲销 " + original.getVoucherNo() + "：" + reason);
        reversal.setTotalDebit(AmountUtils.scale(AmountUtils.nvl(original.getTotalDebit()).negate()));
        reversal.setTotalCredit(AmountUtils.scale(AmountUtils.nvl(original.getTotalCredit()).negate()));
        reversal.setStatus(FmsConstants.VOUCHER_REVIEWED);
        reversal.setReviewerId(FmsAuditSupport.currentUserId());
        reversal.setReviewedAt(LocalDateTime.now());
        reversal.setReversalVoucherId(original.getId());
        reversal.setIsDeleted(0);
        FmsAuditSupport.stampCreate(reversal);
        voucherMapper.insert(reversal);

        List<FmGlVoucherLine> reversalLines = new ArrayList<>();
        for (FmGlVoucherLine originalLine : originalLines)
        {
            FmGlVoucherLine line = new FmGlVoucherLine();
            line.setVoucherId(reversal.getId());
            line.setLineNo(originalLine.getLineNo());
            line.setSubjectId(originalLine.getSubjectId());
            line.setSummary("红字冲销：" + StringUtils.nvl(originalLine.getSummary(), ""));
            line.setCurrencyCode(originalLine.getCurrencyCode());
            line.setExchangeRate(AmountUtils.nvl(originalLine.getExchangeRate()));
            line.setDebitAmount(AmountUtils.scale(AmountUtils.nvl(originalLine.getDebitAmount()).negate()));
            line.setCreditAmount(AmountUtils.scale(AmountUtils.nvl(originalLine.getCreditAmount()).negate()));
            line.setLocalDebitAmount(AmountUtils.scale(AmountUtils.nvl(originalLine.getLocalDebitAmount()).negate()));
            line.setLocalCreditAmount(AmountUtils.scale(AmountUtils.nvl(originalLine.getLocalCreditAmount()).negate()));
            line.setCashFlowItemId(originalLine.getCashFlowItemId());
            line.setIsDeleted(0);
            FmsAuditSupport.stampCreate(line);
            lineMapper.insert(line);
            reversalLines.add(line);
            if (originalLine.getAuxList() != null)
            {
                for (FmGlVoucherLineAux originalAux : originalLine.getAuxList())
                {
                    FmGlVoucherLineAux aux = new FmGlVoucherLineAux();
                    aux.setVoucherLineId(line.getId());
                    aux.setAuxiliaryTypeId(originalAux.getAuxiliaryTypeId());
                    aux.setAuxiliaryItemId(originalAux.getAuxiliaryItemId());
                    aux.setAuxiliaryCodeSnapshot(originalAux.getAuxiliaryCodeSnapshot());
                    aux.setAuxiliaryNameSnapshot(originalAux.getAuxiliaryNameSnapshot());
                    aux.setIsDeleted(0);
                    FmsAuditSupport.stampCreate(aux);
                    auxMapper.insert(aux);
                }
            }
        }

        postingSupport.post(reversal, reversalLines);

        int reversed = voucherMapper.update(null, Wrappers.<FmGlVoucher>lambdaUpdate()
                .eq(FmGlVoucher::getId, original.getId())
                .eq(FmGlVoucher::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmGlVoucher::getStatus, FmsConstants.VOUCHER_REVERSED)
                .set(FmGlVoucher::getReversalVoucherId, reversal.getId())
                .set(FmGlVoucher::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmGlVoucher::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (reversed == 0)
        {
            throw new ServiceException("原始凭证状态已被他人变更，冲销失败");
        }
        return reversal.getId();
    }

    private Long createVoucher(VoucherSaveRequest request, FmGlPeriod period, PreparedVoucher prepared,
            boolean businessSource)
    {
        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", request.getVoucherDate());
        String voucherNo = businessNumberService.generate(FmsConstants.NUMBER_VOUCHER, numberContext);

        FmGlVoucher voucher = new FmGlVoucher();
        voucher.setVoucherNo(voucherNo);
        applyHeader(voucher, request, period, prepared);
        voucher.setStatus(FmsConstants.VOUCHER_DRAFT);
        voucher.setIsDeleted(0);
        FmsAuditSupport.stampCreate(voucher);
        voucherMapper.insert(voucher);

        insertLines(voucher.getId(), prepared.lines);
        insertSource(voucher.getId(), request.getSource(), null, businessSource);
        return voucher.getId();
    }

    private void updateVoucher(VoucherSaveRequest request, FmGlPeriod period, PreparedVoucher prepared,
            boolean businessSource)
    {
        FmGlVoucher existing = requireVoucher(request.getId());
        if (!FmsConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿凭证可以编辑；已审核凭证请先弃审");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "会计凭证");
        FmGlVoucher update = new FmGlVoucher();
        update.setId(existing.getId());
        applyHeader(update, request, period, prepared);
        update.setVersion(request.getVersion());
        FmsAuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(voucherMapper.updateById(update), "会计凭证");

        List<FmGlVoucherLine> oldLines = lineMapper.selectList(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getVoucherId, existing.getId()));
        if (!oldLines.isEmpty())
        {
            List<Long> oldLineIds = oldLines.stream().map(FmGlVoucherLine::getId).toList();
            auxMapper.delete(new LambdaQueryWrapper<FmGlVoucherLineAux>()
                    .in(FmGlVoucherLineAux::getVoucherLineId, oldLineIds));
        }
        lineMapper.delete(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getVoucherId, existing.getId()));
        insertLines(existing.getId(), prepared.lines);
        sourceMapper.delete(new LambdaQueryWrapper<FmGlVoucherSource>()
                .eq(FmGlVoucherSource::getVoucherId, existing.getId()));
        insertSource(existing.getId(), request.getSource(), existing.getId(), businessSource);
    }

    private void applyHeader(FmGlVoucher voucher, VoucherSaveRequest request, FmGlPeriod period,
            PreparedVoucher prepared)
    {
        voucher.setVoucherDate(request.getVoucherDate());
        voucher.setPeriodId(period.getId());
        voucher.setVoucherType(request.getVoucherType());
        voucher.setSummary(request.getSummary());
        voucher.setTotalDebit(prepared.totalLocalDebit);
        voucher.setTotalCredit(prepared.totalLocalCredit);
        VoucherSaveRequest.VoucherSourceRequest source = request.getSource();
        voucher.setSourceType(source == null ? null : source.getSourceType());
        voucher.setSourceId(source == null ? null : source.getSourceId());
    }

    private void insertLines(Long voucherId, List<PendingLine> pendingLines)
    {
        for (PendingLine pending : pendingLines)
        {
            FmGlVoucherLine line = pending.line;
            line.setVoucherId(voucherId);
            line.setIsDeleted(0);
            FmsAuditSupport.stampCreate(line);
            lineMapper.insert(line);
            for (FmGlVoucherLineAux aux : pending.auxes)
            {
                aux.setVoucherLineId(line.getId());
                aux.setIsDeleted(0);
                FmsAuditSupport.stampCreate(aux);
                auxMapper.insert(aux);
            }
        }
    }

    /**
     * 登记来源关系。sourceKey 一律由服务端按 {@code sourceSystem:sourceType:sourceNo} 生成，
     * 客户端提交的键只允许与生成结果一致（BORY-12-0338：否则持 fms:voucher:add 者可用
     * 即将发号的业务单号预植一张金额造假的来源键，真实单据过账时被幂等命中并审核过账）。
     * 手工录入面（businessSource=false）还不得占用业务域来源类型与非 FMS 来源系统。
     */
    private void insertSource(Long voucherId, VoucherSaveRequest.VoucherSourceRequest request,
            Long currentVoucherId, boolean businessSource)
    {
        if (request == null)
        {
            return;
        }
        String sourceSystem = StringUtils.isEmpty(request.getSourceSystem())
                ? FmsConstants.SOURCE_SYSTEM : request.getSourceSystem().trim();
        String sourceType = request.getSourceType() == null ? null : request.getSourceType().trim();
        String sourceNo = request.getSourceNo() == null ? null : request.getSourceNo().trim();
        if (StringUtils.isEmpty(sourceType) || StringUtils.isEmpty(sourceNo) || request.getSourceId() == null)
        {
            throw new ServiceException("登记来源单据必须同时填写来源业务类型、来源单据编号与来源单据ID");
        }
        if (!businessSource && (!FmsConstants.SOURCE_SYSTEM.equals(sourceSystem)
                || FmsConstants.MANAGED_SOURCE_TYPES.contains(sourceType)))
        {
            throw new ServiceException(String.format(
                    "手工凭证不能登记业务单据来源【%s:%s】，该来源键只能由业务单据过账自动生成",
                    sourceSystem, sourceType));
        }
        String sourceKey = sourceSystem + ":" + sourceType + ":" + sourceNo;
        if (sourceKey.length() > FmsConstants.SOURCE_KEY_MAX_LENGTH)
        {
            throw new ServiceException(String.format("来源唯一键【%s】超过 %d 个字符，请缩短来源单号",
                    sourceKey, FmsConstants.SOURCE_KEY_MAX_LENGTH));
        }
        if (StringUtils.isNotEmpty(request.getSourceKey())
                && !sourceKey.equals(request.getSourceKey().trim()))
        {
            throw new ServiceException(String.format(
                    "来源唯一键由服务端生成，提交值【%s】与来源单据【%s】不一致",
                    request.getSourceKey().trim(), sourceKey));
        }
        Long duplicated = sourceMapper.selectCount(new LambdaQueryWrapper<FmGlVoucherSource>()
                .eq(FmGlVoucherSource::getSourceKey, sourceKey)
                .ne(currentVoucherId != null, FmGlVoucherSource::getVoucherId, currentVoucherId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("来源单据【%s】已生成过凭证，不能重复生成", sourceKey));
        }
        FmGlVoucherSource source = new FmGlVoucherSource();
        source.setVoucherId(voucherId);
        source.setSourceSystem(sourceSystem);
        source.setSourceType(sourceType);
        source.setSourceId(request.getSourceId());
        source.setSourceLineId(request.getSourceLineId());
        source.setSourceNo(sourceNo);
        source.setSourceKey(sourceKey);
        source.setIsDeleted(0);
        FmsAuditSupport.stampCreate(source);
        sourceMapper.insert(source);
    }

    private void validateHeader(VoucherSaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (request.getVoucherDate() == null)
        {
            throw new ServiceException("凭证日期不能为空");
        }
        if (StringUtils.isEmpty(request.getVoucherType()))
        {
            request.setVoucherType(FmsConstants.VOUCHER_TYPE_GENERAL);
        }
        if (!FmsConstants.VOUCHER_TYPES.contains(request.getVoucherType()))
        {
            throw new ServiceException("凭证类别不合法");
        }
        if (StringUtils.isEmpty(request.getSummary()))
        {
            throw new ServiceException("凭证摘要不能为空");
        }
        if (request.getSummary().length() > 500)
        {
            throw new ServiceException("凭证摘要不能超过 500 字");
        }
    }

    private PreparedVoucher prepareLines(VoucherSaveRequest request)
    {
        List<VoucherSaveRequest.VoucherLineRequest> requestLines = request.getLines();
        if (requestLines == null || requestLines.size() < 2)
        {
            throw new ServiceException("凭证至少需要两条分录");
        }
        Set<Long> subjectIds = new HashSet<>();
        for (VoucherSaveRequest.VoucherLineRequest line : requestLines)
        {
            if (line == null || line.getSubjectId() == null)
            {
                throw new ServiceException("分录科目不能为空");
            }
            subjectIds.add(line.getSubjectId());
        }
        Map<Long, FmGlSubject> subjects = new HashMap<>();
        for (FmGlSubject subject : subjectMapper.selectBatchIds(subjectIds))
        {
            subjects.put(subject.getId(), subject);
        }
        Map<Long, List<FmGlSubjectAuxRule>> auxRules = new HashMap<>();
        for (FmGlSubjectAuxRule rule : subjectAuxRuleMapper.selectList(
                new LambdaQueryWrapper<FmGlSubjectAuxRule>()
                        .in(FmGlSubjectAuxRule::getSubjectId, subjectIds)))
        {
            auxRules.computeIfAbsent(rule.getSubjectId(), key -> new ArrayList<>()).add(rule);
        }

        List<PendingLine> pendingLines = new ArrayList<>();
        Map<String, BigDecimal[]> currencyTotals = new HashMap<>();
        Set<Integer> usedLineNos = new HashSet<>();
        BigDecimal totalLocalDebit = BigDecimal.ZERO;
        BigDecimal totalLocalCredit = BigDecimal.ZERO;

        int index = 0;
        for (VoucherSaveRequest.VoucherLineRequest lineRequest : requestLines)
        {
            index++;
            Integer lineNo = lineRequest.getLineNo() == null ? index : lineRequest.getLineNo();
            if (lineNo == null || lineNo <= 0 || !usedLineNos.add(lineNo))
            {
                throw new ServiceException(String.format("分录行号 %s 非法或重复", lineNo));
            }
            FmGlSubject subject = subjects.get(lineRequest.getSubjectId());
            if (subject == null)
            {
                throw new ServiceException("分录科目不存在");
            }
            if (!Integer.valueOf(1).equals(subject.getEnabled()))
            {
                throw new ServiceException(String.format("科目【%s %s】已停用",
                        subject.getSubjectCode(), subject.getSubjectName()));
            }
            if (!Integer.valueOf(1).equals(subject.getIsLeaf()))
            {
                throw new ServiceException(String.format("科目【%s %s】不是末级科目",
                        subject.getSubjectCode(), subject.getSubjectName()));
            }

            String currencyCode = StringUtils.isEmpty(lineRequest.getCurrencyCode())
                    ? FmsConstants.CURRENCY_CNY : lineRequest.getCurrencyCode().trim().toUpperCase();
            BigDecimal exchangeRate;
            if (FmsConstants.CURRENCY_CNY.equals(currencyCode))
            {
                if (lineRequest.getExchangeRate() != null
                        && lineRequest.getExchangeRate().compareTo(BigDecimal.ONE) != 0)
                {
                    throw new ServiceException("人民币分录的汇率必须为 1");
                }
                exchangeRate = BigDecimal.ONE;
            }
            else
            {
                if (!Integer.valueOf(1).equals(subject.getCurrencyCheck()))
                {
                    throw new ServiceException(String.format("科目【%s %s】未启用外币核算，不能使用 %s",
                            subject.getSubjectCode(), subject.getSubjectName(), currencyCode));
                }
                MdCurrency currency = currencyService.requireByCode(currencyCode);
                if (!Integer.valueOf(1).equals(currency.getStatus()))
                {
                    throw new ServiceException(String.format("币种【%s】已停用", currencyCode));
                }
                if (lineRequest.getExchangeRate() == null || lineRequest.getExchangeRate().signum() <= 0)
                {
                    throw new ServiceException(String.format("第 %d 行使用外币 %s，必须填写大于 0 的汇率",
                            lineNo, currencyCode));
                }
                exchangeRate = lineRequest.getExchangeRate();
            }

            BigDecimal debit = AmountUtils.scale(lineRequest.getDebitAmount());
            BigDecimal credit = AmountUtils.scale(lineRequest.getCreditAmount());
            if (debit.signum() < 0 || credit.signum() < 0)
            {
                throw new ServiceException("分录金额不能为负数");
            }
            boolean debitPositive = debit.signum() > 0;
            boolean creditPositive = credit.signum() > 0;
            if (debitPositive == creditPositive)
            {
                throw new ServiceException(String.format("第 %d 行必须且只能填写借方或贷方金额之一", lineNo));
            }

            FmGlVoucherLine line = new FmGlVoucherLine();
            line.setLineNo(lineNo);
            line.setSubjectId(subject.getId());
            line.setSummary(StringUtils.isEmpty(lineRequest.getSummary())
                    ? request.getSummary() : lineRequest.getSummary());
            line.setCurrencyCode(currencyCode);
            line.setExchangeRate(exchangeRate);
            line.setDebitAmount(debit);
            line.setCreditAmount(credit);
            line.setLocalDebitAmount(AmountUtils.localAmount(debit, exchangeRate));
            line.setLocalCreditAmount(AmountUtils.localAmount(credit, exchangeRate));
            line.setCashFlowItemId(lineRequest.getCashFlowItemId());

            if (Integer.valueOf(1).equals(subject.getCashFlowCheck()) && line.getCashFlowItemId() == null)
            {
                throw new ServiceException(String.format("第 %d 行科目【%s %s】需要指定现金流量项目",
                        lineNo, subject.getSubjectCode(), subject.getSubjectName()));
            }
            if (line.getCashFlowItemId() != null)
            {
                FmCashFlowItem cashFlowItem = cashFlowItemMapper.selectById(line.getCashFlowItemId());
                if (cashFlowItem == null)
                {
                    throw new ServiceException(String.format("第 %d 行现金流量项目不存在", lineNo));
                }
                if (!Integer.valueOf(1).equals(cashFlowItem.getEnabled()))
                {
                    throw new ServiceException(String.format("第 %d 行现金流量项目【%s】已停用",
                            lineNo, cashFlowItem.getItemName()));
                }
            }

            List<FmGlVoucherLineAux> auxes = prepareAuxes(lineNo, subject, auxRules.get(subject.getId()),
                    lineRequest.getAuxList());

            pendingLines.add(new PendingLine(line, auxes));

            BigDecimal[] totals = currencyTotals.computeIfAbsent(currencyCode,
                    key -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
            totals[0] = totals[0].add(debit);
            totals[1] = totals[1].add(credit);
            totalLocalDebit = totalLocalDebit.add(line.getLocalDebitAmount());
            totalLocalCredit = totalLocalCredit.add(line.getLocalCreditAmount());
        }

        for (Map.Entry<String, BigDecimal[]> entry : currencyTotals.entrySet())
        {
            if (!AmountUtils.equals(entry.getValue()[0], entry.getValue()[1]))
            {
                throw new ServiceException(String.format("币种 %s 的借贷合计不相等：借方 %s，贷方 %s",
                        entry.getKey(), entry.getValue()[0].toPlainString(),
                        entry.getValue()[1].toPlainString()));
            }
        }
        if (!AmountUtils.equals(totalLocalDebit, totalLocalCredit))
        {
            throw new ServiceException(String.format("本位币借贷合计不相等：借方 %s，贷方 %s",
                    AmountUtils.scale(totalLocalDebit).toPlainString(),
                    AmountUtils.scale(totalLocalCredit).toPlainString()));
        }
        PreparedVoucher prepared = new PreparedVoucher();
        prepared.lines = pendingLines;
        prepared.totalLocalDebit = AmountUtils.scale(totalLocalDebit);
        prepared.totalLocalCredit = AmountUtils.scale(totalLocalCredit);
        return prepared;
    }

    private List<FmGlVoucherLineAux> prepareAuxes(int lineNo, FmGlSubject subject,
            List<FmGlSubjectAuxRule> rules, List<VoucherSaveRequest.VoucherAuxRequest> requestAuxes)
    {
        List<FmGlSubjectAuxRule> safeRules = rules == null ? List.of() : rules;
        List<VoucherSaveRequest.VoucherAuxRequest> safeAuxes = requestAuxes == null ? List.of() : requestAuxes;
        Map<Long, FmGlSubjectAuxRule> ruleByType = new HashMap<>();
        for (FmGlSubjectAuxRule rule : safeRules)
        {
            ruleByType.put(rule.getAuxiliaryTypeId(), rule);
        }
        Set<Long> providedTypes = new HashSet<>();
        List<FmGlVoucherLineAux> result = new ArrayList<>();
        for (VoucherSaveRequest.VoucherAuxRequest requestAux : safeAuxes)
        {
            if (requestAux == null || requestAux.getAuxiliaryTypeId() == null
                    || requestAux.getAuxiliaryItemId() == null)
            {
                throw new ServiceException(String.format("第 %d 行辅助核算类型与档案不能为空", lineNo));
            }
            if (!ruleByType.containsKey(requestAux.getAuxiliaryTypeId()))
            {
                throw new ServiceException(String.format("第 %d 行科目【%s %s】未配置辅助核算类型",
                        lineNo, subject.getSubjectCode(), subject.getSubjectName()));
            }
            if (!providedTypes.add(requestAux.getAuxiliaryTypeId()))
            {
                throw new ServiceException(String.format("第 %d 行同一辅助核算类型不能重复", lineNo));
            }
            FmAuxiliaryItem item = auxiliaryItemMapper.selectById(requestAux.getAuxiliaryItemId());
            if (item == null || !item.getTypeId().equals(requestAux.getAuxiliaryTypeId()))
            {
                throw new ServiceException(String.format("第 %d 行辅助核算档案不存在或不属于所选类型", lineNo));
            }
            if (!Integer.valueOf(1).equals(item.getEnabled()))
            {
                throw new ServiceException(String.format("第 %d 行辅助核算档案【%s】已停用",
                        lineNo, item.getItemName()));
            }
            FmGlVoucherLineAux aux = new FmGlVoucherLineAux();
            aux.setAuxiliaryTypeId(requestAux.getAuxiliaryTypeId());
            aux.setAuxiliaryItemId(requestAux.getAuxiliaryItemId());
            aux.setAuxiliaryCodeSnapshot(item.getItemCode());
            aux.setAuxiliaryNameSnapshot(item.getItemName());
            result.add(aux);
        }
        for (FmGlSubjectAuxRule rule : safeRules)
        {
            if (Integer.valueOf(1).equals(rule.getRequiredFlag()) && !providedTypes.contains(rule.getAuxiliaryTypeId()))
            {
                FmAuxiliaryType type = auxiliaryTypeMapper.selectById(rule.getAuxiliaryTypeId());
                throw new ServiceException(String.format("第 %d 行科目【%s %s】缺少必填辅助核算【%s】",
                        lineNo, subject.getSubjectCode(), subject.getSubjectName(),
                        type == null ? rule.getAuxiliaryTypeId() : type.getTypeName()));
            }
        }
        return result;
    }

    private void fillSubjectAndAux(List<FmGlVoucherLine> lines)
    {
        if (lines.isEmpty())
        {
            return;
        }
        Set<Long> subjectIds = new HashSet<>();
        Set<Long> cashFlowItemIds = new HashSet<>();
        List<Long> lineIds = new ArrayList<>();
        for (FmGlVoucherLine line : lines)
        {
            subjectIds.add(line.getSubjectId());
            lineIds.add(line.getId());
            if (line.getCashFlowItemId() != null)
            {
                cashFlowItemIds.add(line.getCashFlowItemId());
            }
        }
        Map<Long, FmGlSubject> subjects = new HashMap<>();
        for (FmGlSubject subject : subjectMapper.selectBatchIds(subjectIds))
        {
            subjects.put(subject.getId(), subject);
        }
        Map<Long, FmCashFlowItem> cashFlowItems = new HashMap<>();
        if (!cashFlowItemIds.isEmpty())
        {
            for (FmCashFlowItem item : cashFlowItemMapper.selectBatchIds(cashFlowItemIds))
            {
                cashFlowItems.put(item.getId(), item);
            }
        }
        List<FmGlVoucherLineAux> auxes = auxMapper.selectList(new LambdaQueryWrapper<FmGlVoucherLineAux>()
                .in(FmGlVoucherLineAux::getVoucherLineId, lineIds));
        Set<Long> typeIds = new HashSet<>();
        for (FmGlVoucherLineAux aux : auxes)
        {
            typeIds.add(aux.getAuxiliaryTypeId());
        }
        Map<Long, FmAuxiliaryType> types = new HashMap<>();
        if (!typeIds.isEmpty())
        {
            for (FmAuxiliaryType type : auxiliaryTypeMapper.selectBatchIds(typeIds))
            {
                types.put(type.getId(), type);
            }
        }
        Map<Long, List<FmGlVoucherLineAux>> auxByLine = new HashMap<>();
        for (FmGlVoucherLineAux aux : auxes)
        {
            FmAuxiliaryType type = types.get(aux.getAuxiliaryTypeId());
            if (type != null)
            {
                aux.setTypeCode(type.getTypeCode());
                aux.setTypeName(type.getTypeName());
            }
            auxByLine.computeIfAbsent(aux.getVoucherLineId(), key -> new ArrayList<>()).add(aux);
        }
        for (FmGlVoucherLine line : lines)
        {
            FmGlSubject subject = subjects.get(line.getSubjectId());
            if (subject != null)
            {
                line.setSubjectCode(subject.getSubjectCode());
                line.setSubjectName(subject.getSubjectName());
            }
            FmCashFlowItem cashFlowItem = cashFlowItems.get(line.getCashFlowItemId());
            if (cashFlowItem != null)
            {
                line.setCashFlowItemCode(cashFlowItem.getItemCode());
                line.setCashFlowItemName(cashFlowItem.getItemName());
                line.setCashFlowCategory(cashFlowItem.getCashFlowCategory());
                line.setCashFlowDirection(cashFlowItem.getDirection());
            }
            line.setAuxList(auxByLine.getOrDefault(line.getId(), List.of()));
        }
    }

    private void enrichPeriodAndCount(List<FmGlVoucher> vouchers)
    {
        if (vouchers == null || vouchers.isEmpty())
        {
            return;
        }
        List<Long> voucherIds = new ArrayList<>();
        List<Long> periodIds = new ArrayList<>();
        for (FmGlVoucher voucher : vouchers)
        {
            voucherIds.add(voucher.getId());
            if (voucher.getPeriodId() != null && !periodIds.contains(voucher.getPeriodId()))
            {
                periodIds.add(voucher.getPeriodId());
            }
        }
        // 期间名称一次批量取回；期间被删的凭证名称置空，不因单条缺失中断列表
        Map<Long, FmGlPeriod> periods = new HashMap<>();
        for (FmGlPeriod period : periodService.selectByIds(periodIds))
        {
            periods.put(period.getId(), period);
        }
        for (FmGlVoucher voucher : vouchers)
        {
            FmGlPeriod period = voucher.getPeriodId() == null ? null : periods.get(voucher.getPeriodId());
            voucher.setPeriodName(period == null ? null : FmsPeriodUtils.label(period));
        }
        QueryWrapper<FmGlVoucherLine> wrapper = new QueryWrapper<>();
        wrapper.select("voucher_id", "COUNT(*) AS line_count")
                .in("voucher_id", voucherIds)
                .groupBy("voucher_id");
        Map<Long, Integer> counts = new HashMap<>();
        for (Map<String, Object> row : lineMapper.selectMaps(wrapper))
        {
            Object voucherId = row.get("voucher_id");
            Object count = row.get("line_count");
            if (voucherId instanceof Number id && count instanceof Number value)
            {
                counts.put(id.longValue(), value.intValue());
            }
        }
        for (FmGlVoucher voucher : vouchers)
        {
            voucher.setLineCount(counts.getOrDefault(voucher.getId(), 0));
        }
    }

    private FmGlVoucher requireVoucher(Long id)
    {
        FmGlVoucher voucher = id == null ? null : voucherMapper.selectById(id);
        if (voucher == null)
        {
            throw new ServiceException("会计凭证不存在或已被删除");
        }
        return voucher;
    }

    private static final class PendingLine
    {
        private final FmGlVoucherLine line;
        private final List<FmGlVoucherLineAux> auxes;

        private PendingLine(FmGlVoucherLine line, List<FmGlVoucherLineAux> auxes)
        {
            this.line = line;
            this.auxes = auxes;
        }
    }

    private static final class PreparedVoucher
    {
        private List<PendingLine> lines;
        private BigDecimal totalLocalDebit;
        private BigDecimal totalLocalCredit;
    }
}
