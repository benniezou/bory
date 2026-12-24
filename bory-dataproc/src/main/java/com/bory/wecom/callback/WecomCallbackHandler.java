package com.bory.wecom.callback;

import java.time.Duration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.wecom.config.WecomCallbackProperties;
import com.bory.wecom.config.WecomProperties;

/**
 * 企业微信入站回调门面：集中处理 IP 白名单、验签、防重放、AES 解密与被动回复加密。
 *
 * <p>只有 {@code bory.wecom.callback.enabled=true} 时注册，默认 fail-closed。
 * Token 与 EncodingAESKey 在每次请求瞬间经 {@link CredentialResolver} 解析，
 * 用完即弃，不写配置、不落库、不进日志；解析器缺失或返回空时直接拒绝。
 *
 * <p>审计日志只记录结果码与耗时，绝不记录密文、明文或密钥。
 *
 * @author bory
 */
@Component
@ConditionalOnProperty(prefix = "bory.wecom.callback", name = "enabled", havingValue = "true")
public class WecomCallbackHandler
{
    private static final Logger log = LoggerFactory.getLogger(WecomCallbackHandler.class);

    private final WecomProperties props;
    private final CredentialResolver credentialResolver;
    private final List<WecomCallbackListener> listeners;
    private final WecomCallbackReplayGuard replayGuard;
    private final WecomCallbackIpGuard ipGuard;

    @Autowired
    public WecomCallbackHandler(WecomProperties props,
                                ObjectProvider<CredentialResolver> credentialResolverProvider,
                                List<WecomCallbackListener> listeners)
    {
        this(props, credentialResolverProvider == null ? null : credentialResolverProvider.getIfAvailable(), listeners);
    }

    /** 直连构造：供单元测试与无 Spring 容器场景注入凭据解析器。 */
    public WecomCallbackHandler(WecomProperties props, CredentialResolver credentialResolver,
                                List<WecomCallbackListener> listeners)
    {
        this(props, credentialResolver, listeners, defaultReplayGuard(props.getCallback()),
                new WecomCallbackIpGuard(props.getCallback().getIpAllowlist()));
    }

    WecomCallbackHandler(WecomProperties props, CredentialResolver credentialResolver,
                         List<WecomCallbackListener> listeners, WecomCallbackReplayGuard replayGuard,
                         WecomCallbackIpGuard ipGuard)
    {
        this.props = props;
        this.credentialResolver = credentialResolver;
        this.listeners = listeners == null ? List.of() : List.copyOf(listeners);
        this.replayGuard = replayGuard;
        this.ipGuard = ipGuard;
    }

    private static WecomCallbackReplayGuard defaultReplayGuard(WecomCallbackProperties cfg)
    {
        return new WecomCallbackReplayGuard(cfg.getTimestampToleranceSeconds(),
                cfg.getMaxReplayEntries(), Duration.ofSeconds(cfg.getReplayWindowSeconds()));
    }

    /**
     * GET 验证 URL 有效性：验签 + 解密 echostr，1 秒内原样返回明文。
     *
     * <p>刻意不对 GET 做 nonce 去重：企微管理端保存配置时允许重复触发同一验证请求，
     * 且 echostr 由企微一次性生成，签名校验已保证来源与完整性。
     */
    public String verifyUrl(WecomCallbackRequest req)
    {
        long start = System.nanoTime();
        try
        {
            checkIp(req.remoteAddr());
            WecomCallbackCrypto crypto = crypto();
            String plain = crypto.verifyUrl(req.msgSignature(), req.timestamp(), req.nonce(), req.echostr());
            audit("VERIFY_URL", "OK", start);
            return plain;
        }
        catch (WecomCallbackException e)
        {
            audit("VERIFY_URL", e.code(), start);
            throw e;
        }
    }

    /**
     * POST 接收业务回调：IP 校验 → 验签 → 重放防护 → 提取密文 → 解密 → 分发给监听器。
     *
     * @return 被动回复密文 XML，或配置的默认响应体
     */
    public String handlePost(WecomCallbackRequest req)
    {
        long start = System.nanoTime();
        try
        {
            checkIp(req.remoteAddr());
            WecomCallbackProperties cfg = props.getCallback();
            if (req.body() != null && req.body().length() > cfg.getMaxBodyBytes())
            {
                throw new WecomCallbackException("BODY_TOO_LARGE", "回调请求体超出大小限制");
            }
            String encrypt = WecomCallbackEnvelope.extractEncrypt(req.body());
            WecomCallbackCrypto crypto = crypto();
            // 先验签再记录 nonce，避免未认证请求污染去重表
            crypto.verifySignature(req.msgSignature(), req.timestamp(), req.nonce(), encrypt);
            replayGuard.checkAndRecord(req.timestamp(), req.nonce());
            String plainXml = crypto.decryptEnvelope(encrypt);
            String reply = null;
            for (WecomCallbackListener listener : listeners)
            {
                try
                {
                    reply = listener.onMessage(plainXml, req.timestamp(), req.nonce());
                }
                catch (RuntimeException e)
                {
                    // 业务监听器异常不得让企微反复重投整个回调；记录后继续
                    log.error("企业微信回调监听器执行失败: type={}", listener.getClass().getSimpleName(), e);
                }
                if (reply != null && !reply.isBlank())
                {
                    break;
                }
            }
            audit("POST", "OK", start);
            return reply == null || reply.isBlank()
                    ? cfg.getDefaultReply()
                    : crypto.encryptReply(reply, req.timestamp(), req.nonce());
        }
        catch (WecomCallbackException e)
        {
            audit("POST", e.code(), start);
            throw e;
        }
    }

    private void checkIp(String remoteAddr)
    {
        if (!ipGuard.allows(remoteAddr))
        {
            throw new WecomCallbackException("IP_NOT_ALLOWED", "回调来源 IP 不在白名单内");
        }
    }

    private WecomCallbackCrypto crypto()
    {
        WecomCallbackProperties cfg = props.getCallback();
        if (credentialResolver == null)
        {
            throw new WecomCallbackException("MISSING_CREDENTIAL_RESOLVER", "未配置回调凭据解析器");
        }
        String token = credentialResolver.resolve(props.getTenantId(), cfg.getTokenCredentialKey());
        String aesKey = credentialResolver.resolve(props.getTenantId(), cfg.getEncodingAesKeyCredentialKey());
        if (token == null || token.isEmpty() || aesKey == null || aesKey.isEmpty())
        {
            throw new WecomCallbackException("MISSING_CREDENTIAL", "未配置回调 Token 或 EncodingAESKey");
        }
        String receiveId = cfg.getReceiveId() == null || cfg.getReceiveId().isEmpty()
                ? props.getCorpId() : cfg.getReceiveId();
        return new WecomCallbackCrypto(token, aesKey, receiveId);
    }

    private static void audit(String kind, String code, long startNanos)
    {
        long costMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
        if ("OK".equals(code))
        {
            log.info("企业微信回调处理完成: kind={} code={} costMs={}", kind, code, costMs);
        }
        else
        {
            log.warn("企业微信回调拒绝: kind={} code={} costMs={}", kind, code, costMs);
        }
    }
}
