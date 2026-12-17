package com.bory.gad.vehicle.history.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.history.dto.VehicleHistoryQuery;
import com.bory.gad.vehicle.history.vo.VehicleBusinessHistoryVO;

/** 车辆业务历史及审计快照服务（只追加、不修改、不删除）。 */
public interface IVehicleHistoryService {

    /** 追加一条业务历史，返回历史记录ID。 */
    Long record(Long companyId, String businessType, Long businessId, String changeType,
                String beforeSnapshotJson, String afterSnapshotJson, String changeReason, Long operatorId);

    IPage<VehicleBusinessHistoryVO> page(VehicleHistoryQuery query);

    VehicleBusinessHistoryVO detail(Long companyId, Long id);
}
