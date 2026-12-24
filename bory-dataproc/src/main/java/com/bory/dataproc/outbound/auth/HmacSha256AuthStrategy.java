package com.bory.dataproc.outbound.auth;

import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.SigningContext;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;

/**
 * HMAC-SHA256 签名策略（P-05 补齐件：参考实现只在文档里点名，代码里根本没有）。
 *
 * <p>签名基准是「实际要发出的字节」的 sha256，而不是 body 的 toString：
 * 这是全部签名问题的根因。规范串固定为
 * <pre>METHOD \n path?query \n sha256(body) \n timestamp \n credentialKey</pre>
 * 时间戳同时以 {@code X-Outbound-Timestamp} 发出，对端可据此判重放窗口。
 *
 * <p>没有凭据时抛异常（fail-closed）而不是裸发 —— 裸发的后果是对端 401，
 * 然后被当成对端故障重试到死信。
 *
 * @author bory
 */
public class HmacSha256AuthStrategy implements ApiAuthStrategy
{
    public static final String TYPE = "HMAC_SHA256";

    private static final String HEADER_SIGNATURE = "X-Outbound-Signature";
    private static final String HEADER_TIMESTAMP = "X-Outbound-Timestamp";
    private static final String HEADER_CREDENTIAL = "X-Outbound-Credential";
    private static final String ALGORITHM = "HmacSHA256";

    private final CredentialResolver credentialResolver;
    private final Base64.Encoder encoder = Base64.getEncoder();

    public HmacSha256AuthStrategy(CredentialResolver credentialResolver)
    {
        this.credentialResolver = credentialResolver;
    }

    @Override
    public String type()
    {
        return TYPE;
    }

    @Override
    public void apply(SigningContext ctx, AuthContext auth)
    {
        if (credentialResolver == null)
        {
            throw new IllegalStateException("未配置 CredentialResolver，无法执行 " + TYPE + " 签名");
        }
        String secret = credentialResolver.resolve(auth.tenantId(), auth.credentialKey());
        if (secret == null || secret.isBlank())
        {
            throw new IllegalStateException("凭据不存在: " + auth.credentialKey());
        }
        long ts = System.currentTimeMillis();
        String canonical = canonicalString(ctx, ts, auth.credentialKey());
        ctx.headers().put(HEADER_TIMESTAMP, String.valueOf(ts));
        ctx.headers().put(HEADER_CREDENTIAL, auth.credentialKey() == null ? "" : auth.credentialKey());
        ctx.headers().put(HEADER_SIGNATURE, sign(secret, canonical));
    }

    /** 规范串：字段顺序与分隔符一旦定下就不能改，改一次全部对端验签失败 */
    static String canonicalString(SigningContext ctx, long timestamp, String credentialKey)
    {
        String bodySha = ctx.bodyBytes() == null ? CanonicalJson.sha256Hex(new byte[0])
                : CanonicalJson.sha256Hex(ctx.bodyBytes());
        String pathQuery = ctx.uri() == null ? "/" : (ctx.uri().getRawPath() == null || ctx.uri().getRawPath().isEmpty()
                ? "/" : ctx.uri().getRawPath());
        if (ctx.uri() != null && ctx.uri().getRawQuery() != null && !ctx.uri().getRawQuery().isEmpty())
        {
            pathQuery = pathQuery + "?" + ctx.uri().getRawQuery();
        }
        return String.join("\n", ctx.method(), pathQuery, bodySha, String.valueOf(timestamp),
                credentialKey == null ? "" : credentialKey);
    }

    static String sign(String secret, String canonical)
    {
        try
        {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        }
        catch (Exception e)
        {
            throw new IllegalStateException("HMAC-SHA256 不可用", e);
        }
    }

    /** 供对端联调自证：给出签名串而不是密钥 */
    public String describe(SigningContext ctx, long timestamp, String credentialKey)
    {
        return canonicalString(ctx, timestamp, credentialKey);
    }

    /** 预留：对端要求 Base64 形态时用它，当前默认发 hex（与 docs 的错误码表一致） */
    public String encodeBase64(String signatureHex)
    {
        return encoder.encodeToString(HexFormat.of().parseHex(signatureHex));
    }
}
