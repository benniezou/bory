package com.bory.scm.supplier.control.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.domain.ScmSupplierLegacyMap;
import com.bory.scm.supplier.control.mapper.ScmSupplierLegacyMapMapper;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionMapper;

/**
 * SCM 供应商控制只读守卫（N-226-04）。按 scm_supplier_legacy_map 将旧主档 ID 解析到
 * SCM 主档后判定暂停/业务限制；只读，不改任何业务状态。
 *
 * <p>口径（N-226-02 §4 冻结）：</p>
 * <ul>
 *   <li>查无映射 / MAPPED 但未绑定新档（数据完整性破坏）⟹ MAPPING_MISSING，绝不静默放行；</li>
 *   <li>PENDING ⟹ MAPPING_PENDING；LEGACY_ONLY / RETIRED ⟹ LEGACY_ONLY；</li>
 *   <li>拦截态 = 供应商级暂停（scope=SUPPLIER，status ∈ ACTIVE/RELEASE_PENDING，RELEASE_PENDING 尚未解除仍拦截）
 *       或生效窗口内的阻断型业务限制（targetType=SUPPLIER，status ∈ ACTIVE/RELEASE_PENDING，
 *       action_code 按业务类型匹配，WARNING_ONLY 等非阻断动作不拦截）。</li>
 * </ul>
 */
@Service
public class ScmSupplierControlGuardImpl implements IScmSupplierControlGuard
{
    private static final Logger log = LoggerFactory.getLogger(ScmSupplierControlGuardImpl.class);

    /** 生效中的暂停/限制状态（RELEASE_PENDING 表示解除流程未完结，仍处拦截状态） */
    private static final List<String> BLOCKING_STATUSES =
            List.of(ScmSupplierRiskConstants.SUSPENSION_STATUS_ACTIVE,
                    ScmSupplierRiskConstants.RESTRICTION_STATUS_RELEASE_PENDING);

    /** 业务类型 → 计入拦截的限制动作码。委外侧无独立动作码，保守复用订单域阻断动作 */
    private static final Map<ScmSupplierControlBizType, Set<String>> BIZ_ACTION_CODES = Map.of(
            ScmSupplierControlBizType.PURCHASE, Set.of("BLOCK_NEW_PURCHASE", "BLOCK_ORDER_APPROVAL",
                    "BLOCK_ORDER_CHANGE", "BLOCK_SUPPLIER_CONFIRMATION"),
            ScmSupplierControlBizType.OUTSOURCE, Set.of("BLOCK_NEW_PURCHASE", "BLOCK_ORDER_APPROVAL",
                    "BLOCK_ORDER_CHANGE"));

    private final ScmSupplierLegacyMapMapper legacyMapMapper;
    private final ScmSupplierSuspensionMapper suspensionMapper;
    private final ScmSupplierBusinessRestrictionMapper restrictionMapper;

    public ScmSupplierControlGuardImpl(ScmSupplierLegacyMapMapper legacyMapMapper,
            ScmSupplierSuspensionMapper suspensionMapper,
            ScmSupplierBusinessRestrictionMapper restrictionMapper)
    {
        this.legacyMapMapper = legacyMapMapper;
        this.suspensionMapper = suspensionMapper;
        this.restrictionMapper = restrictionMapper;
    }

