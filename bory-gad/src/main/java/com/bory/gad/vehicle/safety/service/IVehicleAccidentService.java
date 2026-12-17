package com.bory.gad.vehicle.safety.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentQuery;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentUpsertRequest;
import com.bory.gad.vehicle.safety.vo.VehicleAccidentVO;

/** 车辆事故记录服务（gad_vehicle_accident）。 */
public interface IVehicleAccidentService {

    IPage<VehicleAccidentVO> page(VehicleAccidentQuery query);

    VehicleAccidentVO detail(Long companyId, Long id);

    String create(VehicleAccidentUpsertRequest request, String rawKey);

    void update(VehicleAccidentUpsertRequest request, String rawKey);

    void investigate(Long companyId, Long id, VehicleAccidentActionRequest request, String rawKey);

    void process(Long companyId, Long id, VehicleAccidentActionRequest request, String rawKey);

    void resolve(Long companyId, Long id, VehicleAccidentResolveRequest request, String rawKey);

    void close(Long companyId, Long id, VehicleAccidentActionRequest request, String rawKey);
}
