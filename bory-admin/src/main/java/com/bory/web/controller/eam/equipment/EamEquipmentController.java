package com.bory.web.controller.eam.equipment;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.domain.dto.AssetImportQuery;
import com.bory.eam.equipment.domain.vo.AssetImportCandidateVO;
import com.bory.eam.equipment.domain.vo.AssetImportResultVO;
import com.bory.eam.equipment.domain.vo.EamEquipmentDetailVO;
import com.bory.eam.equipment.service.IEamEquipmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 设备档案。
 *
 * @author bory
 */
@RestController
@RequestMapping("/eam/equipment")
public class EamEquipmentController extends BaseController
{
    @Autowired
    private IEamEquipmentService equipmentService;

    /** 查询设备档案列表（分页） */
    @PreAuthorize("@ss.hasPermi('eam:equipment:list')")
    @GetMapping("/list")
    public TableDataInfo list(EamEquipment query)
    {
        return getDataTable(equipmentService.selectEamEquipmentPage(startPage(), query));
    }

    /** 获取设备档案详情（含来源资产） */
    @PreAuthorize("@ss.hasPermi('eam:equipment:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        EamEquipmentDetailVO vo = equipmentService.selectEamEquipmentDetail(id);
        return vo == null ? error("设备不存在") : success(vo);
    }

    /** 编辑设备档案（仅运营字段，资产来源字段只读） */
    @PreAuthorize("@ss.hasPermi('eam:equipment:edit')")
    @Log(title = "设备档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody EamEquipment equipment)
    {
        return toAjax(equipmentService.updateEamEquipment(equipment));
    }

    /** 删除设备档案（存在未完结维修工单时拒绝） */
    @PreAuthorize("@ss.hasPermi('eam:equipment:remove')")
    @Log(title = "设备档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(equipmentService.deleteEamEquipmentByIds(ids));
    }

    /** 导出设备档案 */
    @PreAuthorize("@ss.hasPermi('eam:equipment:export')")
    @Log(title = "设备档案", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, EamEquipment query)
    {
        List<EamEquipment> list = equipmentService.selectEamEquipmentPage(startExport(), query).getRecords();
        checkExportRows(list, "设备档案数据");
        ExcelUtil<EamEquipment> util = new ExcelUtil<>(EamEquipment.class);
        util.exportExcel(response, list, "设备档案数据");
    }

    /** 可引入资产候选（B 设备门类、未报废、未引入） */
    @PreAuthorize("@ss.hasPermi('eam:equipment:import')")
    @GetMapping("/import-candidates")
    public AjaxResult importCandidates(AssetImportQuery query)
    {
        List<AssetImportCandidateVO> list = equipmentService.selectImportCandidates(query);
        return success(list);
    }

    /** 从固定资产批量引入设备 */
    @PreAuthorize("@ss.hasPermi('eam:equipment:import')")
    @Log(title = "设备档案", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "设备正在引入，请勿重复提交")
    @PostMapping("/import")
    public AjaxResult importEquipments(@RequestBody List<Long> assetIds)
    {
        AssetImportResultVO result = equipmentService.importEquipments(assetIds);
        return success(result);
    }

    /** 同步资产快照（只刷新资产来源字段，运营字段保留；报废提示由 msg 返回） */
    @PreAuthorize("@ss.hasPermi('eam:equipment:sync')")
    @Log(title = "设备档案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/sync-asset")
    public AjaxResult syncAsset(@PathVariable Long id)
    {
        String warning = equipmentService.syncAssetSnapshot(id);
        return warning == null ? success() : success(warning);
    }
}
