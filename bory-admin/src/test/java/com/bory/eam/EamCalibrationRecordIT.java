package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetInfo;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamCalibrationRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.EamCalibrationRenewDTO;
import com.bory.eam.mapper.EamCalibrationRecordMapper;
import com.bory.eam.service.IEamCalibrationRecordService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 校准台账验证（T12）：到期日计算、唯一台账、续期重算、状态实时口径。
 *
 * @author bory
 * @date 2026-12-05
 */
class EamCalibrationRecordIT extends AbstractEamIT
{
    @Autowired private IEamCalibrationRecordService calibrationService;
    @Autowired private EamCalibrationRecordMapper calibrationMapper;

    @Test
    @DisplayName("新建台账：按周期计算到期日，同设备重复台账拒绝")
    void insert_shouldComputeNextDateAndRejectDuplicateEquip()
    {
        EamEquipment equipment = equipmentFor("EAM-CAL-IT-001");

        EamCalibrationRecord record = newRecord(equipment.getId(), LocalDate.of(2026, 1, 10), 12);
        calibrationService.insertEamCalibrationRecord(record);

        assertEquals(LocalDate.of(2027, 1, 10), record.getNextCalDate(), "到期日=上次校准日+周期(月)");
        assertEquals(equipment.getEquipCode(), record.getEquipCode(), "应快照设备编码");
        assertEquals(equipment.getAssetName(), record.getEquipName(), "应快照设备名称");

        EamCalibrationRecord duplicate = newRecord(equipment.getId(), LocalDate.of(2026, 2, 1), 6);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> calibrationService.insertEamCalibrationRecord(duplicate));
        assertTrue(ex.getMessage().contains("已存在校准台账"), "应提示已存在台账");
    }

    @Test
    @DisplayName("新建校验：报废设备、非法周期、空证书号拒绝")
    void insert_shouldRejectScrappedEquipmentAndInvalidInput()
    {
        // 报废资产不能直接引入设备：先正常引入再置报废，模拟已报废台账所属设备
        EamEquipment scrapped = equipmentFor("EAM-CAL-IT-002");
        scrapped.setStatus("SCRAPPED");
        equipmentMapper.updateById(scrapped);
        EamCalibrationRecord onScrapped = newRecord(scrapped.getId(), LocalDate.now(), 12);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> calibrationService.insertEamCalibrationRecord(onScrapped));
        assertTrue(ex.getMessage().contains("报废"), "报废设备不能建台账");

        EamEquipment equipment = equipmentFor("EAM-CAL-IT-003");
        EamCalibrationRecord zeroCycle = newRecord(equipment.getId(), LocalDate.now(), 0);
        ServiceException cycleEx = assertThrows(ServiceException.class,
                () -> calibrationService.insertEamCalibrationRecord(zeroCycle));
        assertTrue(cycleEx.getMessage().contains("校准周期"), "周期不得小于1个月");

        EamCalibrationRecord noCert = newRecord(equipment.getId(), LocalDate.now(), 12);
        noCert.setCertNo("  ");
        ServiceException certEx = assertThrows(ServiceException.class,
                () -> calibrationService.insertEamCalibrationRecord(noCert));
        assertTrue(certEx.getMessage().contains("证书编号"), "证书编号必填");

        // 存量台账在设备报废后不可续期
        EamEquipment frozen = equipmentFor("EAM-CAL-IT-010");
        EamCalibrationRecord frozenRecord = newRecord(frozen.getId(), LocalDate.now(), 12);
        calibrationService.insertEamCalibrationRecord(frozenRecord);
        frozen.setStatus("SCRAPPED");
        equipmentMapper.updateById(frozen);
        EamCalibrationRenewDTO renewDto = new EamCalibrationRenewDTO();
        renewDto.setLastCalDate(LocalDate.now().plusDays(1));
        ServiceException renewEx = assertThrows(ServiceException.class,
                () -> calibrationService.renew(frozenRecord.getId(), renewDto));
        assertTrue(renewEx.getMessage().contains("报废"), "报废设备不可续期");
    }

    @Test
    @DisplayName("续期：更新上次校准日并重算到期日，证书信息覆盖")
    void renew_shouldRecalculateNextDate()
    {
        EamEquipment equipment = equipmentFor("EAM-CAL-IT-004");
        EamCalibrationRecord record = newRecord(equipment.getId(), LocalDate.of(2026, 1, 10), 12);
        calibrationService.insertEamCalibrationRecord(record);

        EamCalibrationRenewDTO dto = new EamCalibrationRenewDTO();
        dto.setLastCalDate(LocalDate.of(2026, 6, 1));
        dto.setCertNo("CAL-2026-RENEW");
        dto.setAgency("省计量院");
        calibrationService.renew(record.getId(), dto);

        EamCalibrationRecord renewed = calibrationMapper.selectById(record.getId());
        assertEquals(LocalDate.of(2026, 6, 1), renewed.getLastCalDate());
        assertEquals(LocalDate.of(2027, 6, 1), renewed.getNextCalDate(), "续期后到期日按周期重算");
        assertEquals("CAL-2026-RENEW", renewed.getCertNo());
        assertEquals("省计量院", renewed.getAgency());

        ServiceException nullDateEx = assertThrows(ServiceException.class,
                () -> calibrationService.renew(record.getId(), null));
        assertTrue(nullDateEx.getMessage().contains("校准日期"), "本次校准日期必填");
    }

    @Test
    @DisplayName("状态口径：已过期/临期/有效在列表、详情与状态筛选中一致")
    void status_shouldBeComputedForListDetailAndFilter()
    {
        LocalDate today = LocalDate.now();
        EamEquipment expiredEquip = equipmentFor("EAM-CAL-IT-005");
        EamCalibrationRecord expired = newRecord(expiredEquip.getId(), today.minusYears(2), 12);
        calibrationService.insertEamCalibrationRecord(expired);

        EamEquipment soonEquip = equipmentFor("EAM-CAL-IT-006");
        EamCalibrationRecord soon = newRecord(soonEquip.getId(), today.plusDays(10).minusMonths(12), 12);
        calibrationService.insertEamCalibrationRecord(soon);

        EamEquipment validEquip = equipmentFor("EAM-CAL-IT-007");
        EamCalibrationRecord valid = newRecord(validEquip.getId(), today.plusDays(100).minusMonths(12), 12);
        calibrationService.insertEamCalibrationRecord(valid);

        assertEquals("EXPIRED", calibrationService.selectById(expired.getId()).getStatus());
        assertEquals("EXPIRING_SOON", calibrationService.selectById(soon.getId()).getStatus());
        assertEquals("VALID", calibrationService.selectById(valid.getId()).getStatus());

        EamCalibrationRecord query = new EamCalibrationRecord();
        query.setEquipId(expiredEquip.getId());
        List<EamCalibrationRecord> expiredList = calibrationService
                .pageEamCalibrationRecordList(new Page<>(1, 10), query).getRecords();
        assertEquals(1, expiredList.size());
        assertEquals("EXPIRED", expiredList.get(0).getStatus(), "列表口径与详情一致");

        EamCalibrationRecord filter = new EamCalibrationRecord();
        filter.setEquipCode("EAM-CAL-IT-00");
        filter.setStatus("EXPIRING_SOON");
        Page<EamCalibrationRecord> page = new Page<>(1, 10);
        List<EamCalibrationRecord> filtered = calibrationService
                .pageEamCalibrationRecordList(page, filter).getRecords();
        assertTrue(filtered.stream().allMatch(r -> "EXPIRING_SOON".equals(r.getStatus())
                && r.getEquipCode().startsWith("EAM-CAL-IT-00")), "状态筛选应生效");
        assertTrue(filtered.stream().anyMatch(r -> r.getId().equals(soon.getId())), "应包含临期台账");
    }

    @Test
    @DisplayName("编辑台账：周期变化重算到期日，缺省字段保留原值")
    void update_shouldRecalculateNextDateWhenCycleChanged()
    {
        EamEquipment equipment = equipmentFor("EAM-CAL-IT-008");
        EamCalibrationRecord record = newRecord(equipment.getId(), LocalDate.of(2026, 1, 10), 12);
        calibrationService.insertEamCalibrationRecord(record);

        EamCalibrationRecord change = new EamCalibrationRecord();
        change.setId(record.getId());
        change.setVersion(calibrationMapper.selectById(record.getId()).getVersion());
        change.setCalibrationCycleMonths(6);
        change.setAccuracyClass("0.5级");
        calibrationService.updateEamCalibrationRecord(change);

        EamCalibrationRecord updated = calibrationMapper.selectById(record.getId());
        assertEquals(LocalDate.of(2026, 1, 10), updated.getLastCalDate(), "未传上次校准日应保留");
        assertEquals(LocalDate.of(2026, 7, 10), updated.getNextCalDate(), "周期改为6个月后重算");
        assertEquals("0.5级", updated.getAccuracyClass());
        assertNotNull(updated.getCertNo(), "未传证书号应保留原值");

        // 陈旧版本保存应报冲突而非静默覆盖
        EamCalibrationRecord stale = new EamCalibrationRecord();
        stale.setId(record.getId());
        stale.setVersion(updated.getVersion() - 1);
        stale.setAccuracyClass("1.0级");
        assertThrows(ServiceException.class, () -> calibrationService.updateEamCalibrationRecord(stale));

        // 缺版本号直接拒绝
        EamCalibrationRecord noVersion = new EamCalibrationRecord();
        noVersion.setId(record.getId());
        noVersion.setAccuracyClass("2.0级");
        assertThrows(ServiceException.class, () -> calibrationService.updateEamCalibrationRecord(noVersion));

        assertThrows(ServiceException.class, () -> calibrationService.updateEamCalibrationRecord(null));
    }

    @Test
    @DisplayName("逻辑删除后可重建：同设备旧台账删除后允许新建")
    void delete_thenReinsert_sameEquipmentAllowed()
    {
        EamEquipment equipment = equipmentFor("EAM-CAL-IT-009");
        EamCalibrationRecord record = newRecord(equipment.getId(), LocalDate.now(), 12);
        calibrationService.insertEamCalibrationRecord(record);
        calibrationService.deleteEamCalibrationRecordByIds(new Long[] { record.getId() });
        assertNull(calibrationMapper.selectById(record.getId()), "逻辑删除后查询不到");

        EamCalibrationRecord rebuilt = newRecord(equipment.getId(), LocalDate.now(), 24);
        calibrationService.insertEamCalibrationRecord(rebuilt);
        assertNotNull(calibrationMapper.selectById(rebuilt.getId()), "逻辑删除后同设备可重建台账");
    }

    private EamCalibrationRecord newRecord(Long equipId, LocalDate lastCalDate, int cycleMonths)
    {
        EamCalibrationRecord record = new EamCalibrationRecord();
        record.setEquipId(equipId);
        record.setCertNo("CAL-2026-001");
        record.setCalibrationCycleMonths(cycleMonths);
        record.setLastCalDate(lastCalDate);
        record.setAgency("市计量所");
        return record;
    }

    private EamEquipment equipmentFor(String assetCode)
    {
        return equipmentFor(assetCode, "IN_USE");
    }

    private EamEquipment equipmentFor(String assetCode, String assetStatus)
    {
        AssetInfo asset = newAsset(assetCode, assetStatus);
        equipmentService.importEquipments(List.of(asset.getId()));
        return equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
    }
}
