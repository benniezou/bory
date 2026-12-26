package com.bory.fms.asset.service.impl.support;

/**
 * 固定资产分类初始模板（设计稿 §3.1）
 * <p>
 * 每行格式：{分类编码, 分类名称, 父级分类编码（一级分类为 null）, 同级排序号}。
 * 初始化按数组顺序从上到下执行，父级必须排在子级之前。
 * 折旧默认参数不在此初始化：年限与残值率需财务确认，未确认时不预置「看似合理」的数值。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public final class AssetCategorySeedData
{
    public static final String[][] ITEMS = {
            // 房屋及建筑物
            { "FA_BUILDING", "房屋及建筑物", null, "1" },
            { "FA_BUILDING_FACTORY", "厂房建筑", "FA_BUILDING", "1" },
            { "FA_BUILDING_PRODUCTION", "生产厂房", "FA_BUILDING_FACTORY", "1" },
            { "FA_BUILDING_WAREHOUSE", "仓库建筑", "FA_BUILDING_FACTORY", "2" },
            { "FA_BUILDING_OFFICE", "办公楼", "FA_BUILDING_FACTORY", "3" },
            { "FA_BUILDING_SUPPORT", "配套建筑", "FA_BUILDING", "2" },
            { "FA_BUILDING_POWER", "配电房", "FA_BUILDING_SUPPORT", "1" },
            { "FA_BUILDING_FIRE", "消防配套建筑", "FA_BUILDING_SUPPORT", "2" },

            // 生产设备
            { "FA_PRODUCTION", "生产设备", null, "2" },
            { "FA_PRODUCTION_FORMING", "成型设备", "FA_PRODUCTION", "1" },
            { "FA_PRODUCTION_INJECTION", "注塑机", "FA_PRODUCTION_FORMING", "1" },
            { "FA_PRODUCTION_STAMPING", "冲压设备", "FA_PRODUCTION_FORMING", "2" },
            { "FA_PRODUCTION_DIECAST", "压铸设备", "FA_PRODUCTION_FORMING", "3" },
            { "FA_PRODUCTION_PROCESSING", "加工设备", "FA_PRODUCTION", "2" },
            { "FA_PRODUCTION_CNC", "CNC加工中心", "FA_PRODUCTION_PROCESSING", "1" },
            { "FA_PRODUCTION_LATHE", "车床", "FA_PRODUCTION_PROCESSING", "2" },
            { "FA_PRODUCTION_MILLING", "铣床", "FA_PRODUCTION_PROCESSING", "3" },
            { "FA_PRODUCTION_AUXILIARY", "辅助设备", "FA_PRODUCTION", "3" },
            { "FA_PRODUCTION_AIR", "空压机", "FA_PRODUCTION_AUXILIARY", "1" },
            { "FA_PRODUCTION_DRYER", "干燥机", "FA_PRODUCTION_AUXILIARY", "2" },
            { "FA_PRODUCTION_COOLING", "冷却设备", "FA_PRODUCTION_AUXILIARY", "3" },

            // 检测设备
            { "FA_INSPECTION", "检测设备", null, "3" },
            { "FA_INSPECTION_MEASURE", "测量仪器", "FA_INSPECTION", "1" },
            { "FA_INSPECTION_CALIPER", "卡尺及千分尺", "FA_INSPECTION_MEASURE", "1" },
            { "FA_INSPECTION_CMM", "三坐标测量仪", "FA_INSPECTION_MEASURE", "2" },
            { "FA_INSPECTION_TEST", "试验设备", "FA_INSPECTION", "2" },
            { "FA_INSPECTION_TENSILE", "拉力试验机", "FA_INSPECTION_TEST", "1" },
            { "FA_INSPECTION_SALT", "盐雾试验机", "FA_INSPECTION_TEST", "2" },

            // 动力设备
            { "FA_POWER", "动力设备", null, "4" },
            { "FA_POWER_ELECTRIC", "供电设备", "FA_POWER", "1" },
            { "FA_POWER_TRANSFORMER", "变压器", "FA_POWER_ELECTRIC", "1" },
            { "FA_POWER_CABINET", "配电柜", "FA_POWER_ELECTRIC", "2" },
            { "FA_POWER_GENERATOR", "发电机", "FA_POWER_ELECTRIC", "3" },
            { "FA_POWER_HVAC", "空调及通风", "FA_POWER", "2" },
            { "FA_POWER_AIRCONDITION", "中央空调", "FA_POWER_HVAC", "1" },
            { "FA_POWER_VENTILATION", "通风设备", "FA_POWER_HVAC", "2" },

            // 运输设备
            { "FA_TRANSPORT", "运输设备", null, "5" },
            { "FA_TRANSPORT_INTERNAL", "厂内运输", "FA_TRANSPORT", "1" },
            { "FA_TRANSPORT_FORKLIFT", "叉车", "FA_TRANSPORT_INTERNAL", "1" },
            { "FA_TRANSPORT_TUG", "牵引车", "FA_TRANSPORT_INTERNAL", "2" },
            { "FA_TRANSPORT_VEHICLE", "机动车辆", "FA_TRANSPORT", "2" },
            { "FA_TRANSPORT_TRUCK", "货车", "FA_TRANSPORT_VEHICLE", "1" },
            { "FA_TRANSPORT_CAR", "商务车", "FA_TRANSPORT_VEHICLE", "2" },

            // 办公设备
            { "FA_OFFICE", "办公设备", null, "6" },
            { "FA_OFFICE_IT", "IT设备", "FA_OFFICE", "1" },
            { "FA_OFFICE_COMPUTER", "电脑", "FA_OFFICE_IT", "1" },
            { "FA_OFFICE_SERVER", "服务器", "FA_OFFICE_IT", "2" },
            { "FA_OFFICE_NETWORK", "网络设备", "FA_OFFICE_IT", "3" },
            { "FA_OFFICE_PRINT", "办公输出设备", "FA_OFFICE", "2" },
            { "FA_OFFICE_PRINTER", "打印机", "FA_OFFICE_PRINT", "1" },
            { "FA_OFFICE_COPIER", "复印机", "FA_OFFICE_PRINT", "2" },

            // 办公家具
            { "FA_FURNITURE", "办公家具", null, "7" },
            { "FA_FURNITURE_DESK", "桌椅家具", "FA_FURNITURE", "1" },
            { "FA_FURNITURE_DESK_ITEM", "办公桌", "FA_FURNITURE_DESK", "1" },
            { "FA_FURNITURE_CHAIR", "办公椅", "FA_FURNITURE_DESK", "2" },
            { "FA_FURNITURE_CABINET", "文件柜", "FA_FURNITURE_DESK", "3" },

            // 工装及模具（仅财务归档；模具寿命/使用/维修由模具模块负责）
            { "FA_TOOLING", "工装及模具", null, "8" },
            { "FA_TOOLING_MOLD", "模具", "FA_TOOLING", "1" },
            { "FA_TOOLING_INJECTION", "注塑模具", "FA_TOOLING_MOLD", "1" },
            { "FA_TOOLING_STAMPING", "冲压模具", "FA_TOOLING_MOLD", "2" },
            { "FA_TOOLING_DIECAST", "压铸模具", "FA_TOOLING_MOLD", "3" },
            { "FA_TOOLING_FIXTURE", "工装夹具", "FA_TOOLING", "2" },
            { "FA_TOOLING_GAUGE", "检具", "FA_TOOLING_FIXTURE", "1" },
            { "FA_TOOLING_JIG", "治具及夹具", "FA_TOOLING_FIXTURE", "2" },

            // 其他固定资产
            { "FA_OTHER", "其他固定资产", null, "9" },
            { "FA_OTHER_GENERAL", "其他资产", "FA_OTHER", "1" }
    };

    private AssetCategorySeedData()
    {
    }
}
