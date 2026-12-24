package com.bory.scm.supplier.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.domain.SupplierBankAccount;

/**
 * 供应商银行账户Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 账号密文、末四位与 HMAC 指纹由服务层维护，生成列 active_default_supplier_id 不参与映射。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
public interface SupplierBankAccountMapper extends BaseMapper<SupplierBankAccount>
{
}