package com.bory.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.MrpProductionSuggestion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Select("<script>"
            + "select * from mrp_production_suggestion where del_flag = '0' and id in "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + " order by id for update"
            + "</script>")
    List<MrpProductionSuggestion> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按ID锁定单条建议（忽略入口用）。
     */
    @Select("select * from mrp_production_suggestion where id = #{id} and del_flag = '0' for update")
    MrpProductionSuggestion selectByIdForUpdate(@Param("id") Long id);

    /**
     * 查询某批次下的全部建议（用于父子链路补全）。
     */
    @Select("select * from mrp_production_suggestion where del_flag = '0' and plan_run_id = #{planRunId} order by bom_level, id")
    List<MrpProductionSuggestion> selectByPlanRun(@Param("planRunId") Long planRunId);

    /**
     * 按父建议ID查询直接子建议。
     */
    @Select("<script>"
            + "select * from mrp_production_suggestion where del_flag = '0' and parent_suggestion_id in "
            + "<foreach collection='parentIds' item='pid' open='(' separator=',' close=')'>#{pid}</foreach>"
            + " order by id"
            + "</script>")
    List<MrpProductionSuggestion> selectChildrenByParentIds(@Param("parentIds") List<Long> parentIds);
}
