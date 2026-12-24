package com.bory.scm.supplier.delivery.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResource;

public interface ScmDeliveryResourceMapper extends BaseMapper<ScmDeliveryResource>
{
    @Select("SELECT * FROM scm_delivery_resource WHERE id = #{id} FOR UPDATE")
    ScmDeliveryResource selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_delivery_resource WHERE resource_code = #{resourceCode} LIMIT 1")
    ScmDeliveryResource selectByResourceCode(@Param("resourceCode") String resourceCode);
}
