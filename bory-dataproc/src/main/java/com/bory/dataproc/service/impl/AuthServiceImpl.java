package com.bory.dataproc.service.impl;

import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonException;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.domain.AuthParam;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthParamMapper;
import com.bory.dataproc.service.IAuthService;
import com.bory.weaver.http.AuthService;
import com.bory.weaver.http.EsbTableService;
import com.bory.weaver.pojo.auth.params.AccessTokenParam;
import com.bory.weaver.pojo.auth.res.AccessToken;
import org.slf4j.Logger;
import tools.jackson.databind.JsonNode;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class AuthServiceImpl implements IAuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    /** 授权码缓存前缀：与公司主键绑定并独立命名空间，避免与应用/令牌键碰撞 */
    private static final String CORP_CODE_KEY_PREFIX = "dataproc:corp:code:";
    /** 访问令牌缓存前缀：与 auth_info 主键绑定 */
    private static final String APP_TOKEN_KEY_PREFIX = "dataproc:app:token:";
    /** 授权码缓存有效期（秒）：E10 授权码一次性有效，按保守 TTL 缓存 */
    private static final int CORP_CODE_TTL_SECONDS = 595;
    /** 平台未返回 expire 时的保守令牌 TTL，避免令牌永久驻留 */
    private static final int FALLBACK_TOKEN_TTL_SECONDS = 300;
    /** E10 统一认证中心 OAuth2.0 授权类型 */
    private static final String GRANT_TYPE_AUTHORIZATION_CODE = "authorization_code";
    /** E10 统一认证中心成功错误码 */
    private static final String E10_SUCCESS_CODE = "0";
    /** E10 统一认证中心：授权码失效错误码，命中后清除缓存避免反复用废码换取 */
    private static final String E10_CODE_INVALID_ERROR = "1010";
    /** auth_info.auth_config 中的回调地址键 */
    private static final String REDIRECT_URI_KEY = "redirect_uri";
    /** auth_info.auth_config 中的期望授权账号键（可选）：配置后换取令牌后校验 profile.id */
    private static final String EXPECTED_PROFILE_ID_KEY = "expected_profile_id";

    /** 接口参数Mapper，用于管理关联的参数数据 */
    @Autowired
    private AuthParamMapper apiParamMapper;
    @Autowired
    private AuthDefinitionServiceImpl definitionServiceImpl;
    /** 应用信息Mapper，用于查询关联的应用信息 */
    @Autowired
    private AuthInfoMapper apiAppMapper;
    /** 应用信息Mapper，用于查询关联的应用信息 */
    @Autowired
    private AuthCorpMapper apiCorpMapper;
    @Autowired
    private RedisCache redisCache;
    @Autowired
    private AuthService authService;
    @Autowired
    private EsbTableService esbTableService;
    /** appSecret 密文双读解密（Q032/BORY-12-0074）：换令牌需要明文，只在内存停留 */
    @Autowired
    private CredentialCipher credentialCipher;

    @Override
    public List<?> getApiData(AuthDefinition definition)
    {

        // 这两个查询在应用或公司被软删后会返回 null（deleted=0 过滤），
        // 而本接口是看板大屏的唯一取数入口、匿名可达：以前直接 corp.getBaseUrl() 会抛 NPE，
        // 全局异常处理器又把 e.getMessage() 原样回给客户端，等于把内部类名和字段名贴在前台。
        AuthCorp corp = apiCorpMapper.selectCorpByAppId(definition.getAppId());
        if (corp == null) {
            throw new ServiceException("接口[" + definition.getApiName() + "]所属应用未配置公司，或该公司/应用已被删除");
        }
        String Token = redisCache.getCacheObject(APP_TOKEN_KEY_PREFIX + definition.getAppId());
        if (Token == null) {
            Token = getAccessToken(apiAppMapper.selectById(definition.getAppId()));
        }
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", Token);
        for (AuthParam apiParam : definition .getApiParamList()){
            paramMap.put(apiParam.getParamName(), apiParam.getDefaultValue());
        }
        List<?> list = esbTableService.getEsbTable(corp.getBaseUrl()+ definition.getApiUrl(), paramMap, null);
        return list;

    }

    /**
     * 接收 E10 统一认证中心 OAuth2 授权回调写入的一次性授权码。
     *
     * <p>回调入口从 redirect_uri?code=... 中解析 code 后调用本方法，按公司维度缓存，
     * 供后续 getAccessToken 换取访问令牌。E10 授权码一次性有效，重复换取须重新授权。</p>
     */
    @Override
    public void saveAuthCode(Long corpId, String code) {
        if (corpId == null) {
            throw new ServiceException("写入 E10 授权码失败：公司ID不能为空");
        }
        if (StringUtils.isBlank(code)) {
            throw new ServiceException("写入 E10 授权码失败：授权码不能为空");
        }
        redisCache.setCacheObject(CORP_CODE_KEY_PREFIX + corpId, StringUtils.trim(code),
                CORP_CODE_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public String getAccessToken(AuthInfo apps) {

        AuthCorp corp = apiCorpMapper.selectById(apps.getCorpId());
        if (corp == null) {
            throw new ServiceException("应用[" + apps.getAppName() + "]所属公司不存在或已删除，取不到令牌");
        }
        String code = redisCache.getCacheObject(CORP_CODE_KEY_PREFIX + corp.getId());
        if (StringUtils.isBlank(code)) {
            throw new ServiceException("尚未取得 E10 OAuth2 授权码，请先完成浏览器授权并由回调入口写入授权码");
        }
        String redirectUri = resolveRedirectUri(apps);
        // 库中 appSecret 为 ENC: 密文（存量明文行原样透传），换令牌前还原
        AccessTokenParam param = new AccessTokenParam(apps.getAppKey(),
                credentialCipher.decryptCompat(apps.getAppSecret()), GRANT_TYPE_AUTHORIZATION_CODE,
                code, redirectUri);
        AccessToken token = authService.getAuthAccessToken(param, corp.getBaseUrl(), null);
        if (token == null) {
            throw new ServiceException("换取访问令牌失败：平台[" + corp.getBaseUrl() + "]无响应或返回不是 JSON");
        }
        if (!E10_SUCCESS_CODE.equals(token.getCode())
                || (token.getStatus() != null && token.getStatus() != 200)) {
            log.error("换取访问令牌被 E10 拒绝：baseUrl={}, appId={}, code={}, status={}, msg={}",
                    corp.getBaseUrl(), apps.getId(), token.getCode(), token.getStatus(), token.getMsg());
            if (E10_CODE_INVALID_ERROR.equals(token.getCode())) {
                // 授权码已被 E10 判定失效，清掉缓存避免同一废码被反复重试
                redisCache.deleteObject(CORP_CODE_KEY_PREFIX + corp.getId());
            }
            throw new ServiceException("换取访问令牌失败：E10 返回[" + token.getCode() + "]" + token.getMsg());
        }
        String accessToken = token.getAccessToken();
        if (StringUtils.isBlank(accessToken)) {
            throw new ServiceException("换取访问令牌失败：E10 未返回 access_token");
        }
        // E10 授权码一次性有效：换取成功即消费缓存，后续刷新须重新走浏览器授权
        redisCache.deleteObject(CORP_CODE_KEY_PREFIX + corp.getId());
        // 可选加固：auth_config 配置了 expected_profile_id 时，校验令牌归属账号，防止他人授权码注入
        verifyProfileIfConfigured(apps, accessToken, corp);
        int expiresIn = token.getExpiresIn();
        if (expiresIn > 0) {
            redisCache.setCacheObject(APP_TOKEN_KEY_PREFIX + apps.getId(), accessToken, expiresIn, TimeUnit.SECONDS);
        } else {
            log.warn("平台未返回 expire，访问令牌按保守 TTL {}s 缓存：appId={}", FALLBACK_TOKEN_TTL_SECONDS, apps.getId());
            redisCache.setCacheObject(APP_TOKEN_KEY_PREFIX + apps.getId(), accessToken,
                    FALLBACK_TOKEN_TTL_SECONDS, TimeUnit.SECONDS);
        }
        return accessToken;
    }

    /** 从 auth_info.auth_config（扩展认证 JSON）中读取 E10 认证应用注册的回调地址 */
    private String resolveRedirectUri(AuthInfo apps) {
        String authConfig = apps.getAuthConfig();
        if (StringUtils.isBlank(authConfig)) {
            throw new ServiceException("应用[" + apps.getAppName() + "]未配置 E10 回调地址，请在 auth_config 中补充 redirect_uri");
        }
        try {
            JsonNode config = BoryJson.codec().readTree(authConfig);
            String redirectUri = config == null ? null : config.path(REDIRECT_URI_KEY).asString(null);
            if (StringUtils.isBlank(redirectUri)) {
                throw new ServiceException("应用[" + apps.getAppName() + "]的 auth_config 缺少 redirect_uri");
            }
            return StringUtils.trim(redirectUri);
        } catch (BoryJsonException e) {
            throw new ServiceException("应用[" + apps.getAppName() + "]的 auth_config 不是合法 JSON，无法读取 redirect_uri", e);
        }
    }

    /**
     * 可选加固：auth_config 配置 expected_profile_id 时，用刚换到的令牌调用 E10 profile 校验归属账号。
     * 未配置则跳过，保持现有存量应用行为不变；配置后不一致则拒绝缓存令牌。
     */
    private void verifyProfileIfConfigured(AuthInfo apps, String accessToken, AuthCorp corp) {
        String expectedProfileId = resolveExpectedProfileId(apps);
        if (StringUtils.isBlank(expectedProfileId)) {
            return;
        }
        JsonNode profile = authService.getProfile(accessToken, corp.getBaseUrl(), null);
        JsonNode codeNode = profile.get("code");
        String code = codeNode == null || codeNode.isNull() ? null : codeNode.asString();
        JsonNode statusNode = profile.get("status");
        Integer status = statusNode == null || statusNode.isNull() ? null : statusNode.asInt();
        JsonNode msgNode = profile.get("msg");
        String msg = msgNode == null || msgNode.isNull() ? null : msgNode.asString();
        if (!E10_SUCCESS_CODE.equals(code) || (status != null && status != 200)) {
            log.error("校验 E10 授权账号被拒绝：appId={}, code={}, status={}, msg={}",
                    apps.getId(), code, status, msg);
            throw new ServiceException("校验 E10 授权账号失败：E10 返回[" + code + "]" + msg);
        }
        JsonNode idNode = profile.get("id");
        String actualProfileId = idNode == null || idNode.isNull() ? null : idNode.asString();
        if (!expectedProfileId.equals(actualProfileId)) {
            log.error("E10 授权账号与配置不一致，拒绝缓存令牌：appId={}, expected={}, actual={}",
                    apps.getId(), expectedProfileId, actualProfileId);
            throw new ServiceException("E10 授权账号与配置的 expected_profile_id 不一致，已拒绝缓存该令牌");
        }
    }

    /** 读取 auth_config 中可选的 expected_profile_id，未配置返回 null */
    private String resolveExpectedProfileId(AuthInfo apps) {
        try {
            JsonNode config = BoryJson.codec().readTree(apps.getAuthConfig());
            String id = config == null ? null : config.path(EXPECTED_PROFILE_ID_KEY).asString(null);
            return StringUtils.isBlank(id) ? null : id.trim();
        } catch (BoryJsonException e) {
            throw new ServiceException("应用[" + apps.getAppName() + "]的 auth_config 不是合法 JSON，无法读取 expected_profile_id", e);
        }
    }
}
