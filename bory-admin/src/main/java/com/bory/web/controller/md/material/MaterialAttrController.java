package com.bory.web.controller.md.material;

import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.material.domain.MaterialAttrDef;
import com.bory.material.domain.MaterialAttrValue;
import com.bory.material.service.IMaterialAttrService;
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

/**
 * 物料扩展属性Controller（Q054 / BORY-12-0127）
 * <p>
 * material_type 仅承载四值物料属性，业务扩展属性走「定义 + 取值」两表模型：
 * - 定义：GET /material/attr/def/list、GET /material/attr/def/{id}、
 *         POST /material/attr/def、PUT /material/attr/def、DELETE /material/attr/def/{ids}
 * - 取值：GET /material/attr/value/list?materialId=、PUT /material/attr/value（upsert）、
 *         DELETE /material/attr/value?materialId=&attrCode=
 * 写守卫在 {@link IMaterialAttrService} 服务层统一收口。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@RestController
@RequestMapping("/material/attr")
public class MaterialAttrController extends BaseController
{
    @Autowired
    private IMaterialAttrService materialAttrService;

    /**
     * 查询扩展属性定义列表
     */
    @PreAuthorize("@ss.hasPermi('material:attr:list')")
    @GetMapping("/def/list")
    public AjaxResult defList(MaterialAttrDef query)
    {
        List<MaterialAttrDef> list = materialAttrService.selectAttrDefList(query);
        return success(list);
    }

    /**
     * 获取属性定义详情
     */
    @PreAuthorize("@ss.hasPermi('material:attr:query')")
    @GetMapping("/def/{id}")
    public AjaxResult defInfo(@PathVariable Long id)
    {
        return success(materialAttrService.selectAttrDefById(id));
    }

    /**
     * 新增属性定义（自定义字段注册）
     */
    @PreAuthorize("@ss.hasPermi('material:attr:add')")
    @Log(title = "物料扩展属性定义", businessType = BusinessType.INSERT)
    @PostMapping("/def")
    public AjaxResult defAdd(@Valid @RequestBody MaterialAttrDef def)
    {
        return toAjax(materialAttrService.insertAttrDef(def));
    }

    /**
     * 修改属性定义（编码不可变更）
     */
    @PreAuthorize("@ss.hasPermi('material:attr:edit')")
    @Log(title = "物料扩展属性定义", businessType = BusinessType.UPDATE)
    @PutMapping("/def")
    public AjaxResult defEdit(@RequestBody MaterialAttrDef def)
    {
        return toAjax(materialAttrService.updateAttrDef(def));
    }

    /**
     * 删除属性定义（存在取值时禁止）
     */
    @PreAuthorize("@ss.hasPermi('material:attr:remove')")
    @Log(title = "物料扩展属性定义", businessType = BusinessType.DELETE)
    @DeleteMapping("/def/{ids}")
    public AjaxResult defRemove(@PathVariable Long[] ids)
    {
        return toAjax(materialAttrService.deleteAttrDefByIds(ids));
    }

    /**
     * 查询某物料的扩展属性取值列表
     */
    @PreAuthorize("@ss.hasPermi('material:attr:list')")
    @GetMapping("/value/list")
    public AjaxResult valueList(@RequestParam Long materialId)
    {
        return success(materialAttrService.selectAttrValuesByMaterial(materialId));
    }

    /**
     * 保存物料扩展属性取值（upsert；attrValue 传空视为清理）
     */
    @PreAuthorize("@ss.hasPermi('material:attr:edit')")
    @Log(title = "物料扩展属性取值", businessType = BusinessType.UPDATE)
    @PutMapping("/value")
    public AjaxResult valueSave(@Valid @RequestBody MaterialAttrValue value)
    {
        return toAjax(materialAttrService.saveAttrValue(value));
    }

    /**
     * 删除物料某属性取值
     */
    @PreAuthorize("@ss.hasPermi('material:attr:edit')")
    @Log(title = "物料扩展属性取值", businessType = BusinessType.DELETE)
    @DeleteMapping("/value")
    public AjaxResult valueRemove(@RequestParam Long materialId, @RequestParam String attrCode)
    {
        return toAjax(materialAttrService.deleteAttrValue(materialId, attrCode));
    }
}
