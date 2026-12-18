package com.bory.web.controller.dataproc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.service.IDispatchSourceService;
import com.bory.framework.web.exception.GlobalExceptionHandler;
import com.bory.web.controller.dataproc.dispatch.DispatchSourceController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class DispatchSourceTestConnectionValidationTest
{
    private IDispatchSourceService sourceService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        sourceService = mock(IDispatchSourceService.class);
        DispatchSourceController controller = new DispatchSourceController();
        ReflectionTestUtils.setField(controller, "sysSourceService", sourceService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("testConnection 拦截非法端口且不触达服务")
    void testConnectionRejectsInvalidPortBeforeService() throws Exception
    {
        mockMvc.perform(post("/dispatch/source/testConnection")
                        .contentType("application/json")
                        .content("{\"code\":\"\",\"name\":\"\",\"dbType\":\"MYSQL\",\"host\":\"127.0.0.1\",\"port\":70000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("端口号不能大于65535"));

        verify(sourceService, never()).testConnection(any(DispatchSource.class));
    }

    @Test
    @DisplayName("testConnection 拦截超长主机地址")
    void testConnectionRejectsOversizedHost() throws Exception
    {
        String host = "a".repeat(129);

        mockMvc.perform(post("/dispatch/source/testConnection")
                        .contentType("application/json")
                        .content("{\"dbType\":\"MYSQL\",\"host\":\"" + host + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("主机地址不能超过128个字符"));

        verify(sourceService, never()).testConnection(any(DispatchSource.class));
    }

    @Test
    @DisplayName("testConnection 允许未保存实体的空编码空名称试算")
    void testConnectionAllowsUnsavedSourceWithBlankCodeAndName() throws Exception
    {
        when(sourceService.testConnection(any(DispatchSource.class)))
                .thenReturn(Map.of("success", true, "message", "连接成功"));

        mockMvc.perform(post("/dispatch/source/testConnection")
                        .contentType("application/json")
                        .content("{\"code\":\"\",\"name\":\"\",\"dbType\":\"MYSQL\",\"host\":\"127.0.0.1\",\"port\":3306}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.success").value(true));

        verify(sourceService).testConnection(any(DispatchSource.class));
    }
}
