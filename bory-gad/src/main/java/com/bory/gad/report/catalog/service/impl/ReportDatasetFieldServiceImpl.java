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
import com.bory.gad.report.catalog.domain.ReportDatasetField;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportDatasetFieldMapper;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.service.IReportDatasetFieldService;
import com.bory.gad.report.catalog.vo.ReportDatasetFieldVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表数据集字段编排（gad_report_dataset_field）。
 *
 * <p>字段白名单归属数据集，(dataset_id, field_code) 唯一；仅所属数据集 DRAFT 时可新增/修改/启停字段，
 * 数据集 ACTIVE/INACTIVE 时字段白名单锁定不可改；MEASURE 必须指定非 NONE 聚合，DIMENSION/FILTER 不允许非 NONE 聚合；
 * is_sensitive=1 时 mask_rule 必填。
 */
@Service
public class ReportDatasetFieldServiceImpl implements IReportDatasetFieldService {

    private static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_DATASET_FIELD;

    private final ReportDatasetFieldTxService txService;

    private final ReportDatasetFieldMapper fieldMapper;

    private final ReportDatasetMapper datasetMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportDatasetFieldServiceImpl(ReportDatasetFieldTxService txService,
                                         ReportDatasetFieldMapper fieldMapper,
                                         ReportDatasetMapper datasetMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.fieldMapper = fieldMapper;
        this.datasetMapper = datasetMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportDatasetFieldVO> page(ReportDatasetFieldQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long datasetId = ValueFormats.requireId(query.getDatasetId(), "数据集ID");
        ReportDataset dataset = requireDataset(datasetId);
        assertDatasetReadable(dataset, query.getCompanyId());
        String fieldType = ReportCatalogSupport.normalizeOptionalOrNull(query.getFieldType(),
                ReportCatalogConstants.FIELD_TYPES, "字段类型");
        String fieldRole = ReportCatalogSupport.normalizeOptionalOrNull(query.getFieldRole(),
                ReportCatalogConstants.FIELD_ROLES, "字段角色");
        String fieldStatus = ReportCatalogSupport.normalizeOptionalOrNull(query.getFieldStatus(),
                ReportCatalogConstants.BINARY_STATUSES, "字段状态");
        if (query.getIsSensitive() != null && query.getIsSensitive() != 0
                && query.getIsSensitive() != 1) {
            throw new ServiceException("是否敏感字段只能为 0 或 1");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        var wrapper = Wrappers.<ReportDatasetField>lambdaQuery()
                .eq(ReportDatasetField::getDatasetId, datasetId)
                .eq(fieldType != null, ReportDatasetField::getFieldType, fieldType)
                .eq(fieldRole != null, ReportDatasetField::getFieldRole, fieldRole)
                .eq(fieldStatus != null, ReportDatasetField::getFieldStatus, fieldStatus)
                .eq(query.getIsSensitive() != null, ReportDatasetField::getIsSensitive,
                        query.getIsSensitive())
                .orderByAsc(ReportDatasetField::getSortOrder)
                .orderByAsc(ReportDatasetField::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportDatasetField::getFieldCode, keyword)
                    .or().like(ReportDatasetField::getFieldName, keyword));
        }
        Page<ReportDatasetField> page = new Page<>(pageNum, pageSize);
        IPage<ReportDatasetField> source = fieldMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportDatasetFieldVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportDatasetField> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportDatasetFieldVO detail(Long companyId, Long id) {
        Long fieldId = ValueFormats.requireId(id, "字段ID");
        ReportDatasetField field = fieldMapper.selectById(fieldId);
        if (field == null) {
            throw new ServiceException("数据集字段不存在或无权访问");
        }
        ReportDataset dataset = requireDataset(field.getDatasetId());
        assertDatasetReadable(dataset, companyId);
        return toVO(field);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportDatasetFieldUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long datasetId = ValueFormats.requireId(request.getDatasetId(), "数据集ID");
        ReportDataset dataset = requireDataset(datasetId);
        assertDatasetWritable(dataset, request.getCompanyId(), operator);
        requireDatasetDraft(dataset, "新增字段白名单");
        Fields fields = normalizeFields(request);
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ReportCatalogConstants.ACTION_CREATE, datasetId, null,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireFieldCodeUnique(datasetId, fields.fieldCode, null);
        ReportDatasetField field = new ReportDatasetField();
        field.setDatasetId(datasetId);
        field.setFieldCode(fields.fieldCode);
        applyFields(field, fields);
        field.setFieldStatus(ReportCatalogConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(field, dataset, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportDatasetFieldUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long fieldId = ValueFormats.requireId(id, "字段ID");
        Fields fields = normalizeFields(request);
        Long requestedDatasetId = request.getDatasetId();
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ReportCatalogConstants.ACTION_UPDATE, requestedDatasetId,
                fieldId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportDatasetField current = fieldMapper.selectById(fieldId);
        if (current == null) {
            throw new ServiceException("数据集字段不存在或无权访问");
        }
        if (requestedDatasetId != null && !requestedDatasetId.equals(current.getDatasetId())) {
            throw new ServiceException("字段所属数据集不允许修改");
        }
        ReportDataset dataset = requireDataset(current.getDatasetId());
        assertDatasetWritable(dataset, request.getCompanyId(), operator);
        requireDatasetDraft(dataset, "修改字段白名单");
        if (!fields.fieldCode.equals(current.getFieldCode())) {
            throw new ServiceException("字段编码不允许修改");
        }
        requireFieldCodeUnique(current.getDatasetId(), fields.fieldCode, fieldId);
        ReportDatasetField patch = new ReportDatasetField();
        applyFields(patch, fields);
        txService.update(current, patch, dataset, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportDatasetFieldStatusRequest request,
                             String rawKey) {
        ReportDatasetFieldStatusRequest req = request == null
                ? new ReportDatasetFieldStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long fieldId = ValueFormats.requireId(id, "字段ID");
        Long resolvedCompanyId = ReportCatalogSupport.resolveCompany(companyId, req.getCompanyId());
        String target = ReportCatalogSupport.normalizeRequired(
                ReportCatalogSupport.firstNonBlank(req.getTargetStatus(), req.getStatus()),
                ReportCatalogConstants.BINARY_STATUSES, "目标状态");
        String reason = ReportCatalogSupport.trimToNull(
                ReportCatalogSupport.firstNonBlank(req.getChangeReason(), req.getReason()));
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_STATUS, ReportCatalogSupport.str(resolvedCompanyId),
                ReportCatalogSupport.str(fieldId), target, ReportCatalogSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportDatasetField current = fieldMapper.selectById(fieldId);
        if (current == null) {
            throw new ServiceException("数据集字段不存在或无权访问");
        }
        ReportDataset dataset = requireDataset(current.getDatasetId());
        assertDatasetWritable(dataset, resolvedCompanyId, operator);
        requireDatasetDraft(dataset, "变更字段状态");
        if (!ReportCatalogConstants.BINARY_STATUSES.contains(current.getFieldStatus())) {
            throw new ServiceException("数据集字段当前状态异常");
        }
        if (target.equals(current.getFieldStatus())) {
            throw new ServiceException("数据集字段当前已处于 " + target + " 状态，无需重复操作");
        }
        txService.transition(current, dataset, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ReportDataset requireDataset(Long datasetId) {
        ReportDataset dataset = datasetMapper.selectById(datasetId);
        if (dataset == null) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
        return dataset;
    }

    private static void assertDatasetReadable(ReportDataset dataset, Long companyId) {
        if (dataset.getCompanyId() != null
                && (companyId == null || !dataset.getCompanyId().equals(companyId))) {
            throw new ServiceException("报表数据集不存在或无权访问");
        }
    }

    private void assertDatasetWritable(ReportDataset dataset, Long requestedCompanyId,
                                       OperatorContext operator) {
        if (dataset.getCompanyId() != null) {
            if (requestedCompanyId != null
                    && !dataset.getCompanyId().equals(requestedCompanyId)) {
                throw new ServiceException("报表数据集不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), dataset.getCompanyId());
        }
    }

    private static void requireDatasetDraft(ReportDataset dataset, String actionLabel) {
        if (!ReportCatalogConstants.STATUS_DRAFT.equals(dataset.getDatasetStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的数据集允许" + actionLabel
                    + "，字段白名单已锁定，当前状态：" + dataset.getDatasetStatus());
        }
    }

    private void requireFieldCodeUnique(Long datasetId, String fieldCode, Long excludeId) {
        var wrapper = Wrappers.<ReportDatasetField>lambdaQuery()
                .eq(ReportDatasetField::getDatasetId, datasetId)
                .eq(ReportDatasetField::getFieldCode, fieldCode);
        if (excludeId != null) {
            wrapper.ne(ReportDatasetField::getId, excludeId);
        }
        Long count = fieldMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("字段编码在该数据集下已存在");
        }
    }

    private static Fields normalizeFields(ReportDatasetFieldUpsertRequest request) {
        Fields fields = new Fields();
        fields.fieldCode = ValueFormats.requireText(request.getFieldCode(), "字段编码",
                ReportCatalogSupport.CODE_MAX_LEN);
        fields.fieldName = ValueFormats.requireText(request.getFieldName(), "字段名称",
                ReportCatalogSupport.NAME_MAX_LEN);
        fields.sourceField = ValueFormats.trimToNull(request.getSourceField(),
                ReportCatalogSupport.SOURCE_FIELD_MAX_LEN, "来源字段");
        fields.fieldType = ReportCatalogSupport.normalizeRequired(request.getFieldType(),
                ReportCatalogConstants.FIELD_TYPES, "字段类型");
        String roleRaw = ReportCatalogSupport.upperOrNull(request.getFieldRole());
        fields.fieldRole = roleRaw == null ? "DIMENSION"
                : ReportCatalogSupport.normalizeRequired(roleRaw, ReportCatalogConstants.FIELD_ROLES,
                        "字段角色");
        String aggregationType = ReportCatalogSupport.upperOrNull(request.getAggregationType());
        if (aggregationType != null
                && !ReportCatalogConstants.AGGREGATION_TYPES.contains(aggregationType)) {
            throw new ServiceException("聚合类型不正确：" + aggregationType);
        }
        if ("MEASURE".equals(fields.fieldRole)) {
            if (aggregationType == null || "NONE".equals(aggregationType)) {
                throw new ServiceException("度量(MEASURE)字段必须指定非 NONE 的聚合类型");
            }
        } else if (aggregationType != null && !"NONE".equals(aggregationType)) {
            throw new ServiceException("维度/筛选字段不允许配置非 NONE 的聚合类型");
        }
        fields.aggregationType = aggregationType;
        fields.isFilterable = ReportCatalogSupport.flag(request.getIsFilterable(), 0, "是否可筛选");
        fields.isSortable = ReportCatalogSupport.flag(request.getIsSortable(), 0, "是否可排序");
        fields.isExportable = ReportCatalogSupport.flag(request.getIsExportable(), 1, "是否可导出");
        fields.isSensitive = ReportCatalogSupport.flag(request.getIsSensitive(), 0, "是否敏感字段");
        fields.maskRule = ValueFormats.trimToNull(request.getMaskRule(),
                ReportCatalogSupport.MASK_RULE_MAX_LEN, "脱敏规则");
        if (fields.isSensitive == 1 && fields.maskRule == null) {
            throw new ServiceException("敏感字段必须配置脱敏规则");
        }
        fields.sortOrder = ReportCatalogSupport.nonNegativeInt(request.getSortOrder(), 0, "排序");
        return fields;
    }

    private static void applyFields(ReportDatasetField field, Fields fields) {
        field.setFieldName(fields.fieldName);
        field.setSourceField(fields.sourceField);
        field.setFieldType(fields.fieldType);
        field.setFieldRole(fields.fieldRole);
        field.setAggregationType(fields.aggregationType);
        field.setIsFilterable(fields.isFilterable);
        field.setIsSortable(fields.isSortable);
        field.setIsExportable(fields.isExportable);
        field.setIsSensitive(fields.isSensitive);
        field.setMaskRule(fields.maskRule);
        field.setSortOrder(fields.sortOrder);
    }

    private static String fingerprint(String action, Long datasetId, Long fieldId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action,
                ReportCatalogSupport.str(datasetId), ReportCatalogSupport.str(fieldId),
                fields.fieldCode, fields.fieldName, ReportCatalogSupport.str(fields.sourceField),
                fields.fieldType, fields.fieldRole,
                ReportCatalogSupport.str(fields.aggregationType),
                ReportCatalogSupport.str(fields.isFilterable),
                ReportCatalogSupport.str(fields.isSortable),
                ReportCatalogSupport.str(fields.isExportable),
                ReportCatalogSupport.str(fields.isSensitive),
                ReportCatalogSupport.str(fields.maskRule),
                ReportCatalogSupport.str(fields.sortOrder), ReportCatalogSupport.str(reason)));
    }

    private ReportDatasetFieldVO toVO(ReportDatasetField field) {
        ReportDatasetFieldVO vo = new ReportDatasetFieldVO();
        vo.setId(ValueFormats.id(field.getId()));
        vo.setDatasetId(ValueFormats.id(field.getDatasetId()));
        vo.setFieldCode(field.getFieldCode());
        vo.setFieldName(field.getFieldName());
        vo.setSourceField(field.getSourceField());
        vo.setFieldType(field.getFieldType());
        vo.setFieldRole(field.getFieldRole());
        vo.setAggregationType(field.getAggregationType());
        vo.setIsFilterable(field.getIsFilterable());
        vo.setIsSortable(field.getIsSortable());
        vo.setIsExportable(field.getIsExportable());
        vo.setIsSensitive(field.getIsSensitive());
        vo.setMaskRule(field.getMaskRule());
        vo.setSortOrder(field.getSortOrder());
        vo.setFieldStatus(field.getFieldStatus());
        vo.setCreatedAt(ReportCatalogSupport.dateTime(field.getCreatedAt()));
        vo.setUpdatedAt(ReportCatalogSupport.dateTime(field.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String fieldCode;
        private String fieldName;
        private String sourceField;
        private String fieldType;
        private String fieldRole;
        private String aggregationType;
        private Integer isFilterable;
        private Integer isSortable;
        private Integer isExportable;
        private Integer isSensitive;
        private String maskRule;
        private Integer sortOrder;
    }
}
