package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetItComputer;
import com.bory.asset.domain.AssetItInfoDevice;
import com.bory.asset.domain.AssetItPortable;
import com.bory.asset.domain.AssetItServer;
import com.bory.asset.domain.AssetTransferLog;
import com.bory.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetItComputerMapper;
import com.bory.asset.mapper.AssetItServerMapper;
import com.bory.asset.service.IAssetInfoService;
import com.bory.asset.service.IAssetItExtensionService;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.ISysUserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * IT 资产扩展与流转端到端验证。
 * <p>
 * 覆盖：扩展档案一资产一行 upsert、CPU 线程推导、机柜 U 位冲突、借用归还日校验、
 * 流转动作驱动主档状态/归属迁移、维修中/报废态守卫。类带 {@link Transactional}，
 * 测试结束整体回滚。
 * </p>
 *
 * @author bory
 * @date 2026-12-06
 */
@SpringBootTest
@Transactional
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AssetItExtensionIT
{
    /** 国标细类 C01010301 工作台（末级、已配置默认折旧） */
    private static final Long CATEGORY_ID = 2128796513068146690L;

    @Autowired
    private IAssetInfoService assetInfoService;

    @Autowired
    private IAssetItExtensionService extensionService;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetItComputerMapper computerMapper;

    @Autowired
    private AssetItServerMapper serverMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 流转单号依赖编码中心规则 ASSET_TRANSFER（种子在 sql/asset/08 脚本第 6 节，
     * 生效引擎表为 sys_code_rule）。若测试库尚未执行过脚本，则在此补执行（全部语句幂等）。
     */
    @BeforeAll
    void ensureTransferRuleSeeded() throws Exception
    {
        Integer rules = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_code_rule WHERE rule_code = 'ASSET_TRANSFER' AND status = '0'",
                Integer.class);
        if (rules != null && rules > 0)
        {
            return;
        }
        Path script = null;
        for (String candidate : List.of("sql/asset/08_asset_it_extension.sql",
                "../sql/asset/08_asset_it_extension.sql"))
        {
            if (Files.exists(Path.of(candidate)))
            {
                script = Path.of(candidate);
                break;
            }
        }
        if (script == null)
        {
            throw new IllegalStateException("未找到 sql/asset/08_asset_it_extension.sql，无法初始化 ASSET_TRANSFER 规则");
        }
        Path finalScript = script;
        jdbcTemplate.execute((Connection connection) -> {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(new FileSystemResource(finalScript), "UTF-8"));
            return null;
        });
    }

    @Test
    void computerUpsert_shouldKeepOneRowAndDeriveCpuThreads()
    {
        Long assetId = newAsset("COMPUTER");
        AssetItComputer form = new AssetItComputer();
        form.setAssetId(assetId);
        form.setHostname("IT-PC-01");
        form.setComputerType("DESKTOP");
        form.setCpuModel("i5-12400");
        form.setCpuCores(8);
        form.setMemoryGb(16);
        form.setUpdateByName("伪造更新人");
        assertTrue(extensionService.saveOrUpdateComputer(form));
        assertEquals(16, form.getCpuThreads().intValue(), "CPU 线程数应按核数*2 推导");

        AssetItComputer again = new AssetItComputer();
        again.setAssetId(assetId);
        again.setHostname("IT-PC-01B");
        again.setCpuModel("i5-12400");
        again.setMemoryGb(32);
        assertTrue(extensionService.saveOrUpdateComputer(again));

        assertEquals(1, computerMapper.selectCount(new LambdaQueryWrapper<AssetItComputer>()
                .eq(AssetItComputer::getAssetId, assetId)), "同一资产应只有一行电脑扩展");
        AssetItComputer saved = extensionService.getComputerByAssetId(assetId);
        assertEquals("IT-PC-01B", saved.getHostname());
        assertEquals(32, saved.getMemoryGb());
        assertEquals(16, saved.getCpuThreads().intValue(), "未传线程数时不应覆盖已推导值");
        assertNotEquals("伪造更新人", saved.getUpdateByName(), "更新者姓名应由服务端填充，不得采用前端值");
        assertNotNull(saved.getUpdateByName(), "更新者姓名应由服务端填充");
    }

    @Test
    void serverUpsert_shouldRejectRackConflict()
    {
        Long assetA = newAsset("SERVER");
        Long assetB = newAsset("SERVER");

        assertTrue(extensionService.saveOrUpdateServer(newServer(assetA, "IT-CAB-A", 10, 2)));
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> extensionService.saveOrUpdateServer(newServer(assetB, "IT-CAB-A", 11, 2)));
        assertTrue(conflict.getMessage().contains("U 位区间存在占用冲突"), conflict.getMessage());

        // 错开区间可保存；自身更新不算冲突
        assertTrue(extensionService.saveOrUpdateServer(newServer(assetB, "IT-CAB-A", 12, 2)));
        assertEquals(1, serverMapper.selectCount(new LambdaQueryWrapper<AssetItServer>()
                .eq(AssetItServer::getAssetId, assetA)), "服务器扩展应一资产一行");
        assertTrue(extensionService.saveOrUpdateServer(newServer(assetA, "IT-CAB-A", 10, 2)));
    }

    @Test
    void portableTempBorrow_shouldRequireExpectedReturnDate()
    {
        Long assetId = newAsset("COMPUTER");
        AssetItPortable portable = new AssetItPortable();
        portable.setAssetId(assetId);
        portable.setDeviceType("LAPTOP");
        portable.setUsageMode("TEMP_BORROW");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> extensionService.saveOrUpdatePortable(portable));
        assertTrue(ex.getMessage().contains("预计归还日期不能为空"), ex.getMessage());

        portable.setExpectedReturnDate(LocalDate.now().plusDays(7));
        assertTrue(extensionService.saveOrUpdatePortable(portable));
        assertEquals(LocalDate.now().plusDays(7),
                extensionService.getPortableByAssetId(assetId).getExpectedReturnDate());
    }

    @Test
    void infoDevice_shouldRequireCategory()
    {
        Long assetId = newAsset("CAMERA");
        AssetItInfoDevice device = new AssetItInfoDevice();
        device.setAssetId(assetId);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> extensionService.saveOrUpdateInfoDevice(device));
        assertTrue(ex.getMessage().contains("设备大类不能为空"), ex.getMessage());

        device.setDeviceCategory("SECURITY");
        device.setMgmtIp("10.0.0.8");
        assertTrue(extensionService.saveOrUpdateInfoDevice(device));
        assertEquals("SECURITY", extensionService.getInfoDeviceByAssetId(assetId).getDeviceCategory());
    }

    @Test
    void receiveTransfer_shouldMoveAssetToInUseAndWriteLog()
    {
        Long assetId = newAsset("COMPUTER");
        Long adminId = adminUserId();

        AssetTransferLog log = transfer(assetId, " RECEIVE ");
        log.setToUserId(adminId);
        log.setReason("新员工领用");
        // 前端伪造字段应被服务端覆写
        log.setTransferNo("FAKE-001");
        log.setHandlerId(99999L);
        log.setHandlerName("伪造经办人");
        AssetTransferLog saved = extensionService.executeTransfer(log);

        assertNotNull(saved.getId());
        assertEquals("RECEIVE", saved.getActionType(), "动作应 trim 后落库");
        assertTrue(saved.getTransferNo().matches("TR-\\d{8}-\\d{4,}"), saved.getTransferNo());
        assertFalse(saved.getTransferNo().startsWith("FAKE"), "单号应由编码中心重新发放");
        assertNull(saved.getHandlerId(), "经办人ID应由服务端接管（无登录态回落 null）");
        assertFalse("伪造经办人".equals(saved.getHandlerName()), "经办人姓名不得采用前端值");
        assertEquals("IDLE", saved.getBeforeStatus());
        assertEquals("IN_USE", saved.getAfterStatus());
        assertEquals(adminId, saved.getToUserId());
        assertNotNull(saved.getToUserName(), "after 使用人姓名应回填");

        AssetInfo asset = assetInfoMapper.selectById(assetId);
        assertEquals("IN_USE", asset.getAssetStatus());
        assertEquals(adminId, asset.getCustodianId());
        assertNotNull(asset.getCustodianName());
        assertEquals(1, extensionService.listTransferLogsByAssetId(assetId).size());

        // 归还：清保管人 → IDLE，实际归还日默认当天
        AssetTransferLog returnLog = transfer(assetId, "RETURN");
        AssetTransferLog returned = extensionService.executeTransfer(returnLog);
        assertEquals("IN_USE", returned.getBeforeStatus());
        assertEquals("IDLE", returned.getAfterStatus());
        assertNull(returned.getToUserId(), "归还后 after 快照应无使用人");
        assertEquals(LocalDate.now(), returned.getActualReturnDate());
        AssetInfo afterReturn = assetInfoMapper.selectById(assetId);
        assertEquals("IDLE", afterReturn.getAssetStatus());
        assertNull(afterReturn.getCustodianId());
    }

    @Test
    void borrowWithoutReturnDate_shouldBeRejected()
    {
        Long assetId = newAsset("COMPUTER");
        AssetTransferLog log = transfer(assetId, "BORROW");
        log.setToUserId(adminUserId());
        ServiceException ex = assertThrows(ServiceException.class, () -> extensionService.executeTransfer(log));
        assertTrue(ex.getMessage().contains("借用必须填写预计归还日期"), ex.getMessage());
    }

    @Test
    void repairingAsset_shouldOnlyAllowStocktakeAdjust()
    {
        Long assetId = newAsset("SERVER");
        // 维修中状态由 EAM 报修置位，这里直接落库构造
        assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, assetId)
                .set(AssetInfo::getAssetStatus, "REPAIRING"));

        ServiceException blocked = assertThrows(ServiceException.class,
                () -> extensionService.executeTransfer(transfer(assetId, "RECEIVE")));
        assertTrue(blocked.getMessage().contains("维修中的资产仅允许盘点调整"), blocked.getMessage());

        // 维修中唯一允许的动作：盘点调整（只记台账不改状态，必须填原因）
        AssetTransferLog adjust = transfer(assetId, "STOCKTAKE_ADJ");
        ServiceException noReason = assertThrows(ServiceException.class,
                () -> extensionService.executeTransfer(adjust));
        assertTrue(noReason.getMessage().contains("盘点调整必须填写调整原因"), noReason.getMessage());

        adjust.setReason("维修盘点核对");
        AssetTransferLog saved = extensionService.executeTransfer(adjust);
        assertEquals("REPAIRING", saved.getAfterStatus());
        assertEquals("REPAIRING", assetInfoMapper.selectById(assetId).getAssetStatus());
    }

    @Test
    void scrappedAsset_shouldBeTerminalAndLegacyActionsUnsupported()
    {
        Long assetId = newAsset("COMPUTER");
        // 报废由 IAssetScrapService 办理，这里直接落库构造终态
        assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, assetId)
                .set(AssetInfo::getAssetStatus, "SCRAPPED"));

        ServiceException terminal = assertThrows(ServiceException.class,
                () -> extensionService.executeTransfer(transfer(assetId, "STOCKTAKE_ADJ")));
        assertTrue(terminal.getMessage().contains("已报废资产不允许流转"), terminal.getMessage());

        // 流转入口不再受理维修/报废动作，防止绕开 EAM 工单与报废单台账
        for (String legacy : List.of("REPAIR_IN", "REPAIR_OUT", "SCRAP"))
        {
            ServiceException unsupported = assertThrows(ServiceException.class,
                    () -> extensionService.executeTransfer(transfer(assetId, legacy)));
            assertTrue(unsupported.getMessage().contains("不支持的流转动作"), legacy + " 不应被流转入口受理");
        }
    }

    @Test
    void stocktakeAdjust_shouldKeepStatusButWriteLog()
    {
        Long assetId = newAsset("CAMERA");
        AssetTransferLog adjust = transfer(assetId, "STOCKTAKE_ADJ");
        adjust.setReason("季度盘点核对");
        AssetTransferLog log = extensionService.executeTransfer(adjust);
        assertEquals("IDLE", log.getBeforeStatus());
        assertEquals("IDLE", log.getAfterStatus());
        assertEquals(log.getFromPlaceId(), log.getToPlaceId(), "盘点不改变存放地点");
        List<AssetTransferLog> logs = extensionService.listTransferLogsByAssetId(assetId);
        assertEquals(1, logs.size());
    }

    @Test
    void transferWithoutDeptOrPlaceChange_shouldBeRejected()
    {
        Long assetId = newAsset("COMPUTER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> extensionService.executeTransfer(transfer(assetId, "TRANSFER")));
        assertTrue(ex.getMessage().contains("调拨至少需要变更部门或存放地点"), ex.getMessage());
    }

    @Test
    void transferWithDeptChange_shouldSnapshotAfterDept()
    {
        Long assetId = newAsset("COMPUTER");
        Long deptId = jdbcTemplate.queryForObject(
                "SELECT dept_id FROM sys_dept WHERE del_flag = '0' ORDER BY dept_id LIMIT 1", Long.class);
        assertNotNull(deptId, "测试库应有可用部门");
        AssetTransferLog log = transfer(assetId, "TRANSFER");
        log.setToDeptId(deptId);
        AssetTransferLog saved = extensionService.executeTransfer(log);

        assertEquals(deptId, saved.getToDeptId(), "after 部门ID应回填");
        assertNotNull(saved.getToDeptName(), "after 部门名称应回填");
        AssetInfo asset = assetInfoMapper.selectById(assetId);
        assertEquals(deptId, asset.getDeptId());
        assertEquals(saved.getAfterStatus(), asset.getAssetStatus());
    }

    @Test
    void unknownAction_shouldBeRejected()
    {
        Long assetId = newAsset("COMPUTER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> extensionService.executeTransfer(transfer(assetId, " FLY ")));
        assertTrue(ex.getMessage().contains("不支持的流转动作"), ex.getMessage());
    }

    @Test
    void serverUpsert_shouldRejectOutOfRangeU()
    {
        Long assetId = newAsset("SERVER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> extensionService.saveOrUpdateServer(newServer(assetId, "IT-CAB-Z", 47, 3)));
        assertTrue(ex.getMessage().contains("U位区间超出机柜上限"), ex.getMessage());
    }

    @Test
    void deleteAsset_shouldCleanItExtensionRows()
    {
        Long assetId = newAsset("COMPUTER");
        AssetItComputer form = new AssetItComputer();
        form.setAssetId(assetId);
        form.setHostname("DEL-PC-01");
        form.setCpuModel("i3-12100");
        assertTrue(extensionService.saveOrUpdateComputer(form));

        assetInfoService.deleteAsset(assetId);

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM asset_it_computer WHERE asset_id = ? AND del_flag = '2'",
                Integer.class, assetId), "删除资产应同事务逻辑删除 IT 扩展行");
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM asset_it_computer WHERE asset_id = ? AND del_flag = '0'",
                Integer.class, assetId));
    }

    private Long adminUserId()
    {
        SysUser admin = userService.selectUserByUserName("admin");
        assertNotNull(admin, "测试环境应有 admin 用户");
        return admin.getUserId();
    }

    private AssetItServer newServer(Long assetId, String cabinetNo, int startU, int rackUnits)
    {
        AssetItServer server = new AssetItServer();
        server.setAssetId(assetId);
        server.setHostname("SRV-" + assetId);
        server.setCabinetNo(cabinetNo);
        server.setStartU(startU);
        server.setRackUnits(rackUnits);
        server.setBusinessSystem("MES");
        server.setSaOwnerName("管理员");
        server.setCpuModel("Xeon 4310");
        server.setStorageRaidConfig("2x480G SSD RAID1");
        return server;
    }

    private AssetTransferLog transfer(Long assetId, String action)
    {
        AssetTransferLog log = new AssetTransferLog();
        log.setAssetId(assetId);
        log.setActionType(action);
        return log;
    }

    private Long newAsset(String category)
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("IT扩展验证-临时-" + System.nanoTime());
        dto.setAssetCategory(category);
        dto.setCategoryId(CATEGORY_ID);
        dto.setAcquisitionType("DOMESTIC");
        dto.setOriginalValue(new BigDecimal("1000.00"));
        return assetInfoService.insertAsset(dto);
    }
}
