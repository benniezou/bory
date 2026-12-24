package com.bory.scm.supplier.quality.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssueRel;

public interface ScmSupplierQualityIssueRelMapper extends BaseMapper<ScmSupplierQualityIssueRel>
{
    @Select("SELECT * FROM scm_supplier_quality_issue_rel WHERE issue_id = #{issueId} "
            + "AND supplier_id = #{supplierId} AND responsibility_type = #{responsibilityType} LIMIT 1")
    ScmSupplierQualityIssueRel selectByIssueSupplierType(@Param("issueId") Long issueId,
            @Param("supplierId") Long supplierId,
            @Param("responsibilityType") String responsibilityType);

    @Select("SELECT * FROM scm_supplier_quality_issue_rel WHERE issue_id = #{issueId} ORDER BY id")
    List<ScmSupplierQualityIssueRel> selectByIssueId(@Param("issueId") Long issueId);
}
