package com.bory.web.controller.hrm.position;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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
import com.bory.hrm.position.domain.HrPosition;
import com.bory.hrm.position.dto.HrmPositionDtos;
import com.bory.hrm.position.service.IPositionService;

/**
 * 岗位管理Controller（标准五动作）。
 * <p>
 * 公司归属由服务端上下文决定，positionCode 修改时由服务端沿用库中原值；
 * jobLevelId 非空时服务端校验职级存在且 ACTIVE，parentPositionId 非空时校验存在且非自身。
 * 写操作操作人取登录态 getUserId() 落审计（Ruling L/U）。
 * 权限粒度：hrm:position:list|query|add|edit|remove。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/position")
public class HrmPositionController extends BaseController
{
    @Autowired
    private IPositionService positionService;

    @PreAuthorize("@ss.hasPermi('hrm:position:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrPosition query)
    {
        return getDataTable(positionService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(positionService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position:add')")
    @Log(title = "岗位管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmPositionDtos.PositionSaveDTO dto)
    {
        return success(positionService.create(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position:edit')")
    @Log(title = "岗位管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmPositionDtos.PositionSaveDTO dto)
    {
        return success(positionService.update(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position:remove')")
    @Log(title = "岗位管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        positionService.remove(id, getUserId());
        return success();
    }
}
