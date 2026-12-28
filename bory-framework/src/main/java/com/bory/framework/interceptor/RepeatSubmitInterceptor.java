package com.bory.framework.interceptor;

import java.lang.reflect.Method;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonCodec;
import com.bory.common.utils.RepeatSubmitUtils;
import com.bory.common.utils.ServletUtils;

/**
 * 防止重复提交拦截器
 *
 * <p>判定入口有两条，命中任意一条即做防重：方法上的 {@link RepeatSubmit} 注解，
 * 或请求头 {@link RepeatSubmitUtils#HEADER_NO_DUPLICATE_SUBMIT} 为 true（仅写方法）。
 * 前一条保证脚本、第三方客户端等不带请求头的调用同样受保护；后一条是前端
 * 全局标记，让新增写接口即使漏加注解也能被兜住。请求头只能增加保护，不能关闭保护。</p>
 *
 * @author bory
 */
@Component
public abstract class RepeatSubmitInterceptor implements HandlerInterceptor
{
    /** 未加注解、仅由请求头触发时使用的默认窗口（毫秒） */
    public static final int DEFAULT_INTERVAL = 5000;

    /** 未加注解、仅由请求头触发时使用的默认提示 */
    public static final String DEFAULT_MESSAGE = "不允许重复提交，请稍候再试";

    /** 容器内由 Spring 替换为托管 codec；默认实例保证直接 new 的单测路径可用（fastjson2迁移 B1） */
    @Autowired
    protected BoryJsonCodec jsonCodec = BoryJson.codec();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception
    {
        if (handler instanceof HandlerMethod)
        {
            // 携带业务幂等键的写请求交由 IdempotencyInterceptor 处理：同键超时重试需要
            // 回放已成功结果或继续等待在途请求，不能被 5 秒内容窗口误拦成重复提交。
            if (RepeatSubmitUtils.hasIdempotencyKey(request.getMethod(),
                    request.getHeader(RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY)))
            {
                return true;
            }
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            Method method = handlerMethod.getMethod();
            RepeatSubmit annotation = method.getAnnotation(RepeatSubmit.class);
            String headerValue = request.getHeader(RepeatSubmitUtils.HEADER_NO_DUPLICATE_SUBMIT);
            if (RepeatSubmitUtils.isProtectRequired(request.getMethod(), headerValue, annotation != null))
            {
                int interval = annotation == null ? DEFAULT_INTERVAL : annotation.interval();
                if (this.isRepeatSubmit(request, interval))
                {
                    // 用 429 而不是 500：重复提交是客户端节奏问题，不是服务端故障。
                    // 前端 errorCode 未映射 429，会落到 res.data.msg 弹出后端文案。
                    String message = annotation == null ? DEFAULT_MESSAGE : annotation.message();
                    AjaxResult ajaxResult = AjaxResult.error(HttpStatus.TOO_MANY_REQUESTS, message);
                    ServletUtils.renderString(response, jsonCodec.toJson(ajaxResult));
                    return false;
                }
            }
            return true;
        }
        else
        {
            return true;
        }
    }

    /**
     * 验证是否重复提交由子类实现具体的防重复提交的规则
     *
     * @param request 请求信息
     * @param interval 防重窗口（毫秒），来自注解或默认值
     * @return 结果
     * @throws Exception
     */
    public abstract boolean isRepeatSubmit(HttpServletRequest request, int interval);
}
