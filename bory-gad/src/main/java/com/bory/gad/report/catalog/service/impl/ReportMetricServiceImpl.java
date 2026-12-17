package com.bory.gad.report.catalog.service.impl;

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
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.domain.ReportMetric;
import com.bory.gad.report.catalog.dto.ReportMetricQuery;
import com.bory.gad.report.catalog.dto.ReportMetricStatusRequest;
import com.bory.gad.report.catalog.dto.ReportMetricUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.mapper.ReportMetricMapper;
import com.bory.gad.report.catalog.service.IReportMetricService;
import com.bory.gad.report.catalog.vo.ReportMetricVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表指标编排（gad_report_metric）。
 *
 * <p>metric_code 同公司范围唯一（company_id IS NULL 为集团指标，应用层 IS NULL 查重）；
 * metric_type 受控枚举；dataset_id 必填且存在同公司范围（集团公共数据集可供同公司使用，集团指标只能引用集团数据集）；
 * expression_config 必填合法 JSON 且拒绝分号/SQL 注释/明显 SQL 关键字；precision_scale 0~10；编辑版本 +1。
 */
@Service
public class ReportMetricServiceImpl implements IReportMetricService {

    private static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_METRIC;

    private final ReportMetricTxService txService;

    private final ReportMetricMapper metricMapper;

