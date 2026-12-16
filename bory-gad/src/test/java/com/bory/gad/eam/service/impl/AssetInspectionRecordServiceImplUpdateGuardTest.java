package com.bory.gad.eam.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.gad.eam.service.impl.AssetInspectionRecordServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.eam.domain.AssetInspectionRecord;
import com.bory.gad.eam.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.gad.eam.mapper.AssetInspectionRecordDetailMapper;
import com.bory.gad.eam.mapper.AssetInspectionRecordMapper;
import com.bory.gad.eam.mapper.AssetRepairRecordMapper;
import com.bory.gad.eam.mapper.EamEquipmentMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 点检记录编辑通道守卫（P4-028 零约束接口补最小校验）：
 * 记录是设备点检的历史证据，资产/关联设备不允许经 edit 更换（与"跨项目不可移动"惯例对齐）；
 * business_type 与创建同口径由资产大类服务端推导，不接受客户端自报。
 *
 * @author bory
 */
class AssetInspectionRecordServiceImplUpdateGuardTest
{
    private static final Long RECORD_ID = 51L;
    private static final Long ORIGINAL_ASSET = 100L;
    private static final Long OTHER_ASSET = 200L;

    private AssetInspectionRecordMapper recordMapper;
    private AssetInfoMapper assetInfoMapper;
    private BusinessNumberService businessNumberService;
    private AssetInspectionRecordServiceImpl service;

    @BeforeEach
    void setUp()
    {
        recordMapper = mock(AssetInspectionRecordMapper.class);
        assetInfoMapper = mock(AssetInfoMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        service = new AssetInspectionRecordServiceImpl(recordMapper,
                mock(AssetInspectionRecordDetailMapper.class),
                mock(EamEquipmentMapper.class),
                assetInfoMapper,
                mock(AssetRepairRecordMapper.class),
                businessNumberService,
                mock(IBusinessCodeService.class));
    }

    @Test
    void updateRejectsAssetChange()
    {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(record());
        AssetInspectionRecord incoming = record();
        incoming.setAssetId(OTHER_ASSET);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.updateRecord(bundle(incoming)));
        assertEquals("点检记录不允许更换资产或关联设备，请重新创建点检单", e.getMessage());
        verify(recordMapper, never()).updateById(any(AssetInspectionRecord.class));
    }

    @Test
    void updateRejectsBusinessIdChange()
    {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(record());
        AssetInspectionRecord incoming = record();
        incoming.setBusinessId(999L);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.updateRecord(bundle(incoming)));
        assertEquals("点检记录不允许更换资产或关联设备，请重新创建点检单", e.getMessage());
        verify(recordMapper, never()).updateById(any(AssetInspectionRecord.class));
    }

    @Test
    void updateDerivesBusinessTypeFromAssetNotClient()
    {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(record());
        AssetInfo asset = new AssetInfo();
        asset.setId(ORIGINAL_ASSET);
        asset.setAssetCategory("CAMERA");
        when(assetInfoMapper.selectById(ORIGINAL_ASSET)).thenReturn(asset);
        when(recordMapper.updateById(any(AssetInspectionRecord.class))).thenReturn(1);

        AssetInspectionRecord incoming = record();
        incoming.setBusinessType("SERVER");
        service.updateRecord(bundle(incoming));

        ArgumentCaptor<AssetInspectionRecord> captor = ArgumentCaptor.forClass(AssetInspectionRecord.class);
        verify(recordMapper).updateById(captor.capture());
        assertEquals("SURVEILLANCE", captor.getValue().getBusinessType(),
                "business_type 应由资产大类推导，客户端自报值必须被覆盖");
    }

    // ---------- BORY-12-0349 补口：客户端声明的 assetId 必须真实存在且未软删 ----------

    @Test
    void updateRejectsEchoedAssetIdWhenAssetMissing()
    {
        // 回传 assetId 即声明资产引用：资产不存在/已软删（@TableLogic 过滤后查不到）必须拒绝，
        // 而不是静默按 mapBusinessType 兜底成 EQUIPMENT 写回历史证据
        when(recordMapper.selectById(RECORD_ID)).thenReturn(record());
        when(assetInfoMapper.selectById(ORIGINAL_ASSET)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.updateRecord(bundle(record())));
        assertEquals("点检关联资产不存在或已删除: " + ORIGINAL_ASSET, e.getMessage());
        verify(recordMapper, never()).updateById(any(AssetInspectionRecord.class));
    }

    @Test
    void updateWithEchoedAssetIdAndLiveAssetStillSucceeds()
    {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(record());
        AssetInfo asset = new AssetInfo();
        asset.setId(ORIGINAL_ASSET);
        asset.setAssetCategory("COMPUTER");
        when(assetInfoMapper.selectById(ORIGINAL_ASSET)).thenReturn(asset);
        when(recordMapper.updateById(any(AssetInspectionRecord.class))).thenReturn(1);

        service.updateRecord(bundle(record()));

        ArgumentCaptor<AssetInspectionRecord> captor = ArgumentCaptor.forClass(AssetInspectionRecord.class);
        verify(recordMapper).updateById(captor.capture());
        assertEquals("COMPUTER", captor.getValue().getBusinessType());
    }

    @Test
    void createRejectsClientSuppliedAssetIdWhenAssetMissing()
    {
        // 不传 equipId 时 assetId 是纯客户端值：创建侧同样不得入库指向不存在资产的点检单
        AssetInspectionRecord incoming = record();
        incoming.setId(null);
        when(assetInfoMapper.selectById(ORIGINAL_ASSET)).thenReturn(null);
        when(businessNumberService.generate(any(), any())).thenReturn("INSP20261200002");
        when(recordMapper.selectCount(any())).thenReturn(0L);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createRecord(bundle(incoming)));
        assertEquals("点检关联资产不存在或已删除: " + ORIGINAL_ASSET, e.getMessage());
        verify(recordMapper, never()).insert(any(AssetInspectionRecord.class));
    }

    @Test
    void createWithLiveAssetSucceeds()
    {
        AssetInspectionRecord incoming = record();
        incoming.setId(null);
        AssetInfo asset = new AssetInfo();
        asset.setId(ORIGINAL_ASSET);
        asset.setAssetCategory("SERVER");
        when(assetInfoMapper.selectById(ORIGINAL_ASSET)).thenReturn(asset);
        when(businessNumberService.generate(any(), any())).thenReturn("INSP20261200002");
        when(recordMapper.selectCount(any())).thenReturn(0L);

        service.createRecord(bundle(incoming));

        ArgumentCaptor<AssetInspectionRecord> captor = ArgumentCaptor.forClass(AssetInspectionRecord.class);
        verify(recordMapper).insert(captor.capture());
        assertEquals("SERVER", captor.getValue().getBusinessType());
    }

    private static AssetInspectionRecord record()
    {
        AssetInspectionRecord record = new AssetInspectionRecord();
        record.setId(RECORD_ID);
        record.setAssetId(ORIGINAL_ASSET);
        record.setBusinessId(77L);
        record.setInspectionNo("INSP20261200001");
        record.setTemplateId(5L);
        record.setTemplateVersion(1);
        record.setInspectorId(3L);
        record.setInspectionStatus("DRAFT");
        record.setInspectionResult("NORMAL");
        record.setVersion(0);
        return record;
    }

    private static AssetInspectionRecordBundleDTO bundle(AssetInspectionRecord incoming)
    {
        AssetInspectionRecordBundleDTO dto = new AssetInspectionRecordBundleDTO();
        dto.setRecord(incoming);
        return dto;
    }
}
