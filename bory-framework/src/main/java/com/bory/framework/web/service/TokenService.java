package com.bory.framework.web.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.bory.common.constant.CacheConstants;
import com.bory.common.constant.Constants;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.utils.ServletUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.UserAgentUtils;
import com.bory.common.utils.ip.AddressUtils;
import com.bory.common.utils.ip.IpUtils;
import com.bory.common.utils.uuid.IdUtils;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;

/**
 * token验证处理
 * 
 * @author bory
 */
@Component
public class TokenService
{
    private static final Logger log = LoggerFactory.getLogger(TokenService.class);

    // 令牌自定义标识
    @Value("${token.header}")
    private String header;

    // 令牌秘钥
    @Value("${token.secret}")
    private String secret;

    // 令牌有效期（默认30分钟）
    @Value("${token.expireTime}")
    private int expireTime;

    protected static final long MILLIS_SECOND = 1000;

    protected static final long MILLIS_MINUTE = 60 * MILLIS_SECOND;

    private static final Long MILLIS_MINUTE_TWENTY = 20 * 60 * 1000L;

    private static final int SECRET_MIN_LENGTH = 32;

    /** Q031/BORY-12-0073：低于该字符多样性判为低熵（可捕获单一重复、双字符交替等模式） */
    private static final int SECRET_MIN_DISTINCT_CHARS = 5;

    /**
     * Q031/BORY-12-0073：常见弱值词根。密钥整体由某一词根循环重复构成时
     * （如 "secret"×6、"changeme" 循环 42 位）视为可离线爆破的弱值。
     */
    private static final String[] COMMON_WEAK_ROOTS = {
            "secret", "password", "passw0rd", "changeme", "changeit", "admin",
            "qwerty", "token", "abc123", "abc123456", "123456", "iloveyou", "welcome", "bory123"
    };

    /**
     * Q031/BORY-12-0073：整串命中的常见弱值（教程/脚手架流传的模板密钥，
     * 长度达标但完全可猜测，无法靠序列或词根循环规则覆盖）。
     */
    private static final String[] COMMON_WEAK_VALUES = {
            "abcdefghijklmnopqrstuvwxyz123456",
            "abcdefghijklmnopqrstuvwxyz1234567890",
            "abcdefghijklmnopqrstuvwxyz0123456789",
            "abcdefghijklmnopqrstuvwxyzabcdefghijklmnop"
    };

    /** 连续字母/数字序列样本，用于识别字母表顺序、升序数字等模板串 */
    private static final String ALPHABET_RUN = "abcdefghijklmnopqrstuvwxyz".repeat(3);

    private static final String DIGIT_RUN = "0123456789".repeat(4);

    @Autowired
    private RedisCache redisCache;

    /**
     * 获取用户身份信息
     * 
     * @return 用户信息
     */
    public LoginUser getLoginUser(HttpServletRequest request)
    {
        // 获取请求携带的令牌
        String token = getToken(request);
        if (StringUtils.isNotEmpty(token))
        {
            try
            {
                Claims claims = parseToken(token);
                // 解析对应的权限以及用户信息
                String uuid = (String) claims.get(Constants.LOGIN_USER_KEY);
                String userKey = getTokenKey(uuid);
                LoginUser user = redisCache.getCacheObject(userKey);
                return user;
            }
            catch (Exception e)
            {
                log.error("获取用户信息异常'{}'", e.getMessage());
            }
        }
        return null;
    }

    /**
     * 根据令牌获取用户身份信息（登录响应等尚无请求头的场景）
     *
     * @param token 令牌
     * @return 用户信息
     */
    public LoginUser getLoginUser(String token)
    {
        if (StringUtils.isNotEmpty(token))
        {
            try
            {
                Claims claims = parseToken(token);
                String uuid = (String) claims.get(Constants.LOGIN_USER_KEY);
                return redisCache.getCacheObject(getTokenKey(uuid));
            }
            catch (Exception e)
            {
                log.error("获取用户信息异常'{}'", e.getMessage());
            }
        }
        return null;
    }

    /**
     * 设置用户身份信息
     */
    public void setLoginUser(LoginUser loginUser)
    {
        if (StringUtils.isNotNull(loginUser) && StringUtils.isNotEmpty(loginUser.getToken()))
        {
            refreshToken(loginUser);
        }
    }

    /**
     * 删除用户身份信息
     */
    public void delLoginUser(String token)
    {
        if (StringUtils.isNotEmpty(token))
        {
            String userKey = getTokenKey(token);
            redisCache.deleteObject(userKey);
        }
    }

    /**
     * 吊销指定用户的全部会话
     *
     * @param userId 用户ID
     * @return 吊销的会话数
     */
    public int delLoginUserByUserId(Long userId)
    {
        return delLoginUserByUserId(userId, null);
    }

