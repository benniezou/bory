package com.bory.gad.vehicle.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceQuery;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceUpsertRequest;
import com.bory.gad.vehicle.archive.vo.VehicleInsuranceVO;

/** 车辆保险记录服务。 */
public interface IVehicleInsuranceService {

    IPage<VehicleInsuranceVO> page(VehicleInsuranceQuery query);

    VehicleInsuranceVO detail(Long companyId, Long id);

    String create(VehicleInsuranceUpsertRequest request, String idempotencyKey);

    void update(VehicleInsuranceUpsertRequest request, String idempotencyKey);

    void cancel(Long companyId, Long id, String reason, String idempotencyKey);
}