    private final ReportDatasetMapper datasetMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportMetricServiceImpl(ReportMetricTxService txService,
                                   ReportMetricMapper metricMapper,
                                   ReportDatasetMapper datasetMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.metricMapper = metricMapper;
        this.datasetMapper = datasetMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportMetricVO> page(ReportMetricQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportCatalogSupport.requireCompany(query.getCompanyId());
        String scopeType = ReportCatalogSupport.normalizeOptionalOrNull(query.getScopeType(),
                ReportCatalogConstants.SCOPE_TYPES, "指标归属范围");
        String metricDomain = ReportCatalogSupport.trimToNull(query.getMetricDomain());
        String metricType = ReportCatalogSupport.normalizeOptionalOrNull(query.getMetricType(),
                ReportCatalogConstants.METRIC_TYPES, "指标类型");
        ReportCatalogSupport.checkOptionalId(query.getDatasetId(), "数据集ID");
        String currencyMode = ReportCatalogSupport.normalizeOptionalOrNull(query.getCurrencyMode(),
                ReportCatalogConstants.CURRENCY_MODES, "币种模式");
        String status = ReportCatalogSupport.normalizeOptionalOrNull(query.getMetricStatus(),
                ReportCatalogConstants.BINARY_STATUSES, "指标状态");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        var wrapper = Wrappers.<ReportMetric>lambdaQuery()
                .and(w -> w.eq(ReportMetric::getCompanyId, companyId)
                        .or().isNull(ReportMetric::getCompanyId))
                .eq(metricDomain != null, ReportMetric::getMetricDomain, metricDomain)
                .eq(metricType != null, ReportMetric::getMetricType, metricType)
                .eq(query.getDatasetId() != null, ReportMetric::getDatasetId, query.getDatasetId())
                .eq(currencyMode != null, ReportMetric::getCurrencyMode, currencyMode)
                .eq(status != null, ReportMetric::getMetricStatus, status)
                .orderByDesc(ReportMetric::getUpdatedAt)
                .orderByDesc(ReportMetric::getId);
        if (ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
            wrapper.isNull(ReportMetric::getCompanyId);
        } else if (ReportCatalogConstants.SCOPE_COMPANY.equals(scopeType)) {
            wrapper.eq(ReportMetric::getCompanyId, companyId);
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportMetric::getMetricCode, keyword)
                    .or().like(ReportMetric::getMetricName, keyword));
        }
        Page<ReportMetric> page = new Page<>(pageNum, pageSize);
        IPage<ReportMetric> source = metricMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportMetricVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportMetric> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportMetricVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportCatalogSupport.requireCompany(companyId);
        Long metricId = ValueFormats.requireId(id, "指标ID");
        ReportMetric metric = metricMapper.selectById(metricId);
        if (metric == null) {
            throw new ServiceException("报表指标不存在或无权访问");
        }
        if (metric.getCompanyId() != null && !metric.getCompanyId().equals(resolvedCompanyId)) {
            throw new ServiceException("报表指标不存在或无权访问");
        }
        return toVO(metric);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportMetricUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "指标归属范围");
        Long companyId = resolveWriteCompany(scopeType, request.getCompanyId(), operator);
        Fields fields = normalizeFields(request);
        validateDataset(companyId, fields.datasetId);
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ReportCatalogConstants.ACTION_CREATE, scopeType, companyId,
                null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(fields.metricCode, companyId, null);
        ReportMetric metric = new ReportMetric();
        metric.setCompanyId(companyId);
        metric.setMetricCode(fields.metricCode);
        applyFields(metric, fields);
        metric.setMetricVersion(fields.metricVersion == null ? 1 : fields.metricVersion);
        metric.setMetricStatus(ReportCatalogConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(metric, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportMetricUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long metricId = ValueFormats.requireId(id, "指标ID");
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "指标归属范围");
        Long requestedCompanyId = ReportCatalogConstants.SCOPE_GROUP.equals(scopeType) ? null
                : ValueFormats.requireId(request.getCompanyId(), "公司ID");
        Fields fields = normalizeFields(request);
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ReportCatalogConstants.ACTION_UPDATE, scopeType,
                requestedCompanyId, metricId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportMetric current = metricMapper.selectById(metricId);
        if (current == null) {
            throw new ServiceException("报表指标不存在或无权访问");
        }
        if (current.getCompanyId() == null) {
            if (!ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
                throw new ServiceException("指标归属范围不允许修改");
            }
        } else {
            if (!current.getCompanyId().equals(requestedCompanyId)) {
                throw new ServiceException("报表指标不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        int currentVersion = current.getMetricVersion() == null ? 1 : current.getMetricVersion();
        if (fields.metricVersion != null && fields.metricVersion != currentVersion) {
            throw new ServiceException("指标版本已变化，请刷新后重试");
        }
        if (!fields.metricCode.equals(current.getMetricCode())) {
            throw new ServiceException("指标编码不允许修改");
        }
        validateDataset(current.getCompanyId(), fields.datasetId);
        requireCodeUnique(fields.metricCode, current.getCompanyId(), metricId);
        ReportMetric patch = new ReportMetric();
        applyFields(patch, fields);
        patch.setMetricVersion(currentVersion + 1);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportMetricStatusRequest request,
                             String rawKey) {
        ReportMetricStatusRequest req = request == null ? new ReportMetricStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long metricId = ValueFormats.requireId(id, "指标ID");
        Long resolvedCompanyId = ReportCatalogSupport.resolveCompany(companyId, req.getCompanyId());
        String target = ReportCatalogSupport.normalizeRequired(
                ReportCatalogSupport.firstNonBlank(req.getTargetStatus(), req.getStatus()),
                ReportCatalogConstants.BINARY_STATUSES, "目标状态");
        String reason = ReportCatalogSupport.trimToNull(
                ReportCatalogSupport.firstNonBlank(req.getChangeReason(), req.getReason()));
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_STATUS, ReportCatalogSupport.str(resolvedCompanyId),
                ReportCatalogSupport.str(metricId), target, ReportCatalogSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportMetric current = metricMapper.selectById(metricId);
        if (current == null) {
            throw new ServiceException("报表指标不存在或无权访问");
        }
        if (current.getCompanyId() != null) {
            Long scopeCompanyId = ReportCatalogSupport.requireCompany(resolvedCompanyId);
            if (!current.getCompanyId().equals(scopeCompanyId)) {
                throw new ServiceException("报表指标不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), scopeCompanyId);
        }
        if (!ReportCatalogConstants.BINARY_STATUSES.contains(current.getMetricStatus())) {
            throw new ServiceException("报表指标当前状态异常");
        }
        if (target.equals(current.getMetricStatus())) {
            throw new ServiceException("报表指标当前已处于 " + target + " 状态，无需重复操作");
        }
        txService.transition(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Long resolveWriteCompany(String scopeType, Long requestCompanyId,
                                     OperatorContext operator) {
        if (ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
            return null;
        }
        Long companyId = ValueFormats.requireId(requestCompanyId, "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        return companyId;
    }

    private void validateDataset(Long companyId, Long datasetId) {
        ReportDataset dataset = datasetMapper.selectById(datasetId);
        if (dataset == null) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        if (dataset.getCompanyId() != null && !dataset.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
    }

    private void requireCodeUnique(String metricCode, Long companyId, Long excludeId) {
        var wrapper = Wrappers.<ReportMetric>lambdaQuery()
                .eq(ReportMetric::getMetricCode, metricCode);
        if (companyId == null) {
            wrapper.isNull(ReportMetric::getCompanyId);
        } else {
            wrapper.eq(ReportMetric::getCompanyId, companyId);
        }
        if (excludeId != null) {
            wrapper.ne(ReportMetric::getId, excludeId);
        }
        Long count = metricMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("指标编码已存在");
        }
    }

    private static Fields normalizeFields(ReportMetricUpsertRequest request) {
        Fields fields = new Fields();
        fields.metricCode = ValueFormats.requireText(request.getMetricCode(), "指标编码",
                ReportCatalogSupport.CODE_MAX_LEN);
        fields.metricName = ValueFormats.requireText(request.getMetricName(), "指标名称",
                ReportCatalogSupport.NAME_MAX_LEN);
        fields.metricDomain = ValueFormats.requireText(request.getMetricDomain(), "指标业务域",
                ReportCatalogSupport.DOMAIN_MAX_LEN);
        fields.metricType = ReportCatalogSupport.normalizeRequired(request.getMetricType(),
                ReportCatalogConstants.METRIC_TYPES, "指标类型");
        fields.datasetId = ValueFormats.requireId(request.getDatasetId(), "数据集ID");
        fields.expressionConfig = ReportCatalogSupport.normalizeExpressionConfig(
                request.getExpressionConfig());
        fields.unitName = ValueFormats.trimToNull(request.getUnitName(),
                ReportCatalogSupport.UNIT_NAME_MAX_LEN, "指标单位");
        fields.precisionScale = ReportCatalogSupport.precisionScale(request.getPrecisionScale());
        fields.currencyMode = ReportCatalogSupport.normalizeOptionalOrNull(
                request.getCurrencyMode(), ReportCatalogConstants.CURRENCY_MODES, "币种模式");
        fields.metricDescription = ValueFormats.trimToNull(request.getMetricDescription(),
                ReportCatalogSupport.REMARK_MAX_LEN, "指标说明");
        if (request.getMetricVersion() != null) {
            fields.metricVersion = ReportCatalogSupport.positiveVersion(request.getMetricVersion(), 1,
                    "指标版本");
        }
        return fields;
    }

    private static void applyFields(ReportMetric metric, Fields fields) {
        metric.setMetricName(fields.metricName);
        metric.setMetricDomain(fields.metricDomain);
        metric.setMetricType(fields.metricType);
        metric.setDatasetId(fields.datasetId);
        metric.setExpressionConfig(fields.expressionConfig);
        metric.setUnitName(fields.unitName);
        metric.setPrecisionScale(fields.precisionScale);
        metric.setCurrencyMode(fields.currencyMode);
        metric.setMetricDescription(fields.metricDescription);
    }

    private static String fingerprint(String action, String scopeType, Long companyId,
                                      Long metricId, Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, scopeType,
                ReportCatalogSupport.str(companyId), ReportCatalogSupport.str(metricId),
                fields.metricCode, fields.metricName, fields.metricDomain, fields.metricType,
                ReportCatalogSupport.str(fields.datasetId),
                ReportCatalogSupport.str(fields.expressionConfig),
                ReportCatalogSupport.str(fields.unitName),
                ReportCatalogSupport.str(fields.precisionScale),
                ReportCatalogSupport.str(fields.currencyMode),
                ReportCatalogSupport.str(fields.metricDescription),
                ReportCatalogSupport.str(fields.metricVersion),
                ReportCatalogSupport.str(reason)));
    }

    private ReportMetricVO toVO(ReportMetric metric) {
        ReportMetricVO vo = new ReportMetricVO();
        vo.setId(ValueFormats.id(metric.getId()));
        vo.setCompanyId(ValueFormats.id(metric.getCompanyId()));
        vo.setScopeType(metric.getCompanyId() == null
                ? ReportCatalogConstants.SCOPE_GROUP : ReportCatalogConstants.SCOPE_COMPANY);
        vo.setMetricCode(metric.getMetricCode());
        vo.setMetricName(metric.getMetricName());
        vo.setMetricDomain(metric.getMetricDomain());
        vo.setMetricType(metric.getMetricType());
        vo.setDatasetId(ValueFormats.id(metric.getDatasetId()));
        vo.setExpressionConfig(metric.getExpressionConfig());
        vo.setUnitName(metric.getUnitName());
        vo.setPrecisionScale(metric.getPrecisionScale());
        vo.setCurrencyMode(metric.getCurrencyMode());
        vo.setMetricDescription(metric.getMetricDescription());
        vo.setMetricVersion(metric.getMetricVersion());
        vo.setMetricStatus(metric.getMetricStatus());
        vo.setCreatedBy(ValueFormats.id(metric.getCreatedBy()));
        vo.setCreatedAt(ReportCatalogSupport.dateTime(metric.getCreatedAt()));
        vo.setUpdatedAt(ReportCatalogSupport.dateTime(metric.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String metricCode;
        private String metricName;
        private String metricDomain;
        private String metricType;
        private Long datasetId;
        private String expressionConfig;
        private String unitName;
        private Integer precisionScale;
        private String currencyMode;
        private String metricDescription;
        private Integer metricVersion;
    }
}
