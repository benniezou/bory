package com.bory.fms.base.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.base.domain.CashFlowItem;

/** 现金流量项目档案服务 */
public interface ICashFlowItemService
{
    List<CashFlowItem> selectEnabledList();

    IPage<CashFlowItem> selectPage(Page<CashFlowItem> page, CashFlowItem query);

    Long create(CashFlowItem item);

    void update(CashFlowItem item);

    void delete(Long id);
}
