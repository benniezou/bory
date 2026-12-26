package com.bory.eam.equipment.service.impl;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 设备档案只读端口（跨模块 MES 报工/工序资源调用）：按主键与按编号查询的入参守卫与去空白。
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class EamEquipmentReadPortTest
{
    @Mock
    private EamEquipmentMapper equipmentMapper;

    @InjectMocks
    private EamEquipmentServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(EamEquipmentMapper.class.getName());
        if (TableInfoHelper.getTableInfo(EamEquipment.class) == null)
        {
            TableInfoHelper.initTableInfo(assistant, EamEquipment.class);
        }
    }

    @Test
    void selectByIdReturnsMapperRow()
    {
        EamEquipment row = new EamEquipment();
        row.setId(7001L);
        when(equipmentMapper.selectById(7001L)).thenReturn(row);

        assertSame(row, service.selectEamEquipmentById(7001L));
    }

    @Test
    void selectByIdRejectsNullIdWithoutTouchingMapper()
    {
        assertNull(service.selectEamEquipmentById(null));
        verify(equipmentMapper, never()).selectById(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByCodeTrimsCodeBeforeLookup()
    {
        EamEquipment row = new EamEquipment();
        row.setEquipCode("EQ-001");
        when(equipmentMapper.selectOne(any())).thenReturn(row);

        assertSame(row, service.selectEamEquipmentByCode(" EQ-001 "));
        ArgumentCaptor<Wrapper<EamEquipment>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(equipmentMapper).selectOne(captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getSqlSegment();
        assertTrue(wrapper.getParamNameValuePairs().containsValue("EQ-001"),
                "按编号查询应使用去首尾空白后的编号");
    }

    @Test
    void selectByCodeRejectsBlankCodeWithoutTouchingMapper()
    {
        assertNull(service.selectEamEquipmentByCode(null));
        assertNull(service.selectEamEquipmentByCode("   "));
        verify(equipmentMapper, never()).selectOne(any());
    }
}
