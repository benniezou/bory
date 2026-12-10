package com.bory.print.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 打印中心配置，对应 application.yml 的 bory.print 段
 *
 * <p>渲染产物按 yyyyMMdd/&lt;任务号&gt;.pdf 归档在 storage-path 下；
 * 字体与 LOGO 支持 classpath: 前缀或操作系统绝对路径；agent-token 留空表示
 * 本地打印代理通道关闭（/print/agent/** 一律拒绝）。</p>
 *
 * @author bory
 */
@Component
@ConfigurationProperties(prefix = "bory.print")
public class PrintProperties
{
    /** PDF 归档根目录 */
    private String storagePath = System.getProperty("user.home") + "/bory-print/archive";

    /** 中文字体路径（classpath: 前缀或绝对路径），openhtmltopdf 渲染前注册 */
    private String fontPath = "classpath:print/NotoSansSC-Regular.ttf";

    /** 字体族名（同时注册 SimSun/Songti SC 别名，保证设计器片段的 font-family 可直接命中） */
    private String fontFamily = "Noto Sans SC";

    /** 公司 LOGO 图片路径（PNG/JPEG，可选），为空时模板里的 print-logo 占位不输出图像 */
    private String logoPath;

    /** 本地打印代理访问令牌（请求头 X-Print-Token），为空则代理通道关闭 */
    private String agentToken;

    public String getStoragePath()
    {
        return storagePath;
    }

    public void setStoragePath(String storagePath)
    {
        this.storagePath = storagePath;
    }

    public String getFontPath()
    {
        return fontPath;
    }

    public void setFontPath(String fontPath)
    {
        this.fontPath = fontPath;
    }

    public String getFontFamily()
    {
        return fontFamily;
    }

    public void setFontFamily(String fontFamily)
    {
        this.fontFamily = fontFamily;
    }

    public String getLogoPath()
    {
        return logoPath;
    }

    public void setLogoPath(String logoPath)
    {
        this.logoPath = logoPath;
    }

    public String getAgentToken()
    {
        return agentToken;
    }

    public void setAgentToken(String agentToken)
    {
        this.agentToken = agentToken;
    }
}
