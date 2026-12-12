package com.bory.pmc.mapper;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcScheduleTask;
import com.bory.pmc.domain.vo.PmcScheduleTaskVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 排程任务 Mapper
 * <p>
 * 单表读写走 MyBatis-Plus；跨表事实（行号清理、产能占用聚合、MPS 行状态回写）
 * 写在 PmcScheduleTaskMapper.xml。产能占用 {@link #selectWorkshopDailyLoad} 用递归日期维表
 * 把任务按覆盖天数均摊到 车间×日期，一条聚合 SQL 出全量矩阵，杜绝逐日查库。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcScheduleTaskMapper extends BaseMapper<PmcScheduleTask>
{
    /**
     * 物理清理某计划下可重排的旧任务（task_status 为 PENDING/CANCELLED 且未建单）。
     * <p>
     * 用物理删除而非逻辑删除：uk_pmc_schedule_task(plan_id, line_no, del_flag) 下，
     * 反复「逻辑删除→按同一 line_no 重建」会在 del_flag='2' 上撞唯一键，物理清理可重入。
     * 已建单（ORDERED 及以后）任务不在清理范围，服务层先行拒绝这类计划的自动重排。
     * </p>
     */
    int purgeRerunnableTasks(@Param("planId") Long planId);

    /**
     * 取某计划下 PENDING/CANCELLED 任务的来源 MPS 行ID（清理前采集，用于把 SCHEDULED 复位回 APPROVED）
     */
    List<Long> selectRerunnableMpsLineIds(@Param("planId") Long planId);

    /**
     * 计划下仍存在有效任务（非 CANCELLED）占用的 MPS 行ID，自动排程按此幂等去重
     */
    List<Long> selectOccupiedMpsLineIds(@Param("planId") Long planId);

    /**
     * 统计某组 MPS 行上「未建单且未取消」的排程任务数（production_order_id 为空且状态非 CANCELLED）。
     * MPS 计划关闭/取消前的下游事实校验（Q093），调用方保证单批 ≤ 500。
     */
    long countUnorderedTasksByMpsLineIds(@Param("mpsLineIds") List<Long> mpsLineIds);

    /**
     * 删除任务前清理同键（plan_id + line_no）的历史逻辑删除行，避免 uk_pmc_schedule_task 冲突
     */
    int purgeDeletedTaskKeys(@Param("taskIds") List<Long> taskIds);

    /**
     * 删除计划前物理清理该计划全部历史逻辑删除任务（del_flag='2'），同 uk 键冲突原因
     */
    int purgeDeletedTasksByPlanIds(@Param("planIds") List<Long> planIds);

    /**
     * 回写 MPS 行状态（只按传入行ID集合更新，且校验当前状态），排程切片唯一的 pmc_mps_line 写入点
     */
    int updateMpsLineStatus(@Param("mpsLineIds") List<Long> mpsLineIds, @Param("fromStatus") String fromStatus,
            @Param("toStatus") String toStatus, @Param("operator") String operator);

    /**
     * 按计划汇总任务数与已建单数（计划列表补数）
     */
    List<PmcScheduleTaskVO.PlanTaskCount> selectTaskCountByPlanIds(@Param("planIds") List<Long> planIds);

    /**
     * 车间×日期产能占用：任务量按 plan_start_date..plan_end_date 覆盖天数均摊（口径见 XML 注释）。
     *
     * @param beginDate 统计起（含）
     * @param endDate   统计止（含），跨度由服务层限制在 366 天内
     * @param siteIds   车间ID集合（走 idx_pmc_task_site_date 首列过滤）
     */
    List<PmcScheduleTaskVO.DailyLoadRow> selectWorkshopDailyLoad(@Param("beginDate") LocalDate beginDate,
            @Param("endDate") LocalDate endDate, @Param("siteIds") List<Long> siteIds);
}
