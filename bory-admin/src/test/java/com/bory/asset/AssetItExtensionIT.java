package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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

        AssetTransferLog log = transfer(assetId, "RECEIVE");
        log.setToUserId(adminId);
        log.setReason("新员工领用");
        AssetTransferLog saved = extensionService.executeTransfer(log);

        assertNotNull(saved.getId());
        assertTrue(saved.getTransferNo().startsWith("TR"), saved.getTransferNo());
        assertEquals("IDLE", saved.getBeforeStatus());
        assertEquals("IN_USE", saved.getAfterStatus());
        assertEquals(adminId, saved.getToUserId());
        assertNotNull(saved.getHandlerName());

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
    void repairingAsset_shouldOnlyAllowRepairOutOrScrap()
    {
        Long assetId = newAsset("SERVER");
        AssetTransferLog receive = transfer(assetId, "RECEIVE");
        receive.setToUserId(adminUserId());
        extensionService.executeTransfer(receive);

        AssetTransferLog repairIn = transfer(assetId, "REPAIR_IN");
        repairIn.setReason("硬盘故障");
        extensionService.executeTransfer(repairIn);
        assertEquals("REPAIRING", assetInfoMapper.selectById(assetId).getAssetStatus());

        ServiceException blocked = assertThrows(ServiceException.class,
                () -> extensionService.executeTransfer(transfer(assetId, "RECEIVE")));
        assertTrue(blocked.getMessage().contains("维修中的资产仅允许维修出库或报废"), blocked.getMessage());

        AssetTransferLog repairOut = extensionService.executeTransfer(transfer(assetId, "REPAIR_OUT"));
        assertEquals("IN_USE", repairOut.getAfterStatus(), "有保管人时维修出库应回到在用");
        assertEquals("IN_USE", assetInfoMapper.selectById(assetId).getAssetStatus());
    }

    @Test
    void scrapTransfer_shouldBeTerminal()
    {
        Long assetId = newAsset("COMPUTER");
        AssetTransferLog scrap = transfer(assetId, "SCRAP");
        scrap.setReason("主板烧毁");
        AssetTransferLog saved = extensionService.executeTransfer(scrap);
        assertEquals("SCRAPPED", saved.getAfterStatus());
        assertEquals("SCRAPPED", assetInfoMapper.selectById(assetId).getAssetStatus());

        ServiceException terminal = assertThrows(ServiceException.class,
                () -> extensionService.executeTransfer(transfer(assetId, "STOCKTAKE_ADJ")));
        assertTrue(terminal.getMessage().contains("已报废资产不允许流转"), terminal.getMessage());
    }

    @Test
    void stocktakeAdjust_shouldKeepStatusButWriteLog()
    {
        Long assetId = newAsset("CAMERA");
        AssetTransferLog log = extensionService.executeTransfer(transfer(assetId, "STOCKTAKE_ADJ"));
        assertEquals("IDLE", log.getBeforeStatus());
        assertEquals("IDLE", log.getAfterStatus());
        List<AssetTransferLog> logs = extensionService.listTransferLogsByAssetId(assetId);
        assertEquals(1, logs.size());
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
