package com.bory.gad.site.constants;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.gad.site.domain.Site;

/**
 * 地点基础档案 V2 固定规则（单一事实源，/site/meta 与写入校验共用）。
 */
public final class SiteV2Constants
{
    public static final String PRIMARY_USAGE_SYSTEM = "SYSTEM";

    public static final String DOMAIN_COMPANY = "COMP";
    public static final String DOMAIN_OFFICE = "OFFC";
    public static final String DOMAIN_WAREHOUSE = "WHSE";
    public static final String DOMAIN_DUTY = "DUTY";
    public static final String DOMAIN_DORMITORY = "DORM";
    public static final String DOMAIN_PRODUCTION = "PROD";

    public static final List<String> DOMAINS = List.of(
            DOMAIN_COMPANY, DOMAIN_OFFICE, DOMAIN_WAREHOUSE, DOMAIN_DUTY, DOMAIN_DORMITORY, DOMAIN_PRODUCTION);

    public static final Map<String, String> DOMAIN_LABELS;
    public static final Map<String, String> DOMAIN_ROOT_CODES;
    public static final Map<String, List<String>> DOMAIN_USAGES;

    public static final List<String> USAGES = List.of(
            "WAREHOUSE", "ZONE", "BIN", "PRODUCTION", "EQUIPMENT", "OFFICE", "MEETING",
            "TRAINING", "DORMITORY", "DUTY", "SAFETY", "IT_EQUIPMENT", "GENERAL");

    public static final Map<String, String> USAGE_LABELS;

    public static final List<String> LOCATION_TYPES = List.of(
            "BUILDING", "FLOOR", "AREA", "ROOM", "WORKSHOP", "LINE", "CELL", "STATION",
            "DOCK", "UTILITY", "WAREHOUSE", "ZONE", "BIN", "OTHER");

    public static final Map<String, String> LOCATION_TYPE_LABELS;
    public static final Map<String, List<String>> CHILD_TYPES;

    static
    {
        Map<String, String> domainLabels = new LinkedHashMap<>();
        domainLabels.put(DOMAIN_COMPANY, "公司地点");
        domainLabels.put(DOMAIN_OFFICE, "办公地点");
        domainLabels.put(DOMAIN_WAREHOUSE, "仓库地点");
        domainLabels.put(DOMAIN_DUTY, "值班地点");
        domainLabels.put(DOMAIN_DORMITORY, "宿舍地点");
        domainLabels.put(DOMAIN_PRODUCTION, "生产地点");
        DOMAIN_LABELS = Collections.unmodifiableMap(domainLabels);

        Map<String, String> rootCodes = new LinkedHashMap<>();
        rootCodes.put(DOMAIN_COMPANY, "COMP");
        rootCodes.put(DOMAIN_OFFICE, "OFFC");
        rootCodes.put(DOMAIN_WAREHOUSE, "WHSE");
        rootCodes.put(DOMAIN_DUTY, "DUTY");
        rootCodes.put(DOMAIN_DORMITORY, "DORM");
        rootCodes.put(DOMAIN_PRODUCTION, "PROD");
        DOMAIN_ROOT_CODES = Collections.unmodifiableMap(rootCodes);

        Map<String, List<String>> domainUsages = new LinkedHashMap<>();
        domainUsages.put(DOMAIN_COMPANY, List.of(
                "OFFICE", "MEETING", "TRAINING", "IT_EQUIPMENT", "EQUIPMENT", "SAFETY", "GENERAL"));
        domainUsages.put(DOMAIN_OFFICE, List.of(
                "OFFICE", "MEETING", "TRAINING", "IT_EQUIPMENT", "EQUIPMENT", "SAFETY", "GENERAL"));
        domainUsages.put(DOMAIN_WAREHOUSE, List.of(
                "WAREHOUSE", "ZONE", "BIN", "EQUIPMENT", "SAFETY", "GENERAL"));
        domainUsages.put(DOMAIN_DUTY, List.of(
                "DUTY", "EQUIPMENT", "SAFETY", "GENERAL"));
        domainUsages.put(DOMAIN_DORMITORY, List.of(
                "DORMITORY", "EQUIPMENT", "SAFETY", "GENERAL"));
        domainUsages.put(DOMAIN_PRODUCTION, List.of(
                "PRODUCTION", "WAREHOUSE", "ZONE", "BIN", "EQUIPMENT", "SAFETY", "GENERAL"));
        DOMAIN_USAGES = Collections.unmodifiableMap(domainUsages);

        Map<String, String> usageLabels = new LinkedHashMap<>();
        usageLabels.put("WAREHOUSE", "仓库");
        usageLabels.put("ZONE", "库区");
        usageLabels.put("BIN", "库位");
        usageLabels.put("PRODUCTION", "生产产线");
        usageLabels.put("EQUIPMENT", "设备点位");
        usageLabels.put("OFFICE", "办公区域");
        usageLabels.put("MEETING", "会议室");
        usageLabels.put("TRAINING", "培训室");
        usageLabels.put("DORMITORY", "宿舍");
        usageLabels.put("DUTY", "值班地点");
        usageLabels.put("SAFETY", "消防点位");
        usageLabels.put("IT_EQUIPMENT", "信息设备地点");
        usageLabels.put("GENERAL", "通用地点");
        USAGE_LABELS = Collections.unmodifiableMap(usageLabels);

        Map<String, String> typeLabels = new LinkedHashMap<>();
        typeLabels.put("BUILDING", "楼宇建筑");
        typeLabels.put("FLOOR", "楼层");
        typeLabels.put("AREA", "区域");
        typeLabels.put("ROOM", "房间");
        typeLabels.put("WORKSHOP", "车间");
        typeLabels.put("LINE", "产线");
        typeLabels.put("CELL", "格口单元");
        typeLabels.put("STATION", "工位点位");
        typeLabels.put("DOCK", "装卸月台");
        typeLabels.put("UTILITY", "公用设施");
        typeLabels.put("WAREHOUSE", "仓库");
        typeLabels.put("ZONE", "库区");
        typeLabels.put("BIN", "库位");
        typeLabels.put("OTHER", "其他");
        LOCATION_TYPE_LABELS = Collections.unmodifiableMap(typeLabels);

        Map<String, List<String>> childTypes = new LinkedHashMap<>();
        childTypes.put("BUILDING", List.of("FLOOR", "ROOM", "AREA", "WORKSHOP", "WAREHOUSE", "UTILITY", "OTHER"));
        childTypes.put("FLOOR", List.of("ROOM", "AREA", "WORKSHOP", "LINE", "STATION", "UTILITY", "ZONE", "OTHER"));
        childTypes.put("AREA", List.of("ROOM", "AREA", "WORKSHOP", "LINE", "CELL", "STATION", "ZONE", "BIN", "UTILITY", "OTHER"));
        childTypes.put("ROOM", List.of("ROOM", "AREA", "CELL", "STATION", "OTHER"));
        childTypes.put("WORKSHOP", List.of("LINE", "AREA", "CELL", "STATION", "ROOM", "UTILITY", "OTHER"));
        childTypes.put("LINE", List.of("CELL", "STATION", "AREA", "UTILITY", "OTHER"));
        childTypes.put("CELL", List.of("STATION", "OTHER"));
        childTypes.put("STATION", List.of("OTHER"));
        childTypes.put("DOCK", List.of("ZONE", "BIN", "AREA", "ROOM", "OTHER"));
        childTypes.put("UTILITY", List.of("ROOM", "AREA", "STATION", "OTHER"));
        childTypes.put("WAREHOUSE", List.of("FLOOR", "AREA", "ZONE", "BIN", "DOCK", "ROOM", "UTILITY", "OTHER"));
        childTypes.put("ZONE", List.of("AREA", "BIN", "CELL", "STATION", "OTHER"));
        childTypes.put("BIN", List.of("OTHER"));
        childTypes.put("OTHER", List.of(
                "BUILDING", "FLOOR", "AREA", "ROOM", "WORKSHOP", "LINE", "CELL", "STATION",
                "DOCK", "UTILITY", "WAREHOUSE", "ZONE", "BIN", "OTHER"));
        CHILD_TYPES = Collections.unmodifiableMap(childTypes);
    }

