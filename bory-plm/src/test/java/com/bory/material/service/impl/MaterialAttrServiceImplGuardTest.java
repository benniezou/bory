package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialAttrDef;
import com.bory.material.domain.MaterialAttrValue;
import com.bory.material.mapper.MaterialAttrDefMapper;
import com.bory.material.mapper.MaterialAttrValueMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.system.mapper.SysDictDataMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Q054 / BORY-12-0127 物料扩展属性承载模型守卫：
 * 定义端编码唯一且不可变更、字典型属性必须挂接已配置字典；
 * 取值端物料必须存在、定义必须启用、值按类型域校验（数值/日期/字典值），
 * 空值提交视为清理，存在定义元数据时按定义装配名称/类型；
 * 定义存在有效取值时禁止删除。
 */
class MaterialAttrServiceImplGuardTest
{
    private MaterialAttrDefMapper attrDefMapper;

    private MaterialAttrValueMapper attrValueMapper;

    private MaterialMapper materialMapper;

    private SysDictDataMapper dictDataMapper;

    private MaterialAttrServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据，先注册实体（对齐 Q053 查重测试惯例）
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MaterialAttrDef.class);
        TableInfoHelper.initTableInfo(assistant, MaterialAttrValue.class);
        attrDefMapper = mock(MaterialAttrDefMapper.class);
        attrValueMapper = mock(MaterialAttrValueMapper.class);
        materialMapper = mock(MaterialMapper.class);
        dictDataMapper = mock(SysDictDataMapper.class);
        service = new MaterialAttrServiceImpl();
        inject("attrDefMapper", attrDefMapper);
        inject("attrValueMapper", attrValueMapper);
        inject("materialMapper", materialMapper);
        inject("dictDataMapper", dictDataMapper);
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialAttrServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private MaterialAttrDef def(String code, String type, String status)
    {
        MaterialAttrDef d = new MaterialAttrDef();
        d.setId(10L);
        d.setAttrCode(code);
        d.setAttrName("环保等级");
        d.setAttrType(type);
        d.setStatus(status);
        return d;
    }

    private SysDictData dictValue(String value)
    {
        SysDictData dictData = new SysDictData();
        dictData.setDictType("erp_env_grade");
        dictData.setDictValue(value);
        dictData.setStatus("0");
        return dictData;
    }

    // ==================== 定义端 ====================

    @Test
    void insertDefRejectedWhenCodeDuplicated()
    {
        when(attrDefMapper.selectCount(any())).thenReturn(1L);
        MaterialAttrDef input = new MaterialAttrDef();
        input.setAttrCode("ENV_GRADE");
        input.setAttrName("环保等级");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertAttrDef(input));
        assertTrue(ex.getMessage().contains("已存在"));
        verify(attrDefMapper, never()).insert(any(MaterialAttrDef.class));
    }

    @Test
    void insertDefRejectedWhenDictAttrWithoutConfiguredDict()
    {
        when(attrDefMapper.selectCount(any())).thenReturn(0L);
        MaterialAttrDef input = new MaterialAttrDef();
        input.setAttrCode("ENV_GRADE");
        input.setAttrName("环保等级");
        input.setAttrType("4");

        // 缺字典类型
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertAttrDef(input));
        assertTrue(ex.getMessage().contains("必须指定字典类型"));

        // 字典类型存在但未配置字典数据
        input.setDictType("erp_env_grade");
        when(dictDataMapper.countDictDataByType("erp_env_grade")).thenReturn(0);
        ServiceException ex2 = assertThrows(ServiceException.class, () -> service.insertAttrDef(input));
        assertTrue(ex2.getMessage().contains("不存在或未配置字典数据"));
        verify(attrDefMapper, never()).insert(any(MaterialAttrDef.class));
    }

    @Test
    void insertDefNormalizesCodeAndDefaultsTypeStatus()
    {
        when(attrDefMapper.selectCount(any())).thenReturn(0L);
        when(attrDefMapper.insert(any(MaterialAttrDef.class))).thenReturn(1);
        MaterialAttrDef input = new MaterialAttrDef();
        input.setAttrCode(" env_grade ");
        input.setAttrName(" 环保等级 ");

        assertEquals(1, service.insertAttrDef(input));
        ArgumentCaptor<MaterialAttrDef> captor = ArgumentCaptor.forClass(MaterialAttrDef.class);
        verify(attrDefMapper).insert(captor.capture());
        MaterialAttrDef saved = captor.getValue();
        assertEquals("ENV_GRADE", saved.getAttrCode());
        assertEquals("环保等级", saved.getAttrName());
        assertEquals("1", saved.getAttrType());
        assertEquals("0", saved.getStatus());
    }

    @Test
    void updateDefKeepsCodeImmutableAndRejectsUnknownId()
    {
        when(attrDefMapper.selectById(99L)).thenReturn(null);
        MaterialAttrDef missing = new MaterialAttrDef();
        missing.setId(99L);
        missing.setAttrName("改名");
        assertThrows(ServiceException.class, () -> service.updateAttrDef(missing));

        when(attrDefMapper.selectById(10L)).thenReturn(def("ENV_GRADE", "1", "0"));
        when(attrDefMapper.updateById(any(MaterialAttrDef.class))).thenReturn(1);
        MaterialAttrDef input = new MaterialAttrDef();
        input.setId(10L);
        input.setAttrCode("HACKED");
        input.setAttrName(" 表面处理 ");

        assertEquals(1, service.updateAttrDef(input));
        ArgumentCaptor<MaterialAttrDef> captor = ArgumentCaptor.forClass(MaterialAttrDef.class);
        verify(attrDefMapper).updateById(captor.capture());
        // 编码是取值表锚点，提交什么都不会被落库
        assertNull(captor.getValue().getAttrCode());
        assertEquals("表面处理", captor.getValue().getAttrName());
    }

    @Test
    void deleteDefBlockedWhenValuesStillExist()
    {
        when(attrDefMapper.selectBatchIds(any())).thenReturn(List.of(def("ENV_GRADE", "1", "0")));
        when(attrValueMapper.selectCount(any())).thenReturn(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.deleteAttrDefByIds(new Long[]{10L}));
        assertTrue(ex.getMessage().contains("禁止删除"));
        verify(attrDefMapper, never()).deleteByIds(any());
    }

    // ==================== 取值端 ====================

    @Test
    void saveValueRejectedWhenMaterialMissing()
    {
        when(materialMapper.selectById(1L)).thenReturn(null);
        MaterialAttrValue input = new MaterialAttrValue();
        input.setMaterialId(1L);
        input.setAttrCode("ENV_GRADE");
        input.setAttrValue("A");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.saveAttrValue(input));
        assertTrue(ex.getMessage().contains("物料不存在"));
        verify(attrValueMapper, never()).insert(any(MaterialAttrValue.class));
    }

    @Test
    void saveValueRejectedWhenDefMissingOrDisabled()
    {
        when(materialMapper.selectById(1L)).thenReturn(new Material());
        when(attrDefMapper.selectOne(any())).thenReturn(null);
        MaterialAttrValue input = new MaterialAttrValue();
        input.setMaterialId(1L);
        input.setAttrCode("ENV_GRADE");
        input.setAttrValue("A");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.saveAttrValue(input));
        assertTrue(ex.getMessage().contains("未定义"));

        when(attrDefMapper.selectOne(any())).thenReturn(def("ENV_GRADE", "1", "1"));
        ServiceException ex2 = assertThrows(ServiceException.class, () -> service.saveAttrValue(input));
        assertTrue(ex2.getMessage().contains("已停用"));
    }

    @Test
    void saveValueRejectsValueOutsideTypeDef()
    {
        when(materialMapper.selectById(1L)).thenReturn(new Material());
        MaterialAttrValue input = new MaterialAttrValue();
        input.setMaterialId(1L);
        input.setAttrCode("WEIGHT_G");
        input.setAttrValue("约500");

        // 数值型：不可解析拒绝
        when(attrDefMapper.selectOne(any())).thenReturn(def("WEIGHT_G", "2", "0"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.saveAttrValue(input));
        assertTrue(ex.getMessage().contains("要求数值"));

        // 日期型：非法历法拒绝（严格模式，2026-02-31 不放行）
        input.setAttrCode("CERT_DATE");
        when(attrDefMapper.selectOne(any())).thenReturn(def("CERT_DATE", "3", "0"));
        input.setAttrValue("2026-02-31");
        ServiceException ex2 = assertThrows(ServiceException.class, () -> service.saveAttrValue(input));
        assertTrue(ex2.getMessage().contains("要求日期"));

        // 字典型：值域外拒绝
        input.setAttrCode("ENV_GRADE");
        MaterialAttrDef dictDef = def("ENV_GRADE", "4", "0");
        dictDef.setDictType("erp_env_grade");
        when(attrDefMapper.selectOne(any())).thenReturn(dictDef);
        when(dictDataMapper.selectDictDataByType("erp_env_grade"))
                .thenReturn(List.of(dictValue("A"), dictValue("B")));
        input.setAttrValue("X");
        ServiceException ex3 = assertThrows(ServiceException.class, () -> service.saveAttrValue(input));
        assertTrue(ex3.getMessage().contains("字典值"));
        verify(attrValueMapper, never()).insert(any(MaterialAttrValue.class));
    }

    @Test
    void saveValueUpsertsExistingRow()
    {
        when(materialMapper.selectById(1L)).thenReturn(new Material());
        when(attrDefMapper.selectOne(any())).thenReturn(def("ENV_GRADE", "1", "0"));
        MaterialAttrValue existing = new MaterialAttrValue();
        existing.setId(77L);
        existing.setMaterialId(1L);
        existing.setAttrCode("ENV_GRADE");
        existing.setAttrValue("A");
        when(attrValueMapper.selectOne(any())).thenReturn(existing);
        when(attrValueMapper.updateById(any(MaterialAttrValue.class))).thenReturn(1);

        MaterialAttrValue input = new MaterialAttrValue();
        input.setMaterialId(1L);
        input.setAttrCode("ENV_GRADE");
        input.setAttrValue(" B ");
        assertEquals(1, service.saveAttrValue(input));
        ArgumentCaptor<MaterialAttrValue> captor = ArgumentCaptor.forClass(MaterialAttrValue.class);
        verify(attrValueMapper).updateById(captor.capture());
        assertEquals(77L, captor.getValue().getId());
        assertEquals("B", captor.getValue().getAttrValue());
        verify(attrValueMapper, never()).insert(any(MaterialAttrValue.class));
    }

    @Test
    void saveValueInsertsWhenAbsent()
    {
        when(materialMapper.selectById(1L)).thenReturn(new Material());
        when(attrDefMapper.selectOne(any())).thenReturn(def("ENV_GRADE", "1", "0"));
        when(attrValueMapper.selectOne(any())).thenReturn(null);
        when(attrValueMapper.insert(any(MaterialAttrValue.class))).thenReturn(1);

        MaterialAttrValue input = new MaterialAttrValue();
        input.setMaterialId(1L);
        input.setAttrCode("ENV_GRADE");
        input.setAttrValue("A");
        assertEquals(1, service.saveAttrValue(input));
        verify(attrValueMapper).insert(any(MaterialAttrValue.class));
    }

    @Test
    void saveBlankValueClearsRow()
    {
        when(materialMapper.selectById(1L)).thenReturn(new Material());
        when(attrDefMapper.selectOne(any())).thenReturn(def("ENV_GRADE", "1", "0"));
        when(attrValueMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(1);

        MaterialAttrValue input = new MaterialAttrValue();
        input.setMaterialId(1L);
        input.setAttrCode("ENV_GRADE");
        input.setAttrValue("   ");
        assertEquals(1, service.saveAttrValue(input));
        verify(attrValueMapper).delete(any(LambdaQueryWrapper.class));
        verify(attrValueMapper, never()).insert(any(MaterialAttrValue.class));
    }

    @Test
    void valueListFillsDefMetadata()
    {
        MaterialAttrValue row = new MaterialAttrValue();
        row.setMaterialId(1L);
        row.setAttrCode("ENV_GRADE");
        row.setAttrValue("A");
        when(attrValueMapper.selectList(any())).thenReturn(new java.util.ArrayList<>(List.of(row)));
        when(attrDefMapper.selectList(any())).thenReturn(List.of(def("ENV_GRADE", "4", "0")));

        List<MaterialAttrValue> list = service.selectAttrValuesByMaterial(1L);
        assertEquals(1, list.size());
        assertEquals("环保等级", list.get(0).getAttrName());
        assertEquals("4", list.get(0).getAttrType());
    }

    @Test
    void valueListRequiresMaterialId()
    {
        assertThrows(ServiceException.class, () -> service.selectAttrValuesByMaterial(null));
        verify(dictDataMapper, never()).selectDictDataByType(anyString());
    }
}
