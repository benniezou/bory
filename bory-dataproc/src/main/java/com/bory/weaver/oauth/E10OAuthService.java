package com.bory.weaver.oauth;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonException;
import tools.jackson.databind.JsonNode;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.service.IAuthService;
import com.bory.weaver.http.AuthService;
import com.bory.weaver.pojo.auth.params.CodeParam;

/**
 * E10 统一认证中心 OAuth2.0 授权编排：生成授权跳转地址、接收匿名回调并写入一次性授权码。
 *
 * <p><b>为什么没有 state：</b>E10 官方 authorize 接口只接受 response_type/client_id/redirect_uri，
 * 回调也只回传 {@code redirect_uri?code=ST-...}，不回显 state。因此回调与认证应用的绑定依赖两层约束：
 * ① 发起授权时把一个「待授权应用」写入一次性槽位（{@code dataproc:oauth:pending}，原子读删、短 TTL），
 * 回调优先按槽位确定应用；② 无论槽位还是兜底匹配，都要求回调请求路径与应用 auth_config.redirect_uri
 * 的路径完全一致。回调入口只写入授权码，真正换令牌还需要 client_secret（仅存服务端），
 * 伪造回调无法换取有效令牌。</p>
 *
 * @author bory
 */
@Service
public class E10OAuthService
{
    private static final Logger log = LoggerFactory.getLogger(E10OAuthService.class);

    /** 待授权应用一次性槽位（全局单槽：授权是管理员手工触发的低频动作，同一时刻只保留最近一次） */
    static final String PENDING_APP_KEY = "dataproc:oauth:pending:app";
    /** auth_info.auth_config 中的回调地址键 */
    private static final String REDIRECT_URI_KEY = "redirect_uri";
    /** 固定授权类型 */
    private static final String RESPONSE_TYPE_CODE = "code";
    /** E10 授权码格式白名单：官方形如 ST-57-xxx，限制长度与字符集，拒绝换行/控制字符/超长注入 */
    private static final Pattern AUTH_CODE_PATTERN = Pattern.compile("[A-Za-z0-9._~+/=%-]{1,512}");

    private final AuthInfoMapper authInfoMapper;
    private final AuthCorpMapper authCorpMapper;
    private final RedisCache redisCache;
    private final AuthService e10AuthService;
    private final IAuthService authDataService;
    private final E10OAuthProperties props;

    public E10OAuthService(AuthInfoMapper authInfoMapper,
                           AuthCorpMapper authCorpMapper,
                           RedisCache redisCache,
                           AuthService e10AuthService,
                           IAuthService authDataService,
                           E10OAuthProperties props)
    {
        this.authInfoMapper = authInfoMapper;
        this.authCorpMapper = authCorpMapper;
        this.redisCache = redisCache;
        this.e10AuthService = e10AuthService;
        this.authDataService = authDataService;
        this.props = props;
    }

    /**
     * 生成 E10 授权跳转地址并在缓存中登记待授权应用。
     *
     * @param appId 认证应用主键（auth_info.id）
     * @return 浏览器可直接打开的 E10 authorize 地址
     */
    public String createAuthorizeUrl(Long appId)
    {
        if (appId == null)
        {
            throw new ServiceException("发起 E10 授权失败：应用ID不能为空");
        }
        AuthInfo app = authInfoMapper.selectById(appId);
        if (app == null)
        {
            throw new ServiceException("发起 E10 授权失败：应用不存在或已删除");
        }
        if (StringUtils.isBlank(app.getAppKey()))
        {
            throw new ServiceException("发起 E10 授权失败：应用[" + app.getAppName() + "]未维护 client_id（app_key）");
        }
        AuthCorp corp = authCorpMapper.selectById(app.getCorpId());
        if (corp == null || StringUtils.isBlank(corp.getBaseUrl()))
        {
            throw new ServiceException("发起 E10 授权失败：应用[" + app.getAppName() + "]所属公司未配置 API 基础地址");
        }
        String redirectUri = readRedirectUri(app);
        if (StringUtils.isBlank(redirectUri))
        {
            throw new ServiceException("发起 E10 授权失败：应用[" + app.getAppName() + "]的 auth_config 缺少 redirect_uri");
        }
        requireHttpUri(redirectUri, app);

        String url = e10AuthService.buildAuthorizeUrl(
                new CodeParam(app.getAppKey(), RESPONSE_TYPE_CODE, redirectUri), corp.getBaseUrl());
        redisCache.setCacheObject(PENDING_APP_KEY, String.valueOf(app.getId()),
                props.getPendingTtlSeconds(), TimeUnit.SECONDS);
        log.info("已发起 E10 OAuth2 授权: appId={}, corpId={}", app.getId(), app.getCorpId());
        return url;
    }

