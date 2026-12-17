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
import com.bory.gad.resource.category.dto.ResourceAttributeTemplateQuery;
import com.bory.gad.resource.category.dto.ResourceAttributeTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import com.bory.gad.resource.category.service.IResourceAttributeTemplateService;
import com.bory.gad.resource.category.vo.ResourceAttributeTemplateVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 属性模板配置编排（gad_resource_attribute_template）。
 *
 * <p>模板编码全局唯一；GROUP 级公司为空，COMPANY 级必须落在当前操作人可写公司内；
 * 状态流转 DRAFT → ACTIVE → DISABLED → ACTIVE，已停用模板不可修改。
 */
@Service
public class ResourceAttributeTemplateServiceImpl implements IResourceAttributeTemplateService {

    private static final String BIZ = ResourceAttributeTemplateTxService.BIZ;

    private final ResourceAttributeTemplateTxService txService;

    private final ResourceAttributeTemplateMapper templateMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceAttributeTemplateServiceImpl(ResourceAttributeTemplateTxService txService,
                                                ResourceAttributeTemplateMapper templateMapper,
                                                IdempotencyGuard idempotencyGuard,
                                                CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.templateMapper = templateMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ResourceAttributeTemplateVO> page(ResourceAttributeTemplateQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceAttributeTemplate> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceAttributeTemplate>lambdaQuery()
                .eq(StringUtils.hasText(query.getScopeType()), ResourceAttributeTemplate::getScopeType,
                        ResourceSupport.upperOrNull(query.getScopeType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceAttributeTemplate::getStatus,
                        ResourceSupport.upperOrNull(query.getStatus()))
                .orderByDesc(ResourceAttributeTemplate::getCreatedAt)
                .orderByDesc(ResourceAttributeTemplate::getId);
        if (query.getCompanyId() != null) {
            Long companyId = query.getCompanyId();
            wrapper.and(w -> w.eq(ResourceAttributeTemplate::getScopeType,
                            ResourceAttributeConstants.SCOPE_GROUP)
                    .or().eq(ResourceAttributeTemplate::getCompanyId, companyId));
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceAttributeTemplate::getTemplateCode, kw)
                    .or().like(ResourceAttributeTemplate::getTemplateName, kw));
        }
        IPage<ResourceAttributeTemplate> source = templateMapper.selectPage(page, wrapper);
        Page<ResourceAttributeTemplateVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceAttributeTemplateVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    @Override
    public String create(ResourceAttributeTemplateUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = ResourceSupport.normalizeScopeType(request.getScopeType(),
                ResourceAttributeConstants.SCOPE_TYPES);
        Long companyId = resolveCompany(operator, scopeType, request.getCompanyId());
        String code = ValueFormats.requireText(request.getTemplateCode(), "模板编码",
                ResourceAttributeConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getTemplateName(), "模板名称",
                ResourceAttributeConstants.NAME_MAX_LEN);
        String description = ValueFormats.trimToNull(request.getDescription(),
                ResourceAttributeConstants.DESCRIPTION_MAX_LEN, "模板说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_CREATE,
                code, name, scopeType, ResourceSupport.str(companyId), ResourceSupport.str(description)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(code, null);
        ResourceAttributeTemplate template = new ResourceAttributeTemplate();
        template.setTemplateCode(code);
        template.setTemplateName(name);
        template.setScopeType(scopeType);
        template.setCompanyId(companyId);
        template.setDescription(description);
        template.setStatus(ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT);
        template.setVersionNo(1);
        template.setCreatedBy(operator.getOperatorId());
        template.setUpdatedBy(operator.getOperatorId());
        return String.valueOf(txService.create(template, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceAttributeTemplateUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long id = ValueFormats.requireId(request.getId(), "属性模板ID");
        String scopeType = ResourceSupport.normalizeScopeType(request.getScopeType(),
                ResourceAttributeConstants.SCOPE_TYPES);
        Long companyId = resolveCompany(operator, scopeType, request.getCompanyId());
        String code = ValueFormats.requireText(request.getTemplateCode(), "模板编码",
                ResourceAttributeConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getTemplateName(), "模板名称",
                ResourceAttributeConstants.NAME_MAX_LEN);
        String description = ValueFormats.trimToNull(request.getDescription(),
                ResourceAttributeConstants.DESCRIPTION_MAX_LEN, "模板说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_UPDATE,
                ResourceSupport.str(id), code, name, scopeType, ResourceSupport.str(companyId),
                ResourceSupport.str(description)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAttributeTemplate current = templateMapper.selectById(id);
        if (current == null) {
            throw new ServiceException("属性模板不存在或无权访问");
        }
        if (current.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
            if (!current.getCompanyId().equals(companyId)) {
                throw new ServiceException("属性模板所属公司不允许修改");
            }
        }
        if (ResourceAttributeConstants.TEMPLATE_STATUS_DISABLED.equals(current.getStatus())) {
            throw new ServiceException("已停用的属性模板不可修改，当前状态：" + current.getStatus());
        }
        requireCodeUnique(code, current.getId());
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        ResourceAttributeTemplate patch = new ResourceAttributeTemplate();
        patch.setId(current.getId());
        patch.setTemplateCode(code);
        patch.setTemplateName(name);
        patch.setScopeType(scopeType);
        patch.setCompanyId(companyId);
        patch.setDescription(description);
        patch.setStatus(current.getStatus());
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        txService.update(current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ResourceStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long templateId = ValueFormats.requireId(id, "属性模板ID");
        String target = ResourceSupport.normalizeStatus(
                ResourceSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                ResourceAttributeConstants.TEMPLATE_STATUSES, "属性模板目标状态");
        String reason = ValueFormats.trimToNull(
                ResourceSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                ResourceAttributeConstants.REASON_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "STATUS",
                ResourceSupport.str(companyId), ResourceSupport.str(templateId), target,
                ResourceSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAttributeTemplate current = requireAccessible(companyId, templateId);
        if (current.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        String from = current.getStatus();
        if (target.equals(from)) {
            throw new ServiceException("属性模板状态不能从 " + from + " 变更为 " + target);
        }
        String actionCode;
        if (ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT.equals(from)
                && ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE.equals(target)) {
            actionCode = ResourceAttributeConstants.ACTION_ACTIVATE;
        } else if (ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE.equals(from)
                && ResourceAttributeConstants.TEMPLATE_STATUS_DISABLED.equals(target)) {
            actionCode = ResourceAttributeConstants.ACTION_DISABLE;
        } else if (ResourceAttributeConstants.TEMPLATE_STATUS_DISABLED.equals(from)
                && ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE.equals(target)) {
            actionCode = ResourceAttributeConstants.ACTION_REACTIVATE;
        } else {
            throw new ServiceException("属性模板状态不允许从 " + from + " 变更为 " + target);
        }
        ResourceAttributeTemplate patch = new ResourceAttributeTemplate();
        patch.setId(current.getId());
        patch.setStatus(target);
        patch.setUpdatedBy(operator.getOperatorId());
        txService.transition(current.getCompanyId(), current, patch, actionCode, reason, operator,
                key, fingerprint);
    }

    private ResourceAttributeTemplate requireAccessible(Long companyId, Long id) {
        Long templateId = ValueFormats.requireId(id, "属性模板ID");
        ResourceAttributeTemplate template = templateMapper.selectById(templateId);
        if (template == null) {
            throw new ServiceException("属性模板不存在或无权访问");
        }
        if (template.getCompanyId() != null) {
            if (companyId == null || companyId <= 0L) {
                throw new ServiceException("缺少公司ID");
            }
            if (!template.getCompanyId().equals(companyId)) {
                throw new ServiceException("属性模板不存在或无权访问");
            }
        }
        return template;
    }

    private Long resolveCompany(OperatorContext operator, String scopeType, Long rawCompanyId) {
        if (ResourceAttributeConstants.SCOPE_GROUP.equals(scopeType)) {
            return null;
        }
        if (rawCompanyId == null || rawCompanyId <= 0L) {
            throw new ServiceException("公司级属性模板必须指定公司ID");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), rawCompanyId);
        return rawCompanyId;
    }

    private void requireCodeUnique(String code, Long excludeId) {
        var wrapper = Wrappers.<ResourceAttributeTemplate>lambdaQuery()
                .eq(ResourceAttributeTemplate::getTemplateCode, code);
        if (excludeId != null) {
            wrapper.ne(ResourceAttributeTemplate::getId, excludeId);
        }
        Long count = templateMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("模板编码已存在");
        }
    }

    private ResourceAttributeTemplateVO toVO(ResourceAttributeTemplate template) {
        ResourceAttributeTemplateVO vo = new ResourceAttributeTemplateVO();
        vo.setId(ValueFormats.id(template.getId()));
        vo.setTemplateCode(template.getTemplateCode());
        vo.setTemplateName(template.getTemplateName());
        vo.setScopeType(template.getScopeType());
        vo.setCompanyId(ValueFormats.id(template.getCompanyId()));
        vo.setDescription(template.getDescription());
        vo.setStatus(template.getStatus());
        vo.setVersionNo(template.getVersionNo());
        vo.setCreatedBy(ValueFormats.id(template.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(template.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(template.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(template.getUpdatedAt()));
        return vo;
    }
}
