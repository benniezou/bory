package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopMasterSummary;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopApplicability;
import com.bory.mes.production.domain.MesEsopMatchItemRule;
import com.bory.mes.production.domain.vo.EsopRuleCheckVO;
import com.bory.mes.production.mapper.MesEsopApplicabilityMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemRuleMapper;
import com.bory.mes.production.service.IEsopApplicabilityService;
import com.bory.mes.production.service.esop.EsopConstants;
import com.bory.system.number.service.BusinessNumberService;

/**
 * ESOP 适用规则实现（不可变行链，§3.2.2）。
 * <p>
 * 写路径只有两类：新增行（create/revise）与状态迁移（publish/disable，仅动 rule_status/expire_time，
 * 绝不动条件字段）。发布审核载体缺失采用值（FE-G17，自裁记录）：一期不建独立审核流表，
 * 以"发布前静态预检 + 仅 DRAFT 可发布 + 操作日志/行链留痕"承担审核语义；
 * 静态预检 ≠ 运行时判定（首期 OBSERVE，仅阻断级阻止发布）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class EsopApplicabilityServiceImpl implements IEsopApplicabilityService
{
    private final MesEsopApplicabilityMapper applicabilityMapper;
    private final MesEsopMatchItemRuleMapper matchItemRuleMapper;
    private final BusinessNumberService businessNumberService;
    private final org.springframework.beans.factory.ObjectProvider<SopContentQueryPort> sopPortProvider;

    public EsopApplicabilityServiceImpl(MesEsopApplicabilityMapper applicabilityMapper,
            MesEsopMatchItemRuleMapper matchItemRuleMapper,
            BusinessNumberService businessNumberService,
            org.springframework.beans.factory.ObjectProvider<SopContentQueryPort> sopPortProvider)
    {
        this.applicabilityMapper = applicabilityMapper;
        this.matchItemRuleMapper = matchItemRuleMapper;
        this.businessNumberService = businessNumberService;
        this.sopPortProvider = sopPortProvider;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(MesEsopApplicability rule)
    {
        normalize(rule);
        String code = businessNumberService.generate(EsopConstants.NUMBER_RULE_APPLICABILITY, java.util.Map.of());
        rule.setId(null);
        rule.setApplicabilityCode(code);
        rule.setVersionSeq(1);
        rule.setRuleStatus(EsopConstants.RULE_DRAFT);
        applicabilityMapper.insert(rule);
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long revise(Long baseRuleId, MesEsopApplicability changes)
    {
        MesEsopApplicability base = require(baseRuleId);
        // 行链不可变：修改 = 新行 supersede，基行原样保留（禁 UPDATE 条件字段）
        MesEsopApplicability next = new MesEsopApplicability();
        copyConditions(base, next);
        applyChanges(changes, next);
        normalize(next);
        Integer maxSeq = applicabilityMapper.selectList(new LambdaQueryWrapper<MesEsopApplicability>()
                        .eq(MesEsopApplicability::getApplicabilityCode, base.getApplicabilityCode())
                        .orderByDesc(MesEsopApplicability::getVersionSeq)
                        .last("limit 1"))
                .stream().findFirst().map(MesEsopApplicability::getVersionSeq).orElse(base.getVersionSeq());
        next.setId(null);
        next.setApplicabilityCode(base.getApplicabilityCode());
        next.setVersionSeq(maxSeq + 1);
        next.setRuleStatus(EsopConstants.RULE_DRAFT);
        next.setVersion(0);
        next.setIsDeleted(0);
        if (isBlank(next.getChangeReason()))
        {
            next.setChangeReason("修订自规则行 " + baseRuleId);
        }
        applicabilityMapper.insert(next);
        return next.getId();
    }

    @Override
    public EsopRuleCheckVO check(Long ruleId)
    {
        MesEsopApplicability rule = require(ruleId);
        EsopRuleCheckVO vo = new EsopRuleCheckVO();
        validateStatic(rule, vo);
        if (rule.getEffectiveTime() != null)
        {
            LocalDateTime expire = rule.getExpireTime();
            List<MesEsopApplicability> overlaps = applicabilityMapper.selectActiveOverlaps(
                    rule.getApplicabilityCode(), rule.getEffectiveTime(), expire, rule.getId());
            if (!overlaps.isEmpty())
            {
                vo.getErrors().add("与同编码 ACTIVE 行生效区间重叠（行链区间不重叠不变量）：" + overlaps.stream()
                        .map(o -> "id=" + o.getId() + "(v" + o.getVersionSeq() + ")").toList());
            }
        }
        // SOP 指向校验（Y08 必须指向具体 SOP；悬空=静态预检警告，运行时按 MISSING 处理，首期 OBSERVE）
        if (rule.getSopId() == null)
        {
            vo.getErrors().add("规则必须指向具体 SOP（Y08）");
        }
        else
        {
            SopContentQueryPort port = sopPortProvider.getIfAvailable();
            if (port == null)
            {
                vo.getWarnings().add("SOP 内容端口未装配：发布可用，运行时该 SOP 将按 MISSING 处理（悬空不阻断）");
            }
            else
            {
                SopMasterSummary master = port.findMaster(rule.getSopId());
                if (master == null)
                {
                    vo.getWarnings().add("SOP 引用悬空（主档不可查）：运行时按 MISSING，安全类将不可豁免");
                }
                else if (!EsopConstants.MODE_ANY.equals(rule.getProductMatchMode()) && rule.getProductId() == null)
                {
                    vo.getErrors().add("产品维度 EXACT 必须给出 product_id");
                }
            }
        }
        vo.setPass(vo.getErrors().isEmpty());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int publish(Long ruleId)
    {
        MesEsopApplicability rule = require(ruleId);
        if (!EsopConstants.RULE_DRAFT.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅 DRAFT 规则行可发布（行链不可变，当前状态 " + rule.getRuleStatus() + "）");
        }
        EsopRuleCheckVO checkVo = check(ruleId);
        if (!Boolean.TRUE.equals(checkVo.getPass()))
        {
            throw new ServiceException("发布前静态预检未通过：" + String.join("；", checkVo.getErrors()));
        }
        // 同 code 旧 ACTIVE 行关段：expire = 新行 effective（左闭右开 Y11，同事务）
        List<MesEsopApplicability> actives = applicabilityMapper.selectList(
                new LambdaQueryWrapper<MesEsopApplicability>()
                        .eq(MesEsopApplicability::getApplicabilityCode, rule.getApplicabilityCode())
                        .eq(MesEsopApplicability::getRuleStatus, EsopConstants.RULE_ACTIVE));
        for (MesEsopApplicability old : actives)
        {
            MesEsopApplicability close = new MesEsopApplicability();
            close.setId(old.getId());
            close.setVersion(old.getVersion());
            close.setRuleStatus(EsopConstants.RULE_INACTIVE);
            LocalDateTime newExpire = rule.getEffectiveTime() != null
                    && old.getEffectiveTime() != null
                    && !old.getEffectiveTime().isBefore(rule.getEffectiveTime())
                            ? old.getEffectiveTime() : rule.getEffectiveTime();
            close.setExpireTime(newExpire);
            applicabilityMapper.updateById(close);
        }
        MesEsopApplicability activate = new MesEsopApplicability();
        activate.setId(rule.getId());
        activate.setVersion(rule.getVersion());
        activate.setRuleStatus(EsopConstants.RULE_ACTIVE);
        return applicabilityMapper.updateById(activate);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int disable(Long ruleId)
    {
        MesEsopApplicability rule = require(ruleId);
        if (!EsopConstants.RULE_ACTIVE.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅 ACTIVE 规则行可停用（当前状态 " + rule.getRuleStatus() + "）");
        }
        MesEsopApplicability upd = new MesEsopApplicability();
        upd.setId(rule.getId());
        upd.setVersion(rule.getVersion());
        upd.setRuleStatus(EsopConstants.RULE_INACTIVE);
        // 停用即刻失效：段尾收敛到当前时刻（左闭右开，之后不再命中）
        upd.setExpireTime(LocalDateTime.now());
        return applicabilityMapper.updateById(upd);
    }

    @Override
    public List<MesEsopApplicability> listBySop(Long sopId)
    {
        if (sopId == null)
        {
            throw new ServiceException("sopId 必填");
        }
        return applicabilityMapper.selectList(new LambdaQueryWrapper<MesEsopApplicability>()
                .eq(MesEsopApplicability::getSopId, sopId)
                .orderByAsc(MesEsopApplicability::getId));
    }

    @Override
    public List<MesEsopApplicability> versions(String applicabilityCode)
    {
        return applicabilityMapper.selectList(new LambdaQueryWrapper<MesEsopApplicability>()
                .eq(MesEsopApplicability::getApplicabilityCode, applicabilityCode)
                .orderByDesc(MesEsopApplicability::getVersionSeq));
    }

    @Override
    public List<MesEsopMatchItemRule> hits(Long applicabilityId)
    {
        return matchItemRuleMapper.selectList(new LambdaQueryWrapper<MesEsopMatchItemRule>()
                .eq(MesEsopMatchItemRule::getApplicabilityId, applicabilityId)
                .orderByDesc(MesEsopMatchItemRule::getId)
                .last("limit 200"));
    }

    @Override
    public com.baomidou.mybatisplus.core.metadata.IPage<MesEsopApplicability> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopApplicability> page, MesEsopApplicability query)
    {
        return applicabilityMapper.selectPage(page, buildWrapper(query));
    }

    @Override
    public MesEsopApplicability selectById(Long id)
    {
        return applicabilityMapper.selectById(id);
    }

    // ------------------------------------------------------------------

    private LambdaQueryWrapper<MesEsopApplicability> buildWrapper(MesEsopApplicability query)
    {
        LambdaQueryWrapper<MesEsopApplicability> w = new LambdaQueryWrapper<>();
        if (query != null)
        {
            w.like(!isBlank(query.getRuleName()), MesEsopApplicability::getRuleName, query.getRuleName());
            w.eq(!isBlank(query.getApplicabilityCode()), MesEsopApplicability::getApplicabilityCode, query.getApplicabilityCode());
            w.eq(!isBlank(query.getRuleStatus()), MesEsopApplicability::getRuleStatus, query.getRuleStatus());
            w.eq(query.getProductId() != null, MesEsopApplicability::getProductId, query.getProductId());
            w.eq(query.getSopId() != null, MesEsopApplicability::getSopId, query.getSopId());
            w.eq(query.getOperationSeq() != null, MesEsopApplicability::getOperationSeq, query.getOperationSeq());
        }
        w.orderByDesc(MesEsopApplicability::getId);
        return w;
    }

    private void normalize(MesEsopApplicability rule)
    {
        if (rule.getProductMatchMode() == null)
        {
            rule.setProductMatchMode(EsopConstants.MODE_EXACT);
        }
        defaultAny(rule);
        // 路线恒 ANY 灰显（Y04/C25）：一期不提供路线维度判定，禁配置引用
        rule.setRoutingMatchMode(EsopConstants.MODE_ANY);
        rule.setRoutingId(null);
        rule.setRoutingVersionId(null);
    }

    private static void defaultAny(MesEsopApplicability rule)
    {
        if (rule.getProductSeriesMatchMode() == null) rule.setProductSeriesMatchMode(EsopConstants.MODE_ANY);
        if (rule.getProductCategoryMatchMode() == null) rule.setProductCategoryMatchMode(EsopConstants.MODE_ANY);
        if (rule.getOperationMatchMode() == null) rule.setOperationMatchMode(EsopConstants.MODE_EXACT);
        if (rule.getBomMatchMode() == null) rule.setBomMatchMode(EsopConstants.MODE_ANY);
        if (rule.getEquipmentTypeMatchMode() == null) rule.setEquipmentTypeMatchMode(EsopConstants.MODE_ANY);
        if (rule.getEquipmentMatchMode() == null) rule.setEquipmentMatchMode(EsopConstants.MODE_ANY);
        if (rule.getMoldTypeMatchMode() == null) rule.setMoldTypeMatchMode(EsopConstants.MODE_ANY);
        if (rule.getMoldMatchMode() == null) rule.setMoldMatchMode(EsopConstants.MODE_ANY);
        if (rule.getWorkstationMatchMode() == null) rule.setWorkstationMatchMode(EsopConstants.MODE_ANY);
        if (rule.getPriority() == null) rule.setPriority(0);
    }

    private void validateStatic(MesEsopApplicability rule, EsopRuleCheckVO vo)
    {
        if (isBlank(rule.getRuleName()))
        {
            vo.getErrors().add("规则名称必填");
        }
        if (rule.getEffectiveTime() == null)
        {
            vo.getErrors().add("生效区间起点必填（左闭右开 Y11）");
        }
        if (rule.getExpireTime() != null && rule.getEffectiveTime() != null
                && !rule.getExpireTime().isAfter(rule.getEffectiveTime()))
        {
            vo.getErrors().add("expire_time 必须晚于 effective_time（左闭右开区间非空）");
        }
        if (EsopConstants.MODE_EXACT.equals(rule.getProductMatchMode()) && rule.getProductId() == null)
        {
            vo.getErrors().add("产品维度 EXACT 必须给出 product_id");
        }
        if (EsopConstants.MODE_ANY.equals(rule.getProductMatchMode()) && rule.getProductId() != null)
        {
            vo.getErrors().add("产品维度 ANY 不得携带 product_id（未知≠通配，两语义分离）");
        }
        if (EsopConstants.MODE_EXACT.equals(rule.getProductSeriesMatchMode())
                || EsopConstants.MODE_EXACT.equals(rule.getProductCategoryMatchMode()))
        {
            vo.getErrors().add("系列/类别维度一期无主档载体，仅允许 ANY（防御性 NO_MATCH 不代替配置错误）");
        }
        if (EsopConstants.MODE_EXACT.equals(rule.getOperationMatchMode())
                && rule.getOperationSeq() == null && isBlank(rule.getOperationName()))
        {
            vo.getErrors().add("工序维度 EXACT 至少给出 operation_seq 或 operation_name");
        }
        if (rule.getPriority() == null)
        {
            vo.getWarnings().add("优先级缺省按 0 处理");
        }
    }

    private static void copyConditions(MesEsopApplicability from, MesEsopApplicability to)
    {
        to.setRuleName(from.getRuleName());
        to.setSopId(from.getSopId());
        to.setSopVersionId(from.getSopVersionId());
        to.setProductId(from.getProductId());
        to.setProductMatchMode(from.getProductMatchMode());
        to.setProductSeriesId(from.getProductSeriesId());
        to.setProductSeriesMatchMode(from.getProductSeriesMatchMode());
        to.setProductCategoryId(from.getProductCategoryId());
        to.setProductCategoryMatchMode(from.getProductCategoryMatchMode());
        to.setOperationSeq(from.getOperationSeq());
        to.setOperationName(from.getOperationName());
        to.setOperationId(from.getOperationId());
        to.setOperationMatchMode(from.getOperationMatchMode());
        to.setBomVersion(from.getBomVersion());
        to.setBomMatchMode(from.getBomMatchMode());
        to.setRoutingId(from.getRoutingId());
        to.setRoutingVersionId(from.getRoutingVersionId());
        to.setRoutingMatchMode(from.getRoutingMatchMode());
        to.setEquipmentTypeCode(from.getEquipmentTypeCode());
        to.setEquipmentTypeMatchMode(from.getEquipmentTypeMatchMode());
        to.setEquipmentCode(from.getEquipmentCode());
        to.setEquipmentMatchMode(from.getEquipmentMatchMode());
        to.setMoldTypeCode(from.getMoldTypeCode());
        to.setMoldTypeMatchMode(from.getMoldTypeMatchMode());
        to.setMoldId(from.getMoldId());
        to.setMoldMatchMode(from.getMoldMatchMode());
        to.setWorkstationSiteId(from.getWorkstationSiteId());
        to.setWorkstationMatchMode(from.getWorkstationMatchMode());
        to.setEffectiveTime(from.getEffectiveTime());
        to.setExpireTime(from.getExpireTime());
        to.setPriority(from.getPriority());
        to.setRemark(from.getRemark());
    }

    private static void applyChanges(MesEsopApplicability from, MesEsopApplicability to)
    {
        if (from == null)
        {
            return;
        }
        // 修订语义：仅覆盖显式携带（非空）的条件字段，其余保持基行继承；
        // 清空语义：ANY 维度引用列必须为空——逐维清洗在 normalize 完成
        overlayIfPresent(from.getRuleName(), to::setRuleName);
        overlayIfPresent(from.getSopId(), to::setSopId);
        overlayIfPresent(from.getSopVersionId(), to::setSopVersionId);
        overlayIfPresent(from.getProductId(), to::setProductId);
        overlayIfPresent(from.getProductMatchMode(), to::setProductMatchMode);
        overlayIfPresent(from.getProductSeriesId(), to::setProductSeriesId);
        overlayIfPresent(from.getProductSeriesMatchMode(), to::setProductSeriesMatchMode);
        overlayIfPresent(from.getProductCategoryId(), to::setProductCategoryId);
        overlayIfPresent(from.getProductCategoryMatchMode(), to::setProductCategoryMatchMode);
        overlayIfPresent(from.getOperationSeq(), to::setOperationSeq);
        overlayIfPresent(from.getOperationName(), to::setOperationName);
        overlayIfPresent(from.getOperationId(), to::setOperationId);
        overlayIfPresent(from.getOperationMatchMode(), to::setOperationMatchMode);
        overlayIfPresent(from.getBomVersion(), to::setBomVersion);
        overlayIfPresent(from.getBomMatchMode(), to::setBomMatchMode);
        overlayIfPresent(from.getRoutingId(), to::setRoutingId);
        overlayIfPresent(from.getRoutingVersionId(), to::setRoutingVersionId);
        overlayIfPresent(from.getRoutingMatchMode(), to::setRoutingMatchMode);
        overlayIfPresent(from.getEquipmentTypeCode(), to::setEquipmentTypeCode);
        overlayIfPresent(from.getEquipmentTypeMatchMode(), to::setEquipmentTypeMatchMode);
        overlayIfPresent(from.getEquipmentCode(), to::setEquipmentCode);
        overlayIfPresent(from.getEquipmentMatchMode(), to::setEquipmentMatchMode);
        overlayIfPresent(from.getMoldTypeCode(), to::setMoldTypeCode);
        overlayIfPresent(from.getMoldTypeMatchMode(), to::setMoldTypeMatchMode);
        overlayIfPresent(from.getMoldId(), to::setMoldId);
        overlayIfPresent(from.getMoldMatchMode(), to::setMoldMatchMode);
        overlayIfPresent(from.getWorkstationSiteId(), to::setWorkstationSiteId);
        overlayIfPresent(from.getWorkstationMatchMode(), to::setWorkstationMatchMode);
        overlayIfPresent(from.getEffectiveTime(), to::setEffectiveTime);
        overlayIfPresent(from.getExpireTime(), to::setExpireTime);
        overlayIfPresent(from.getPriority(), to::setPriority);
        overlayIfPresent(from.getRemark(), to::setRemark);
        overlayIfPresent(from.getChangeReason(), to::setChangeReason);
    }

    private static <T> void overlayIfPresent(T value, java.util.function.Consumer<T> setter)
    {
        if (value != null)
        {
            setter.accept(value);
        }
    }

    private MesEsopApplicability require(Long id)
    {
        MesEsopApplicability rule = id == null ? null : applicabilityMapper.selectById(id);
        if (rule == null)
        {
            throw new ServiceException("适用规则行不存在: " + id);
        }
        return rule;
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
