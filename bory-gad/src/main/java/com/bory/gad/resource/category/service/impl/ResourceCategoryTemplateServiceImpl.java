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
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryTemplate;
import com.bory.gad.resource.category.dto.ResourceCategoryTemplateQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryTemplateMapper;
import com.bory.gad.resource.category.service.IResourceCategoryTemplateService;
import com.bory.gad.resource.category.vo.ResourceCategoryTemplateVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 分类与属性模板绑定编排（gad_resource_category_template）。
 *
 * <p>同一分类与模板只能绑定一次；(category_id, template_id) 唯一。模板为公司级时分类必须同公司；
 * 状态在 ACTIVE / DISABLED 之间切换，生效区间不得倒挂。
 */
@Service
public class ResourceCategoryTemplateServiceImpl implements IResourceCategoryTemplateService {

    private static final String BIZ = ResourceCategoryTemplateTxService.BIZ;

    private final ResourceCategoryTemplateTxService txService;

    private final ResourceCategoryTemplateMapper bindingMapper;

    private final ResourceCategoryMapper categoryMapper;

    private final ResourceAttributeTemplateMapper templateMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceCategoryTemplateServiceImpl(ResourceCategoryTemplateTxService txService,
                                               ResourceCategoryTemplateMapper bindingMapper,
                                               ResourceCategoryMapper categoryMapper,
                                               ResourceAttributeTemplateMapper templateMapper,
                                               IdempotencyGuard idempotencyGuard,
                                               CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.bindingMapper = bindingMapper;
        this.categoryMapper = categoryMapper;
        this.templateMapper = templateMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ResourceCategoryTemplateVO> page(ResourceCategoryTemplateQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceCategoryTemplate> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceCategoryTemplate>lambdaQuery()
                .eq(query.getCategoryId() != null, ResourceCategoryTemplate::getCategoryId,
                        query.getCategoryId())
                .eq(query.getTemplateId() != null, ResourceCategoryTemplate::getTemplateId,
                        query.getTemplateId())
                .eq(StringUtils.hasText(query.getBindingScope()), ResourceCategoryTemplate::getBindingScope,
                        ResourceSupport.upperOrNull(query.getBindingScope()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceCategoryTemplate::getStatus,
                        ResourceSupport.upperOrNull(query.getStatus()))
                .orderByAsc(ResourceCategoryTemplate::getSortOrder)
                .orderByAsc(ResourceCategoryTemplate::getId);
        IPage<ResourceCategoryTemplate> source = bindingMapper.selectPage(page, wrapper);
        Page<ResourceCategoryTemplateVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceCategoryTemplateVO detail(Long id) {
        return toVO(requireBinding(id));
    }

    @Override
    public String create(ResourceCategoryTemplateUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "资源分类ID");
        Long templateId = ValueFormats.requireId(request.getTemplateId(), "属性模板ID");
        ResourceCategory category = requireCategory(categoryId);
        ResourceAttributeTemplate template = requireTemplate(templateId);
        assertBindingScope(operator, category, template);
        String bindingScopeParam = normalizeBindingScope(request.getBindingScope());
        int sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        ResourceSupport.validateEffectiveRange(request.getEffectiveFrom(), request.getEffectiveTo());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_CREATE,
                ResourceSupport.str(categoryId), ResourceSupport.str(templateId), bindingScopeParam,
                ResourceSupport.str(sortOrder), ResourceSupport.str(request.getEffectiveFrom()),
                ResourceSupport.str(request.getEffectiveTo())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireBindingUnique(categoryId, templateId, null);
        ResourceCategoryTemplate binding = new ResourceCategoryTemplate();
        binding.setCategoryId(categoryId);
        binding.setTemplateId(templateId);
        binding.setBindingScope(bindingScopeParam);
        binding.setSortOrder(sortOrder);
        binding.setEffectiveFrom(request.getEffectiveFrom());
        binding.setEffectiveTo(request.getEffectiveTo());
        binding.setStatus(ResourceAttributeConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(category.getCompanyId(), binding, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceCategoryTemplateUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long bindingId = ValueFormats.requireId(request.getId(), "分类模板绑定ID");
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "资源分类ID");
        Long templateId = ValueFormats.requireId(request.getTemplateId(), "属性模板ID");
        String bindingScopeParam = normalizeBindingScope(request.getBindingScope());
        int sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        ResourceSupport.validateEffectiveRange(request.getEffectiveFrom(), request.getEffectiveTo());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_UPDATE,
                ResourceSupport.str(bindingId), ResourceSupport.str(categoryId),
                ResourceSupport.str(templateId), bindingScopeParam, ResourceSupport.str(sortOrder),
                ResourceSupport.str(request.getEffectiveFrom()), ResourceSupport.str(request.getEffectiveTo())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategoryTemplate current = requireBinding(bindingId);
        ResourceCategory currentCategory = requireCategory(current.getCategoryId());
        ResourceAttributeTemplate currentTemplate = requireTemplate(current.getTemplateId());
        assertCurrentWritable(operator, currentCategory, currentTemplate);
        ResourceCategory category = requireCategory(categoryId);
        ResourceAttributeTemplate template = requireTemplate(templateId);
        assertBindingScope(operator, category, template);
        if (!current.getCategoryId().equals(categoryId) || !current.getTemplateId().equals(templateId)) {
            requireBindingUnique(categoryId, templateId, bindingId);
        }
        ResourceCategoryTemplate patch = new ResourceCategoryTemplate();
        patch.setId(current.getId());
        patch.setCategoryId(categoryId);
        patch.setTemplateId(templateId);
        patch.setBindingScope(bindingScopeParam);
        patch.setSortOrder(sortOrder);
        patch.setEffectiveFrom(request.getEffectiveFrom());
        patch.setEffectiveTo(request.getEffectiveTo());
        patch.setStatus(current.getStatus());
        Long auditCompanyId = category.getCompanyId() != null
                ? category.getCompanyId() : currentCategory.getCompanyId();
        txService.update(auditCompanyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long id, ResourceStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long bindingId = ValueFormats.requireId(id, "分类模板绑定ID");
        String target = ResourceSupport.normalizeStatus(
                ResourceSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                ResourceAttributeConstants.ACTIVE_STATUSES, "分类模板绑定目标状态");
        String reason = ValueFormats.trimToNull(
                ResourceSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                ResourceAttributeConstants.REASON_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "STATUS",
                ResourceSupport.str(bindingId), target, ResourceSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategoryTemplate current = requireBinding(bindingId);
        ResourceCategory category = requireCategory(current.getCategoryId());
        if (category.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), category.getCompanyId());
        }
        String from = current.getStatus();
        if (target.equals(from)) {
            throw new ServiceException("分类模板绑定状态不能从 " + from + " 变更为 " + target);
        }
        boolean allowed = (ResourceAttributeConstants.STATUS_ACTIVE.equals(from)
                && ResourceAttributeConstants.STATUS_DISABLED.equals(target))
                || (ResourceAttributeConstants.STATUS_DISABLED.equals(from)
                && ResourceAttributeConstants.STATUS_ACTIVE.equals(target));
        if (!allowed) {
            throw new ServiceException("分类模板绑定状态不允许从 " + from + " 变更为 " + target);
        }
        ResourceCategoryTemplate patch = new ResourceCategoryTemplate();
        patch.setId(current.getId());
        patch.setStatus(target);
        txService.transition(category.getCompanyId(), current, patch, reason, operator, key, fingerprint);
    }

    private ResourceCategoryTemplate requireBinding(Long id) {
        Long bindingId = ValueFormats.requireId(id, "分类模板绑定ID");
        ResourceCategoryTemplate binding = bindingMapper.selectById(bindingId);
        if (binding == null) {
            throw new ServiceException("分类模板绑定不存在或无权访问");
        }
        return binding;
    }

    private ResourceCategory requireCategory(Long categoryId) {
        ResourceCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("资源分类不存在");
        }
        return category;
    }

    private ResourceAttributeTemplate requireTemplate(Long templateId) {
        ResourceAttributeTemplate template = templateMapper.selectById(templateId);
        if (template == null) {
            throw new ServiceException("属性模板不存在");
        }
        return template;
    }

    private void assertCurrentWritable(OperatorContext operator, ResourceCategory category,
                                       ResourceAttributeTemplate template) {
        if (category.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), category.getCompanyId());
        }
        if (template.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), template.getCompanyId());
        }
    }

    private void assertBindingScope(OperatorContext operator, ResourceCategory category,
                                    ResourceAttributeTemplate template) {
        assertCurrentWritable(operator, category, template);
        if (template.getCompanyId() != null
                && !template.getCompanyId().equals(category.getCompanyId())) {
            throw new ServiceException("分类与属性模板所属公司不一致");
        }
    }

    private static String normalizeBindingScope(String value) {
        String normalized = ResourceSupport.upperOrNull(value);
        if (normalized == null) {
            return ResourceAttributeConstants.DEFAULT_BINDING_SCOPE;
        }
        if (!ResourceAttributeConstants.BINDING_SCOPES.contains(normalized)) {
            throw new ServiceException("绑定范围不正确：" + normalized);
        }
        return normalized;
    }

    private void requireBindingUnique(Long categoryId, Long templateId, Long excludeId) {
        var wrapper = Wrappers.<ResourceCategoryTemplate>lambdaQuery()
                .eq(ResourceCategoryTemplate::getCategoryId, categoryId)
                .eq(ResourceCategoryTemplate::getTemplateId, templateId);
        if (excludeId != null) {
            wrapper.ne(ResourceCategoryTemplate::getId, excludeId);
        }
        Long count = bindingMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("该分类已绑定该属性模板");
        }
    }

    private ResourceCategoryTemplateVO toVO(ResourceCategoryTemplate binding) {
        ResourceCategoryTemplateVO vo = new ResourceCategoryTemplateVO();
        vo.setId(ValueFormats.id(binding.getId()));
        vo.setCategoryId(ValueFormats.id(binding.getCategoryId()));
        vo.setTemplateId(ValueFormats.id(binding.getTemplateId()));
        vo.setBindingScope(binding.getBindingScope());
        vo.setSortOrder(binding.getSortOrder());
        vo.setEffectiveFrom(ValueFormats.dateTime(binding.getEffectiveFrom()));
        vo.setEffectiveTo(ValueFormats.dateTime(binding.getEffectiveTo()));
        vo.setStatus(binding.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(binding.getCreatedAt()));
        return vo;
    }
}
