package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.util.Date;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomEcnLog;
import com.bory.material.mapper.MaterialBomEcnLogMapper;
import com.bory.material.mapper.MaterialBomMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0132：BOM 归档/取消归档状态机。
 * 锁定口径：仅「已发布 -> 已归档」；重复归档拒绝；条件更新落空报并发变更；
 * 归档同时摘除默认版本标志（引擎/生效选取只认已发布+默认，归档后不再参与展开）；
 * 取消归档仅「已归档 -> 已发布」且同成品同类型无其它已发布版本。
 */
class MaterialBomArchiveTest
{
    private static final Long BOM_ID = 9L;
    private static final Long PARENT_MATERIAL_ID = 100L;

    private MaterialBomMapper bomMapper;

    private MaterialBomEcnLogMapper bomEcnLogMapper;

    private MaterialBomLifecycleServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MaterialBom.class);
    }

    @BeforeEach
    void setUp()
    {
        bomMapper = mock(MaterialBomMapper.class);
        bomEcnLogMapper = mock(MaterialBomEcnLogMapper.class);
        service = new MaterialBomLifecycleServiceImpl();
        inject("bomMapper", bomMapper);
        inject("bomEcnLogMapper", bomEcnLogMapper);
        inject("objectMapper", new ObjectMapper());
        when(bomMapper.lockParentMaterialForUpdate(PARENT_MATERIAL_ID)).thenReturn(PARENT_MATERIAL_ID);
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialBomLifecycleServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private MaterialBom bom(String status)
    {
        MaterialBom bom = new MaterialBom();
        bom.setId(BOM_ID);
        bom.setParentMaterialId(PARENT_MATERIAL_ID);
        bom.setBomType("1");
        bom.setBomVersion("V1.0");
        bom.setBomStatus(status);
        bom.setIsDefault("1");
        bom.setEffectiveTime(new Date());
        return bom;
    }

    private void stubBom(String status)
    {
        when(bomMapper.selectById(BOM_ID)).thenReturn(bom(status));
    }

    private LambdaUpdateWrapper<MaterialBom> captureUpdate()
    {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<MaterialBom>> captor =
                ArgumentCaptor.forClass((Class<LambdaUpdateWrapper<MaterialBom>>) (Class<?>) LambdaUpdateWrapper.class);
        verify(bomMapper).update(isNull(), captor.capture());
        return captor.getValue();
    }

    @Test
    void archivePublishedSetsArchivedAndClearsDefault()
    {
        stubBom("2");
        when(bomMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        service.archiveBom(BOM_ID, "tester");

        LambdaUpdateWrapper<MaterialBom> wrapper = captureUpdate();
        String sqlSet = wrapper.getSqlSet();
        // 状态 -> 3 已归档，同时摘除默认标志并留痕 update_by/gmt_modified
        assertTrue(sqlSet.contains("bom_status="));
        assertTrue(sqlSet.contains("is_default="));
        assertTrue(sqlSet.contains("update_by="));
        assertTrue(sqlSet.contains("update_time="));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("3"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("0"));
        verify(bomEcnLogMapper).insert(any(MaterialBomEcnLog.class));
    }

    @Test
    void archiveDraftRejected()
    {
        stubBom("0");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.archiveBom(BOM_ID, "tester"));
        assertTrue(ex.getMessage().contains("仅已发布状态可归档"));
        verify(bomMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(bomEcnLogMapper, never()).insert(any(MaterialBomEcnLog.class));
    }

    @Test
    void archiveAuditingRejected()
    {
        stubBom("1");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.archiveBom(BOM_ID, "tester"));
        assertTrue(ex.getMessage().contains("不允许执行归档操作"));
        verify(bomMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    void duplicateArchiveRejected()
    {
        // 幂等口径：重复归档显式拒绝而非静默成功
        stubBom("3");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.archiveBom(BOM_ID, "tester"));
        assertTrue(ex.getMessage().contains("重复归档将被拒绝"));
        verify(bomMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(bomEcnLogMapper, never()).insert(any(MaterialBomEcnLog.class));
    }

    @Test
    void archiveMissingBomRejected()
    {
        when(bomMapper.selectById(BOM_ID)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.archiveBom(BOM_ID, "tester"));
        assertTrue(ex.getMessage().contains("BOM不存在"));
    }

    @Test
    void archiveConcurrentStatusChangeRejected()
    {
        stubBom("2");
        when(bomMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.archiveBom(BOM_ID, "tester"));
        assertTrue(ex.getMessage().contains("状态已发生变化"));
        verify(bomEcnLogMapper, never()).insert(any(MaterialBomEcnLog.class));
    }

    @Test
    void unarchivePublishedAgainWhenNoOtherVersion()
    {
        stubBom("3");
        when(bomMapper.selectCount(any())).thenReturn(0L);
        when(bomMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        service.unarchiveBom(BOM_ID, "tester");

        LambdaUpdateWrapper<MaterialBom> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("bom_status="));
        // 恢复为「已发布 + 默认」：参数含 2 与 1
        assertTrue(wrapper.getParamNameValuePairs().containsValue("2"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("1"));
        verify(bomEcnLogMapper).insert(any(MaterialBomEcnLog.class));
    }

    @Test
    void unarchiveBlockedWhenOtherVersionPublished()
    {
        stubBom("3");
        when(bomMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.unarchiveBom(BOM_ID, "tester"));
        assertTrue(ex.getMessage().contains("不能直接取消归档"));
        verify(bomMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    void unarchiveOnlyFromArchived()
    {
        stubBom("2");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.unarchiveBom(BOM_ID, "tester"));
        assertTrue(ex.getMessage().contains("仅已归档状态可恢复"));
        verify(bomMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
    }
}
