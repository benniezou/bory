package com.bory.scm.supplier.bank.mapper;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankControl;

public interface ScmSupplierBankControlMapper extends BaseMapper<ScmSupplierBankControl>
{
    @Insert("INSERT IGNORE INTO scm_supplier_bank_control "
            + "(id, supplier_id, currency_code, account_usage, primary_account_id, version, updated_at) "
            + "VALUES (#{id}, #{supplierId}, #{currencyCode}, #{accountUsage}, NULL, 1, #{updatedAt})")
    int insertIgnore(@Param("id") Long id, @Param("supplierId") Long supplierId,
            @Param("currencyCode") String currencyCode, @Param("accountUsage") String accountUsage,
            @Param("updatedAt") LocalDateTime updatedAt);

    @Select("SELECT * FROM scm_supplier_bank_control WHERE supplier_id = #{supplierId} "
            + "AND currency_code = #{currencyCode} AND account_usage = #{accountUsage} FOR UPDATE")
    ScmSupplierBankControl selectForUpdate(@Param("supplierId") Long supplierId,
            @Param("currencyCode") String currencyCode, @Param("accountUsage") String accountUsage);
}
