package com.bory.gad.vehicle.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentUpsertRequest;
import com.bory.gad.vehicle.archive.vo.VehicleDocumentVO;

/** 车辆证照档案服务。 */
public interface IVehicleDocumentService {

    IPage<VehicleDocumentVO> page(VehicleDocumentQuery query);

    VehicleDocumentVO detail(Long companyId, Long id);

    String create(VehicleDocumentUpsertRequest request, String idempotencyKey);

    void update(VehicleDocumentUpsertRequest request, String idempotencyKey);

    void changeStatus(Long companyId, Long id, String targetStatus, String reason, String idempotencyKey);
}
