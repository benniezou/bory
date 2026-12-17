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
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchQuery;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryBatchMapper;
import com.bory.gad.report.snapshot.service.IReportGroupSummaryBatchService;
import com.bory.gad.report.snapshot.vo.ReportGroupSummaryBatchVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 集团报表汇总批次编排（gad_report_group_summary_batch）：
 * summary_no 系统发号（拒绝手工填写）；表无 company_id（集团级），报表定义须存在且为可写范围；
 * 口径明确标记：summary_mode（ORIGINAL_CURRENCY 按币种分列 / BASE_CURRENCY 折算并保存本位币+汇率日期），
 * BASE_CURRENCY 必填 3 位大写本位币与汇率日期，ORIGINAL_CURRENCY 清空本位币字段；
 * generated_by 缺省当前操作人且填写必须一致；状态机 GENERATING→SUCCESS/FAILED，无修改/删除接口。
 */
@Service
public class ReportGroupSummaryBatchServiceImpl implements IReportGroupSummaryBatchService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_GROUP_SUMMARY_BATCH;

    private final ReportGroupSummaryBatchTxService txService;

    private final ReportGroupSummaryBatchMapper batchMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportGroupSummaryBatchServiceImpl(ReportGroupSummaryBatchTxService txService,
                                              ReportGroupSummaryBatchMapper batchMapper,
                                              ReportDefinitionMapper definitionMapper,
                                              IdempotencyGuard idempotencyGuard,
                                              CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.batchMapper = batchMapper;
        this.definitionMapper = definitionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportGroupSummaryBatchVO> page(ReportGroupSummaryBatchQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        ReportSnapshotSupport.checkOptionalId(query.getReportId(), "报表ID");
        String periodCode = ReportSnapshotSupport.trimToNull(query.getPeriodCode());
        if (periodCode != null && periodCode.length() > ReportSnapshotConstants.PERIOD_MAX_LEN) {
            throw new ServiceException("统计期间超长，最多 "
                    + ReportSnapshotConstants.PERIOD_MAX_LEN + " 字符");
        }
        String summaryMode = ReportSnapshotSupport.normalizeOptionalOrNull(query.getSummaryMode(),
                ReportSnapshotConstants.SUMMARY_MODES, "汇总模式");
        String summaryStatus = ReportSnapshotSupport.normalizeOptionalOrNull(
                query.getSummaryStatus(), ReportSnapshotConstants.SUMMARY_STATUSES, "汇总状态");
        long pageNum = ReportSnapshotSupport.pageNum(query.getPageNum());
        long pageSize = ReportSnapshotSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportGroupSummaryBatch>lambdaQuery()
                .eq(query.getReportId() != null, ReportGroupSummaryBatch::getReportId,
                        query.getReportId())
                .eq(periodCode != null, ReportGroupSummaryBatch::getPeriodCode, periodCode)
                .eq(summaryMode != null, ReportGroupSummaryBatch::getSummaryMode, summaryMode)
                .eq(summaryStatus != null, ReportGroupSummaryBatch::getSummaryStatus,
                        summaryStatus)
                .orderByDesc(ReportGroupSummaryBatch::getCreatedAt)
                .orderByDesc(ReportGroupSummaryBatch::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(ReportGroupSummaryBatch::getSummaryNo, query.getKeyword().trim());
        }
        Page<ReportGroupSummaryBatch> page = new Page<>(pageNum, pageSize);
        IPage<ReportGroupSummaryBatch> source = batchMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportGroupSummaryBatchVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportGroupSummaryBatch> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportGroupSummaryBatchServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportGroupSummaryBatchVO detail(Long id) {
        Long batchId = ValueFormats.requireId(id, "集团汇总批次ID");
        ReportGroupSummaryBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new ServiceException("集团汇总批次不存在或无权访问");
        }
        return toVO(batch);
    }

    // ------------------------------------------------------------ 创建

    @Override
    public String create(ReportGroupSummaryBatchCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long reportId = ValueFormats.requireId(request.getReportId(), "报表ID");
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(),
                    definition.getCompanyId());
        }
        String periodCode = ReportSnapshotSupport.trimToNull(request.getPeriodCode());
        if (periodCode == null) {
            throw new ServiceException("统计期间不能为空");
        }
        if (periodCode.length() > ReportSnapshotConstants.PERIOD_MAX_LEN) {
            throw new ServiceException("统计期间超长，最多 "
                    + ReportSnapshotConstants.PERIOD_MAX_LEN + " 字符");
        }
        String summaryMode = ReportSnapshotSupport.normalizeRequired(request.getSummaryMode(),
                ReportSnapshotConstants.SUMMARY_MODES, "汇总模式");
        String baseCurrencyCode;
        LocalDate exchangeRateDate;
        if (ReportSnapshotConstants.SUMMARY_MODE_BASE_CURRENCY.equals(summaryMode)) {
            baseCurrencyCode = ReportSnapshotSupport.requireCurrencyCode(
                    request.getBaseCurrencyCode(), "本位币");
            if (request.getExchangeRateDate() == null) {
                throw new ServiceException("本位币汇总模式(BASE_CURRENCY)必须填写汇率日期");
            }
            exchangeRateDate = request.getExchangeRateDate();
        } else {
            baseCurrencyCode = null;
            exchangeRateDate = null;
        }
        int companyCount = ReportSnapshotSupport.nonNegativeInt(request.getCompanyCount(), 0,
                "公司数量");
        Long generatedBy = request.getGeneratedBy() == null ? operator.getOperatorId()
                : request.getGeneratedBy();
        if (!operator.getOperatorId().equals(generatedBy)) {
            throw new ServiceException("生成人必须为当前操作人");
        }
        String reason = ReportSnapshotSupport.reasonOrDefault(request.getReason(),
                ReportSnapshotConstants.DEFAULT_GROUP_SUMMARY_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_CREATE, ReportSnapshotSupport.str(reportId),
                periodCode, summaryMode, ReportSnapshotSupport.str(baseCurrencyCode),
                ReportSnapshotSupport.str(exchangeRateDate), String.valueOf(companyCount),
                ReportSnapshotSupport.str(generatedBy), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportGroupSummaryBatch batch = new ReportGroupSummaryBatch();
        batch.setReportId(reportId);
        batch.setPeriodCode(periodCode);
        batch.setSummaryMode(summaryMode);
        batch.setBaseCurrencyCode(baseCurrencyCode);
        batch.setExchangeRateDate(exchangeRateDate);
        batch.setCompanyCount(companyCount);
        batch.setGeneratedBy(generatedBy);
        return String.valueOf(txService.create(batch, definition.getCompanyId(), reason, operator,
                key, fingerprint));
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void complete(Long id, ReportGroupSummaryBatchActionRequest request, String rawKey) {
        ReportGroupSummaryBatchActionRequest req = request == null
                ? new ReportGroupSummaryBatchActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long batchId = ValueFormats.requireId(id, "集团汇总批次ID");
        Integer companyCount = req.getCompanyCount() == null ? null
                : ReportSnapshotSupport.nonNegativeInt(req.getCompanyCount(), 0, "公司数量");
        String reason = ReportSnapshotSupport.reasonOrDefault(req.getReason(),
                ReportSnapshotConstants.DEFAULT_GROUP_SUMMARY_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_COMPLETE, ReportSnapshotSupport.str(batchId),
                ReportSnapshotSupport.str(companyCount), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportGroupSummaryBatch current = requireAccessible(batchId);
        if (!ReportSnapshotConstants.SUMMARY_STATUS_GENERATING.equals(
                current.getSummaryStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的集团汇总批次可完成，当前状态："
                    + current.getSummaryStatus());
        }
        Long auditCompanyId = resolveAuditCompanyId(current.getReportId());
        txService.complete(current, auditCompanyId, companyCount, reason, operator, key,
                fingerprint);
    }

    @Override
    public void fail(Long id, ReportGroupSummaryBatchActionRequest request, String rawKey) {
        ReportGroupSummaryBatchActionRequest req = request == null
                ? new ReportGroupSummaryBatchActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long batchId = ValueFormats.requireId(id, "集团汇总批次ID");
        String reason = ReportSnapshotSupport.reasonOrDefault(req.getReason(),
                ReportSnapshotConstants.DEFAULT_GROUP_SUMMARY_FAIL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_FAIL, ReportSnapshotSupport.str(batchId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportGroupSummaryBatch current = requireAccessible(batchId);
        if (!ReportSnapshotConstants.SUMMARY_STATUS_GENERATING.equals(
                current.getSummaryStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的集团汇总批次可标记失败，当前状态："
                    + current.getSummaryStatus());
        }
        Long auditCompanyId = resolveAuditCompanyId(current.getReportId());
        txService.fail(current, auditCompanyId, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ReportGroupSummaryBatch requireAccessible(Long batchId) {
        ReportGroupSummaryBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new ServiceException("集团汇总批次不存在或无权访问");
        }
        return batch;
    }

    private Long resolveAuditCompanyId(Long reportId) {
        if (reportId == null) {
            return null;
        }
        ReportDefinition definition = definitionMapper.selectById(reportId);
        return definition == null ? null : definition.getCompanyId();
    }

    private static ReportGroupSummaryBatchVO toVO(ReportGroupSummaryBatch batch) {
        ReportGroupSummaryBatchVO vo = new ReportGroupSummaryBatchVO();
        vo.setId(ValueFormats.id(batch.getId()));
        vo.setSummaryNo(batch.getSummaryNo());
        vo.setReportId(ValueFormats.id(batch.getReportId()));
        vo.setPeriodCode(batch.getPeriodCode());
        vo.setSummaryMode(batch.getSummaryMode());
        vo.setBaseCurrencyCode(batch.getBaseCurrencyCode());
        vo.setExchangeRateDate(ReportSnapshotSupport.date(batch.getExchangeRateDate()));
        vo.setCompanyCount(batch.getCompanyCount());
        vo.setSummaryStatus(batch.getSummaryStatus());
        vo.setGeneratedBy(ValueFormats.id(batch.getGeneratedBy()));
        vo.setGeneratedAt(ReportSnapshotSupport.dateTime(batch.getGeneratedAt()));
        vo.setCreatedAt(ReportSnapshotSupport.dateTime(batch.getCreatedAt()));
        return vo;
    }
}
