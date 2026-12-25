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
import com.bory.hrm.position.domain.PositionRelation;
import com.bory.hrm.position.dto.PositionDtos;
import com.bory.hrm.position.service.IPositionRelationService;

/**
 * 岗位上下级关系 Controller（标准五动作 + 按岗位查询）。
 * <p>
 * 与前端契约对齐：GET /list、GET /by-position/{positionId}、GET /{id}、
 * POST /hrm/position-relation、PUT /hrm/position-relation、DELETE /{id}。
 * 公司归属由服务端上下文决定；修改时父子岗位/关系类型/生效开始日由服务端沿用库中原值。
 * 写操作操作人取登录态 getUserId() 落审计（Ruling L/U）。
 * 权限粒度：hrm:position-relation:list|query|add|edit|remove。
 * </p>
 *
 * @author bory
 * @date 2026-12-25
 */
@Validated
@RestController
@RequestMapping("/hrm/position-relation")
public class PositionRelationController extends BaseController
{
    @Autowired
    private IPositionRelationService positionRelationService;

    @PreAuthorize("@ss.hasPermi('hrm:position-relation:list')")
    @GetMapping("/list")
    public TableDataInfo list(PositionRelation query)
    {
        return getDataTable(positionRelationService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position-relation:query')")
    @GetMapping("/by-position/{positionId}")
    public AjaxResult listByPosition(@PathVariable Long positionId)
    {
        return success(positionRelationService.listByPosition(positionId));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position-relation:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(positionRelationService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position-relation:add')")
    @Log(title = "岗位上下级关系", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody PositionDtos.PositionRelationSaveDTO dto)
    {
        return success(positionRelationService.create(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position-relation:edit')")
    @Log(title = "岗位上下级关系", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody PositionDtos.PositionRelationSaveDTO dto)
    {
        return success(positionRelationService.update(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:position-relation:remove')")
    @Log(title = "岗位上下级关系", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        positionRelationService.remove(id, getUserId());
        return success();
    }
}
