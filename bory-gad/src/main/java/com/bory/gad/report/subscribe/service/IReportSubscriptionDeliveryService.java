package com.bory.gad.report.subscribe.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryActionRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryCreateRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryQuery;
import com.bory.gad.report.subscribe.vo.ReportSubscriptionDeliveryVO;

/** 报表订阅发送记录服务。 */
public interface IReportSubscriptionDeliveryService {

    IPage<ReportSubscriptionDeliveryVO> page(ReportSubscriptionDeliveryQuery query);

    ReportSubscriptionDeliveryVO detail(Long companyId, Long id);

    String create(ReportSubscriptionDeliveryCreateRequest request, String rawKey);

    void send(Long companyId, Long id, ReportSubscriptionDeliveryActionRequest request,
              String rawKey);

    void complete(Long companyId, Long id, ReportSubscriptionDeliveryActionRequest request,
                  String rawKey);

    void fail(Long companyId, Long id, ReportSubscriptionDeliveryActionRequest request,
              String rawKey);
}
