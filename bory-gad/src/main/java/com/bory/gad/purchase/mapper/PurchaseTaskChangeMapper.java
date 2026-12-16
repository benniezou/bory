package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.PurchaseTaskChange;
import org.apache.ibatis.annotations.Mapper;

/** 采购任务变更留痕 Mapper（只追加，不提供通用修改入口）。 */
@Mapper
public interface PurchaseTaskChangeMapper extends BaseMapper<PurchaseTaskChange> {
}
