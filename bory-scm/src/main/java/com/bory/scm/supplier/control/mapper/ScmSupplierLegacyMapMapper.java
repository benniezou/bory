package com.bory.scm.supplier.control.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.control.domain.ScmSupplierLegacyMap;

import org.apache.ibatis.annotations.Mapper;

/**
 * 新旧供应商主档映射 Mapper（守卫侧只读；写入口在映射维护服务，N-226-04 不含）。
 */
@Mapper
public interface ScmSupplierLegacyMapMapper extends BaseMapper<ScmSupplierLegacyMap>
{
}
