package com.bory.web.controller.eam.legacy;

import com.bory.eam.inspection.service.InspLibraryService;
import com.bory.eam.inspection.support.InspIdempotency;
import com.bory.web.controller.eam.inspection.InspLibraryController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EAM-06 C4 旧路由兼容别名，一个版本后随 /gad/insp/* 一并移除。
 *
 * @deprecated 使用 {@link InspLibraryController}（/eam/insp）
 */
@Deprecated
@RestController
@RequestMapping("/gad/insp")
public class LegacyInspLibraryController extends InspLibraryController
{
    public LegacyInspLibraryController(InspLibraryService libraryService, InspIdempotency idem)
    {
        super(libraryService, idem);
    }
}
