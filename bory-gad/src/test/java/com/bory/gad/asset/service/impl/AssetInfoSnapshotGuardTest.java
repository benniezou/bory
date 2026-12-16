package com.bory.gad.asset.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.asset.domain.AssetCategory;
import com.bory.gad.asset.domain.AssetDepreciationDetail;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.gad.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.service.IAssetCategoryDepreciationService;
import com.bory.gad.asset.service.IAssetCategoryService;
import com.bory.common.exception.ServiceException;
import com.bory.gad.asset.service.impl.AssetInfoServiceImpl;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * BORY-12-0347：建档/编辑接受客户端自报 assetStatus 与无界折旧快照（负净值、
 * 超原值累计折旧可入库）。守卫必须落在服务端共用规范化入口 validateBaseFields：
 * API 通道（POST/PUT /asset/info，控制器带 @Validated）与 Excel 导入通道
 * （importAssetRow 组装 DTO 后复用 insertAsset/updateAsset）在这里同口径拦截。
 */
class AssetInfoSnapshotGuardTest
{
    private static final Long CATEGORY_ID = 9L;

    private AssetInfoMapper assetInfoMapper;
    private IAssetCategoryService categoryService;
    private IAssetCategoryDepreciationService categoryDepreciationService;
    private BusinessNumberService businessNumberService;
    private AssetDepreciationDetailMapper depreciationDetailMapper;
    private AssetInfoServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, AssetInfo.class);
        TableInfoHelper.initTableInfo(assistant, AssetDepreciationDetail.class);
    }

    @BeforeEach
    void setUp()
    {
        assetInfoMapper = mock(AssetInfoMapper.class);
        categoryService = mock(IAssetCategoryService.class);
        categoryDepreciationService = mock(IAssetCategoryDepreciationService.class);
        businessNumberService = mock(BusinessNumberService.class);
        depreciationDetailMapper = mock(AssetDepreciationDetailMapper.class);
        service = new AssetInfoServiceImpl();
        inject("assetInfoMapper", assetInfoMapper);
        inject("categoryService", categoryService);
        inject("categoryDepreciationService", categoryDepreciationService);
        inject("businessNumberService", businessNumberService);
        inject("depreciationDetailMapper", depreciationDetailMapper);

        AssetCategory category = new AssetCategory();
        category.setId(CATEGORY_ID);
        category.setCategoryCode("JX");
        category.setCategoryName("机械类");
        when(categoryService.requireEnabledLeafCategory(CATEGORY_ID)).thenReturn(category);
        when(businessNumberService.generate(any(), any())).thenReturn("JX-202612-00001");
        when(categoryDepreciationService.selectEnabledByCategoryId(CATEGORY_ID)).thenReturn(null);
    }

    // ---------- assetStatus 白名单 ----------

    @Test
    void insertRejectsClientSelfReportedUnknownAssetStatus()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        // 字典中文名/任意自报值不属于 API 通道取值域（Excel 通道由 normalizeAssetStatus 先转码）
        dto.setAssetStatus("闲置");

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));
        assertEquals("资产状态不合法：闲置", e.getMessage());
        verify(assetInfoMapper, never()).insert(any(AssetInfo.class));
    }

    @Test
    void insertRejectsUnknownAssetStatusCode()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setAssetStatus("DESTROYED");

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));
        assertEquals("资产状态不合法：DESTROYED", e.getMessage());
        verify(assetInfoMapper, never()).insert(any(AssetInfo.class));
    }

    // ---------- 累计折旧有界 ----------

    @Test
    void insertRejectsNegativeAccumulatedDepreciation()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setAccumulatedDepreciation(new BigDecimal("-1"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));
        assertEquals("累计折旧不能为负数", e.getMessage());
        verify(assetInfoMapper, never()).insert(any(AssetInfo.class));
    }

    @Test
    void insertRejectsAccumulatedDepreciationAboveOriginalValue()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setOriginalValue(new BigDecimal("100"));
        dto.setAccumulatedDepreciation(new BigDecimal("150"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));
        assertEquals("累计折旧不能超过原值", e.getMessage());
        verify(assetInfoMapper, never()).insert(any(AssetInfo.class));
    }

    // ---------- 净值一致性 ----------

    @Test
    void insertRejectsNegativeNetValue()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setOriginalValue(new BigDecimal("100"));
        dto.setNetValue(new BigDecimal("-5"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));
        assertEquals("净值不能为负数", e.getMessage());
        verify(assetInfoMapper, never()).insert(any(AssetInfo.class));
    }

    @Test
    void insertRejectsNetValueInconsistentWithSnapshot()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setOriginalValue(new BigDecimal("100"));
        dto.setAccumulatedDepreciation(new BigDecimal("20"));
        dto.setNetValue(new BigDecimal("95"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));
        assertEquals("净值必须等于原值减累计折旧", e.getMessage());
        verify(assetInfoMapper, never()).insert(any(AssetInfo.class));
    }

    @Test
    void updateSharesSameSnapshotGuardAsInsert()
    {
        // Excel 更新通道与 API 编辑通道同样复用 validateBaseFields：坏快照不能从编辑口入库
        when(assetInfoMapper.selectByIdForUpdate(7L)).thenReturn(existingAsset());
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setId(7L);
        dto.setAccumulatedDepreciation(new BigDecimal("9999"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateAsset(dto));
        assertEquals("累计折旧不能超过原值", e.getMessage());
        verify(assetInfoMapper, never()).update(any(), any());
    }

    // ---------- 合法历史迁移快照必须放行（防过度拦截） ----------

    @Test
    void insertAcceptsConsistentMigrationSnapshotAndTrimsStatus()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setOriginalValue(new BigDecimal("1000"));
        dto.setAccumulatedDepreciation(new BigDecimal("300"));
        dto.setNetValue(new BigDecimal("700"));
        dto.setAssetStatus(" IN_USE ");
        when(assetInfoMapper.insert(any(AssetInfo.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, AssetInfo.class).setId(101L);
            return 1;
        });

        Long id = service.insertAsset(dto);

        assertEquals(101L, id);
        ArgumentCaptor<AssetInfo> captor = ArgumentCaptor.forClass(AssetInfo.class);
        verify(assetInfoMapper).insert(captor.capture());
        AssetInfo saved = captor.getValue();
        assertEquals(new BigDecimal("300"), saved.getAccumulatedDepreciation());
        assertEquals(new BigDecimal("700"), saved.getNetValue());
        assertEquals("IN_USE", saved.getAssetStatus(), "状态应规范化为去空格的业务码");
    }

    @Test
    void insertWithoutSnapshotKeepsDerivedDefaults()
    {
        AssetInfoSaveDTO dto = validBaseDto();
        dto.setOriginalValue(new BigDecimal("1000"));
        when(assetInfoMapper.insert(any(AssetInfo.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, AssetInfo.class).setId(102L);
            return 1;
        });

        service.insertAsset(dto);

        ArgumentCaptor<AssetInfo> captor = ArgumentCaptor.forClass(AssetInfo.class);
        verify(assetInfoMapper).insert(captor.capture());
        AssetInfo saved = captor.getValue();
        assertEquals(BigDecimal.ZERO, saved.getAccumulatedDepreciation());
        assertEquals(new BigDecimal("1000"), saved.getNetValue());
        assertEquals("IDLE", saved.getAssetStatus(), "未显式指定状态时仍按保管人推断");
    }

    private static AssetInfoSaveDTO validBaseDto()
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("测试资产");
        dto.setAssetCategory("GENERAL");
        dto.setCategoryId(CATEGORY_ID);
        dto.setAcquisitionType("DOMESTIC");
        dto.setOriginalValue(new BigDecimal("1000"));
        dto.setResidualRate(new BigDecimal("5"));
        dto.setUsefulLifeMonths(120);
        return dto;
    }

    private static AssetInfo existingAsset()
    {
        AssetInfo existing = new AssetInfo();
        existing.setId(7L);
        existing.setAssetCode("JX-202612-00001");
        existing.setAssetName("测试资产");
        existing.setAssetCategory("GENERAL");
        existing.setCategoryId(CATEGORY_ID);
        existing.setCategoryCode("JX");
        existing.setCategoryName("机械类");
        existing.setAcquisitionType("DOMESTIC");
        existing.setOriginalValue(new BigDecimal("1000"));
        existing.setResidualRate(new BigDecimal("5"));
        existing.setUsefulLifeMonths(120);
        existing.setDepreciationMethod("STRAIGHT_LINE");
        existing.setDepreciationStartRule("NEXT_MONTH");
        existing.setAssetStatus("IDLE");
        existing.setDelFlag("0");
        return existing;
    }

    private void inject(String field, Object value)
    {
        try
        {
            java.lang.reflect.Field f = AssetInfoServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
