package com.bory.gad.vehicle.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionQuery;
import com.bory.gad.vehicle.archive.vo.VehicleInspectionVO;

/** 车辆年检及定期检验记录服务。 */
public interface IVehicleInspectionService {

    IPage<VehicleInspectionVO> page(VehicleInspectionQuery query);

    VehicleInspectionVO detail(Long companyId, Long id);

    String create(VehicleInspectionCreateRequest request, String idempotencyKey);

    void rectify(Long companyId, Long id, String remark, String idempotencyKey);
}
