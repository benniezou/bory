package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcDemandLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 需求池明细 Mapper
 * <p>
 * 常规读写走 BaseMapper + Wrapper；唯一需要自定义 SQL 的地方是关闭/删除守卫：
 * pmc_mps_demand_rel 与本切片无实体归属（该表由 MPS 分配服务维护），不能为它新建 Mapper，
 * 故把「哪些需求行已被 MPS 分配」的反查挂在本接口 XML 上，一次 IN 查询替代逐行 count。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcDemandLineMapper extends BaseMapper<PmcDemandLine>
{
    /**
     * 反查已被 MPS 分配（pmc_mps_demand_rel 存在引用）的需求明细行ID。
     * 调用方保证 lineIds 非空且单批不超过 500。
     */
    List<Long> selectRelBoundLineIds(@Param("lineIds") List<Long> lineIds);

    /**
     * 行替换/删除前清理同（demand_id, line_no）的历史逻辑删除行，
     * 避免 uk_pmc_demand_line 二次软删 1062。
     */
    int purgeDeletedLineKeys(@Param("demandIds") List<Long> demandIds);
}
