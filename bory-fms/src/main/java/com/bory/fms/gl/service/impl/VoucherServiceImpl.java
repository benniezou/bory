package com.bory.fms.gl.service.impl;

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
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.base.domain.AuxiliaryItem;
import com.bory.fms.base.domain.AuxiliaryType;
import com.bory.fms.base.domain.CashFlowItem;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlSubjectAuxRule;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.domain.GlVoucherLineAux;
import com.bory.fms.gl.domain.GlVoucherSource;
import com.bory.fms.gl.domain.dto.VoucherDetail;
import com.bory.fms.gl.domain.dto.VoucherSaveRequest;
import com.bory.fms.base.mapper.AuxiliaryItemMapper;
import com.bory.fms.base.mapper.AuxiliaryTypeMapper;
import com.bory.fms.base.mapper.CashFlowItemMapper;
import com.bory.fms.gl.mapper.GlSubjectAuxRuleMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherLineAuxMapper;
import com.bory.fms.gl.mapper.GlVoucherLineMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import com.bory.fms.gl.mapper.GlVoucherSourceMapper;
import com.bory.fms.gl.service.IPeriodService;
import com.bory.fms.gl.service.IVoucherService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.AuditSupport;
import com.bory.fms.support.PeriodUtils;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDeleteLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.fms.gl.support.VoucherPostingSupport;
@Service
public class VoucherServiceImpl implements IVoucherService
{
    private final GlVoucherMapper voucherMapper;
    private final GlVoucherLineMapper lineMapper;
    private final GlVoucherLineAuxMapper auxMapper;
    private final GlVoucherSourceMapper sourceMapper;
    private final GlSubjectMapper subjectMapper;
    private final GlSubjectAuxRuleMapper subjectAuxRuleMapper;
    private final CashFlowItemMapper cashFlowItemMapper;
    private final AuxiliaryItemMapper auxiliaryItemMapper;
    private final AuxiliaryTypeMapper auxiliaryTypeMapper;
    private final IPeriodService periodService;
    private final ICurrencyService currencyService;
    private final BusinessNumberService businessNumberService;
    private final VoucherPostingSupport postingSupport;
    private final IDeleteLogService deleteLogService;

    public VoucherServiceImpl(GlVoucherMapper voucherMapper, GlVoucherLineMapper lineMapper,
            GlVoucherLineAuxMapper auxMapper, GlVoucherSourceMapper sourceMapper,
            GlSubjectMapper subjectMapper, GlSubjectAuxRuleMapper subjectAuxRuleMapper,
            CashFlowItemMapper cashFlowItemMapper, AuxiliaryItemMapper auxiliaryItemMapper,
            AuxiliaryTypeMapper auxiliaryTypeMapper, IPeriodService periodService,
            ICurrencyService currencyService, BusinessNumberService businessNumberService,
            VoucherPostingSupport postingSupport, IDeleteLogService deleteLogService)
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
    public IPage<GlVoucher> selectPage(Page<GlVoucher> page, GlVoucher query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<GlVoucher> wrapper = new LambdaQueryWrapper<GlVoucher>()
                .like(StringUtils.isNotEmpty(query.getVoucherNo()), GlVoucher::getVoucherNo, query.getVoucherNo())
                .eq(query.getPeriodId() != null, GlVoucher::getPeriodId, query.getPeriodId())
                .eq(StringUtils.isNotEmpty(query.getStatus()), GlVoucher::getStatus, query.getStatus())
                .eq(StringUtils.isNotEmpty(query.getVoucherType()), GlVoucher::getVoucherType,
                        query.getVoucherType())
                .eq(StringUtils.isNotEmpty(query.getSourceType()), GlVoucher::getSourceType,
                        query.getSourceType())
                .ge(beginDate != null, GlVoucher::getVoucherDate, beginDate)
                .le(endDate != null, GlVoucher::getVoucherDate, endDate)
                .orderByDesc(GlVoucher::getVoucherDate)
                .orderByDesc(GlVoucher::getVoucherNo);
        IPage<GlVoucher> result = voucherMapper.selectPage(page, wrapper);
        enrichPeriodAndCount(result.getRecords());
        return result;
    }

