package com.bory.web.controller.production.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.OperationResource;
import com.bory.mes.production.service.IOperationResourceService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 工序资源要求 Controller（Q091 / BORY-12-0170）
 * <p>
 * 工艺路线工序的设备/模具需求配置维护入口：保存校验工艺工序存在、资源主档
 * （md_equipment / mold）存在且未报废停用，编码/名称按主档落快照。
 * listByOperation 供排产/派工侧按工序批量读取资源要求。
 * </p>
 *
 * @author bory
 * @date 2026-12-31
 */
@RestController
@RequestMapping("/production/operationresource")
public class OperationResourceController extends BaseController
{
    @Autowired
    private IOperationResourceService operationResourceService;

    /**
     * 资源要求分页列表（工序/类型精确，编码/名称模糊）
     */
    @PreAuthorize("@ss.hasPermi('production:operationresource:list')")
    @GetMapping("/list")
    public TableDataInfo list(OperationResource query)
    {
        return getDataTable(operationResourceService.selectOperationResourcePage(startPage(), query));
    }

    /**
     * 按工艺工序批量取资源要求（派工/报工读取入口）
     */
    @PreAuthorize("@ss.hasPermi('production:operationresource:list')")
    @GetMapping("/byOperation")
    public AjaxResult listByOperation(@RequestParam List<Long> routingOperationIds)
    {
        return success(operationResourceService.selectByRoutingOperationIds(routingOperationIds));
    }

    /**
     * 资源要求详情
     */
    @PreAuthorize("@ss.hasPermi('production:operationresource:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(operationResourceService.selectOperationResourceById(id));
    }

    /**
     * 新建资源要求：主档快照由服务端按 md_equipment / mold 覆盖写入
     */
    @PreAuthorize("@ss.hasPermi('production:operationresource:add')")
    @Log(title = "工序资源要求", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "工序资源要求正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody OperationResource resource)
    {
        return success(operationResourceService.createOperationResource(resource, getUsername()));
    }

    /**
     * 修改资源要求（重新校验主档并刷新快照）
     */
    @PreAuthorize("@ss.hasPermi('production:operationresource:edit')")
    @Log(title = "工序资源要求", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody OperationResource resource)
    {
        operationResourceService.updateOperationResource(resource, getUsername());
        return success();
    }

    /**
     * 批量删除资源要求（配置表，物理删除）
     */
    @PreAuthorize("@ss.hasPermi('production:operationresource:remove')")
    @Log(title = "工序资源要求", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(operationResourceService.deleteOperationResourceByIds(ids));
    }
}
