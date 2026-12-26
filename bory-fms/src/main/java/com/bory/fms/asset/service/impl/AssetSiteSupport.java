package com.bory.fms.asset.service.impl;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.bory.fms.asset.domain.AssetInfo;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.port.SiteRefQueryPort;
import com.bory.common.port.SiteRefQueryPort.SiteRef;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 资产存放地点（site）引用支持
 * <p>
 * 存放地点统一复用地点档案（site），资产侧只保留 ID + 全路径快照。
 * 引用校验：地点必须存在且处于启用状态；快照口径与地点档案一致，
 * 按 node_path 逐级拼接节点名称（如「厂区/A 车间/A 区」）。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Component
public class AssetSiteSupport
{
    private static final String STATUS_ENABLED = "ENABLED";

    private static final String PATH_SEPARATOR = "/";

    /** 全路径快照最大长度（asset_info.site_name 为 varchar(255)） */
    private static final int FULL_PATH_MAX_LENGTH = 255;

    /** 仓库用途（报废处置区只接受这类节点） */
    public static final String USAGE_WAREHOUSE = "WAREHOUSE";

    private static final String USAGE_GENERAL = "GENERAL";

    /** 资产大类 → 允许的地点用途白名单（design §4.12）；IT 设备可放机房/机柜点位（IT_EQUIPMENT） */
    private static final Map<String, Set<String>> CATEGORY_USAGE_WHITELIST = Map.of(
            "EQUIPMENT", Set.of("PRODUCTION", "EQUIPMENT", USAGE_GENERAL),
            "COMPUTER", Set.of("OFFICE", "IT_EQUIPMENT", USAGE_GENERAL),
            "SERVER", Set.of("OFFICE", "IT_EQUIPMENT", USAGE_GENERAL),
            "CAMERA", Set.of("SAFETY", "OFFICE", USAGE_GENERAL));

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
     * 回填地点 ID 与全路径快照（调用方保证 siteId 非空）。
     */
    public void applySite(AssetInfo asset, Long siteId)
    {
        SiteRef site = requireEnabledSite(siteId);
        asset.setSiteId(site.getId());
        asset.setSiteName(buildFullPathName(site));
    }

    /**
     * 按资产大类校验地点用途；GENERAL 大类与未知大类不限制。
     */
    public SiteRef requireSiteForCategory(Long siteId, String assetCategory)
    {
        SiteRef site = requireEnabledSite(siteId);
        // Map.of 创建的不可变 Map 对 null key 会抛 NPE，必须先挡掉；空大类按「未分类」放行
        Set<String> allowed = StringUtils.isEmpty(assetCategory) ? null
                : CATEGORY_USAGE_WHITELIST.get(assetCategory);
        if (allowed == null)
        {
            return site;
        }
        String usage = StringUtils.isEmpty(site.getPrimaryUsage()) ? USAGE_GENERAL : site.getPrimaryUsage();
        if (!allowed.contains(usage))
        {
            throw new ServiceException(String.format("%s类资产不能存放在用途为「%s」的地点：%s",
                    categoryLabel(assetCategory), usageLabel(usage), buildFullPathName(site)));
        }
        return site;
    }

    /**
     * 校验地点必须为指定用途（如报废处置区只接受 WAREHOUSE）。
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
     * <p>site.node_path 由 SiteServiceImpl.createSite 维护为斜杠分隔且**前后都带斜杠**的物化路径
     * （形如 {@code /0/1/10/11/}），祖先路径本身就是天然前缀边界：
     * {@code /0/1/100/} 不以 {@code /0/1/10/} 开头，不会被误判为 10 的子节点。
     * 历史数据可能缺尾斜杠，统一补齐再比。</p>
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

    private static String categoryLabel(String category)
    {
        return switch (category)
        {
            case "EQUIPMENT" -> "设备";
            case "COMPUTER" -> "电脑";
            case "SERVER" -> "服务器";
            case "CAMERA" -> "监控";
            default -> category;
        };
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
            // 与 erp_site_usage 字典标签保持一致（20261130_site_dict_seed.sql）
            case "SAFETY" -> "消防点位";
            case "IT_EQUIPMENT" -> "信息设备地点";
            case USAGE_GENERAL -> "通用地点";
            default -> usageCode;
        };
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
