package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;

import com.google.code.kaptcha.impl.DefaultKaptcha;
import com.google.code.kaptcha.impl.NoNoise;
import com.google.code.kaptcha.impl.WaterRipple;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 算术验证码可读性：轻水纹 + 高对比深字浅底，框线交由前端统一绘制。
 */
class CaptchaConfigTest
{
    @Test
    @DisplayName("算术验证码使用轻水纹、深色字浅色底且不重复画框")
    void mathCaptchaUsesReadableWaterRippleAndHighContrastPalette()
    {
        DefaultKaptcha math = new CaptchaConfig().getKaptchaBeanMath();

        assertNotNull(math.getConfig());
        assertInstanceOf(WaterRipple.class, math.getConfig().getObscurificatorImpl(),
                "应使用 WaterRipple 替代偏倾斜且阴影较重的 ShadowGimpy");
        assertInstanceOf(NoNoise.class, math.getConfig().getNoiseImpl(), "数学表达式保持无噪点干扰");
        assertInstanceOf(KaptchaTextCreator.class, math.getConfig().getTextProducerImpl(), "仍需生成算术表达式");
        assertEquals(new Color(15, 23, 42), math.getConfig().getTextProducerFontColor(), "字体使用高对比深色");
        assertEquals(new Color(241, 245, 249), math.getConfig().getBackgroundColorFrom(), "背景起点为浅灰白");
        assertEquals(new Color(255, 255, 255), math.getConfig().getBackgroundColorTo(), "背景终点为纯白");
        assertFalse(math.getConfig().isBorderDrawn(), "边框由登录页验证码按钮统一提供，图片内不再绘制");

        BufferedImage image = math.createImage("9-8=?");
        assertEquals(160, image.getWidth());
        assertEquals(60, image.getHeight());
    }

    @Test
    @DisplayName("算术验证码文本生成契约保持 x op y=?@result")
    void mathCaptchaTextStillGeneratesArithmeticExpression()
    {
        String text = new CaptchaConfig().getKaptchaBeanMath().createText();

        assertTrue(text.matches("\\d[+\\-*/]\\d=\\?@\\d+"), "验证码文本格式异常: " + text);
    }
}
