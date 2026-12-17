package com.bory.gad.report.subscribe.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionQuery;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionStatusRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionUpsertRequest;
import com.bory.gad.report.subscribe.vo.ReportSubscriptionVO;

/** 报表订阅服务。 */
public interface IReportSubscriptionService {

    IPage<ReportSubscriptionVO> page(ReportSubscriptionQuery query);

    ReportSubscriptionVO detail(Long companyId, Long id);

    String create(ReportSubscriptionUpsertRequest request, String rawKey);

    void update(Long id, ReportSubscriptionUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ReportSubscriptionStatusRequest request,
                      String rawKey);
}
