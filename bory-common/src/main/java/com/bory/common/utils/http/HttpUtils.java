package com.bory.common.utils.http;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.OutputStreamWriter;
import java.net.URLEncoder;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.bory.common.constant.Constants;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import org.springframework.http.MediaType;

/**
 * 通用http发送方法
 * 
 * @author bory
 */
public class HttpUtils
{
    private static final Logger log = LoggerFactory.getLogger(HttpUtils.class);

    /** 连接超时毫秒数：对端不可达时快速失败，避免长期占用请求线程 */
    private static final int CONNECT_TIMEOUT = 5000;

    /** 读取超时毫秒数：对端受理后挂起响应时不再无限等待 */
    private static final int READ_TIMEOUT = 30000;

    /**
     * TLS 宽松开关（BORY-12-0330）：false（默认）= JVM 默认信任库 + 严格主机名校验；
     * true = 显式放行自签证书（最后手段，每次请求打 WARN 审计）。
     * Spring 侧由 {@code HttpTlsProperties} 绑定 {@code bory.http.insecure-tls.enabled} 推入，
     * 非 Spring 场景兜底读系统属性 {@code -Dbory.http.insecure-tls.enabled}。
     * 自签证书的首选做法仍是导入信任库（javax.net.ssl.trustStore），而不是打开本开关。
     */
    private static volatile boolean insecureTlsEnabled =
            Boolean.getBoolean("bory.http.insecure-tls.enabled");

    /** 宽松模式下只允许 TLS 1.2 / 1.3，杜绝历史上的 SSLv3 / TLS 1.0 / 1.1（BORY-12-0330） */
    private static final String[] TLS_PROTOCOLS = { "TLSv1.3", "TLSv1.2" };

    /** 宽松模式 SSLSocketFactory 懒加载缓存（仅开关打开时构建） */
    private static volatile SSLSocketFactory insecureSocketFactory;

    /** 日志里响应体摘要保留的前缀字符数（超出部分不落日志，仅记长度） */
    private static final int LOG_BODY_PREFIX = 120;

    /** 形如 token=xxx / "access_token":"xxx" / appSecret: xxx 的敏感键值，日志摘要时把值替换为 *** */
    private static final Pattern SENSITIVE_VALUE = Pattern.compile(
            "(?i)([A-Za-z0-9_.-]*(?:token|passwd|password|secret|credential|api[_-]?key)[A-Za-z0-9_.-]*)"
                    + "(\"?\\s*[=:]\\s*\"?)([^\"&,}\\s]*)");

    /**
     * 设置 TLS 宽松开关。生产代码请通过配置项 bory.http.insecure-tls.enabled 控制，
     * 打开（true）会留下一条含调用方标识的 WARN 审计日志。
     */
    public static void setInsecureTlsEnabled(boolean enabled)
    {
        boolean previous = insecureTlsEnabled;
        insecureTlsEnabled = enabled;
        if (enabled)
        {
            log.warn("BORY-12-0330 TLS 审计：宽松校验开关已打开（bory.http.insecure-tls.enabled=true），"
                    + "HTTPS 证书链与主机名校验将被跳过, caller={}", callerTag());
        }
        else if (previous)
        {
            log.info("BORY-12-0330 TLS 审计：宽松校验开关已关闭，恢复严格校验, caller={}", callerTag());
        }
    }

    /** 当前是否处于 TLS 宽松模式（仅供排障与测试断言） */
    public static boolean isInsecureTlsEnabled()
    {
        return insecureTlsEnabled;
    }

    /** 取调用方标识（跳过 HttpUtils 自身帧，类名.方法:行号），用于开关与请求的审计日志 */
    private static String callerTag()
    {
        return StackWalker.getInstance().walk(frames -> frames
                .filter(f -> !f.getClassName().startsWith("com.bory.common.utils.http.HttpUtils"))
                .findFirst()
                .map(f -> f.getClassName() + "." + f.getMethodName() + ":" + f.getLineNumber())
                .orElse("unknown"));
    }

    /** 日志用：去掉 query（可能带令牌），只保留 scheme://host/path */
    private static String logPath(String url)
    {
        if (url == null)
        {
            return "";
        }
        int q = url.indexOf('?');
        return q >= 0 ? url.substring(0, q) : url;
    }

    private static int lengthOf(String text)
    {
        return text == null ? 0 : text.length();
    }

    /**
     * 日志用响应摘要：长度 + 前 {@value #LOG_BODY_PREFIX} 字符（token/password 等敏感字段值打码）。
     * 完整响应体不再落 deploy/logs（BORY-12-0330）。
     */
    private static String responseSummary(String body)
    {
        String head = body.substring(0, Math.min(body.length(), LOG_BODY_PREFIX));
        return "length=" + body.length() + ", head=" + SENSITIVE_VALUE.matcher(head).replaceAll("$1$2***");
    }

