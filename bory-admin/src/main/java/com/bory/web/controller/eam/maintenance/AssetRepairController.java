package com.bory.web.controller.eam.maintenance;

import com.bory.eam.repair.domain.AssetRepairRecord;
import com.bory.eam.repair.domain.dto.AssetRepairCompleteDTO;
import com.bory.eam.repair.domain.dto.AssetRepairCreateDTO;
import com.bory.eam.repair.domain.dto.AssetRepairPartSaveDTO;
import com.bory.eam.repair.domain.dto.AssetRepairUnrepairableDTO;
import com.bory.eam.repair.service.IAssetRepairPartService;
import com.bory.eam.repair.service.IAssetRepairService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 资产维修工单Controller
 * <p>
 * 状态流转：PENDING → REPAIRING → COMPLETED / UNREPAIRABLE；
 * 完结/无法修复以路径 id 为准，body 中的 id 会被覆盖，避免改错单。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/eam/repair")
public class AssetRepairController extends BaseController
{
    @Autowired
    private IAssetRepairService repairService;

    @Autowired
    private IAssetRepairPartService repairPartService;

    /**
     * 维修工单分页（单号/资产/状态/来源/日期）
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetRepairRecord query)
    {
        return getDataTable(repairService.selectRepairPage(startPage(), query));
    }

    /**
     * 维修工单详情
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(repairService.selectRepairDetail(id));
    }

    /**
     * 工单费用明细（完结快照 + 实时备件成本 + 补领差异）
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:query')")
    @GetMapping("/{id}/cost")
    public AjaxResult cost(@PathVariable Long id)
    {
        return success(repairService.selectRepairCost(id));
    }

    /**
     * 单台设备累计备件成本（只算已过账出库单）
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:query')")
    @GetMapping("/part-cost")
    public AjaxResult partCost(@RequestParam Long assetId)
    {
        return success(repairService.selectAssetPartCost(assetId));
    }

    /**
     * 手工报修
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:add')")
    @Log(title = "资产报修", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody AssetRepairCreateDTO dto)
    {
        return success(repairService.createRepair(dto));
    }

    /**
     * 开始维修
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:start')")
    @Log(title = "资产维修", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable Long id)
    {
        repairService.startRepair(id);
        return success();
    }

    /**
     * 维修完结（资产按保管人恢复 IN_USE / IDLE）
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:complete')")
    @Log(title = "资产维修", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable Long id, @Validated @RequestBody AssetRepairCompleteDTO dto)
    {
        dto.setId(id);
        repairService.completeRepair(dto);
        return success();
    }

    /**
     * 标记无法修复（资产保持 REPAIRING，等待报废）
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:unrepairable')")
    @Log(title = "资产维修", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/unrepairable")
    public AjaxResult unrepairable(@PathVariable Long id, @Validated @RequestBody AssetRepairUnrepairableDTO dto)
    {
        repairService.markUnrepairable(id, dto.getReason());
        return success();
    }

    /**
     * 登记维修备件并生成/并入领料草稿
     * <p>返回值是草稿出库单ID（Long），必须走 AjaxResult.success(msg, data)。</p>
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:part')")
    @Log(title = "维修备件登记", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/part")
    public AjaxResult savePart(@PathVariable Long id, @RequestBody AssetRepairPartSaveDTO dto)
    {
        return AjaxResult.success("已生成领料草稿", repairPartService.saveParts(id, dto));
    }

    /**
     * 工单备件行（含领料单号/状态与过账成本快照）
     * <p>GET 无副作用，查询权限沿用工单查询；前端维修详情「备件」Tab 与费用抽屉都读它。</p>
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:query')")
    @GetMapping("/{id}/part")
    public AjaxResult listPart(@PathVariable Long id)
    {
        return success(repairPartService.selectByRepair(id));
    }
}
