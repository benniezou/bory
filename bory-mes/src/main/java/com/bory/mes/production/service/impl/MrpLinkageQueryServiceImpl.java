package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderStateLog;
import com.bory.mes.production.domain.vo.MrpCompareResultVO;
import com.bory.mes.production.domain.vo.MrpCompareRowVO;
import com.bory.mes.production.domain.vo.ProductionOrderMrpTraceVO;
import com.bory.mes.production.mapper.MrpCompareMapper;
import com.bory.mes.production.mapper.MrpPlanRunMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMrpRelMapper;
import com.bory.mes.production.mapper.ProductionOrderStateLogMapper;
import com.bory.mes.production.service.IMrpLinkageQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * MRP 联动查询实现
 * <p>
 * 对比口径：aShortage/bShortage 都是「已落库建议量」之和（采购缺口 + 生产建议净需求），
 * 与运算时「净需求 = 毛需求 − 供应」的供给缺口语义一致；changeType 以缺口有无与
 * 三项数量是否变化判定，避免把仅需求重排（数量不变）误报成变化。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Service
public class MrpLinkageQueryServiceImpl implements IMrpLinkageQueryService
{
    private static final String CHANGE_ADDED = "ADDED";

    private static final String CHANGE_REMOVED = "REMOVED";

    private static final String CHANGE_CHANGED = "CHANGED";

    private static final String CHANGE_UNCHANGED = "UNCHANGED";

    @Autowired
    private MrpCompareMapper compareMapper;

    @Autowired
    private MrpPlanRunMapper runMapper;

    @Autowired
    private ProductionOrderMapper orderMapper;

    @Autowired
    private ProductionOrderMrpRelMapper relMapper;

    @Autowired
    private ProductionOrderStateLogMapper stateLogMapper;

    @Override
    public MrpCompareResultVO compareBatches(Long runIdA, Long runIdB)
    {
        if (runIdA == null || runIdB == null)
        {
            throw new ServiceException("请选择要对比的两个运算批次");
        }
        if (Objects.equals(runIdA, runIdB))
        {
            throw new ServiceException("基准批次与对比批次不能相同");
        }
        MrpPlanRun runA = runMapper.selectById(runIdA);
        MrpPlanRun runB = runMapper.selectById(runIdB);
        if (runA == null || runB == null)
        {
            throw new ServiceException("运算批次不存在或已删除");
        }

        List<MrpCompareRowVO> rows = compareMapper.compareByRun(runIdA, runIdB);
        List<MrpCompareRowVO> result = new ArrayList<>();
        MrpCompareResultVO vo = new MrpCompareResultVO();
        vo.setRunA(runA);
        vo.setRunB(runB);
        int added = 0;
        int removed = 0;
        int changed = 0;
        int unchanged = 0;
        for (MrpCompareRowVO row : rows)
        {
            // 总缺口 = 采购建议缺口 + 生产建议净需求，与「已承诺但未落库的供应」口径对齐
            row.setAShortageQty(nvl(row.getAPurchaseQty()).add(nvl(row.getAProductionQty())));
            row.setBShortageQty(nvl(row.getBPurchaseQty()).add(nvl(row.getBProductionQty())));
            row.setDeltaNetQty(nvl(row.getBNetQty()).subtract(nvl(row.getANetQty())));
            row.setDeltaPurchaseQty(nvl(row.getBPurchaseQty()).subtract(nvl(row.getAPurchaseQty())));
            row.setDeltaProductionQty(nvl(row.getBProductionQty()).subtract(nvl(row.getAProductionQty())));
            row.setDeltaShortageQty(nvl(row.getBShortageQty()).subtract(nvl(row.getAShortageQty())));
            row.setChangeType(judge(row));
            switch (row.getChangeType())
            {
                case CHANGE_ADDED -> added++;
                case CHANGE_REMOVED -> removed++;
                case CHANGE_CHANGED -> changed++;
                default -> unchanged++;
            }
            result.add(row);
        }
        vo.setRows(result);
        vo.setTotalRows(result.size());
        vo.setAddedCount(added);
        vo.setRemovedCount(removed);
        vo.setChangedCount(changed);
        vo.setUnchangedCount(unchanged);
        return vo;
    }

    @Override
    public ProductionOrderMrpTraceVO selectOrderTrace(Long orderId)
    {
        ProductionOrder order = orderId == null ? null : orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("生产工单不存在或已删除");
        }
        ProductionOrderMrpTraceVO vo = new ProductionOrderMrpTraceVO();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getMoNo());
        vo.setMrpBatchNo(order.getMrpBatchNo());
        vo.setMrpSuggestionId(order.getMrpSuggestionId());
        vo.setBomLevel(order.getBomLevel());
        vo.setParentOrderId(order.getParentOrderId());
        vo.setParentOrderNo(order.getParentOrderNo());
        vo.setSuggestions(relMapper.selectByOrderId(order.getId()));

        // 递归 CTE 返回自身 + 全部祖先，父链展示要去掉自身
        List<ProductionOrder> chain = orderMapper.selectAncestorChain(order.getId());
        if (chain != null)
        {
            chain.removeIf(item -> Objects.equals(item.getId(), order.getId()));
        }
        vo.setAncestors(chain == null ? List.of() : chain);
        List<ProductionOrder> children = orderMapper.selectChildrenByParentIds(List.of(order.getId()));
        vo.setChildren(children == null ? List.of() : children);
        return vo;
    }

    @Override
    public List<ProductionOrderStateLog> selectStateLogs(Long orderId)
    {
        if (orderId == null)
        {
            throw new ServiceException("生产工单ID不能为空");
        }
        return stateLogMapper.selectList(new LambdaQueryWrapper<ProductionOrderStateLog>()
                .eq(ProductionOrderStateLog::getOrderId, orderId)
                .orderByDesc(ProductionOrderStateLog::getOperateTime)
                .orderByDesc(ProductionOrderStateLog::getId));
    }

    /**
     * 变化判定：先看缺口有无（新增/消失），再看三项数量是否变动，都无变化才算不变。
     */
    private String judge(MrpCompareRowVO row)
    {
        boolean aHasGap = nvl(row.getAShortageQty()).signum() > 0;
        boolean bHasGap = nvl(row.getBShortageQty()).signum() > 0;
        if (!aHasGap && bHasGap)
        {
            return CHANGE_ADDED;
        }
        if (aHasGap && !bHasGap)
        {
            return CHANGE_REMOVED;
        }
        if (nvl(row.getDeltaNetQty()).signum() != 0 || nvl(row.getDeltaPurchaseQty()).signum() != 0
                || nvl(row.getDeltaProductionQty()).signum() != 0)
        {
            return CHANGE_CHANGED;
        }
        return CHANGE_UNCHANGED;
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }
}
