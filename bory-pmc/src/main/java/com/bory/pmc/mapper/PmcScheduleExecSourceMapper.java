package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.vo.PmcScheduleExecVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 排程任务执行状态聚合——跨域只读 Mapper（BORY-12-0173）。
 * <p>
 * 沿用 {@code PmcMonitorSourceMapper} 的范式：pmc 侧一条聚合 SQL 直读
 * production_order / production_work_report / production_order_material，一律 SELECT，
 * 不让 MES 事件反向写 pmc 表（避免重新引入刚收口的跨域写耦合，原因同 VO javadoc）。
 * 派生状态与比率不在 SQL 里判，统一由服务层
 * {@link com.bory.pmc.domain.support.PmcScheduleExecRules} 计算，保证看板与漏斗单一口径。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Mapper
public interface PmcScheduleExecSourceMapper
{
    /**
     * 执行看板分页：以 pmc_schedule_task 有效行为主档，左联工单事实与报工/领料聚合。
     * 未建单行照常返回（工单侧字段 null）；软删工单视同未关联（不静默计入完工）。
     *
     * @param page           分页对象（Controller startPage 传入）
     * @param planId         排程计划过滤（可空）
     * @param workshopSiteId 车间过滤（可空）
     * @param keyword        物料编码/名称、工单号模糊（可空）
     */
    IPage<PmcScheduleExecVO> selectExecPage(Page<PmcScheduleExecVO> page, @Param("planId") Long planId,
            @Param("workshopSiteId") Long workshopSiteId, @Param("keyword") String keyword);

    /**
     * 漏斗取数用全量轻列（仅派生所需字段，不含报工/领料聚合）：
     * 任务量级受排程计划约束，全量一次进内存按派生状态分组（口径同分页看板）。
     */
    List<PmcScheduleExecVO> selectExecStatusFacts();
}
