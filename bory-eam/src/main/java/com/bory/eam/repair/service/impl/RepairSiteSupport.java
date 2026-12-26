package com.bory.eam.repair.service.impl;

import java.util.Objects;

import com.bory.common.exception.ServiceException;
import com.bory.common.port.SiteRefQueryPort;
import com.bory.common.port.SiteRefQueryPort.SiteRef;
import com.bory.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 维修备件领用地点（site）引用支持（EAM-02：替代对 FMS 资产地点支持类的依赖）。
 * <p>
 * 只保留维修备件路径用到的校验：地点存在且启用、指定用途、子树判断与全路径快照；
 * 错误文案与地点路径拼接口径与资产侧保持一致。
 * </p>
 *
 * @author bory
 */
@Component
public class RepairSiteSupport
{
    private static final String STATUS_ENABLED = "ENABLED";
    private static final String PATH_SEPARATOR = "/";
    /** 全路径快照最大长度（与 site_name 列宽一致） */
    private static final int FULL_PATH_MAX_LENGTH = 255;

    /** 仓库用途（领料仓库/库区/库位只接受这类节点） */
    public static final String USAGE_WAREHOUSE = "WAREHOUSE";
    private static final String USAGE_GENERAL = "GENERAL";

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
     * 校验地点必须为指定用途（如出库仓库只接受 WAREHOUSE）。
     */
    public SiteRef requireUsage(Long siteId, String usageCode)
    {
        SiteRef site = requireEnabledSite(siteId);
        if (!Objects.equals(usageCode, site.getPrimaryUsage()))
        {
            throw new ServiceException(String.format("地点【%s】不是%s，请重新选择",
                    buildFullPathName(site), usageLabel(usageCode)));
        }
        return site;
    }

    /**
     * 判断 node 是否落在 ancestor 的子树内（含自身）。
     */
    public static boolean isWithin(SiteRef node, SiteRef ancestor)
    {
        if (node == null || ancestor == null || node.getId() == null || ancestor.getId() == null)
        {
            return false;
        }
        if (node.getId().equals(ancestor.getId()))
        {
            return true;
        }
        String path = node.getNodePath();
        String ancestorPath = ancestor.getNodePath();
        if (StringUtils.isEmpty(path) || StringUtils.isEmpty(ancestorPath))
        {
            return false;
        }
        String prefix = ancestorPath.endsWith(PATH_SEPARATOR) ? ancestorPath : ancestorPath + PATH_SEPARATOR;
        return path.startsWith(prefix) && path.length() > prefix.length();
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

    private static String usageLabel(String usageCode)
    {
        if (usageCode == null)
        {
            return "指定用途";
        }
        return switch (usageCode)
        {
            case USAGE_WAREHOUSE -> "仓库";
            case "ZONE" -> "库区";
            case "BIN" -> "库位";
            case "PRODUCTION" -> "生产产线";
            case "EQUIPMENT" -> "设备点位";
            case "OFFICE" -> "办公区域";
            case "SAFETY" -> "消防点位";
            case "IT_EQUIPMENT" -> "信息设备地点";
            case USAGE_GENERAL -> "通用地点";
            default -> usageCode;
        };
    }
}
