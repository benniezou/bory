package com.bory.web.controller.dataproc.outbound;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.dataproc.outbound.domain.ApiOutboundAllowlist;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.service.IApiOutboundAllowlistService;
import com.bory.dataproc.outbound.service.IApiOutboundTaskService;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.OutboundSubmission;

/**
 * 动态外呼网关运维 Controller（列表 / 详情 / 轨迹 / 重推 / 取消 / 投递 / 立即执行）。
 *
 * <p>权限串沿用交付文档 §6 的前后端契约 {@code system:outbound:*}，不另立一套：
 * 前端菜单与按钮位已经按这套字符串实现，改名等于让所有按钮失效。
 *
 * <p>三条刻意限制：
 * <ul>
 *   <li>列表不分租户即查全部，因此必须有 {@code list} 权限；不做「普通用户只看自己租户」的
 *       隐式过滤 —— 那是业务侧网关（租户端点）的职责，运维端点混进来会让人以为安全边界存在；</li>
 *   <li>{@code execute} 与 {@code submit} 单独授权：它们能让服务器向外部地址发请求，
 *       本质是 SSRF 入口，权限必须比「看列表」严格得多；</li>
 *   <li>详情/轨迹直接返回实体，凭据类字段（credential_key）本来就不存凭据，
 *       request_body 可能含业务数据，因此导出与详情都要授权访问，导出另设 {@code export} 位。</li>
 * </ul>
 *
 * <p>白名单端点单独立权限位 {@code system:outbound:allowlist}：它决定服务器被允许向哪些外部地址
 * 发请求，属于安全配置变更，必须与「看任务」分开授权、分开留痕。
 *
 * @author bory
 */
@RestController
@RequestMapping("/outbound/task")
public class ApiOutboundTaskController extends BaseController
{
    private final IApiOutboundTaskService taskService;
    private final ApiOutboundFacade facade;
    private final IApiOutboundAllowlistService allowlistService;

    public ApiOutboundTaskController(IApiOutboundTaskService taskService, ApiOutboundFacade facade,
                                    IApiOutboundAllowlistService allowlistService)
    {
        this.taskService = taskService;
        this.facade = facade;
        this.allowlistService = allowlistService;
    }

    /** 任务列表（分页上限 500 行，由分页拦截器统一控制） */
    @PreAuthorize("@ss.hasPermi('system:outbound:list')")
    @GetMapping("/list")
    public TableDataInfo list(ApiOutboundTask query)
    {
        return getDataTable(taskService.selectTaskPage(startPage(), query));
    }

    /** 任务详情 */
    @PreAuthorize("@ss.hasPermi('system:outbound:list')")
    @GetMapping("/{taskId}")
    public AjaxResult getInfo(@PathVariable Long taskId)
    {
        ApiOutboundTask task = taskService.selectTaskById(taskId);
        if (task == null)
        {
            throw new ServiceException("任务不存在: " + taskId);
        }
        return success(task);
    }

    /** 尝试轨迹（第几次、状态码、耗时、是否截断） */
    @PreAuthorize("@ss.hasPermi('system:outbound:list')")
    @GetMapping("/{taskId}/attempts")
    public AjaxResult attempts(@PathVariable Long taskId)
    {
        return success(taskService.selectAttempts(taskId));
    }

    /** 状态分布（运维页卡片） */
    @PreAuthorize("@ss.hasPermi('system:outbound:list')")
    @GetMapping("/stats")
    public AjaxResult stats(@RequestParam(required = false) String tenantId)
    {
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("pending", taskService.countByStatus("PENDING", tenantId));
        stats.put("running", taskService.countByStatus("RUNNING", tenantId));
        stats.put("retryWait", taskService.countByStatus("RETRY_WAIT", tenantId));
        stats.put("deadLetter", taskService.countByStatus("DEAD_LETTER", tenantId));
        stats.put("failedPermanent", taskService.countByStatus("FAILED_PERMANENT", tenantId));
        return success(stats);
    }

