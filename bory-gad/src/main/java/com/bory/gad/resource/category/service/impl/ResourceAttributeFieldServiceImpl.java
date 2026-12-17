package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceAttributeField;
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldQuery;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceAttributeFieldMapper;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import com.bory.gad.resource.category.service.IResourceAttributeFieldService;
import com.bory.gad.resource.category.vo.ResourceAttributeFieldVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 属性字段配置编排（gad_resource_attribute_field）。
 *
 * <p>字段编码全局唯一；字段归属模板不可修改；所属模板为公司级时写入需落在可写公司内；
 * ENUM 类型必须配置枚举选项；状态在 ACTIVE / DISABLED 之间切换。
 */
@Service
public class ResourceAttributeFieldServiceImpl implements IResourceAttributeFieldService {

    private static final String BIZ = ResourceAttributeFieldTxService.BIZ;

    private final ResourceAttributeFieldTxService txService;

    private final ResourceAttributeFieldMapper fieldMapper;

    private final ResourceAttributeTemplateMapper templateMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceAttributeFieldServiceImpl(ResourceAttributeFieldTxService txService,
                                             ResourceAttributeFieldMapper fieldMapper,
                                             ResourceAttributeTemplateMapper templateMapper,
                                             IdempotencyGuard idempotencyGuard,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.fieldMapper = fieldMapper;
        this.templateMapper = templateMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ResourceAttributeFieldVO> page(ResourceAttributeFieldQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long templateId = ValueFormats.requireId(query.getTemplateId(), "属性模板ID");
        ResourceAttributeTemplate template = templateMapper.selectById(templateId);
        if (template == null) {
            throw new ServiceException("属性模板不存在");
        }
        if (template.getCompanyId() != null && query.getCompanyId() != null
                && !template.getCompanyId().equals(query.getCompanyId())) {
            throw new ServiceException("属性模板不存在或无权访问");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceAttributeField> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceAttributeField>lambdaQuery()
                .eq(ResourceAttributeField::getTemplateId, templateId)
                .eq(StringUtils.hasText(query.getFieldType()), ResourceAttributeField::getFieldType,
                        ResourceSupport.upperOrNull(query.getFieldType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceAttributeField::getStatus,
                        ResourceSupport.upperOrNull(query.getStatus()))
                .orderByAsc(ResourceAttributeField::getSortOrder)
                .orderByAsc(ResourceAttributeField::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceAttributeField::getFieldCode, kw)
                    .or().like(ResourceAttributeField::getFieldName, kw));
        }
        IPage<ResourceAttributeField> source = fieldMapper.selectPage(page, wrapper);
        Page<ResourceAttributeFieldVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceAttributeFieldVO detail(Long id) {
        return toVO(requireField(id));
    }

    @Override
    public String create(ResourceAttributeFieldUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long templateId = ValueFormats.requireId(request.getTemplateId(), "属性模板ID");
        ResourceAttributeTemplate template = requireTemplate(templateId);
        assertTemplateWritable(operator, template);
        FieldValues values = parseValues(request.getFieldCode(), request.getFieldName(), request.getFieldType(),
                request.getUnitCode(), request.getOptionConfig(), request.getValidationConfig(),
                request.getDefaultValue(), request.getIsRequired(), request.getIsSearchable(),
                request.getIsVisible(), request.getSortOrder());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_CREATE,
                ResourceSupport.str(templateId), values.code, values.name, values.fieldType,
                ResourceSupport.str(values.unitCode), ResourceSupport.str(values.optionConfig),
                ResourceSupport.str(values.validationConfig), ResourceSupport.str(values.defaultValue),
                ResourceSupport.str(values.isRequired), ResourceSupport.str(values.isSearchable),
                ResourceSupport.str(values.isVisible), ResourceSupport.str(values.sortOrder)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(values.code, null);
        ResourceAttributeField field = new ResourceAttributeField();
        field.setTemplateId(templateId);
        field.setFieldCode(values.code);
        field.setFieldName(values.name);
        field.setFieldType(values.fieldType);
        field.setUnitCode(values.unitCode);
        field.setOptionConfig(values.optionConfig);
        field.setValidationConfig(values.validationConfig);
        field.setDefaultValue(values.defaultValue);
        field.setIsRequired(values.isRequired);
        field.setIsSearchable(values.isSearchable);
        field.setIsVisible(values.isVisible);
        field.setSortOrder(values.sortOrder);
        field.setStatus(ResourceAttributeConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(template.getCompanyId(), field, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceAttributeFieldUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long fieldId = ValueFormats.requireId(request.getId(), "属性字段ID");
        FieldValues values = parseValues(request.getFieldCode(), request.getFieldName(), request.getFieldType(),
                request.getUnitCode(), request.getOptionConfig(), request.getValidationConfig(),
                request.getDefaultValue(), request.getIsRequired(), request.getIsSearchable(),
                request.getIsVisible(), request.getSortOrder());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_UPDATE,
                ResourceSupport.str(fieldId), values.code, values.name, values.fieldType,
                ResourceSupport.str(values.unitCode), ResourceSupport.str(values.optionConfig),
                ResourceSupport.str(values.validationConfig), ResourceSupport.str(values.defaultValue),
                ResourceSupport.str(values.isRequired), ResourceSupport.str(values.isSearchable),
                ResourceSupport.str(values.isVisible), ResourceSupport.str(values.sortOrder)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAttributeField current = requireField(fieldId);
        if (request.getTemplateId() != null && !request.getTemplateId().equals(current.getTemplateId())) {
            throw new ServiceException("属性字段所属模板不允许修改");
        }
        ResourceAttributeTemplate template = requireTemplate(current.getTemplateId());
        assertTemplateWritable(operator, template);
        requireCodeUnique(values.code, fieldId);
        ResourceAttributeField patch = new ResourceAttributeField();
        patch.setId(current.getId());
        patch.setTemplateId(current.getTemplateId());
        patch.setFieldCode(values.code);
        patch.setFieldName(values.name);
        patch.setFieldType(values.fieldType);
        patch.setUnitCode(values.unitCode);
        patch.setOptionConfig(values.optionConfig);
        patch.setValidationConfig(values.validationConfig);
        patch.setDefaultValue(values.defaultValue);
        patch.setIsRequired(values.isRequired);
        patch.setIsSearchable(values.isSearchable);
        patch.setIsVisible(values.isVisible);
        patch.setSortOrder(values.sortOrder);
        patch.setStatus(current.getStatus());
        txService.update(template.getCompanyId(), current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long id, ResourceStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long fieldId = ValueFormats.requireId(id, "属性字段ID");
        String target = ResourceSupport.normalizeStatus(
                ResourceSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                ResourceAttributeConstants.ACTIVE_STATUSES, "属性字段目标状态");
        String reason = ValueFormats.trimToNull(
                ResourceSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                ResourceAttributeConstants.REASON_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "STATUS",
                ResourceSupport.str(fieldId), target, ResourceSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAttributeField current = requireField(fieldId);
        ResourceAttributeTemplate template = requireTemplate(current.getTemplateId());
        assertTemplateWritable(operator, template);
        String from = current.getStatus();
        if (target.equals(from)) {
            throw new ServiceException("属性字段状态不能从 " + from + " 变更为 " + target);
        }
        boolean allowed = (ResourceAttributeConstants.STATUS_ACTIVE.equals(from)
                && ResourceAttributeConstants.STATUS_DISABLED.equals(target))
                || (ResourceAttributeConstants.STATUS_DISABLED.equals(from)
                && ResourceAttributeConstants.STATUS_ACTIVE.equals(target));
        if (!allowed) {
            throw new ServiceException("属性字段状态不允许从 " + from + " 变更为 " + target);
        }
        ResourceAttributeField patch = new ResourceAttributeField();
        patch.setId(current.getId());
        patch.setStatus(target);
        txService.transition(template.getCompanyId(), current, patch, reason, operator, key, fingerprint);
    }

    private ResourceAttributeField requireField(Long id) {
        Long fieldId = ValueFormats.requireId(id, "属性字段ID");
        ResourceAttributeField field = fieldMapper.selectById(fieldId);
        if (field == null) {
            throw new ServiceException("属性字段不存在或无权访问");
        }
        return field;
    }

    private ResourceAttributeTemplate requireTemplate(Long templateId) {
        ResourceAttributeTemplate template = templateMapper.selectById(templateId);
        if (template == null) {
            throw new ServiceException("属性模板不存在");
        }
        return template;
    }

    private void assertTemplateWritable(OperatorContext operator, ResourceAttributeTemplate template) {
        if (template.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), template.getCompanyId());
        }
    }

    private void requireCodeUnique(String code, Long excludeId) {
        var wrapper = Wrappers.<ResourceAttributeField>lambdaQuery()
                .eq(ResourceAttributeField::getFieldCode, code);
        if (excludeId != null) {
            wrapper.ne(ResourceAttributeField::getId, excludeId);
        }
        Long count = fieldMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("属性编码已存在");
        }
    }

    private static FieldValues parseValues(String fieldCode, String fieldName, String fieldType,
                                           String unitCode, String optionConfig, String validationConfig,
                                           String defaultValue, Integer isRequired, Integer isSearchable,
                                           Integer isVisible, Integer sortOrder) {
        FieldValues values = new FieldValues();
        values.code = ValueFormats.requireText(fieldCode, "属性编码", ResourceAttributeConstants.CODE_MAX_LEN);
        values.name = ValueFormats.requireText(fieldName, "属性名称", ResourceAttributeConstants.NAME_MAX_LEN);
        values.fieldType = ResourceSupport.normalizeStatus(fieldType, ResourceAttributeConstants.FIELD_TYPES,
                "属性类型");
        values.unitCode = ValueFormats.trimToNull(unitCode, ResourceAttributeConstants.UNIT_MAX_LEN, "单位编码");
        values.optionConfig = ResourceSupport.normalizeJsonOrNull(optionConfig, "枚举选项");
        if (ResourceAttributeConstants.FIELD_TYPE_ENUM.equals(values.fieldType)
                && values.optionConfig == null) {
            throw new ServiceException("枚举类型字段必须配置枚举选项");
        }
        values.validationConfig = ResourceSupport.normalizeJsonOrNull(validationConfig, "校验配置");
        values.defaultValue = ValueFormats.trimToNull(defaultValue,
                ResourceAttributeConstants.DEFAULT_VALUE_MAX_LEN, "默认值");
        values.isRequired = ResourceSupport.normalizeFlag(isRequired, 0, "是否必填");
        values.isSearchable = ResourceSupport.normalizeFlag(isSearchable, 0, "是否可检索");
        values.isVisible = ResourceSupport.normalizeFlag(isVisible, 1, "是否显示");
        values.sortOrder = sortOrder == null ? 0 : sortOrder;
        return values;
    }

    private ResourceAttributeFieldVO toVO(ResourceAttributeField field) {
        ResourceAttributeFieldVO vo = new ResourceAttributeFieldVO();
        vo.setId(ValueFormats.id(field.getId()));
        vo.setTemplateId(ValueFormats.id(field.getTemplateId()));
        vo.setFieldCode(field.getFieldCode());
        vo.setFieldName(field.getFieldName());
        vo.setFieldType(field.getFieldType());
        vo.setUnitCode(field.getUnitCode());
        vo.setOptionConfig(field.getOptionConfig());
        vo.setValidationConfig(field.getValidationConfig());
        vo.setDefaultValue(field.getDefaultValue());
        vo.setIsRequired(field.getIsRequired());
        vo.setIsSearchable(field.getIsSearchable());
        vo.setIsVisible(field.getIsVisible());
        vo.setSortOrder(field.getSortOrder());
        vo.setStatus(field.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(field.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(field.getUpdatedAt()));
        return vo;
    }

    private static final class FieldValues {
        private String code;
        private String name;
        private String fieldType;
        private String unitCode;
        private String optionConfig;
        private String validationConfig;
        private String defaultValue;
        private int isRequired;
        private int isSearchable;
        private int isVisible;
        private int sortOrder;
    }
}
