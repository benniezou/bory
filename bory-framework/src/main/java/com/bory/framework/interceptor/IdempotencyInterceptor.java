package com.bory.framework.interceptor;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import com.bory.common.constant.CacheConstants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.filter.RepeatedlyRequestWrapper;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonCodec;
import com.bory.common.utils.CacheKeyUtils;
import com.bory.common.utils.RepeatSubmitUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.ServletUtils;
import com.bory.common.utils.StringUtils;
import com.bory.framework.idempotency.IdempotencyRecord;
import com.bory.framework.idempotency.IdempotencyStore;

/**
 * 业务幂等拦截器：按 {@code X-Idempotency-Key + 用户身份} 维护单键幂等状态机。
 *
 * <p>处理顺序：先读取状态记录，校验请求摘要是否一致；已完成则回放结果并标记
 * {@code X-Idempotent-Replay}；处理中且租约有效返回 409 / {@code BIZ_PROCESSING}；
 * FAILED 或租约过期的 IN_PROGRESS 且摘要一致时允许条件重抢。抢占失败时二次读取状态，
 * 前一请求刚好完成则回放，否则返回处理中。抢占成功挂状态键与令牌到 request attribute，
 * 由 {@link com.bory.framework.idempotency.IdempotencyResponseBodyAdvice} 在成功响应时写完成态；
 * 请求结束时释放自己仍持有的处理中记录为 FAILED / RELEASED，允许同摘要重试。
 * 状态存储异常时 fail-open，不阻断正常业务。</p>
 *
 * @author bory
 */
@Component
public class IdempotencyInterceptor implements HandlerInterceptor
{
    private static final Logger log = LoggerFactory.getLogger(IdempotencyInterceptor.class);

    public static final String ATTR_STATE_KEY = IdempotencyInterceptor.class.getName() + ".stateKey";

    public static final String ATTR_LOCK_TOKEN = IdempotencyInterceptor.class.getName() + ".lockToken";

    /** 命中已完成响应回放时返回的响应头 */
    public static final String REPLAY_HEADER = "X-Idempotent-Replay";

    /** 同一幂等键正在处理时的提示，文案与前端提交锁保持一致 */
    public static final String PROCESSING_MESSAGE = "操作正在处理中，请勿重复提交";

    /** 同一幂等键提交参数不一致时的提示 */
    public static final String MISMATCH_MESSAGE = "相同幂等键提交的参数不一致，请检查后重试";

    public static final String BIZ_CODE_PROCESSING = "BIZ_PROCESSING";

    public static final String BIZ_CODE_CONFLICT = "BIZ_CONFLICT";

    private final IdempotencyStore idempotencyStore;

    private BoryJsonCodec jsonCodec = BoryJson.codec();