    /** 非 2xx 分档用语：让异常消息一眼分出认证失败与对端故障（N-217） */
    private static String non2xxHint(int status)
    {
        if (status == 401 || status == 403)
        {
            return "认证或授权失败";
        }
        if (status >= 500)
        {
            return "对端服务异常";
        }
        return status >= 400 ? "请求被对端拒绝" : "非成功状态";
    }

    /**
     * 取成功响应流：HTTP 连接先按状态码分档，非 2xx 直接抛失败，不靠 getInputStream 的 IOException 兜底。
     * <p>
     * 失败一律抛 {@link ServiceException}，不得回落成空串——调用方（weaver 访问层）拿到空串会
     * parseObject 成 null 并当成「无数据」，把一次故障显示成同步成功（N-217）。
     * </p>
     */
    private static InputStream openSuccessStream(URLConnection connection, String url, String method)
            throws IOException
    {
        if (connection instanceof HttpURLConnection http)
        {
            int status = http.getResponseCode();
            if (status < HttpURLConnection.HTTP_OK || status >= HttpURLConnection.HTTP_MULT_CHOICE)
            {
                throw new ServiceException("远程接口返回状态码 " + status + "（" + non2xxHint(status) + "）："
                        + method + " " + logPath(url));
            }
        }
        return connection.getInputStream();
    }

    /**
     * IO 类失败的统一出口：按异常型分档。只拼 path 与异常类名——IOException 的消息常带回 query 的
     * 完整 URL（可能含令牌），不能原样进异常消息；堆栈仍由调用方的 log.error 记录。
     */
    private static ServiceException remoteFailure(String url, String method, IOException e)
    {
        String reason;
        if (e instanceof ConnectException)
        {
            reason = "连接失败";
        }
        else if (e instanceof SocketTimeoutException)
        {
            reason = "响应超时";
        }
        else
        {
            reason = "调用失败";
        }
        return new ServiceException("远程接口" + reason + "（" + e.getClass().getSimpleName() + "）："
                + method + " " + logPath(url));
    }

    /** 宽松模式专用信任库工厂：TLS 协议 + 全信任 TrustManager，仅在显式开关打开时装配 */
    private static SSLSocketFactory insecureSocketFactory()
    {
        SSLSocketFactory factory = insecureSocketFactory;
        if (factory == null)
        {
            try
            {
                SSLContext sc = SSLContext.getInstance("TLS");
                sc.init(null, new TrustManager[] { new InsecureTrustAnyTrustManager() },
                        new java.security.SecureRandom());
                factory = new TlsRestrictedSocketFactory(sc.getSocketFactory());
            }
            catch (Exception e)
            {
                // 此前这里被 sendSSLPost 的 catch (Exception) 吞掉；TLS 初始化失败是环境问题，不是远端调用失败
                throw new IllegalStateException("宽松 TLS 工厂初始化失败", e);
            }
            insecureSocketFactory = factory;
        }
        return factory;
    }

    /** 取底层 socket 支持的协议与 TLS 白名单（1.3 优先）的交集 */
    private static String[] tlsOnly(String[] supported)
    {
        List<String> allowed = new ArrayList<>();
        List<String> supportedList = Arrays.asList(supported);
        for (String protocol : TLS_PROTOCOLS)
        {
            if (supportedList.contains(protocol))
            {
                allowed.add(protocol);
            }
        }
        return allowed.toArray(new String[0]);
    }

    /**
     * 向指定 URL 发送GET方法的请求
     *
     * @param url 发送请求的 URL
     * @return 所代表远程资源的响应结果
     */
    public static String sendGet(String url)
    {
        return sendGet(url, StringUtils.EMPTY);
    }

    /**
     * 向指定 URL 发送GET方法的请求
     *
     * @param url 发送请求的 URL
     * @param param 请求参数，请求参数应该是 name1=value1&name2=value2 的形式。
     * @return 所代表远程资源的响应结果
     */
    public static String sendGet(String url, String param)
    {
        return sendGet(url, param, Constants.UTF8);
    }

