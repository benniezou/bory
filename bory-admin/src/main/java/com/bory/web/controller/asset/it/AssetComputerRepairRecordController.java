package com.bory.web.controller.asset.it;

import jakarta.validation.Valid;

import com.bory.gad.asset.domain.AssetComputerRepairRecord;
import com.bory.gad.asset.service.IAssetComputerRepairRecordService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 电脑维修记录Controller
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/asset/computer-repair")
public class AssetComputerRepairRecordController extends BaseController {

    private final IAssetComputerRepairRecordService repairRecordService;

    public AssetComputerRepairRecordController(IAssetComputerRepairRecordService repairRecordService) {
        this.repairRecordService = repairRecordService;
    }

    @PreAuthorize("@ss.hasPermi('asset:computerRepair:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetComputerRepairRecord query) {
        return getDataTable(repairRecordService.pageRepairRecords(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:computerRepair:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(repairRecordService.getRepairRecordById(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:computerRepair:add')")
    @Log(title = "电脑维修单", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AssetComputerRepairRecord record) {
        Long id = repairRecordService.createRepairRecord(record);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:computerRepair:edit')")
    @Log(title = "电脑维修单", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AssetComputerRepairRecord record) {
        return toAjax(repairRecordService.updateRepairRecord(record));
    }

    @PreAuthorize("@ss.hasPermi('asset:computerRepair:remove')")
    @Log(title = "电脑维修单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(repairRecordService.deleteRepairRecords(Arrays.asList(ids)));
    }
}
