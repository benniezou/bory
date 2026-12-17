package com.bory.gad.dorm.residence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DormAllocationMapper extends BaseMapper<DormAllocation> {

    /**
     * 按主键对入住分配加行锁（调宿完成/退宿完成在锁定房间、床位后再锁入住分配，
     * 校验入住分配的当前房间/床位未被并发调整）。
     */
    @Select("SELECT * FROM gad_dormitory_allocation WHERE id = #{id} FOR UPDATE")
    DormAllocation lockById(@Param("id") Long id);
}
