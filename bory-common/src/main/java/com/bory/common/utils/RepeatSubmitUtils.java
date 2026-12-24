package com.bory.common.utils;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 重复提交防护的策略判定（DEF-006）。
 *
 * <p>服务端以 {@code @RepeatSubmit} 注解为准，客户端再通过请求头
 * {@value #HEADER_NO_DUPLICATE_SUBMIT} 显式声明「本次写操作参与防重」。
 * 两者是「或」的关系：注解保证脚本、第三方客户端等不带请求头的调用同样受保护；
 * 请求头保证后续新增的写接口即使漏加注解，前端标记也能兜住。</p>
 *
 * <p>请求头只能增加保护、不能关闭保护：值不是 true 或干脆不发送，
 * 都只是退回到「仅注解生效」，不会绕过已加注解的接口。</p>
 */
public class RepeatSubmitUtils
{
    /** 前端声明「本次写操作参与防重」的请求头 */
    public static final String HEADER_NO_DUPLICATE_SUBMIT = "X-No-Duplicate-Submit";

    /** 写方法：只有这些方法会被请求头触发防重，GET 等读方法永不拦截 */
    private static final Set<String> WRITE_METHODS =
            new HashSet<String>(Arrays.asList("POST", "PUT", "DELETE", "PATCH"));

    private RepeatSubmitUtils()
    {
    }

    /**
     * 是否写方法（决定请求头能否触发防重）
     */
    public static boolean isWriteMethod(String httpMethod)
    {
        return httpMethod != null && WRITE_METHODS.contains(httpMethod.toUpperCase(Locale.ROOT));
    }

    /**
     * 请求头是否显式要求防重：只认 true（忽略大小写与首尾空白）
     */
    public static boolean isClientMarked(String httpMethod, String headerValue)
    {
        return isWriteMethod(httpMethod) && "true".equalsIgnoreCase(StringUtils.trim(headerValue));
    }

    /**
     * 是否需要做防重判定：方法上有注解，或客户端显式标记
     */
    public static boolean isProtectRequired(String httpMethod, String headerValue, boolean annotated)
    {
        return annotated || isClientMarked(httpMethod, headerValue);
    }
}
