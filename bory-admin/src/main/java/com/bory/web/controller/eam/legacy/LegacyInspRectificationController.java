package com.bory.web.controller.eam.legacy;

import com.bory.eam.inspection.service.InspRectificationService;
import com.bory.eam.inspection.support.InspIdempotency;
import com.bory.web.controller.eam.inspection.InspRectificationController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EAM-06 C4 旧路由兼容别名，一个版本后随 /gad/insp/* 一并移除。
 *
 * @deprecated 使用 {@link InspRectificationController}（/eam/insp/rectifications）
 */
@Deprecated
@RestController
@RequestMapping("/gad/insp/rectifications")
public class LegacyInspRectificationController extends InspRectificationController
{
    public LegacyInspRectificationController(InspRectificationService service, InspIdempotency idem)
    {
        super(service, idem);
    }
}
