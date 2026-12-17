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
import com.bory.gad.report.catalog.domain.ReportCategory;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.dto.ReportDefinitionNewVersionRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionPublishRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionQuery;
import com.bory.gad.report.catalog.dto.ReportDefinitionStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportCategoryMapper;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.catalog.service.IReportDefinitionService;
import com.bory.gad.report.catalog.vo.ReportDefinitionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表定义编排（gad_report_definition）。
 *
 * <p>report_code 同公司范围唯一（company_id IS NULL 为集团级，应用层 IS NULL 查重）；report_type/report_domain 受控枚举
 * （GAD-01 至 GAD-11）；category_id 必须存在且分类为集团公共或同公司；dataset_id 如填须存在且同公司范围；
 * JSON 配置如填必须合法；状态 DRAFT→(publish)ACTIVE、ACTIVE↔INACTIVE、DRAFT/ACTIVE/INACTIVE→ARCHIVED，
 * ARCHIVED 终态；仅 DRAFT 可编辑；发布时写入/刷新当前版本快照；仅 ACTIVE/INACTIVE 可升级新版本（version+1 并回 DRAFT）。
 */
@Service
public class ReportDefinitionServiceImpl implements IReportDefinitionService {

    private static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_DEFINITION;

    private final ReportDefinitionTxService txService;

    private final ReportDefinitionMapper definitionMapper;

    private final ReportCategoryMapper categoryMapper;

