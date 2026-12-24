package com.bory.scm.supplier.bank.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccount;

public interface ScmSupplierBankAccountMapper extends BaseMapper<ScmSupplierBankAccount>
{
    @Select("SELECT * FROM scm_supplier_bank_account WHERE id = #{id} FOR UPDATE")
    ScmSupplierBankAccount selectByIdForUpdate(@Param("id") Long id);
}
