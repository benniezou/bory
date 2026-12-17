package com.bory.gad.vehicle.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.archive.dto.DriverQualificationQuery;
import com.bory.gad.vehicle.archive.dto.DriverQualificationUpsertRequest;
import com.bory.gad.vehicle.archive.vo.DriverQualificationVO;

/** 驾驶员及车辆操作人员资格证照服务。 */
public interface IDriverQualificationService {

    IPage<DriverQualificationVO> page(DriverQualificationQuery query);

    DriverQualificationVO detail(Long companyId, Long id);

    String create(DriverQualificationUpsertRequest request, String idempotencyKey);

    void update(DriverQualificationUpsertRequest request, String idempotencyKey);

    void changeStatus(Long companyId, Long id, String targetStatus, String reason, String idempotencyKey);

    void verify(Long companyId, Long id, String idempotencyKey);
}
