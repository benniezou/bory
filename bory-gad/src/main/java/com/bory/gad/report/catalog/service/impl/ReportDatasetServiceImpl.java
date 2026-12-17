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
import com.bory.gad.report.catalog.dto.ReportDatasetQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.service.IReportDatasetService;
import com.bory.gad.report.catalog.vo.ReportDatasetVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表数据集编排（gad_report_dataset）。
 *
 * <p>数据集编码同公司范围唯一（company_id IS NULL 为集团公共，应用层 IS NULL 查重）；
 * query_template 仅允许受控查询模板标识，禁止用户提交原始 SQL；field_config 必填且为合法非空 JSON 对象/数组；
 * dataset_version 正整数默认 1，仅 DRAFT 可编辑且编辑版本 +1；状态 DRAFT→ACTIVE/INACTIVE、ACTIVE↔INACTIVE。
 */
@Service
public class ReportDatasetServiceImpl implements IReportDatasetService {

    private static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_DATASET;

    private final ReportDatasetTxService txService;

    private final ReportDatasetMapper datasetMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportDatasetServiceImpl(ReportDatasetTxService txService,
                                    ReportDatasetMapper datasetMapper,
                                    IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.datasetMapper = datasetMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportDatasetVO> page(ReportDatasetQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportCatalogSupport.requireCompany(query.getCompanyId());
        String scopeType = ReportCatalogSupport.normalizeOptionalOrNull(query.getScopeType(),
                ReportCatalogConstants.SCOPE_TYPES, "数据集归属范围");
        String sourceDomain = ReportCatalogSupport.trimToNull(query.getSourceDomain());
        String datasetType = ReportCatalogSupport.normalizeOptionalOrNull(query.getDatasetType(),
                ReportCatalogConstants.DATASET_TYPES, "数据集类型");
        String refreshMode = ReportCatalogSupport.normalizeOptionalOrNull(query.getRefreshMode(),
                ReportCatalogConstants.REFRESH_MODES, "刷新模式");
        String status = ReportCatalogSupport.normalizeOptionalOrNull(query.getDatasetStatus(),
                ReportCatalogConstants.DATASET_STATUSES, "数据集状态");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        var wrapper = Wrappers.<ReportDataset>lambdaQuery()
                .and(w -> w.eq(ReportDataset::getCompanyId, companyId)
                        .or().isNull(ReportDataset::getCompanyId))
                .eq(sourceDomain != null, ReportDataset::getSourceDomain, sourceDomain)
                .eq(datasetType != null, ReportDataset::getDatasetType, datasetType)
                .eq(refreshMode != null, ReportDataset::getRefreshMode, refreshMode)
                .eq(status != null, ReportDataset::getDatasetStatus, status)
                .orderByDesc(ReportDataset::getUpdatedAt)
                .orderByDesc(ReportDataset::getId);
        if (ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
            wrapper.isNull(ReportDataset::getCompanyId);
        } else if (ReportCatalogConstants.SCOPE_COMPANY.equals(scopeType)) {
            wrapper.eq(ReportDataset::getCompanyId, companyId);
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportDataset::getDatasetCode, keyword)
                    .or().like(ReportDataset::getDatasetName, keyword));
        }
        Page<ReportDataset> page = new Page<>(pageNum, pageSize);
        IPage<ReportDataset> source = datasetMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportDatasetVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportDataset> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportDatasetVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportCatalogSupport.requireCompany(companyId);
        Long datasetId = ValueFormats.requireId(id, "数据集ID");
        ReportDataset dataset = datasetMapper.selectById(datasetId);
        if (dataset == null) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        if (dataset.getCompanyId() != null && !dataset.getCompanyId().equals(resolvedCompanyId)) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        return toVO(dataset);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportDatasetUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "数据集归属范围");
        Long companyId = resolveWriteCompany(scopeType, request.getCompanyId(), operator);
        Fields fields = normalizeFields(request);
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ReportCatalogConstants.ACTION_CREATE, scopeType, companyId,
                null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(fields.datasetCode, companyId, null);
        ReportDataset dataset = new ReportDataset();
        dataset.setCompanyId(companyId);
        dataset.setDatasetCode(fields.datasetCode);
        applyFields(dataset, fields);
        dataset.setDatasetVersion(1);
        dataset.setDatasetStatus(ReportCatalogConstants.STATUS_DRAFT);
        return String.valueOf(txService.create(dataset, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportDatasetUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long datasetId = ValueFormats.requireId(id, "数据集ID");
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "数据集归属范围");
        Long requestedCompanyId = ReportCatalogConstants.SCOPE_GROUP.equals(scopeType) ? null
                : ValueFormats.requireId(request.getCompanyId(), "公司ID");
        Fields fields = normalizeFields(request);
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ReportCatalogConstants.ACTION_UPDATE, scopeType,
                requestedCompanyId, datasetId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportDataset current = datasetMapper.selectById(datasetId);
        if (current == null) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        if (current.getCompanyId() == null) {
            if (!ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
                throw new ServiceException("数据集归属范围不允许修改");
            }
        } else {
            if (!current.getCompanyId().equals(requestedCompanyId)) {
                throw new ServiceException("报表数据集不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        if (!ReportCatalogConstants.STATUS_DRAFT.equals(current.getDatasetStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的报表数据集可修改，当前状态："
                    + current.getDatasetStatus());
        }
        if (!fields.datasetCode.equals(current.getDatasetCode())) {
            throw new ServiceException("数据集编码不允许修改");
        }
        requireCodeUnique(fields.datasetCode, current.getCompanyId(), datasetId);
        int currentVersion = current.getDatasetVersion() == null ? 1 : current.getDatasetVersion();
        ReportDataset patch = new ReportDataset();
        applyFields(patch, fields);
        patch.setDatasetVersion(currentVersion + 1);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportDatasetStatusRequest request,
                             String rawKey) {
        ReportDatasetStatusRequest req = request == null ? new ReportDatasetStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long datasetId = ValueFormats.requireId(id, "数据集ID");
        Long resolvedCompanyId = ReportCatalogSupport.resolveCompany(companyId, req.getCompanyId());
        String target = ReportCatalogSupport.normalizeRequired(
                ReportCatalogSupport.firstNonBlank(req.getTargetStatus(), req.getStatus()),
                ReportCatalogConstants.BINARY_STATUSES, "目标状态");
        String reason = ReportCatalogSupport.trimToNull(
                ReportCatalogSupport.firstNonBlank(req.getChangeReason(), req.getReason()));
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_STATUS, ReportCatalogSupport.str(resolvedCompanyId),
                ReportCatalogSupport.str(datasetId), target, ReportCatalogSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportDataset current = datasetMapper.selectById(datasetId);
        if (current == null) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        if (current.getCompanyId() != null) {
            Long scopeCompanyId = ReportCatalogSupport.requireCompany(resolvedCompanyId);
            if (!current.getCompanyId().equals(scopeCompanyId)) {
                throw new ServiceException("报表数据集不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), scopeCompanyId);
        }
        if (!ReportCatalogConstants.DATASET_STATUSES.contains(current.getDatasetStatus())) {
            throw new ServiceException("报表数据集当前状态异常");
        }
        if (target.equals(current.getDatasetStatus())) {
            throw new ServiceException("报表数据集当前已处于 " + target + " 状态，无需重复操作");
        }
        if (!canTransit(current.getDatasetStatus(), target)) {
            throw new ServiceException("报表数据集状态不允许从 " + current.getDatasetStatus()
                    + " 变更为 " + target);
        }
        txService.transition(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private static boolean canTransit(String from, String to) {
        if (ReportCatalogConstants.STATUS_DRAFT.equals(from)) {
            return ReportCatalogConstants.STATUS_ACTIVE.equals(to)
                    || ReportCatalogConstants.STATUS_INACTIVE.equals(to);
        }
        if (ReportCatalogConstants.STATUS_ACTIVE.equals(from)) {
            return ReportCatalogConstants.STATUS_INACTIVE.equals(to);
        }
        if (ReportCatalogConstants.STATUS_INACTIVE.equals(from)) {
            return ReportCatalogConstants.STATUS_ACTIVE.equals(to);
        }
        return false;
    }

    private Long resolveWriteCompany(String scopeType, Long requestCompanyId,
                                     OperatorContext operator) {
        if (ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
            return null;
        }
        Long companyId = ValueFormats.requireId(requestCompanyId, "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        return companyId;
    }

    private void requireCodeUnique(String code, Long companyId, Long excludeId) {
        var wrapper = Wrappers.<ReportDataset>lambdaQuery()
                .eq(ReportDataset::getDatasetCode, code);
        if (companyId == null) {
            wrapper.isNull(ReportDataset::getCompanyId);
        } else {
            wrapper.eq(ReportDataset::getCompanyId, companyId);
        }
        if (excludeId != null) {
            wrapper.ne(ReportDataset::getId, excludeId);
        }
        Long count = datasetMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("数据集编码已存在");
        }
    }

    private static Fields normalizeFields(ReportDatasetUpsertRequest request) {
        Fields fields = new Fields();
        fields.datasetCode = ValueFormats.requireText(request.getDatasetCode(), "数据集编码",
                ReportCatalogSupport.CODE_MAX_LEN);
        fields.datasetName = ValueFormats.requireText(request.getDatasetName(), "数据集名称",
                ReportCatalogSupport.NAME_MAX_LEN);
        fields.sourceDomain = ValueFormats.requireText(request.getSourceDomain(), "来源业务域",
                ReportCatalogSupport.DOMAIN_MAX_LEN);
        fields.datasetType = ReportCatalogSupport.normalizeRequired(request.getDatasetType(),
                ReportCatalogConstants.DATASET_TYPES, "数据集类型");
        fields.queryTemplate = ReportCatalogSupport.normalizeControlledTemplate(
                request.getQueryTemplate());
        fields.fieldConfig = ReportCatalogSupport.normalizeJsonObjectOrArrayRequired(
                request.getFieldConfig(), ReportCatalogConstants.JSON_MAX_LEN, "字段白名单配置");
        fields.filterConfig = ReportCatalogSupport.normalizeJsonOrNull(request.getFilterConfig(),
                ReportCatalogConstants.JSON_MAX_LEN, "筛选条件配置");
        fields.permissionConfig = ReportCatalogSupport.normalizeJsonOrNull(
                request.getPermissionConfig(), ReportCatalogConstants.JSON_MAX_LEN, "数据权限配置");
        String refreshMode = ReportCatalogSupport.upperOrNull(request.getRefreshMode());
        fields.refreshMode = refreshMode == null ? "REALTIME"
                : ReportCatalogSupport.normalizeRequired(refreshMode,
                        ReportCatalogConstants.REFRESH_MODES, "刷新模式");
        return fields;
    }

    private static void applyFields(ReportDataset dataset, Fields fields) {
        dataset.setDatasetName(fields.datasetName);
        dataset.setSourceDomain(fields.sourceDomain);
        dataset.setDatasetType(fields.datasetType);
        dataset.setQueryTemplate(fields.queryTemplate);
        dataset.setFieldConfig(fields.fieldConfig);
        dataset.setFilterConfig(fields.filterConfig);
        dataset.setPermissionConfig(fields.permissionConfig);
        dataset.setRefreshMode(fields.refreshMode);
    }

    private static String fingerprint(String action, String scopeType, Long companyId, Long datasetId,
                                      Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, scopeType,
                ReportCatalogSupport.str(companyId), ReportCatalogSupport.str(datasetId),
                fields.datasetCode, fields.datasetName, fields.sourceDomain, fields.datasetType,
                ReportCatalogSupport.str(fields.queryTemplate),
                ReportCatalogSupport.str(fields.fieldConfig),
                ReportCatalogSupport.str(fields.filterConfig),
                ReportCatalogSupport.str(fields.permissionConfig), fields.refreshMode,
                ReportCatalogSupport.str(reason)));
    }

    private ReportDatasetVO toVO(ReportDataset dataset) {
        ReportDatasetVO vo = new ReportDatasetVO();
        vo.setId(ValueFormats.id(dataset.getId()));
        vo.setCompanyId(ValueFormats.id(dataset.getCompanyId()));
        vo.setScopeType(dataset.getCompanyId() == null
                ? ReportCatalogConstants.SCOPE_GROUP : ReportCatalogConstants.SCOPE_COMPANY);
        vo.setDatasetCode(dataset.getDatasetCode());
        vo.setDatasetName(dataset.getDatasetName());
        vo.setSourceDomain(dataset.getSourceDomain());
        vo.setDatasetType(dataset.getDatasetType());
        vo.setQueryTemplate(dataset.getQueryTemplate());
        vo.setFieldConfig(dataset.getFieldConfig());
        vo.setFilterConfig(dataset.getFilterConfig());
        vo.setPermissionConfig(dataset.getPermissionConfig());
        vo.setRefreshMode(dataset.getRefreshMode());
        vo.setDatasetVersion(dataset.getDatasetVersion());
        vo.setDatasetStatus(dataset.getDatasetStatus());
        vo.setCreatedBy(ValueFormats.id(dataset.getCreatedBy()));
        vo.setCreatedAt(ReportCatalogSupport.dateTime(dataset.getCreatedAt()));
        vo.setUpdatedAt(ReportCatalogSupport.dateTime(dataset.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String datasetCode;
        private String datasetName;
        private String sourceDomain;
        private String datasetType;
        private String queryTemplate;
        private String fieldConfig;
        private String filterConfig;
        private String permissionConfig;
        private String refreshMode;
    }
}
