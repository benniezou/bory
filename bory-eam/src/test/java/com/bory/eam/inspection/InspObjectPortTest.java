package com.bory.eam.inspection;

import com.bory.common.exception.ServiceException;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.dto.InspUploadFileRow;
import com.bory.eam.inspection.mapper.InspReferenceMapper;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InspObjectPortTest {

    private InspReferenceMapper referenceMapper;
    private InspObjectPort port;

    @BeforeEach
    void setUp() {
        referenceMapper = mock(InspReferenceMapper.class);
        port = new InspObjectPort(referenceMapper, new InspSupport(new ObjectMapper()));
    }

    @Test
    void locationRequiresEnabledSite() {
        InspObjectRow site = row(10L, "LOC-001", "一号车间", "DISABLED");
        when(referenceMapper.selectSiteDetail(10L)).thenReturn(site);
        ServiceException disabled = assertThrows(ServiceException.class,
                () -> port.requireObject("LOCATION", 10L));
        assertEquals("地点未启用，不能用于巡检：10", disabled.getMessage());

        site.setStatus("ENABLED");
        InspObjectRow result = port.requireObject("location", 10L);
        assertEquals("LOC-001", result.getCode());
        assertTrue(result.getSnapshotJson().contains("\"code\":\"LOC-001\""));
    }

    @Test
    void locationMissingRejected() {
        ServiceException ex = assertThrows(ServiceException.class, () -> port.requireObject("LOCATION", 99L));
        assertEquals("地点不存在或已删除：99", ex.getMessage());
    }

    @Test
    void equipmentScrappedRejectedAndMissingRejected() {
        when(referenceMapper.selectEquipment(20L)).thenReturn(row(20L, "EQ-001", "冲床", "SCRAPPED"));
        ServiceException scrapped = assertThrows(ServiceException.class,
                () -> port.requireObject("EQUIPMENT", 20L));
        assertEquals("设备已报废，不能用于点检：20", scrapped.getMessage());

        ServiceException missing = assertThrows(ServiceException.class,
                () -> port.requireObject("EQUIPMENT", 21L));
        assertEquals("设备不存在或已删除：21", missing.getMessage());
    }

    @Test
    void snapshotContainsObjectIdentityAndLocation() {
        InspObjectRow equipment = row(20L, "EQ-001", "冲床", "RUNNING");
        equipment.setLocationName("一号车间");
        when(referenceMapper.selectEquipment(20L)).thenReturn(equipment);

        Map<String, Object> snapshot = port.snapshot("EQUIPMENT", 20L);
        assertEquals("EQUIPMENT", snapshot.get("objectType"));
        assertEquals("20", snapshot.get("objectId"));
        assertEquals("EQ-001", snapshot.get("objectCode"));
        assertEquals("冲床", snapshot.get("objectName"));
        assertEquals("一号车间", snapshot.get("locationName"));
    }

    @Test
    void uploadFileMustExist() {
        ServiceException ex = assertThrows(ServiceException.class, () -> port.requireUploadFile(30L));
        assertEquals("文件不存在或未上传完成：30", ex.getMessage());
        assertThrows(ServiceException.class, () -> port.requireUploadFile(null));
    }

    @Test
    void resolveFileNamePrefersProvidedThenOriginal() {
        InspUploadFileRow file = new InspUploadFileRow();
        file.setFileId(31L);
        file.setOriginalName("photo.jpg");
        when(referenceMapper.selectUploadFile(31L)).thenReturn(file);

        assertEquals("自定义.png", port.resolveFileName(31L, "自定义.png"));
        assertEquals("photo.jpg", port.resolveFileName(31L, " "));
    }

    @Test
    void unsupportedObjectTypeRejected() {
        assertThrows(ServiceException.class, () -> port.requireObject("WORKSHOP", 1L));
    }

    @Test
    void equipmentResolvedByCodeOrAssetCodeWithBasicInfo() {
        InspObjectRow equipment = row(20L, "EQ-001", "冲床", "RUNNING");
        equipment.setAssetCode("AST-001");
        equipment.setCategory("成型设备");
        equipment.setModel("P60T-1");
        equipment.setLocationName("一号车间");
        equipment.setLineName("一号产线");
        equipment.setResponsiblePerson("张三");
        when(referenceMapper.selectEquipmentsByCode("EQ-001")).thenReturn(List.of(equipment));
        when(referenceMapper.selectEquipmentsByCode("AST-001")).thenReturn(List.of(equipment));

        InspObjectRow byCode = port.requireObjectByCode(" equipment ", " EQ-001 ");
        InspObjectRow byAsset = port.requireObjectByCode("EQUIPMENT", "AST-001");

        verify(referenceMapper).selectEquipmentsByCode("EQ-001");
        assertEquals(20L, byCode.getId());
        assertEquals("成型设备", byAsset.getCategory());
        assertEquals("P60T-1", byAsset.getModel());
        assertEquals("一号产线", byAsset.getLineName());
        assertEquals("张三", byAsset.getResponsiblePerson());
        assertEquals("一号车间", byAsset.getLocationName());
    }

    @Test
    void locationResolvedByQrContentOrSiteCodeWithBasicInfo() {
        InspObjectRow site = row(10L, "LOC-001", "一号车间", "ENABLED");
        site.setAddress("一号路 1 号");
        site.setManagerName("李四");
        when(referenceMapper.selectSitesByCode("QR-LOC-001")).thenReturn(List.of(site));
        when(referenceMapper.selectSitesByCode("LOC-001")).thenReturn(List.of(site));

        InspObjectRow byQr = port.requireObjectByCode("location", "QR-LOC-001");
        InspObjectRow byCode = port.requireObjectByCode("LOCATION", "LOC-001");

        assertEquals(10L, byQr.getId());
        assertEquals("一号路 1 号", byQr.getAddress());
        assertEquals("李四", byCode.getManagerName());
    }

    @Test
    void codeResolutionRejectsDuplicateMissingDisabledAndScrapped() {
        when(referenceMapper.selectSitesByCode("DUP-LOC")).thenReturn(List.of(
                row(10L, "DUP-LOC", "A", "ENABLED"), row(11L, "DUP-LOC", "B", "ENABLED")));
        ServiceException duplicateSite = assertThrows(ServiceException.class,
                () -> port.requireObjectByCode("LOCATION", "DUP-LOC"));
        assertEquals("地点编码匹配到多条记录，请使用唯一编码：DUP-LOC", duplicateSite.getMessage());

        when(referenceMapper.selectSitesByCode("OFF-LOC")).thenReturn(List.of(
                row(12L, "OFF-LOC", "停用地点", "DISABLED")));
        ServiceException disabled = assertThrows(ServiceException.class,
                () -> port.requireObjectByCode("LOCATION", "OFF-LOC"));
        assertEquals("地点未启用，不能用于巡检：OFF-LOC", disabled.getMessage());

        ServiceException missingSite = assertThrows(ServiceException.class,
                () -> port.requireObjectByCode("LOCATION", "NONE"));
        assertEquals("地点不存在或已删除：NONE", missingSite.getMessage());

        when(referenceMapper.selectEquipmentsByCode("DUP-EQ")).thenReturn(List.of(
                row(20L, "DUP-EQ", "A", "RUNNING"), row(21L, "DUP-EQ", "B", "RUNNING")));
        ServiceException duplicateEquipment = assertThrows(ServiceException.class,
                () -> port.requireObjectByCode("EQUIPMENT", "DUP-EQ"));
        assertEquals("设备编码匹配到多条记录，请使用唯一编码：DUP-EQ", duplicateEquipment.getMessage());

        when(referenceMapper.selectEquipmentsByCode("SCRAP-EQ")).thenReturn(List.of(
                row(22L, "SCRAP-EQ", "报废设备", "SCRAPPED")));
        ServiceException scrapped = assertThrows(ServiceException.class,
                () -> port.requireObjectByCode("EQUIPMENT", "SCRAP-EQ"));
        assertEquals("设备已报废，不能用于点检：SCRAP-EQ", scrapped.getMessage());

        ServiceException missingEquipment = assertThrows(ServiceException.class,
                () -> port.requireObjectByCode("EQUIPMENT", "NONE-EQ"));
        assertEquals("设备不存在或已删除：NONE-EQ", missingEquipment.getMessage());

        assertThrows(ServiceException.class, () -> port.requireObjectByCode("EQUIPMENT", " "));
    }

    private InspObjectRow row(Long id, String code, String name, String status) {
        InspObjectRow row = new InspObjectRow();
        row.setId(id);
        row.setCode(code);
        row.setName(name);
        row.setStatus(status);
        return row;
    }
}
