package com.bory.scm.supplier.bank.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccountVersion;

public interface ScmSupplierBankAccountVersionMapper extends BaseMapper<ScmSupplierBankAccountVersion>
{
    @Select("SELECT * FROM scm_supplier_bank_account_version WHERE id = #{id} FOR UPDATE")
    ScmSupplierBankAccountVersion selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_bank_account_version WHERE bank_account_id = #{bankAccountId} "
            + "ORDER BY version_no DESC, id DESC")
    List<ScmSupplierBankAccountVersion> selectByBankAccountId(@Param("bankAccountId") Long bankAccountId);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_bank_account_version "
            + "WHERE bank_account_id = #{bankAccountId}")
    Integer selectMaxVersionNo(@Param("bankAccountId") Long bankAccountId);

    @Select("<script>SELECT COUNT(1) FROM scm_supplier_bank_account_version v "
            + "JOIN scm_supplier_bank_account a ON a.id = v.bank_account_id "
            + "WHERE a.supplier_id = #{supplierId} AND v.account_no_hmac = #{hmac} "
            + "AND v.version_status IN ('PENDING', 'APPROVED', 'ACTIVE') "
            + "<if test='excludeAccountId != null'>AND v.bank_account_id &lt;&gt; #{excludeAccountId} </if>"
            + "</script>")
    Long countBlockingByHmac(@Param("supplierId") Long supplierId, @Param("hmac") String hmac,
            @Param("excludeAccountId") Long excludeAccountId);
}
