package com.bory.web.controller.eam.maintenance;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.calibration.domain.EamCalibrationRecord;
import com.bory.eam.calibration.domain.dto.EamCalibrationRenewDTO;
import com.bory.eam.calibration.service.IEamCalibrationRecordService;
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
 * 设备校准台账。
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/eam/calibration")
public class EamCalibrationController extends BaseController
{
    @Autowired
    private IEamCalibrationRecordService calibrationService;

    /** 校准台账列表（分页；支持 equipCode/agency/status/nextCalDate 区间） */
    @PreAuthorize("@ss.hasPermi('eam:calibration:list')")
    @GetMapping("/list")
    public TableDataInfo list(EamCalibrationRecord query)
    {
        return getDataTable(calibrationService.pageEamCalibrationRecordList(startPage(), query));
    }

    /** 校准台账详情 */
    @PreAuthorize("@ss.hasPermi('eam:calibration:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        EamCalibrationRecord record = calibrationService.selectById(id);
        return record == null ? error("校准台账不存在") : success(record);
    }

    /** 新建台账（一台设备一条有效台账，按周期计算到期日） */
    @PreAuthorize("@ss.hasPermi('eam:calibration:add')")
    @Log(title = "设备校准", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody EamCalibrationRecord record)
    {
        return toAjax(calibrationService.insertEamCalibrationRecord(record));
    }

    /** 编辑台账（周期/上次校准日变化时重算到期日） */
    @PreAuthorize("@ss.hasPermi('eam:calibration:edit')")
    @Log(title = "设备校准", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public AjaxResult edit(@RequestBody EamCalibrationRecord record)
    {
        return toAjax(calibrationService.updateEamCalibrationRecord(record));
    }

    /** 删除台账（逻辑删除，删除后同设备可重建） */
    @PreAuthorize("@ss.hasPermi('eam:calibration:remove')")
    @Log(title = "设备校准", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(calibrationService.deleteEamCalibrationRecordByIds(ids));
    }

    /** 续期（更新上次校准日并重算到期日） */
    @PreAuthorize("@ss.hasPermi('eam:calibration:renew')")
    @Log(title = "设备校准", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/renew")
    public AjaxResult renew(@PathVariable Long id, @RequestBody EamCalibrationRenewDTO dto)
    {
        calibrationService.renew(id, dto);
        return AjaxResult.success();
    }
}
