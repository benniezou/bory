package com.bory.web.controller.print.agent;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Anonymous;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.print.domain.PrintJob;
import com.bory.print.domain.dto.PrintReportRequest;
import com.bory.print.service.IPrintAgentService;
import com.bory.print.service.IPrintJobService;
import com.bory.print.service.IPrintRenderService;
import com.bory.web.controller.print.job.PrintJobController;

/**
 * 本地打印代理 通道
 *
 * <p>面向部署在车间的打印代理（Node 脚本）：无需登录，凭请求头 X-Print-Token
 * 走一机一令（print_agent 注册发号、可吊销）；bory.print.agent-enabled 显式
 * 开关默认关闭，打开后 agentCode 仍必须与令牌所属代理绑定一致才放行。
 * 流程：拉取待打印 → 认领(0→1) → 下载 PDF → 本机 lp/打印命令 → 上报(2/3)。</p>
 *
 * @author bory
 */
@Anonymous
@RestController
@RequestMapping("/print/agent")
public class PrintAgentController extends BaseController
{
    private static final String TOKEN_HEADER = "X-Print-Token";

    @Autowired
    private IPrintJobService printJobService;

    @Autowired
    private IPrintRenderService printRenderService;

    @Autowired
    private IPrintAgentService printAgentService;

    /**
     * 代理可见的待打印任务（按代理绑定的启用打印机过滤）
     */
    @GetMapping("/jobs")
    public AjaxResult jobs(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @RequestParam String agentCode,
            @RequestParam(defaultValue = "10") int limit)
    {
        checkToken(token, agentCode);
        return success(printJobService.selectAgentPendingJobs(agentCode, limit));
    }

    /**
     * 认领任务（待打印→已发送，原子更新防并发重复认领）
     */
    @PostMapping("/claim/{id}")
    public AjaxResult claim(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @PathVariable Long id,
            @RequestParam String agentCode)
    {
        checkToken(token, agentCode);
        return success(printJobService.claimJob(id, agentCode));
    }

    /**
     * 下载任务 PDF（归档缺失时按需渲染）
     */
    @GetMapping("/pdf/{id}")
    public ResponseEntity<byte[]> pdf(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @PathVariable Long id,
            @RequestParam String agentCode)
    {
        checkToken(token, agentCode);
        PrintJob job = printJobService.requireClaimedByAgent(id, agentCode);
        byte[] pdf = printRenderService.loadPdf(id, "agent:" + agentCode);
        return PrintJobController.pdfResponse(job.getJobNo(), pdf);
    }

    /**
     * 上报打印结果（2成功/3失败）
     */
    @PostMapping("/report/{id}")
    public AjaxResult report(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @PathVariable Long id,
            @RequestParam String agentCode,
            @RequestBody PrintReportRequest request)
    {
        checkToken(token, agentCode);
        printJobService.requireClaimedByAgent(id, agentCode);
        return toAjax(printJobService.reportResult(id, request, "agent:" + agentCode));
    }

    /**
     * 通道鉴权（BORY-12-0325）：显式开关默认关闭；令牌一机一令且与 agentCode 强绑定，
     * 代理吊销后立即 403。具体校验下沉 {@code IPrintAgentService.authenticate}。
     */
    private void checkToken(String token, String agentCode)
    {
        printAgentService.authenticate(agentCode, token);
    }
}
