package com.bory.web.controller.common.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.config.BoryConfig;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.framework.config.ServerConfig;
import com.bory.system.domain.UploadFile;
import com.bory.system.service.IUploadFileService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockMultipartFile;

/**
 * B-01 验收：上传接口异常原文不再回显前端，服务端日志保留堆栈与文件名上下文。
 */
class CommonControllerErrorSanitizationTest
{
    private static final String RAW_DB_ERROR =
            "java.sql.SQLException: Duplicate entry 'x' for key 'uk_y' at /data/secret";

    private Path root;

    private String originalProfile;

    private CommonController controller;

    private IUploadFileService uploadFileService;

    private Logger controllerLogger;

    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        originalProfile = BoryConfig.getProfile();
        root = Files.createTempDirectory("bory-upload-sanitize");
        new BoryConfig().setProfile(root.toString());

        controller = new CommonController();
        uploadFileService = mock(IUploadFileService.class);
        inject("uploadFileService", uploadFileService);
        ServerConfig serverConfig = mock(ServerConfig.class);
        when(serverConfig.getUrl()).thenReturn("http://test.local");
        inject("serverConfig", serverConfig);

        controllerLogger = (Logger) LoggerFactory.getLogger(CommonController.class);
        appender = new ListAppender<>();
        appender.start();
        controllerLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        controllerLogger.detachAppender(appender);
        appender.stop();
        new BoryConfig().setProfile(originalProfile);
        try (Stream<Path> walk = Files.walk(root))
        {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = CommonController.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(controller, value);
    }

    private UploadFile registered(long id)
    {
        UploadFile file = new UploadFile();
        file.setFileId(id);
        file.setResourcePath("/profile/upload/2026-12-18/ok.pdf");
        return file;
    }

    @Test
    @DisplayName("B01-TC-01 后缀校验异常：保留可控中文提示，不含服务端路径")
    void illegalExtensionReturnsControlledMessage() throws Exception
    {
        AjaxResult result = controller.uploadFile(new MockMultipartFile("file", "bad.exe",
                "application/octet-stream", "data".getBytes()), null);

        assertNotEquals(200, result.get(AjaxResult.CODE_TAG));
        String msg = String.valueOf(result.get(AjaxResult.MSG_TAG));
        assertTrue(msg.contains("不正确"), "应保留可控的后缀校验提示");
        assertFalse(msg.contains(root.toString()), "不应回显服务端绝对路径");
        assertFalse(msg.contains("java.io"), "不应回显内部异常类型");
    }

    @Test
    @DisplayName("B01-TC-02 单文件未受控异常：固定文案 + 日志保留原始堆栈与文件名")
    void singleUploadUncontrolledErrorReturnsGenericMessageAndLogs() throws Exception
    {
        when(uploadFileService.register(any(), any(), any())).thenThrow(new RuntimeException(RAW_DB_ERROR));

        AjaxResult result = controller.uploadFile(new MockMultipartFile("file", "ok.pdf",
                "application/pdf", "data".getBytes()), "finance");

        assertNotEquals(200, result.get(AjaxResult.CODE_TAG));
        assertEquals("文件上传失败，请稍后重试", result.get(AjaxResult.MSG_TAG));
        String msg = String.valueOf(result.get(AjaxResult.MSG_TAG));
        assertFalse(msg.contains("SQL"));
        assertFalse(msg.contains("/data/secret"));
        assertFalse(msg.contains("Duplicate"));
        assertTrueLogContains("originalFilename=ok.pdf", RAW_DB_ERROR);
    }

    @Test
    @DisplayName("B01-TC-03 登记业务异常：使用净化后的 ServiceException 文案")
    void serviceExceptionUsesSanitizedMessage() throws Exception
    {
        when(uploadFileService.register(any(), any(), any()))
                .thenThrow(new ServiceException("上传文件登记失败，请稍后重试"));

        AjaxResult result = controller.uploadFile(new MockMultipartFile("file", "ok.pdf",
                "application/pdf", "data".getBytes()), null);

        assertNotEquals(200, result.get(AjaxResult.CODE_TAG));
        assertEquals("上传文件登记失败，请稍后重试", result.get(AjaxResult.MSG_TAG));
    }

