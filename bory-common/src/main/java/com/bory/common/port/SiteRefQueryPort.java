package com.bory.common.port;

import java.util.List;

/**
 * 地点主档只读端口（EAM-00-B B5：gad.asset 析出归 FMS 后，fms 侧不再直依赖 gad.site）。
 * <p>
 * 消费方定义形状、提供方（bory-gad）适配实现；只回传资产/库存引用所需的快照字段，
 * 不提供写入口。
 * </p>
 *
 * @author bory
 * @date 2026-12-26
 */
public interface SiteRefQueryPort
{
    /** 按主键读取地点引用；不存在返回 null */
    SiteRef findById(Long siteId);

    /** 全部启用（ENABLED）地点，供导入按编码匹配 */
    List<SiteRef> findEnabled();

    /**
     * 地点引用快照。
     *
     * @param id           地点主键
     * @param siteCode     地点编码
     * @param siteName     地点名称
     * @param status       状态（ENABLED/DISABLED）
     * @param primaryUsage 主用途码（erp_site_usage 字典）
     * @param nodePath     物化路径（前后带斜杠，如 /0/1/10/）
     */
    final class SiteRef
    {
        private final Long id;
        private final String siteCode;
        private final String siteName;
        private final String status;
        private final String primaryUsage;
        private final String nodePath;

        public SiteRef(Long id, String siteCode, String siteName, String status,
                String primaryUsage, String nodePath)
        {
            this.id = id;
            this.siteCode = siteCode;
            this.siteName = siteName;
            this.status = status;
            this.primaryUsage = primaryUsage;
            this.nodePath = nodePath;
        }

        public Long getId()
        {
            return id;
        }

        public String getSiteCode()
        {
            return siteCode;
        }

        public String getSiteName()
        {
            return siteName;
        }

        public String getStatus()
        {
            return status;
        }

        public String getPrimaryUsage()
        {
            return primaryUsage;
        }

        public String getNodePath()
        {
            return nodePath;
        }
    }
}
