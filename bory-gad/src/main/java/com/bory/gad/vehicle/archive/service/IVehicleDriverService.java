package com.bory.gad.vehicle.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.archive.dto.VehicleDriverQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDriverUpsertRequest;
import com.bory.gad.vehicle.archive.vo.VehicleDriverVO;

/** 车辆驾驶员及操作人员档案服务。 */
public interface IVehicleDriverService {

    IPage<VehicleDriverVO> page(VehicleDriverQuery query);

    VehicleDriverVO detail(Long companyId, Long id);

    String create(VehicleDriverUpsertRequest request, String idempotencyKey);

    void update(VehicleDriverUpsertRequest request, String idempotencyKey);

    void changeStatus(Long companyId, Long id, String targetStatus, String reason, String idempotencyKey);
}
