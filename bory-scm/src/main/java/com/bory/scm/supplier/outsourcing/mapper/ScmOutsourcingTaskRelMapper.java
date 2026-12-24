package com.bory.scm.supplier.outsourcing.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingTaskRel;

public interface ScmOutsourcingTaskRelMapper extends BaseMapper<ScmOutsourcingTaskRel>
{
    @Select("SELECT * FROM scm_outsourcing_task_rel WHERE outsourcing_order_id = #{orderId} "
            + "AND mes_task_id = #{mesTaskId} ORDER BY id LIMIT 1")
    ScmOutsourcingTaskRel selectByOrderAndTask(@Param("orderId") Long orderId,
            @Param("mesTaskId") String mesTaskId);

    @Select("SELECT * FROM scm_outsourcing_task_rel WHERE outsourcing_order_id = #{orderId} "
            + "ORDER BY id")
    List<ScmOutsourcingTaskRel> selectByOrderId(@Param("orderId") Long orderId);
}