    private final ReportDatasetMapper datasetMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportDefinitionServiceImpl(ReportDefinitionTxService txService,
                                       ReportDefinitionMapper definitionMapper,
                                       ReportCategoryMapper categoryMapper,
                                       ReportDatasetMapper datasetMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.definitionMapper = definitionMapper;
        this.categoryMapper = categoryMapper;
        this.datasetMapper = datasetMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportDefinitionVO> page(ReportDefinitionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportCatalogSupport.requireCompany(query.getCompanyId());
        String scopeType = ReportCatalogSupport.normalizeOptionalOrNull(query.getScopeType(),
                ReportCatalogConstants.SCOPE_TYPES, "报表归属范围");
        ReportCatalogSupport.checkOptionalId(query.getCategoryId(), "报表分类ID");
        String reportType = ReportCatalogSupport.normalizeOptionalOrNull(query.getReportType(),
                ReportCatalogConstants.REPORT_TYPES, "报表类型");
        String reportDomain = ReportCatalogSupport.trimToNull(query.getReportDomain());
        if (reportDomain != null) {
            reportDomain = ReportCatalogSupport.normalizeReportDomain(reportDomain);
        }
        String status = ReportCatalogSupport.normalizeOptionalOrNull(query.getReportStatus(),
                ReportCatalogConstants.REPORT_DEFINITION_STATUSES, "报表状态");
        String permissionCode = ReportCatalogSupport.trimToNull(query.getPermissionCode());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        var wrapper = Wrappers.<ReportDefinition>lambdaQuery()
                .and(w -> w.eq(ReportDefinition::getCompanyId, companyId)
                        .or().isNull(ReportDefinition::getCompanyId))
                .eq(query.getCategoryId() != null, ReportDefinition::getCategoryId,
                        query.getCategoryId())
                .eq(reportType != null, ReportDefinition::getReportType, reportType)
                .eq(reportDomain != null, ReportDefinition::getReportDomain, reportDomain)
                .eq(status != null, ReportDefinition::getReportStatus, status)
                .eq(permissionCode != null, ReportDefinition::getPermissionCode, permissionCode)
                .orderByDesc(ReportDefinition::getUpdatedAt)
                .orderByDesc(ReportDefinition::getId);
        if (ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
            wrapper.isNull(ReportDefinition::getCompanyId);
        } else if (ReportCatalogConstants.SCOPE_COMPANY.equals(scopeType)) {
            wrapper.eq(ReportDefinition::getCompanyId, companyId);
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportDefinition::getReportCode, keyword)
                    .or().like(ReportDefinition::getReportName, keyword));
        }
        Page<ReportDefinition> page = new Page<>(pageNum, pageSize);
        IPage<ReportDefinition> source = definitionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportDefinitionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportDefinition> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportDefinitionVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportCatalogSupport.requireCompany(companyId);
        Long definitionId = ValueFormats.requireId(id, "报表定义ID");
        ReportDefinition definition = definitionMapper.selectById(definitionId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null
                && !definition.getCompanyId().equals(resolvedCompanyId)) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        return toVO(definition);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportDefinitionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "报表归属范围");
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
        validateCategory(companyId, fields.categoryId);
        validateDataset(companyId, fields.datasetId, false);
        requireCodeUnique(fields.reportCode, companyId, null);
        ReportDefinition definition = new ReportDefinition();
        definition.setCompanyId(companyId);
        definition.setReportCode(fields.reportCode);
        applyFields(definition, fields);
        definition.setVersion(1);
        definition.setReportStatus(ReportCatalogConstants.STATUS_DRAFT);
        return String.valueOf(txService.create(definition, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportDefinitionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long definitionId = ValueFormats.requireId(id, "报表定义ID");
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "报表归属范围");
        Long requestedCompanyId = ReportCatalogConstants.SCOPE_GROUP.equals(scopeType) ? null
                : ValueFormats.requireId(request.getCompanyId(), "公司ID");
        Fields fields = normalizeFields(request);
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ReportCatalogConstants.ACTION_UPDATE, scopeType,
                requestedCompanyId, definitionId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportDefinition current = definitionMapper.selectById(definitionId);
        if (current == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (current.getCompanyId() == null) {
            if (!ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
                throw new ServiceException("报表归属范围不允许修改");
            }
        } else {
            if (!current.getCompanyId().equals(requestedCompanyId)) {
                throw new ServiceException("报表定义不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        if (!ReportCatalogConstants.STATUS_DRAFT.equals(current.getReportStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的报表定义可修改，当前状态："
                    + current.getReportStatus());
        }
        if (!fields.reportCode.equals(current.getReportCode())) {
            throw new ServiceException("报表编码不允许修改");
        }
        validateCategory(current.getCompanyId(), fields.categoryId);
        validateDataset(current.getCompanyId(), fields.datasetId, false);
        requireCodeUnique(fields.reportCode, current.getCompanyId(), definitionId);
        ReportDefinition patch = new ReportDefinition();
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportDefinitionStatusRequest request,
                             String rawKey) {
        ReportDefinitionStatusRequest req = request == null ? new ReportDefinitionStatusRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long definitionId = ValueFormats.requireId(id, "报表定义ID");
        Long resolvedCompanyId = ReportCatalogSupport.resolveCompany(companyId, req.getCompanyId());
        String target = ReportCatalogSupport.normalizeRequired(
                ReportCatalogSupport.firstNonBlank(req.getTargetStatus(), req.getStatus()),
                ReportCatalogConstants.REPORT_DEFINITION_STATUSES, "目标状态");
        String reason = ReportCatalogSupport.trimToNull(
                ReportCatalogSupport.firstNonBlank(req.getChangeReason(), req.getReason()));
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_STATUS, ReportCatalogSupport.str(resolvedCompanyId),
                ReportCatalogSupport.str(definitionId), target, ReportCatalogSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportDefinition current = definitionMapper.selectById(definitionId);
        if (current == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        assertScopeWritable(current, resolvedCompanyId, operator);
        if (!ReportCatalogConstants.REPORT_DEFINITION_STATUSES.contains(current.getReportStatus())) {
            throw new ServiceException("报表定义当前状态异常");
        }
        if (target.equals(current.getReportStatus())) {
            throw new ServiceException("报表定义当前已处于 " + target + " 状态，无需重复操作");
        }
        if (ReportCatalogConstants.STATUS_ARCHIVED.equals(current.getReportStatus())) {
            throw new ServiceException("已归档(ARCHIVED)的报表定义为终态，不允许流转");
        }
        if (!canStatusTransit(current.getReportStatus(), target)) {
            if (ReportCatalogConstants.STATUS_DRAFT.equals(current.getReportStatus())
                    && ReportCatalogConstants.STATUS_ACTIVE.equals(target)) {
                throw new ServiceException("草稿(DRAFT)状态的报表定义请通过发布(publish)操作生效");
            }
            throw new ServiceException("报表定义状态不允许从 " + current.getReportStatus()
                    + " 变更为 " + target);
        }
        txService.changeStatus(current, target, reason, operator, key, fingerprint);
    }

    @Override
    public String publish(Long companyId, Long id, ReportDefinitionPublishRequest request,
                          String rawKey) {
        ReportDefinitionPublishRequest req = request == null ? new ReportDefinitionPublishRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long definitionId = ValueFormats.requireId(id, "报表定义ID");
        Long resolvedCompanyId = ReportCatalogSupport.resolveCompany(companyId, req.getCompanyId());
        String rawReason = ReportCatalogSupport.firstNonBlank(req.getChangeReason(), req.getReason());
        String reason = rawReason == null ? "发布报表定义" : rawReason;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_PUBLISH, ReportCatalogSupport.str(resolvedCompanyId),
                ReportCatalogSupport.str(definitionId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportDefinition current = definitionMapper.selectById(definitionId);
        if (current == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        assertScopeWritable(current, resolvedCompanyId, operator);
        if (!ReportCatalogConstants.STATUS_DRAFT.equals(current.getReportStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的报表定义可发布，当前状态："
                    + current.getReportStatus());
        }
        validateCategory(current.getCompanyId(), current.getCategoryId());
        validateDataset(current.getCompanyId(), current.getDatasetId(), true);
        txService.publish(current, reason, operator, key, fingerprint);
        return String.valueOf(current.getId());
    }

    @Override
    public String newVersion(Long companyId, Long id, ReportDefinitionNewVersionRequest request,
                             String rawKey) {
        ReportDefinitionNewVersionRequest req = request == null
                ? new ReportDefinitionNewVersionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long definitionId = ValueFormats.requireId(id, "报表定义ID");
        Long resolvedCompanyId = ReportCatalogSupport.resolveCompany(companyId, req.getCompanyId());
        String rawReason = ReportCatalogSupport.firstNonBlank(req.getChangeReason(), req.getReason());
        String reason = rawReason == null ? "升级报表定义版本" : rawReason;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_NEW_VERSION,
                ReportCatalogSupport.str(resolvedCompanyId),
                ReportCatalogSupport.str(definitionId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportDefinition current = definitionMapper.selectById(definitionId);
        if (current == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        assertScopeWritable(current, resolvedCompanyId, operator);
        if (!ReportCatalogConstants.STATUS_ACTIVE.equals(current.getReportStatus())
                && !ReportCatalogConstants.STATUS_INACTIVE.equals(current.getReportStatus())) {
            throw new ServiceException(
                    "仅已生效(ACTIVE)或已停用(INACTIVE)的报表定义允许升级版本，当前状态："
                            + current.getReportStatus());
        }
        int currentVersion = current.getVersion() == null ? 1 : current.getVersion();
        int newVersionNo = currentVersion + 1;
        return String.valueOf(txService.newVersion(current, newVersionNo, reason, operator, key,
                fingerprint));
    }

    // ------------------------------------------------------------ 内部

    private static boolean canStatusTransit(String from, String to) {
        if (ReportCatalogConstants.STATUS_ARCHIVED.equals(to)) {
            return ReportCatalogConstants.STATUS_DRAFT.equals(from)
                    || ReportCatalogConstants.STATUS_ACTIVE.equals(from)
                    || ReportCatalogConstants.STATUS_INACTIVE.equals(from);
        }
        if (ReportCatalogConstants.STATUS_ACTIVE.equals(from)) {
            return ReportCatalogConstants.STATUS_INACTIVE.equals(to);
        }
        if (ReportCatalogConstants.STATUS_INACTIVE.equals(from)) {
            return ReportCatalogConstants.STATUS_ACTIVE.equals(to);
        }
        return false;
    }

    private void assertScopeWritable(ReportDefinition current, Long resolvedCompanyId,
                                     OperatorContext operator) {
        if (current.getCompanyId() != null) {
            Long scopeCompanyId = ReportCatalogSupport.requireCompany(resolvedCompanyId);
            if (!current.getCompanyId().equals(scopeCompanyId)) {
                throw new ServiceException("报表定义不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), scopeCompanyId);
        }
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

    private void validateCategory(Long companyId, Long categoryId) {
        ReportCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("报表分类不存在或无权访问");
        }
        if (category.getCompanyId() != null && !category.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表分类不存在或无权访问");
        }
    }

    private void validateDataset(Long companyId, Long datasetId, boolean requireActive) {
        if (datasetId == null) {
            return;
        }
        ReportDataset dataset = datasetMapper.selectById(datasetId);
        if (dataset == null) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        if (dataset.getCompanyId() != null && !dataset.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        if (requireActive && !ReportCatalogConstants.STATUS_ACTIVE.equals(dataset.getDatasetStatus())) {
            throw new ServiceException("报表引用的数据集未生效(ACTIVE)，无法发布");
        }
    }

    private void requireCodeUnique(String reportCode, Long companyId, Long excludeId) {
        var wrapper = Wrappers.<ReportDefinition>lambdaQuery()
                .eq(ReportDefinition::getReportCode, reportCode);
        if (companyId == null) {
            wrapper.isNull(ReportDefinition::getCompanyId);
        } else {
            wrapper.eq(ReportDefinition::getCompanyId, companyId);
        }
        if (excludeId != null) {
            wrapper.ne(ReportDefinition::getId, excludeId);
        }
        Long count = definitionMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("报表编码已存在");
        }
    }

    private static Fields normalizeFields(ReportDefinitionUpsertRequest request) {
        Fields fields = new Fields();
        fields.reportCode = ValueFormats.requireText(request.getReportCode(), "报表编码",
                ReportCatalogSupport.CODE_MAX_LEN);
        fields.reportName = ValueFormats.requireText(request.getReportName(), "报表名称",
                ReportCatalogSupport.NAME_MAX_LEN);
        fields.categoryId = ValueFormats.requireId(request.getCategoryId(), "报表分类ID");
        fields.reportType = ReportCatalogSupport.normalizeRequired(request.getReportType(),
                ReportCatalogConstants.REPORT_TYPES, "报表类型");
        fields.reportDomain = ReportCatalogSupport.normalizeReportDomain(request.getReportDomain());
        fields.reportDescription = ValueFormats.trimToNull(request.getReportDescription(),
                ReportCatalogSupport.DESCRIPTION_MAX_LEN, "报表说明");
        ReportCatalogSupport.checkOptionalId(request.getDatasetId(), "数据集ID");
        fields.datasetId = request.getDatasetId();
        fields.reportConfig = ReportCatalogSupport.normalizeJsonOrNull(request.getReportConfig(),
                ReportCatalogConstants.JSON_MAX_LEN, "报表配置");
        fields.defaultParameters = ReportCatalogSupport.normalizeJsonOrNull(
                request.getDefaultParameters(), ReportCatalogConstants.JSON_MAX_LEN, "默认参数配置");
        fields.defaultSortConfig = ReportCatalogSupport.normalizeJsonOrNull(
                request.getDefaultSortConfig(), ReportCatalogConstants.JSON_MAX_LEN, "默认排序配置");
        fields.permissionCode = ValueFormats.trimToNull(request.getPermissionCode(),
                ReportCatalogSupport.PERMISSION_CODE_MAX_LEN, "报表访问权限编码");
        return fields;
    }

    private static void applyFields(ReportDefinition definition, Fields fields) {
        definition.setReportName(fields.reportName);
        definition.setCategoryId(fields.categoryId);
        definition.setReportType(fields.reportType);
        definition.setReportDomain(fields.reportDomain);
        definition.setReportDescription(fields.reportDescription);
        definition.setDatasetId(fields.datasetId);
        definition.setReportConfig(fields.reportConfig);
        definition.setDefaultParameters(fields.defaultParameters);
        definition.setDefaultSortConfig(fields.defaultSortConfig);
        definition.setPermissionCode(fields.permissionCode);
    }

    private static String fingerprint(String action, String scopeType, Long companyId,
                                      Long definitionId, Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, scopeType,
                ReportCatalogSupport.str(companyId), ReportCatalogSupport.str(definitionId),
                fields.reportCode, fields.reportName, ReportCatalogSupport.str(fields.categoryId),
                fields.reportType, fields.reportDomain,
                ReportCatalogSupport.str(fields.reportDescription),
                ReportCatalogSupport.str(fields.datasetId),
                ReportCatalogSupport.str(fields.reportConfig),
                ReportCatalogSupport.str(fields.defaultParameters),
                ReportCatalogSupport.str(fields.defaultSortConfig),
                ReportCatalogSupport.str(fields.permissionCode), ReportCatalogSupport.str(reason)));
    }

    private ReportDefinitionVO toVO(ReportDefinition definition) {
        ReportDefinitionVO vo = new ReportDefinitionVO();
        vo.setId(ValueFormats.id(definition.getId()));
        vo.setCompanyId(ValueFormats.id(definition.getCompanyId()));
        vo.setScopeType(definition.getCompanyId() == null
                ? ReportCatalogConstants.SCOPE_GROUP : ReportCatalogConstants.SCOPE_COMPANY);
        vo.setReportCode(definition.getReportCode());
        vo.setReportName(definition.getReportName());
        vo.setCategoryId(ValueFormats.id(definition.getCategoryId()));
        vo.setReportType(definition.getReportType());
        vo.setReportDomain(definition.getReportDomain());
        vo.setReportDescription(definition.getReportDescription());
        vo.setDatasetId(ValueFormats.id(definition.getDatasetId()));
        vo.setReportConfig(definition.getReportConfig());
        vo.setDefaultParameters(definition.getDefaultParameters());
        vo.setDefaultSortConfig(definition.getDefaultSortConfig());
        vo.setPermissionCode(definition.getPermissionCode());
        vo.setVersion(definition.getVersion());
        vo.setReportStatus(definition.getReportStatus());
        vo.setPublishedBy(ValueFormats.id(definition.getPublishedBy()));
        vo.setPublishedAt(ReportCatalogSupport.dateTime(definition.getPublishedAt()));
        vo.setCreatedBy(ValueFormats.id(definition.getCreatedBy()));
        vo.setCreatedAt(ReportCatalogSupport.dateTime(definition.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(definition.getUpdatedBy()));
        vo.setUpdatedAt(ReportCatalogSupport.dateTime(definition.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String reportCode;
        private String reportName;
        private Long categoryId;
        private String reportType;
        private String reportDomain;
        private String reportDescription;
        private Long datasetId;
        private String reportConfig;
        private String defaultParameters;
        private String defaultSortConfig;
        private String permissionCode;
    }
}
