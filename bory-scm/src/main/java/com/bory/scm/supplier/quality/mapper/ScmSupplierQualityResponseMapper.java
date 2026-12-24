package com.bory.scm.supplier.quality.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityResponse;

public interface ScmSupplierQualityResponseMapper extends BaseMapper<ScmSupplierQualityResponse>
{
    @Select("SELECT * FROM scm_supplier_quality_response WHERE source_request_id = #{sourceRequestId} "
            + "LIMIT 1")
    ScmSupplierQualityResponse selectBySourceRequest(@Param("sourceRequestId") String sourceRequestId);

    @Select("SELECT COALESCE(MAX(response_round), 0) FROM scm_supplier_quality_response "
            + "WHERE issue_id = #{issueId} AND supplier_id = #{supplierId}")
    int selectMaxRound(@Param("issueId") Long issueId, @Param("supplierId") Long supplierId);

    @Select("SELECT * FROM scm_supplier_quality_response WHERE issue_id = #{issueId} "
            + "ORDER BY response_round, id")
    List<ScmSupplierQualityResponse> selectByIssueId(@Param("issueId") Long issueId);

    @Select("SELECT * FROM scm_supplier_quality_response WHERE id = #{id} FOR UPDATE")
    ScmSupplierQualityResponse selectByIdForUpdate(@Param("id") Long id);
}
