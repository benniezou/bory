package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VehicleParkingRequest;
import com.bory.gad.visitor.dto.VehicleQuery;
import com.bory.gad.visitor.dto.VehicleRequest;
import com.bory.gad.visitor.vo.VehicleVO;

/** 访客来访车辆与停车登记（GAD-05 05.9）。 */
public interface VisitorVehicleService {

    IPage<VehicleVO> page(VehicleQuery query);

    VehicleVO detail(Long companyId, Long id);

    Long create(VehicleRequest request, String idempotencyKey);

    void entry(Long companyId, Long id, Integer version, String entryAt);

    void exit(Long companyId, Long id, Integer version, String exitAt);

    void parking(Long id, VehicleParkingRequest request);
}
