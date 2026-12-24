package com.bory.gad.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.asset.domain.AssetCameraInfo;
import com.bory.gad.asset.domain.AssetItComputer;
import com.bory.gad.asset.domain.AssetItInfoDevice;
import com.bory.gad.asset.domain.AssetItPortable;
import com.bory.gad.asset.domain.AssetItServer;
import com.bory.gad.asset.domain.AssetServerInfo;
import com.bory.gad.asset.domain.AssetSurveillanceDevice;
import org.junit.jupiter.api.Test;

/**
 * 第五阶段（IT 专业设备整合）仓库内契约守卫。
 * <p>
 * 守护的是「脚本写的列/键」与「实体映射的列」「页面菜单的组件路径」「读取侧切到新主体」之间的同源关系。
 * 这些点写错都不会抛异常：{@code @TableField} 拼错只会让 MyBatis-Plus 另起一列名到 SQL 里报 Unknown column
 * （运行时才炸）；09 的 ALTER 藏在 PREPARE 字符串里，删掉某段全靠人手回放自证；档案分页若还读旧表
 * {@code asset_it_server}，合并窗口后旧表永远 0 行——页面空白但日志无错。
 * </p>
 * <p>
 * 每条断言都做过变异验证（改坏仓库文件 → 本类红 → 还原），见 00_README 第十轮记录。
 * </p>
 *
 * @author bory
 */
class ItEquipmentLinkContractTest
{
    private static final String DDL_DIR = "sql/equipment_v11";

    /** 七张表 ↔ equipment_id 生效唯一键（09 第 1 段） */
    private static final Map<String, String> EQUIPMENT_UNIQUE_KEYS = new LinkedHashMap<>();

    static
    {
        EQUIPMENT_UNIQUE_KEYS.put("asset_it_computer", "uk_it_comp_equipment_active");
        EQUIPMENT_UNIQUE_KEYS.put("asset_it_portable", "uk_it_port_equipment_active");
        EQUIPMENT_UNIQUE_KEYS.put("asset_it_server", "uk_it_srv_equipment_active");
        EQUIPMENT_UNIQUE_KEYS.put("asset_it_info_device", "uk_it_info_equipment_active");
        EQUIPMENT_UNIQUE_KEYS.put("asset_server_info", "uk_server_equipment_active");
        EQUIPMENT_UNIQUE_KEYS.put("asset_surveillance_device", "uk_surv_dev_equipment_active");
        EQUIPMENT_UNIQUE_KEYS.put("asset_camera_info", "uk_camera_equipment_active");
    }

    /** 实体 ↔ 档案表；显式 @TableField 家族要求注解值与列名一致 */
    private static final Map<Class<?>, String> ENTITY_TABLES = new LinkedHashMap<>();

    static
    {
        ENTITY_TABLES.put(AssetItComputer.class, "asset_it_computer");
        ENTITY_TABLES.put(AssetItPortable.class, "asset_it_portable");
        ENTITY_TABLES.put(AssetItServer.class, "asset_it_server");
        ENTITY_TABLES.put(AssetItInfoDevice.class, "asset_it_info_device");
        ENTITY_TABLES.put(AssetServerInfo.class, "asset_server_info");
        ENTITY_TABLES.put(AssetSurveillanceDevice.class, "asset_surveillance_device");
        ENTITY_TABLES.put(AssetCameraInfo.class, "asset_camera_info");
    }

    /** asset_server_info 吸收的 31 列（含 host_server_id）↔ 实体属性 */
    private static final Map<String, String> SERVER_PROFESSIONAL_COLUMNS = new LinkedHashMap<>();

