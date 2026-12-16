package com.bory.print.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 打印中心配置，对应 application.yml 的 bory.print 段
 *
 * <p>渲染产物按 yyyyMMdd/&lt;任务号&gt;.pdf 归档在 storage-path 下；
 * 字体与 LOGO 支持 classpath: 前缀或操作系统绝对路径；agent-enabled 为
 * 本地打印代理通道的显式开关（默认 false，/print/agent/** 一律拒绝）。
 * 代理令牌不落配置文件：一机一令，注册发号、可吊销，见 print_agent 表。
 * sent-timeout-minutes / claim-max-retry 为 SENT 悬挂回收参数（BORY-12-0327）。</p>
 *
 * @author bory
 */
@Component
@ConfigurationProperties(prefix = "bory.print")
public class RenderProperties
{
    /** PDF 归档根目录 */
    private String storagePath = System.getProperty("user.home") + "/bory-print/archive";

    /** 中文字体路径（classpath: 前缀或绝对路径），openhtmltopdf 渲染前注册 */
    private String fontPath = "classpath:print/NotoSansSC-Regular.ttf";

    /** 字体族名（同时注册 SimSun/Songti SC 别名，保证设计器片段的 font-family 可直接命中） */
    private String fontFamily = "Noto Sans SC";

    /** 公司 LOGO 图片路径（PNG/JPEG，可选），为空时模板里的 print-logo 占位不输出图像 */
    private String logoPath;

    /** 本地打印代理通道显式开关，默认关闭；打开后仍需一机一令（print_agent 注册发号） */
    private boolean agentEnabled = false;

    /** SENT 悬挂判定阈值（分钟）：代理认领后超过该时长未回报，由回收任务退回待打印（BORY-12-0327） */
    private int sentTimeoutMinutes = 10;

    /** SENT 超时退回待打印的重试上限：达到上限后回收直接置失败，走重打/人工处置（BORY-12-0327） */
    private int claimMaxRetry = 3;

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

    public boolean isAgentEnabled()
    {
        return agentEnabled;
    }

    public void setAgentEnabled(boolean agentEnabled)
    {
        this.agentEnabled = agentEnabled;
    }

    public int getSentTimeoutMinutes()
    {
        return sentTimeoutMinutes;
    }

    public void setSentTimeoutMinutes(int sentTimeoutMinutes)
    {
        this.sentTimeoutMinutes = sentTimeoutMinutes;
    }

    public int getClaimMaxRetry()
    {
        return claimMaxRetry;
    }

    public void setClaimMaxRetry(int claimMaxRetry)
    {
        this.claimMaxRetry = claimMaxRetry;
    }
}
