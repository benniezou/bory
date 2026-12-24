package com.bory.web.controller.production.mrp;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.mrp.domain.MrpPurchaseSuggestion;
import com.bory.pmc.mrp.domain.dto.MrpConvertRequest;
import com.bory.pmc.mrp.service.IMrpService;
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
 * MRP 采购建议Controller
 * <p>
 * 运算口径：毛需求 = 未结案工单用料行的（需求 − 已领 + 已退）按物料汇总，
 * 净缺口 = 毛需求 − 全仓可用量 − 工单有效预占量 − 同物料已占用建议量（OPEN 或已转未删申请），> 0 才落建议。
 * 转采购的落点是采购申请（草稿），审批与 PR→PO 转单走采购模块自己的页面。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@RestController
@RequestMapping("/production/mrp")
public class ProductionMrpController extends BaseController
{
    @Autowired
    private IMrpService mrpService;

    @Autowired
    private MrpWriteGuard writeGuard;

    /**
     * 采购建议分页列表（按需求日期升序）
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:list')")
    @GetMapping("/list")
    public TableDataInfo list(MrpPurchaseSuggestion query)
    {
        return getDataTable(mrpService.selectSuggestionPage(startPage(), query));
    }

    /**
     * 忽略建议：仅 OPEN 可忽略，忽略后不再参与净需求扣减
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:ignore')")
    @Log(title = "MRP采购建议", businessType = BusinessType.UPDATE)
    @PutMapping("/ignore/{id}")
    public AjaxResult ignore(@PathVariable Long id)
    {
        writeGuard.check(MrpCapability.SUGGESTION_IGNORE);
        mrpService.ignoreSuggestion(id, getUsername());
        return success();
    }

    /**
     * 勾选的 OPEN 建议合并转成一张草稿采购申请，返回新申请单号与行数
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:convert')")
    @Log(title = "MRP采购建议", businessType = BusinessType.INSERT)
    @PostMapping("/convert")
    public AjaxResult convert(@RequestBody @Valid MrpConvertRequest request)
    {
        writeGuard.check(MrpCapability.REQUISITION_CONVERT);
        return success(mrpService.convertToRequisition(request, getUsername()));
    }
}
