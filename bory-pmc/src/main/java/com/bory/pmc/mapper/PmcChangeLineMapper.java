package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcChangeLine;
import com.bory.pmc.domain.vo.PmcChangeOrderVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 计划变更明细 Mapper
 * <p>
 * 单行的增删改查走 BaseMapper + Wrapper；本接口只有列表页行数统计一条聚合 SQL
 * （join/聚合必须写 XML 的口径）。批量 IN 由调用方保证单批 ≤ 500。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcChangeLineMapper extends BaseMapper<PmcChangeLine>
{
    /**
     * 按变更单批量统计行数，一次 group by 回填整页（避免列表 N+1）。
     * 返回形状复用 {@link PmcChangeOrderVO}：change_id 映射到 id，调用方只取 lineCount。
     */
    List<PmcChangeOrderVO> selectLineCounts(@Param("changeIds") List<Long> changeIds);
}
