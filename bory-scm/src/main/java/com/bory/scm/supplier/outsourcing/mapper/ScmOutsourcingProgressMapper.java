package com.bory.scm.supplier.outsourcing.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingProgress;

public interface ScmOutsourcingProgressMapper extends BaseMapper<ScmOutsourcingProgress>
{
    @Select("SELECT * FROM scm_outsourcing_progress WHERE outsourcing_order_id = #{orderId} "
            + "AND source_request_id = #{sourceRequestId} ORDER BY id LIMIT 1")
    ScmOutsourcingProgress selectBySourceRequest(@Param("orderId") Long orderId,
            @Param("sourceRequestId") String sourceRequestId);

    @Select("SELECT COALESCE(MAX(progress_round), 0) FROM scm_outsourcing_progress "
            + "WHERE outsourcing_order_id = #{orderId}")
    int selectMaxRound(@Param("orderId") Long orderId);

    @Select("SELECT * FROM scm_outsourcing_progress WHERE outsourcing_order_id = #{orderId} "
            + "ORDER BY progress_round, id")
    List<ScmOutsourcingProgress> selectByOrderId(@Param("orderId") Long orderId);

    @Select("SELECT * FROM scm_outsourcing_progress WHERE id = #{id} FOR UPDATE")
    ScmOutsourcingProgress selectByIdForUpdate(@Param("id") Long id);
}