    @Override
    public ScmSupplierControlResult decide(Long legacySupplierId, ScmSupplierControlBizType bizType)
    {
        if (legacySupplierId == null || legacySupplierId <= 0L)
        {
            throw new ServiceException("旧供应商主档ID不能为空");
        }
        if (bizType == null)
        {
            throw new ServiceException("业务类型不能为空");
        }
        ScmSupplierLegacyMap map = legacyMapMapper.selectOne(new LambdaQueryWrapper<ScmSupplierLegacyMap>()
                .eq(ScmSupplierLegacyMap::getLegacySupplierId, legacySupplierId));
        if (map == null)
        {
            log.warn("供应商控制守卫查无映射, legacySupplierId={}, bizType={}", legacySupplierId, bizType);
            return ScmSupplierControlResult.of(ScmSupplierControlDecision.MAPPING_MISSING,
                    "该供应商尚未登记新旧主档映射，无法判定 SCM 管控状态，请先完成映射核验");
        }
        String status = map.getMappingStatus();
        if ("PENDING".equals(status))
        {
            log.warn("供应商控制守卫映射未核验, legacySupplierId={}, bizType={}", legacySupplierId, bizType);
            return ScmSupplierControlResult.of(ScmSupplierControlDecision.MAPPING_PENDING,
                    "该供应商的新旧主档映射尚未完成核验");
        }
        if ("LEGACY_ONLY".equals(status) || "RETIRED".equals(status))
        {
            return ScmSupplierControlResult.of(ScmSupplierControlDecision.LEGACY_ONLY);
        }
        if (!"MAPPED".equals(status))
        {
            // 未知状态按数据缺口处理，不得推断为放行或拦截
            log.warn("供应商映射出现未知状态 {}, legacySupplierId={}", status, legacySupplierId);
            return ScmSupplierControlResult.of(ScmSupplierControlDecision.MAPPING_MISSING,
                    "供应商映射状态非法: " + status);
        }
        Long scmSupplierId = map.getScmSupplierId();
        if (scmSupplierId == null)
        {
            log.warn("供应商映射为 MAPPED 但未绑定新主档, mapId={}, legacySupplierId={}",
                    map.getId(), legacySupplierId);
            return ScmSupplierControlResult.of(ScmSupplierControlDecision.MAPPING_MISSING,
                    "供应商映射标记为已确认但缺少新主档绑定，请先修复映射数据");
        }

        Long suspensions = suspensionMapper.selectCount(new LambdaQueryWrapper<com.bory.scm.supplier.risk.domain.ScmSupplierSuspension>()
                .eq(com.bory.scm.supplier.risk.domain.ScmSupplierSuspension::getSupplierId, scmSupplierId)
                .eq(com.bory.scm.supplier.risk.domain.ScmSupplierSuspension::getSuspensionScope, "SUPPLIER")
                .in(com.bory.scm.supplier.risk.domain.ScmSupplierSuspension::getSuspensionStatus, BLOCKING_STATUSES));
        if (suspensions != null && suspensions > 0L)
        {
            return ScmSupplierControlResult.of(ScmSupplierControlDecision.BLOCKED,
                    "供应商已被 SCM 暂停合作（暂停生效中），不允许新业务");
        }

        List<ScmSupplierBusinessRestriction> restrictions = restrictionMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierBusinessRestriction>()
                        .eq(ScmSupplierBusinessRestriction::getSupplierId, scmSupplierId)
                        .eq(ScmSupplierBusinessRestriction::getTargetType, "SUPPLIER")
                        .in(ScmSupplierBusinessRestriction::getRestrictionStatus, BLOCKING_STATUSES));
        Set<String> countedActions = BIZ_ACTION_CODES.get(bizType);
        LocalDateTime now = LocalDateTime.now();
        for (ScmSupplierBusinessRestriction r : restrictions == null ? List.<ScmSupplierBusinessRestriction>of() : restrictions)
        {
            if (!countedActions.contains(r.getActionCode()))
            {
                continue;
            }
            if (r.getEffectiveAt() != null && r.getEffectiveAt().isAfter(now))
            {
                continue;
            }
            if (r.getExpireAt() != null && !r.getExpireAt().isAfter(now))
            {
                continue;
            }
            return ScmSupplierControlResult.of(ScmSupplierControlDecision.BLOCKED,
                    String.format("供应商存在生效中的业务限制【%s · %s】，%s 业务被拦截",
                            r.getRestrictionCode(), r.getActionCode(), bizType.name()));
        }
        return ScmSupplierControlResult.of(ScmSupplierControlDecision.NOT_BLOCKED);
    }
}
