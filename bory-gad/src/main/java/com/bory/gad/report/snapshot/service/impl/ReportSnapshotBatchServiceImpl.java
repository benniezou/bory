package com.bory.gad.report.snapshot.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchQuery;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotBatchMapper;
import com.bory.gad.report.snapshot.service.IReportSnapshotBatchService;
import com.bory.gad.report.snapshot.vo.ReportSnapshotBatchVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 统计快照批次编排（gad_report_snapshot_batch）：
 * snapshot_no 由系统发号（拒绝手工填写）；口径明确标记：snapshot_type（DAILY/MONTHLY/...）
 * 与 currency_view（ORIGINAL/BASE）；BASE 必填 3 位大写本位币与汇率日期，ORIGINAL 清空本位币字段；
 * 状态机 GENERATING→SUCCESS/FAILED，SUCCESS 完成后同范围历史 SUCCESS 批次标记 SUPERSEDED（追加式版本，不覆盖）。
 * 不提供修改/删除接口。
 */
@Service
public class ReportSnapshotBatchServiceImpl implements IReportSnapshotBatchService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_SNAPSHOT_BATCH;

    private final ReportSnapshotBatchTxService txService;

    private final ReportSnapshotBatchMapper batchMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportSnapshotBatchServiceImpl(ReportSnapshotBatchTxService txService,
                                          ReportSnapshotBatchMapper batchMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.batchMapper = batchMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportSnapshotBatchVO> page(ReportSnapshotBatchQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportSnapshotSupport.requireCompany(query.getCompanyId());
        String snapshotDomain = normalizeDomain(query.getSnapshotDomain());
        String snapshotType = ReportSnapshotSupport.normalizeOptionalOrNull(
                query.getSnapshotType(), ReportSnapshotConstants.SNAPSHOT_TYPES, "快照类型");
        String periodCode = normalizePeriod(query.getPeriodCode());
        String snapshotStatus = ReportSnapshotSupport.normalizeOptionalOrNull(
                query.getSnapshotStatus(), ReportSnapshotConstants.SNAPSHOT_STATUSES, "快照状态");
        String currencyView = ReportSnapshotSupport.normalizeOptionalOrNull(
                query.getCurrencyView(), ReportSnapshotConstants.CURRENCY_VIEWS, "币种视图");
        long pageNum = ReportSnapshotSupport.pageNum(query.getPageNum());
        long pageSize = ReportSnapshotSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportSnapshotBatch>lambdaQuery()
                .and(w -> w.eq(ReportSnapshotBatch::getCompanyId, companyId)
                        .or().isNull(ReportSnapshotBatch::getCompanyId))
                .eq(snapshotDomain != null, ReportSnapshotBatch::getSnapshotDomain,
                        snapshotDomain)
                .eq(snapshotType != null, ReportSnapshotBatch::getSnapshotType, snapshotType)
                .eq(periodCode != null, ReportSnapshotBatch::getPeriodCode, periodCode)
                .eq(snapshotStatus != null, ReportSnapshotBatch::getSnapshotStatus,
                        snapshotStatus)
                .eq(currencyView != null, ReportSnapshotBatch::getCurrencyView, currencyView)
                .orderByDesc(ReportSnapshotBatch::getCreatedAt)
                .orderByDesc(ReportSnapshotBatch::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(ReportSnapshotBatch::getSnapshotNo, query.getKeyword().trim());
        }
        Page<ReportSnapshotBatch> page = new Page<>(pageNum, pageSize);
        IPage<ReportSnapshotBatch> source = batchMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportSnapshotBatchVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportSnapshotBatch> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportSnapshotBatchServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportSnapshotBatchVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportSnapshotSupport.requireCompany(companyId);
        Long batchId = ValueFormats.requireId(id, "快照批次ID");
        ReportSnapshotBatch batch = batchMapper.selectById(batchId);
        if (batch == null || (batch.getCompanyId() != null
                && !batch.getCompanyId().equals(resolvedCompanyId))) {
            throw new ServiceException("快照批次不存在或无权访问");
        }
        return toVO(batch);
    }

    // ------------------------------------------------------------ 创建

    @Override
    public String create(ReportSnapshotBatchCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportSnapshotSupport.requireOptionalCompanyValid(request.getCompanyId());
        if (companyId != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        }
        String snapshotDomain = normalizeDomain(request.getSnapshotDomain());
        if (snapshotDomain == null) {
            throw new ServiceException("快照域不能为空");
        }
        String snapshotType = ReportSnapshotSupport.normalizeRequired(request.getSnapshotType(),
                ReportSnapshotConstants.SNAPSHOT_TYPES, "快照类型");
        String periodCode = normalizePeriod(request.getPeriodCode());
        if (periodCode == null) {
            throw new ServiceException("统计期间不能为空");
        }
        LocalDateTime dataCutoffAt = request.getDataCutoffAt();
        if (dataCutoffAt == null) {
            throw new ServiceException("数据截止时间不能为空");
        }
        String currencyView = ReportSnapshotSupport.normalizeOptionalOrNull(
                request.getCurrencyView(), ReportSnapshotConstants.CURRENCY_VIEWS, "币种视图");
        if (currencyView == null) {
            currencyView = ReportSnapshotConstants.CURRENCY_VIEW_ORIGINAL;
        }
        String baseCurrencyCode;
        LocalDate exchangeRateDate;
        if (ReportSnapshotConstants.CURRENCY_VIEW_BASE.equals(currencyView)) {
            baseCurrencyCode = ReportSnapshotSupport.requireCurrencyCode(
                    request.getBaseCurrencyCode(), "本位币");
            if (request.getExchangeRateDate() == null) {
                throw new ServiceException("折算视图(BASE)必须填写汇率日期");
            }
            exchangeRateDate = request.getExchangeRateDate();
        } else {
            baseCurrencyCode = null;
            exchangeRateDate = null;
        }
        String reason = ReportSnapshotSupport.reasonOrDefault(request.getReason(),
                ReportSnapshotConstants.DEFAULT_SNAPSHOT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_CREATE, ReportSnapshotSupport.str(companyId),
                snapshotDomain, snapshotType, periodCode,
                ReportSnapshotSupport.str(dataCutoffAt), currencyView,
                ReportSnapshotSupport.str(baseCurrencyCode),
                ReportSnapshotSupport.str(exchangeRateDate), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportSnapshotBatch batch = new ReportSnapshotBatch();
        batch.setCompanyId(companyId);
        batch.setSnapshotDomain(snapshotDomain);
        batch.setSnapshotType(snapshotType);
        batch.setPeriodCode(periodCode);
        batch.setDataCutoffAt(dataCutoffAt);
        batch.setCurrencyView(currencyView);
        batch.setBaseCurrencyCode(baseCurrencyCode);
        batch.setExchangeRateDate(exchangeRateDate);
        return String.valueOf(txService.create(batch, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void complete(Long companyId, Long id, ReportSnapshotBatchActionRequest request,
                         String rawKey) {
        ReportSnapshotBatchActionRequest req = request == null
                ? new ReportSnapshotBatchActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long batchId = ValueFormats.requireId(id, "快照批次ID");
        Long requestedCount = req.getRecordCount();
        if (requestedCount != null && requestedCount < 0L) {
            throw new ServiceException("快照记录数不能为负数");
        }
        String reason = ReportSnapshotSupport.reasonOrDefault(req.getReason(),
                ReportSnapshotConstants.DEFAULT_SNAPSHOT_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_COMPLETE,
                ReportSnapshotSupport.str(resolvedCompanyId),
                ReportSnapshotSupport.str(batchId),
                ReportSnapshotSupport.str(requestedCount), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSnapshotBatch current = requireAccessible(resolvedCompanyId, batchId);
        if (!ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING.equals(
                current.getSnapshotStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的快照批次可标记成功，当前状态："
                    + current.getSnapshotStatus());
        }
        txService.complete(current, requestedCount, reason, operator, key, fingerprint);
    }

    @Override
    public void fail(Long companyId, Long id, ReportSnapshotBatchActionRequest request,
                     String rawKey) {
        ReportSnapshotBatchActionRequest req = request == null
                ? new ReportSnapshotBatchActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long batchId = ValueFormats.requireId(id, "快照批次ID");
        String errorMessage = ValueFormats.requireText(req.getErrorMessage(), "失败原因",
                ReportSnapshotConstants.ERROR_MESSAGE_MAX_LEN);
        String reason = ReportSnapshotSupport.reasonOrDefault(req.getReason(),
                ReportSnapshotConstants.DEFAULT_SNAPSHOT_FAIL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_FAIL,
                ReportSnapshotSupport.str(resolvedCompanyId),
                ReportSnapshotSupport.str(batchId), errorMessage, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSnapshotBatch current = requireAccessible(resolvedCompanyId, batchId);
        if (!ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING.equals(
                current.getSnapshotStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的快照批次可标记失败，当前状态："
                    + current.getSnapshotStatus());
        }
        txService.fail(current, errorMessage, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Long resolveWritableCompany(Long pathCompanyId, Long bodyCompanyId,
                                        OperatorContext operator) {
        Long resolved = ReportSnapshotSupport.resolveOptionalCompany(pathCompanyId,
                bodyCompanyId);
        if (resolved != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), resolved);
        }
        return resolved;
    }

    private ReportSnapshotBatch requireAccessible(Long companyId, Long batchId) {
        ReportSnapshotBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new ServiceException("快照批次不存在或无权访问");
        }
        if (batch.getCompanyId() != null
                && (companyId == null || !companyId.equals(batch.getCompanyId()))) {
            throw new ServiceException("快照批次不存在或无权访问");
        }
        return batch;
    }

    private static String normalizeDomain(String value) {
        String trimmed = ReportSnapshotSupport.trimToNull(value);
        if (trimmed != null && trimmed.length() > ReportSnapshotConstants.DOMAIN_MAX_LEN) {
            throw new ServiceException("快照域超长，最多 " + ReportSnapshotConstants.DOMAIN_MAX_LEN
                    + " 字符");
        }
        return trimmed;
    }

    private static String normalizePeriod(String value) {
        String trimmed = ReportSnapshotSupport.trimToNull(value);
        if (trimmed != null && trimmed.length() > ReportSnapshotConstants.PERIOD_MAX_LEN) {
            throw new ServiceException("统计期间超长，最多 "
                    + ReportSnapshotConstants.PERIOD_MAX_LEN + " 字符");
        }
        return trimmed;
    }

    private static ReportSnapshotBatchVO toVO(ReportSnapshotBatch batch) {
        ReportSnapshotBatchVO vo = new ReportSnapshotBatchVO();
        vo.setId(ValueFormats.id(batch.getId()));
        vo.setCompanyId(ValueFormats.id(batch.getCompanyId()));
        vo.setSnapshotNo(batch.getSnapshotNo());
        vo.setSnapshotDomain(batch.getSnapshotDomain());
        vo.setSnapshotType(batch.getSnapshotType());
        vo.setPeriodCode(batch.getPeriodCode());
        vo.setDataCutoffAt(ReportSnapshotSupport.dateTime(batch.getDataCutoffAt()));
        vo.setCurrencyView(batch.getCurrencyView());
        vo.setBaseCurrencyCode(batch.getBaseCurrencyCode());
        vo.setExchangeRateDate(ReportSnapshotSupport.date(batch.getExchangeRateDate()));
        vo.setSnapshotStatus(batch.getSnapshotStatus());
        vo.setRecordCount(batch.getRecordCount());
        vo.setErrorMessage(batch.getErrorMessage());
        vo.setGeneratedBy(ValueFormats.id(batch.getGeneratedBy()));
        vo.setGeneratedAt(ReportSnapshotSupport.dateTime(batch.getGeneratedAt()));
        vo.setCreatedAt(ReportSnapshotSupport.dateTime(batch.getCreatedAt()));
        return vo;
    }
}