    static
    {
        SERVER_PROFESSIONAL_COLUMNS.put("form_factor", "formFactor");
        SERVER_PROFESSIONAL_COLUMNS.put("rack_units", "rackUnits");
        SERVER_PROFESSIONAL_COLUMNS.put("chassis_no", "chassisNo");
        SERVER_PROFESSIONAL_COLUMNS.put("cabinet_asset_id", "cabinetAssetId");
        SERVER_PROFESSIONAL_COLUMNS.put("cabinet_no", "cabinetNo");
        SERVER_PROFESSIONAL_COLUMNS.put("start_u", "startU");
        SERVER_PROFESSIONAL_COLUMNS.put("end_u", "endU");
        SERVER_PROFESSIONAL_COLUMNS.put("business_system", "businessSystem");
        SERVER_PROFESSIONAL_COLUMNS.put("env_type", "envType");
        SERVER_PROFESSIONAL_COLUMNS.put("criticality_level", "criticalityLevel");
        SERVER_PROFESSIONAL_COLUMNS.put("sa_owner_id", "saOwnerId");
        SERVER_PROFESSIONAL_COLUMNS.put("sa_owner_name", "saOwnerName");
        SERVER_PROFESSIONAL_COLUMNS.put("app_owner_id", "appOwnerId");
        SERVER_PROFESSIONAL_COLUMNS.put("app_owner_name", "appOwnerName");
        SERVER_PROFESSIONAL_COLUMNS.put("backup_owner_name", "backupOwnerName");
        SERVER_PROFESSIONAL_COLUMNS.put("cpu_sockets", "cpuSockets");
        SERVER_PROFESSIONAL_COLUMNS.put("cpu_total_cores", "cpuTotalCores");
        SERVER_PROFESSIONAL_COLUMNS.put("memory_gb", "memoryGb");
        SERVER_PROFESSIONAL_COLUMNS.put("memory_detail", "memoryDetail");
        SERVER_PROFESSIONAL_COLUMNS.put("storage_raid_config", "storageRaidConfig");
        SERVER_PROFESSIONAL_COLUMNS.put("network_config", "networkConfig");
        SERVER_PROFESSIONAL_COLUMNS.put("power_config", "powerConfig");
        SERVER_PROFESSIONAL_COLUMNS.put("business_ip", "businessIp");
        SERVER_PROFESSIONAL_COLUMNS.put("oob_mgmt_ip", "oobMgmtIp");
        SERVER_PROFESSIONAL_COLUMNS.put("oob_mgmt_url", "oobMgmtUrl");
        SERVER_PROFESSIONAL_COLUMNS.put("os_hypervisor", "osHypervisor");
        SERVER_PROFESSIONAL_COLUMNS.put("monitor_agent_status", "monitorAgentStatus");
        SERVER_PROFESSIONAL_COLUMNS.put("warranty_level", "warrantyLevel");
        SERVER_PROFESSIONAL_COLUMNS.put("key_spare_parts", "keySpareParts");
        SERVER_PROFESSIONAL_COLUMNS.put("run_status", "runStatus");
        SERVER_PROFESSIONAL_COLUMNS.put("host_server_id", "hostServerId");
    }

    /** 逐列显式 @TableField 映射的实体（与隐式驼峰映射家族区分） */
    private static final java.util.Set<Class<?>> EXPLICIT_COLUMN_MAPPING = java.util.Set.of(
            AssetServerInfo.class, AssetSurveillanceDevice.class, AssetCameraInfo.class);

    @Test
    void equipmentIdColumnsAndActiveUniqueKeysAreDeclaredPerTable() throws IOException
    {
        String sql = readDdl("09_it_equipment_link.sql");
        for (Map.Entry<String, String> e : EQUIPMENT_UNIQUE_KEYS.entrySet())
        {
            String table = e.getKey();
            String uk = e.getValue();
            assertTrue(Pattern.compile(
                            "ALTER\\s+TABLE\\s+" + table + "\\s+ADD\\s+COLUMN\\s+equipment_id\\b",
                            Pattern.DOTALL).matcher(sql).find(),
                    table + " 未声明 ADD COLUMN equipment_id（09 第 1 段）");
            assertTrue(Pattern.compile(
                            "ALTER\\s+TABLE\\s+" + table + "\\s+ADD\\s+UNIQUE\\s+KEY\\s+" + uk
                                    + "\\s*\\(equipment_id,\\s*active_equipment_flag\\)",
                            Pattern.DOTALL).matcher(sql).find(),
                    table + " 未声明身份唯一键 " + uk + " (equipment_id, active_equipment_flag)");
        }
    }

    @Test
    void entityClassesMapEquipmentIdToTheirArchiveTable() throws NoSuchFieldException
    {
        for (Map.Entry<Class<?>, String> e : ENTITY_TABLES.entrySet())
        {
            Class<?> entity = e.getKey();
            TableName tableName = entity.getAnnotation(TableName.class);
            assertNotNull(tableName, entity.getSimpleName() + " 缺 @TableName");
            assertEquals(e.getValue(), tableName.value(), entity.getSimpleName() + " 的表名与契约不符");

            Field field = entity.getDeclaredField("equipmentId");
            assertEquals(Long.class, field.getType(), entity.getSimpleName() + ".equipmentId 必须是 Long");
            TableField mapping = field.getAnnotation(TableField.class);
            if (EXPLICIT_COLUMN_MAPPING.contains(entity))
            {
                assertNotNull(mapping, entity.getSimpleName() + " 逐列显式映射，equipmentId 缺 @TableField");
            }
            if (mapping != null)
            {
                assertEquals("equipment_id", mapping.value(),
                        entity.getSimpleName() + ".equipmentId 的 @TableField 必须映射 equipment_id");
            }
        }
    }