    private SiteV2Constants()
    {
    }

    public static boolean isDomain(String domainCode)
    {
        return domainCode != null && DOMAIN_LABELS.containsKey(domainCode);
    }

    public static boolean isLocationType(String locationType)
    {
        return locationType != null && LOCATION_TYPE_LABELS.containsKey(locationType);
    }

    public static boolean isUsage(String usageCode)
    {
        return usageCode != null && USAGES.contains(usageCode);
    }

    /** 领域允许的用途（domain 为空时仅按全局用途白名单校验，兼容 P1 未回填数据） */
    public static boolean usageAllowed(String domainCode, String usageCode)
    {
        if (!isUsage(usageCode))
        {
            return false;
        }
        if (domainCode == null)
        {
            return true;
        }
        List<String> allowed = DOMAIN_USAGES.get(domainCode);
        return allowed != null && allowed.contains(usageCode);
    }

    /** 上级物理类型约束下级类型；上级或下级未填类型时不阻断（兼容历史未回填节点） */
    public static boolean childTypeAllowed(String parentType, String childType)
    {
        if (parentType == null || childType == null)
        {
            return true;
        }
        List<String> allowed = CHILD_TYPES.get(parentType);
        return allowed != null && allowed.contains(childType);
    }

    /** 系统顶级领域根：parent_id=0 且 primary_usage=SYSTEM，仅可编辑基础信息，不可移动/启停/删除/配置用途 */
    public static boolean isSystemRoot(Site site)
    {
        return site != null && Long.valueOf(0L).equals(site.getParentId())
                && PRIMARY_USAGE_SYSTEM.equals(site.getPrimaryUsage());
    }

    public static String legacyUsageToType(String usageCode)
    {
        if (usageCode == null)
        {
            return "OTHER";
        }
        switch (usageCode)
        {
            case "WAREHOUSE":
                return "WAREHOUSE";
            case "ZONE":
                return "ZONE";
            case "BIN":
                return "BIN";
            case "PRODUCTION":
                return "LINE";
            case "EQUIPMENT":
                return "STATION";
            case "OFFICE":
            case "MEETING":
            case "TRAINING":
            case "DORMITORY":
                return "ROOM";
            case "SAFETY":
            case "IT_EQUIPMENT":
                return "UTILITY";
            case "DUTY":
                return "STATION";
            default:
                return "OTHER";
        }
    }
}
