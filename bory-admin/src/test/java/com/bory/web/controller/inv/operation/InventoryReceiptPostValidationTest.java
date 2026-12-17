package com.bory.web.controller.inv.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.exception.GlobalExceptionHandler;
import com.bory.inventory.domain.dto.ReceiptPostRequest;
import com.bory.inventory.service.IStockReceiptService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * C-01 切片：入库单过账请求 DTO 校验。
 * 非法超长 requestId 在 Controller 入口拦截为 400，未触达 Service；空 body/缺省 requestId 仍走原幂等回退语义。
 */
class InventoryReceiptPostValidationTest
{
    private static final String OVERSIZE_MESSAGE = "过账幂等请求号长度不能超过64个字符";

    private IStockReceiptService stockReceiptService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        stockReceiptService = mock(IStockReceiptService.class);
        InventoryReceiptController controller = new InventoryReceiptController();
        ReflectionTestUtils.setField(controller, "stockReceiptService", stockReceiptService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        User user = new User();
        user.setUserName("tester");
        LoginUser loginUser = new LoginUser(user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("post 端点声明 @Valid 且保留请求体可选")
    void postEndpointDeclaresValidAndKeepsBodyOptional() throws Exception
    {
        Method post = InventoryReceiptController.class.getMethod("post", Long.class, ReceiptPostRequest.class);
        Parameter body = post.getParameters()[1];

        assertTrue(Arrays.stream(body.getAnnotations()).anyMatch(a -> a instanceof Valid),
                "过账请求 DTO 需挂 @Valid 触发约束校验");
        RequestBody requestBody = body.getAnnotation(RequestBody.class);
        assertNotNull(requestBody);
        assertFalse(requestBody.required(), "不传请求体时仍应允许退化按单据固定幂等键过账");
    }

    @Test
    @DisplayName("requestId 约束矩阵：空/64 字符合法，65 字符被拒")
    void requestIdSizeConstraintBoundaries()
    {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ReceiptPostRequest request = new ReceiptPostRequest();
        assertTrue(validator.validate(request).isEmpty(), "不传 requestId 应合法");

        request.setRequestId("");
        assertTrue(validator.validate(request).isEmpty(), "空串由 Service 退化为 POST-{id}");

        request.setRequestId("a".repeat(64));
        assertTrue(validator.validate(request).isEmpty(), "恰达列宽上限 64 应合法");

        request.setRequestId("a".repeat(65));
        Set<ConstraintViolation<ReceiptPostRequest>> violations = validator.validate(request);
        assertEquals(1, violations.size());
        assertEquals(OVERSIZE_MESSAGE, violations.iterator().next().getMessage());
    }

    @Test
    @DisplayName("超长 requestId 返回 code=400 中文提示，Service 未被调用")
    void oversizedRequestIdRejectedBeforeService() throws Exception
    {
        mockMvc.perform(post("/inv/receipt/9/post")
                        .contentType("application/json")
                        .content("{\"requestId\":\"" + "a".repeat(65) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value(OVERSIZE_MESSAGE));

        verify(stockReceiptService, never()).postReceipt(eq(9L), nullable(ReceiptPostRequest.class), eq("tester"));
    }

    @Test
    @DisplayName("合法 requestId 原样传入 Service，响应语义不变")
    void validRequestIdDelegatesToService() throws Exception
    {
        when(stockReceiptService.postReceipt(eq(9L), nullable(ReceiptPostRequest.class), eq("tester")))
                .thenReturn(2);

        mockMvc.perform(post("/inv/receipt/9/post")
                        .contentType("application/json")
                        .content("{\"requestId\":\"" + "a".repeat(64) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.msg").value("过账成功"))
                .andExpect(jsonPath("$.data").value(2));

        org.mockito.ArgumentCaptor<ReceiptPostRequest> captor =
                org.mockito.ArgumentCaptor.forClass(ReceiptPostRequest.class);
        verify(stockReceiptService).postReceipt(eq(9L), captor.capture(), eq("tester"));
        assertEquals("a".repeat(64), captor.getValue().getRequestId());
    }

    @Test
    @DisplayName("空 body 仍按原语义调用 Service（requestId 退化为 POST-{id}）")
    void emptyBodyKeepsFallbackSemantics() throws Exception
    {
        when(stockReceiptService.postReceipt(eq(9L), nullable(ReceiptPostRequest.class), eq("tester")))
                .thenReturn(1);

        mockMvc.perform(post("/inv/receipt/9/post"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(1));

        verify(stockReceiptService).postReceipt(eq(9L), isNull(), eq("tester"));
    }

    @Test
    @DisplayName("空 JSON 对象仍按原语义调用 Service")
    void emptyJsonObjectKeepsFallbackSemantics() throws Exception
    {
        when(stockReceiptService.postReceipt(eq(9L), nullable(ReceiptPostRequest.class), eq("tester")))
                .thenReturn(1);

        mockMvc.perform(post("/inv/receipt/9/post")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(1));

        org.mockito.ArgumentCaptor<ReceiptPostRequest> captor =
                org.mockito.ArgumentCaptor.forClass(ReceiptPostRequest.class);
        verify(stockReceiptService).postReceipt(eq(9L), captor.capture(), eq("tester"));
        assertNotNull(captor.getValue());
        assertEquals(null, captor.getValue().getRequestId());
    }
}
