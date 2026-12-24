package com.bory.web.controller.qms.masterdata;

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

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.masterdata.domain.DefectCode;
import com.bory.qms.masterdata.service.IMasterDataService;

import jakarta.validation.Valid;

/**
 * 缺陷代码Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/defect")
public class DefectController extends BaseController
{
    @Autowired
    private IMasterDataService masterDataService;

    @PreAuthorize("@ss.hasPermi('qms:defect:list')")
    @GetMapping("/list")
    public TableDataInfo list(DefectCode query)
    {
        return getDataTable(masterDataService.selectDefectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('qms:defect:list')")
    @GetMapping("/options")
    public AjaxResult options()
    {
        return success(masterDataService.selectDefectList());
    }

    @PreAuthorize("@ss.hasPermi('qms:defect:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(masterDataService.selectDefect(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:defect:add')")
    @Log(title = "缺陷代码", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DefectCode defect)
    {
        masterDataService.createDefect(defect, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:defect:edit')")
    @Log(title = "缺陷代码", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DefectCode defect)
    {
        masterDataService.updateDefect(defect, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:defect:remove')")
    @Log(title = "缺陷代码", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        masterDataService.deleteDefect(id);
        return success();
    }
}
