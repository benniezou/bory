package com.bory.web.controller.eam.legacy;

import com.bory.eam.inspection.service.InspPlanService;
import com.bory.eam.inspection.service.InspTaskGenerationService;
import com.bory.eam.inspection.support.InspIdempotency;
import com.bory.web.controller.eam.inspection.InspPlanController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EAM-06 C4 旧路由兼容别名，一个版本后随 /gad/insp/* 一并移除。
 *
 * @deprecated 使用 {@link InspPlanController}（/eam/insp/plans）
 */
@Deprecated
@RestController
@RequestMapping("/gad/insp/plans")
public class LegacyInspPlanController extends InspPlanController
{
    public LegacyInspPlanController(InspPlanService planService, InspTaskGenerationService generationService,
                                    InspIdempotency idem)
    {
        super(planService, generationService, idem);
    }
}
