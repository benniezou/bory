package com.bory.gad.vehicle.safety.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionProcessRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionQuery;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionUpsertRequest;
import com.bory.gad.vehicle.safety.vo.VehicleExceptionVO;

/** 车辆异常及故障登记服务（gad_vehicle_exception）。 */
public interface IVehicleExceptionService {

    IPage<VehicleExceptionVO> page(VehicleExceptionQuery query);

    VehicleExceptionVO detail(Long companyId, Long id);

    String create(VehicleExceptionUpsertRequest request, String rawKey);

    void update(VehicleExceptionUpsertRequest request, String rawKey);

    void process(Long companyId, Long id, VehicleExceptionProcessRequest request, String rawKey);

    void resolve(Long companyId, Long id, VehicleExceptionResolveRequest request, String rawKey);

    void close(Long companyId, Long id, VehicleExceptionActionRequest request, String rawKey);
}