    @Test
    void serverProfessionalColumnsExistInBothDdlAndEntity() throws NoSuchFieldException, IOException
    {
        String sql = readDdl("09_it_equipment_link.sql");
        for (Map.Entry<String, String> e : SERVER_PROFESSIONAL_COLUMNS.entrySet())
        {
            String column = e.getKey();
            String property = e.getValue();
            assertTrue(Pattern.compile(
                            "ALTER\\s+TABLE\\s+asset_server_info\\s+ADD\\s+COLUMN\\s+" + column + "\\b",
                            Pattern.DOTALL).matcher(sql).find(),
                    "09 未给 asset_server_info 增加专业列 " + column);
            Field field = AssetServerInfo.class.getDeclaredField(property);
            TableField mapping = field.getAnnotation(TableField.class);
            assertNotNull(mapping, "AssetServerInfo." + property + " 缺 @TableField 注解（该类逐列显式映射）");
            assertEquals(column, mapping.value(),
                    "AssetServerInfo." + property + " 的 @TableField 与实际列名不一致");
        }

        assertTrue(Pattern.compile(
                        "ALTER\\s+TABLE\\s+asset_server_info\\s+MODIFY\\s+COLUMN\\s+asset_id\\s+BIGINT\\s+NULL",
                        Pattern.DOTALL).matcher(sql).find(),
                "asset_id 必须放宽为可空（虚拟机/无固资卡设备）");
        assertTrue(Pattern.compile(
                        "ALTER\\s+TABLE\\s+asset_it_computer\\s+ADD\\s+COLUMN\\s+motherboard\\b",
                        Pattern.DOTALL).matcher(sql).find(),
                "09 未给 asset_it_computer 增加 motherboard");
        assertNotNull(AssetItComputer.class.getDeclaredField("motherboard"));
        assertTrue(sql.contains("column_comment LIKE '%asset_it_computer%'"),
                "asset_computer_config_history.computer_id 注释未改挂 asset_it_computer");
    }

    @Test
    void serverArchiveReadsNewSubjectNotLegacyTable() throws IOException
    {
        String xml = Files.readString(repoRoot().resolve(
                "bory-gad/src/main/resources/mapper/asset/AssetItArchiveMapper.xml"));
        assertTrue(xml.contains("FROM asset_server_info q"),
                "服务器档案分页必须从 asset_server_info 读取（合并后的唯一档案主体）");
        assertTrue(xml.contains("LEFT JOIN asset_info a"),
                "服务器档案分页必须 LEFT JOIN 资产主档（虚拟机无固资卡）");
        assertFalse(xml.contains("asset_it_server"),
                "服务器档案分页不得再引用旧表 asset_it_server（切换后永远 0 行）");
    }

    @Test
    void menusDeclareThreeItPagesWithEndpointPerms() throws IOException
    {
        String sql = readDdl("10_it_menus.sql");
        // 只看 INSERT 段（第 6 段落库自证里也有同样的 token，整文件 contains 会把「没插进去」测成绿）
        int selfCheck = sql.indexOf("-- 6) 落库自证");
        assertTrue(selfCheck > 0, "10_it_menus.sql 结构变了：找不到第 6 段自证注释");
        String inserts = sql.substring(0, selfCheck);
        // 页面必须按 (名称, 序号, 路由, 组件) 元组成行插入；按钮块 guard 里也引用组件名，单 token 会被它顶绿
        Map<String, String[]> pages = new LinkedHashMap<>();
        pages.put("电脑终端", new String[]{"1", "computer", "asset/it/computer/index"});
        pages.put("便携设备", new String[]{"2", "portable", "asset/it/portable/index"});
        pages.put("服务器及虚拟机", new String[]{"3", "server", "asset/it/server/index"});
        for (Map.Entry<String, String[]> e : pages.entrySet())
        {
            String[] v = e.getValue();
            assertTrue(Pattern.compile(
                            "'" + e.getKey() + "',\\s*t\\.mid,\\s*" + v[0] + ",\\s*'" + v[1] + "',\\s*'" + v[2] + "'")
                            .matcher(inserts).find(),
                    "10_it_menus.sql 未插入页面行 " + e.getKey() + " → " + v[2]);
        }
        // 三个页面各一次 list；三组按钮各一次 import/edit
        assertEquals(3, count(inserts, "'asset:it:list'"), "asset:it:list 应恰好出现在 3 个页面 INSERT 中");
        assertEquals(3, count(inserts, "'asset:it:import'"), "asset:it:import 应恰好出现在 3 组按钮 INSERT 中");
        assertEquals(3, count(inserts, "'asset:it:edit'"), "asset:it:edit 应恰好出现在 3 组按钮 INSERT 中");
        assertTrue(inserts.contains("parent_id = 3410"), "IT 菜单必须挂在资产管理（3410）下");
    }

