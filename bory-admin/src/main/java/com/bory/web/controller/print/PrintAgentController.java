package com.bory.web.controller.print;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.print.config.PrintProperties;
import com.bory.print.domain.PrintJob;
import com.bory.print.domain.dto.PrintReportRequest;
import com.bory.print.service.IPrintJobService;
import com.bory.print.service.IPrintRenderService;

/**
 * 本地打印代理 通道
 *
 * <p>面向部署在车间的打印代理（Node 脚本）：无需登录，凭请求头 X-Print-Token
 * 与 application.yml 的 bory.print.agent-token 比对；令牌留空则整条通道关闭。
 * 流程：拉取待打印 → 认领(0→1) → 下载 PDF → 本机 lp/打印命令 → 上报(2/3)。</p>
 *
 * @author bory
 */
@Anonymous
@RestController
@RequestMapping("/print/agent")
public class PrintAgentController extends BaseController
{
    private static final Logger log = LoggerFactory.getLogger(PrintAgentController.class);

    private static final String TOKEN_HEADER = "X-Print-Token";

    @Autowired
    private IPrintJobService printJobService;

    @Autowired
    private IPrintRenderService printRenderService;

    @Autowired
    private PrintProperties printProperties;

    /**
     * 代理可见的待打印任务（按代理绑定的启用打印机过滤）
     */
    @GetMapping("/jobs")
    public AjaxResult jobs(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @RequestParam String agentCode,
            @RequestParam(defaultValue = "10") int limit)
    {
        checkToken(token);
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
        checkToken(token);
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
        checkToken(token);
        PrintJob job = printJobService.selectJobById(id);
        if (job == null)
        {
            throw new ServiceException("打印任务不存在或已删除");
        }
        if (StringUtils.isNotEmpty(job.getAgentCode()) && !agentCode.equals(job.getAgentCode()))
        {
            throw new ServiceException("任务已被其他代理认领", HttpStatus.FORBIDDEN);
        }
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
        checkToken(token);
        return toAjax(printJobService.reportResult(id, request, "agent:" + agentCode));
    }

    private void checkToken(String token)
    {
        String expected = printProperties.getAgentToken();
        if (StringUtils.isEmpty(expected))
        {
            throw new ServiceException("打印代理通道未启用（bory.print.agent-token 未配置）", HttpStatus.FORBIDDEN);
        }
        if (!constantTimeEquals(expected, token))
        {
            log.warn("打印代理令牌校验失败，请求被拒绝");
            throw new ServiceException("打印代理令牌无效", HttpStatus.FORBIDDEN);
        }
    }

    private static boolean constantTimeEquals(String expected, String actual)
    {
        if (actual == null)
        {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }
}
