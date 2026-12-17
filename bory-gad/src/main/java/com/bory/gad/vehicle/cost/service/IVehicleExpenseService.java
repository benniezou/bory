package com.bory.gad.vehicle.cost.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncLogQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncResultRequest;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseUpsertRequest;
import com.bory.gad.vehicle.cost.vo.VehicleExpenseSyncLogVO;
import com.bory.gad.vehicle.cost.vo.VehicleExpenseVO;

/** 车辆费用登记及 GAD-10 费用归集交接服务（gad_vehicle_expense / gad_vehicle_expense_sync_log）。 */
public interface IVehicleExpenseService {

    IPage<VehicleExpenseVO> page(VehicleExpenseQuery query);

    VehicleExpenseVO detail(Long companyId, Long id);

    String create(VehicleExpenseUpsertRequest request, String rawKey);

    void update(VehicleExpenseUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, VehicleExpenseActionRequest request, String rawKey);

    IPage<VehicleExpenseSyncLogVO> syncLogsPage(VehicleExpenseSyncLogQuery query);

    void markSyncResult(Long companyId, Long logId, VehicleExpenseSyncResultRequest request, String rawKey);
}
