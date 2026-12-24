package com.bory.scm.supplier.delivery.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResourceCapacity;

public interface ScmDeliveryResourceCapacityMapper extends BaseMapper<ScmDeliveryResourceCapacity>
{
    @Select("SELECT * FROM scm_delivery_resource_capacity WHERE resource_id = #{resourceId} "
            + "AND rule_status = 'ACTIVE' ORDER BY weekday, start_time, id")
    List<ScmDeliveryResourceCapacity> selectActiveByResourceId(@Param("resourceId") Long resourceId);
}
