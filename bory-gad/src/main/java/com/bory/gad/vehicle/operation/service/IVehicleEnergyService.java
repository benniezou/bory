package com.bory.gad.vehicle.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyQuery;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyUpsertRequest;
import com.bory.gad.vehicle.operation.vo.VehicleEnergyRecordVO;

/** 车辆能源补给记录服务（gad_vehicle_energy_record）。 */
public interface IVehicleEnergyService {

    IPage<VehicleEnergyRecordVO> page(VehicleEnergyQuery query);

    VehicleEnergyRecordVO detail(Long companyId, Long id);

    String create(VehicleEnergyUpsertRequest request, String rawKey);

    void update(VehicleEnergyUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void reverse(Long companyId, Long id, String rawKey);
}
