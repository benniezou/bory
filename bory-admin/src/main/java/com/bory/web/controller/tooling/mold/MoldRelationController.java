package com.bory.web.controller.tooling.mold;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.eam.mold.domain.dto.MoldComponentDTO;
import com.bory.eam.mold.domain.dto.MoldFileDTO;
import com.bory.eam.mold.domain.dto.MoldProductDTO;
import com.bory.eam.mold.service.IMoldComponentService;
import com.bory.eam.mold.service.IMoldFileService;
import com.bory.eam.mold.service.IMoldProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模具关联档案Controller（design §4.2.2 / §4.2.3）
 * <p>
 * 适用产品 / 组件 / 附件的写操作挂在 /tooling/mold/{moldId} 下；
 * 列表由档案详情（GET /tooling/mold/{id}）一次性带出，不单独开查询端点。
 * 本层只做权限、入参校验与透传，物料/BOM 归属、唯一性与默认项规则在 Service。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/tooling/mold")
public class MoldRelationController extends BaseController
{
    @Autowired
    private IMoldProductService moldProductService;

    @Autowired
    private IMoldComponentService moldComponentService;

    @Autowired
    private IMoldFileService moldFileService;

    /**
     * 新增适用产品（物料 + 可选 BOM；默认项唯一）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:product:add')")
    @Log(title = "模具适用产品", businessType = BusinessType.INSERT)
    @PostMapping("/{moldId}/products")
    public AjaxResult addProduct(@PathVariable Long moldId, @Validated @RequestBody MoldProductDTO dto)
    {
        return success(moldProductService.insertProduct(moldId, dto, getUsername()));
    }

    /**
     * 编辑适用产品（置默认时先清其他行，保证仅一条 is_default=1）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:product:edit')")
    @Log(title = "模具适用产品", businessType = BusinessType.UPDATE)
    @PutMapping("/{moldId}/products/{id}")
    public AjaxResult editProduct(@PathVariable Long moldId, @PathVariable Long id,
            @Validated @RequestBody MoldProductDTO dto)
    {
        moldProductService.updateProduct(moldId, id, dto, getUsername());
        return success();
    }

    /**
     * 删除适用产品（物理删除）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:product:remove')")
    @Log(title = "模具适用产品", businessType = BusinessType.DELETE)
    @DeleteMapping("/{moldId}/products/{id}")
    public AjaxResult removeProduct(@PathVariable Long moldId, @PathVariable Long id)
    {
        moldProductService.deleteProduct(moldId, id);
        return success();
    }

    /**
     * 新增组件（编号模具内唯一）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:component:add')")
    @Log(title = "模具组件", businessType = BusinessType.INSERT)
    @PostMapping("/{moldId}/components")
    public AjaxResult addComponent(@PathVariable Long moldId, @Validated @RequestBody MoldComponentDTO dto)
    {
        return success(moldComponentService.insertComponent(moldId, dto, getUsername()));
    }

    /**
     * 编辑组件（当前寿命不受入参影响）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:component:edit')")
    @Log(title = "模具组件", businessType = BusinessType.UPDATE)
    @PutMapping("/{moldId}/components/{id}")
    public AjaxResult editComponent(@PathVariable Long moldId, @PathVariable Long id,
            @Validated @RequestBody MoldComponentDTO dto)
    {
        moldComponentService.updateComponent(moldId, id, dto, getUsername());
        return success();
    }

    /**
     * 删除组件（物理删除）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:component:remove')")
    @Log(title = "模具组件", businessType = BusinessType.DELETE)
    @DeleteMapping("/{moldId}/components/{id}")
    public AjaxResult removeComponent(@PathVariable Long moldId, @PathVariable Long id)
    {
        moldComponentService.deleteComponent(moldId, id);
        return success();
    }

    /**
     * 登记附件元数据（文件本体走通用上传接口，本接口只落 URL 等元数据）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:file:manage')")
    @Log(title = "模具附件", businessType = BusinessType.INSERT)
    @PostMapping("/{moldId}/files")
    public AjaxResult addFile(@PathVariable Long moldId, @Validated @RequestBody MoldFileDTO dto)
    {
        return success(moldFileService.insertFile(moldId, dto, getUsername()));
    }

    /**
     * 删除附件（物理删除，不删磁盘文件）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:file:manage')")
    @Log(title = "模具附件", businessType = BusinessType.DELETE)
    @DeleteMapping("/{moldId}/files/{id}")
    public AjaxResult removeFile(@PathVariable Long moldId, @PathVariable Long id)
    {
        moldFileService.deleteFile(moldId, id);
        return success();
    }
}
