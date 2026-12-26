package com.bory.web.controller.eam.legacy;

import com.bory.eam.inspection.service.InspTaskService;
import com.bory.eam.inspection.support.InspIdempotency;
import com.bory.web.controller.eam.inspection.InspTaskController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EAM-06 C4 旧路由兼容别名，一个版本后随 /gad/insp/* 一并移除。
 *
 * @deprecated 使用 {@link InspTaskController}（/eam/insp/tasks）
 */
@Deprecated
@RestController
@RequestMapping("/gad/insp/tasks")
public class LegacyInspTaskController extends InspTaskController
{
    public LegacyInspTaskController(InspTaskService taskService, InspIdempotency idem)
    {
        super(taskService, idem);
    }
}
