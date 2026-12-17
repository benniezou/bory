package com.bory.gad.vehicle.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationQuery;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationReviewRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationUpsertRequest;
import com.bory.gad.vehicle.operation.vo.VehicleApplicationDetailVO;
import com.bory.gad.vehicle.operation.vo.VehicleApplicationVO;

/** 公务用车申请服务（gad_vehicle_application / gad_vehicle_application_review）。 */
public interface IVehicleApplicationService {

    IPage<VehicleApplicationVO> page(VehicleApplicationQuery query);

    VehicleApplicationDetailVO detail(Long companyId, Long id);

    String create(VehicleApplicationUpsertRequest request, String rawKey);

    void update(VehicleApplicationUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void review(Long companyId, Long id, VehicleApplicationReviewRequest request, String rawKey);

    void withdraw(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, VehicleActionRequest request, String rawKey);
}
