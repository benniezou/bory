package com.bory.gad.affair.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.service.dto.ServiceEvaluationRequest;
import com.bory.gad.affair.service.dto.ServiceRequestQuery;
import com.bory.gad.affair.service.dto.ServiceRequestUpsertRequest;
import com.bory.gad.affair.service.vo.ServiceEvaluationVO;
import com.bory.gad.affair.service.vo.ServiceHandlingRecordVO;
import com.bory.gad.affair.service.vo.ServiceRequestDetailVO;
import com.bory.gad.affair.service.vo.ServiceRequestVO;

import java.util.List;

/** 行政服务申请服务（GAD-09.3 / 09.4 / 09.5）。 */
public interface IServiceRequestService {

    IPage<ServiceRequestVO> page(ServiceRequestQuery query);

    ServiceRequestDetailVO detail( Long id);

    List<ServiceHandlingRecordVO> handlingRecords( Long id);

    ServiceEvaluationVO evaluation( Long id);

    String create(ServiceRequestUpsertRequest request, String rawKey);

    void update(ServiceRequestUpsertRequest request, String rawKey);

    void submit( Long id, String rawKey);

    void accept( Long id, String comment, String rawKey);

    void reject( Long id, String reason, String rawKey);

    void assign( Long id, Long nextHandlerId, String remark, String rawKey);

    void transfer( Long id, Long nextHandlerId, String remark, String rawKey);

    void process( Long id, String handlingResult, String handlingRemark, String rawKey);

    void waitAction( Long id, String handlingRemark, String rawKey);

    void complete( Long id, String handlingResult, String handlingRemark,
                  String resultDescription, String rawKey);

    void confirm( Long id, String comment, String rawKey);

    void reopen( Long id, String reason, String rawKey);

    void withdraw( Long id, String reason, String rawKey);

    void cancel( Long id, String reason, String rawKey);

    String evaluate( Long id, ServiceEvaluationRequest request, String rawKey);
}
