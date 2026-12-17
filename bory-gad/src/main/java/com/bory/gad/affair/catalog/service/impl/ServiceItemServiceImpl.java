package com.bory.gad.affair.catalog.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceCategory;
import com.bory.gad.affair.catalog.domain.ServiceItem;
import com.bory.gad.affair.catalog.domain.ServiceItemRequirement;
import com.bory.gad.affair.catalog.dto.ServiceItemQuery;
import com.bory.gad.affair.catalog.dto.ServiceItemRequirementInput;
import com.bory.gad.affair.catalog.dto.ServiceItemUpsertRequest;
import com.bory.gad.affair.catalog.mapper.ServiceCategoryMapper;
import com.bory.gad.affair.catalog.mapper.ServiceItemMapper;
import com.bory.gad.affair.catalog.mapper.ServiceItemRequirementMapper;
import com.bory.gad.affair.catalog.service.IServiceItemService;
import com.bory.gad.affair.catalog.vo.ServiceItemRequirementVO;
import com.bory.gad.affair.catalog.vo.ServiceItemVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政服务项目编排（GAD-09.2）。
 *
 * <p>服务编码同公司唯一；必须选择同公司启用中的分类；办理要求按项目整体替换维护（先删后插）；
 * 项目启停与要求维护均要求幂等键与 CAS 校验。
 */
@Service
public class ServiceItemServiceImpl implements IServiceItemService {

    private static final String BIZ = ServiceItemTxService.BIZ;

    private final ServiceItemTxService txService;

    private final ServiceItemMapper itemMapper;

    private final ServiceItemRequirementMapper requirementMapper;

