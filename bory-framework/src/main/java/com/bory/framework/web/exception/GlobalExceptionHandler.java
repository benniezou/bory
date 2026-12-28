package com.bory.framework.web.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Date;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.text.Convert;
import com.bory.common.exception.DemoModeException;
import com.bory.common.exception.ServiceException;
import com.bory.common.exception.base.BaseException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.html.EscapeUtil;

/**
 * 全局异常处理器
 *
 * 对外契约：业务提示走 ServiceException 的 message，其余异常的原始信息只进日志。
 * 早期版本把 e.getMessage() 直接回显，会把类名、Spring 内部提示、配置项名泄给调用方（DEF-009）。
 * 状态码语义统一在响应体的 code 字段，HTTP 状态仍固定 200——前端 utils/request.ts
 * 按 code 分支弹错，改 HTTP 状态会让全部接口的异常提示失效。
 *
 * @author bory
 */
@RestControllerAdvice
public class GlobalExceptionHandler
{
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 并发锁冲突：数据库锁等待/死锁，可刷新后重试 */
    public static final String BIZ_CONFLICT = "BIZ_CONFLICT";

    /** 状态无效：版本抢占失败或唯一键冲突，需刷新确认最新状态 */
    public static final String STATE_INVALID = "STATE_INVALID";

    /**
     * 权限校验异常
     */
    @ExceptionHandler(AccessDeniedException.class)
    public AjaxResult handleAccessDeniedException(AccessDeniedException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',权限校验失败'{}'", requestURI, e.getMessage());
        return AjaxResult.error(HttpStatus.FORBIDDEN, "没有权限，请联系管理员授权");
    }

    /**
     * 请求方式不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public AjaxResult handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException e,
            HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',不支持'{}'请求", requestURI, e.getMethod());
        return AjaxResult.error(HttpStatus.BAD_METHOD, String.format("接口不支持 %s 请求", e.getMethod()));
    }

    /**
     * 请求路径不存在：未命中任何 Handler 时由静态资源处理器抛出。
     *
     * 以前落到 handleException，返回 code=500 且 msg 为 "No static resource xxx for request 'yyy'"，
     * 既把「路径写错」伪装成「服务端故障」，又把 Spring 内部提示回显给调用方（DEF-009）。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public AjaxResult handleNoResourceFoundException(NoResourceFoundException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}'不存在", requestURI);
        return AjaxResult.error(HttpStatus.NOT_FOUND, "接口不存在：" + safeEcho(requestURI));
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(ServiceException.class)
    public AjaxResult handleServiceException(ServiceException e, HttpServletRequest request)
    {
        log.error(e.getMessage(), e);
        Integer code = e.getCode();
        return StringUtils.isNotNull(code) ? AjaxResult.error(code, e.getMessage()) : AjaxResult.error(e.getMessage());
    }

    /**
     * 用户信息异常（验证码错误/已失效、密码错误、账号锁定等）
     *
     * BaseException.getMessage() 是 i18n 键解析后的面向用户文案，原样下发；
     * 落到 RuntimeException 处理只会回「系统内部错误」，登录类错误全部失真。
     */
    @ExceptionHandler(BaseException.class)
    public AjaxResult handleBaseException(BaseException e, HttpServletRequest request)
    {
        String message = e.getMessage();
        if (StringUtils.isEmpty(message))
        {
            message = "操作失败";
        }
        log.warn("请求地址'{}',发生用户异常'{}':{}", request.getRequestURI(), e.getCode(), message);
        return AjaxResult.error(message);
    }
    
    /**
     * 数据库行锁等待超时或死锁：可重试的业务冲突，不按通用数据异常吞成 500。
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public AjaxResult handlePessimisticLockingFailureException(PessimisticLockingFailureException e,
            HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',数据库并发锁冲突.", requestURI, e);
        return AjaxResult.error(HttpStatus.CONFLICT, "数据正在被其他操作处理，请稍后刷新重试")
                .put(AjaxResult.BIZ_CODE_TAG, BIZ_CONFLICT);
    }

    /**
     * 乐观锁版本冲突：红冲等写路径按版本抢占失败，提示刷新最新数据。
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public AjaxResult handleOptimisticLockingFailureException(OptimisticLockingFailureException e,
            HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',数据库版本冲突.", requestURI, e);
        return AjaxResult.error(HttpStatus.CONFLICT, "数据已被其他操作修改，请刷新后重试")
                .put(AjaxResult.BIZ_CODE_TAG, STATE_INVALID);
    }

    /**
     * 唯一键冲突：幂等键/业务唯一键重复，视为状态冲突而非服务端故障。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public AjaxResult handleDuplicateKeyException(DuplicateKeyException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',数据库唯一键冲突.", requestURI, e);
        return AjaxResult.error(HttpStatus.CONFLICT, "数据已存在或状态已变化，请刷新后重试")
                .put(AjaxResult.BIZ_CODE_TAG, STATE_INVALID);
    }

    /**
     * 数据库异常
     */
    @ExceptionHandler(DataAccessException.class)
    public AjaxResult handleDataAccessException(DataAccessException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',发生数据异常.", requestURI, e);
        return AjaxResult.error("数据处理失败，请联系管理员");
    }

