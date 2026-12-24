package com.bory.scm.supplier.change.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeReview;

public interface ScmSupplierChangeReviewMapper extends BaseMapper<ScmSupplierChangeReview>
{
    @Select("SELECT * FROM scm_supplier_change_review WHERE change_id = #{changeId} "
            + "ORDER BY review_round ASC, reviewed_at ASC, id ASC")
    List<ScmSupplierChangeReview> selectByChangeId(@Param("changeId") Long changeId);

    @Select("SELECT MAX(review_round) FROM scm_supplier_change_review WHERE change_id = #{changeId}")
    Integer selectMaxRound(@Param("changeId") Long changeId);
}
