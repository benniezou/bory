package com.bory.dataproc.service.impl;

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
import com.bory.weaver.pojo.auth.params.CodeParam;
import com.bory.weaver.pojo.auth.res.AccessToken;
import com.bory.weaver.pojo.auth.res.Code;
import org.slf4j.Logger;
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
    /** 平台未返回 expire_in 时的保守令牌 TTL，避免令牌永久驻留 */
    private static final int FALLBACK_TOKEN_TTL_SECONDS = 300;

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

    private String  getApiCode(AuthCorp corp) {
        CodeParam codeParam = new CodeParam(corp.getCorpId(), "code", "");
        // 上游不通时这条链路不抛异常：sendGet 返回 null，parseObject(null) 也返回 null，
        // 于是 .getCode() 是 NPE。/forms/list/* 匿名可达，异常文案会被原样回给浏览器。
        Code codeRes = authService.getAuthCode(codeParam, corp.getBaseUrl(), null);
        if (codeRes == null) {
            throw new ServiceException("获取授权码失败：平台[" + corp.getBaseUrl() + "]无响应或返回不是 JSON");
        }
        String code = codeRes.getCode();
        if (StringUtils.isBlank(code)) {
            log.error("获取授权码被平台拒绝：baseUrl={}, corpId={}, errcode={}, errmsg={}",
                    corp.getBaseUrl(), corp.getCorpId(), codeRes.getErrcode(), codeRes.getErrmsg());
            throw new ServiceException("获取授权码失败：平台拒绝了授权请求，请检查公司ID与应用配置");
        }
        redisCache.setCacheObject(CORP_CODE_KEY_PREFIX + corp.getId(), code, 595, TimeUnit.SECONDS);
        return code;
    }


    public String getAccessToken(AuthInfo apps) {

        AuthCorp corp = apiCorpMapper.selectById(apps.getCorpId());
        if (corp == null) {
            throw new ServiceException("应用[" + apps.getAppName() + "]所属公司不存在或已删除，取不到令牌");
        }
        String code = redisCache.getCacheObject(CORP_CODE_KEY_PREFIX + corp.getId());
        if (code == null) {
            code=getApiCode(corp);
        }
        // 库中 appSecret 为 ENC: 密文（存量明文行原样透传），换令牌前还原
        AccessTokenParam param = new AccessTokenParam(apps.getAppKey(),
                credentialCipher.decryptCompat(apps.getAppSecret()), "authorization_code", code);
        AccessToken token = authService.getAuthAccessToken(param, corp.getBaseUrl(),null);
        if (token == null) {
            throw new ServiceException("换取访问令牌失败：平台[" + corp.getBaseUrl() + "]无响应或返回不是 JSON");
        }
        String accessToken = token.getAccessToken();
        if (StringUtils.isBlank(accessToken)) {
            log.error("换取访问令牌被平台拒绝：baseUrl={}, appId={}, errcode={}, errmsg={}",
                    corp.getBaseUrl(), apps.getId(), token.getErrcode(), token.getErrmsg());
            throw new ServiceException("换取访问令牌失败：平台拒绝了令牌请求，请检查应用Key/Secret与授权码");
        }
        if (token.getExpiresIn() > 0) {
            redisCache.setCacheObject(APP_TOKEN_KEY_PREFIX + apps.getId(), accessToken, token.getExpiresIn(), TimeUnit.SECONDS);
        } else {
            log.warn("平台未返回 expire_in，访问令牌按保守 TTL {}s 缓存：appId={}", FALLBACK_TOKEN_TTL_SECONDS, apps.getId());
            redisCache.setCacheObject(APP_TOKEN_KEY_PREFIX + apps.getId(), accessToken, FALLBACK_TOKEN_TTL_SECONDS, TimeUnit.SECONDS);
        }
        return accessToken;
    }
}
