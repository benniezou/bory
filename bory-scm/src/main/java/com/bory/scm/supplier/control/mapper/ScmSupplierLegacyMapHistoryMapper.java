package com.bory.scm.supplier.control.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.control.domain.ScmSupplierLegacyMapHistory;

import org.apache.ibatis.annotations.Mapper;

/**
 * 新旧供应商主档映射变更历史 Mapper（仅追加）。
 */
@Mapper
public interface ScmSupplierLegacyMapHistoryMapper extends BaseMapper<ScmSupplierLegacyMapHistory>
{
}
