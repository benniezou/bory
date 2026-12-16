package com.bory.gad.visitor.service;

import com.bory.gad.visitor.vo.VisitorStatsVO;

/** 访客统计概览（05.12 统计看板）。 */
public interface VisitorStatsService {

    VisitorStatsVO overview(Long companyId, String dateFrom, String dateTo);
}
