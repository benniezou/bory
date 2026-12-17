package com.bory.gad.report.run.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.dto.ReportRunActionRequest;
import com.bory.gad.report.run.dto.ReportRunCreateRequest;
import com.bory.gad.report.run.dto.ReportRunQuery;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.run.service.IReportRunService;
import com.bory.gad.report.run.vo.ReportRunVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表运行记录编排（gad_report_run）：
 * run_no 由系统统一发号（拒绝手工填写）；报表定义须存在且同公司范围，已归档不可运行；
 * report_version 快照当前定义版本；币种口径明确标记：ORIGINAL 禁止携带本位币/汇率日期，
 * BASE 必填 3 位大写本位币，MIXED 另须汇率日期；执行人固定为当前操作人；
 * 状态机 PENDING→RUNNING→SUCCESS/FAILED/CANCELLED，PENDING→CANCELLED，终态不可再流转。
 */
@Service
public class ReportRunServiceImpl implements IReportRunService {

    private static final String BIZ = ReportRunConstants.BIZ_RUN;

    private final ReportRunTxService txService;

    private final ReportRunMapper runMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportRunServiceImpl(ReportRunTxService txService,
                                ReportRunMapper runMapper,
                                ReportDefinitionMapper definitionMapper,
                                IdempotencyGuard idempotencyGuard,
                                CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.runMapper = runMapper;
        this.definitionMapper = definitionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportRunVO> page(ReportRunQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportRunSupport.requireCompany(query.getCompanyId());
        ReportRunSupport.checkOptionalId(query.getReportId(), "报表ID");
        ReportRunSupport.checkOptionalId(query.getExecutedBy(), "执行人ID");
        String executionType = ReportRunSupport.normalizeOptionalOrNull(query.getExecutionType(),
                ReportRunConstants.EXECUTION_TYPES, "执行方式");
        String executionStatus = ReportRunSupport.normalizeOptionalOrNull(
                query.getExecutionStatus(), ReportRunConstants.RUN_STATUSES, "执行状态");
        long pageNum = ReportRunSupport.pageNum(query.getPageNum());
        long pageSize = ReportRunSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportRun>lambdaQuery()
                .eq(ReportRun::getCompanyId, companyId)
                .eq(query.getReportId() != null, ReportRun::getReportId, query.getReportId())
                .eq(query.getExecutedBy() != null, ReportRun::getExecutedBy,
                        query.getExecutedBy())
                .eq(executionType != null, ReportRun::getExecutionType, executionType)
                .eq(executionStatus != null, ReportRun::getExecutionStatus, executionStatus)
                .orderByDesc(ReportRun::getCreatedAt)
                .orderByDesc(ReportRun::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.like(ReportRun::getRunNo, keyword);
        }
        Page<ReportRun> page = new Page<>(pageNum, pageSize);
        IPage<ReportRun> source = runMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportRunVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportRun> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(ReportRunServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportRunVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportRunSupport.requireCompany(companyId);
        Long runId = ValueFormats.requireId(id, "报表运行ID");
        return toVO(requireAccessible(resolvedCompanyId, runId));
    }

    // ------------------------------------------------------------ 创建

    @Override
    public String create(ReportRunCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (StringUtils.hasText(request.getRunNo())) {
            throw new ServiceException("运行编号由系统生成，不允许手工填写");
        }
        Long reportId = ValueFormats.requireId(request.getReportId(), "报表ID");
        ReportDefinition definition = requireRunableReport(companyId, reportId);
        int currentVersion = definition.getVersion() == null ? 1 : definition.getVersion();
        if (request.getReportVersion() != null && request.getReportVersion() != currentVersion) {
            throw new ServiceException("报表版本与当前定义版本不一致，请刷新后重试");
        }
        Long datasetId = resolveDatasetId(request.getDatasetId(), definition.getDatasetId());
        String executionType = ReportRunSupport.normalizeRequired(request.getExecutionType(),
                ReportRunConstants.EXECUTION_TYPES, "执行方式");
        String queryParameters = ReportRunSupport.normalizeJsonOrNull(
                request.getQueryParameters(), ReportRunConstants.JSON_MAX_LEN, "查询参数快照");
        String dataScopeSnapshot = ReportRunSupport.normalizeJsonOrNull(
                request.getDataScopeSnapshot(), ReportRunConstants.JSON_MAX_LEN, "数据权限范围快照");
        String currencyView = ReportRunSupport.normalizeOptionalOrNull(request.getCurrencyView(),
                ReportRunConstants.CURRENCY_VIEWS, "币种视图");
        if (currencyView == null) {
            currencyView = ReportRunConstants.CURRENCY_VIEW_ORIGINAL;
        }
        String baseCurrencyCode = ReportRunSupport.upperOrNull(request.getBaseCurrencyCode());
        LocalDate exchangeRateDate = request.getExchangeRateDate();
        if (ReportRunConstants.CURRENCY_VIEW_ORIGINAL.equals(currencyView)) {
            if (baseCurrencyCode != null || exchangeRateDate != null) {
                throw new ServiceException("原始币种视图(ORIGINAL)不允许填写本位币与汇率日期");
            }
        } else if (ReportRunConstants.CURRENCY_VIEW_BASE.equals(currencyView)) {
            baseCurrencyCode = ReportRunSupport.requireCurrencyCode(baseCurrencyCode);
        } else {
            baseCurrencyCode = ReportRunSupport.requireCurrencyCode(baseCurrencyCode);
            if (exchangeRateDate == null) {
                throw new ServiceException("混合币种视图(MIXED)必须填写汇率日期");
            }
        }
        Long executedBy = request.getExecutedBy() == null ? operator.getOperatorId()
                : request.getExecutedBy();
        if (!operator.getOperatorId().equals(executedBy)) {
            throw new ServiceException("执行人必须为当前操作人");
        }
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportRunConstants.DEFAULT_RUN_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_CREATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(reportId), String.valueOf(currentVersion),
                ReportRunSupport.str(datasetId), executionType, ReportRunSupport.str(queryParameters),
                ReportRunSupport.str(dataScopeSnapshot), currencyView,
                ReportRunSupport.str(baseCurrencyCode), ReportRunSupport.str(exchangeRateDate),
                ReportRunSupport.str(executedBy), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportRun run = new ReportRun();
        run.setCompanyId(companyId);
        run.setReportId(reportId);
        run.setReportVersion(currentVersion);
        run.setDatasetId(datasetId);
        run.setExecutionType(executionType);
        run.setQueryParameters(queryParameters);
        run.setDataScopeSnapshot(dataScopeSnapshot);
        run.setCurrencyView(currencyView);
        run.setBaseCurrencyCode(baseCurrencyCode);
        run.setExchangeRateDate(exchangeRateDate);
        run.setExecutedBy(executedBy);
        return String.valueOf(txService.create(run, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void start(Long companyId, Long id, ReportRunActionRequest request, String rawKey) {
        ReportRunActionRequest req = request == null ? new ReportRunActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long runId = ValueFormats.requireId(id, "报表运行ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_RUN_START_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_START, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(runId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportRun current = requireAccessible(resolvedCompanyId, runId);
        if (!ReportRunConstants.RUN_STATUS_PENDING.equals(current.getExecutionStatus())) {
            throw new ServiceException("仅待执行(PENDING)的报表运行可开始，当前状态："
                    + current.getExecutionStatus());
        }
        txService.start(current, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, ReportRunActionRequest request, String rawKey) {
        ReportRunActionRequest req = request == null ? new ReportRunActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long runId = ValueFormats.requireId(id, "报表运行ID");
        long resultCount = ReportRunSupport.nonNegativeLong(req.getResultCount(), 0L, "结果行数");
        long durationMs = ReportRunSupport.nonNegativeLong(req.getExecutionDurationMs(), 0L,
                "执行耗时");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_RUN_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_COMPLETE, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(runId), String.valueOf(resultCount),
                String.valueOf(durationMs), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportRun current = requireAccessible(resolvedCompanyId, runId);
        if (!ReportRunConstants.RUN_STATUS_RUNNING.equals(current.getExecutionStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的报表运行可完成，当前状态："
                    + current.getExecutionStatus());
        }
        txService.complete(current, resultCount, durationMs, reason, operator, key, fingerprint);
    }

    @Override
    public void fail(Long companyId, Long id, ReportRunActionRequest request, String rawKey) {
        ReportRunActionRequest req = request == null ? new ReportRunActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long runId = ValueFormats.requireId(id, "报表运行ID");
        String errorMessage = ValueFormats.requireText(req.getErrorMessage(), "失败原因",
                ReportRunConstants.ERROR_MESSAGE_MAX_LEN);
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_RUN_FAIL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_FAIL, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(runId), errorMessage, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportRun current = requireAccessible(resolvedCompanyId, runId);
        if (!ReportRunConstants.RUN_STATUS_RUNNING.equals(current.getExecutionStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的报表运行可标记失败，当前状态："
                    + current.getExecutionStatus());
        }
        txService.fail(current, errorMessage, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ReportRunActionRequest request, String rawKey) {
        ReportRunActionRequest req = request == null ? new ReportRunActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long runId = ValueFormats.requireId(id, "报表运行ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_RUN_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_CANCEL, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(runId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportRun current = requireAccessible(resolvedCompanyId, runId);
        if (!ReportRunConstants.canRunTransit(current.getExecutionStatus(),
                ReportRunConstants.RUN_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态 " + current.getExecutionStatus()
                    + " 不允许取消报表运行");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Long resolveWritableCompany(Long pathCompanyId, Long bodyCompanyId,
                                        OperatorContext operator) {
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(pathCompanyId, bodyCompanyId));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        return resolvedCompanyId;
    }

    private ReportRun requireAccessible(Long companyId, Long runId) {
        ReportRun run = runMapper.selectById(runId);
        if (run == null || companyId == null || !companyId.equals(run.getCompanyId())) {
            throw new ServiceException("报表运行记录不存在或无权访问");
        }
        return run;
    }

    private ReportDefinition requireRunableReport(Long companyId, Long reportId) {
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null && !definition.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (ReportCatalogConstants.STATUS_ARCHIVED.equals(definition.getReportStatus())) {
            throw new ServiceException("已归档(ARCHIVED)的报表不允许运行");
        }
        return definition;
    }

    private static Long resolveDatasetId(Long requestedDatasetId, Long definitionDatasetId) {
        ReportRunSupport.checkOptionalId(requestedDatasetId, "数据集ID");
        if (requestedDatasetId == null) {
            return definitionDatasetId;
        }
        if (definitionDatasetId != null && !definitionDatasetId.equals(requestedDatasetId)) {
            throw new ServiceException("数据集ID与报表定义不一致");
        }
        return requestedDatasetId;
    }

    private static ReportRunVO toVO(ReportRun run) {
        ReportRunVO vo = new ReportRunVO();
        vo.setId(ValueFormats.id(run.getId()));
        vo.setCompanyId(ValueFormats.id(run.getCompanyId()));
        vo.setRunNo(run.getRunNo());
        vo.setReportId(ValueFormats.id(run.getReportId()));
        vo.setReportVersion(run.getReportVersion());
        vo.setDatasetId(ValueFormats.id(run.getDatasetId()));
        vo.setExecutionType(run.getExecutionType());
        vo.setQueryParameters(run.getQueryParameters());
        vo.setDataScopeSnapshot(run.getDataScopeSnapshot());
        vo.setCurrencyView(run.getCurrencyView());
        vo.setBaseCurrencyCode(run.getBaseCurrencyCode());
        vo.setExchangeRateDate(run.getExchangeRateDate() == null ? null
                : run.getExchangeRateDate().toString());
        vo.setExecutionStatus(run.getExecutionStatus());
        vo.setResultCount(run.getResultCount());
        vo.setExecutionDurationMs(run.getExecutionDurationMs());
        vo.setErrorMessage(run.getErrorMessage());
        vo.setExecutedBy(ValueFormats.id(run.getExecutedBy()));
        vo.setStartedAt(ReportRunSupport.dateTime(run.getStartedAt()));
        vo.setCompletedAt(ReportRunSupport.dateTime(run.getCompletedAt()));
        vo.setCreatedAt(ReportRunSupport.dateTime(run.getCreatedAt()));
        return vo;
    }
}
