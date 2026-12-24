package com.bory.web.controller.production.mrp;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.mrp.domain.MrpProductionSuggestion;
import com.bory.pmc.mrp.domain.dto.MrpPushRequest;
import com.bory.pmc.mrp.service.IMrpProductionSuggestionService;
import com.bory.pmc.mrp.service.MrpCapability;
import com.bory.pmc.mrp.service.MrpWriteGuard;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * MRP 生产建议Controller
 * <p>
 * 建议由全量运算对制造件（有默认已发布 BOM）的净需求逐行产出；
 * 下推按「物料 + BOM 层级 + 需求周桶 + 父工单」合单建草稿工单，
 * 建单后工单剩余产出接管供应，建议置 CONVERTED 退出扣减。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@RestController
@RequestMapping("/production/mrp/suggestion")
public class ProductionSuggestionController extends BaseController
{
    @Autowired
    private IMrpProductionSuggestionService suggestionService;

    @Autowired
    private MrpWriteGuard writeGuard;

    /**
     * 生产建议分页列表（单号/物料/状态/批次/根工单过滤，需求日期升序）
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:ps:list')")
    @GetMapping("/list")
    public TableDataInfo list(MrpProductionSuggestion query)
    {
        return getDataTable(suggestionService.selectSuggestionPage(startPage(), query));
    }

    /**
     * 忽略建议：仅 OPEN 可忽略，忽略后不再参与供应扣减
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:ps:ignore')")
    @Log(title = "MRP生产建议", businessType = BusinessType.UPDATE)
    @PutMapping("/ignore/{id}")
    public AjaxResult ignore(@PathVariable Long id)
    {
        writeGuard.check(MrpCapability.SUGGESTION_IGNORE);
        suggestionService.ignoreSuggestion(id, getUsername());
        return success();
    }

    /**
     * 勾选建议合单下推建工单，按 BOM 层级由父到子建单并落父子关系
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:ps:push')")
    @Log(title = "MRP生产建议下推", businessType = BusinessType.INSERT)
    @PostMapping("/push")
    public AjaxResult push(@RequestBody @Valid MrpPushRequest request)
    {
        writeGuard.check(MrpCapability.WORK_ORDER_PUSH);
        return success(suggestionService.pushToWorkOrders(request, getUsername()));
    }
}
