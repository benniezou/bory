package com.bory.framework.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.LinkedHashMap;
import java.util.Map;

import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonCodec;
import com.bory.common.json.BoryJsonMappers;
import com.bory.common.utils.RepeatSubmitUtils;
import com.bory.common.utils.ServletUtils;
import com.bory.common.utils.StringUtils;
import com.bory.framework.interceptor.RepeatSubmitInterceptor;
import com.bory.framework.security.handle.AuthenticationEntryPointImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.method.HandlerMethod;
import tools.jackson.databind.json.JsonMapper;

/**
 * fastjson2 迁移 B1 验收（B6 起为固定契约）：安全链直接写响应体的四个站点走 BoryJsonCodec，
 * 不含 Long 的响应体固定为既定 wire 字面量；含 Long 的 AjaxResult 与安全链外的主链路
 * （Spring 管理的 JsonMapper 同一规则工厂）序列化一致。
 */
class SecurityChainJsonEquivalenceTest
{
    private static final BoryJsonCodec CODEC = BoryJson.codec();

    /** 主链路 mapper：与 JacksonConfig 定制器同一工厂（BoryJsonMappers.apply） */
    private static final JsonMapper WEB = BoryJsonMappers.apply(JsonMapper.builder()).build();

    private static final String UNAUTHORIZED_BODY =
            "{\"msg\":\"请求访问：/system/user/list，认证失败，无法访问系统资源\",\"code\":401}";

    private static final String PASSWORD_BLOCK_BODY =
            "{\"msg\":\"首次登录须修改初始密码后方可继续操作\",\"code\":403}";

    private static final String REPEAT_SUBMIT_BODY =
            "{\"msg\":\"不允许重复提交，请稍候再试\",\"code\":429}";

    @Test
    void 安全链四种响应体字节符合既定契约()
    {
        assertEquals(UNAUTHORIZED_BODY, CODEC.toJson(
                AjaxResult.error(HttpStatus.UNAUTHORIZED, StringUtils.format("请求访问：{}，认证失败，无法访问系统资源", "/system/user/list"))),
                "401 认证失败响应体");

        assertEquals(PASSWORD_BLOCK_BODY, CODEC.toJson(
                AjaxResult.error(HttpStatus.FORBIDDEN, "首次登录须修改初始密码后方可继续操作")), "403 首次改密响应体");

        assertEquals(REPEAT_SUBMIT_BODY, CODEC.toJson(
                AjaxResult.error(HttpStatus.TOO_MANY_REQUESTS, RepeatSubmitInterceptor.DEFAULT_MESSAGE)), "429 重复提交响应体");

        assertEquals("{\"msg\":\"退出成功\",\"code\":200}", CODEC.toJson(AjaxResult.success("退出成功")), "登出响应体");
    }

    @Test
    void 防重键参数映射序列化符合既定契约()
    {
        Map<String, String[]> params = new LinkedHashMap<>();
        params.put("name", new String[] { "张三", "a\"b" });
        params.put("id", new String[] { "1" });
        params.put("empty", new String[0]);
        assertEquals("{\"name\":[\"张三\",\"a\\\"b\"],\"id\":[\"1\"],\"empty\":[]}", CODEC.toJson(params));
    }

    @Test
    void 含Long的AjaxResult安全链与主链路序列化一致_且Long为字符串()
    {
        AjaxResult result = AjaxResult.success(1987654321098765432L);
        String viaCodec = CODEC.toJson(result);
        String viaWeb = WEB.writeValueAsString(result);
        assertEquals(viaWeb, viaCodec, "两处序列化一致（无 null 值时逐字节）");
        assertEquals("{\"msg\":\"操作成功\",\"code\":200,\"data\":\"1987654321098765432\"}", viaCodec,
                "Long 输出为字符串");
    }

    @Test
    void 认证入口端点写出的响应体符合既定契约() throws Exception
    {
        AuthenticationEntryPointImpl entryPoint = new AuthenticationEntryPointImpl();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/system/user/list");
        MockHttpServletResponse response = new MockHttpServletResponse();
        entryPoint.commence(request, response, new InsufficientAuthenticationException("unauthorized"));

        assertEquals(UNAUTHORIZED_BODY, response.getContentAsString());
    }

    @Test
    void 重复提交拦截器写出的响应体符合既定契约() throws Exception
    {
        RepeatSubmitInterceptor interceptor = new RepeatSubmitInterceptor()
        {
            @Override
            public boolean isRepeatSubmit(HttpServletRequest request, int interval)
            {
                return true;
            }
        };
        HandlerMethod handlerMethod = new HandlerMethod(new Object(), Object.class.getMethod("toString"));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/system/demo/submit");
        request.addHeader(RepeatSubmitUtils.HEADER_NO_DUPLICATE_SUBMIT, "true");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handlerMethod));
        assertEquals(REPEAT_SUBMIT_BODY, response.getContentAsString());
    }

    @Test
    void Jwt过滤器403端点写出响应体符合既定契约() throws Exception
    {
        // renderString 的字符集与写出行为由 ServletUtils 统一，这里锁定其与新 codec 的配合
        MockHttpServletResponse response = new MockHttpServletResponse();
        String body = CODEC.toJson(AjaxResult.error(HttpStatus.FORBIDDEN, "首次登录须修改初始密码后方可继续操作"));
        assertEquals(PASSWORD_BLOCK_BODY, body);
        ServletUtils.renderString(response, body);
        assertEquals(PASSWORD_BLOCK_BODY, response.getContentAsString());
    }
}
