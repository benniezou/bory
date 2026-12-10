package com.bory.fms.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmCashFlowItem;

/** 现金流量项目档案服务 */
public interface IFmCashFlowItemService
{
    List<FmCashFlowItem> selectEnabledList();

    IPage<FmCashFlowItem> selectPage(Page<FmCashFlowItem> page, FmCashFlowItem query);

    Long create(FmCashFlowItem item);

    void update(FmCashFlowItem item);

    void delete(Long id);
}