    @Test
    @DisplayName("B01-TC-04 多文件分支：未受控异常固定文案 + 日志，可控校验保留提示")
    void multiUploadUsesSameSanitization() throws Exception
    {
        when(uploadFileService.register(any(), any(), any())).thenThrow(new RuntimeException(RAW_DB_ERROR));

        AjaxResult uncontrolled = controller.uploadFiles(java.util.List.of(new MockMultipartFile(
                "files", "ok.pdf", "application/pdf", "data".getBytes())), null);
        assertNotEquals(200, uncontrolled.get(AjaxResult.CODE_TAG));
        assertEquals("文件上传失败，请稍后重试", uncontrolled.get(AjaxResult.MSG_TAG));
        assertTrueLogContains("originalFilename=ok.pdf", RAW_DB_ERROR);

        AjaxResult controlled = controller.uploadFiles(java.util.List.of(new MockMultipartFile(
                "files", "bad.exe", "application/octet-stream", "data".getBytes())), null);
        assertNotEquals(200, controlled.get(AjaxResult.CODE_TAG));
        String msg = String.valueOf(controlled.get(AjaxResult.MSG_TAG));
        assertFalse(msg.contains(root.toString()));
    }

    @Test
    @DisplayName("B01-TC-07 上传成功路径字段保持不变")
    void successfulUploadStillReturnsExpectedFields() throws Exception
    {
        when(uploadFileService.register(any(), any(), any())).thenReturn(registered(123L));

        AjaxResult result = controller.uploadFile(new MockMultipartFile("file", "ok.pdf",
                "application/pdf", "data".getBytes()), null);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        assertNotNull(result.get("url"));
        assertNotNull(result.get("fileName"));
        assertNotNull(result.get("newFileName"));
        assertEquals("ok.pdf", result.get("originalFilename"));
        assertEquals("123", result.get("fileId"));
    }

    @Test
    @DisplayName("B01-TC-00 静态守卫：三个控制器 catch 不再直接回显 e.getMessage()")
    void controllersDoNotEchoRawExceptionMessage() throws Exception
    {
        String common = Files.readString(Path.of(
                "src/main/java/com/bory/web/controller/common/file/CommonController.java"));
        assertFalse(common.contains("AjaxResult.error(e.getMessage())"));
        assertFalse(common.contains("e.getMessage())"));
        assertTrue(common.contains("AjaxResult.error(uploadErrorMessage("));

        String captcha = Files.readString(Path.of(
                "src/main/java/com/bory/web/controller/common/auth/CaptchaController.java"));
        assertFalse(captcha.contains("AjaxResult.error(e.getMessage())"));
        assertTrue(captcha.contains("验证码生成失败，请稍后重试"));

        String dispatch = Files.readString(Path.of(
                "src/main/java/com/bory/web/controller/dataproc/sqldev/DispatchSqlExecutorController.java"));
        assertFalse(dispatch.contains("error(e.getMessage())"));
        assertFalse(dispatch.contains("writeManualMappingLog(request, null, startTime, begin, e.getMessage())"));
        assertTrue(dispatch.contains("数据映射执行失败，请联系管理员"));
    }

    private void assertTrueLogContains(String formatted, String throwableMessage)
    {
        boolean matched = appender.list.stream().anyMatch(e -> e.getFormattedMessage().contains(formatted)
                && e.getThrowableProxy() != null
                && String.valueOf(e.getThrowableProxy().getMessage()).contains(throwableMessage));
        org.junit.jupiter.api.Assertions.assertTrue(matched,
                "应记录含文件名上下文与原始异常堆栈的 error 日志");
    }

    private static void assertTrue(boolean condition)
    {
        org.junit.jupiter.api.Assertions.assertTrue(condition);
    }

    private static void assertTrue(boolean condition, String message)
    {
        org.junit.jupiter.api.Assertions.assertTrue(condition, message);
    }
}