    /**
     * 请求路径中缺少必需的路径变量
     */
    @ExceptionHandler(MissingPathVariableException.class)
    public AjaxResult handleMissingPathVariableException(MissingPathVariableException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}'缺少必需的路径变量'{}'", requestURI, e.getVariableName());
        return AjaxResult.error(HttpStatus.BAD_REQUEST,
                String.format("请求路径中缺少必需的路径变量[%s]", e.getVariableName()));
    }

    /**
     * 请求参数类型不匹配（含「路径段转不成主键类型」：GET /site/list 被 /{id} 吞掉）。
     *
     * 对外只说明「哪个参数、期望什么、实际传了什么」，不再回显 java.lang.Long 这类内部类型名。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public AjaxResult handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',参数[{}]类型不匹配，要求类型'{}'", requestURI, e.getName(),
                e.getRequiredType() == null ? "未知" : e.getRequiredType().getName());
        return AjaxResult.error(HttpStatus.BAD_REQUEST, String.format("请求参数 [%s] 格式不正确，期望%s，实际值：'%s'",
                e.getName(), friendlyTypeName(e.getRequiredType()), safeEcho(e.getValue())));
    }

    /**
     * 拦截未知的运行时异常。
     *
     * 对外固定文案：e.getMessage() 常带内部实现细节，回显属于信息泄露；定位看日志（堆栈已落）。
     * 需要展示给用户的提示必须走 ServiceException，不要靠 RuntimeException 传话。
     */
    @ExceptionHandler(RuntimeException.class)
    public AjaxResult handleRuntimeException(RuntimeException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',发生未知异常.", requestURI, e);
        return AjaxResult.error("系统内部错误，请联系管理员");
    }

    /**
     * 系统异常
     */
    @ExceptionHandler(Exception.class)
    public AjaxResult handleException(Exception e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',发生系统异常.", requestURI, e);
        return AjaxResult.error("系统内部错误，请联系管理员");
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(BindException.class)
    public AjaxResult handleBindException(BindException e)
    {
        log.error(e.getMessage(), e);
        String message = e.getAllErrors().get(0).getDefaultMessage();
        return AjaxResult.error(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Object handleMethodArgumentNotValidException(MethodArgumentNotValidException e)
    {
        log.error(e.getMessage(), e);
        String message = e.getBindingResult().getFieldError().getDefaultMessage();
        return AjaxResult.error(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * 方法参数级校验失败（@Validated 标注在类上时对 @RequestParam/@PathVariable 生效）。
     * Q126：补 dataproc 域写接口的入参校验映射，违规信息只回显第一条提示，不外泄结构。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public AjaxResult handleConstraintViolationException(ConstraintViolationException e)
    {
        log.error(e.getMessage(), e);
        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(ConstraintViolation::getMessage)
                .orElse("请求参数校验失败");
        return AjaxResult.error(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Spring 6.1+ 内建方法校验（无 @Validated 时的参数级约束走此异常），同样映射为 400 业务码。
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public AjaxResult handleHandlerMethodValidationException(HandlerMethodValidationException e)
    {
        log.error(e.getMessage(), e);
        String message = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream())
                .map(error -> error.getDefaultMessage() != null ? error.getDefaultMessage() : "请求参数校验失败")
                .findFirst()
                .orElse("请求参数校验失败");
        return AjaxResult.error(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * 演示模式异常
     */
    @ExceptionHandler(DemoModeException.class)
    public AjaxResult handleDemoModeException(DemoModeException e)
    {
        return AjaxResult.error("演示模式，不允许操作");
    }

    /**
     * 把 Java 类型名翻译成调用方能看懂的词，避免把内部类名回显出去。
     * 先判 Boolean 再判 primitive：boolean 也是 primitive，顺序反了会被写成「数字」。
     */
    private static String friendlyTypeName(Class<?> type)
    {
        if (type == null)
        {
            return "合法值";
        }
        if (type == Boolean.class || type == boolean.class)
        {
            return "布尔值";
        }
        if (type.isPrimitive() || Number.class.isAssignableFrom(type))
        {
            return "数字";
        }
        if (Date.class.isAssignableFrom(type))
        {
            return "日期";
        }
        return "合法值";
    }

    /** 回显调用方入参：清除 HTML 标签并截断长串，避免提示被超长值或标签撑变形 */
    private static String safeEcho(Object value)
    {
        String text = Convert.toStr(value);
        if (StringUtils.isEmpty(text))
        {
            return "";
        }
        String clean = EscapeUtil.clean(text);
        if (clean == null)
        {
            clean = "";
        }
        return clean.length() > 50 ? clean.substring(0, 50) + "..." : clean;
    }
}
