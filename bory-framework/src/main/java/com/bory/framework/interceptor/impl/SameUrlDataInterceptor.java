package com.bory.framework.interceptor.impl;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import com.alibaba.fastjson2.JSON;
import com.bory.common.constant.CacheConstants;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.filter.RepeatedlyRequestWrapper;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.HttpHelper;
import com.bory.framework.interceptor.RepeatSubmitInterceptor;

/**
 * 判断请求url和数据是否和上一次相同，如果和上次相同，则是重复提交表单。
 * 窗口时长由 {@code @RepeatSubmit.interval()} 或拦截器默认值决定。
 *
 * <p>窗口在请求进入时写入，失败重试同样计入窗口（与 RuoYi 原实现一致）：
 * 内容完全相同的重试会看到「请勿重复提交」，改过内容或超过窗口后即可正常提交。</p>
 *
 * @author bory
 */
@Component
public class SameUrlDataInterceptor extends RepeatSubmitInterceptor
{
    public final String REPEAT_PARAMS = "repeatParams";

    public final String REPEAT_TIME = "repeatTime";

    // 令牌自定义标识
    @Value("${token.header}")
    private String header;

    @Autowired
    private RedisCache redisCache;

    @SuppressWarnings("unchecked")
    @Override
    public boolean isRepeatSubmit(HttpServletRequest request, int interval)
    {
        // 文件上传不按内容判重：不同文件的表单字段可能完全一样，而文件内容又不在
        // parameterMap 里，按内容比会把连续上传误判成重复提交。附件类接口的幂等
        // 交给业务层（例如按 SHA-256 去重）。
        if (StringUtils.startsWithIgnoreCase(request.getContentType(), MediaType.MULTIPART_FORM_DATA_VALUE))
        {
            return false;
        }

        String nowParams = "";
        if (request instanceof RepeatedlyRequestWrapper)
        {
            RepeatedlyRequestWrapper repeatedlyRequest = (RepeatedlyRequestWrapper) request;
            nowParams = HttpHelper.getBodyString(repeatedlyRequest);
        }

        // body参数为空，获取Parameter的数据
        if (StringUtils.isEmpty(nowParams))
        {
            nowParams = JSON.toJSONString(request.getParameterMap());
        }
        Map<String, Object> nowDataMap = new HashMap<String, Object>();
        nowDataMap.put(REPEAT_PARAMS, nowParams);
        nowDataMap.put(REPEAT_TIME, System.currentTimeMillis());

        // 方法 + 地址 + 查询串：同一个 URL 的 POST 与 PUT 是两次不同的操作，不能共用一个窗口
        String requestKey = request.getMethod() + ":" + request.getRequestURI()
                + "?" + StringUtils.trimToEmpty(request.getQueryString());

        // 唯一标识（请求标识 + 消息头里的令牌，区分不同用户）
        String cacheRepeatKey = CacheConstants.REPEAT_SUBMIT_KEY + requestKey
                + StringUtils.trimToEmpty(request.getHeader(header));

        Object sessionObj = redisCache.getCacheObject(cacheRepeatKey);
        if (sessionObj instanceof Map)
        {
            Map<String, Object> preDataMap = (Map<String, Object>) sessionObj;
            if (compareParams(nowDataMap, preDataMap) && compareTime(nowDataMap, preDataMap, interval))
            {
                return true;
            }
        }
        redisCache.setCacheObject(cacheRepeatKey, nowDataMap, interval, TimeUnit.MILLISECONDS);
        return false;
    }

    /**
     * 判断参数是否相同
     */
    private boolean compareParams(Map<String, Object> nowMap, Map<String, Object> preMap)
    {
        String nowParams = (String) nowMap.get(REPEAT_PARAMS);
        String preParams = (String) preMap.get(REPEAT_PARAMS);
        return nowParams != null && nowParams.equals(preParams);
    }

    /**
     * 判断两次间隔时间
     */
    private boolean compareTime(Map<String, Object> nowMap, Map<String, Object> preMap, int interval)
    {
        Object time1 = nowMap.get(REPEAT_TIME);
        Object time2 = preMap.get(REPEAT_TIME);
        if (time1 instanceof Long && time2 instanceof Long)
        {
            return ((Long) time1 - (Long) time2) < interval;
        }
        return false;
    }
}
