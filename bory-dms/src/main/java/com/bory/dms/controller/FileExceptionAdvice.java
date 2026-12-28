package com.bory.dms.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;

/**
 * 统一文件模块局部异常处理：对外只返回错误码与业务说明，不暴露磁盘路径、堆栈或存储凭据。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.bory.dms.controller")
public class FileExceptionAdvice
{
    private static final Logger log = LoggerFactory.getLogger(FileExceptionAdvice.class);

    @ExceptionHandler(FileException.class)
    public AjaxResult handleFileException(FileException e, HttpServletRequest request)
    {
        FileErrorCode code = e.getErrorCode();
        log.warn("请求地址'{}'，文件操作失败[{}]：{}", request.getRequestURI(), code.getCode(), e.getMessage());
        return AjaxResult.error(code.getHttpStatus(), code.getCode() + ": " + e.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public AjaxResult handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e, HttpServletRequest request)
    {
        log.warn("请求地址'{}'，上传文件超过大小上限", request.getRequestURI());
        FileErrorCode code = FileErrorCode.FILE_SIZE_EXCEEDED;
        return AjaxResult.error(code.getHttpStatus(), code.getCode() + ": " + code.getDefaultMessage());
    }

    @ExceptionHandler({ MissingServletRequestPartException.class, MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class, BindException.class, MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class, MultipartException.class })
    public AjaxResult handleBadRequest(Exception e, HttpServletRequest request)
    {
        log.warn("请求地址'{}'，文件接口请求参数不合法：{}", request.getRequestURI(), e.getMessage());
        FileErrorCode code = FileErrorCode.FILE_VALIDATION_FAILED;
        return AjaxResult.error(code.getHttpStatus(), code.getCode() + ": 请求参数不合法");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public AjaxResult handleAccessDenied(AccessDeniedException e, HttpServletRequest request)
    {
        log.warn("请求地址'{}'，权限校验失败：{}", request.getRequestURI(), e.getMessage());
        return AjaxResult.error(HttpStatus.FORBIDDEN, "没有权限，请联系管理员授权");
    }

    @ExceptionHandler(DataAccessException.class)
    public AjaxResult handleDataAccessException(DataAccessException e, HttpServletRequest request)
    {
        log.error("请求地址'{}'，文件接口发生数据异常", request.getRequestURI(), e);
        return AjaxResult.error("数据处理失败，请联系管理员");
    }

    @ExceptionHandler(ServiceException.class)
    public AjaxResult handleServiceException(ServiceException e, HttpServletRequest request)
    {
        log.error("请求地址'{}'，文件接口业务异常", request.getRequestURI(), e);
        Integer code = e.getCode();
        return code != null ? AjaxResult.error(code, e.getMessage()) : AjaxResult.error(e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public AjaxResult handleException(Exception e, HttpServletRequest request, HttpServletResponse response)
    {
        log.error("请求地址'{}'，文件接口发生未知异常", request.getRequestURI(), e);
        if (response != null && response.isCommitted())
        {
            return null;
        }
        FileErrorCode code = FileErrorCode.UPLOAD_FAILED;
        return AjaxResult.error(HttpStatus.ERROR, code.getCode() + ": 文件处理失败");
    }
}
