package com.bory.pmc.mapper;

import java.util.List;

import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.PmcMpsPlan;
import com.bory.pmc.domain.vo.PmcCalendarVO;
import com.bory.pmc.domain.vo.PmcScheduleTaskVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 排程跨表只读 Mapper（车间主数据 / 物料快照 / 历史工单车间分布 / MPS 需求优先级）
 * <p>
 * 只读不写：本接口没有任何 UPDATE/INSERT。排程需要的「车间下拉」直接查 site
 * （production 侧没有按 primary_usage 过滤的服务方法）；「物料历史最常用车间」是对
 * production_order 的 GROUP BY 聚合，{@code IProductionOrderService} 只暴露工单级接口，无法复用；
 * 需求优先级要经 pmc_mps_demand_rel → pmc_demand_line → pmc_demand 三表链路取 MIN，也是聚合读法。
 * MPS 行读取复用本模块实体 PmcMpsLine/PmcMpsPlan（PmcMps* 服务归 MPS 切片，不依赖其实现）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcScheduleSourceMapper
{
    /**
     * 生产车间下拉：site.primary_usage='PRODUCTION' 且 ENABLED 未删除。
     * 现网主数据尚未维护 PRODUCTION 站点时返回空列表（属数据缺口，调用方必须容忍）。
     */
    List<PmcCalendarVO.WorkshopOption> selectProductionSites();

    /**
     * 按ID批量取 site（校验排程入参车间 + 车间编码/名称快照补数）
     */
    List<PmcCalendarVO.WorkshopOption> selectSitesByIds(@Param("siteIds") List<Long> siteIds);

    /**
     * 来源 MPS 计划中已审核、计划量>0、尚未被本排程计划占用的行（自动排程的行来源）
     */
    List<PmcMpsLine> selectApprovedMpsLines(@Param("mpsPlanId") Long mpsPlanId,
            @Param("excludeIds") List<Long> excludeIds);

    /**
     * MPS 计划头（补计划号，只读）
     */
    List<PmcMpsPlan> selectMpsPlansByIds(@Param("ids") List<Long> ids);

    /**
     * MPS 行对应需求单的最高优先级（MIN，1 最高）；无需求关联的行不在结果中，服务层默认 5
     */
    List<PmcScheduleTaskVO.MpsLinePriority> selectDemandPriorityByMpsLineIds(@Param("mpsLineIds") List<Long> mpsLineIds);

    /**
     * 物料→车间历史命中数：production_order 按 product_id×workshop_site_id 计数（不含作废工单），
     * 服务层取命中数最高的车间作为默认分配
     */
    List<PmcScheduleTaskVO.MaterialWorkshopHit> selectMaterialWorkshopHits(@Param("materialIds") List<Long> materialIds);

    /**
     * 独立排程（无 MPS 来源）时的物料快照：编码/名称/规格/基本单位（单位名取字典 erp_material_unit）
     */
    List<PmcScheduleTaskVO.MaterialSnapshot> selectMaterialSnapshots(@Param("materialIds") List<Long> materialIds);
}
