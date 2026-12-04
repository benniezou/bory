package com.bory.web.controller.asset;

import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.dto.AssetInspectionExecuteDTO;
import com.bory.asset.service.IAssetInspectionService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 点检记录Controller
 * <p>
 * 记录只增不改：执行点检同事务落明细，异常时自动生成/复用维修工单；
 * 本层不提供 PUT/DELETE。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/asset/inspect-record")
public class AssetInspectionRecordController extends BaseController
{
    @Autowired
    private IAssetInspectionService inspectionService;

    /**
     * 点检记录分页（单号/资产/模板/结论/日期）
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectRecord:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetInspectionRecord query)
    {
        return getDataTable(inspectionService.selectRecordPage(startPage(), query));
    }

    /**
     * 点检记录详情（主记录 + 逐项结论）
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectRecord:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(inspectionService.selectRecordDetail(id));
    }

    /**
     * 执行点检（异常项自动生成维修单）
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectRecord:add')")
    @Log(title = "资产点检", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody AssetInspectionExecuteDTO dto)
    {
        return success(inspectionService.executeInspection(dto));
    }
}
