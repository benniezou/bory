package com.bory.gad.vehicle.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.archive.dto.VehicleContractQuery;
import com.bory.gad.vehicle.archive.dto.VehicleContractUpsertRequest;
import com.bory.gad.vehicle.archive.vo.VehicleContractVO;

/** 车辆租赁及外包合同服务。 */
public interface IVehicleContractService {

    IPage<VehicleContractVO> page(VehicleContractQuery query);

    VehicleContractVO detail(Long companyId, Long id);

    String create(VehicleContractUpsertRequest request, String idempotencyKey);

    void update(VehicleContractUpsertRequest request, String idempotencyKey);

    void activate(Long companyId, Long id, String idempotencyKey);

    void terminate(Long companyId, Long id, String reason, String idempotencyKey);
}
