package com.bory.eam.equipment.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.mapper.AssetCategoryMapper;
import com.bory.fms.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.eam.repair.domain.AssetRepairRecord;
import com.bory.eam.calibration.domain.EamCalibrationRecord;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.maintenance.domain.EamMaintTask;
import com.bory.eam.equipment.domain.vo.EamEquipmentDetailVO;
import com.bory.eam.repair.mapper.AssetRepairRecordMapper;
import com.bory.eam.calibration.mapper.EamCalibrationRecordMapper;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;
import com.bory.eam.maintenance.mapper.EamMaintTaskMapper;
import com.bory.eam.equipment.service.impl.EamEquipmentServiceImpl;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * P4-050：设备详情聚合的来源资产/维修/保养/校准必须按子资源权限裁剪，
 * 只有 eam:equipment:query 的账号不得顺带读到这些块，对应子查询也不应触碰数据库。
 */
@ExtendWith(MockitoExtension.class)
class EamEquipmentDetailPermiTrimTest
{
    @Mock
    private EamEquipmentMapper equipmentMapper;

    @Mock
    private AssetInfoMapper assetInfoMapper;

    @Mock
    private AssetCategoryMapper assetCategoryMapper;

    @Mock
    private AssetEquipmentInfoMapper assetEquipmentInfoMapper;

    @Mock
    private AssetRepairRecordMapper assetRepairRecordMapper;

    @Mock
    private EamMaintTaskMapper maintenanceTaskMapper;

    @Mock
    private EamCalibrationRecordMapper calibrationRecordMapper;

    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private EamEquipmentServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, AssetRepairRecord.class);
        TableInfoHelper.initTableInfo(assistant, EamMaintTask.class);
        TableInfoHelper.initTableInfo(assistant, EamCalibrationRecord.class);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void detailHidesSubResourcesWithoutPermissions()
    {
        loginAs(Set.of("eam:equipment:query"));
        EamEquipment eq = new EamEquipment();
        eq.setId(9L);
        eq.setAssetId(77L);
        when(equipmentMapper.selectEquipmentLedgerById(9L)).thenReturn(eq);

        EamEquipmentDetailVO vo = service.selectEamEquipmentDetail(9L);

        assertNotNull(vo.getEquipment());
        assertNull(vo.getAsset());
        assertTrue(vo.getRecentRepairs().isEmpty());
        assertTrue(vo.getRecentMaintenances().isEmpty());
        assertTrue(vo.getRecentCalibrations().isEmpty());
        verify(assetInfoMapper, never()).selectById(any());
        verify(assetRepairRecordMapper, never()).selectList(any());
        verify(maintenanceTaskMapper, never()).selectList(any());
        verify(calibrationRecordMapper, never()).selectList(any());
    }

    @Test
    void detailIncludesSubResourcesWithPermissions()
    {
        loginAs(Set.of("eam:equipment:query", "asset:info:query", "eam:repair:query",
                "eam:maintenance:query", "eam:calibration:query"));
        EamEquipment eq = new EamEquipment();
        eq.setId(9L);
        eq.setAssetId(77L);
        when(equipmentMapper.selectEquipmentLedgerById(9L)).thenReturn(eq);
        AssetInfo asset = new AssetInfo();
        when(assetInfoMapper.selectById(77L)).thenReturn(asset);
        AssetRepairRecord repair = new AssetRepairRecord();
        EamMaintTask maintenance = new EamMaintTask();
        EamCalibrationRecord calibration = new EamCalibrationRecord();
        when(assetRepairRecordMapper.selectList(any())).thenReturn(List.of(repair));
        when(maintenanceTaskMapper.selectList(any())).thenReturn(List.of(maintenance));
        when(calibrationRecordMapper.selectList(any())).thenReturn(List.of(calibration));

        EamEquipmentDetailVO vo = service.selectEamEquipmentDetail(9L);

        assertEquals(asset, vo.getAsset());
        assertEquals(List.of(repair), vo.getRecentRepairs());
        assertEquals(List.of(maintenance), vo.getRecentMaintenances());
        assertEquals(List.of(calibration), vo.getRecentCalibrations());
    }

    private void loginAs(Set<String> permissions)
    {
        User user = new User();
        user.setUserId(2L);
        user.setUserName("operator2");
        LoginUser loginUser = new LoginUser(2L, 100L, user, permissions);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
