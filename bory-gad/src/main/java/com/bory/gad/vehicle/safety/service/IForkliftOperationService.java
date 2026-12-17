package com.bory.gad.vehicle.safety.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationAbnormalRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationActionRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCompleteRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCreateRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationQuery;
import com.bory.gad.vehicle.safety.vo.ForkliftOperationVO;

/** 叉车操作运行记录服务（gad_forklift_operation_record）。 */
public interface IForkliftOperationService {

    IPage<ForkliftOperationVO> page(ForkliftOperationQuery query);

    ForkliftOperationVO detail(Long companyId, Long id);

    String create(ForkliftOperationCreateRequest request, String rawKey);

    void complete(Long companyId, Long id, ForkliftOperationCompleteRequest request, String rawKey);

    void abnormal(Long companyId, Long id, ForkliftOperationAbnormalRequest request, String rawKey);

    void cancel(Long companyId, Long id, ForkliftOperationActionRequest request, String rawKey);
}
