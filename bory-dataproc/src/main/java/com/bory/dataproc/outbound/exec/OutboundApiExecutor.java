package com.bory.dataproc.outbound.exec;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator.TargetRejectedException;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator.ValidatedTarget;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.io.CloseMode;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.http.io.support.ClassicRequestBuilder;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 动态外呼执行引擎（一次干净的执行：校验 → 组装 → 发送 → 有界读取 → 归类结局）。
 *
 * <p>这里保留参考实现修掉的四个 P0，并说明迁入本仓后的实现差异：
 * <ol>
 *   <li><b>超时</b>：用 HttpClient5 的 <b>per-request</b> {@code RequestConfig.responseTimeout}
 *       （语义与 JDK 的 {@code HttpRequest.timeout} 一致：到点没等到响应头即超时），
 *       预算先夹到 {@code [200ms, bory.outbound.http.read-ceiling]}。body 阶段的停滞另由
 *       {@code ConnectionConfig.socketTimeout}（= read-ceiling）与本类的分块 deadline 双重兜。
 *       同样<b>不能</b>用 {@code CompletableFuture.orTimeout} —— 那只结束 Future，
 *       socket 还在读，舱壁许可会被提前释放。</li>
 *   <li><b>URI 编码</b>：查询参数逐个按 RFC 3986 百分号编码（空格编成 {@code %20} 而不是 {@code +}），
 *       数组值逐个展开。{@code URI.create(拼接串)} 那种「已经编码好了」的写法，
 *       参数里一个空格就抛 IllegalArgumentException。</li>
 *   <li><b>Header 白名单</b>：引擎内再拦一次。入口层拦过，但工作流节点、规则引擎动作
 *       可以绕过入口直达这里。Authorization / Cookie 一律不收，凭据只能由策略注入。</li>
 *   <li><b>响应上限</b>：响应体按流处理 + 分块读到 {@code max+1} 字节即停，先看 Content-Length 预判。
 *       {@code ofByteArray()} 那种「整包缓冲」等于让对端决定 JVM 要占多少内存。
 *       半途收手（判定超限或读超时）时必须先把 entity 从响应上摘掉：handler 一返回
 *       HttpClient5 就无条件 {@code EntityUtils.consume}，而 {@code ContentLengthInputStream.close()}
 *       要读到 EOF 才算关 —— 不摘就等于让对端决定这条连接还要陪跑多久。</li>
 * </ol>
 *
 * <p><b>P-01 的钉扎（换传输层的原因）</b>：{@link #pinnedHost} 把 {@code UrlSecurityValidator}
 * 校验过的那个 {@link InetAddress} 直接写进 {@link HttpHost}，HttpClient5 在建连时看到
 * 目标自带地址就不再查解析器（{@code DefaultHttpClientConnectionOperator.connect} 的
 * {@code host.getAddress() != null} 分支），所以「校验用的 IP」与「真正 connect 的 IP」
 * 是同一个对象，DNS 重绑定没有窗口。{@link PinnedAddressResolver} 再把「没带地址」这种情况
 * 判死，避免将来改动悄悄退回系统解析。主机名仍用于 {@code Host} 头、证书校验与 SNI，
 * 因此 HTTPS 的域名一致性没有被 IP 字面量替换掉。
 *
 * <p><b>残余限制</b>（不要误以为已解决）：① 一域名多 A 记录时只用第一条，不做逐地址重试；
 * ② 连接池按「scheme+host+port」复用，同主机先后两次校验命中不同地址时，第二次可能沿用
 * 第一次那条已放行的 socket（两个地址都过了 deny 判定，不构成 SSRF 绕过，但不是「本次校验的地址」）；
 * ③ 校验只覆盖出口侧，对端返回的内容仍然不可信。真正兜住 DNS 重绑定还需要出口网络策略
 * （网关出向只允许公网 80/443），那条不依赖应用代码正确性，建议叠加。
 *
 * @author bory
 */
public class OutboundApiExecutor implements AutoCloseable
{
    private static final Logger log = LoggerFactory.getLogger(OutboundApiExecutor.class);

    /** hop-by-hop 头不得透传（请求与响应两侧都剥） */
    private static final Set<String> HOP_BY_HOP = Set.of(
            "connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
            "te", "trailer", "transfer-encoding", "upgrade");

    /** 允许调用方设置的请求头；业务自定义头走 x-outbound- 前缀 */
    public static final Set<String> DEFAULT_ALLOWED_REQUEST_HEADERS = Set.of(
            "accept", "accept-language", "content-type", "user-agent",
            "x-request-id", "x-correlation-id", "idempotency-key", "x-idempotency-key");

    private static final String CUSTOM_HEADER_PREFIX = "x-outbound-";

    /** 单次超时的硬下限：比这更小等于给对端一个必然失败的预算 */
    private static final int MIN_TIMEOUT_MS = 200;

    /** 有界读取的分块大小 */
    private static final int READ_CHUNK = 16 * 1024;

    private static final int MAX_HEADER_VALUE_LENGTH = 1024;

    /**
     * 请求增强 SPI（HMAC 签名、追加 trace 头等）。
     *
     * <p>注入点在 Header 白名单之后，所以注入的头不会被白名单丢掉；
     * 类型未注册的请求必须抛异常（fail-closed），不能「跳过鉴权继续发」。
     */
    public interface RequestDecorator
    {
        void decorate(SigningContext ctx);
    }

    /**
     * URI 定稿前的查询参数注入钩子。
     *
     * <p>与 {@link RequestDecorator} 分开：企业微信等平台要求 {@code ?access_token=...} 而不是
     * Header，而装饰器拿到的 URI 已经定稿。本钩子在目标地址校验之后、{@code buildUri} 之前执行，
     * 注入的参数只进查询串，不改变已校验的 host/port/SNI。
     */
    @FunctionalInterface
    public interface RequestPreparer
    {
        Map<String, Object> prepare(String authType, String credentialKey, String tenantId);
    }

    private final CloseableHttpClient client;
    private final OutboundProperties props;
    private final UrlSecurityValidator validator;
    private final CanonicalJson json;
    private final List<RequestDecorator> decorators;
    private final List<RequestPreparer> preparers;
    private final Set<String> allowedRequestHeaders;

    public OutboundApiExecutor(OutboundProperties props, UrlSecurityValidator validator, CanonicalJson json,
                               List<RequestDecorator> decorators)
    {
        this(props, validator, json, decorators, List.of(), DEFAULT_ALLOWED_REQUEST_HEADERS);
    }

    public OutboundApiExecutor(OutboundProperties props, UrlSecurityValidator validator, CanonicalJson json,
                               List<RequestDecorator> decorators, List<RequestPreparer> preparers)
    {
        this(props, validator, json, decorators, preparers, DEFAULT_ALLOWED_REQUEST_HEADERS);
    }

    public OutboundApiExecutor(OutboundProperties props, UrlSecurityValidator validator, CanonicalJson json,
                               List<RequestDecorator> decorators, List<RequestPreparer> preparers,
                               Set<String> allowedRequestHeaders)
    {
        this.props = props;
        this.validator = validator;
        this.json = json;
        this.decorators = decorators == null ? List.of() : List.copyOf(decorators);
        this.preparers = preparers == null ? List.of() : List.copyOf(preparers);
        this.allowedRequestHeaders = allowedRequestHeaders == null
                ? DEFAULT_ALLOWED_REQUEST_HEADERS : Set.copyOf(allowedRequestHeaders);
        // 执行器必须是单例：每次请求 new 一个客户端会把连接池切成碎片
        PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                // P-01：正常路径目标自带地址、根本不问解析器；这条给「忘了带地址」判死
                .setDnsResolver(PinnedAddressResolver.INSTANCE)
                .setDefaultConnectionConfig(ConnectionConfig.custom()
                        .setConnectTimeout(Timeout.ofMilliseconds(props.getHttp().getConnectTimeout().toMillis()))
                        // 响应头之后 body 停滞：SO 读超时给到 read-ceiling，再靠分块 deadline 提前收手
                        .setSocketTimeout(Timeout.ofMilliseconds(props.getHttp().getReadCeiling().toMillis()))
                        .build())
                // 池容量对齐舱壁额度，避免出现第二道没人知道的并发上限
                .setMaxConnTotal(props.getBulkhead().getGlobalPermits())
                .setMaxConnPerRoute(props.getBulkhead().getPerHostPermits())
                .build();
        this.client = HttpClientBuilder.create()
                .setConnectionManager(connectionManager)
                // 架构规范：动态目标禁止自动重定向（302 可绕过 SSRF 校验跳内网）
                .disableRedirectHandling()
                .disableCookieManagement()
                // 换传输层不顺带改报文：JDK 客户端既不发 Accept-Encoding 也不发 User-Agent
                .disableContentCompression()
                .disableDefaultUserAgent()
                // 重试由调度层按 attempt_no 记账，客户端层再自动重试等于对端被打两次
                .disableAutomaticRetries()
                .evictIdleConnections(TimeValue.ofSeconds(30))
                .build();
    }

    // ==========================================================================
    // 主流程
    // ==========================================================================
    public OutboundResult execute(OutboundRequest request)
    {
        long start = System.nanoTime();
        ValidatedTarget target;
        URI finalUri;
        Duration budget;
        try
        {
            target = validator.validate(request.url());
            finalUri = buildUri(target, prepareQuery(request));
            budget = clamp(request.timeout());
        }
        catch (TargetRejectedException e)
        {
            // 安全类拒绝：对外只给稳定错误码，不回传内网地址/host 细节
            log.warn("外呼目标被拒绝: code={} url={}", e.code(), maskUrl(request.url()));
            return OutboundResult.fail(OutboundOutcome.FORBIDDEN_TARGET, 403, e.code(),
                    "目标地址不被允许", elapsed(start));
        }
        catch (RuntimeException e)
        {
            // 鉴权参数注入失败必须 fail-closed：裸发会被对端 401 误判成故障重试到死信
            log.warn("鉴权查询参数注入失败: authType={}", request.authType(), e);
            return OutboundResult.fail(OutboundOutcome.UNKNOWN, 500, "AUTH_PREPARE_FAILED",
                    "鉴权参数注入失败", elapsed(start));
        }

        byte[] bodyBytes = null;
        Map<String, String> headers = new LinkedHashMap<>();
        try
        {
            copyAllowedHeaders(request.headers(), headers);
            if (request.hasBody() && supportsBody(request.method()))
            {
                bodyBytes = json.toBytes(request.body());
                long max = props.getHttp().getMaxRequestBodyBytes().toBytes();
                if (bodyBytes.length > max)
                {
                    return OutboundResult.fail(OutboundOutcome.TOO_LARGE, 413, "PAYLOAD_TOO_LARGE",
                            "请求体超过上限 " + max + " 字节", elapsed(start));
                }
                headers.putIfAbsent("Content-Type",
                        request.body() instanceof String ? "text/plain;charset=UTF-8" : "application/json");
            }
            for (RequestDecorator d : decorators)
            {
                d.decorate(new SigningContext(request.method(), finalUri, headers, bodyBytes,
                        headers.get("Content-Type"), request.tenantId(), request.authType(),
                        request.credentialKey()));
            }

            HttpHost pinned = pinnedHost(target, finalUri);
            ClassicHttpRequest httpRequest = ClassicRequestBuilder.create(request.method())
                    .setUri(requestTarget(finalUri))
                    .build();
            headers.forEach((k, v) -> {
                if (v != null && !v.isBlank())
                {
                    httpRequest.addHeader(k, v);
                }
            });
            if (bodyBytes != null)
            {
                // ContentType 传 null：Content-Type 由白名单里那一条给出，避免两条同名头
                httpRequest.setEntity(new ByteArrayEntity(bodyBytes, (ContentType) null));
            }
            HttpClientContext context = HttpClientContext.create();
            context.setRequestConfig(RequestConfig.custom()
                    // 到点没等到响应头即超时，与原先 per-request HttpRequest.timeout 同一口径
                    .setResponseTimeout(Timeout.ofMilliseconds(budget.toMillis()))
                    .setConnectTimeout(Timeout.ofMilliseconds(props.getHttp().getConnectTimeout().toMillis()))
                    // 池满时的排队上限与建连同一口径，超过就按舱壁拒绝回执
                    .setConnectionRequestTimeout(Timeout.ofMilliseconds(props.getHttp().getConnectTimeout().toMillis()))
                    .setRedirectsEnabled(false)
                    .build());

            // 响应体是流，只能在 handler 里读；声明超限的直接收手，不整包缓冲
            return client.execute(pinned, httpRequest, context, response -> readResponse(response, start, budget));
        }
        catch (TargetRejectedException e)
        {
            return OutboundResult.fail(OutboundOutcome.FORBIDDEN_TARGET, 403, e.code(), "目标地址不被允许", elapsed(start));
        }
        catch (Exception e)
        {
            return classifyFailure(e, start, request);
        }
    }

    // ==========================================================================
    // 地址钉扎（P-01）
    // ==========================================================================

    /**
     * 把校验阶段解析到的地址写进目标主机。
     *
     * <p>HttpClient5 见到 {@code HttpHost.getAddress() != null} 就直接连这个地址，不会再问
     * {@code DnsResolver}（{@code DefaultHttpClientConnectionOperator.connect}），于是
     * 「校验用的 IP」与「建连用的 IP」是同一个对象，两次解析之间的重绑定窗口不存在。
     * 主机名保留给 {@code Host} 头、证书校验与 SNI，HTTPS 的域名一致性不受影响。
     */
    static HttpHost pinnedHost(ValidatedTarget target, URI finalUri)
    {
        List<InetAddress> resolved = target.resolvedAddresses();
        if (resolved == null || resolved.isEmpty())
        {
            // 没有已校验地址就没有「钉扎」可言，宁可拒发也不能回落到系统解析
            throw new TargetRejectedException("ADDRESS_MISSING", "目标没有可用的已校验地址");
        }
        return new HttpHost(finalUri.getScheme(), resolved.get(0), target.host(), target.port());
    }

    /** 请求行只要 path?query：给绝对 URI 会让路由从 URI 重算目标，钉扎的地址就丢了 */
    static String requestTarget(URI finalUri)
    {
        String path = finalUri.getRawPath();
        StringBuilder sb = new StringBuilder(path == null || path.isEmpty() ? "/" : path);
        if (finalUri.getRawQuery() != null && !finalUri.getRawQuery().isEmpty())
        {
            sb.append('?').append(finalUri.getRawQuery());
        }
        if (finalUri.getRawFragment() != null)
        {
            sb.append('#').append(finalUri.getRawFragment());
        }
        return sb.toString();
    }

    // ==========================================================================
    // URI 构建（P0-2）
    // ==========================================================================
    /** 目标已校验，合成查询参数（调用方参数 + 鉴权策略注入参数）后再编码 URI */
    private Map<String, Object> prepareQuery(OutboundRequest request)
    {
        if (preparers.isEmpty())
        {
            return request.queryParams();
        }
        Map<String, Object> merged = new LinkedHashMap<>(request.queryParams());
        for (RequestPreparer p : preparers)
        {
            Map<String, Object> extra = p.prepare(request.authType(), request.credentialKey(), request.tenantId());
            if (extra != null)
            {
                merged.putAll(extra);
            }
        }
        return merged;
    }

    static URI buildUri(ValidatedTarget target, Map<String, Object> queryParams)
    {
        String host = target.host();
        if (host.indexOf(':') >= 0 && !(host.startsWith("[") && host.endsWith("]")))
        {
            // IPv6 字面量必须带方括号，否则 URI.create 解析失败/把地址段当端口
            host = "[" + host + "]";
        }
        StringBuilder sb = new StringBuilder(target.uri().getScheme()).append("://").append(host);
        if (target.port() != 80 && target.port() != 443)
        {
            sb.append(':').append(target.port());
        }
        String path = target.uri().getRawPath();
        sb.append(path == null || path.isEmpty() ? "/" : path);
        List<String> pairs = new ArrayList<>();
        String existing = target.uri().getRawQuery();
        if (existing != null && !existing.isBlank())
        {
            pairs.add(existing);
        }
        if (queryParams != null)
        {
            queryParams.forEach((key, value) -> {
                if (value instanceof Iterable<?> list)
                {
                    // 数组参数逐个展开：整体 toString 会变成 "[a, b]" 这种对端解不出的东西
                    for (Object item : list)
                    {
                        if (item != null)
                        {
                            pairs.add(encode(key) + "=" + encode(String.valueOf(item)));
                        }
                    }
                }
                else if (value != null)
                {
                    pairs.add(encode(key) + "=" + encode(String.valueOf(value)));
                }
            });
        }
        if (!pairs.isEmpty())
        {
            sb.append('?').append(String.join("&", pairs));
        }
        return URI.create(sb.toString());
    }

    /** RFC 3986 百分号编码：URLEncoder 把空格编成 +（表单语义），这里统一成 %20 */
    private static String encode(String raw)
    {
        return URLEncoder.encode(raw, StandardCharsets.UTF_8).replace("+", "%20");
    }

    // ==========================================================================
    // Header 白名单（P0-3）
    // ==========================================================================
    private void copyAllowedHeaders(Map<String, String> source, Map<String, String> target)
    {
        if (source == null)
        {
            return;
        }
        source.forEach((name, value) -> {
            if (name == null || value == null)
            {
                return;
            }
            String lower = name.trim().toLowerCase(Locale.ROOT);
            if (HOP_BY_HOP.contains(lower))
            {
                return;
            }
            boolean allowed = allowedRequestHeaders.contains(lower) || lower.startsWith(CUSTOM_HEADER_PREFIX);
            if (!allowed)
            {
                // Authorization / Cookie / Host / Content-Length 一律不接收：凭据必须走
                // credential_key 由服务端注入，否则会进任务表与审计日志
                log.debug("header dropped by allowlist: {}", lower);
                return;
            }
            if (value.length() > MAX_HEADER_VALUE_LENGTH
                    || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0)
            {
                // CRLF 注入与超大头部（慢攻击）都在这里挡
                return;
            }
            target.put(name.trim(), value);
        });
    }

    // ==========================================================================
    // 响应读取（有界 + charset + 多值头）
    // ==========================================================================
    private OutboundResult readResponse(ClassicHttpResponse response, long start, Duration budget) throws IOException
    {
        int status = response.getCode();
        Map<String, List<String>> rawHeaders = headerMap(response.getHeaders());
        long declaredLength = firstValueAsLong(rawHeaders, "Content-Length");
        int max = (int) Math.max(1L, props.getHttp().getMaxResponseBytes().toBytes());

        boolean truncated;
        byte[] bytes;
        HttpEntity entity = response.getEntity();
        InputStream in = entity == null ? null : entity.getContent();
        boolean consumed = false;
        try
        {
            if (declaredLength > max)
            {
                // 对端已经声明了一个 1GB 的流，没必要真读
                bytes = new byte[0];
                truncated = true;
            }
            else
            {
                ReadResult r = in == null ? new ReadResult(new byte[0], false, false)
                        : readCapped(in, max + 1, deadlineAfter(start, budget));
                consumed = !r.exceeds && !r.timedOut;
                bytes = r.exceeds ? java.util.Arrays.copyOf(r.bytes, max) : r.bytes;
                truncated = r.exceeds || r.timedOut;
                if (r.timedOut)
                {
                    return OutboundResult.fail(OutboundOutcome.TIMEOUT, 504, "UPSTREAM_TIMEOUT",
                            "响应体读取超时", elapsed(start));
                }
            }
        }
        finally
        {
            if (in != null)
            {
                if (consumed)
                {
                    in.close();
                }
                else
                {
                    // 半途收手时必须把 entity 从响应上摘掉：handler 一返回 HC5 就无条件
                    // EntityUtils.consume，而 ContentLengthInputStream.close() 是「读到 EOF 才算关」
                    // （实测声明 3MB 就真收 3MB，耗时随对端滴速走）。留着它，判定超限的请求
                    // 反而占着池许可陪对端跑完，舱壁额度白被吃掉一格。
                    response.setEntity(null);
                }
            }
        }

        String body = bytes.length == 0 ? null : new String(bytes, resolveCharset(rawHeaders));
        Map<String, String> headerMap = flattenHeaders(rawHeaders);
        long cost = elapsed(start);
        OutboundOutcome outcome = mapOutcome(status, truncated);

        if (outcome == OutboundOutcome.OK)
        {
            return new OutboundResult(true, OutboundOutcome.OK, status, headerMap, body,
                    bytes.length, false, cost, null, null);
        }
        if (status >= 300 && status < 400)
        {
            // 不跟随，但要把重定向目标判一遍：302 → 内网 是 SSRF 最常见的绕法
            String location = firstValue(rawHeaders, "Location");
            String errorCode = redirectErrorCode(location);
            log.warn("外呼返回重定向未跟随: status={} location={} code={}", status, maskUrl(location), errorCode);
            return new OutboundResult(false, OutboundOutcome.REDIRECT_NOT_FOLLOWED, status, headerMap, body,
                    bytes.length, truncated, cost, errorCode, "目标返回重定向，动态外呼不跟随");
        }
        return new OutboundResult(false, outcome, status, headerMap, body, bytes.length,
                truncated, cost, outcome.name(), "upstream status " + status);
    }

    /** 重定向落点如果直接是保留地址，回执要能区分「对端想把我引到内网」 */
    private String redirectErrorCode(String location)
    {
        if (location == null || location.isBlank())
        {
            return "REDIRECT_NOT_FOLLOWED";
        }
        try
        {
            String host = URI.create(location).getHost();
            if (host == null)
            {
                return "REDIRECT_NOT_FOLLOWED";
            }
            for (var addr : java.net.InetAddress.getAllByName(host))
            {
                if (validator.isBlockedAddress(addr))
                {
                    return "REDIRECT_TARGET_BLOCKED";
                }
            }
        }
        catch (Exception e)
        {
            return "REDIRECT_NOT_FOLLOWED";
        }
        return "REDIRECT_NOT_FOLLOWED";
    }

    /** 有界读取：块与块之间检查 deadline，超了就带着已读字节返回（不再往下缓冲） */
    private static ReadResult readCapped(InputStream in, int cap, long deadlineNanos) throws IOException
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(cap, READ_CHUNK * 4));
        byte[] chunk = new byte[READ_CHUNK];
        boolean timedOut = false;
        while (out.size() < cap)
        {
            if (deadlineNanos > 0 && System.nanoTime() > deadlineNanos)
            {
                timedOut = true;
                break;
            }
            int n = in.read(chunk, 0, Math.min(chunk.length, cap - out.size()));
            if (n < 0)
            {
                break;
            }
            out.write(chunk, 0, n);
        }
        byte[] all = out.toByteArray();
        // 读满 cap 说明还有剩余（cap 由调用方给的是 max+1）
        return new ReadResult(all, all.length >= cap, timedOut);
    }

    private record ReadResult(byte[] bytes, boolean exceeds, boolean timedOut) {}

    private long deadlineAfter(long startNanos, Duration budget)
    {
        return startNanos + budget.toNanos();
    }

    private static OutboundOutcome mapOutcome(int status, boolean truncated)
    {
        if (status >= 200 && status < 300)
        {
            return truncated ? OutboundOutcome.RESPONSE_TRUNCATED : OutboundOutcome.OK;
        }
        if (status >= 300 && status < 400)
        {
            return OutboundOutcome.REDIRECT_NOT_FOLLOWED;
        }
        if (status == 408)
        {
            return OutboundOutcome.HTTP_408;
        }
        if (status == 429)
        {
            return OutboundOutcome.HTTP_429;
        }
        if (status >= 500)
        {
            return OutboundOutcome.HTTP_5XX;
        }
        return OutboundOutcome.HTTP_ERROR;
    }

    private static Charset resolveCharset(Map<String, List<String>> headers)
    {
        String ct = firstValue(headers, "Content-Type");
        if (ct != null)
        {
            int idx = ct.toLowerCase(Locale.ROOT).indexOf("charset=");
            if (idx >= 0)
            {
                String name = ct.substring(idx + "charset=".length()).trim();
                int cut = name.indexOf(';');
                if (cut > 0)
                {
                    name = name.substring(0, cut).trim();
                }
                name = name.replace("\"", "").replace("'", "");
                try
                {
                    return Charset.forName(name);
                }
                catch (Exception ignored)
                {
                    return StandardCharsets.UTF_8;
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    /** HttpClient5 给的是 {@code Header[]}，这里压成与原先一致的「名 -> 多值」表（保留原始大小写） */
    private static Map<String, List<String>> headerMap(Header[] headers)
    {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Header h : headers)
        {
            if (h == null)
            {
                continue;
            }
            out.computeIfAbsent(h.getName(), k -> new ArrayList<>()).add(h.getValue());
        }
        return out;
    }

    private static long firstValueAsLong(Map<String, List<String>> headers, String name)
    {
        String raw = firstValue(headers, name);
        if (raw == null)
        {
            return -1L;
        }
        try
        {
            return Long.parseLong(raw.trim());
        }
        catch (NumberFormatException e)
        {
            return -1L;
        }
    }

    private static String firstValue(Map<String, List<String>> headers, String name)
    {
        for (Map.Entry<String, List<String>> e : headers.entrySet())
        {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)
                    && e.getValue() != null && !e.getValue().isEmpty())
            {
                return e.getValue().get(0);
            }
        }
        return null;
    }

    /** 多值头压成逗号串（Set-Cookie 这类是「可接受的降级」，需要严格多值时读原始响应头） */
    private static Map<String, String> flattenHeaders(Map<String, List<String>> headers)
    {
        Map<String, String> out = new LinkedHashMap<>();
        headers.forEach((name, values) -> {
            String lower = name.toLowerCase(Locale.ROOT);
            if (HOP_BY_HOP.contains(lower) || values == null)
            {
                return;
            }
            out.put(name, String.join(",", values));
        });
        return out;
    }

    // ==========================================================================
    // 异常分类：兜底一律脱敏，堆栈只进日志
    // ==========================================================================
    private OutboundResult classifyFailure(Exception e, long start, OutboundRequest request)
    {
        Throwable cause = unwrap(e);
        // ConnectTimeoutException 继承 SocketTimeoutException，与原先 JDK 的 HttpConnectTimeoutException 同归类
        if (cause instanceof java.net.SocketTimeoutException)
        {
            return OutboundResult.fail(OutboundOutcome.TIMEOUT, 504, "UPSTREAM_TIMEOUT", "上游超时", elapsed(start));
        }
        if (cause instanceof org.apache.hc.core5.http.ConnectionRequestTimeoutException)
        {
            // 池满排队超时：与舱壁打满同义，本地挤压不该记对端失败
            return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 429, "CONNECT_POOL_EXHAUSTED",
                    "本地连接资源不足", elapsed(start));
        }
        if (cause instanceof UnknownHostException)
        {
            // 目标没带已校验地址才会走到这里（PinnedAddressResolver），不等于「对端域名有问题」
            return OutboundResult.fail(OutboundOutcome.DNS_BLOCKED, 502, "DNS_FAILED", "域名解析失败", elapsed(start));
        }
        if (cause instanceof ConnectException)
        {
            return OutboundResult.fail(OutboundOutcome.CONNECT_FAILED, 502, "CONNECT_FAILED", "连接失败", elapsed(start));
        }
        if (cause instanceof org.apache.hc.core5.http.RequestNotExecutedException)
        {
            // 报文没发出去就断了，重试不会让对端多收一次
            return OutboundResult.fail(OutboundOutcome.CONNECT_FAILED, 502, "CONNECT_CLOSED",
                    "连接在发送前被关闭", elapsed(start));
        }
        if (cause instanceof java.io.InterruptedIOException)
        {
            Thread.currentThread().interrupt();
            return OutboundResult.fail(OutboundOutcome.INTERRUPTED, 503, "INTERRUPTED", "调用被中断", elapsed(start));
        }
        if (cause instanceof java.security.cert.CertificateException || cause instanceof javax.net.ssl.SSLException)
        {
            return OutboundResult.fail(OutboundOutcome.CONNECT_FAILED, 502, "TLS_FAILED", "TLS 握手失败", elapsed(start));
        }
        if (cause instanceof IOException && cause.getMessage() != null
                && cause.getMessage().toLowerCase(Locale.ROOT).contains("too many"))
        {
            return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 429, "CONNECT_POOL_EXHAUSTED",
                    "本地连接资源不足", elapsed(start));
        }
        log.error("外呼执行异常, url={}", maskUrl(request.url()), e);
        return OutboundResult.fail(OutboundOutcome.UNKNOWN, 500, "GATEWAY_ERROR", "网关内部错误", elapsed(start));
    }

    private static Throwable unwrap(Exception e)
    {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t
                && (t instanceof IOException || t instanceof RuntimeException))
        {
            t = t.getCause();
        }
        return t;
    }

    private Duration clamp(Duration requested)
    {
        Duration ceiling = props.getHttp().getReadCeiling();
        long ms = requested == null ? 10_000L : requested.toMillis();
        ms = Math.min(Math.max(ms, MIN_TIMEOUT_MS), Math.max(MIN_TIMEOUT_MS, ceiling.toMillis()));
        return Duration.ofMillis(ms);
    }

    /** 给调度层用的夹取口径：落库的 timeout_ms 也要在同一区间，否则 CHECK 约束直接报错 */
    public int clampTimeoutMillis(Duration requested)
    {
        return (int) clamp(requested).toMillis();
    }

    private static boolean supportsBody(String method)
    {
        return "POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method) || "DELETE".equals(method);
    }

    private static long elapsed(long startNanos)
    {
        return Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
    }

    /** 日志与回执都不带 query：query 里往往有业务主键与签名参数 */
    private static String maskUrl(String url)
    {
        if (url == null)
        {
            return null;
        }
        int q = url.indexOf('?');
        return q < 0 ? url : url.substring(0, q) + "?***";
    }

    @Override
    public void close()
    {
        // 客户端持有连接池，GRACEFUL 关闭会一并把池关掉（close() 那版要抛 IOException，这里不需要）
        client.close(CloseMode.GRACEFUL);
    }
}
