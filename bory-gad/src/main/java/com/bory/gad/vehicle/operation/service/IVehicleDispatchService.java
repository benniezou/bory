package com.bory.gad.vehicle.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchQuery;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchUpsertRequest;
import com.bory.gad.vehicle.operation.vo.VehicleDispatchVO;

/** 车辆派车单服务（gad_vehicle_dispatch）。 */
public interface IVehicleDispatchService {

    IPage<VehicleDispatchVO> page(VehicleDispatchQuery query);

    VehicleDispatchVO detail(Long companyId, Long id);

    String create(VehicleDispatchUpsertRequest request, String rawKey);

    void update(VehicleDispatchUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void start(Long companyId, Long id, String rawKey);

    void markReturned(Long companyId, Long id, String rawKey);

    void complete(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, VehicleActionRequest request, String rawKey);
}
