package com.bory.fms.service;

import com.bory.fms.domain.dto.FmsDashboardSummary;

/** 财务工作台汇总 */
public interface IFmDashboardService
{
    /** periodId 为空时取最近一个会计期间 */
    FmsDashboardSummary summary(Long periodId);
}
