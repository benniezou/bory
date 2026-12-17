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

    ServiceRequestDetailVO detail(Long companyId, Long id);

    List<ServiceHandlingRecordVO> handlingRecords(Long companyId, Long id);

    ServiceEvaluationVO evaluation(Long companyId, Long id);

    String create(ServiceRequestUpsertRequest request, String rawKey);

    void update(ServiceRequestUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void accept(Long companyId, Long id, String comment, String rawKey);

    void reject(Long companyId, Long id, String reason, String rawKey);

    void assign(Long companyId, Long id, Long nextHandlerId, String remark, String rawKey);

    void transfer(Long companyId, Long id, Long nextHandlerId, String remark, String rawKey);

    void process(Long companyId, Long id, String handlingResult, String handlingRemark, String rawKey);

    void waitAction(Long companyId, Long id, String handlingRemark, String rawKey);

    void complete(Long companyId, Long id, String handlingResult, String handlingRemark,
                  String resultDescription, String rawKey);

    void confirm(Long companyId, Long id, String comment, String rawKey);

    void reopen(Long companyId, Long id, String reason, String rawKey);

    void withdraw(Long companyId, Long id, String reason, String rawKey);

    void cancel(Long companyId, Long id, String reason, String rawKey);

    String evaluate(Long companyId, Long id, ServiceEvaluationRequest request, String rawKey);
}
