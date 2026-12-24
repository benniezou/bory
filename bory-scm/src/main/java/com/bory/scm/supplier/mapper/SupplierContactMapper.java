package com.bory.scm.supplier.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.domain.SupplierContact;

/**
 * 供应商联系人Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 生成列 active_primary_supplier_id 不参与映射，「每供应商一个启用主要联系人」由库端唯一索引兜底。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
public interface SupplierContactMapper extends BaseMapper<SupplierContact>
{
}