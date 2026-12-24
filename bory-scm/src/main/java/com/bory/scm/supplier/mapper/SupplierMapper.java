package com.bory.scm.supplier.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.domain.Supplier;

/**
 * 供应商基本信息Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 生成列 active_credit_code 不参与映射，唯一性由库端索引兜底。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
public interface SupplierMapper extends BaseMapper<Supplier>
{
}