    /**
     * 投递一条异步外呼（运维补发场景）。
     *
     * <p>返回体只给 taskId 字符串：雪花 19 位超过 JS 安全整数范围，按数字下发会被
     * {@code JSON.parse} 静默改掉末位，运维拿它重推就变成推另一条任务。
     */
    @PreAuthorize("@ss.hasPermi('system:outbound:submit')")
    @Log(title = "外呼网关", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/submit")
    public AjaxResult submit(@Valid @RequestBody SubmitRequest request)
    {
        ApiOutboundTask task = facade.submit(request.toSubmission(SecurityUtils.getUsername()));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", String.valueOf(task.getTaskId()));
        data.put("status", task.getStatus());
        return success(data);
    }

    /** 立即执行一次（同步）：仍走领取 → 执行 → 落库，保证有轨迹与并发保护 */
    @PreAuthorize("@ss.hasPermi('system:outbound:execute')")
    @Log(title = "外呼网关", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/{taskId}/execute")
    public AjaxResult executeNow(@PathVariable Long taskId)
    {
        if (taskService.selectTaskById(taskId) == null)
        {
            throw new ServiceException("任务不存在: " + taskId);
        }
        OutboundResult r = facade.runOneNow(taskId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", String.valueOf(taskId));
        data.put("success", r.success());
        data.put("outcome", r.outcome().name());
        data.put("statusCode", r.statusCode());
        data.put("errorCode", r.errorCode());
        data.put("errorMessage", r.errorMessage());
        data.put("durationMs", r.costMillis());
        data.put("truncated", r.truncated());
        data.put("status", taskService.selectTaskById(taskId).getStatus());
        return success(data);
    }

    /** 人工重推：仅终态可重推，0 行表示状态不允许 */
    @PreAuthorize("@ss.hasPermi('system:outbound:replay')")
    @Log(title = "外呼网关", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{taskId}/replay")
    public AjaxResult replay(@PathVariable Long taskId)
    {
        int rows = taskService.requeueForReplay(taskId, SecurityUtils.getUsername());
        if (rows == 0)
        {
            throw new ServiceException("当前状态不允许重推（仅失败/死信/已取消可重推，或任务正被其他实例执行）");
        }
        return success("已重新入队");
    }

    /** 取消：在途任务不可取消，需等租约结束 */
    @PreAuthorize("@ss.hasPermi('system:outbound:cancel')")
    @Log(title = "外呼网关", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{taskId}/cancel")
    public AjaxResult cancel(@PathVariable Long taskId)
    {
        int rows = taskService.cancel(taskId, SecurityUtils.getUsername());
        if (rows == 0)
        {
            throw new ServiceException("在途或已终结的任务不能取消");
        }
        return success("已取消");
    }

    /**
     * 任务台账导出（列口径见 {@link ApiOutboundTask} 的 {@code @Excel} 声明）。
     *
     * <p>走 {@code startExport()} 而不是全量查询：网关任务表按天累积，不设上限的导出
     * 会把整张连表一起拉进 JVM，还会顺带把错误信息里的对端文案全量落到文件里。
     */
    @PreAuthorize("@ss.hasPermi('system:outbound:export')")
    @Log(title = "外呼网关", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, ApiOutboundTask query)
    {
        List<ApiOutboundTask> list = taskService.selectTaskPage(startExport(), query).getRecords();
        checkExportRows(list, "外呼任务台账");
        ExcelUtil<ApiOutboundTask> util = new ExcelUtil<>(ApiOutboundTask.class);
        util.exportExcel(response, list, "外呼任务台账");
    }

    // =========================================================================
    // 出网域名白名单（动态层）
    // =========================================================================

    /** 白名单列表（分页） */
    @PreAuthorize("@ss.hasPermi('system:outbound:allowlist')")
    @GetMapping("/allowlist/list")
    public TableDataInfo allowlistList(ApiOutboundAllowlist query)
    {
        return getDataTable(allowlistService.selectAllowlistPage(startPage(), query));
    }

    /** 已登记过的租户（管理页筛选下拉） */
    @PreAuthorize("@ss.hasPermi('system:outbound:allowlist')")
    @GetMapping("/allowlist/tenants")
    public AjaxResult allowlistTenants()
    {
        return success(allowlistService.selectTenants());
    }

    /** 单条白名单 */
    @PreAuthorize("@ss.hasPermi('system:outbound:allowlist')")
    @GetMapping("/allowlist/{allowlistId}")
    public AjaxResult allowlistInfo(@PathVariable Long allowlistId)
    {
        ApiOutboundAllowlist row = allowlistService.selectAllowlistById(allowlistId);
        if (row == null)
        {
            throw new ServiceException("白名单记录不存在: " + allowlistId);
        }
        return success(row);
    }

    /** 白名单导出（放开过哪些对端是安全审计要看的清单） */
    @PreAuthorize("@ss.hasPermi('system:outbound:export')")
    @Log(title = "外呼白名单", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/allowlist/export")
    public void allowlistExport(HttpServletResponse response, ApiOutboundAllowlist query)
    {
        List<ApiOutboundAllowlist> list = allowlistService.selectAllowlistPage(startExport(), query).getRecords();
        checkExportRows(list, "外呼白名单");
        ExcelUtil<ApiOutboundAllowlist> util = new ExcelUtil<>(ApiOutboundAllowlist.class);
        util.exportExcel(response, list, "外呼白名单");
    }

    /**
     * 新增一条域名模式。
     *
     * <p>返回归一化后的整行：模式串在服务层被统一成小写、去协议，前端拿返回值刷新列表才看得到
     * 判定真正会用的写法（提交 {@code API.Example.com} 落库是 {@code api.example.com}）。
     */
    @PreAuthorize("@ss.hasPermi('system:outbound:allowlist')")
    @Log(title = "外呼白名单", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/allowlist")
    public AjaxResult allowlistAdd(@RequestBody ApiOutboundAllowlist row)
    {
        return success(allowlistService.insertAllowlist(row, SecurityUtils.getUsername()));
    }

    /** 变更模式或启停（租户不可改） */
    @PreAuthorize("@ss.hasPermi('system:outbound:allowlist')")
    @Log(title = "外呼白名单", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/allowlist")
    public AjaxResult allowlistUpdate(@RequestBody ApiOutboundAllowlist row)
    {
        return toAjax(allowlistService.updateAllowlist(row, SecurityUtils.getUsername()));
    }

    /** 物理删除；要暂时收紧请改用停用，删掉后唯一键让位但登记痕迹只剩操作日志 */
    @PreAuthorize("@ss.hasPermi('system:outbound:allowlist')")
    @Log(title = "外呼白名单", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/allowlist/{allowlistIds}")
    public AjaxResult allowlistRemove(@PathVariable Long[] allowlistIds)
    {
        return toAjax(allowlistService.deleteAllowlist(List.of(allowlistIds), SecurityUtils.getUsername()));
    }

    /**
     * 立即失效判定侧缓存。
     *
     * <p>有 Redis 时是全集群生效（判定读的键就在共享缓存里）；没接 Redis 时判定本来就每次读库，
     * 返回 0 是「没有可清的东西」而不是「刷新失败」。最坏情况下一个 refresh-interval 后也生效。
     */
    @PreAuthorize("@ss.hasPermi('system:outbound:allowlist')")
    @Log(title = "外呼白名单", businessType = BusinessType.CLEAN)
    @PostMapping("/allowlist/refresh")
    public AjaxResult allowlistRefresh()
    {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("evicted", allowlistService.refreshCache());
        return success(data);
    }

    /**
     * 投递请求体。
     *
     * <p>{@code body} 用 Object 而不是 String：JSON 对象与数组都要能投，
     * 且落库前必须走同一套规范序列化（键排序、UTF-8 字节），否则签名基准与实发字节不一致。
     */
    public static final class SubmitRequest
    {
        @NotBlank(message = "tenantId 不能为空")
        private String tenantId;
        private String bizType;
        private String bizTraceId;
        private String idempotencyKey;
        @NotBlank(message = "url 不能为空")
        private String url;
        private String method = "POST";
        private Map<String, String> headers;
        private Map<String, Object> queryParams;
        private Object body;
        private Integer timeoutMs;
        private String authType;
        private String credentialKey;
        private Integer maxAttempts;

        OutboundSubmission toSubmission(String operator)
        {
            if (url == null || url.isBlank())
            {
                throw new ServiceException("url 不能为空");
            }
            Duration timeout = Duration.ofMillis(timeoutMs == null ? 10_000 : Math.max(200, timeoutMs));
            OutboundRequest request = new OutboundRequest(url, method == null ? "POST" : method,
                    headers, queryParams, body, timeout, authType, credentialKey);
            return new OutboundSubmission(tenantId,
                    bizType == null ? "MANUAL" : bizType,
                    bizTraceId == null ? operator : bizTraceId,
                    idempotencyKey, request, maxAttempts);
        }

        public String getTenantId()
        {
            return tenantId;
        }

        public void setTenantId(String tenantId)
        {
            this.tenantId = tenantId;
        }

        public String getBizType()
        {
            return bizType;
        }

        public void setBizType(String bizType)
        {
            this.bizType = bizType;
        }

        public String getBizTraceId()
        {
            return bizTraceId;
        }

        public void setBizTraceId(String bizTraceId)
        {
            this.bizTraceId = bizTraceId;
        }

        public String getIdempotencyKey()
        {
            return idempotencyKey;
        }

        public void setIdempotencyKey(String idempotencyKey)
        {
            this.idempotencyKey = idempotencyKey;
        }

        public String getUrl()
        {
            return url;
        }

        public void setUrl(String url)
        {
            this.url = url;
        }

        public String getMethod()
        {
            return method;
        }

        public void setMethod(String method)
        {
            this.method = method;
        }

        public Map<String, String> getHeaders()
        {
            return headers;
        }

        public void setHeaders(Map<String, String> headers)
        {
            this.headers = headers;
        }

        public Map<String, Object> getQueryParams()
        {
            return queryParams;
        }

        public void setQueryParams(Map<String, Object> queryParams)
        {
            this.queryParams = queryParams;
        }

        public Object getBody()
        {
            return body;
        }

        public void setBody(Object body)
        {
            this.body = body;
        }

        public Integer getTimeoutMs()
        {
            return timeoutMs;
        }

        public void setTimeoutMs(Integer timeoutMs)
        {
            this.timeoutMs = timeoutMs;
        }

        public String getAuthType()
        {
            return authType;
        }

        public void setAuthType(String authType)
        {
            this.authType = authType;
        }

        public String getCredentialKey()
        {
            return credentialKey;
        }

        public void setCredentialKey(String credentialKey)
        {
            this.credentialKey = credentialKey;
        }

        public Integer getMaxAttempts()
        {
            return maxAttempts;
        }

        public void setMaxAttempts(Integer maxAttempts)
        {
            this.maxAttempts = maxAttempts;
        }
    }
}
