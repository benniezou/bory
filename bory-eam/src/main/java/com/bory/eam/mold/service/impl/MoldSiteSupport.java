package com.bory.eam.mold.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.port.SiteRefQueryPort;
import com.bory.common.port.SiteRefQueryPort.SiteRef;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模具存放地点（site）引用支持
 * <p>
 * 与资产模块同口径：地点必须存在且启用，mold.site_name 存按 node_path 逐级拼接的
 * 全路径快照（如「厂区/A 车间/A 区」）。模具不限制地点用途（设计 §11 只要求
 * 前端按 usageCode 过滤可选地点）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Component
public class MoldSiteSupport
{
    private static final String STATUS_ENABLED = "ENABLED";

    private static final String PATH_SEPARATOR = "/";

    /** 全路径快照最大长度（mold.site_name 为 varchar(255)） */
    private static final int FULL_PATH_MAX_LENGTH = 255;

    @Autowired
    private SiteRefQueryPort siteRefQueryPort;

    /**
     * 校验并返回启用中的地点；不存在或已停用均拒绝。
     */
    public SiteRef requireEnabledSite(Long siteId)
    {
        SiteRef site = siteId == null ? null : siteRefQueryPort.findById(siteId);
        if (site == null)
        {
            throw new ServiceException("存放地点不存在：" + siteId);
        }
        if (!STATUS_ENABLED.equals(site.getStatus()))
        {
            throw new ServiceException("存放地点已停用：" + site.getSiteName());
        }
        return site;
    }

    /**
     * 按物化路径逐级拼接地点名称；node_path 缺失时退回自身名称。
     */
    public String buildFullPathName(SiteRef site)
    {
        StringBuilder builder = new StringBuilder();
        String nodePath = site.getNodePath();
        if (StringUtils.isNotEmpty(nodePath))
        {
            for (String segment : nodePath.split(PATH_SEPARATOR))
            {
                if (StringUtils.isEmpty(segment) || "0".equals(segment))
                {
                    continue;
                }
                SiteRef node = siteRefQueryPort.findById(Long.parseLong(segment));
                if (node == null)
                {
                    continue;
                }
                if (builder.length() > 0)
                {
                    builder.append(PATH_SEPARATOR);
                }
                builder.append(node.getSiteName());
            }
        }
        if (builder.length() == 0)
        {
            builder.append(site.getSiteName());
        }
        String fullPathName = builder.toString();
        if (fullPathName.length() > FULL_PATH_MAX_LENGTH)
        {
            throw new ServiceException("存放地点全路径超过 " + FULL_PATH_MAX_LENGTH + " 个字符，请缩短地点名称");
        }
        return fullPathName;
    }
}
