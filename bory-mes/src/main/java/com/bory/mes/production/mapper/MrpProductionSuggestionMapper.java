package com.bory.mes.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.MrpProductionSuggestion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * MRP 生产建议 Mapper
 * <p>
 * 下推前按 id 升序 for update 锁行，锁顺序固定可避免并发下推交叉死锁；
 * 状态校验与置 CONVERTED 在同一事务内完成。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Mapper
public interface MrpProductionSuggestionMapper extends BaseMapper<MrpProductionSuggestion>
{
    /**
     * 按ID批量锁定建议行（按 id 升序，避免死锁）。
     */
    List<MrpProductionSuggestion> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按ID锁定单条建议（忽略入口用）。
     */
    MrpProductionSuggestion selectByIdForUpdate(@Param("id") Long id);

    /**
     * 查询某批次下的全部建议（用于父子链路补全）。
     */
    List<MrpProductionSuggestion> selectByPlanRun(@Param("planRunId") Long planRunId);

    /**
     * 按父建议ID查询直接子建议。
     */
    List<MrpProductionSuggestion> selectChildrenByParentIds(@Param("parentIds") List<Long> parentIds);
}
