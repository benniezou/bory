package com.bory.web.controller.outsource.support;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsMoldTransfer;
import com.bory.outsource.domain.dto.OsMoldTransferDTO;
import com.bory.outsource.service.IOutsourceMoldService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 委外模具流转 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/mold-transfers")
public class OutsourceMoldController extends BaseController
{
    @Autowired
    private IOutsourceMoldService moldService;

    /**
     * 流转单分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:mold:list')")
    @GetMapping("/list")
    public TableDataInfo list(OsMoldTransfer query)
    {
        return getDataTable(moldService.selectTransferPage(startPage(), query));
    }

    /**
     * 借出
     */
    @PreAuthorize("@ss.hasPermi('outsource:mold:transfer')")
    @Log(title = "委外模具", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult transferOut(@Valid @RequestBody OsMoldTransferDTO dto)
    {
        return success(moldService.transferOut(dto, getUsername()));
    }

    /**
     * 归还验收
     */
    @PreAuthorize("@ss.hasPermi('outsource:mold:return')")
    @Log(title = "委外模具", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/return")
    public AjaxResult returnBack(@PathVariable Long id)
    {
        moldService.returnBack(id, getUsername());
        return success();
    }
}
