package com.bory.scm.supplier.admission.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionReview;

public interface ScmSupplierAdmissionReviewMapper extends BaseMapper<ScmSupplierAdmissionReview>
{
    @Select("SELECT MAX(review_round) FROM scm_supplier_admission_review WHERE admission_id = #{admissionId}")
    Integer selectMaxRound(@Param("admissionId") Long admissionId);

    @Select("SELECT * FROM scm_supplier_admission_review WHERE admission_id = #{admissionId} "
            + "AND review_round = #{reviewRound} ORDER BY step_no, id")
    List<ScmSupplierAdmissionReview> selectByRound(@Param("admissionId") Long admissionId,
            @Param("reviewRound") Integer reviewRound);

    @Select("SELECT * FROM scm_supplier_admission_review WHERE admission_id = #{admissionId} "
            + "ORDER BY reviewed_at, id")
    List<ScmSupplierAdmissionReview> selectByAdmissionId(@Param("admissionId") Long admissionId);
}
