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
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryAttribute;
import com.bory.gad.resource.category.dto.ResourceCategoryAttributeQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryAttributeUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceCategoryAttributeMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.service.IResourceCategoryAttributeService;
import com.bory.gad.resource.category.vo.ResourceCategoryAttributeVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 分类专属属性配置编排（gad_resource_category_attribute）。
 *
 * <p>同一分类下属性编码唯一；所属分类不可修改；写入随分类公司范围校验；
 * 每次修改推进 version_no，状态在 ACTIVE / DISABLED 之间切换。
 */
@Service
public class ResourceCategoryAttributeServiceImpl implements IResourceCategoryAttributeService {

    private static final String BIZ = ResourceCategoryAttributeTxService.BIZ;

    private final ResourceCategoryAttributeTxService txService;

    private final ResourceCategoryAttributeMapper attributeMapper;

    private final ResourceCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceCategoryAttributeServiceImpl(ResourceCategoryAttributeTxService txService,
                                                ResourceCategoryAttributeMapper attributeMapper,
                                                ResourceCategoryMapper categoryMapper,
                                                IdempotencyGuard idempotencyGuard,
                                                CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.attributeMapper = attributeMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ResourceCategoryAttributeVO> page(ResourceCategoryAttributeQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceCategoryAttribute> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceCategoryAttribute>lambdaQuery()
                .eq(query.getCategoryId() != null, ResourceCategoryAttribute::getCategoryId,
                        query.getCategoryId())
                .eq(StringUtils.hasText(query.getFieldType()), ResourceCategoryAttribute::getFieldType,
                        ResourceSupport.upperOrNull(query.getFieldType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceCategoryAttribute::getStatus,
                        ResourceSupport.upperOrNull(query.getStatus()))
                .orderByDesc(ResourceCategoryAttribute::getCreatedAt)
                .orderByDesc(ResourceCategoryAttribute::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceCategoryAttribute::getFieldCode, kw)
                    .or().like(ResourceCategoryAttribute::getFieldName, kw));
        }
        IPage<ResourceCategoryAttribute> source = attributeMapper.selectPage(page, wrapper);
        Page<ResourceCategoryAttributeVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceCategoryAttributeVO detail(Long id) {
        return toVO(requireAttribute(id));
    }

    @Override
    public String create(ResourceCategoryAttributeUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "资源分类ID");
        ResourceCategory category = requireCategory(categoryId);
        assertCategoryWritable(operator, category);
        AttributeValues values = parseValues(request.getFieldCode(), request.getFieldName(),
                request.getFieldType(), request.getIsRequired(), request.getIsVisible(),
                request.getValidationConfig(), request.getDefaultValue(), request.getPriorityLevel());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_CREATE,
                ResourceSupport.str(categoryId), values.code, values.name, values.fieldType,
                ResourceSupport.str(values.isRequired), ResourceSupport.str(values.isVisible),
                ResourceSupport.str(values.validationConfig), ResourceSupport.str(values.defaultValue),
                values.priorityLevel));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireAttributeUnique(categoryId, values.code, null);
        ResourceCategoryAttribute attribute = new ResourceCategoryAttribute();
        attribute.setCategoryId(categoryId);
        attribute.setFieldCode(values.code);
        attribute.setFieldName(values.name);
        attribute.setFieldType(values.fieldType);
        attribute.setIsRequired(values.isRequired);
        attribute.setIsVisible(values.isVisible);
        attribute.setValidationConfig(values.validationConfig);
        attribute.setDefaultValue(values.defaultValue);
        attribute.setPriorityLevel(values.priorityLevel);
        attribute.setVersionNo(1);
        attribute.setStatus(ResourceAttributeConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(category.getCompanyId(), attribute, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceCategoryAttributeUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long attributeId = ValueFormats.requireId(request.getId(), "分类专属属性ID");
        AttributeValues values = parseValues(request.getFieldCode(), request.getFieldName(),
                request.getFieldType(), request.getIsRequired(), request.getIsVisible(),
                request.getValidationConfig(), request.getDefaultValue(), request.getPriorityLevel());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_UPDATE,
                ResourceSupport.str(attributeId), values.code, values.name, values.fieldType,
                ResourceSupport.str(values.isRequired), ResourceSupport.str(values.isVisible),
                ResourceSupport.str(values.validationConfig), ResourceSupport.str(values.defaultValue),
                values.priorityLevel));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategoryAttribute current = requireAttribute(attributeId);
        if (request.getCategoryId() != null && !request.getCategoryId().equals(current.getCategoryId())) {
            throw new ServiceException("分类专属属性所属分类不允许修改");
        }
        ResourceCategory category = requireCategory(current.getCategoryId());
        assertCategoryWritable(operator, category);
        requireAttributeUnique(current.getCategoryId(), values.code, attributeId);
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        ResourceCategoryAttribute patch = new ResourceCategoryAttribute();
        patch.setId(current.getId());
        patch.setCategoryId(current.getCategoryId());
        patch.setFieldCode(values.code);
        patch.setFieldName(values.name);
        patch.setFieldType(values.fieldType);
        patch.setIsRequired(values.isRequired);
        patch.setIsVisible(values.isVisible);
        patch.setValidationConfig(values.validationConfig);
        patch.setDefaultValue(values.defaultValue);
        patch.setPriorityLevel(values.priorityLevel);
        patch.setVersionNo(newVersion);
        patch.setStatus(current.getStatus());
        txService.update(category.getCompanyId(), current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long id, ResourceStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long attributeId = ValueFormats.requireId(id, "分类专属属性ID");
        String target = ResourceSupport.normalizeStatus(
                ResourceSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                ResourceAttributeConstants.ACTIVE_STATUSES, "分类专属属性目标状态");
        String reason = ValueFormats.trimToNull(
                ResourceSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                ResourceAttributeConstants.REASON_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "STATUS",
                ResourceSupport.str(attributeId), target, ResourceSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategoryAttribute current = requireAttribute(attributeId);
        ResourceCategory category = requireCategory(current.getCategoryId());
        assertCategoryWritable(operator, category);
        String from = current.getStatus();
        if (target.equals(from)) {
            throw new ServiceException("分类专属属性状态不能从 " + from + " 变更为 " + target);
        }
        boolean allowed = (ResourceAttributeConstants.STATUS_ACTIVE.equals(from)
                && ResourceAttributeConstants.STATUS_DISABLED.equals(target))
                || (ResourceAttributeConstants.STATUS_DISABLED.equals(from)
                && ResourceAttributeConstants.STATUS_ACTIVE.equals(target));
        if (!allowed) {
            throw new ServiceException("分类专属属性状态不允许从 " + from + " 变更为 " + target);
        }
        ResourceCategoryAttribute patch = new ResourceCategoryAttribute();
        patch.setId(current.getId());
        patch.setStatus(target);
        txService.transition(category.getCompanyId(), current, patch, reason, operator, key, fingerprint);
    }

    private ResourceCategoryAttribute requireAttribute(Long id) {
        Long attributeId = ValueFormats.requireId(id, "分类专属属性ID");
        ResourceCategoryAttribute attribute = attributeMapper.selectById(attributeId);
        if (attribute == null) {
            throw new ServiceException("分类专属属性不存在或无权访问");
        }
        return attribute;
    }

    private ResourceCategory requireCategory(Long categoryId) {
        ResourceCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("资源分类不存在");
        }
        return category;
    }

    private void assertCategoryWritable(OperatorContext operator, ResourceCategory category) {
        if (category.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), category.getCompanyId());
        }
    }

    private void requireAttributeUnique(Long categoryId, String fieldCode, Long excludeId) {
        var wrapper = Wrappers.<ResourceCategoryAttribute>lambdaQuery()
                .eq(ResourceCategoryAttribute::getCategoryId, categoryId)
                .eq(ResourceCategoryAttribute::getFieldCode, fieldCode);
        if (excludeId != null) {
            wrapper.ne(ResourceCategoryAttribute::getId, excludeId);
        }
        Long count = attributeMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("该分类下属性编码已存在");
        }
    }

    private static AttributeValues parseValues(String fieldCode, String fieldName, String fieldType,
                                               Integer isRequired, Integer isVisible,
                                               String validationConfig, String defaultValue,
                                               String priorityLevel) {
        AttributeValues values = new AttributeValues();
        values.code = ValueFormats.requireText(fieldCode, "属性编码", ResourceAttributeConstants.CODE_MAX_LEN);
        values.name = ValueFormats.requireText(fieldName, "属性名称", ResourceAttributeConstants.NAME_MAX_LEN);
        values.fieldType = ResourceSupport.normalizeStatus(fieldType, ResourceAttributeConstants.FIELD_TYPES,
                "属性类型");
        values.isRequired = ResourceSupport.normalizeFlag(isRequired, 0, "是否必填");
        values.isVisible = ResourceSupport.normalizeFlag(isVisible, 1, "是否显示");
        values.validationConfig = ResourceSupport.normalizeJsonOrNull(validationConfig, "校验配置");
        values.defaultValue = ValueFormats.trimToNull(defaultValue,
                ResourceAttributeConstants.DEFAULT_VALUE_MAX_LEN, "默认值");
        values.priorityLevel = ResourceSupport.normalizePriorityLevel(priorityLevel);
        return values;
    }

    private ResourceCategoryAttributeVO toVO(ResourceCategoryAttribute attribute) {
        ResourceCategoryAttributeVO vo = new ResourceCategoryAttributeVO();
        vo.setId(ValueFormats.id(attribute.getId()));
        vo.setCategoryId(ValueFormats.id(attribute.getCategoryId()));
        vo.setFieldCode(attribute.getFieldCode());
        vo.setFieldName(attribute.getFieldName());
        vo.setFieldType(attribute.getFieldType());
        vo.setIsRequired(attribute.getIsRequired());
        vo.setIsVisible(attribute.getIsVisible());
        vo.setValidationConfig(attribute.getValidationConfig());
        vo.setDefaultValue(attribute.getDefaultValue());
        vo.setPriorityLevel(attribute.getPriorityLevel());
        vo.setVersionNo(attribute.getVersionNo());
        vo.setStatus(attribute.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(attribute.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(attribute.getUpdatedAt()));
        return vo;
    }

    private static final class AttributeValues {
        private String code;
        private String name;
        private String fieldType;
        private int isRequired;
        private int isVisible;
        private String validationConfig;
        private String defaultValue;
        private String priorityLevel;
    }
}
