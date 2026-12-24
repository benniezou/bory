package com.bory.gad.vehicle.cost.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceFinishRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceLineRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceQuery;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceStartRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceUpsertRequest;
import com.bory.gad.vehicle.cost.vo.VehicleMaintenanceDetailVO;
import com.bory.gad.vehicle.cost.vo.VehicleMaintenanceVO;

/** 车辆维修保养单服务（gad_vehicle_maintenance / gad_vehicle_maintenance_line）。 */
public interface IVehicleMaintenanceService {

    IPage<VehicleMaintenanceVO> page(VehicleMaintenanceQuery query);

    VehicleMaintenanceDetailVO detail( Long id);

    String create(VehicleMaintenanceUpsertRequest request, String rawKey);

    void update(VehicleMaintenanceUpsertRequest request, String rawKey);

    void replaceLines( Long id, VehicleMaintenanceLineRequest request, String rawKey);

    void confirm( Long id, String rawKey);

    void start( Long id, VehicleMaintenanceStartRequest request, String rawKey);

    void finish( Long id, VehicleMaintenanceFinishRequest request, String rawKey);

    void accept( Long id, String rawKey);

    void cancel( Long id, VehicleMaintenanceActionRequest request, String rawKey);
}
