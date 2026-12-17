package com.bory.gad.vehicle.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.operation.dto.VehicleMeterCreateRequest;
import com.bory.gad.vehicle.operation.dto.VehicleMeterQuery;
import com.bory.gad.vehicle.operation.vo.VehicleMeterRecordVO;

/** 车辆计量记录服务（gad_vehicle_meter_record）。 */
public interface IVehicleMeterService {

    IPage<VehicleMeterRecordVO> page(VehicleMeterQuery query);

    VehicleMeterRecordVO detail(Long companyId, Long id);

    String create(VehicleMeterCreateRequest request, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);
}
