package com.bory.scm.supplier.bank.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChangeReview;

public interface ScmSupplierBankChangeReviewMapper extends BaseMapper<ScmSupplierBankChangeReview>
{
    @Select("SELECT * FROM scm_supplier_bank_change_review WHERE bank_change_id = #{bankChangeId} "
            + "ORDER BY reviewed_at ASC, id ASC")
    List<ScmSupplierBankChangeReview> selectByChangeId(@Param("bankChangeId") Long bankChangeId);
}
