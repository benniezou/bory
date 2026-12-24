package com.bory.web.controller.outsource.order;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsReconcileStatement;
import com.bory.outsource.domain.dto.OsStatementGenerateDTO;
import com.bory.outsource.domain.dto.OsStatementInvoiceDTO;
import com.bory.outsource.domain.dto.OsStatementPayDTO;
import com.bory.outsource.service.IOutsourceReconcileService;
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
 * 委外月度对账 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/statements")
public class OutsourceReconcileController extends BaseController
{
    @Autowired
    private IOutsourceReconcileService reconcileService;

    /**
     * 对账单分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:reconcile:list')")
    @GetMapping("/list")
    public TableDataInfo list(OsReconcileStatement query)
    {
        return getDataTable(reconcileService.selectStatementPage(startPage(), query));
    }

    /**
     * 对账单详情（含费用明细）
     */
    @PreAuthorize("@ss.hasPermi('outsource:reconcile:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(reconcileService.selectStatementDetail(id));
    }

    /**
     * 按供应商+账期生成
     */
    @PreAuthorize("@ss.hasPermi('outsource:reconcile:generate')")
    @Log(title = "委外对账", businessType = BusinessType.INSERT)
    @PostMapping("/generate")
    public AjaxResult generate(@Valid @RequestBody OsStatementGenerateDTO dto)
    {
        return success(reconcileService.generateStatement(dto, getUsername()));
    }

    /**
     * 确认对账
     */
    @PreAuthorize("@ss.hasPermi('outsource:reconcile:confirm')")
    @Log(title = "委外对账", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id)
    {
        reconcileService.confirmStatement(id, getUsername());
        return success();
    }

    /**
     * 登记发票
     */
    @PreAuthorize("@ss.hasPermi('outsource:reconcile:invoice')")
    @Log(title = "委外对账", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/invoice")
    public AjaxResult invoice(@PathVariable Long id, @Valid @RequestBody OsStatementInvoiceDTO dto)
    {
        reconcileService.invoiceStatement(id, dto, getUsername());
        return success();
    }

    /**
     * 付款核销
     */
    @PreAuthorize("@ss.hasPermi('outsource:reconcile:pay')")
    @Log(title = "委外对账", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/pay")
    public AjaxResult pay(@PathVariable Long id, @Valid @RequestBody OsStatementPayDTO dto)
    {
        reconcileService.payStatement(id, dto, getUsername());
        return success();
    }
}
