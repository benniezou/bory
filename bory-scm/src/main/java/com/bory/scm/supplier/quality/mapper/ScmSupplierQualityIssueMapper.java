package com.bory.scm.supplier.quality.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssue;

public interface ScmSupplierQualityIssueMapper extends BaseMapper<ScmSupplierQualityIssue>
{
    @Select("SELECT * FROM scm_supplier_quality_issue WHERE source_system = #{sourceSystem} "
            + "AND source_issue_id = #{sourceIssueId} LIMIT 1")
    ScmSupplierQualityIssue selectBySourceIssue(@Param("sourceSystem") String sourceSystem,
            @Param("sourceIssueId") String sourceIssueId);

    @Select("SELECT * FROM scm_supplier_quality_issue WHERE id = #{id} FOR UPDATE")
    ScmSupplierQualityIssue selectByIdForUpdate(@Param("id") Long id);
}
