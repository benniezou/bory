package com.bory.scm.supplier.bank.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChange;

public interface ScmSupplierBankChangeMapper extends BaseMapper<ScmSupplierBankChange>
{
    @Select("SELECT * FROM scm_supplier_bank_change WHERE id = #{id} FOR UPDATE")
    ScmSupplierBankChange selectByIdForUpdate(@Param("id") Long id);

    @Select("<script>SELECT COUNT(1) FROM scm_supplier_bank_change "
            + "WHERE bank_account_id = #{bankAccountId} "
            + "AND change_status IN ('SUBMITTED', 'UNDER_REVIEW', 'APPROVED') "
            + "<if test='excludeChangeId != null'>AND id &lt;&gt; #{excludeChangeId} </if>"
            + "</script>")
    Long countInFlightByAccountId(@Param("bankAccountId") Long bankAccountId,
            @Param("excludeChangeId") Long excludeChangeId);
}
