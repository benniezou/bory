package com.bory.pmc.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.support.PmcScheduleExecRules;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import com.bory.pmc.domain.vo.PmcScheduleExecVO;
import com.bory.pmc.mapper.PmcScheduleExecSourceMapper;
import com.bory.pmc.service.IPmcScheduleExecService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * PMC 排程任务执行状态聚合服务实现（BORY-12-0173，只读）。
 * <p>
 * 取数走 {@link PmcScheduleExecSourceMapper} 一条跨域聚合 SQL，派生计算走
 * {@link PmcScheduleExecRules} 单一口径；不写任何表、不改 task_status 读写路径。
 * 说明：之所以做「只读聚合」而非让 MES 事件回写 task_status——上一批 MES 耦合收口
 * 刚移除 bory-mes 对库存域的直连写，再引入 工单事件→pmc 表 的反向写会重开同类跨域
 * 写耦合，且回写点分散（下达/首报工/完工/作废四处）漏一处漏斗即失真；聚合口径
 * 与 production_order 事实天然一致。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Service
public class PmcScheduleExecServiceImpl implements IPmcScheduleExecService
{
    /** 漏斗独立桶：建单关联丢失（有工单ID但关联不到有效工单），不并入 ORDERED */
    static final String BUCKET_LINK_MISSING = "LINK_MISSING";

    /** 漏斗输出顺序（字典取值域 + 独立桶；UNKNOWN=null，仅在非空时尾列） */
    private static final List<String> FUNNEL_ORDER = List.of(
            PmcScheduleExecRules.EXEC_PENDING,
            PmcScheduleExecRules.EXEC_ORDERED,
            PmcScheduleExecRules.EXEC_RELEASED,
            PmcScheduleExecRules.EXEC_IN_PROGRESS,
            PmcScheduleExecRules.EXEC_COMPLETED,
            PmcScheduleExecRules.EXEC_CANCELLED,
            BUCKET_LINK_MISSING);

    @Autowired
    private PmcScheduleExecSourceMapper execSourceMapper;

    @Override
    public IPage<PmcScheduleExecVO> selectExecPage(Page<PmcScheduleExecVO> page, Long planId,
            Long workshopSiteId, String keyword)
    {
        IPage<PmcScheduleExecVO> rows = execSourceMapper.selectExecPage(page, planId, workshopSiteId,
                keyword == null || keyword.isBlank() ? null : keyword.trim());
        LocalDate today = LocalDate.now();
        for (PmcScheduleExecVO row : rows.getRecords())
        {
            PmcScheduleExecRules.applyDerived(row, today);
        }
        return rows;
    }

    @Override
    public List<PmcMonitorOverviewVO.FunnelStat> execFunnelStats()
    {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String key : FUNNEL_ORDER)
        {
            counts.put(key, 0);
        }
        int unknown = 0;
        for (PmcScheduleExecVO fact : execSourceMapper.selectExecStatusFacts())
        {
            String bucket;
            if (PmcScheduleExecRules.isOrderMissing(fact.getProductionOrderId(), fact.getMoStatus()))
            {
                bucket = BUCKET_LINK_MISSING;
            }
            else
            {
                bucket = PmcScheduleExecRules.deriveExecStatus(fact.getProductionOrderId(), fact.getMoStatus());
            }
            if (bucket == null)
            {
                // 字典外 mo_status：UNKNOWN 独立计数，不并进任何正常档
                unknown++;
            }
            else
            {
                counts.merge(bucket, 1, Integer::sum);
            }
        }

        List<PmcMonitorOverviewVO.FunnelStat> funnel = new ArrayList<>(counts.size() + 1);
        for (Map.Entry<String, Integer> entry : counts.entrySet())
        {
            funnel.add(funnelStat(entry.getKey(), entry.getValue()));
        }
        if (unknown > 0)
        {
            funnel.add(funnelStat(null, unknown));
        }
        return funnel;
    }

    private static PmcMonitorOverviewVO.FunnelStat funnelStat(String status, Integer count)
    {
        PmcMonitorOverviewVO.FunnelStat stat = new PmcMonitorOverviewVO.FunnelStat();
        stat.setTaskStatus(status);
        stat.setTaskCount(count);
        return stat;
    }
}
