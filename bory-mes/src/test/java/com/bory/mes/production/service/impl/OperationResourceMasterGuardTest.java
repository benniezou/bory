package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.service.IEamEquipmentService;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.service.IMoldService;
import com.bory.mes.production.domain.OperationResource;
import com.bory.mes.production.mapper.OperationResourceMapper;
import com.bory.mes.production.service.impl.OperationResourceServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工序资源要求主档守卫（Q091 / BORY-12-0170）：资源类型只接 EQUIPMENT/MOLD，
 * 工艺工序必须存在于 mes_routing_operation，资源主档必须存在且未报废/未停用
 * （EQUIPMENT → md_equipment，MOLD → mold），编码/名称由服务端按主档覆盖落快照，
 * 同工序同资源重复即拒。
 */
class OperationResourceMasterGuardTest
{
    private OperationResourceMapper operationResourceMapper;

    private IEamEquipmentService eamEquipmentService;

    private IMoldService moldService;

    private OperationResourceServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, OperationResource.class);
        TableInfoHelper.initTableInfo(assistant, EamEquipment.class);
        TableInfoHelper.initTableInfo(assistant, Mold.class);
        operationResourceMapper = mock(OperationResourceMapper.class);
        eamEquipmentService = mock(IEamEquipmentService.class);
        moldService = mock(IMoldService.class);
        service = new OperationResourceServiceImpl();
        inject(service, "operationResourceMapper", operationResourceMapper);
        inject(service, "eamEquipmentService", eamEquipmentService);
        inject(service, "moldService", moldService);

        when(operationResourceMapper.countRoutingOperation(anyLong())).thenReturn(1L);
        when(operationResourceMapper.selectCount(any())).thenReturn(0L);
        when(operationResourceMapper.insert(any(OperationResource.class))).thenReturn(1);
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = OperationResourceServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static OperationResource equipmentResource(Long routingOperationId, Long resourceId)
    {
        OperationResource r = new OperationResource();
        r.setRoutingOperationId(routingOperationId);
        r.setResourceType(OperationResource.TYPE_EQUIPMENT);
        r.setResourceId(resourceId);
        r.setQuantity(BigDecimal.ONE);
        return r;
    }

    private static OperationResource moldResource(Long resourceId)
    {
        OperationResource r = new OperationResource();
        r.setRoutingOperationId(200L);
        r.setResourceType(OperationResource.TYPE_MOLD);
        r.setResourceId(resourceId);
        return r;
    }

    @Test
    void createEquipmentSnapshotsMasterCodeName()
    {
        EamEquipment equipment = new EamEquipment();
        equipment.setId(7001L);
        equipment.setEquipCode("EQ-001");
        equipment.setAssetName("贴片机A");
        equipment.setStatus("RUNNING");
        when(eamEquipmentService.selectEamEquipmentById(7001L)).thenReturn(equipment);

        OperationResource saved = service.createOperationResource(equipmentResource(200L, 7001L), "tester");

        assertEquals("EQ-001", saved.getResourceCode());
        assertEquals("贴片机A", saved.getResourceName());
        assertEquals(1, saved.getRequiredFlag());
        assertEquals(BigDecimal.ONE, saved.getQuantity());
        assertEquals("tester", saved.getCreateBy());
        verify(operationResourceMapper).insert(saved);
    }

    @Test
    void createMoldSnapshotsMasterCodeName()
    {
        Mold mold = new Mold();
        mold.setId(500L);
        mold.setMoldCode("MD-001");
        mold.setMoldName("注塑模1");
        mold.setStatus("AVAILABLE");
        mold.setEnabled(1);
        when(moldService.selectMoldById(500L)).thenReturn(mold);

        OperationResource saved = service.createOperationResource(moldResource(500L), "tester");

        assertEquals("MD-001", saved.getResourceCode());
        assertEquals("注塑模1", saved.getResourceName());
        // 未传数量按默认 1 落库
        assertEquals(new BigDecimal("1"), saved.getQuantity());
    }

    @Test
    void createRejectsUnknownResourceType()
    {
        OperationResource r = equipmentResource(200L, 7001L);
        r.setResourceType("SKILL");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.createOperationResource(r, "t"));
        assertTrue(ex.getMessage().contains("EQUIPMENT"), ex.getMessage());
    }

    @Test
    void createRejectsMissingRoutingOperation()
    {
        when(operationResourceMapper.countRoutingOperation(anyLong())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createOperationResource(equipmentResource(999L, 7001L), "t"));
        assertTrue(ex.getMessage().contains("工艺工序不存在"), ex.getMessage());
    }

    @Test
    void createRejectsUnknownEquipmentMaster()
    {
        when(eamEquipmentService.selectEamEquipmentById(7001L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createOperationResource(equipmentResource(200L, 7001L), "t"));
        assertTrue(ex.getMessage().contains("设备台账"), ex.getMessage());
    }

    @Test
    void createRejectsScrappedEquipment()
    {
        EamEquipment equipment = new EamEquipment();
        equipment.setId(7001L);
        equipment.setEquipCode("EQ-001");
        equipment.setAssetName("贴片机A");
        equipment.setStatus("SCRAPPED");
        when(eamEquipmentService.selectEamEquipmentById(7001L)).thenReturn(equipment);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createOperationResource(equipmentResource(200L, 7001L), "t"));
        assertTrue(ex.getMessage().contains("已报废"), ex.getMessage());
        verify(operationResourceMapper, never()).insert(any(OperationResource.class));
    }

    @Test
    void createRejectsDisabledMold()
    {
        Mold mold = new Mold();
        mold.setId(500L);
        mold.setMoldCode("MD-001");
        mold.setMoldName("注塑模1");
        mold.setStatus("AVAILABLE");
        mold.setEnabled(0);
        when(moldService.selectMoldById(500L)).thenReturn(mold);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createOperationResource(moldResource(500L), "t"));
        assertTrue(ex.getMessage().contains("已停用"), ex.getMessage());
    }

    @Test
    void createRejectsDuplicateResourceOnSameOperation()
    {
        when(operationResourceMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createOperationResource(equipmentResource(200L, 7001L), "t"));
        assertTrue(ex.getMessage().contains("重复"), ex.getMessage());
    }

    @Test
    void createRejectsNegativeQuantity()
    {
        OperationResource r = equipmentResource(200L, 7001L);
        r.setQuantity(new BigDecimal("-1"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.createOperationResource(r, "t"));
        assertTrue(ex.getMessage().contains("不能为负数"), ex.getMessage());
    }

    @Test
    void updateRejectsUnknownRow()
    {
        when(operationResourceMapper.selectById(1L)).thenReturn(null);
        OperationResource r = equipmentResource(200L, 7001L);
        r.setId(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateOperationResource(r, "t"));
        assertTrue(ex.getMessage().contains("不存在"), ex.getMessage());
    }

    @Test
    void updateRefreshesSnapshotFromMaster()
    {
        OperationResource exists = equipmentResource(200L, 7001L);
        exists.setId(1L);
        exists.setResourceCode("OLD");
        when(operationResourceMapper.selectById(1L)).thenReturn(exists);
        EamEquipment equipment = new EamEquipment();
        equipment.setId(7001L);
        equipment.setEquipCode("EQ-001");
        equipment.setAssetName("贴片机A改");
        equipment.setStatus("STANDBY");
        when(eamEquipmentService.selectEamEquipmentById(7001L)).thenReturn(equipment);

        OperationResource patch = equipmentResource(200L, 7001L);
        patch.setId(1L);
        patch.setResourceCode("客户端伪造编码");
        service.updateOperationResource(patch, "t");

        assertEquals("EQ-001", patch.getResourceCode());
        assertEquals("贴片机A改", patch.getResourceName());
        verify(operationResourceMapper).updateById(patch);
    }
}
