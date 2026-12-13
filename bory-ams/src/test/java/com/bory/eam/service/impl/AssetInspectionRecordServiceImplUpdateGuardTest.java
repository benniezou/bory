package com.bory.eam.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.AssetInspectionRecord;
import com.bory.eam.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.eam.mapper.AssetInspectionRecordDetailMapper;
import com.bory.eam.mapper.AssetInspectionRecordMapper;
import com.bory.eam.mapper.AssetRepairRecordMapper;
import com.bory.eam.mapper.EamEquipmentMapper;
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
    private AssetInspectionRecordServiceImpl service;

    @BeforeEach
    void setUp()
    {
        recordMapper = mock(AssetInspectionRecordMapper.class);
        assetInfoMapper = mock(AssetInfoMapper.class);
        service = new AssetInspectionRecordServiceImpl(recordMapper,
                mock(AssetInspectionRecordDetailMapper.class),
                mock(EamEquipmentMapper.class),
                assetInfoMapper,
                mock(AssetRepairRecordMapper.class),
                mock(BusinessNumberService.class),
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

    private static AssetInspectionRecord record()
    {
        AssetInspectionRecord record = new AssetInspectionRecord();
        record.setId(RECORD_ID);
        record.setAssetId(ORIGINAL_ASSET);
        record.setBusinessId(77L);
        record.setInspectionNo("INSP20261200001");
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