    private final ServiceCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ServiceItemServiceImpl(ServiceItemTxService txService, ServiceItemMapper itemMapper,
                                  ServiceItemRequirementMapper requirementMapper,
                                  ServiceCategoryMapper categoryMapper, IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.itemMapper = itemMapper;
        this.requirementMapper = requirementMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ServiceItemVO> page(ServiceItemQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ServiceItem> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ServiceItem>lambdaQuery()
                .eq(ServiceItem::getCompanyId, companyId)
                .eq(query.getCategoryId() != null, ServiceItem::getCategoryId, query.getCategoryId())
                .eq(StringUtils.hasText(query.getStatus()), ServiceItem::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getServiceChannel()), ServiceItem::getServiceChannel,
                        trim(query.getServiceChannel()))
                .orderByAsc(ServiceItem::getSortOrder)
                .orderByAsc(ServiceItem::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ServiceItem::getServiceCode, kw).or()
                    .like(ServiceItem::getServiceName, kw));
        }
        IPage<ServiceItem> source = itemMapper.selectPage(page, wrapper);
        Page<ServiceItemVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(item -> toVO(item, null)).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ServiceItemVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        ServiceItem item = require(company, id);
        List<ServiceItemRequirement> requirements = requirementMapper.selectList(
                Wrappers.<ServiceItemRequirement>lambdaQuery()
                        .eq(ServiceItemRequirement::getServiceItemId, item.getId())
                        .orderByAsc(ServiceItemRequirement::getSortOrder)
                        .orderByAsc(ServiceItemRequirement::getId));
        return toVO(item, requirements == null ? new ArrayList<>()
                : requirements.stream().map(this::toRequirementVO).collect(Collectors.toList()));
    }

    @Override
    public String create(ServiceItemUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ServiceCatalogConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String code = ValueFormats.requireText(request.getServiceCode(), "服务编码", 64);
        String name = ValueFormats.requireText(request.getServiceName(), "服务名称", 128);
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "服务分类");
        requireActiveCategory(companyId, categoryId);
        String description = ValueFormats.trimToNull(request.getServiceDescription(), 2000, "服务说明");
        String channel = normalizeChannel(request.getServiceChannel());
        BigDecimal expectedHours = validateExpectedHours(request.getExpectedHours());
        Integer requireConfirmation = normalizeFlag(request.getRequireConfirmation(), 1, "是否需要申请人确认");
        Integer requireReview = normalizeFlag(request.getRequireReview(), 0, "是否需要审核");
        String status = normalizeStatus(request.getStatus(), ServiceCatalogConstants.STATUS_ACTIVE);
        requireCodeUnique(companyId, code, null);
        ServiceItem item = new ServiceItem();
        item.setCompanyId(companyId);
        item.setServiceCode(code);
        item.setServiceName(name);
        item.setCategoryId(categoryId);
        item.setServiceDescription(description);
        item.setServiceChannel(channel);
        item.setHandlingDepartmentId(request.getHandlingDepartmentId());
        item.setDefaultHandlerId(request.getDefaultHandlerId());
        item.setExpectedHours(expectedHours);
        item.setRequireConfirmation(requireConfirmation);
        item.setRequireReview(requireReview);
        item.setStatus(status);
        item.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        item.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
        return String.valueOf(txService.create(item, operator, key, fingerprint));
    }

    @Override
    public void update(ServiceItemUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少服务项目ID");
        }
        String fingerprint = fingerprint(ServiceCatalogConstants.ACTION_UPDATE, companyId, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceItem current = require(companyId, request.getId());
        String code = ValueFormats.requireText(request.getServiceCode(), "服务编码", 64);
        String name = ValueFormats.requireText(request.getServiceName(), "服务名称", 128);
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "服务分类");
        requireActiveCategory(companyId, categoryId);
        String description = ValueFormats.trimToNull(request.getServiceDescription(), 2000, "服务说明");
        String channel = normalizeChannel(request.getServiceChannel());
        BigDecimal expectedHours = validateExpectedHours(request.getExpectedHours());
        Integer requireConfirmation = normalizeFlag(request.getRequireConfirmation(), 1, "是否需要申请人确认");
        Integer requireReview = normalizeFlag(request.getRequireReview(), 0, "是否需要审核");
        requireCodeUnique(companyId, code, current.getId());
        ServiceItem patch = new ServiceItem();
        patch.setId(current.getId());
        patch.setServiceCode(code);
        patch.setServiceName(name);
        patch.setCategoryId(categoryId);
        patch.setServiceDescription(description);
        patch.setServiceChannel(channel);
        patch.setHandlingDepartmentId(request.getHandlingDepartmentId());
        patch.setDefaultHandlerId(request.getDefaultHandlerId());
        patch.setExpectedHours(expectedHours);
        patch.setRequireConfirmation(requireConfirmation);
        patch.setRequireReview(requireReview);
        patch.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        patch.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void enable(Long companyId, Long id, String reason, String rawKey) {
        setStatus(companyId, id, ServiceCatalogConstants.STATUS_ACTIVE, ServiceCatalogConstants.ACTION_ENABLE,
                reason, rawKey);
    }

    @Override
    public void disable(Long companyId, Long id, String reason, String rawKey) {
        setStatus(companyId, id, ServiceCatalogConstants.STATUS_INACTIVE, ServiceCatalogConstants.ACTION_DISABLE,
                reason, rawKey);
    }

    @Override
    public List<ServiceItemRequirementVO> requirements(Long companyId, Long itemId) {
        Long company = requireCompany(companyId);
        ServiceItem item = require(company, itemId);
        List<ServiceItemRequirement> requirements = requirementMapper.selectList(
                Wrappers.<ServiceItemRequirement>lambdaQuery()
                        .eq(ServiceItemRequirement::getServiceItemId, item.getId())
                        .orderByAsc(ServiceItemRequirement::getSortOrder)
                        .orderByAsc(ServiceItemRequirement::getId));
        if (requirements == null) {
            return new ArrayList<>();
        }
        return requirements.stream().map(this::toRequirementVO).collect(Collectors.toList());
    }

    @Override
    public void replaceRequirements(Long companyIdRaw, Long itemId, List<ServiceItemRequirementInput> inputs,
                                    String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (inputs == null) {
            throw new ServiceException("请求体不能为空");
        }
        String fingerprint = fingerprint(ServiceCatalogConstants.ACTION_REQUIREMENT_REPLACE, companyId, itemId,
                inputs);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceItem item = require(companyId, itemId);
        List<ServiceItemRequirement> rows = buildRequirements(inputs);
        txService.replaceRequirements(companyId, item, rows, operator, key, fingerprint);
    }

    private void setStatus(Long companyIdRaw, Long id, String targetStatus, String actionCode, String reason,
                           String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (id == null) {
            throw new ServiceException("缺少服务项目ID");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, actionCode, str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceItem current = require(companyId, id);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException(ServiceCatalogConstants.STATUS_ACTIVE.equals(targetStatus)
                    ? "服务项目已处于启用状态" : "服务项目已处于停用状态");
        }
        String reasonText = ValueFormats.trimToNull(reason, 1000, "操作原因");
        ServiceItem patch = new ServiceItem();
        patch.setStatus(targetStatus);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.toggle(companyId, current, patch, actionCode, reasonText, operator, key, fingerprint);
    }

    private void requireActiveCategory(Long companyId, Long categoryId) {
        ServiceCategory category = categoryMapper.selectOne(Wrappers.<ServiceCategory>lambdaQuery()
                .eq(ServiceCategory::getCompanyId, companyId)
                .eq(ServiceCategory::getId, categoryId)
                .last("LIMIT 1"));
        if (category == null) {
            throw new ServiceException("服务分类不存在或不属于当前公司");
        }
        if (!ServiceCatalogConstants.STATUS_ACTIVE.equals(category.getStatus())) {
            throw new ServiceException("服务分类已停用，不能选择");
        }
    }

    private void requireCodeUnique(Long companyId, String code, Long excludeId) {
        Long count = itemMapper.selectCount(Wrappers.<ServiceItem>lambdaQuery()
                .eq(ServiceItem::getCompanyId, companyId)
                .eq(ServiceItem::getServiceCode, code)
                .ne(excludeId != null, ServiceItem::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("服务项目编码已存在");
        }
    }

    private List<ServiceItemRequirement> buildRequirements(List<ServiceItemRequirementInput> inputs) {
        List<ServiceItemRequirement> rows = new ArrayList<>();
        int index = 0;
        for (ServiceItemRequirementInput input : inputs) {
            if (input == null) {
                throw new ServiceException("办理要求不能为空");
            }
            index++;
            String type = ValueFormats.requireText(input.getRequirementType(), "要求类型", 24)
                    .toUpperCase();
            if (!ServiceCatalogConstants.REQUIREMENT_TYPES.contains(type)) {
                throw new ServiceException("要求类型不正确，仅支持 MATERIAL/INFORMATION/CONDITION/OTHER");
            }
            ServiceItemRequirement row = new ServiceItemRequirement();
            row.setRequirementType(type);
            row.setRequirementName(ValueFormats.requireText(input.getRequirementName(), "要求名称", 128));
            row.setRequirementDesc(ValueFormats.trimToNull(input.getRequirementDesc(), 1000, "要求说明"));
            row.setIsRequired(normalizeFlag(input.getIsRequired(), 1, "是否必需"));
            row.setSortOrder(input.getSortOrder() == null ? index : input.getSortOrder());
            rows.add(row);
        }
        return rows;
    }

    private ServiceItem require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少服务项目ID");
        }
        ServiceItem current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("服务项目不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, ServiceItemUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(trim(request.getServiceCode()), trim(request.getServiceName()),
                    str(request.getCategoryId()), trim(request.getServiceDescription()),
                    trim(request.getServiceChannel()), str(request.getHandlingDepartmentId()),
                    str(request.getDefaultHandlerId()), str(request.getExpectedHours()),
                    str(request.getRequireConfirmation()), str(request.getRequireReview()),
                    trim(request.getStatus()), str(request.getSortOrder()), trim(request.getRemark())));
        }
        return RequestFingerprint.of(parts);
    }

    private String fingerprint(String action, Long companyId, Long itemId, List<ServiceItemRequirementInput> inputs) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(itemId)));
        for (ServiceItemRequirementInput input : inputs) {
            if (input == null) {
                parts.add("null");
                continue;
            }
            parts.addAll(Arrays.asList(trim(input.getRequirementType()), trim(input.getRequirementName()),
                    trim(input.getRequirementDesc()), str(input.getIsRequired()), str(input.getSortOrder())));
        }
        return RequestFingerprint.of(parts);
    }

    private ServiceItemRequirementVO toRequirementVO(ServiceItemRequirement requirement) {
        ServiceItemRequirementVO vo = new ServiceItemRequirementVO();
        vo.setId(ValueFormats.id(requirement.getId()));
        vo.setServiceItemId(ValueFormats.id(requirement.getServiceItemId()));
        vo.setRequirementType(requirement.getRequirementType());
        vo.setRequirementName(requirement.getRequirementName());
        vo.setRequirementDesc(requirement.getRequirementDesc());
        vo.setIsRequired(requirement.getIsRequired());
        vo.setSortOrder(requirement.getSortOrder());
        return vo;
    }

    private ServiceItemVO toVO(ServiceItem item, List<ServiceItemRequirementVO> requirements) {
        ServiceItemVO vo = new ServiceItemVO();
        vo.setId(ValueFormats.id(item.getId()));
        vo.setCompanyId(ValueFormats.id(item.getCompanyId()));
        vo.setServiceCode(item.getServiceCode());
        vo.setServiceName(item.getServiceName());
        vo.setCategoryId(ValueFormats.id(item.getCategoryId()));
        vo.setServiceDescription(item.getServiceDescription());
        vo.setServiceChannel(item.getServiceChannel());
        vo.setHandlingDepartmentId(ValueFormats.id(item.getHandlingDepartmentId()));
        vo.setDefaultHandlerId(ValueFormats.id(item.getDefaultHandlerId()));
        vo.setExpectedHours(item.getExpectedHours());
        vo.setRequireConfirmation(item.getRequireConfirmation());
        vo.setRequireReview(item.getRequireReview());
        vo.setStatus(item.getStatus());
        vo.setSortOrder(item.getSortOrder());
        vo.setRemark(item.getRemark());
        vo.setCreatedBy(ValueFormats.id(item.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(item.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(item.getUpdatedAt()));
        vo.setRequirements(requirements);
        return vo;
    }

    private static String normalizeChannel(String raw) {
        if (!StringUtils.hasText(raw)) {
            return ServiceCatalogConstants.CHANNEL_INTERNAL;
        }
        String channel = raw.trim().toUpperCase();
        if (!ServiceCatalogConstants.SERVICE_CHANNELS.contains(channel)) {
            throw new ServiceException("服务渠道不正确，仅支持 INTERNAL/ONLINE/OFFLINE/BOTH");
        }
        return channel;
    }

    private static BigDecimal validateExpectedHours(BigDecimal expectedHours) {
        if (expectedHours != null && expectedHours.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("参考处理时长不能为负数");
        }
        return expectedHours;
    }

    private static Integer normalizeFlag(Integer value, int fallback, String fieldName) {
        if (value == null) {
            return fallback;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(fieldName + "只能为 0 或 1");
        }
        return value;
    }

    private static String normalizeStatus(String raw, String fallback) {
        if (!StringUtils.hasText(raw)) {
            return fallback;
        }
        String status = raw.trim().toUpperCase();
        if (!ServiceCatalogConstants.ALL_STATUSES.contains(status)) {
            throw new ServiceException("项目状态不正确，仅支持 ACTIVE/INACTIVE");
        }
        return status;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
