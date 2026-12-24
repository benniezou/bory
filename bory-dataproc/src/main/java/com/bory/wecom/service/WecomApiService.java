package com.bory.wecom.service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.OutboundSubmission;
import com.bory.wecom.api.WecomApiPaths;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.config.WecomProperties;

/**
 * 企业微信 API 业务门面：把类型化调用翻译成外呼网关的 {@link OutboundSubmission}。
 *
 * <p>所有调用都走 Outbox + 租约 + fencing 的既有闭环，不在本类里直接发 HTTP；
 * {@code access_token} 由 {@link WecomAccessTokenAuthStrategy} 在发送瞬间注入。
 *
 * @author bory
 */
@Service
public class WecomApiService
{
    private static final int MAX_RECIPIENTS = 1000;
    private static final int MAX_TRACE_ID = 64;
    private static final int MAX_IDEMPOTENCY_KEY = 128;
    private static final int MAX_OAUTH_CODE_LENGTH = 512;

    private final WecomProperties props;
    private final ApiOutboundFacade facade;
    private final CanonicalJson json;
    /** 仅同步读类接口使用；Outbox 门面方法与它无关 */
    private final ObjectProvider<OutboundApiExecutor> executorProvider;

    /** Spring 装配入口 */
    @Autowired
    public WecomApiService(WecomProperties props, ApiOutboundFacade facade, CanonicalJson json,
                           ObjectProvider<OutboundApiExecutor> executorProvider)
    {
        this.props = props;
        this.facade = facade;
        this.json = json;
        this.executorProvider = executorProvider;
    }

    /** 直连构造：保留给既有单元测试与无执行器场景 */
    public WecomApiService(WecomProperties props, ApiOutboundFacade facade, CanonicalJson json)
    {
        this(props, facade, json, null);
    }

