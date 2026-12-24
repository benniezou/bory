package com.bory.wecom.service;

import java.net.URI;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutcomeClassifier;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.config.WecomProperties;

/**
 * 企业微信 errcode → {@link OutboundOutcome} 分类器。
 *
 * <p>企业微信接口几乎总是返回 HTTP 200，真实成败在 JSON 的 {@code errcode} 中。
 * 本分类器只处理企业微信目标或 WECOM 鉴权策略的结果，其它外呼返回 {@code null} 不插手；
 * 失败判定严格只看 {@code errcode} 是否存在且非 0，不依赖 {@code errmsg}。
 *
 * @author bory
 */
@Component
public class WecomOutcomeClassifier implements OutcomeClassifier
{
    private static final Set<Integer> TOKEN_INVALID = Set.of(40014, 42001);
    private static final Set<Integer> CONFIG_ERRORS = Set.of(40001, 40013, 40056, 60020);

    private final CanonicalJson json;
    private final WecomProperties props;

    public WecomOutcomeClassifier(CanonicalJson json, WecomProperties props)
    {
        this.json = json;
        this.props = props;
    }

    @Override
    public OutboundResult classify(OutboundResult raw, String authType, String url)
    {
        if (!isWecomTarget(authType, url) || raw.body() == null || raw.body().isBlank())
        {
            return null;
        }
        Map<String, Object> body;
        try
        {
            body = json.toObjectMap(raw.body());
        }
        catch (RuntimeException e)
        {
            return null;
        }
        if (body == null || !(body.get("errcode") instanceof Number code))
        {
            return null;
        }
        int errcode = code.intValue();
        if (errcode == 0)
        {
            return null;
        }
        OutboundOutcome outcome = outcomeOf(errcode);
        // errmsg 会变动且可能含 hint 内部信息，回执只留稳定错误码与固定文案
        String message = switch (outcome)
        {
            case WECOM_TOKEN_INVALID -> "企业微信 access_token 失效，需刷新后重试";
            case WECOM_RATE_LIMITED -> "企业微信接口频率超限，进入退避队列";
            case WECOM_BUSY -> "企业微信系统繁忙";
            default -> CONFIG_ERRORS.contains(errcode)
                    ? "企业微信配置/可信 IP 错误" : "企业微信业务调用失败";
        };
        return new OutboundResult(false, outcome, raw.statusCode(), raw.headers(), raw.body(),
                raw.responseBytes(), raw.truncated(), raw.costMillis(),
                "WECOM_" + errcode, message);
    }

    private static OutboundOutcome outcomeOf(int errcode)
    {
        if (TOKEN_INVALID.contains(errcode))
        {
            return OutboundOutcome.WECOM_TOKEN_INVALID;
        }
        if (errcode == 45009)
        {
            return OutboundOutcome.WECOM_RATE_LIMITED;
        }
        if (errcode == -1)
        {
            return OutboundOutcome.WECOM_BUSY;
        }
        return OutboundOutcome.HTTP_ERROR;
    }

    private boolean isWecomTarget(String authType, String url)
    {
        if (authType != null && WecomAccessTokenAuthStrategy.TYPE.equalsIgnoreCase(authType.trim()))
        {
            return true;
        }
        if (url == null || url.isBlank())
        {
            return false;
        }
        try
        {
            String host = URI.create(props.getBaseUrl()).getHost();
            return host != null && host.equalsIgnoreCase(URI.create(url).getHost());
        }
        catch (RuntimeException e)
        {
            return false;
        }
    }
}
