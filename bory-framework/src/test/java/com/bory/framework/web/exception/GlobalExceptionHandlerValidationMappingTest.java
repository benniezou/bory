package com.bory.framework.web.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;

/**
 * Q126/SEC-004：入参校验异常 → 业务错误码映射单测。
 * <p>
 * 校验类异常（BindException / MethodArgumentNotValidException / ConstraintViolationException）
 * 统一映射为 code=400 + 首条中文提示；HTTP 状态仍为 200（前端按 body.code 分支，见类注释）。
 */
class GlobalExceptionHandlerValidationMappingTest
{
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    /** 仅用于构造 MethodArgumentNotValidException 的宿主方法 */
    static class Holder
    {
        public void handle(String dummy)
        {
        }
    }

    private static AjaxResult errorOf(Object result)
    {
        return assertInstanceOf(AjaxResult.class, result);
    }

    @Test
    @DisplayName("@Valid 请求体校验失败 → code=400 + 首条提示")
    void methodArgumentNotValidMapsToBadRequest() throws Exception
    {
        Method method = Holder.class.getMethod("handle", String.class);
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "dispatchSource");
        binding.addError(new FieldError("dispatchSource", "code", "数据源编码不能为空"));
        MethodArgumentNotValidException e =
                new MethodArgumentNotValidException(new MethodParameter(method, 0), binding);

        AjaxResult r = errorOf(handler.handleMethodArgumentNotValidException(e));
        assertEquals(HttpStatus.BAD_REQUEST, r.get(AjaxResult.CODE_TAG));
        assertEquals("数据源编码不能为空", r.get(AjaxResult.MSG_TAG));
    }

    @Test
    @DisplayName("表单绑定校验失败(BindException) → code=400")
    void bindExceptionMapsToBadRequest()
    {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "authCorp");
        binding.addError(new FieldError("authCorp", "corpName", "公司名称不能为空"));
        BindException e = new BindException(binding);

        AjaxResult r = handler.handleBindException(e);
        assertEquals(HttpStatus.BAD_REQUEST, r.get(AjaxResult.CODE_TAG));
        assertEquals("公司名称不能为空", r.get(AjaxResult.MSG_TAG));
    }

    /** 最小桩：映射逻辑只消费 getMessage()，其余成员不会被触达 */
    private static ConstraintViolation<?> violationOf(String message)
    {
        return new ConstraintViolation<Object>()
        {
            @Override
            public String getMessage()
            {
                return message;
            }

            @Override
            public String getMessageTemplate()
            {
                return message;
            }

            @Override
            public Object getRootBean()
            {
                return null;
            }

            @Override
            public Class<Object> getRootBeanClass()
            {
                return Object.class;
            }

            @Override
            public Object getLeafBean()
            {
                return null;
            }

            @Override
            public Object[] getExecutableParameters()
            {
                return new Object[0];
            }

            @Override
            public Object getExecutableReturnValue()
            {
                return null;
            }

            @Override
            public Path getPropertyPath()
            {
                return null;
            }

            @Override
            public Object getInvalidValue()
            {
                return null;
            }

            @Override
            public jakarta.validation.metadata.ConstraintDescriptor<?> getConstraintDescriptor()
            {
                throw new UnsupportedOperationException();
            }

            @Override
            public <U> U unwrap(Class<U> type)
            {
                throw new UnsupportedOperationException();
            }
        };
    }

    @Test
    @DisplayName("参数级校验失败(ConstraintViolationException) → code=400 + 首条提示")
    void constraintViolationMapsToBadRequest()
    {
        Set<ConstraintViolation<?>> violations =
                Collections.singleton(violationOf("看板编码不能为空"));
        ConstraintViolationException e = new ConstraintViolationException(violations);

        AjaxResult r = handler.handleConstraintViolationException(e);
        assertEquals(HttpStatus.BAD_REQUEST, r.get(AjaxResult.CODE_TAG));
        assertEquals("看板编码不能为空", r.get(AjaxResult.MSG_TAG));
    }

    @Test
    @DisplayName("空违规集合兜底为通用提示，不回显内部信息")
    void constraintViolationEmptyFallsBack()
    {
        ConstraintViolationException e = new ConstraintViolationException(Collections.emptySet());
        AjaxResult r = handler.handleConstraintViolationException(e);
        assertEquals(HttpStatus.BAD_REQUEST, r.get(AjaxResult.CODE_TAG));
        assertEquals("请求参数校验失败", r.get(AjaxResult.MSG_TAG));
    }
}
