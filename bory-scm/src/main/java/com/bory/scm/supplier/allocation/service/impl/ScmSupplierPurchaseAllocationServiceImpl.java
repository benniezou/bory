package com.bory.scm.supplier.allocation.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.allocation.constants.ScmSupplierAllocationConstants;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationItem;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicy;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicyVersion;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.AllocationItemInput;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.PolicyCreateRequest;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.PolicyQuery;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.PolicyVersionCreateRequest;
import com.bory.scm.supplier.allocation.mapper.ScmSupplierPurchaseAllocationItemMapper;
import com.bory.scm.supplier.allocation.mapper.ScmSupplierPurchaseAllocationPolicyMapper;
import com.bory.scm.supplier.allocation.mapper.ScmSupplierPurchaseAllocationPolicyVersionMapper;
import com.bory.scm.supplier.allocation.service.IScmSupplierPurchaseAllocationService;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.AllocationItemVO;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyDetailVO;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyVersionDetailVO;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyVersionVO;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualification;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReceive;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationReceiveMapper;

@Service
public class ScmSupplierPurchaseAllocationServiceImpl implements IScmSupplierPurchaseAllocationService
{
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final ScmSupplierPurchaseAllocationPolicyMapper policyMapper;
    private final ScmSupplierPurchaseAllocationPolicyVersionMapper versionMapper;
    private final ScmSupplierPurchaseAllocationItemMapper itemMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierSupplyQualificationMapper qualificationMapper;
    private final ScmSupplierSupplyQualificationReceiveMapper receiveMapper;
    private final ScmNumberService numberService;

