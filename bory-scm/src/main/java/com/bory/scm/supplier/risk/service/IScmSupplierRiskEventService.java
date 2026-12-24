package com.bory.scm.supplier.risk.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventActionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventStatusRequest;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventActionVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventVO;

public interface IScmSupplierRiskEventService
{
    IPage<EventVO> pageEvents(Page<ScmSupplierRiskEvent> page, EventQuery query);

    EventDetailVO eventDetail(Long eventId);

    EventVO createEvent(EventCreateRequest request, Long operatorId);

    EventActionVO addEventAction(Long eventId, EventActionRequest request, Long operatorId);

    EventVO changeEventStatus(Long eventId, EventStatusRequest request, Long operatorId);
}
