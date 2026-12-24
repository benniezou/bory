package com.bory.web.controller.common.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Field;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.config.BoryConfig;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.redis.RedisCache;
import com.bory.system.service.IConfigService;
import com.google.code.kaptcha.Producer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * B-01 验收：验证码图片写出失败不再回显 IOException 原文。
 */
class CaptchaControllerErrorSanitizationTest
{
    private static final String RAW_IMAGE_ERROR = "Can't write JPEG: /tmp/secret-path";

    private CaptchaController controller;

    private String originalCaptchaType;

    private Logger controllerLogger;

    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        originalCaptchaType = BoryConfig.getCaptchaType();
        new BoryConfig().setCaptchaType("math");

        controller = new CaptchaController()
        {
            @Override
            void writeJpeg(BufferedImage image, OutputStream os) throws IOException
            {
                throw new IOException(RAW_IMAGE_ERROR);
            }
        };

        Producer math = mock(Producer.class);
        when(math.createText()).thenReturn("1+1@2");
        when(math.createImage("1+1")).thenReturn(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB));
        inject("captchaProducerMath", math);
        inject("captchaProducer", mock(Producer.class));
        inject("redisCache", mock(RedisCache.class));
        IConfigService configService = mock(IConfigService.class);
        when(configService.selectCaptchaEnabled()).thenReturn(true);
        inject("configService", configService);

        controllerLogger = (Logger) LoggerFactory.getLogger(CaptchaController.class);
        appender = new ListAppender<>();
        appender.start();
        controllerLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown()
    {
        controllerLogger.detachAppender(appender);
        appender.stop();
        new BoryConfig().setCaptchaType(originalCaptchaType);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = CaptchaController.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(controller, value);
    }

    @Test
    @DisplayName("B01-TC-05 图片写出失败：返回固定文案，日志保留原始异常")
    void imageWriteFailureReturnsGenericMessageAndLogs() throws IOException
    {
        AjaxResult result = controller.getCode(new MockHttpServletResponse());

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertEquals("验证码生成失败，请稍后重试", result.get(AjaxResult.MSG_TAG));
        assertFalse(String.valueOf(result.get(AjaxResult.MSG_TAG)).contains("/tmp/secret-path"));
        boolean logged = appender.list.stream().anyMatch(e -> e.getThrowableProxy() != null
                && String.valueOf(e.getThrowableProxy().getMessage()).contains(RAW_IMAGE_ERROR));
        assertTrue(logged, "应记录验证码图片生成失败的完整异常日志");
    }
}