    @Override
    public VoucherDetail selectDetail(Long id)
    {
        GlVoucher voucher = requireVoucher(id);
        List<GlVoucherLine> lines = lineMapper.selectList(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getVoucherId, id)
                .orderByAsc(GlVoucherLine::getLineNo));
        fillSubjectAndAux(lines);
        voucher.setPeriodName(PeriodUtils.label(periodService.selectById(voucher.getPeriodId())));
        voucher.setLineCount(lines.size());
        VoucherDetail detail = new VoucherDetail();
        detail.setVoucher(voucher);
        detail.setLines(lines);
        detail.setSources(sourceMapper.selectList(new LambdaQueryWrapper<GlVoucherSource>()
                .eq(GlVoucherSource::getVoucherId, id)
                .orderByAsc(GlVoucherSource::getId)));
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
        GlPeriod period = periodService.findByDate(request.getVoucherDate());
        if (!FinanceConstants.PERIOD_OPEN.equals(period.getPeriodStatus()))
        {
            throw new ServiceException(String.format("会计期间 %s 当前状态为 %s，不能录入凭证",
                    PeriodUtils.label(period), period.getPeriodStatus()));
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
        GlVoucher voucher = requireVoucher(id);
        if (!FinanceConstants.VOUCHER_DRAFT.equals(voucher.getStatus()))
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
        List<GlVoucherLine> lines = lineMapper.selectList(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getVoucherId, id));
        if (!lines.isEmpty())
        {
            List<Long> lineIds = lines.stream().map(GlVoucherLine::getId).toList();
            auxMapper.delete(new LambdaQueryWrapper<GlVoucherLineAux>()
                    .in(GlVoucherLineAux::getVoucherLineId, lineIds));
        }
        lineMapper.delete(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getVoucherId, id));
        sourceMapper.delete(new LambdaQueryWrapper<GlVoucherSource>()
                .eq(GlVoucherSource::getVoucherId, id));
        voucherMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id)
    {
        requireVoucher(id);
        int updated = voucherMapper.update(null, Wrappers.<GlVoucher>lambdaUpdate()
                .eq(GlVoucher::getId, id)
                .eq(GlVoucher::getStatus, FinanceConstants.VOUCHER_DRAFT)
                .set(GlVoucher::getStatus, FinanceConstants.VOUCHER_REVIEWED)
                .set(GlVoucher::getReviewerId, AuditSupport.currentUserId())
                .set(GlVoucher::getReviewedAt, LocalDateTime.now())
                .set(GlVoucher::getUpdateBy, AuditSupport.currentOperator())
                .set(GlVoucher::getUpdateByName, AuditSupport.currentOperatorName()));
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
        int updated = voucherMapper.update(null, Wrappers.<GlVoucher>lambdaUpdate()
                .eq(GlVoucher::getId, id)
                .eq(GlVoucher::getStatus, FinanceConstants.VOUCHER_REVIEWED)
                .set(GlVoucher::getStatus, FinanceConstants.VOUCHER_DRAFT)
                .set(GlVoucher::getReviewerId, null)
                .set(GlVoucher::getReviewedAt, null)
                .set(GlVoucher::getUpdateBy, AuditSupport.currentOperator())
                .set(GlVoucher::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有已审核未过账的凭证可以弃审");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        GlVoucher voucher = requireVoucher(id);
        if (!FinanceConstants.VOUCHER_REVIEWED.equals(voucher.getStatus()))
        {
            throw new ServiceException("只有已审核凭证可以过账");
        }
        GlPeriod period = postingSupport.lockOpenPeriod(voucher.getPeriodId());
        postingSupport.ensurePriorPeriodsClosed(period);
        List<GlVoucherLine> lines = lineMapper.selectList(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getVoucherId, id)
                .orderByAsc(GlVoucherLine::getLineNo));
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
        GlVoucher original = requireVoucher(id);
        if (!FinanceConstants.VOUCHER_POSTED.equals(original.getStatus()))
        {
            throw new ServiceException("只有已过账凭证可以红字冲销");
        }
        if (original.getReversalVoucherId() != null)
        {
            throw new ServiceException("该凭证已存在冲销凭证，不能重复冲销");
        }
        GlPeriod period = postingSupport.lockOpenPeriod(original.getPeriodId());
        postingSupport.ensurePriorPeriodsClosed(period);
        List<GlVoucherLine> originalLines = lineMapper.selectList(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getVoucherId, id)
                .orderByAsc(GlVoucherLine::getLineNo));
        if (originalLines.isEmpty())
        {
            throw new ServiceException("原始凭证没有分录，无法冲销");
        }
        fillSubjectAndAux(originalLines);

        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", original.getVoucherDate());
        String reversalNo = businessNumberService.generate(FinanceConstants.NUMBER_VOUCHER, numberContext);

        GlVoucher reversal = new GlVoucher();
        reversal.setVoucherNo(reversalNo);
        reversal.setVoucherDate(original.getVoucherDate());
        reversal.setPeriodId(original.getPeriodId());
        reversal.setVoucherType(original.getVoucherType());
        reversal.setSummary(StringUtils.isEmpty(reason)
                ? "红字冲销 " + original.getVoucherNo()
                : "红字冲销 " + original.getVoucherNo() + "：" + reason);
        reversal.setTotalDebit(AmountUtils.scale(AmountUtils.nvl(original.getTotalDebit()).negate()));
        reversal.setTotalCredit(AmountUtils.scale(AmountUtils.nvl(original.getTotalCredit()).negate()));
        reversal.setStatus(FinanceConstants.VOUCHER_REVIEWED);
        reversal.setReviewerId(AuditSupport.currentUserId());
        reversal.setReviewedAt(LocalDateTime.now());
        reversal.setReversalVoucherId(original.getId());
        reversal.setIsDeleted(0);
        AuditSupport.stampCreate(reversal);
        voucherMapper.insert(reversal);

        List<GlVoucherLine> reversalLines = new ArrayList<>();
        for (GlVoucherLine originalLine : originalLines)
        {
            GlVoucherLine line = new GlVoucherLine();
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
            AuditSupport.stampCreate(line);
            lineMapper.insert(line);
            reversalLines.add(line);
            if (originalLine.getAuxList() != null)
            {
                for (GlVoucherLineAux originalAux : originalLine.getAuxList())
                {
                    GlVoucherLineAux aux = new GlVoucherLineAux();
                    aux.setVoucherLineId(line.getId());
                    aux.setAuxiliaryTypeId(originalAux.getAuxiliaryTypeId());
                    aux.setAuxiliaryItemId(originalAux.getAuxiliaryItemId());
                    aux.setAuxiliaryCodeSnapshot(originalAux.getAuxiliaryCodeSnapshot());
                    aux.setAuxiliaryNameSnapshot(originalAux.getAuxiliaryNameSnapshot());
                    aux.setIsDeleted(0);
                    AuditSupport.stampCreate(aux);
                    auxMapper.insert(aux);
                }
            }
        }

        postingSupport.post(reversal, reversalLines);

        int reversed = voucherMapper.update(null, Wrappers.<GlVoucher>lambdaUpdate()
                .eq(GlVoucher::getId, original.getId())
                .eq(GlVoucher::getStatus, FinanceConstants.VOUCHER_POSTED)
                .set(GlVoucher::getStatus, FinanceConstants.VOUCHER_REVERSED)
                .set(GlVoucher::getReversalVoucherId, reversal.getId())
                .set(GlVoucher::getUpdateBy, AuditSupport.currentOperator())
                .set(GlVoucher::getUpdateByName, AuditSupport.currentOperatorName()));
        if (reversed == 0)
        {
            throw new ServiceException("原始凭证状态已被他人变更，冲销失败");
        }
        return reversal.getId();
    }

    private Long createVoucher(VoucherSaveRequest request, GlPeriod period, PreparedVoucher prepared,
            boolean businessSource)
    {
        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", request.getVoucherDate());
        String voucherNo = businessNumberService.generate(FinanceConstants.NUMBER_VOUCHER, numberContext);

        GlVoucher voucher = new GlVoucher();
        voucher.setVoucherNo(voucherNo);
        applyHeader(voucher, request, period, prepared);
        voucher.setStatus(FinanceConstants.VOUCHER_DRAFT);
        voucher.setIsDeleted(0);
        AuditSupport.stampCreate(voucher);
        voucherMapper.insert(voucher);

        insertLines(voucher.getId(), prepared.lines);
        insertSource(voucher.getId(), request.getSource(), null, businessSource);
        return voucher.getId();
    }

    private void updateVoucher(VoucherSaveRequest request, GlPeriod period, PreparedVoucher prepared,
            boolean businessSource)
    {
        GlVoucher existing = requireVoucher(request.getId());
        if (!FinanceConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿凭证可以编辑；已审核凭证请先弃审");
        }
        // N-213：请求不带来源时保留原有来源（编辑入口的载荷里根本没有 source 字段）
        VoucherSaveRequest.VoucherSourceRequest requestedSource = request.getSource();
        OptimisticLockUtils.requireVersion(request.getVersion(), "会计凭证");
        GlVoucher update = new GlVoucher();
        update.setId(existing.getId());
        applyHeader(update, request, period, prepared);
        update.setVersion(request.getVersion());
        AuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(voucherMapper.updateById(update), "会计凭证");

        List<GlVoucherLine> oldLines = lineMapper.selectList(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getVoucherId, existing.getId()));
        if (!oldLines.isEmpty())
        {
            List<Long> oldLineIds = oldLines.stream().map(GlVoucherLine::getId).toList();
            auxMapper.delete(new LambdaQueryWrapper<GlVoucherLineAux>()
                    .in(GlVoucherLineAux::getVoucherLineId, oldLineIds));
        }
        lineMapper.delete(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getVoucherId, existing.getId()));
        insertLines(existing.getId(), prepared.lines);
        if (requestedSource != null)
        {
            sourceMapper.delete(new LambdaQueryWrapper<GlVoucherSource>()
                    .eq(GlVoucherSource::getVoucherId, existing.getId()));
            insertSource(existing.getId(), requestedSource, existing.getId(), businessSource);
        }
    }

    private void applyHeader(GlVoucher voucher, VoucherSaveRequest request, GlPeriod period,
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
            GlVoucherLine line = pending.line;
            line.setVoucherId(voucherId);
            line.setIsDeleted(0);
            AuditSupport.stampCreate(line);
            lineMapper.insert(line);
            for (GlVoucherLineAux aux : pending.auxes)
            {
                aux.setVoucherLineId(line.getId());
                aux.setIsDeleted(0);
                AuditSupport.stampCreate(aux);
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
                ? FinanceConstants.SOURCE_SYSTEM : request.getSourceSystem().trim();
        String sourceType = request.getSourceType() == null ? null : request.getSourceType().trim();
        String sourceNo = request.getSourceNo() == null ? null : request.getSourceNo().trim();
        if (StringUtils.isEmpty(sourceType) || StringUtils.isEmpty(sourceNo) || request.getSourceId() == null)
        {
            throw new ServiceException("登记来源单据必须同时填写来源业务类型、来源单据编号与来源单据ID");
        }
        if (!businessSource && (!FinanceConstants.SOURCE_SYSTEM.equals(sourceSystem)
                || FinanceConstants.MANAGED_SOURCE_TYPES.contains(sourceType)))
        {
            throw new ServiceException(String.format(
                    "手工凭证不能登记业务单据来源【%s:%s】，该来源键只能由业务单据过账自动生成",
                    sourceSystem, sourceType));
        }
        String sourceKey = sourceSystem + ":" + sourceType + ":" + sourceNo;
        if (sourceKey.length() > FinanceConstants.SOURCE_KEY_MAX_LENGTH)
        {
            throw new ServiceException(String.format("来源唯一键【%s】超过 %d 个字符，请缩短来源单号",
                    sourceKey, FinanceConstants.SOURCE_KEY_MAX_LENGTH));
        }
        if (StringUtils.isNotEmpty(request.getSourceKey())
                && !sourceKey.equals(request.getSourceKey().trim()))
        {
            throw new ServiceException(String.format(
                    "来源唯一键由服务端生成，提交值【%s】与来源单据【%s】不一致",
                    request.getSourceKey().trim(), sourceKey));
        }
        Long duplicated = sourceMapper.selectCount(new LambdaQueryWrapper<GlVoucherSource>()
                .eq(GlVoucherSource::getSourceKey, sourceKey)
                .ne(currentVoucherId != null, GlVoucherSource::getVoucherId, currentVoucherId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("来源单据【%s】已生成过凭证，不能重复生成", sourceKey));
        }
        GlVoucherSource source = new GlVoucherSource();
        source.setVoucherId(voucherId);
        source.setSourceSystem(sourceSystem);
        source.setSourceType(sourceType);
        source.setSourceId(request.getSourceId());
        source.setSourceLineId(request.getSourceLineId());
        source.setSourceNo(sourceNo);
        source.setSourceKey(sourceKey);
        source.setIsDeleted(0);
        AuditSupport.stampCreate(source);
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
            request.setVoucherType(FinanceConstants.VOUCHER_TYPE_GENERAL);
        }
        if (!FinanceConstants.VOUCHER_TYPES.contains(request.getVoucherType()))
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
        Map<Long, GlSubject> subjects = new HashMap<>();
        for (GlSubject subject : subjectMapper.selectBatchIds(subjectIds))
        {
            subjects.put(subject.getId(), subject);
        }
        Map<Long, List<GlSubjectAuxRule>> auxRules = new HashMap<>();
        for (GlSubjectAuxRule rule : subjectAuxRuleMapper.selectList(
                new LambdaQueryWrapper<GlSubjectAuxRule>()
                        .in(GlSubjectAuxRule::getSubjectId, subjectIds)))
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
            GlSubject subject = subjects.get(lineRequest.getSubjectId());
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
                    ? FinanceConstants.CURRENCY_CNY : lineRequest.getCurrencyCode().trim().toUpperCase();
            BigDecimal exchangeRate;
            if (FinanceConstants.CURRENCY_CNY.equals(currencyCode))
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

            GlVoucherLine line = new GlVoucherLine();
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
                CashFlowItem cashFlowItem = cashFlowItemMapper.selectById(line.getCashFlowItemId());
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

            List<GlVoucherLineAux> auxes = prepareAuxes(lineNo, subject, auxRules.get(subject.getId()),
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

    private List<GlVoucherLineAux> prepareAuxes(int lineNo, GlSubject subject,
            List<GlSubjectAuxRule> rules, List<VoucherSaveRequest.VoucherAuxRequest> requestAuxes)
    {
        List<GlSubjectAuxRule> safeRules = rules == null ? List.of() : rules;
        List<VoucherSaveRequest.VoucherAuxRequest> safeAuxes = requestAuxes == null ? List.of() : requestAuxes;
        Map<Long, GlSubjectAuxRule> ruleByType = new HashMap<>();
        for (GlSubjectAuxRule rule : safeRules)
        {
            ruleByType.put(rule.getAuxiliaryTypeId(), rule);
        }
        Set<Long> providedTypes = new HashSet<>();
        List<GlVoucherLineAux> result = new ArrayList<>();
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
            AuxiliaryItem item = auxiliaryItemMapper.selectById(requestAux.getAuxiliaryItemId());
            if (item == null || !item.getTypeId().equals(requestAux.getAuxiliaryTypeId()))
            {
                throw new ServiceException(String.format("第 %d 行辅助核算档案不存在或不属于所选类型", lineNo));
            }
            if (!Integer.valueOf(1).equals(item.getEnabled()))
            {
                throw new ServiceException(String.format("第 %d 行辅助核算档案【%s】已停用",
                        lineNo, item.getItemName()));
            }
            GlVoucherLineAux aux = new GlVoucherLineAux();
            aux.setAuxiliaryTypeId(requestAux.getAuxiliaryTypeId());
            aux.setAuxiliaryItemId(requestAux.getAuxiliaryItemId());
            aux.setAuxiliaryCodeSnapshot(item.getItemCode());
            aux.setAuxiliaryNameSnapshot(item.getItemName());
            result.add(aux);
        }
        for (GlSubjectAuxRule rule : safeRules)
        {
            if (Integer.valueOf(1).equals(rule.getRequiredFlag()) && !providedTypes.contains(rule.getAuxiliaryTypeId()))
            {
                AuxiliaryType type = auxiliaryTypeMapper.selectById(rule.getAuxiliaryTypeId());
                throw new ServiceException(String.format("第 %d 行科目【%s %s】缺少必填辅助核算【%s】",
                        lineNo, subject.getSubjectCode(), subject.getSubjectName(),
                        type == null ? rule.getAuxiliaryTypeId() : type.getTypeName()));
            }
        }
        return result;
    }

    private void fillSubjectAndAux(List<GlVoucherLine> lines)
    {
        if (lines.isEmpty())
        {
            return;
        }
        Set<Long> subjectIds = new HashSet<>();
        Set<Long> cashFlowItemIds = new HashSet<>();
        List<Long> lineIds = new ArrayList<>();
        for (GlVoucherLine line : lines)
        {
            subjectIds.add(line.getSubjectId());
            lineIds.add(line.getId());
            if (line.getCashFlowItemId() != null)
            {
                cashFlowItemIds.add(line.getCashFlowItemId());
            }
        }
        Map<Long, GlSubject> subjects = new HashMap<>();
        for (GlSubject subject : subjectMapper.selectBatchIds(subjectIds))
        {
            subjects.put(subject.getId(), subject);
        }
        Map<Long, CashFlowItem> cashFlowItems = new HashMap<>();
        if (!cashFlowItemIds.isEmpty())
        {
            for (CashFlowItem item : cashFlowItemMapper.selectBatchIds(cashFlowItemIds))
            {
                cashFlowItems.put(item.getId(), item);
            }
        }
        List<GlVoucherLineAux> auxes = auxMapper.selectList(new LambdaQueryWrapper<GlVoucherLineAux>()
                .in(GlVoucherLineAux::getVoucherLineId, lineIds));
        Set<Long> typeIds = new HashSet<>();
        for (GlVoucherLineAux aux : auxes)
        {
            typeIds.add(aux.getAuxiliaryTypeId());
        }
        Map<Long, AuxiliaryType> types = new HashMap<>();
        if (!typeIds.isEmpty())
        {
            for (AuxiliaryType type : auxiliaryTypeMapper.selectBatchIds(typeIds))
            {
                types.put(type.getId(), type);
            }
        }
        Map<Long, List<GlVoucherLineAux>> auxByLine = new HashMap<>();
        for (GlVoucherLineAux aux : auxes)
        {
            AuxiliaryType type = types.get(aux.getAuxiliaryTypeId());
            if (type != null)
            {
                aux.setTypeCode(type.getTypeCode());
                aux.setTypeName(type.getTypeName());
            }
            auxByLine.computeIfAbsent(aux.getVoucherLineId(), key -> new ArrayList<>()).add(aux);
        }
        for (GlVoucherLine line : lines)
        {
            GlSubject subject = subjects.get(line.getSubjectId());
            if (subject != null)
            {
                line.setSubjectCode(subject.getSubjectCode());
                line.setSubjectName(subject.getSubjectName());
            }
            CashFlowItem cashFlowItem = cashFlowItems.get(line.getCashFlowItemId());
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

    private void enrichPeriodAndCount(List<GlVoucher> vouchers)
    {
        if (vouchers == null || vouchers.isEmpty())
        {
            return;
        }
        List<Long> voucherIds = new ArrayList<>();
        List<Long> periodIds = new ArrayList<>();
        for (GlVoucher voucher : vouchers)
        {
            voucherIds.add(voucher.getId());
            if (voucher.getPeriodId() != null && !periodIds.contains(voucher.getPeriodId()))
            {
                periodIds.add(voucher.getPeriodId());
            }
        }
        // 期间名称一次批量取回；期间被删的凭证名称置空，不因单条缺失中断列表
        Map<Long, GlPeriod> periods = new HashMap<>();
        for (GlPeriod period : periodService.selectByIds(periodIds))
        {
            periods.put(period.getId(), period);
        }
        for (GlVoucher voucher : vouchers)
        {
            GlPeriod period = voucher.getPeriodId() == null ? null : periods.get(voucher.getPeriodId());
            voucher.setPeriodName(period == null ? null : PeriodUtils.label(period));
        }
        QueryWrapper<GlVoucherLine> wrapper = new QueryWrapper<>();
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
        for (GlVoucher voucher : vouchers)
        {
            voucher.setLineCount(counts.getOrDefault(voucher.getId(), 0));
        }
    }

    private GlVoucher requireVoucher(Long id)
    {
        GlVoucher voucher = id == null ? null : voucherMapper.selectById(id);
        if (voucher == null)
        {
            throw new ServiceException("会计凭证不存在或已被删除");
        }
        return voucher;
    }

    private static final class PendingLine
    {
        private final GlVoucherLine line;
        private final List<GlVoucherLineAux> auxes;

        private PendingLine(GlVoucherLine line, List<GlVoucherLineAux> auxes)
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