    public IdempotencyInterceptor(IdempotencyStore idempotencyStore)
    {
        this.idempotencyStore = idempotencyStore;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception
    {
        if (!(handler instanceof HandlerMethod))
        {
            return true;
        }
        String rawKey = request.getHeader(RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY);
        if (!RepeatSubmitUtils.hasIdempotencyKey(request.getMethod(), rawKey))
        {
            return true;
        }
        String idempotencyKey = RepeatSubmitUtils.normalizeIdempotencyKey(rawKey);

        String digest = CacheKeyUtils.digest(buildIdentity(request, idempotencyKey));
        String stateKey = CacheConstants.IDEMPOTENCY_STATE_KEY + digest;
        String requestHash = buildRequestHash(request);

        IdempotencyRecord record;
        try
        {
            record = idempotencyStore.read(stateKey);
        }
        catch (Exception e)
        {
            log.warn("读取幂等状态失败，放行请求: stateKey={}", stateKey, e);
            return true;
        }
        if (handleExistingRecord(record, requestHash, response))
        {
            return false;
        }

        long now = System.currentTimeMillis();
        String token = UUID.randomUUID().toString();
        IdempotencyRecord inProgress = IdempotencyRecord.inProgress(token, requestHash,
                deriveBizType(request), deriveBizId(request), resolveUserId(), now);
        boolean acquired;
        try
        {
            acquired = idempotencyStore.tryStart(stateKey, inProgress,
                    IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL);
        }
        catch (Exception e)
        {
            log.warn("抢占幂等状态失败，按无锁放行: stateKey={}", stateKey, e);
            return true;
        }
        if (!acquired)
        {
            // 抢占失败可能恰好是前一请求已经写完完成态，再读一次状态可避免误报处理中
            try
            {
                record = idempotencyStore.read(stateKey);
            }
            catch (Exception e)
            {
                log.warn("抢占幂等状态失败后重读失败: stateKey={}", stateKey, e);
            }
            if (handleExistingRecord(record, requestHash, response))
            {
                return false;
            }
            renderProcessing(response);
            return false;
        }

        request.setAttribute(ATTR_STATE_KEY, stateKey);
        request.setAttribute(ATTR_LOCK_TOKEN, token);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex)
    {
        Object stateKey = request.getAttribute(ATTR_STATE_KEY);
        Object token = request.getAttribute(ATTR_LOCK_TOKEN);
        if (stateKey == null || token == null)
        {
            return;
        }
        try
        {
            idempotencyStore.releaseIfInProgress(String.valueOf(stateKey), String.valueOf(token));
        }
        catch (Exception e)
        {
            log.warn("释放幂等处理态失败（由租约兜底）: stateKey={}", stateKey, e);
        }
    }

    /**
     * 处理已存在的记录：命中回放或冲突/处理中时写出响应并返回 true；可继续抢占时返回 false。
     */
    private boolean handleExistingRecord(IdempotencyRecord record, String requestHash, HttpServletResponse response)
    {
        if (record == null)
        {
            return false;
        }
        if (isHashMismatch(record, requestHash))
        {
            renderConflict(response);
            return true;
        }
        if (record.isCompleted())
        {
            renderReplay(response, record);
            return true;
        }
        if (record.isInProgress() && record.lockedUntilEpochMs() > System.currentTimeMillis())
        {
            renderProcessing(response);
            return true;
        }
        return false;
    }

    private boolean isHashMismatch(IdempotencyRecord record, String requestHash)
    {
        return StringUtils.isNotEmpty(record.requestHash()) && !record.requestHash().equals(requestHash);
    }

    private void renderReplay(HttpServletResponse response, IdempotencyRecord record)
    {
        response.setHeader(REPLAY_HEADER, "true");
        if (StringUtils.isNotEmpty(record.responseJson()))
        {
            ServletUtils.renderString(response, record.responseJson());
            return;
        }
        AjaxResult replay = AjaxResult.success(
                record.responseSummary() == null ? "" : record.responseSummary());
        ServletUtils.renderString(response, jsonCodec.toJson(replay));
    }

    private void renderProcessing(HttpServletResponse response)
    {
        AjaxResult busy = AjaxResult.error(HttpStatus.CONFLICT, PROCESSING_MESSAGE);
        busy.put(AjaxResult.BIZ_CODE_TAG, BIZ_CODE_PROCESSING);
        ServletUtils.renderString(response, jsonCodec.toJson(busy));
    }

    private void renderConflict(HttpServletResponse response)
    {
        AjaxResult conflict = AjaxResult.error(HttpStatus.CONFLICT, MISMATCH_MESSAGE);
        conflict.put(AjaxResult.BIZ_CODE_TAG, BIZ_CODE_CONFLICT);
        ServletUtils.renderString(response, jsonCodec.toJson(conflict));
    }

    /**
     * 身份 = 写方法 + 路径 + 查询串 + 用户（登录失败时退化到匿名来源）+ 幂等键，统一摘要入键
     */
    private String buildIdentity(HttpServletRequest request, String idempotencyKey)
    {
        String method = StringUtils.trimToEmpty(request.getMethod()).toUpperCase(Locale.ROOT);
        String requestKey = method + ":" + request.getRequestURI() + "?" + StringUtils.trimToEmpty(request.getQueryString());
        return requestKey + "\n" + resolvePrincipal(request) + "\n" + idempotencyKey;
    }

    private String buildRequestHash(HttpServletRequest request)
    {
        String method = StringUtils.trimToEmpty(request.getMethod()).toUpperCase(Locale.ROOT);
        String query = StringUtils.trimToEmpty(request.getQueryString());
        String body = resolveBodyFingerprint(request);
        return CacheKeyUtils.digest(method + "\n" + request.getRequestURI() + "\n" + query + "\n" + body);
    }

    private String resolveBodyFingerprint(HttpServletRequest request)
    {
        if (request instanceof RepeatedlyRequestWrapper)
        {
            try (InputStream input = request.getInputStream())
            {
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            catch (Exception e)
            {
                log.debug("读取幂等请求体摘要失败，按空请求体处理", e);
                return "";
            }
        }
        String contentType = StringUtils.trimToEmpty(request.getContentType()).toLowerCase(Locale.ROOT);
        if (contentType.startsWith("application/x-www-form-urlencoded"))
        {
            Map<String, String> params = new TreeMap<>();
            for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet())
            {
                String[] values = entry.getValue();
                params.put(entry.getKey(), values == null ? "" : String.join(",", values));
            }
            return params.toString();
        }
        return "";
    }

    private String deriveBizType(HttpServletRequest request)
    {
        List<String> tokens = new ArrayList<>();
        for (String segment : StringUtils.trimToEmpty(request.getRequestURI()).split("/"))
        {
            if (StringUtils.isEmpty(segment) || segment.chars().allMatch(Character::isDigit))
            {
                continue;
            }
            tokens.add(segment.replaceAll("[^A-Za-z0-9]+", "_").toUpperCase(Locale.ROOT));
        }
        String bizType = tokens.isEmpty()
                ? StringUtils.trimToEmpty(request.getMethod()).toUpperCase(Locale.ROOT)
                : String.join("_", tokens);
        return bizType.length() > 32 ? bizType.substring(0, 32) : bizType;
    }

    private long deriveBizId(HttpServletRequest request)
    {
        long bizId = 0L;
        for (String segment : StringUtils.trimToEmpty(request.getRequestURI()).split("/"))
        {
            if (StringUtils.isEmpty(segment) || !segment.chars().allMatch(Character::isDigit))
            {
                continue;
            }
            try
            {
                bizId = Long.parseLong(segment);
            }
            catch (NumberFormatException ignored)
            {
                // 超出 long 范围的路径段不能作为业务主键
            }
        }
        return bizId;
    }

    private long resolveUserId()
    {
        try
        {
            Long userId = SecurityUtils.getUserId();
            return userId == null ? 0L : userId;
        }
        catch (Exception ignored)
        {
            return 0L;
        }
    }

    private String resolvePrincipal(HttpServletRequest request)
    {
        try
        {
            Long userId = SecurityUtils.getUserId();
            if (userId != null)
            {
                return "uid:" + userId;
            }
        }
        catch (Exception ignored)
        {
            // 未登录/认证上下文不可用时退化到来源地址，仍保证同请求同键可回放
        }
        return "anon:" + StringUtils.trimToEmpty(request.getRemoteAddr());
    }
}