    /**
     * 服务器详情链路：controller 映射 → service 聚合四方数据 → VO 承载。
     * <p>
     * 这四处任何一处断掉都不会编译失败，只会让页面拿到 404 或空抽屉（前端 res.data 为 undefined 时
     * v-if 整段消失，看起来像「详情没有」）。故按 token 守卫。
     * </p>
     */
    @Test
    void serverDetailEndpointAggregatesChildTablesAndConfigHistory() throws IOException
    {
        Path repo = repoRoot();
        String controller = Files.readString(repo.resolve(
                "bory-admin/src/main/java/com/bory/web/controller/asset/it/AssetItExtensionController.java"));
        assertTrue(controller.contains("@GetMapping(\"/server/{assetId}/detail\")"),
                "AssetItExtensionController 未暴露 GET /asset/it/server/{assetId}/detail");
        assertTrue(controller.contains("extensionService.getServerDetailByAssetId(assetId)"),
                "detail 端点必须调用 getServerDetailByAssetId（否则抽屉永远空）");

        String impl = Files.readString(repo.resolve(
                "bory-gad/src/main/java/com/bory/gad/asset/service/impl/AssetItExtensionServiceImpl.java"));
        for (String call : List.of(
                "serverInfoService.listDisks(server.getId())",
                "serverInfoService.listNetworks(server.getId())",
                "serverInfoService.listServices(server.getId())",
                "serverInfoService.listConfigHistory(server.getId())"))
        {
            assertTrue(impl.contains(call),
                    "详情聚合缺 " + call + "（磁盘/网络/服务/配置历史四方缺一详情页就少一块）");
        }
        assertTrue(impl.contains("该资产尚未建立服务器档案"),
                "无档案时必须抛业务异常，不能返回半空详情");

        String vo = Files.readString(repo.resolve(
                "bory-gad/src/main/java/com/bory/gad/asset/domain/vo/ItServerDetailVO.java"));
        for (String type : List.of(
                "AssetInfo", "AssetServerInfo",
                "List<AssetServerDisk>", "List<AssetServerNetwork>",
                "List<AssetServerService>", "List<AssetServerConfigHistory>"))
        {
            assertTrue(vo.contains(type), "ItServerDetailVO 缺字段类型 " + type);
        }
    }

    private static int count(String haystack, String needle)
    {
        int count = 0;
        for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + needle.length()))
        {
            count++;
        }
        return count;
    }

    @Test
    void bothHistoryEntrancesShareTheSameSnapshotSupport() throws IOException
    {
        Path repo = repoRoot();
        String extension = Files.readString(repo.resolve(
                "bory-gad/src/main/java/com/bory/gad/asset/service/impl/AssetItExtensionServiceImpl.java"));
        String serverInfo = Files.readString(repo.resolve(
                "bory-gad/src/main/java/com/bory/gad/asset/service/impl/AssetServerInfoServiceImpl.java"));
        assertTrue(extension.contains("snapshotSupport.computer("),
                "档案面板保存必须用共享快照口径写电脑配置历史");
        assertTrue(extension.contains("snapshotSupport.server("),
                "档案面板保存必须用共享快照口径写服务器配置历史");
        assertTrue(serverInfo.contains("snapshotSupport.server("),
                "服务器台账服务必须用共享快照口径写配置历史（同一行不能有两种快照形状）");
    }

    @Test
    void equipmentIdentityIsAlwaysResolvedFromMdEquipmentLink() throws IOException
    {
        Path repo = repoRoot();
        for (String rel : List.of(
                "bory-gad/src/main/java/com/bory/gad/asset/service/impl/AssetItArchiveServiceImpl.java",
                "bory-gad/src/main/java/com/bory/gad/asset/service/impl/AssetServerInfoServiceImpl.java",
                "bory-gad/src/main/java/com/bory/gad/asset/service/impl/AssetSurveillanceDeviceServiceImpl.java",
                "bory-gad/src/main/java/com/bory/gad/asset/service/impl/AssetCameraInfoServiceImpl.java"))
        {
            String src = Files.readString(repo.resolve(rel));
            assertTrue(src.contains("equipmentLinkMapper.selectByAssetId"),
                    rel + " 必须经 md_equipment 挂接解析 equipment_id，不得直接信任前端载荷");
        }
    }

    private String readDdl(String fileName) throws IOException
    {
        return Files.readString(repoRoot().resolve(DDL_DIR).resolve(fileName));
    }

    /** 从模块目录往上找含 sql/equipment_v11 的仓库根，避免依赖 mvn 的调用位置 */
    private Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 4 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve(DDL_DIR)))
            {
                return dir;
            }
        }
        throw new IllegalStateException("未找到 " + DDL_DIR + "（自 " + System.getProperty("user.dir") + " 向上找）");
    }
}
