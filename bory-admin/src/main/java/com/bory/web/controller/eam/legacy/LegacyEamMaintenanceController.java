package com.bory.web.controller.eam.legacy;

import com.bory.eam.inspection.support.InspIdempotency;
import com.bory.eam.maintenance.service.EamMaintenanceService;
import com.bory.web.controller.eam.maintenance.EamMaintenanceController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EAM-06 C4 旧路由兼容别名，一个版本后随 /gad/eam/maint 一并移除。
 *
 * @deprecated 使用 {@link EamMaintenanceController}（/eam/maint）
 */
@Deprecated
@RestController
@RequestMapping("/gad/eam/maint")
public class LegacyEamMaintenanceController extends EamMaintenanceController
{
    public LegacyEamMaintenanceController(EamMaintenanceService service, InspIdempotency idem)
    {
        super(service, idem);
    }
}
