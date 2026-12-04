package com.bory.web.controller.qc;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.domain.dto.QcBaselineSaveDTO;
import com.bory.qc.service.IQcBaselineService;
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
 * 检验标准Controller
 * <p>
 * 维护来料检验基线：主档 + 项目明细整单保存；删除为逻辑删除。
 * 匹配规则由 IQcBaselineService 承担，本层只做权限与入参透传。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@RestController
@RequestMapping("/qc/baseline")
public class QcBaselineController extends BaseController
{
    @Autowired
    private IQcBaselineService qcBaselineService;

    /**
     * 检验标准分页列表
     */
    @PreAuthorize("@ss.hasPermi('quality:baseline:list')")
    @GetMapping("/list")
    public TableDataInfo list(QcBaseline baseline)
    {
        return getDataTable(qcBaselineService.selectBaselinePage(startPage(), baseline));
    }

    /**
     * 检验标准详情（含检验项目明细）
     */
    @PreAuthorize("@ss.hasPermi('quality:baseline:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(qcBaselineService.selectBaselineDetail(id));
    }

    /**
     * 新建检验标准（项目明细整单提交）
     */
    @PreAuthorize("@ss.hasPermi('quality:baseline:add')")
    @Log(title = "检验标准", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody QcBaselineSaveDTO dto)
    {
        return success(qcBaselineService.saveBaseline(dto, getUsername()));
    }

    /**
     * 修改检验标准（项目明细整单替换）
     */
    @PreAuthorize("@ss.hasPermi('quality:baseline:edit')")
    @Log(title = "检验标准", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody QcBaselineSaveDTO dto)
    {
        qcBaselineService.saveBaseline(dto, getUsername());
        return success();
    }

    /**
     * 逻辑删除检验标准及其项目明细
     */
    @PreAuthorize("@ss.hasPermi('quality:baseline:remove')")
    @Log(title = "检验标准", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        qcBaselineService.removeBaseline(id, getUsername());
        return success();
    }
}
