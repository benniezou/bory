package com.bory.mes.production.service.mrp;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.core.domain.BaseEntity;
import com.bory.mes.production.domain.MrpAllocation;
import com.bory.mes.production.domain.MrpProductionSuggestion;
import com.bory.mes.production.domain.MrpRequirement;
import com.bory.mes.production.domain.MrpShortage;
import com.bory.mes.production.domain.MrpSupply;
import com.bory.mes.production.mapper.MrpAllocationMapper;
import com.bory.mes.production.mapper.MrpProductionSuggestionMapper;
import com.bory.mes.production.mapper.MrpRequirementMapper;
import com.bory.mes.production.mapper.MrpShortageMapper;
import com.bory.mes.production.mapper.MrpSupplyMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * MRP 快照写入器：按 plan_run_id 先删后插，保证同一批次重跑幂等
 * <p>
 * 四张快照表没有 del_flag，删除为物理删除。写入顺序 requirement → supply →
 * allocation → shortage（无外键，顺序只影响排障阅读）。事务由调用方
 * （MrpServiceImpl.runGlobalMrp 的 @Transactional）控制，失败整体回滚，
 * P4a 的 FAILED 批次留痕走独立事务，不受影响。
 * </p>
 * <p>
 * 生产建议是带生命周期的业务单据（OPEN/CONVERTED/IGNORED），不能按批次物理删除：
 * 重跑只清本批次尚未下推的 OPEN 建议，CONVERTED 建议与其下推关系保持不变。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Component
public class MrpSnapshotWriter
{
    @Autowired
    private MrpRequirementMapper requirementMapper;

    @Autowired
    private MrpSupplyMapper supplyMapper;

    @Autowired
    private MrpAllocationMapper allocationMapper;

    @Autowired
    private MrpShortageMapper shortageMapper;

    @Autowired
    private MrpProductionSuggestionMapper productionSuggestionMapper;

    /**
     * 删除本批次已有的四类快照（幂等重跑的第一道保障）。
     */
    public void deleteByRun(Long planRunId)
    {
        requirementMapper.delete(new LambdaQueryWrapper<MrpRequirement>()
                .eq(MrpRequirement::getPlanRunId, planRunId));
        supplyMapper.delete(new LambdaQueryWrapper<MrpSupply>()
                .eq(MrpSupply::getPlanRunId, planRunId));
        allocationMapper.delete(new LambdaQueryWrapper<MrpAllocation>()
                .eq(MrpAllocation::getPlanRunId, planRunId));
        shortageMapper.delete(new LambdaQueryWrapper<MrpShortage>()
                .eq(MrpShortage::getPlanRunId, planRunId));
        // 生产建议只清本批次未下推的 OPEN 行，已转工单的保留溯源
        productionSuggestionMapper.delete(new LambdaQueryWrapper<MrpProductionSuggestion>()
                .eq(MrpProductionSuggestion::getPlanRunId, planRunId)
                .eq(MrpProductionSuggestion::getStatus, "OPEN"));
    }

    /**
     * 整批写入四类快照；审计操作人由调用方传入，避免依赖线程上下文。
     */
    public void save(MrpExpansionResult result, String operator)
    {
        for (MrpRequirement row : result.getRequirements())
        {
            fillAudit(row, operator);
            requirementMapper.insert(row);
        }
        for (MrpSupply row : result.getSupplies())
        {
            fillAudit(row, operator);
            supplyMapper.insert(row);
        }
        for (MrpAllocation row : result.getAllocations())
        {
            fillAudit(row, operator);
            allocationMapper.insert(row);
        }
        for (MrpShortage row : result.getShortages())
        {
            fillAudit(row, operator);
            shortageMapper.insert(row);
        }
        for (MrpProductionSuggestion row : result.getProductionSuggestions())
        {
            fillAudit(row, operator);
            productionSuggestionMapper.insert(row);
        }
    }

    private void fillAudit(BaseEntity entity, String operator)
    {
        if (!StringUtils.hasText(entity.getCreateBy()))
        {
            entity.setCreateBy(operator);
        }
        if (!StringUtils.hasText(entity.getUpdateBy()))
        {
            entity.setUpdateBy(operator);
        }
    }
}
