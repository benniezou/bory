package com.bory.web.controller.purchase.sourcing;

import java.util.ArrayList;
import java.util.List;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.material.domain.Material;
import com.bory.material.service.IMaterialService;
import com.bory.purchase.domain.vo.PurchaseUnitOptionVO;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.service.ISupplierService;
import com.bory.system.service.ISysDictTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购模块选择器Controller
 * <p>
 * 采购页不允许出现裸 ID：物料、供应商、单位、订单统一由本控制器提供下拉数据。
 * 单位特殊：明细 unit_id 落的是字典 erp_material_unit 的 dict_code，
 * 前端 useDict 只有 dictValue，因此这里直出 dictCode/dictLabel。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/purchase/option")
public class PurchaseOptionController extends BaseController
{
    /** 物料单位字典 */
    private static final String DICT_MATERIAL_UNIT = "erp_material_unit";

    /** 字典正常状态 */
    private static final String DICT_STATUS_NORMAL = "0";

    @Autowired
    private IMaterialService materialService;

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private IPurchaseOrderService purchaseOrderService;

    @Autowired
    private ISysDictTypeService sysDictTypeService;

    /**
     * 物料选择器（启用状态，最多 50 条）
     */
    @PreAuthorize("@ss.hasAnyPermi('purchase:requisition:list,purchase:order:list')")
    @GetMapping("/material")
    public AjaxResult material(Material material)
    {
        return success(materialService.selectMaterialOptions(material));
    }

    /**
     * 供应商选择器（启用状态）
     */
    @PreAuthorize("@ss.hasAnyPermi('purchase:requisition:list,purchase:order:list')")
    @GetMapping("/supplier")
    public AjaxResult supplier(Supplier supplier)
    {
        return success(supplierService.selectSupplierOptions(supplier));
    }

    /**
     * 订单选择器：仅已生效且未关闭的订单（收货页使用）
     */
    @PreAuthorize("@ss.hasPermi('purchase:receipt:add')")
    @GetMapping("/order")
    public AjaxResult order(String poNo)
    {
        return success(purchaseOrderService.selectOrderOptions(poNo));
    }

    /**
     * 计量单位选择器：value=dict_code，label=dict_label，按 dict_sort 升序
     */
    @PreAuthorize("@ss.hasAnyPermi('purchase:requisition:list,purchase:order:list')")
    @GetMapping("/unit")
    public AjaxResult unit()
    {
        List<SysDictData> dictData = sysDictTypeService.selectDictDataByType(DICT_MATERIAL_UNIT);
        List<PurchaseUnitOptionVO> options = new ArrayList<>();
        if (dictData != null)
        {
            for (SysDictData data : dictData)
            {
                if (!DICT_STATUS_NORMAL.equals(data.getStatus()))
                {
                    continue;
                }
                PurchaseUnitOptionVO option = new PurchaseUnitOptionVO();
                option.setValue(data.getDictCode());
                option.setLabel(data.getDictLabel());
                options.add(option);
            }
        }
        return success(options);
    }
}
