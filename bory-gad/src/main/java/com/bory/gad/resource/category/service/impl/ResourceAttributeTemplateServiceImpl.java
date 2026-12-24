package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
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
 * <p>模板编码全局唯一；归属范围统一归一为 GROUP。
 * 状态流转 DRAFT → ACTIVE → DISABLED → ACTIVE，已停用模板不可修改。
 */
@Service
public class ResourceAttributeTemplateServiceImpl implements IResourceAttributeTemplateService {

    private static final String BIZ = ResourceAttributeTemplateTxService.BIZ;

    private final ResourceAttributeTemplateTxService txService;

    private final ResourceAttributeTemplateMapper templateMapper;

    private final IdempotencyGuard idempotencyGuard;


    public ResourceAttributeTemplateServiceImpl(ResourceAttributeTemplateTxService txService,
                                                ResourceAttributeTemplateMapper templateMapper,
                                                IdempotencyGuard idempotencyGuard) {
        this.txService = txService;
        this.templateMapper = templateMapper;
        this.idempotencyGuard = idempotencyGuard;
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
    public ResourceAttributeTemplateVO detail( Long id) {
        return toVO(requireAccessible( id));
    }

    @Override
    public String create(ResourceAttributeTemplateUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = ResourceSupport.normalizeScopeType(request.getScopeType(),
                ResourceAttributeConstants.SCOPE_TYPES);
        String code = ValueFormats.requireText(request.getTemplateCode(), "模板编码",
                ResourceAttributeConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getTemplateName(), "模板名称",
                ResourceAttributeConstants.NAME_MAX_LEN);
        String description = ValueFormats.trimToNull(request.getDescription(),
                ResourceAttributeConstants.DESCRIPTION_MAX_LEN, "模板说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_CREATE,
                code, name, scopeType, ResourceSupport.str(description)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(code, null);
        ResourceAttributeTemplate template = new ResourceAttributeTemplate();
        template.setTemplateCode(code);
        template.setTemplateName(name);
        template.setScopeType(scopeType);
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
        String code = ValueFormats.requireText(request.getTemplateCode(), "模板编码",
                ResourceAttributeConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getTemplateName(), "模板名称",
                ResourceAttributeConstants.NAME_MAX_LEN);
        String description = ValueFormats.trimToNull(request.getDescription(),
                ResourceAttributeConstants.DESCRIPTION_MAX_LEN, "模板说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceAttributeConstants.ACTION_UPDATE,
                ResourceSupport.str(id), code, name, scopeType,
                ResourceSupport.str(description)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAttributeTemplate current = templateMapper.selectById(id);
        if (current == null) {
            throw new ServiceException("属性模板不存在或无权访问");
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
        patch.setDescription(description);
        patch.setStatus(current.getStatus());
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        txService.update(current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus( Long id, ResourceStatusRequest request, String rawKey) {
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
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "STATUS", ResourceSupport.str(templateId), target,
                ResourceSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAttributeTemplate current = requireAccessible( templateId);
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
        txService.transition( current, patch, actionCode, reason, operator,
                key, fingerprint);
    }

    private ResourceAttributeTemplate requireAccessible( Long id) {
        Long templateId = ValueFormats.requireId(id, "属性模板ID");
        ResourceAttributeTemplate template = templateMapper.selectById(templateId);
        if (template == null) {
            throw new ServiceException("属性模板不存在或无权访问");
        }
        return template;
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
