package com.bory.gad.vehicle.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.operation.dto.VehicleTripDepartRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTripReturnRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripStopInput;
import com.bory.gad.vehicle.operation.dto.VehicleTripUpsertRequest;
import com.bory.gad.vehicle.operation.vo.VehicleTripDetailVO;
import com.bory.gad.vehicle.operation.vo.VehicleTripVO;

import java.util.List;

/** 车辆行程服务（gad_vehicle_trip / gad_vehicle_trip_stop）。 */
public interface IVehicleTripService {

    IPage<VehicleTripVO> page(VehicleTripQuery query);

    VehicleTripDetailVO detail(Long companyId, Long id);

    String create(VehicleTripUpsertRequest request, String rawKey);

    void update(VehicleTripUpsertRequest request, String rawKey);

    void replaceStops(Long companyId, Long id, List<VehicleTripStopInput> stops, String rawKey);

    void depart(Long companyId, Long id, VehicleTripDepartRequest request, String rawKey);

    void returnTrip(Long companyId, Long id, VehicleTripReturnRequest request, String rawKey);

    void complete(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, String rawKey);
}
