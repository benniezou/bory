package com.bory.system.number.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.system.number.domain.SysNumberRuleSegment;

/**
 * 统一业务编码规则片段 Mapper
 *
 * @author bory
 */
public interface SysNumberRuleSegmentMapper extends BaseMapper<SysNumberRuleSegment>
{
    /**
     * 按规则版本查片段（按 segment_order 升序）
     */
    List<SysNumberRuleSegment> selectByRuleId(@Param("ruleId") Long ruleId);

    /**
     * 批量插入片段（草稿保存/发布新版本时整组写入）
     */
    int batchInsert(@Param("segments") List<SysNumberRuleSegment> segments);

    /**
     * 删除某规则版本的全部片段（仅用于草稿重存；已发布版本不允许调用）
     */
    int deleteByRuleId(@Param("ruleId") Long ruleId);
}