    /**
     * 发送文本应用消息（内置重复消息检查）。
     *
     * @param tenantId   外呼网关租户，需与 {@code bory.outbound.policy.tenant-allowlist} 一致
     * @param touser     接收成员 userid，多个用 {@code |} 分隔，最多 1000 人
     * @param content    文本正文，UTF-8 最长 2048 字节
     * @param bizTraceId 业务单据号，用于幂等与排障
     */
    public ApiOutboundTask sendTextMessage(String tenantId, String touser, String content, String bizTraceId)
    {
        if (touser == null || touser.isBlank())
        {
            throw new ServiceException("企业微信消息接收人不能为空");
        }
        if (content == null || content.isBlank())
        {
            throw new ServiceException("企业微信消息内容不能为空");
        }
        int recipients = touser.split("\\|", -1).length;
        if (recipients > MAX_RECIPIENTS)
        {
            throw new ServiceException("单条消息接收人不能超过 " + MAX_RECIPIENTS + " 人");
        }
        if (content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 2048)
        {
            throw new ServiceException("企业微信文本消息不能超过 2048 字节");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("touser", touser);
        body.put("msgtype", "text");
        body.put("agentid", props.getAgentId());
        body.put("text", Map.of("content", content));
        body.put("enable_duplicate_check", 1);
        return submit(tenantId, "WECOM_MESSAGE", WecomApiPaths.Message.MESSAGE_SEND, "POST", Map.of(), body,
                bizTraceId, "wecom:msg:" + CanonicalJson.sha256Hex(json.toBytes(body)));
    }

    /** 获取部门列表；departmentId 为 null 时拉取全量。 */
    public ApiOutboundTask getDepartmentList(String tenantId, Long departmentId, String bizTraceId)
    {
        Map<String, Object> query = departmentId == null
                ? Map.of() : Map.of("id", departmentId.toString());
        return submit(tenantId, "WECOM_CONTACT_READ", WecomApiPaths.Department.DEPARTMENT_LIST, "GET",
                query, null, bizTraceId, "wecom:dept:" + String.valueOf(departmentId));
    }

    /**
     * 异步留痕口径的 jsapi_ticket 获取：投递到 Outbox，可用于审计/导出场景。
     *
     * <p>前端 {@code ww.register} 的签名需要同步拿到 ticket，请改用
     * {@link WecomJsSdkSignature#sign(String)}（内部走 {@code WecomJsapiTicketManager} 直连缓存），
     * 不要等本方法投递的任务结果。
     */
    public ApiOutboundTask getJsapiTicket(String tenantId, String bizTraceId)
    {
        return submit(tenantId, "WECOM_JSSDK_TICKET", WecomApiPaths.Core.GET_JSAPI_TICKET, "GET",
                Map.of(), null, bizTraceId, "wecom:ticket:jsapi:" + props.getCorpId());
    }

    /** 异步留痕口径的 agent_config ticket 获取，官方额外 query 为 {@code type=agent_config}。 */
    public ApiOutboundTask getAgentConfigTicket(String tenantId, String bizTraceId)
    {
        return submit(tenantId, "WECOM_JSSDK_AGENT_TICKET", WecomApiPaths.Core.GET_AGENT_CONFIG_TICKET, "GET",
                Map.of("type", "agent_config"), null, bizTraceId, "wecom:ticket:agent:" + props.getCorpId());
    }

    /**
     * OAuth2 网页授权：{@code code} 换企业微信成员身份，供本系统建立会话。
     *
     * <p><b>刻意走同步直连而非 Outbox</b>：登录链路必须在请求内拿到 userid，且 {@code code}
     * 是一次性凭证，落进 {@code api_outbound_task} 的任务行/日志就等于把可重放的登录凭据抄进可导出文本列。
     * 请求带 {@code auth_type=WECOM_ACCESS_TOKEN}，由鉴权路由在发送瞬间注入 access_token；
     * 异常信息只带 errcode，绝不带 code 本身。
     */
    public WecomUserInfo getUserInfoByCode(String code)
    {
        if (code == null || code.isBlank())
        {
            throw new ServiceException("企业微信授权 code 不能为空");
        }
        if (code.length() > MAX_OAUTH_CODE_LENGTH)
        {
            throw new ServiceException("企业微信授权 code 超出长度限制");
        }
        if (executorProvider == null)
        {
            throw new ServiceException("企业微信直连执行器未装配，无法完成 OAuth2 身份换取");
        }
        OutboundRequest request = new OutboundRequest(
                props.url(WecomApiPaths.OAuth2.GET_USER_AUTH_INFO), "GET", Map.of(),
                Map.of("code", code), null, props.getTimeout(),
                WecomAccessTokenAuthStrategy.TYPE, props.getCredentialKey());
        OutboundResult result = executorProvider.getObject().execute(request);
        if (!result.success())
        {
            throw new ServiceException("企业微信身份换取失败: outcome=" + result.outcome());
        }
        Map<String, Object> body = json.toObjectMap(result.body());
        if (body == null)
        {
            throw new ServiceException("企业微信身份换取响应不是合法 JSON");
        }
        Object err = pick(body, "errcode");
        if (err instanceof Number n && n.intValue() != 0)
        {
            throw new ServiceException("企业微信身份换取被拒绝: errcode=" + n.intValue());
        }
        return new WecomUserInfo(stringValue(pick(body, "userid")),
                stringValue(pick(body, "openid")),
                stringValue(pick(body, "deviceid")),
                stringValue(pick(body, "user_ticket")));
    }

    /** 官方不同版本大小写不一致（UserId / userid），按小写 key 兜一层 */
    private static Object pick(Map<String, Object> body, String name)
    {
        Object v = body.get(name);
        if (v != null)
        {
            return v;
        }
        for (Map.Entry<String, Object> e : body.entrySet())
        {
            if (e.getKey() != null && e.getKey().toLowerCase(Locale.ROOT).equals(name))
            {
                return e.getValue();
            }
        }
        return null;
    }

    private static String stringValue(Object v)
    {
        return v instanceof String s ? s : null;
    }

    private ApiOutboundTask submit(String tenantId, String bizType, String path, String method,
                                   Map<String, Object> query, Object body, String bizTraceId,
                                   String idempotencySeed)
    {
        OutboundRequest request = new OutboundRequest(
                props.url(path), method, Map.of(), query, body, props.getTimeout(),
                WecomAccessTokenAuthStrategy.TYPE, props.getCredentialKey());
        String trace = trim(bizTraceId, MAX_TRACE_ID);
        String key = trim(idempotencySeed, MAX_IDEMPOTENCY_KEY);
        return facade.submit(new OutboundSubmission(tenantId, bizType, trace, key, request, null));
    }

    private static String trim(String s, int max)
    {
        if (s == null)
        {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
