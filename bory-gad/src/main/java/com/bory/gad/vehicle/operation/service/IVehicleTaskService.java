package com.bory.gad.vehicle.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.operation.dto.VehicleTaskAssignRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTaskQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTaskUpsertRequest;
import com.bory.gad.vehicle.operation.vo.VehicleTaskVO;

/** 车辆任务服务（gad_vehicle_task）。 */
public interface IVehicleTaskService {

    IPage<VehicleTaskVO> page(VehicleTaskQuery query);

    VehicleTaskVO detail( Long id);

    String create(VehicleTaskUpsertRequest request, String rawKey);

    void update(VehicleTaskUpsertRequest request, String rawKey);

    void assign( Long id, VehicleTaskAssignRequest request, String rawKey);

    void start( Long id, String rawKey);

    void complete( Long id, String rawKey);

    void cancel( Long id, String rawKey);
}
