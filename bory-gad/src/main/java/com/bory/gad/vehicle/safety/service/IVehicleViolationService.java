package com.bory.gad.vehicle.safety.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.safety.dto.VehicleViolationActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleViolationQuery;
import com.bory.gad.vehicle.safety.dto.VehicleViolationUpsertRequest;
import com.bory.gad.vehicle.safety.vo.VehicleViolationVO;

/** 车辆违章记录服务（gad_vehicle_violation）。 */
public interface IVehicleViolationService {

    IPage<VehicleViolationVO> page(VehicleViolationQuery query);

    VehicleViolationVO detail(Long companyId, Long id);

    String create(VehicleViolationUpsertRequest request, String rawKey);

    void update(VehicleViolationUpsertRequest request, String rawKey);

    void handle(Long companyId, Long id, VehicleViolationActionRequest request, String rawKey);

    void dispute(Long companyId, Long id, VehicleViolationActionRequest request, String rawKey);

    void complete(Long companyId, Long id, VehicleViolationActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, VehicleViolationActionRequest request, String rawKey);
}