    /**
     * 向指定 URL 发送GET方法的请求
     *
     * @param url 发送请求的 URL
     * @param param 请求参数，请求参数应该是 name1=value1&name2=value2 的形式。
     * @param contentType 编码类型
     * @return 所代表远程资源的响应结果
     */
    public static String sendGet(String url, String param, String contentType)
    {
        StringBuilder result = new StringBuilder();
        BufferedReader in = null;
        try
        {
            String urlNameString = StringUtils.isNotBlank(param) ? url + "?" + param : url;
            log.info("sendGet - {} (paramLength={})", logPath(urlNameString), lengthOf(param));
            URL realUrl = new URL(urlNameString);
            URLConnection connection = realUrl.openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);
            connection.setRequestProperty("accept", "*/*");
            connection.setRequestProperty("connection", "Keep-Alive");
            connection.setRequestProperty("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
            connection.connect();
            in = new BufferedReader(new InputStreamReader(openSuccessStream(connection, url, HttpMethod.GET), contentType));
            String line;
            while ((line = in.readLine()) != null)
            {
                result.append(line);
            }
            log.info("recv - {}", responseSummary(result.toString()));
        }
        catch (ConnectException e)
        {
            log.error("调用HttpUtils.sendGet ConnectException, url={}, paramLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.GET, e);
        }
        catch (SocketTimeoutException e)
        {
            log.error("调用HttpUtils.sendGet SocketTimeoutException, url={}, paramLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.GET, e);
        }
        catch (IOException e)
        {
            log.error("调用HttpUtils.sendGet IOException, url={}, paramLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.GET, e);
        }
        finally
        {
            try
            {
                if (in != null)
                {
                    in.close();
                }
            }
            catch (Exception ex)
            {
                log.error("调用in.close Exception, url={}, paramLength={}",
                        logPath(url), lengthOf(param), ex);
            }
        }
        return result.toString();
    }

    /**
     * 向指定 URL 发送POST方法的请求
     *
     * @param url 发送请求的 URL
     * @param param 请求参数，请求参数应该是 name1=value1&name2=value2 的形式。
     * @return 所代表远程资源的响应结果
     */
    public static String sendPost(String url, String param)
    {
        return sendPost(url, param, MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    }

    /**
     * 向指定 URL 发送POST方法的请求
     * 
     * @param url 发送请求的 URL
     * @param param 请求参数
     * @param contentType 内容类型
     * @return 所代表远程资源的响应结果
     */
    public static String sendPost(String url, String param, String contentType)
    {
        PrintWriter out = null;
        BufferedReader in = null;
        StringBuilder result = new StringBuilder();
        try
        {
            log.info("sendPost - {} (bodyLength={})", logPath(url), lengthOf(param));
            URL realUrl = new URL(url);
            URLConnection conn = realUrl.openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestProperty("accept", "*/*");
            conn.setRequestProperty("connection", "Keep-Alive");
            conn.setRequestProperty("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
            conn.setRequestProperty("Accept-Charset", "utf-8");
            conn.setRequestProperty("Content-Type", contentType);
            conn.setDoOutput(true);
            conn.setDoInput(true);
            out = new PrintWriter(conn.getOutputStream());
            out.print(param);
            out.flush();
            in = new BufferedReader(new InputStreamReader(openSuccessStream(conn, url, HttpMethod.POST), StandardCharsets.UTF_8));
            String line;
            while ((line = in.readLine()) != null)
            {
                result.append(line);
            }
            log.info("recv - {}", responseSummary(result.toString()));
        }
        catch (ConnectException e)
        {
            log.error("调用HttpUtils.sendPost ConnectException, url={}, bodyLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.POST, e);
        }
        catch (SocketTimeoutException e)
        {
            log.error("调用HttpUtils.sendPost SocketTimeoutException, url={}, bodyLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.POST, e);
        }
        catch (IOException e)
        {
            log.error("调用HttpUtils.sendPost IOException, url={}, bodyLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.POST, e);
        }
        finally
        {
            try
            {
                if (out != null)
                {
                    out.close();
                }
                if (in != null)
                {
                    in.close();
                }
            }
            catch (IOException ex)
            {
                log.error("调用in.close Exception, url={}, bodyLength={}",
                        logPath(url), lengthOf(param), ex);
            }
        }
        return result.toString();
    }

    public static String sendSSLPost(String url, String param)
    {
        return sendSSLPost(url, param, MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    }

    public static String sendSSLPost(String url, String param, String contentType)
    {
        StringBuilder result = new StringBuilder();
        String urlNameString = url + "?" + param;
        try
        {
            log.info("sendSSLPost - {} (paramLength={})", logPath(urlNameString), lengthOf(param));
            URL console = new URL(urlNameString);
            HttpsURLConnection conn = (HttpsURLConnection) console.openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestProperty("accept", "*/*");
            conn.setRequestProperty("connection", "Keep-Alive");
            conn.setRequestProperty("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
            conn.setRequestProperty("Accept-Charset", "utf-8");
            conn.setRequestProperty("Content-Type", contentType);
            conn.setDoOutput(true);
            conn.setDoInput(true);

            // 默认严格校验：不覆盖 SSLSocketFactory / HostnameVerifier，走 JVM 默认信任库与主机名校验。
            // 仅显式开关（bory.http.insecure-tls.enabled=true，自签最后手段）才装配全信任实现并打审计 WARN。
            if (insecureTlsEnabled)
            {
                log.warn("BORY-12-0330 TLS 审计：已跳过证书与主机名校验, host={}, caller={}",
                        console.getHost(), callerTag());
                conn.setSSLSocketFactory(insecureSocketFactory());
                conn.setHostnameVerifier(InsecureTrustAnyHostnameVerifier.INSTANCE);
            }
            conn.connect();
            InputStream is = openSuccessStream(conn, url, HttpMethod.POST);
            BufferedReader br = new BufferedReader(new InputStreamReader(is));
            String ret = "";
            while ((ret = br.readLine()) != null)
            {
                if (ret != null && !"".equals(ret.trim()))
                {
                    result.append(new String(ret.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));
                }
            }
            log.info("recv - {}", responseSummary(result.toString()));
            conn.disconnect();
            br.close();
        }
        catch (ConnectException e)
        {
            log.error("调用HttpUtils.sendSSLPost ConnectException, url={}, paramLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.POST, e);
        }
        catch (SocketTimeoutException e)
        {
            log.error("调用HttpUtils.sendSSLPost SocketTimeoutException, url={}, paramLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.POST, e);
        }
        catch (IOException e)
        {
            log.error("调用HttpUtils.sendSSLPost IOException, url={}, paramLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.POST, e);
        }
        return result.toString();
    }

    /**
     * 把参数映射拼成 {@code name1=value1&name2=value2}，键值都做 UTF-8 URL 编码，值为 null 的项跳过。
     * <p>
     * weaver 外部接口客户端统一用它拼 query 与表单参数，值类型不固定（String 与 Object 都有调用方），
     * 所以入参用通配类型，不限定为 String。
     */
    public static String buildUrlParams(Map<String, ?> paramMap)
    {
        if (paramMap == null || paramMap.isEmpty())
        {
            return StringUtils.EMPTY;
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, ?> entry : paramMap.entrySet())
        {
            Object value = entry.getValue();
            if (value == null)
            {
                continue;
            }
            if (!sb.isEmpty())
            {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
              .append('=')
              .append(URLEncoder.encode(String.valueOf(value), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    /**
     * 向指定 URL 发送GET请求，并附加自定义请求头（weaver 的 header 里带 access_token）
     */
    public static String sendGet(String url, String param, Map<String, String> headers)
    {
        return request(url, param, null, headers, HttpMethod.GET, null);
    }

    /**
     * 向指定 URL 发送表单 POST 请求，并附加自定义请求头
     */
    public static String sendPost(String url, String param, Map<String, String> headers)
    {
        return request(url, null, param, headers, HttpMethod.POST, MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    }

    /**
     * 向指定 URL 发送 JSON POST 请求，并附加自定义请求头
     */
    public static String sendPostJson(String url, String json, Map<String, String> headers)
    {
        return request(url, null, json, headers, HttpMethod.POST, MediaType.APPLICATION_JSON_VALUE);
    }

    /**
     * 向指定 URL 发送GET请求，直接把响应流交给调用方（文件下载用，由调用方负责关闭）
     */
    public static InputStream sendGetStream(String url, String param, Map<String, String> headers)
    {
        String urlNameString = StringUtils.isNotBlank(param) ? url + "?" + param : url;
        try
        {
            log.info("sendGetStream - {} (paramLength={})", logPath(urlNameString), lengthOf(param));
            URLConnection connection = new URL(urlNameString).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);
            applyHeaders(connection, headers);
            return openSuccessStream(connection, urlNameString, HttpMethod.GET);
        }
        catch (IOException e)
        {
            log.error("调用HttpUtils.sendGetStream IOException, url={}, paramLength={}",
                    logPath(url), lengthOf(param), e);
            throw remoteFailure(url, HttpMethod.GET, e);
        }
    }

    /** GET / POST 共用实现：query 拼在 URL 后，body 只在 POST 时写出 */
    private static String request(String url, String query, String body, Map<String, String> headers,
                                  String method, String contentType)
    {
        StringBuilder result = new StringBuilder();
        String urlNameString = StringUtils.isNotBlank(query) ? url + "?" + query : url;
        try
        {
            log.info("send{} - {} (queryLength={})", method, logPath(urlNameString), lengthOf(query));
            URLConnection connection = new URL(urlNameString).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);
            applyHeaders(connection, headers);
            if (contentType != null)
            {
                connection.setRequestProperty("Content-Type", contentType);
            }
            if (HttpMethod.POST.equals(method))
            {
                connection.setDoOutput(true);
                connection.setDoInput(true);
                try (OutputStreamWriter out = new OutputStreamWriter(connection.getOutputStream(), StandardCharsets.UTF_8))
                {
                    out.write(body == null ? StringUtils.EMPTY : body);
                    out.flush();
                }
            }
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(openSuccessStream(connection, url, method), StandardCharsets.UTF_8)))
            {
                String line;
                while ((line = in.readLine()) != null)
                {
                    result.append(line);
                }
            }
            log.info("recv - {}", responseSummary(result.toString()));
        }
        catch (ConnectException e)
        {
            log.error("调用HttpUtils.request ConnectException, url=" + url + ",method=" + method, e);
            throw remoteFailure(url, method, e);
        }
        catch (SocketTimeoutException e)
        {
            log.error("调用HttpUtils.request SocketTimeoutException, url=" + url + ",method=" + method, e);
            throw remoteFailure(url, method, e);
        }
        catch (IOException e)
        {
            log.error("调用HttpUtils.request IOException, url=" + url + ",method=" + method, e);
            throw remoteFailure(url, method, e);
        }
        return result.toString();
    }

    /** 基础头与调用方自定义头，自定义头覆盖同名默认头 */
    private static void applyHeaders(URLConnection connection, Map<String, String> headers)
    {
        connection.setRequestProperty("accept", "*/*");
        connection.setRequestProperty("connection", "Keep-Alive");
        connection.setRequestProperty("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
        connection.setRequestProperty("Accept-Charset", "utf-8");
        if (headers == null)
        {
            return;
        }
        for (Map.Entry<String, String> entry : headers.entrySet())
        {
            if (entry.getKey() != null && entry.getValue() != null)
            {
                connection.setRequestProperty(entry.getKey(), entry.getValue());
            }
        }
    }

    /** 本类只用 GET / POST 两种，避免把 org.springframework.http.HttpMethod 拉进来 */
    private static final class HttpMethod
    {
        private static final String GET = "GET";

        private static final String POST = "POST";

        private HttpMethod()
        {
        }
    }

    /**
     * 宽松模式下的协议白名单包装：HttpsURLConnection 无法直接 setEnabledProtocols，
     * 统一在 createSocket 时把 enabled 协议收窄到 TLS 1.2/1.3（BORY-12-0330，杜绝 SSL/TLS1.0/1.1）。
     */
    private static final class TlsRestrictedSocketFactory extends SSLSocketFactory
    {
        private final SSLSocketFactory delegate;

        private TlsRestrictedSocketFactory(SSLSocketFactory delegate)
        {
            this.delegate = delegate;
        }

        private Socket restrict(Socket socket) throws IOException
        {
            if (socket instanceof SSLSocket sslSocket)
            {
                sslSocket.setEnabledProtocols(tlsOnly(sslSocket.getSupportedProtocols()));
            }
            return socket;
        }

        @Override
        public String[] getDefaultCipherSuites()
        {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites()
        {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket() throws IOException
        {
            return restrict(delegate.createSocket());
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException
        {
            return restrict(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException
        {
            return restrict(delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException
        {
            return restrict(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort)
                throws IOException
        {
            return restrict(delegate.createSocket(address, port, localAddress, localPort));
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException
        {
            return restrict(delegate.createSocket(s, host, port, autoClose));
        }
    }

    /**
     * 全信任 TrustManager——仅在显式开关 bory.http.insecure-tls.enabled=true 时装配（BORY-12-0330）。
     * 默认路径不引用本类：自签证书应导入 JVM 信任库（javax.net.ssl.trustStore），
     * 打开开关意味着接受中间人风险，每次请求都会落 WARN 审计日志。
     */
    private static final class InsecureTrustAnyTrustManager implements X509TrustManager
    {
        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType)
        {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType)
        {
        }

        @Override
        public X509Certificate[] getAcceptedIssuers()
        {
            return new X509Certificate[] {};
        }
    }

    /** 全信任主机名校验器——同上，仅显式开关打开时装配 */
    private static final class InsecureTrustAnyHostnameVerifier implements HostnameVerifier
    {
        static final InsecureTrustAnyHostnameVerifier INSTANCE = new InsecureTrustAnyHostnameVerifier();

        @Override
        public boolean verify(String hostname, SSLSession session)
        {
            return true;
        }
    }
}