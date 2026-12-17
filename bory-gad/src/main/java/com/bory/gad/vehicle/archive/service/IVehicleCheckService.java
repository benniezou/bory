package com.bory.gad.vehicle.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.archive.dto.VehicleCheckCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleCheckQuery;
import com.bory.gad.vehicle.archive.vo.VehicleCheckRecordVO;

/** 车辆日常安全检查记录服务。 */
public interface IVehicleCheckService {

    IPage<VehicleCheckRecordVO> page(VehicleCheckQuery query);

    VehicleCheckRecordVO detail(Long companyId, Long id);

    String create(VehicleCheckCreateRequest request, String idempotencyKey);

    void confirm(Long companyId, Long id, String idempotencyKey);
}
