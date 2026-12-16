package com.bory.web.controller.gad.supply;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.gad.purchase.service.SupplyDictService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 行政采购字典接口（单位等）。
 *
 * <p>不设权限码：填单人人要用，且服务层只放开白名单字典编码，公司范围仍按登录人收窄。
 */
@RestController
@RequestMapping("/gad/supply/dict")
public class SupplyDictController extends BaseController {

    private final SupplyDictService dictService;

    public SupplyDictController(SupplyDictService dictService) {
        this.dictService = dictService;
    }

    @GetMapping("/{dictCode}/items")
    public AjaxResult items(@PathVariable("dictCode") String dictCode,
                            @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(dictService.items(dictCode, companyId));
    }

    @GetMapping("/supported")
    public AjaxResult supported() {
        return AjaxResult.success(dictService.supportedCodes());
    }
}
