package com.bory.gad.dorm.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.dorm.base.domain.DormRoom;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DormRoomMapper extends BaseMapper<DormRoom> {

    /**
     * 按主键对房间加行锁（入住/退宿/调宿等后续子批次在事务内先锁房间再重查）。
     */
    @Select("SELECT * FROM gad_dormitory_room WHERE id = #{id} FOR UPDATE")
    DormRoom lockById(@Param("id") Long id);
}
