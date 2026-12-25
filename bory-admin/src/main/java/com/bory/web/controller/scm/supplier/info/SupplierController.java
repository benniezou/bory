package com.bory.web.controller.scm.supplier.info;

import java.util.List;
import java.util.Map;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.web.core.audit.SensitiveDataAudit;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供应商基本信息Controller
 * <p>
 * 提供供应商主档的 RESTful API 接口，包括：
 * - 分页列表查询（GET /supplier/info/list）
 * - 详情查询（GET /supplier/info/{id}，含联系人、银行账户，账号只出末四位）
 * - 新增（POST /supplier/info，供应商编码由服务端发号）
 * - 修改（PUT /supplier/info，编码不可变更）
 * - 状态修改（PUT /supplier/info/changeStatus）
 * - 删除（DELETE /supplier/info/{ids}，级联软删联系人、银行账户）
 * - 导出（POST /supplier/info/export）
 * - 选择器（GET /supplier/info/options）
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@RestController
@RequestMapping("/supplier/info")
public class SupplierController extends BaseController
{
    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private SensitiveDataAudit sensitiveDataAudit;

    /**
     * 查询供应商列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(Supplier supplier)
    {
        return getDataTable(supplierService.selectSupplierPage(startPage(), supplier));
    }

    /**
     * 导出供应商列表为 Excel 文件
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:export')")
    @Log(title = "供应商信息", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, Supplier supplier)
    {
        List<Supplier> list = supplierService.selectSupplierPage(startExport(), supplier).getRecords();
        checkExportRows(list, "供应商信息数据");
        ExcelUtil<Supplier> util = new ExcelUtil<>(Supplier.class);
        util.exportExcel(response, list, "供应商信息数据");
    }

    /**
     * 获取供应商详情（含联系人、银行账户）
     *
     * @param unmask 1 表示返回联系人手机号/邮箱明文，默认 0 掩码；银行账号始终只出末四位。
     *               明文另需独立权限 supplier:contact:unmask，且每次明文查看落操作审计。
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id, @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        if (plaintext && !SecurityUtils.hasPermi("supplier:contact:unmask"))
        {
            throw new ServiceException("无供应商联系人明文查看权限", HttpStatus.FORBIDDEN);
        }
        Supplier detail = supplierService.selectSupplierDetailById(id, plaintext);
        if (plaintext && detail != null)
        {
            sensitiveDataAudit.recordPlaintextView("供应商联系人明文查看",
                    "com.bory.web.controller.scm.supplier.SupplierController.getInfo()",
                    Map.of("supplierId", id, "fields", List.of("contacts.mobile", "contacts.email")));
        }
        return success(detail);
    }

    /**
     * 新增供应商
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:add')")
    @Log(title = "供应商信息", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "供应商正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody Supplier supplier)
    {
        return toAjax(supplierService.insertSupplier(supplier));
    }

    /**
     * 修改供应商（支持部分字段更新，未提交字段保持原值）
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:edit')")
    @Log(title = "供应商信息", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "供应商正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@RequestBody Supplier supplier)
    {
        return toAjax(supplierService.updateSupplier(supplier));
    }

    /**
     * 修改供应商状态
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:edit')")
    @Log(title = "供应商信息", businessType = BusinessType.UPDATE)
    @PutMapping("/changeStatus")
    public AjaxResult changeStatus(@RequestBody Supplier supplier)
    {
        return toAjax(supplierService.changeStatus(supplier));
    }

    /**
     * 删除供应商（级联软删联系人、银行账户）
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:remove')")
    @Log(title = "供应商信息", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(supplierService.deleteSupplierByIds(ids));
    }

    /**
     * 获取供应商选择器列表（仅启用的供应商，供前端下拉使用）
     */
    @PreAuthorize("@ss.hasPermi('supplier:info:list')")
    @GetMapping("/options")
    public AjaxResult options(Supplier supplier)
    {
        return success(supplierService.selectSupplierOptions(supplier));
    }
}