    /**
     * 处理 E10 授权回调：校验参数 → 解析目标应用 → 写入一次性授权码。
     *
     * <p>绝不把请求入参回显到响应或日志中，避免反射型 XSS 与凭据落日志。</p>
     *
     * @param code 回调携带的一次性授权码
     * @param error E10 回调携带的错误标识（正常为空）
     * @param requestPath 本次回调请求的路径（用于与应用 redirect_uri 路径比对）
     */
    public CallbackOutcome handleCallback(String code, String error, String requestPath)
    {
        if (StringUtils.isNotBlank(error))
        {
            log.warn("E10 授权回调携带错误参数，拒绝处理: path={}", requestPath);
            return CallbackOutcome.failure("E10 授权未完成，请返回业务系统重新发起授权");
        }
        String trimmedCode = code == null ? null : code.trim();
        if (StringUtils.isBlank(trimmedCode) || !AUTH_CODE_PATTERN.matcher(trimmedCode).matches())
        {
            log.warn("E10 授权回调缺少合法授权码: path={}", requestPath);
            return CallbackOutcome.failure("授权回调缺少有效授权码");
        }
        AuthInfo app;
        try
        {
            app = resolveTargetApp(requestPath);
        }
        catch (ServiceException e)
        {
            log.warn("E10 授权回调无法匹配认证应用: path={}, reason={}", requestPath, e.getMessage(), e);
            return CallbackOutcome.failure(e.getMessage());
        }
        try
        {
            authDataService.saveAuthCode(app.getCorpId(), trimmedCode);
        }
        catch (ServiceException e)
        {
            log.warn("E10 授权码写入缓存失败: appId={}, reason={}", app.getId(), e.getMessage(), e);
            return CallbackOutcome.failure("授权码写入失败，请稍后重新发起授权");
        }
        log.info("E10 授权回调写入成功: appId={}, corpId={}", app.getId(), app.getCorpId());
        return CallbackOutcome.success("授权成功，可关闭本页面并返回业务系统");
    }

    /** 解析回调对应的认证应用：优先一次性待授权槽位，缺省时按回调路径唯一匹配 */
    private AuthInfo resolveTargetApp(String requestPath)
    {
        String pending = redisCache.getAndDeleteCacheObject(PENDING_APP_KEY);
        if (StringUtils.isNotBlank(pending))
        {
            Long pendingAppId = parseAppId(pending);
            AuthInfo app = pendingAppId == null ? null : authInfoMapper.selectById(pendingAppId);
            if (app == null)
            {
                throw new ServiceException("待授权应用不存在或已删除，请重新发起授权");
            }
            if (!callbackPathMatches(app, requestPath))
            {
                throw new ServiceException("授权回调地址与待授权应用的 redirect_uri 不一致，请检查应用配置");
            }
            return app;
        }
        List<AuthInfo> apps = authInfoMapper.selectList(null);
        List<AuthInfo> matched = new ArrayList<>();
        if (apps != null)
        {
            for (AuthInfo app : apps)
            {
                if (callbackPathMatches(app, requestPath))
                {
                    matched.add(app);
                }
            }
        }
        if (matched.size() == 1)
        {
            return matched.get(0);
        }
        if (matched.isEmpty())
        {
            throw new ServiceException("未找到与回调地址匹配的 E10 认证应用，请检查应用的 redirect_uri 配置");
        }
        throw new ServiceException("存在多个应用共用同一回调地址，请先通过授权入口指定应用后再授权");
    }

    private boolean callbackPathMatches(AuthInfo app, String requestPath)
    {
        String path = extractPath(readRedirectUri(app));
        return path != null && path.equals(normalizePath(requestPath));
    }

    /** 读取应用 auth_config 中的 redirect_uri；缺失返回 null，非法 JSON 抛出带 cause 的 ServiceException */
    private static String readRedirectUri(AuthInfo app)
    {
        String authConfig = app.getAuthConfig();
        if (StringUtils.isBlank(authConfig))
        {
            return null;
        }
        try
        {
            JsonNode config = BoryJson.codec().readTree(authConfig);
            String redirectUri = config == null ? null : config.path(REDIRECT_URI_KEY).asString(null);
            return StringUtils.isBlank(redirectUri) ? null : redirectUri.trim();
        }
        catch (BoryJsonException e)
        {
            log.warn("应用[{}]的 auth_config 不是合法 JSON，无法读取 redirect_uri", app.getId(), e);
            throw new ServiceException("应用[" + app.getAppName()
                    + "]的 auth_config 不是合法 JSON，无法读取 redirect_uri", e);
        }
    }

    private static void requireHttpUri(String redirectUri, AuthInfo app)
    {
        try
        {
            URI uri = new URI(redirectUri);
            String scheme = uri.getScheme();
            if (uri.getHost() == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    || uri.getRawFragment() != null)
            {
                throw new ServiceException("发起 E10 授权失败：应用[" + app.getAppName()
                        + "]的 redirect_uri 必须是 http/https 且不含 # 路由");
            }
        }
        catch (URISyntaxException e)
        {
            throw new ServiceException("发起 E10 授权失败：应用[" + app.getAppName()
                    + "]的 redirect_uri 不是合法 URL", e);
        }
    }

    private static String extractPath(String redirectUri)
    {
        if (StringUtils.isBlank(redirectUri))
        {
            return null;
        }
        try
        {
            URI uri = new URI(redirectUri);
            if (uri.getHost() == null)
            {
                return null;
            }
            return normalizePath(uri.getPath());
        }
        catch (URISyntaxException e)
        {
            log.warn("解析 E10 redirect_uri 失败：{}", e.getMessage(), e);
            return null;
        }
    }

    private static String normalizePath(String path)
    {
        if (StringUtils.isBlank(path))
        {
            return "/";
        }
        String trimmed = path.trim();
        if (trimmed.length() > 1 && trimmed.endsWith("/"))
        {
            return trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static Long parseAppId(String raw)
    {
        try
        {
            return Long.valueOf(raw.trim());
        }
        catch (NumberFormatException e)
        {
            log.warn("解析待授权应用ID失败：{}", raw, e);
            return null;
        }
    }

    /**
     * 回调处理结果。
     *
     * @param success 是否成功写入授权码
     * @param message 可展示给管理员的中文提示（静态文案，不含入参回显）
     */
    public record CallbackOutcome(boolean success, String message)
    {
        public static CallbackOutcome success(String message)
        {
            return new CallbackOutcome(true, message);
        }

        public static CallbackOutcome failure(String message)
        {
            return new CallbackOutcome(false, message);
        }
    }
}
