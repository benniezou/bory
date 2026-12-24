package com.bory.scm.supplier.qualification.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationReview;

public interface ScmSupplierQualificationReviewMapper extends BaseMapper<ScmSupplierQualificationReview>
{
    @Select("SELECT * FROM scm_supplier_qualification_review WHERE qualification_version_id = #{versionId} "
            + "ORDER BY review_round, reviewed_at, id")
    List<ScmSupplierQualificationReview> selectByVersionId(@Param("versionId") Long versionId);

    @Select("SELECT MAX(review_round) FROM scm_supplier_qualification_review "
            + "WHERE qualification_version_id = #{versionId}")
    Integer selectMaxRoundByVersionId(@Param("versionId") Long versionId);
}
