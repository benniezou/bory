package com.bory.gad.dorm.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.dorm.base.domain.DormBed;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DormBedMapper extends BaseMapper<DormBed> {

    /**
     * 按主键对床位加行锁（入住分配/调宿等后续子批次在事务内先锁床位再重查状态与入住冲突）。
     */
    @Select("SELECT * FROM gad_dormitory_bed WHERE id = #{id} FOR UPDATE")
    DormBed lockById(@Param("id") Long id);
}