    public ScmSupplierPurchaseAllocationServiceImpl(
            ScmSupplierPurchaseAllocationPolicyMapper policyMapper,
            ScmSupplierPurchaseAllocationPolicyVersionMapper versionMapper,
            ScmSupplierPurchaseAllocationItemMapper itemMapper, ScmSupplierMapper supplierMapper,
            ScmSupplierSupplyQualificationMapper qualificationMapper,
            ScmSupplierSupplyQualificationReceiveMapper receiveMapper, ScmNumberService numberService)
    {
        this.policyMapper = policyMapper;
        this.versionMapper = versionMapper;
        this.itemMapper = itemMapper;
        this.supplierMapper = supplierMapper;
        this.qualificationMapper = qualificationMapper;
        this.receiveMapper = receiveMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<PolicyVO> pagePolicies(Page<ScmSupplierPurchaseAllocationPolicy> page,
            PolicyQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPurchaseAllocationPolicy> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierPurchaseAllocationPolicy::getPolicyCode, keyword)
                        .or().like(ScmSupplierPurchaseAllocationPolicy::getPolicyName, keyword));
            }
            String scope = ScmSupplierConstants.upperOrNull(query.getAllocationScope());
            if (scope != null)
            {
                wrapper.eq(ScmSupplierPurchaseAllocationPolicy::getAllocationScope,
                        ScmSupplierAllocationConstants.requireOneOf(scope,
                                ScmSupplierAllocationConstants.ALLOCATION_SCOPES, "分配范围"));
            }
            String method = ScmSupplierConstants.upperOrNull(query.getAllocationMethod());
            if (method != null)
            {
                wrapper.eq(ScmSupplierPurchaseAllocationPolicy::getAllocationMethod,
                        ScmSupplierAllocationConstants.requireOneOf(method,
                                ScmSupplierAllocationConstants.ALLOCATION_METHODS, "份额分配方式"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getAllocationStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierPurchaseAllocationPolicy::getAllocationStatus,
                        ScmSupplierAllocationConstants.requireOneOf(status,
                                ScmSupplierAllocationConstants.POLICY_STATUSES, "份额策略状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierPurchaseAllocationPolicy::getCreatedAt)
                .orderByDesc(ScmSupplierPurchaseAllocationPolicy::getId);
        return policyMapper.selectPage(page, wrapper).convert(PolicyVO::from);
    }

    @Override
    public PolicyDetailVO policyDetail(Long policyId)
    {
        ScmSupplierPurchaseAllocationPolicy policy = policyMapper.selectById(policyId);
        if (policy == null)
        {
            throw new ServiceException("采购份额策略不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierPurchaseAllocationPolicyVersion version = null;
        if (policy.getCurrentVersionId() != null)
        {
            version = versionMapper.selectById(policy.getCurrentVersionId());
        }
        if (version == null)
        {
            List<ScmSupplierPurchaseAllocationPolicyVersion> versions = versionMapper
                    .selectByPolicyId(policyId);
            if (versions != null && !versions.isEmpty())
            {
                version = versions.get(0);
            }
        }
        List<ScmSupplierPurchaseAllocationItem> items = version == null ? List.of()
                : itemMapper.selectByVersionId(version.getId());
        return new PolicyDetailVO(PolicyVO.from(policy),
                version == null ? null : PolicyVersionVO.from(version),
                items == null ? List.of() : items.stream().map(AllocationItemVO::from).toList());
    }

    @Override
    public List<PolicyVersionVO> policyVersions(Long policyId)
    {
        ScmSupplierPurchaseAllocationPolicy policy = policyMapper.selectById(policyId);
        if (policy == null)
        {
            throw new ServiceException("采购份额策略不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPurchaseAllocationPolicyVersion> versions = versionMapper
                .selectByPolicyId(policyId);
        return versions == null ? List.of() : versions.stream().map(PolicyVersionVO::from).toList();
    }

    @Override
    public PolicyVersionDetailVO policyVersionDetail(Long versionId)
    {
        ScmSupplierPurchaseAllocationPolicyVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("采购份额策略版本不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPurchaseAllocationItem> items = itemMapper.selectByVersionId(versionId);
        return new PolicyVersionDetailVO(PolicyVersionVO.from(version),
                items == null ? List.of() : items.stream().map(AllocationItemVO::from).toList());
    }

    @Override
    @Transactional
    public PolicyDetailVO createPolicy(PolicyCreateRequest request, Long operatorId)
    {
        ScmSupplierAllocationConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("采购份额策略请求不能为空");
        }
        String name = ScmSupplierConstants.trimToNull(request.policyName());
        if (name == null)
        {
            throw new ServiceException("采购份额策略名称不能为空");
        }
        String scope = ScmSupplierAllocationConstants.requireOneOf(request.allocationScope(),
                ScmSupplierAllocationConstants.ALLOCATION_SCOPES, "分配范围");
        String method = ScmSupplierAllocationConstants.requireOneOf(request.allocationMethod(),
                ScmSupplierAllocationConstants.ALLOCATION_METHODS, "份额分配方式");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("采购份额策略失效时间必须晚于生效时间");
        }
        Long policyId = IdWorker.getId();
        Long versionId = IdWorker.getId();
        List<ScmSupplierPurchaseAllocationItem> items = buildItems(request.items(), versionId, now);
        ScmSupplierPurchaseAllocationPolicy policy = new ScmSupplierPurchaseAllocationPolicy();
        policy.setId(policyId);
        policy.setPolicyCode(numberService.next(ScmSupplierAllocationConstants.NUMBER_RULE_POLICY,
                policyId));
        policy.setPolicyName(name);
        policy.setAllocationScope(scope);
        policy.setAllocationMethod(method);
        policy.setAllocationStatus(ScmSupplierAllocationConstants.POLICY_DRAFT);
        policy.setEffectiveAt(effectiveAt);
        policy.setExpireAt(request.expireAt());
        policy.setDescription(ScmSupplierConstants.trimToNull(request.description()));
        policy.setCreatedBy(operatorId);
        policy.setCreatedAt(now);
        ScmSupplierPurchaseAllocationPolicyVersion version = buildVersion(policy, versionId, 1, method,
                scope, effectiveAt, request.expireAt(), items, now);
        try
        {
            policyMapper.insert(policy);
            versionMapper.insert(version);
            for (ScmSupplierPurchaseAllocationItem item : items)
            {
                itemMapper.insert(item);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("采购份额策略编码、版本或明细重复", HttpStatus.CONFLICT);
        }
        return new PolicyDetailVO(PolicyVO.from(policy), PolicyVersionVO.from(version),
                items.stream().map(AllocationItemVO::from).toList());
    }

    @Override
    @Transactional
    public PolicyDetailVO createPolicyVersion(Long policyId, PolicyVersionCreateRequest request,
            Long operatorId)
    {
        ScmSupplierAllocationConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("采购份额策略版本请求不能为空");
        }
        ScmSupplierPurchaseAllocationPolicy policy = policyMapper.selectByIdForUpdate(policyId);
        if (policy == null)
        {
            throw new ServiceException("采购份额策略不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierAllocationConstants.POLICY_DISABLED.equals(policy.getAllocationStatus()))
        {
            throw new ServiceException("采购份额策略已停用，不能创建新版本");
        }
        String scope = ScmSupplierAllocationConstants.requireOneOf(request.allocationScope(),
                ScmSupplierAllocationConstants.ALLOCATION_SCOPES, "分配范围");
        String method = ScmSupplierAllocationConstants.requireOneOf(request.allocationMethod(),
                ScmSupplierAllocationConstants.ALLOCATION_METHODS, "份额分配方式");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("采购份额策略失效时间必须晚于生效时间");
        }
        Long versionId = IdWorker.getId();
        List<ScmSupplierPurchaseAllocationItem> items = buildItems(request.items(), versionId, now);
        int versionNo = versionMapper.selectMaxVersionNo(policyId) + 1;
        ScmSupplierPurchaseAllocationPolicyVersion version = buildVersion(policy, versionId, versionNo,
                method, scope, effectiveAt, request.expireAt(), items, now);
        try
        {
            versionMapper.insert(version);
            for (ScmSupplierPurchaseAllocationItem item : items)
            {
                itemMapper.insert(item);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("采购份额策略版本或明细重复", HttpStatus.CONFLICT);
        }
        return new PolicyDetailVO(PolicyVO.from(policy), PolicyVersionVO.from(version),
                items.stream().map(AllocationItemVO::from).toList());
    }

    @Override
    @Transactional
    public PolicyDetailVO publishPolicyVersion(Long policyId, Long versionId, Long operatorId)
    {
        ScmSupplierAllocationConstants.requireOperator(operatorId);
        ScmSupplierPurchaseAllocationPolicy policy = policyMapper.selectByIdForUpdate(policyId);
        if (policy == null)
        {
            throw new ServiceException("采购份额策略不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierPurchaseAllocationPolicyVersion version = versionMapper
                .selectByIdForUpdate(versionId);
        if (version == null || !policyId.equals(version.getPolicyId()))
        {
            throw new ServiceException("采购份额策略版本不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierAllocationConstants.VERSION_DRAFT.equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅草稿状态的采购份额策略版本允许发布");
        }
        if (ScmSupplierAllocationConstants.POLICY_DISABLED.equals(policy.getAllocationStatus()))
        {
            throw new ServiceException("采购份额策略已停用，不能发布版本");
        }
        List<ScmSupplierPurchaseAllocationItem> items = itemMapper.selectByVersionId(versionId);
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("采购份额策略明细不能为空");
        }
        String method = ScmSupplierAllocationConstants.requireOneOf(version.getAllocationMethod(),
                ScmSupplierAllocationConstants.ALLOCATION_METHODS, "份额分配方式");
        LocalDateTime now = LocalDateTime.now();
        validateItemsForPublish(method, items, now);
        List<ScmSupplierPurchaseAllocationPolicyVersion> actives = versionMapper
                .selectActiveByPolicyIdForUpdate(policyId);
        if (actives != null)
        {
            for (ScmSupplierPurchaseAllocationPolicyVersion active : actives)
            {
                if (active != null && !active.getId().equals(versionId))
                {
                    active.setVersionStatus(ScmSupplierAllocationConstants.VERSION_SUPERSEDED);
                    versionMapper.updateById(active);
                }
            }
        }
        version.setVersionStatus(ScmSupplierAllocationConstants.VERSION_ACTIVE);
        version.setApprovedBy(operatorId);
        version.setApprovedAt(now);
        if (version.getEffectiveAt() == null)
        {
            version.setEffectiveAt(now);
        }
        versionMapper.updateById(version);
        for (ScmSupplierPurchaseAllocationItem item : items)
        {
            item.setItemStatus(ScmSupplierAllocationConstants.ITEM_ACTIVE);
            itemMapper.updateById(item);
        }
        policy.setAllocationStatus(ScmSupplierAllocationConstants.POLICY_ACTIVE);
        policy.setCurrentVersionId(version.getId());
        policyMapper.updateById(policy);
        return new PolicyDetailVO(PolicyVO.from(policy), PolicyVersionVO.from(version),
                items.stream().map(AllocationItemVO::from).toList());
    }

    private void validateItemsForPublish(String method, List<ScmSupplierPurchaseAllocationItem> items,
            LocalDateTime now)
    {
        if (ScmSupplierAllocationConstants.METHOD_PERCENTAGE.equals(method))
        {
            for (ScmSupplierPurchaseAllocationItem item : items)
            {
                if (item.getTargetQuantity() != null || item.getTargetAmount() != null)
                {
                    throw new ServiceException("百分比模式不能混用数量或金额份额");
                }
            }
            BigDecimal total = BigDecimal.ZERO;
            for (ScmSupplierPurchaseAllocationItem item : items)
            {
                if (item.getTargetPercentage() != null)
                {
                    total = total.add(item.getTargetPercentage());
                }
            }
            if (total.compareTo(HUNDRED) != 0)
            {
                throw new ServiceException("百分比份额目标合计必须等于100%");
            }
        }
        else if (ScmSupplierAllocationConstants.METHOD_QUANTITY.equals(method))
        {
            for (ScmSupplierPurchaseAllocationItem item : items)
            {
                if (item.getTargetPercentage() != null || item.getMinimumPercentage() != null
                        || item.getMaximumPercentage() != null)
                {
                    throw new ServiceException("数量模式不能混用百分比字段");
                }
                if (item.getTargetQuantity() == null
                        || item.getTargetQuantity().compareTo(BigDecimal.ZERO) <= 0)
                {
                    throw new ServiceException("数量模式必须填写大于0的目标数量");
                }
            }
        }
        else if (ScmSupplierAllocationConstants.METHOD_AMOUNT.equals(method))
        {
            for (ScmSupplierPurchaseAllocationItem item : items)
            {
                if (item.getTargetPercentage() != null || item.getMinimumPercentage() != null
                        || item.getMaximumPercentage() != null || item.getTargetQuantity() != null)
                {
                    throw new ServiceException("金额模式不能混用百分比或数量字段");
                }
                if (item.getTargetAmount() == null
                        || item.getTargetAmount().compareTo(BigDecimal.ZERO) <= 0)
                {
                    throw new ServiceException("金额模式必须填写大于0的目标金额");
                }
            }
        }
        for (ScmSupplierPurchaseAllocationItem item : items)
        {
            validateQualification(item, now);
        }
    }

    private void validateQualification(ScmSupplierPurchaseAllocationItem item, LocalDateTime now)
    {
        if (item.getSupplyQualificationId() == null)
        {
            return;
        }
        ScmSupplierSupplyQualification qualification = qualificationMapper
                .selectById(item.getSupplyQualificationId());
        if (qualification == null)
        {
            throw new ServiceException("份额明细引用的供货资格不存在");
        }
        if (!"APPROVED".equals(qualification.getQualificationStatus()))
        {
            throw new ServiceException("份额明细引用的供货资格未处于有效状态");
        }
        if (item.getSupplierId() != null && qualification.getSupplierId() != null
                && !item.getSupplierId().equals(qualification.getSupplierId()))
        {
            throw new ServiceException("份额明细供应商与供货资格供应商不一致");
        }
        if (item.getMaterialId() != null && qualification.getMaterialId() != null
                && !item.getMaterialId().equals(qualification.getMaterialId()))
        {
            throw new ServiceException("份额明细物料与供货资格物料不一致");
        }
        if ((item.getSourceId() != null && qualification.getSourceId() != null
                && !item.getSourceId().equals(qualification.getSourceId()))
                || (item.getSourceSiteId() != null && qualification.getSourceSiteId() != null
                        && !item.getSourceSiteId().equals(qualification.getSourceSiteId())))
        {
            throw new ServiceException("生产来源或生产地点与供货资格不一致");
        }
        if (qualification.getExpireAt() != null && !qualification.getExpireAt().isAfter(now))
        {
            throw new ServiceException("份额明细引用的供货资格已过期");
        }
        if ("SPECIFIED".equals(qualification.getReceiveScopeType()))
        {
            List<ScmSupplierSupplyQualificationReceive> receives = receiveMapper
                    .selectCurrentByQualificationId(qualification.getId());
            boolean matched = false;
            if (receives != null && item.getReceiveLocationId() != null)
            {
                matched = receives.stream().anyMatch(r -> r != null
                        && item.getReceiveLocationId().equals(r.getReceiveLocationId()));
            }
            if (!matched)
            {
                throw new ServiceException("接收地点不在供货资格有效范围内");
            }
        }
    }

    private List<ScmSupplierPurchaseAllocationItem> buildItems(List<AllocationItemInput> inputs,
            Long versionId, LocalDateTime now)
    {
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("采购份额策略明细不能为空");
        }
        List<ScmSupplierPurchaseAllocationItem> items = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (AllocationItemInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("采购份额策略明细不能为空");
            }
            String scopeType = ScmSupplierAllocationConstants.requireOneOf(input.scopeType(),
                    ScmSupplierAllocationConstants.ALLOCATION_SCOPES, "份额范围类型");
            if (input.supplierId() == null)
            {
                throw new ServiceException("份额明细必须指定供应商");
            }
            ScmSupplier supplier = supplierMapper.selectById(input.supplierId());
            if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
            {
                throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
            }
            String businessCode = ScmSupplierConstants.upperOrNull(input.businessScopeCode());
            String scopeKey = buildScopeKey(scopeType, input, businessCode);
            String uniqueKey = input.supplierId() + "/" + scopeKey;
            if (!keys.add(uniqueKey))
            {
                throw new ServiceException("同一份额策略版本内供应商范围不能重复：" + uniqueKey);
            }
            ScmSupplierPurchaseAllocationItem item = new ScmSupplierPurchaseAllocationItem();
            item.setId(IdWorker.getId());
            item.setPolicyVersionId(versionId);
            item.setScopeType(scopeType);
            item.setSupplierId(input.supplierId());
            item.setMaterialId(input.materialId());
            item.setMaterialCategoryId(input.materialCategoryId());
            item.setSupplyQualificationId(input.supplyQualificationId());
            item.setSourceId(input.sourceId());
            item.setSourceSiteId(input.sourceSiteId());
            item.setReceiveLocationId(input.receiveLocationId());
            item.setBusinessScopeCode(businessCode);
            item.setScopeKey(scopeKey);
            item.setTargetPercentage(input.targetPercentage());
            item.setMinimumPercentage(input.minimumPercentage());
            item.setMaximumPercentage(input.maximumPercentage());
            item.setTargetQuantity(input.targetQuantity());
            item.setTargetAmount(input.targetAmount());
            item.setPriority(input.priority() == null ? 0 : input.priority());
            item.setItemStatus(ScmSupplierAllocationConstants.ITEM_DRAFT);
            item.setCreatedAt(now);
            items.add(item);
        }
        return items;
    }

    private String buildScopeKey(String scopeType, AllocationItemInput input, String businessCode)
    {
        switch (scopeType)
        {
            case "ALL":
                return "ALL";
            case "SUPPLIER":
                return "SUPPLIER";
            case "MATERIAL":
                return "MATERIAL:" + requireScopeId(input.materialId(), "物料范围必须指定物料ID");
            case "MATERIAL_CATEGORY":
                return "MATERIAL_CATEGORY:" + requireScopeId(input.materialCategoryId(),
                        "物料分类范围必须指定物料分类ID");
            case "SUPPLIER_MATERIAL":
                String materialId = String.valueOf(requireScopeId(input.materialId(),
                        "供应商物料范围必须指定物料ID"));
                return "SUPPLIER_MATERIAL:" + materialId + ":"
                        + (input.supplyQualificationId() == null ? "0"
                                : input.supplyQualificationId());
            case "SOURCE_SITE":
                return "SOURCE_SITE:" + requireScopeId(input.sourceSiteId(),
                        "生产地点范围必须指定生产地点ID");
            case "RECEIVE_LOCATION":
                return "RECEIVE_LOCATION:" + requireScopeId(input.receiveLocationId(),
                        "接收地点范围必须指定接收地点ID");
            case "BUSINESS_TYPE":
                if (businessCode == null)
                {
                    throw new ServiceException("业务范围必须指定业务范围编码");
                }
                return "BUSINESS_TYPE:" + businessCode;
            default:
                return scopeType;
        }
    }

    private static Long requireScopeId(Long value, String message)
    {
        if (value == null)
        {
            throw new ServiceException(message);
        }
        return value;
    }

    private ScmSupplierPurchaseAllocationPolicyVersion buildVersion(
            ScmSupplierPurchaseAllocationPolicy policy, Long versionId, int versionNo, String method,
            String scope, LocalDateTime effectiveAt, LocalDateTime expireAt,
            List<ScmSupplierPurchaseAllocationItem> items, LocalDateTime now)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("policyId", policy.getId());
        snapshot.put("policyCode", policy.getPolicyCode());
        snapshot.put("policyName", policy.getPolicyName());
        snapshot.put("versionNo", versionNo);
        snapshot.put("allocationScope", scope);
        snapshot.put("allocationMethod", method);
        snapshot.put("effectiveAt", effectiveAt == null ? null : effectiveAt.toString());
        snapshot.put("expireAt", expireAt == null ? null : expireAt.toString());
        List<Map<String, Object>> itemSnapshots = new ArrayList<>();
        for (ScmSupplierPurchaseAllocationItem item : items)
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("scopeType", item.getScopeType());
            row.put("supplierId", item.getSupplierId());
            row.put("materialId", item.getMaterialId());
            row.put("materialCategoryId", item.getMaterialCategoryId());
            row.put("supplyQualificationId", item.getSupplyQualificationId());
            row.put("sourceId", item.getSourceId());
            row.put("sourceSiteId", item.getSourceSiteId());
            row.put("receiveLocationId", item.getReceiveLocationId());
            row.put("businessScopeCode", item.getBusinessScopeCode());
            row.put("scopeKey", item.getScopeKey());
            row.put("targetPercentage", item.getTargetPercentage());
            row.put("minimumPercentage", item.getMinimumPercentage());
            row.put("maximumPercentage", item.getMaximumPercentage());
            row.put("targetQuantity", item.getTargetQuantity());
            row.put("targetAmount", item.getTargetAmount());
            row.put("priority", item.getPriority());
            itemSnapshots.add(row);
        }
        snapshot.put("items", itemSnapshots);
        ScmSnapshotSupport.Snapshot built = ScmSnapshotSupport.build(snapshot);
        ScmSupplierPurchaseAllocationPolicyVersion version = new ScmSupplierPurchaseAllocationPolicyVersion();
        version.setId(versionId);
        version.setPolicyId(policy.getId());
        version.setVersionNo(versionNo);
        version.setAllocationMethod(method);
        version.setAllocationScope(scope);
        version.setAllocationSnapshot(built.json());
        version.setSnapshotSchemaVersion("1");
        version.setSnapshotDigest(built.digest());
        version.setVersionStatus(ScmSupplierAllocationConstants.VERSION_DRAFT);
        version.setEffectiveAt(effectiveAt);
        version.setExpireAt(expireAt);
        version.setCreatedAt(now);
        return version;
    }
}
