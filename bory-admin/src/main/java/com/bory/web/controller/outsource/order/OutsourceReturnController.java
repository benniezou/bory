package com.bory.web.controller.outsource.order;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsMaterialReturn;
import com.bory.outsource.domain.dto.OsReturnSaveDTO;
import com.bory.outsource.service.IOutsourceReturnService;
import jakarta.validation.Valid;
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
 * 委外退补料 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/returns")
public class OutsourceReturnController extends BaseController
{
    @Autowired
    private IOutsourceReturnService returnService;

    /**
     * 退补料单分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:return:list')")
    @GetMapping("/list")
    public TableDataInfo list(OsMaterialReturn query)
    {
        return getDataTable(returnService.selectReturnPage(startPage(), query));
    }

    /**
     * 退补料单详情
     */
    @PreAuthorize("@ss.hasPermi('outsource:return:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(returnService.selectReturnDetail(id));
    }

    /**
     * 建单
     */
    @PreAuthorize("@ss.hasPermi('outsource:return:add')")
    @Log(title = "委外退补料", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody OsReturnSaveDTO dto)
    {
        return success(returnService.saveReturn(dto, getUsername()));
    }

    /**
     * 修改草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:return:edit')")
    @Log(title = "委外退补料", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody OsReturnSaveDTO dto)
    {
        dto.setId(id);
        return success(returnService.saveReturn(dto, getUsername()));
    }

    /**
     * 删除草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:return:remove')")
    @Log(title = "委外退补料", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        returnService.removeReturn(id, getUsername());
        return success();
    }

    /**
     * 确认过账
     */
    @PreAuthorize("@ss.hasPermi('outsource:return:confirm')")
    @Log(title = "委外退补料", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id)
    {
        returnService.confirmReturn(id, getUsername());
        return success();
    }
}