    /**
     * 吊销指定用户的会话，可保留当前令牌对应的会话
     *
     * @param userId 用户ID
     * @param excludeToken 需要保留的令牌，为空则吊销全部
     * @return 吊销的会话数
     */
    public int delLoginUserByUserId(Long userId, String excludeToken)
    {
        int revoked = 0;
        for (String userKey : redisCache.scanKeys(CacheConstants.LOGIN_TOKEN_KEY + "*"))
        {
            LoginUser loginUser = redisCache.getCacheObject(userKey);
            if (loginUser == null || !userId.equals(loginUser.getUserId()))
            {
                continue;
            }
            if (StringUtils.isNotEmpty(excludeToken) && userKey.equals(getTokenKey(excludeToken)))
            {
                continue;
            }
            if (redisCache.deleteObject(userKey))
            {
                revoked++;
            }
        }
        return revoked;
    }

    /**
     * 吊销持有指定角色的全部会话（管理员会话除外，管理员权限不依赖角色缓存）
     *
     * @param roleId 角色ID
     * @return 吊销的会话数
     */
    public int delLoginUsersByRoleId(Long roleId)
    {
        int revoked = 0;
        for (String userKey : redisCache.scanKeys(CacheConstants.LOGIN_TOKEN_KEY + "*"))
        {
            LoginUser loginUser = redisCache.getCacheObject(userKey);
            if (loginUser == null || loginUser.getUser() == null || loginUser.getUser().isAdmin())
            {
                continue;
            }
            if (hasRole(loginUser.getUser(), roleId) && redisCache.deleteObject(userKey))
            {
                revoked++;
            }
        }
        return revoked;
    }

    /**
     * 菜单权限变更后刷新全部在线用户的权限缓存
     *
     * @param permissionService 权限服务
     * @return 刷新的会话数
     */
    public int refreshAllPermissions(SysPermissionService permissionService)
    {
        int refreshed = 0;
        for (String userKey : redisCache.scanKeys(CacheConstants.LOGIN_TOKEN_KEY + "*"))
        {
            LoginUser loginUser = redisCache.getCacheObject(userKey);
            if (loginUser == null || loginUser.getUser() == null || loginUser.getUser().isAdmin())
            {
                continue;
            }
            loginUser.setPermissions(permissionService.getMenuPermission(loginUser.getUser()));
            refreshToken(loginUser);
            refreshed++;
        }
        return refreshed;
    }

