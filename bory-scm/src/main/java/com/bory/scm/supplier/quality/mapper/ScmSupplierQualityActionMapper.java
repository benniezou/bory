package com.bory.scm.supplier.quality.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityAction;

public interface ScmSupplierQualityActionMapper extends BaseMapper<ScmSupplierQualityAction>
{
    @Select("SELECT * FROM scm_supplier_quality_action WHERE issue_id = #{issueId} ORDER BY id")
    List<ScmSupplierQualityAction> selectByIssueId(@Param("issueId") Long issueId);

    @Select("SELECT * FROM scm_supplier_quality_action WHERE id = #{id} FOR UPDATE")
    ScmSupplierQualityAction selectByIdForUpdate(@Param("id") Long id);
}
