package com.bory.scm.supplier.strategy.service.impl;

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
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.strategy.constants.ScmSupplierStrategyConstants;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategy;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyScope;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyVersion;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.ScopeInput;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyCreateRequest;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyQuery;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyResolveRequest;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyVersionCreateRequest;
import com.bory.scm.supplier.strategy.mapper.ScmSupplierPurchaseStrategyMapper;
import com.bory.scm.supplier.strategy.mapper.ScmSupplierPurchaseStrategyScopeMapper;
import com.bory.scm.supplier.strategy.mapper.ScmSupplierPurchaseStrategyVersionMapper;
import com.bory.scm.supplier.strategy.service.IScmSupplierPurchaseStrategyService;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.ResolvedStrategyVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.ScopeVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyDetailVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyVersionDetailVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyVersionVO;

@Service
public class ScmSupplierPurchaseStrategyServiceImpl implements IScmSupplierPurchaseStrategyService
{
    private final ScmSupplierPurchaseStrategyMapper strategyMapper;
    private final ScmSupplierPurchaseStrategyVersionMapper versionMapper;
    private final ScmSupplierPurchaseStrategyScopeMapper scopeMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmNumberService numberService;

    public ScmSupplierPurchaseStrategyServiceImpl(ScmSupplierPurchaseStrategyMapper strategyMapper,
            ScmSupplierPurchaseStrategyVersionMapper versionMapper,
            ScmSupplierPurchaseStrategyScopeMapper scopeMapper, ScmSupplierMapper supplierMapper,
            ScmNumberService numberService)
    {
        this.strategyMapper = strategyMapper;
        this.versionMapper = versionMapper;
        this.scopeMapper = scopeMapper;
        this.supplierMapper = supplierMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<StrategyVO> pageStrategies(Page<ScmSupplierPurchaseStrategy> page, StrategyQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPurchaseStrategy> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierPurchaseStrategy::getStrategyCode, keyword)
                        .or().like(ScmSupplierPurchaseStrategy::getStrategyName, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierPurchaseStrategy::getSupplierId, query.getSupplierId());
            }
            String type = ScmSupplierConstants.upperOrNull(query.getStrategyType());
            if (type != null)
            {
                wrapper.eq(ScmSupplierPurchaseStrategy::getStrategyType,
                        ScmSupplierStrategyConstants.requireOneOf(type,
                                ScmSupplierStrategyConstants.STRATEGY_TYPES, "采购策略类型"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getStrategyStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierPurchaseStrategy::getStrategyStatus,
                        ScmSupplierStrategyConstants.requireOneOf(status,
                                ScmSupplierStrategyConstants.STRATEGY_STATUSES, "采购策略状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierPurchaseStrategy::getCreatedAt)
                .orderByDesc(ScmSupplierPurchaseStrategy::getId);
        return strategyMapper.selectPage(page, wrapper).convert(StrategyVO::from);
    }

    @Override
    public StrategyDetailVO strategyDetail(Long strategyId)
    {
        ScmSupplierPurchaseStrategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null)
        {
            throw new ServiceException("采购策略不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPurchaseStrategyVersion> versions = versionMapper.selectByStrategyId(strategyId);
        ScmSupplierPurchaseStrategyVersion current = null;
        if (versions != null && !versions.isEmpty())
        {
            if (strategy.getCurrentVersionId() != null)
            {
                current = versions.stream().filter(v -> strategy.getCurrentVersionId().equals(v.getId()))
                        .findFirst().orElse(versions.get(0));
            }
            else
            {
                current = versions.get(0);
            }
        }
        List<ScmSupplierPurchaseStrategyScope> scopes = current == null ? List.of()
                : scopeMapper.selectByVersionId(current.getId());
        return new StrategyDetailVO(StrategyVO.from(strategy),
                current == null ? null : StrategyVersionVO.from(current),
                scopes == null ? List.of() : scopes.stream().map(ScopeVO::from).toList());
    }

    @Override
    public List<StrategyVersionVO> strategyVersions(Long strategyId)
    {
        ScmSupplierPurchaseStrategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null)
        {
            throw new ServiceException("采购策略不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPurchaseStrategyVersion> versions = versionMapper.selectByStrategyId(strategyId);
        return versions == null ? List.of() : versions.stream().map(StrategyVersionVO::from).toList();
    }

    @Override
    public StrategyVersionDetailVO strategyVersionDetail(Long versionId)
    {
        ScmSupplierPurchaseStrategyVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("采购策略版本不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPurchaseStrategyScope> scopes = scopeMapper.selectByVersionId(versionId);
        return new StrategyVersionDetailVO(StrategyVersionVO.from(version),
                scopes == null ? List.of() : scopes.stream().map(ScopeVO::from).toList());
    }

    @Override
    @Transactional
    public StrategyDetailVO createStrategy(StrategyCreateRequest request, Long operatorId)
    {
        ScmSupplierStrategyConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("采购策略请求不能为空");
        }
        String name = ScmSupplierConstants.trimToNull(request.strategyName());
        String type = ScmSupplierStrategyConstants.requireOneOf(request.strategyType(),
                ScmSupplierStrategyConstants.STRATEGY_TYPES, "采购策略类型");
        if (name == null)
        {
            throw new ServiceException("采购策略名称不能为空");
        }
        if (request.supplierId() != null)
        {
            ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
            if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
            {
                throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("采购策略失效时间必须晚于生效时间");
        }
        int priority = request.priority() == null ? 0 : request.priority();
        Long strategyId = IdWorker.getId();
        Long versionId = IdWorker.getId();
        List<ScmSupplierPurchaseStrategyScope> scopes = buildScopes(request.scopes(), strategyId,
                versionId, now);
        ScmSupplierPurchaseStrategy strategy = new ScmSupplierPurchaseStrategy();
        strategy.setId(strategyId);
        strategy.setStrategyCode(numberService.next(ScmSupplierStrategyConstants.NUMBER_RULE_STRATEGY,
                strategyId));
        strategy.setStrategyName(name);
        strategy.setSupplierId(request.supplierId());
        strategy.setStrategyType(type);
        strategy.setStrategyStatus(ScmSupplierStrategyConstants.STRATEGY_DRAFT);
        strategy.setPriority(priority);
        strategy.setDescription(ScmSupplierConstants.trimToNull(request.description()));
        strategy.setCreatedBy(operatorId);
        strategy.setCreatedAt(now);
        ScmSupplierPurchaseStrategyVersion version = buildVersion(strategy, versionId, 1, type, priority,
                effectiveAt, request.expireAt(), scopes, operatorId, now);
        try
        {
            strategyMapper.insert(strategy);
            versionMapper.insert(version);
            for (ScmSupplierPurchaseStrategyScope scope : scopes)
            {
                scopeMapper.insert(scope);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("采购策略编码、版本或范围重复", HttpStatus.CONFLICT);
        }
        return new StrategyDetailVO(StrategyVO.from(strategy), StrategyVersionVO.from(version),
                scopes.stream().map(ScopeVO::from).toList());
    }

    @Override
    @Transactional
    public StrategyDetailVO createStrategyVersion(Long strategyId, StrategyVersionCreateRequest request,
            Long operatorId)
    {
        ScmSupplierStrategyConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("采购策略版本请求不能为空");
        }
        ScmSupplierPurchaseStrategy strategy = strategyMapper.selectByIdForUpdate(strategyId);
        if (strategy == null)
        {
            throw new ServiceException("采购策略不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierStrategyConstants.STRATEGY_DISABLED.equals(strategy.getStrategyStatus()))
        {
            throw new ServiceException("采购策略已停用，不能创建新版本");
        }
        String type = ScmSupplierStrategyConstants.requireOneOf(request.strategyType(),
                ScmSupplierStrategyConstants.STRATEGY_TYPES, "采购策略类型");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("采购策略失效时间必须晚于生效时间");
        }
        int priority = request.priority() == null ? 0 : request.priority();
        Long versionId = IdWorker.getId();
        List<ScmSupplierPurchaseStrategyScope> scopes = buildScopes(request.scopes(), strategyId,
                versionId, now);
        int versionNo = versionMapper.selectMaxVersionNo(strategyId) + 1;
        ScmSupplierPurchaseStrategyVersion version = buildVersion(strategy, versionId, versionNo, type,
                priority, effectiveAt, request.expireAt(), scopes, operatorId, now);
        try
        {
            versionMapper.insert(version);
            for (ScmSupplierPurchaseStrategyScope scope : scopes)
            {
                scopeMapper.insert(scope);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("采购策略版本或范围重复", HttpStatus.CONFLICT);
        }
        return new StrategyDetailVO(StrategyVO.from(strategy), StrategyVersionVO.from(version),
                scopes.stream().map(ScopeVO::from).toList());
    }

    @Override
    @Transactional
    public StrategyVersionVO publishStrategyVersion(Long versionId, Long operatorId)
    {
        ScmSupplierStrategyConstants.requireOperator(operatorId);
        ScmSupplierPurchaseStrategyVersion version = versionMapper.selectByIdForUpdate(versionId);
        if (version == null)
        {
            throw new ServiceException("采购策略版本不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierStrategyConstants.VERSION_DRAFT.equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅草稿状态的采购策略版本允许发布");
        }
        ScmSupplierPurchaseStrategy strategy = strategyMapper.selectByIdForUpdate(version.getStrategyId());
        if (strategy == null)
        {
            throw new ServiceException("采购策略不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierStrategyConstants.STRATEGY_DISABLED.equals(strategy.getStrategyStatus()))
        {
            throw new ServiceException("采购策略已停用，不能发布版本");
        }
        List<ScmSupplierPurchaseStrategyScope> scopes = scopeMapper.selectByVersionId(versionId);
        if (scopes == null || scopes.isEmpty())
        {
            throw new ServiceException("采购策略版本缺少适用范围");
        }
        LocalDateTime now = LocalDateTime.now();
        List<ScmSupplierPurchaseStrategyVersion> actives = versionMapper
                .selectActiveByStrategyIdForUpdate(strategy.getId());
        if (actives != null)
        {
            for (ScmSupplierPurchaseStrategyVersion active : actives)
            {
                if (active != null && !active.getId().equals(versionId))
                {
                    active.setVersionStatus(ScmSupplierStrategyConstants.VERSION_SUPERSEDED);
                    versionMapper.updateById(active);
                }
            }
        }
        version.setVersionStatus(ScmSupplierStrategyConstants.VERSION_ACTIVE);
        version.setApprovedBy(operatorId);
        version.setApprovedAt(now);
        if (version.getEffectiveAt() == null)
        {
            version.setEffectiveAt(now);
        }
        versionMapper.updateById(version);
        strategy.setCurrentVersionId(version.getId());
        strategy.setStrategyType(version.getStrategyType());
        strategy.setPriority(version.getPriority());
        strategy.setStrategyStatus(ScmSupplierStrategyConstants.STRATEGY_ACTIVE);
        strategy.setUpdatedAt(now);
        strategyMapper.updateById(strategy);
        return StrategyVersionVO.from(version);
    }

    @Override
    public ResolvedStrategyVO resolveStrategy(StrategyResolveRequest request)
    {
        if (request == null || request.supplierId() == null)
        {
            throw new ServiceException("供应商不能为空");
        }
        List<ScmSupplierPurchaseStrategy> strategies = strategyMapper.selectActiveForResolve();
        if (strategies == null || strategies.isEmpty())
        {
            return noStrategy();
        }
        Candidate best = null;
        for (ScmSupplierPurchaseStrategy strategy : strategies)
        {
            if (strategy == null || strategy.getCurrentVersionId() == null)
            {
                continue;
            }
            if (strategy.getSupplierId() != null
                    && !strategy.getSupplierId().equals(request.supplierId()))
            {
                continue;
            }
            ScmSupplierPurchaseStrategyVersion version = versionMapper.selectById(
                    strategy.getCurrentVersionId());
            if (version == null
                    || !ScmSupplierStrategyConstants.VERSION_ACTIVE.equals(version.getVersionStatus()))
            {
                continue;
            }
            List<ScmSupplierPurchaseStrategyScope> scopes = scopeMapper.selectByVersionId(version.getId());
            if (scopes == null || scopes.isEmpty())
            {
                continue;
            }
            boolean excludeMatched = false;
            boolean includeExists = false;
            boolean includeMatched = false;
            int bestSpecificity = 0;
            int bestScopePriority = 0;
            String bestScopeType = "ALL";
            for (ScmSupplierPurchaseStrategyScope scope : scopes)
            {
                if (scope == null || !scopeMatches(scope, request))
                {
                    continue;
                }
                String mode = scope.getScopeMode() == null ? ScmSupplierStrategyConstants.SCOPE_INCLUDE
                        : scope.getScopeMode();
                if (ScmSupplierStrategyConstants.SCOPE_EXCLUDE.equals(mode))
                {
                    excludeMatched = true;
                    break;
                }
                includeExists = true;
                includeMatched = true;
                int specificity = ScmSupplierStrategyConstants.SCOPE_SPECIFICITY.getOrDefault(
                        scope.getTargetType(), 1);
                int scopePriority = scope.getPriority() == null ? 0 : scope.getPriority();
                if (specificity > bestSpecificity
                        || (specificity == bestSpecificity && scopePriority > bestScopePriority))
                {
                    bestSpecificity = specificity;
                    bestScopePriority = scopePriority;
                    bestScopeType = scope.getTargetType();
                }
            }
            if (excludeMatched)
            {
                continue;
            }
            if (includeExists && !includeMatched)
            {
                continue;
            }
            int strategyPriority = strategy.getPriority() == null ? 0 : strategy.getPriority();
            int versionNo = version.getVersionNo() == null ? 0 : version.getVersionNo();
            Candidate candidate = new Candidate(strategy, version, bestSpecificity, bestScopePriority,
                    strategyPriority, versionNo, bestScopeType);
            if (best == null || candidate.compareTo(best) > 0)
            {
                best = candidate;
            }
        }
        if (best == null)
        {
            return noStrategy();
        }
        ScmSupplierPurchaseStrategy strategy = best.strategy();
        ScmSupplierPurchaseStrategyVersion version = best.version();
        return new ResolvedStrategyVO(true, strategy.getId(), version.getId(),
                strategy.getStrategyCode(), strategy.getStrategyName(), version.getStrategyType(),
                version.getPriority(), version.getEffectiveAt(), best.matchedScopeType(), "命中有效采购策略");
    }

    private ResolvedStrategyVO noStrategy()
    {
        return new ResolvedStrategyVO(false, null, null, null, null,
                ScmSupplierStrategyConstants.TYPE_NORMAL, 0, null, "ALL", "未命中有效采购策略，按NORMAL处理");
    }

    private boolean scopeMatches(ScmSupplierPurchaseStrategyScope scope, StrategyResolveRequest request)
    {
        String type = scope.getTargetType();
        if (type == null)
        {
            return false;
        }
        switch (type)
        {
            case "ALL":
                return true;
            case "SUPPLIER":
                return matchesId(scope.getTargetId(), request.supplierId());
            case "MATERIAL":
                return matchesId(scope.getMaterialId() != null ? scope.getMaterialId()
                        : scope.getTargetId(), request.materialId());
            case "MATERIAL_CATEGORY":
                return matchesId(scope.getMaterialCategoryId() != null ? scope.getMaterialCategoryId()
                        : scope.getTargetId(), request.materialCategoryId());
            case "SOURCE":
                return matchesId(scope.getSourceId() != null ? scope.getSourceId()
                        : scope.getTargetId(), request.sourceId());
            case "SOURCE_SITE":
                return matchesId(scope.getSourceSiteId() != null ? scope.getSourceSiteId()
                        : scope.getTargetId(), request.sourceSiteId());
            case "RECEIVE_LOCATION":
                return matchesId(scope.getReceiveLocationId() != null ? scope.getReceiveLocationId()
                        : scope.getTargetId(), request.receiveLocationId());
            case "BUSINESS_TYPE":
                String scopeBusiness = ScmSupplierConstants.upperOrNull(scope.getBusinessScopeCode());
                String requestBusiness = ScmSupplierConstants.upperOrNull(request.businessScopeCode());
                return scopeBusiness != null && scopeBusiness.equals(requestBusiness);
            default:
                return false;
        }
    }

    private static boolean matchesId(Long scopeValue, Long requestValue)
    {
        return scopeValue != null && scopeValue.equals(requestValue);
    }

    private List<ScmSupplierPurchaseStrategyScope> buildScopes(List<ScopeInput> inputs, Long strategyId,
            Long versionId, LocalDateTime now)
    {
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("采购策略适用范围不能为空");
        }
        List<ScmSupplierPurchaseStrategyScope> scopes = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (ScopeInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("采购策略适用范围不能为空");
            }
            String targetType = ScmSupplierStrategyConstants.requireOneOf(input.targetType(),
                    ScmSupplierStrategyConstants.SCOPE_TARGET_TYPES, "适用范围类型");
            String scopeMode = StringUtils.isBlank(input.scopeMode())
                    ? ScmSupplierStrategyConstants.SCOPE_INCLUDE
                    : ScmSupplierStrategyConstants.requireOneOf(input.scopeMode(),
                            ScmSupplierStrategyConstants.SCOPE_MODES, "范围模式");
            Integer scopePriority = input.priority() == null ? 0 : input.priority();
            String businessCode = ScmSupplierConstants.upperOrNull(input.businessScopeCode());
            String key;
            Long targetId = input.targetId();
            Long materialId = input.materialId();
            Long materialCategoryId = input.materialCategoryId();
            Long sourceId = input.sourceId();
            Long sourceSiteId = input.sourceSiteId();
            Long receiveLocationId = input.receiveLocationId();
            switch (targetType)
            {
                case "ALL":
                    key = "ALL";
                    targetId = null;
                    materialId = null;
                    materialCategoryId = null;
                    sourceId = null;
                    sourceSiteId = null;
                    receiveLocationId = null;
                    businessCode = null;
                    break;
                case "SUPPLIER":
                    targetId = requireTarget(targetId, "供应商范围必须指定供应商ID");
                    key = "SUPPLIER:" + targetId;
                    break;
                case "MATERIAL":
                    materialId = requireTarget(materialId, "物料范围必须指定物料ID");
                    key = "MATERIAL:" + materialId;
                    break;
                case "MATERIAL_CATEGORY":
                    materialCategoryId = requireTarget(materialCategoryId, "物料分类范围必须指定物料分类ID");
                    key = "MATERIAL_CATEGORY:" + materialCategoryId;
                    break;
                case "SOURCE":
                    sourceId = requireTarget(sourceId, "生产来源范围必须指定来源ID");
                    key = "SOURCE:" + sourceId;
                    break;
                case "SOURCE_SITE":
                    sourceSiteId = requireTarget(sourceSiteId, "生产地点范围必须指定地点ID");
                    key = "SOURCE_SITE:" + sourceSiteId;
                    break;
                case "RECEIVE_LOCATION":
                    receiveLocationId = requireTarget(receiveLocationId, "接收地点范围必须指定接收地点ID");
                    key = "RECEIVE_LOCATION:" + receiveLocationId;
                    break;
                case "BUSINESS_TYPE":
                    if (businessCode == null)
                    {
                        throw new ServiceException("业务类型范围必须指定业务范围编码");
                    }
                    key = "BUSINESS_TYPE:" + businessCode;
                    break;
                default:
                    key = targetType;
            }
            if (!keys.add(key))
            {
                throw new ServiceException("同一策略版本内范围不能重复或相互冲突：" + key);
            }
            ScmSupplierPurchaseStrategyScope scope = new ScmSupplierPurchaseStrategyScope();
            scope.setId(IdWorker.getId());
            scope.setStrategyId(strategyId);
            scope.setStrategyVersionId(versionId);
            scope.setTargetType(targetType);
            scope.setTargetId(targetId);
            scope.setMaterialId(materialId);
            scope.setMaterialCategoryId(materialCategoryId);
            scope.setSourceId(sourceId);
            scope.setSourceSiteId(sourceSiteId);
            scope.setReceiveLocationId(receiveLocationId);
            scope.setBusinessScopeCode(businessCode);
            scope.setScopeMode(scopeMode);
            scope.setPriority(scopePriority);
            scope.setScopeKey(key);
            scope.setCreatedAt(now);
            scopes.add(scope);
        }
        return scopes;
    }

    private static Long requireTarget(Long value, String message)
    {
        if (value == null)
        {
            throw new ServiceException(message);
        }
        return value;
    }

    private ScmSupplierPurchaseStrategyVersion buildVersion(ScmSupplierPurchaseStrategy strategy,
            Long versionId, int versionNo, String type, int priority, LocalDateTime effectiveAt,
            LocalDateTime expireAt, List<ScmSupplierPurchaseStrategyScope> scopes, Long operatorId,
            LocalDateTime now)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("strategyId", strategy.getId());
        snapshot.put("strategyCode", strategy.getStrategyCode());
        snapshot.put("strategyName", strategy.getStrategyName());
        snapshot.put("supplierId", strategy.getSupplierId());
        snapshot.put("versionNo", versionNo);
        snapshot.put("strategyType", type);
        snapshot.put("priority", priority);
        snapshot.put("effectiveAt", effectiveAt == null ? null : effectiveAt.toString());
        snapshot.put("expireAt", expireAt == null ? null : expireAt.toString());
        List<Map<String, Object>> scopeSnapshots = new ArrayList<>();
        for (ScmSupplierPurchaseStrategyScope scope : scopes)
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("targetType", scope.getTargetType());
            row.put("targetId", scope.getTargetId());
            row.put("materialId", scope.getMaterialId());
            row.put("materialCategoryId", scope.getMaterialCategoryId());
            row.put("sourceId", scope.getSourceId());
            row.put("sourceSiteId", scope.getSourceSiteId());
            row.put("receiveLocationId", scope.getReceiveLocationId());
            row.put("businessScopeCode", scope.getBusinessScopeCode());
            row.put("scopeMode", scope.getScopeMode());
            row.put("scopeKey", scope.getScopeKey());
            row.put("priority", scope.getPriority());
            scopeSnapshots.add(row);
        }
        snapshot.put("scopes", scopeSnapshots);
        ScmSnapshotSupport.Snapshot built = ScmSnapshotSupport.build(snapshot);
        ScmSupplierPurchaseStrategyVersion version = new ScmSupplierPurchaseStrategyVersion();
        version.setId(versionId);
        version.setStrategyId(strategy.getId());
        version.setVersionNo(versionNo);
        version.setStrategyType(type);
        version.setPriority(priority);
        version.setStrategySnapshot(built.json());
        version.setSnapshotSchemaVersion("1");
        version.setSnapshotDigest(built.digest());
        version.setVersionStatus(ScmSupplierStrategyConstants.VERSION_DRAFT);
        version.setEffectiveAt(effectiveAt);
        version.setExpireAt(expireAt);
        version.setCreatedBy(operatorId);
        version.setCreatedAt(now);
        return version;
    }

    private record Candidate(ScmSupplierPurchaseStrategy strategy,
            ScmSupplierPurchaseStrategyVersion version, int specificity, int scopePriority,
            int strategyPriority, int versionNo, String matchedScopeType)
            implements Comparable<Candidate>
    {
        @Override
        public int compareTo(Candidate other)
        {
            int result = Integer.compare(specificity, other.specificity);
            if (result != 0)
            {
                return result;
            }
            result = Integer.compare(scopePriority, other.scopePriority);
            if (result != 0)
            {
                return result;
            }
            result = Integer.compare(strategyPriority, other.strategyPriority);
            if (result != 0)
            {
                return result;
            }
            result = Integer.compare(versionNo, other.versionNo);
            if (result != 0)
            {
                return result;
            }
            return Long.compare(strategy.getId(), other.strategy.getId());
        }
    }
}
