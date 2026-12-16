package com.bory.fms.workbench.service;

import com.bory.fms.workbench.domain.dto.DashboardSummary;

/** 财务工作台汇总 */
public interface IDashboardSummaryService
{
    /** periodId 为空时取最近一个会计期间 */
    DashboardSummary summary(Long periodId);
}
