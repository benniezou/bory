package com.bory.web.controller.dataproc.outbound;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.IApiOutboundAllowlistService;
import com.bory.dataproc.outbound.service.IApiOutboundTaskService;
import com.bory.framework.web.exception.GlobalExceptionHandler;

/**
 * B-4：外呼两个 controller 的投递请求体声明式校验（1226 台账）。
 *
 * <p>校验放在绑定层而不是 {@code toSubmission} 手写字判空：前者让缺必填在进业务代码之前
 * 就变成契约级 400，{@code toSubmission} 里的判空保留作直接调用路径（内部注入）的兜底。
 *
 * <p>两套响应口径分开断言，是这两个端点最大的差异面：
 * 运维端走 {@code GlobalExceptionHandler}（HTTP 200 + body.code=400，前端拦截器按 body 报错），
 * 机器端走控制器自己的 problem+json（真实 400 + RFC 9457，对端按状态码决定重试）。
 *
 * @author bory
 */
@DisplayName("外呼投递请求体校验：缺必填 → 400 且 message 来自注解")
class OutboundSubmitBodyValidationTest
{
    private ApiOutboundFacade facade;

    private MockMvc opsMvc;

    private MockMvc openApiMvc;

    @BeforeEach
    void setUp()
    {
        facade = mock(ApiOutboundFacade.class);
        IApiOutboundTaskService taskService = mock(IApiOutboundTaskService.class);
        IApiOutboundAllowlistService allowlistService = mock(IApiOutboundAllowlistService.class);
        opsMvc = MockMvcBuilders
                .standaloneSetup(new ApiOutboundTaskController(taskService, facade, allowlistService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        OutboundOpenApiController openApiController = new OutboundOpenApiController(facade, taskService,
                mock(OutboundOpenApiGuard.class));
        openApiMvc = MockMvcBuilders.standaloneSetup(openApiController).build();
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("运维 submit 缺 url：400，提示来自 @NotBlank 注解，门面不被触达")
    void opsSubmitRejectsBlankUrl() throws Exception
    {
        loginAsOps();
        opsMvc.perform(post("/outbound/task/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenantId\":\"T_WEB\",\"idempotencyKey\":\"K-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("url 不能为空"));
        verify(facade, never()).submit(any());
    }

    @Test
    @DisplayName("运维 submit 缺 tenantId：同样在绑定层拦下")
    void opsSubmitRejectsMissingTenant() throws Exception
    {
        loginAsOps();
        opsMvc.perform(post("/outbound/task/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://partner.example.com/hook\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("tenantId 不能为空"));
        verify(facade, never()).submit(any());
    }

    @Test
    @DisplayName("运维 submit 合法请求不受校验影响，照常投递")
    void opsSubmitAcceptsValidPayload() throws Exception
    {
        loginAsOps();
        ApiOutboundTask task = new ApiOutboundTask();
        task.setTaskId(1234567890123456789L);
        task.setStatus("PENDING");
        when(facade.submit(any())).thenReturn(task);

        opsMvc.perform(post("/outbound/task/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenantId\":\"T_WEB\",\"url\":\"https://partner.example.com/hook\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.taskId").value("1234567890123456789"));
        verify(facade).submit(any());
    }

    @Test
    @DisplayName("机器端 /tasks 缺 url：真实 400 + problem+json，detail 来自注解")
    void openApiTasksRejectsBlankUrl() throws Exception
    {
        openApiMvc.perform(post("/api/v1/outbound/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bizType\":\"MES\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("url 不能为空"));
        verify(facade, never()).submit(any());
    }

    @Test
    @DisplayName("机器端 /execute 缺 url：同一收口，不落到全局处理器的 200+code 口径")
    void openApiExecuteRejectsBlankUrl() throws Exception
    {
        openApiMvc.perform(post("/api/v1/outbound/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.detail").value("url 不能为空"));
        verify(facade, never()).submitAndExecute(any());
    }

    /**
     * 校验失败发生在进方法体之前，{@code SecurityUtils.getUsername()} 根本不会被调用；
     * 但合法路径用例要过它，所以这里给一个最小登录态。
     */
    private static void loginAsOps()
    {
        User user = new User();
        user.setUserId(1L);
        user.setUserName("ops-tester");
        LoginUser loginUser = new LoginUser(1L, 100L, user, Set.of("system:outbound:submit"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
