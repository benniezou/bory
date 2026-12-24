package com.bory.scm.supplier.supply.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReview;

public interface ScmSupplierSupplyQualificationReviewMapper
        extends BaseMapper<ScmSupplierSupplyQualificationReview>
{
    @Select("SELECT * FROM scm_supplier_supply_qualification_review "
            + "WHERE apply_id = #{applyId} ORDER BY review_round ASC, id ASC")
    List<ScmSupplierSupplyQualificationReview> selectByApplyId(@Param("applyId") Long applyId);

    @Select("SELECT * FROM scm_supplier_supply_qualification_review "
            + "WHERE qualification_version_id = #{versionId} ORDER BY review_round ASC, id ASC")
    List<ScmSupplierSupplyQualificationReview> selectByVersionId(@Param("versionId") Long versionId);

    @Select("SELECT MAX(review_round) FROM scm_supplier_supply_qualification_review "
            + "WHERE apply_id = #{applyId}")
    Integer selectMaxRoundByApplyId(@Param("applyId") Long applyId);
}
