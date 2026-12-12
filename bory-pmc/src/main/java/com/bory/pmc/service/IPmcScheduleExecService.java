package com.bory.pmc.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import com.bory.pmc.domain.vo.PmcScheduleExecVO;

/**
 * PMC 排程任务执行状态聚合服务（BORY-12-0173，只读）。
 * <p>
 * 以工单/报工/领料事实派生任务执行状态，替代对回写型 task_status 的依赖：
 * 看板行 = 任务 + 关联工单事实 + 派生状态/比率；漏斗 = 全量任务按派生状态计数。
 * 本服务不写任何表，也不改 task_status 的既有读写路径。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public interface IPmcScheduleExecService
{
    /**
     * 执行看板分页（含派生字段）。
     *
     * @param page           分页对象
     * @param planId         排程计划过滤（可空）
     * @param workshopSiteId 车间过滤（可空）
     * @param keyword        物料编码/名称、工单号模糊（可空）
     */
    IPage<PmcScheduleExecVO> selectExecPage(Page<PmcScheduleExecVO> page, Long planId,
            Long workshopSiteId, String keyword);

    /**
     * 派生状态漏斗（复用监控总览漏斗行形态）：按字典取值域排序；
     * 建单关联丢失（有 production_order_id 但工单行缺失/软删）计入独立桶 LINK_MISSING，
     * 字典外工单状态计入 taskStatus=null 的 UNKNOWN 桶——两者都不并入正常档，不被静默计数。
     */
    List<PmcMonitorOverviewVO.FunnelStat> execFunnelStats();
}