    private boolean hasRole(SysUser user, Long roleId)
    {
        return user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> role != null && roleId.equals(role.getRoleId()));
    }

    /**
     * 校验令牌密钥强度，不满足时启动失败，避免弱密钥签发的令牌可被离线爆破。
     * <p>
     * Q031/BORY-12-0073：token.secret 无默认值（application.yml 直接引用 {@code ${TOKEN_SECRET}}），
     * 任何 profile 都必须显式注入，故强度校验对所有档位一致 fail-fast（与 RedisPasswordGuard
     * 的 prod-only 判据不同——那边空口令在 dev 是合法形态，这边弱值在任何档位都无正当性）。
     * 弱值判定：长度 &lt; 32、空白、字符多样性过低、纯数字、连续字母/数字序列、常见弱词根整串循环重复。
     * 异常消息只描述规则，不回显密钥原文。
     */
    @PostConstruct
    public void validateSecret()
    {
        if (StringUtils.isBlank(secret) || secret.length() < SECRET_MIN_LENGTH || isWeakSecret(secret))
        {
            throw new IllegalStateException(
                    "token.secret 强度不足：长度须不少于 " + SECRET_MIN_LENGTH + " 位，且不得为纯数字、"
                            + "低熵重复串、连续字母/数字序列或常见弱值（生成方式见 .env.example，"
                            + "如 openssl rand -base64 48）");
        }
    }

    private boolean isWeakSecret(String value)
    {
        if (value.chars().distinct().count() < SECRET_MIN_DISTINCT_CHARS)
        {
            // 覆盖单一重复字符、双字符交替等低熵模式
            return true;
        }
        if (value.chars().allMatch(Character::isDigit))
        {
            return true;
        }
        String lower = value.toLowerCase(java.util.Locale.ROOT);
        if (ALPHABET_RUN.contains(lower) || DIGIT_RUN.contains(lower))
        {
            return true;
        }
        for (String weak : COMMON_WEAK_VALUES)
        {
            if (lower.equals(weak))
            {
                return true;
            }
        }
        for (String root : COMMON_WEAK_ROOTS)
        {
            if (isRootRepeat(lower, root))
            {
                return true;
            }
        }
        return false;
    }

    /** 整串是否由 root 循环重复（截断）构成，如 "secretsecretsecr…" */
    private static boolean isRootRepeat(String value, String root)
    {
        int period = root.length();
        if (value.length() <= period)
        {
            return false;
        }
        for (int i = 0; i < value.length(); i++)
        {
            if (value.charAt(i) != root.charAt(i % period))
            {
                return false;
            }
        }
        return true;
    }

    /**
     * 创建令牌
     * 
     * @param loginUser 用户信息
     * @return 令牌
     */
    public String createToken(LoginUser loginUser)
    {
        String token = IdUtils.fastUUID();
        loginUser.setToken(token);
        setUserAgent(loginUser);
        refreshToken(loginUser);

        Map<String, Object> claims = new HashMap<>();
        claims.put(Constants.LOGIN_USER_KEY, token);
        claims.put(Constants.JWT_USERNAME, loginUser.getUsername());
        return createToken(claims);
    }

    /**
     * 验证令牌有效期，相差不足20分钟，自动刷新缓存
     * 
     * @param loginUser 登录信息
     * @return 令牌
     */
    public void verifyToken(LoginUser loginUser)
    {
        long expireTime = loginUser.getExpireTime();
        long currentTime = System.currentTimeMillis();
        if (expireTime - currentTime <= MILLIS_MINUTE_TWENTY)
        {
            refreshToken(loginUser);
        }
    }

    /**
     * 刷新令牌有效期
     * <p>
     * BORY-12-0071：本方法是 login_tokens 的唯一写入点。会话落 Redis 前在此剥离
     * SysUser 的 BCrypt 口令散列（写入后恢复），不依赖调用方记得 eraseCredentials，
     * 也不依赖序列化器对 Jackson 注解的遵从——任何携带散列的 LoginUser 经此刷新都不会
     * 把散列持久化到 Redis。恢复原值是为保持内存对象语义不变（同请求内后续读取不受影响）。
     * 
     * @param loginUser 登录信息
     */
    public void refreshToken(LoginUser loginUser)
    {
        loginUser.setLoginTime(System.currentTimeMillis());
        loginUser.setExpireTime(loginUser.getLoginTime() + expireTime * MILLIS_MINUTE);
        // 根据uuid将loginUser缓存
        String userKey = getTokenKey(loginUser.getToken());
        SysUser user = loginUser.getUser();
        String password = user == null ? null : user.getPassword();
        if (password != null)
        {
            user.setPassword(null);
        }
        try
        {
            redisCache.setCacheObject(userKey, loginUser, expireTime, TimeUnit.MINUTES);
        }
        finally
        {
            if (user != null && password != null)
            {
                user.setPassword(password);
            }
        }
    }

    /**
     * 设置用户代理信息
     * 
     * @param loginUser 登录信息
     */
    public void setUserAgent(LoginUser loginUser)
    {
        String userAgent = ServletUtils.getRequest().getHeader("User-Agent");
        String ip = IpUtils.getIpAddr();
        loginUser.setIpaddr(ip);
        loginUser.setLoginLocation(AddressUtils.getRealAddressByIP(ip));
        loginUser.setBrowser(UserAgentUtils.getBrowser(userAgent));
        loginUser.setOs(UserAgentUtils.getOperatingSystem(userAgent));
    }

    /**
     * 从数据声明生成令牌
     *
     * @param claims 数据声明
     * @return 令牌
     */
    private String createToken(Map<String, Object> claims)
    {
        String token = Jwts.builder()
                .claims(claims)
                .signWith(getSigningKey(), Jwts.SIG.HS512).compact();
        return token;
    }

    /**
     * 从配置的秘钥派生签名密钥
     */
    private SecretKey getSigningKey()
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-512");
            return Keys.hmacShaKeyFor(digest.digest(secret.getBytes(StandardCharsets.UTF_8)));
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-512 algorithm not available", e);
        }
    }

    /**
     * 从令牌中获取数据声明
     *
     * @param token 令牌
     * @return 数据声明
     */
    private Claims parseToken(String token)
    {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从令牌中获取用户名
     *
     * @param token 令牌
     * @return 用户名
     */
    public String getUsernameFromToken(String token)
    {
        Claims claims = parseToken(token);
        return claims.getSubject();
    }

    /**
     * 获取请求token
     *
     * @param request
     * @return token
     */
    private String getToken(HttpServletRequest request)
    {
        String token = request.getHeader(header);
        if (StringUtils.isNotEmpty(token) && token.startsWith(Constants.TOKEN_PREFIX))
        {
            token = token.replace(Constants.TOKEN_PREFIX, "");
        }
        return token;
    }

    private String getTokenKey(String uuid)
    {
        return CacheConstants.LOGIN_TOKEN_KEY + uuid;
    }

    /**
     * 角色权限变更后，刷新所有持有该角色的在线用户权限
     *
     * @param roleId            变更的角色ID
     * @param permissionService 权限服务
     */
    public void refreshPermissionByRoleId(Long roleId, SysPermissionService permissionService)
    {
        // 扫描所有在线 token
        String pattern = CacheConstants.LOGIN_TOKEN_KEY + "*";
        Collection<String> keys = redisCache.scanKeys(pattern);
        if (keys == null || keys.isEmpty())
        {
            return;
        }
        for (String key : keys)
        {
            LoginUser loginUser = redisCache.getCacheObject(key);
            if (loginUser == null || loginUser.getUser() == null || loginUser.getUser().isAdmin())
            {
                // 管理员拥有所有权限，跳过
                continue;
            }
            // 判断该用户是否拥有此角色
            if (!hasRole(loginUser.getUser(), roleId))
            {
                continue;
            }
            // 刷新权限缓存
            loginUser.setPermissions(permissionService.getMenuPermission(loginUser.getUser()));
            refreshToken(loginUser);
            log.info("角色[{}]权限变更，已刷新在线用户[{}]的权限缓存", roleId, loginUser.getUsername());
        }
    }
}
