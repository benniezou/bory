package com.bory.web.controller.print.job;

import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.SecurityUtils;
import com.bory.print.domain.PrintJob;
import com.bory.print.domain.dto.PrintReportRequest;
import com.bory.print.service.IPrintJobService;
import com.bory.print.service.IPrintRenderService;

/**
 * 打印任务 控制器
 *
 * @author bory
 */
@RestController
@RequestMapping("/print/job")
public class PrintJobController extends BaseController
{
    @Autowired
    private IPrintJobService printJobService;

    @Autowired
    private IPrintRenderService printRenderService;

    /**
     * 查询打印任务列表（分页；服务层按归属收敛，非管理员仅本人任务）
     */
    @PreAuthorize("@ss.hasPermi('print:job:list')")
    @GetMapping("/list")
    public TableDataInfo list(PrintJob query)
    {
        return getDataTable(printJobService.selectJobPage(startPage(), query));
    }

    /**
     * 打印任务详情（仅本人或管理员，BORY-12-0326）
     */
    @PreAuthorize("@ss.hasPermi('print:job:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(printJobService.selectAccessibleJobById(id));
    }

    /**
     * 创建打印任务（模板必须是已批准版本）
     */
    @PreAuthorize("@ss.hasPermi('print:job:add')")
    @Log(title = "打印任务", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "打印任务正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@RequestBody PrintJob job)
    {
        return success(printJobService.createJob(job));
    }

    /**
     * 取消任务（待打印/已发送均可，BORY-12-0327；仅本人或管理员，BORY-12-0326）
     */
    @PreAuthorize("@ss.hasPermi('print:job:cancel')")
    @Log(title = "打印任务取消", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        return toAjax(printJobService.cancelJob(id, reason));
    }

    /**
     * 重派任务（已发送→待打印，用于代理崩溃/掉线的悬挂任务立即改派，BORY-12-0327；
     * 仅本人或管理员，BORY-12-0326 口径）
     */
    @PreAuthorize("@ss.hasPermi('print:job:requeue')")
    @Log(title = "打印任务重派", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "任务重派正在处理，请勿重复提交")
    @PutMapping("/requeue/{id}")
    public AjaxResult requeue(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        return toAjax(printJobService.requeueJob(id, reason));
    }

    /**
     * 上报打印结果（成功/失败；仅本人或管理员，BORY-12-0326）
     */
    @PreAuthorize("@ss.hasPermi('print:job:report')")
    @Log(title = "打印结果上报", businessType = BusinessType.UPDATE)
    @PutMapping("/report/{id}")
    public AjaxResult report(@PathVariable Long id, @RequestBody PrintReportRequest request)
    {
        return toAjax(printJobService.reportResult(id, request));
    }

    /**
     * 重打（生成新任务并回指原任务；仅本人或管理员，BORY-12-0326）
     */
    @PreAuthorize("@ss.hasPermi('print:job:reprint')")
    @Log(title = "打印任务重打", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "正在创建重打任务，请勿重复提交")
    @PostMapping("/reprint/{id}")
    public AjaxResult reprint(@PathVariable Long id)
    {
        return success(printJobService.reprint(id));
    }

    /**
     * 生成/刷新任务 PDF 归档（按模板快照渲染并回填 pdfPath/pdfSha256）
     */
    @PreAuthorize("@ss.hasPermi('print:job:render')")
    @Log(title = "打印任务渲染", businessType = BusinessType.UPDATE)
    @PostMapping("/render/{id}")
    public AjaxResult render(@PathVariable Long id)
    {
        return success(printRenderService.renderJob(id, SecurityUtils.getUsername()));
    }

    /**
     * 下载任务 PDF（归档缺失时按需渲染；仅本人或管理员，BORY-12-0326）
     */
    @PreAuthorize("@ss.hasPermi('print:job:download')")
    @GetMapping("/pdf/{id}")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id)
    {
        PrintJob job = printJobService.selectAccessibleJobById(id);
        // P4-054：PDF 下载按来源单据读权限校验，无权限不返回内容
        printJobService.requireSourceDocumentPermission(job);
        byte[] pdf = printRenderService.loadPdf(id, SecurityUtils.getUsername());
        return pdfResponse(job.getJobNo(), pdf);
    }

    public static ResponseEntity<byte[]> pdfResponse(String jobNo, byte[] pdf)
    {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(jobNo + ".pdf", StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
