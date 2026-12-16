package com.bory.web.controller.print.agent;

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
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.print.domain.PrintPrinter;
import com.bory.print.service.IPrintPrinterService;

/**
 * 打印机 控制器
 *
 * @author bory
 */
@RestController
@RequestMapping("/print/printer")
public class PrintPrinterController extends BaseController
{
    @Autowired
    private IPrintPrinterService printPrinterService;

    /**
     * 查询打印机列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('print:printer:list')")
    @GetMapping("/list")
    public TableDataInfo list(PrintPrinter query)
    {
        return getDataTable(printPrinterService.selectPrinterPage(startPage(), query));
    }

    /**
     * 启用中的打印机选项（打印任务下拉用）
     */
    @PreAuthorize("@ss.hasAnyPermi('print:printer:list,print:job:list')")
    @GetMapping("/options")
    public AjaxResult options()
    {
        return success(printPrinterService.selectEnabledPrinters());
    }

    /**
     * 打印机详情
     */
    @PreAuthorize("@ss.hasPermi('print:printer:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(printPrinterService.selectPrinterById(id));
    }

    /**
     * 新增打印机
     */
    @PreAuthorize("@ss.hasPermi('print:printer:add')")
    @Log(title = "打印机", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "打印机正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@RequestBody PrintPrinter printer)
    {
        return toAjax(printPrinterService.createPrinter(printer));
    }

    /**
     * 修改打印机
     */
    @PreAuthorize("@ss.hasPermi('print:printer:edit')")
    @Log(title = "打印机", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "打印机正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@RequestBody PrintPrinter printer)
    {
        return toAjax(printPrinterService.updatePrinter(printer));
    }

    /**
     * 删除打印机
     */
    @PreAuthorize("@ss.hasPermi('print:printer:remove')")
    @Log(title = "打印机", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(printPrinterService.deletePrinter(ids));
    }

    /**
     * 心跳上报（打印代理接入后由代理调用）
     */
    @PreAuthorize("@ss.hasPermi('print:printer:edit')")
    @PutMapping("/heartbeat/{printerCode}")
    public AjaxResult heartbeat(@PathVariable String printerCode)
    {
        return toAjax(printPrinterService.heartbeat(printerCode));
    }
}
