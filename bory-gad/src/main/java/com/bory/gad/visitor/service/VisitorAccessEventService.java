package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorAccessEventQuery;
import com.bory.gad.visitor.dto.VisitorAccessEventReportRequest;
import com.bory.gad.visitor.vo.VisitorAccessEventVO;

/** 05.7 通行事件。 */
public interface VisitorAccessEventService {

    IPage<VisitorAccessEventVO> page(VisitorAccessEventQuery query);

    Long report(VisitorAccessEventReportRequest request, String idempotencyKey);
}
