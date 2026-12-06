package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.service.IEamMaintenanceTaskService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 设备档案：编辑只读保护、报废守卫、删除维修单校验与资产快照同步。
 * <p>
 * 全程事务回滚，不污染开发库。
 * 手工运行：{@code mvn -o -pl bory-admin -Dtest=EamEquipmentCrudIT test}
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class EamEquipmentCrudIT extends AbstractEamIT
{
    @Autowired private IEamMaintenanceTaskService taskService;

    /** 引入一条测试设备并返回设备档案 */
    private EamEquipment importOne(String code, String status)
    {
        AssetInfo asset = newAsset(code, status);
        assertEquals(1, equipmentService.importEquipments(List.of(asset.getId())).getSuccessCount());
        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        assertNotNull(eq);
        return eq;
    }

    /** 插入一条测试维修单（补全必填无默认列 repair_no/asset_id/fault_desc） */
    private void insertRepair(Long assetId, String status)
    {
        AssetRepairRecord record = new AssetRepairRecord();
        record.setAssetId(assetId);
        record.setRepairNo("R-IT-" + System.nanoTime());
        record.setFaultDesc("测试故障");
        record.setRepairStatus(status);
        assetRepairRecordMapper.insert(record);
    }

    @Test
    void syncAssetSnapshot_shouldRefreshAssetFieldsOnly()
    {
        // 引入设备并写运营字段
        EamEquipment eq = importOne("EAM-CRUD-001", "IN_USE");
        eq.setWorkshop("总装车间");
        equipmentMapper.updateById(eq);

        // 资产改名后同步：来源字段刷新、运营字段保留
        AssetInfo asset = assetInfoMapper.selectById(eq.getAssetId());
        asset.setAssetName("资产改名后");
        assetInfoMapper.updateById(asset);
        assertNull(equipmentService.syncAssetSnapshot(eq.getId()));

        EamEquipment after = equipmentMapper.selectById(eq.getId());
        assertEquals("资产改名后", after.getAssetName());
        assertEquals("总装车间", after.getWorkshop());

        // 资产已报废：不自动置报废（状态保留），返回人工确认提示
        asset.setAssetStatus("SCRAPPED");
        assetInfoMapper.updateById(asset);
        assertNotNull(equipmentService.syncAssetSnapshot(eq.getId()));
        assertEquals("RUNNING", equipmentMapper.selectById(eq.getId()).getStatus());
    }

    @Test
    void updateEquipment_shouldIgnoreAssetSourceFieldsAndGuardStatus()
    {
        EamEquipment eq = importOne("EAM-CRUD-002", "IN_USE");

        // 运营字段生效；资产来源字段（资产名称/设备编号）即使提交也被忽略
        EamEquipment edit = new EamEquipment();
        edit.setId(eq.getId());
        edit.setVersion(eq.getVersion());
        edit.setWorkshop("机加车间");
        edit.setLineName("A线");
        edit.setResponsiblePerson("张三");
        edit.setRemark("备注");
        edit.setAssetName("伪造名称");
        edit.setEquipCode("HACK-001");
        assertEquals(1, equipmentService.updateEamEquipment(edit));

        EamEquipment after = equipmentMapper.selectById(eq.getId());
        assertEquals("机加车间", after.getWorkshop());
        assertEquals("A线", after.getLineName());
        assertEquals("张三", after.getResponsiblePerson());
        assertEquals("备注", after.getRemark());
        assertEquals(eq.getAssetName(), after.getAssetName());
        assertEquals(eq.getEquipCode(), after.getEquipCode());
        assertEquals(eq.getVersion() + 1, after.getVersion());

        // 缺版本号：拒绝编辑（乐观锁前置校验）
        EamEquipment noVersion = new EamEquipment();
        noVersion.setId(eq.getId());
        noVersion.setWorkshop("冲压车间");
        assertThrows(ServiceException.class, () -> equipmentService.updateEamEquipment(noVersion));

        // 陈旧版本号：并发覆盖被乐观锁拦截
        EamEquipment stale = new EamEquipment();
        stale.setId(eq.getId());
        stale.setVersion(eq.getVersion());
        stale.setWorkshop("冲压车间");
        assertThrows(ServiceException.class, () -> equipmentService.updateEamEquipment(stale));

        // 非报废状态不允许手工修改（由业务联动写入）
        EamEquipment manual = new EamEquipment();
        manual.setId(eq.getId());
        manual.setVersion(after.getVersion());
        manual.setStatus("STANDBY");
        assertThrows(ServiceException.class, () -> equipmentService.updateEamEquipment(manual));

        // 资产未报废：拒绝将设备置为已报废
        EamEquipment scrap = new EamEquipment();
        scrap.setId(eq.getId());
        scrap.setVersion(after.getVersion());
        scrap.setStatus("SCRAPPED");
        assertThrows(ServiceException.class, () -> equipmentService.updateEamEquipment(scrap));
    }

    @Test
    void selectPage_shouldFilterByCodeAndEscapeWildcard()
    {
        EamEquipment eq = importOne("EAM-CRUD-005", "IN_USE");

        // LIKE 通配符已转义：% 按字面量匹配，不应命中 EAM-CRUD-005
        EamEquipment wildcard = new EamEquipment();
        wildcard.setEquipCode("EAM-CRUD-00%");
        IPage<EamEquipment> page = equipmentService.selectEamEquipmentPage(new Page<>(1, 10), wildcard);
        assertTrue(page.getRecords().isEmpty(), "% 应作为字面量匹配而非通配符");

        // 精确编码命中
        EamEquipment exact = new EamEquipment();
        exact.setEquipCode("EAM-CRUD-005");
        page = equipmentService.selectEamEquipmentPage(new Page<>(1, 10), exact);
        assertTrue(page.getRecords().stream().anyMatch(x -> x.getId().equals(eq.getId())));
    }

    @Test
    void deleteEquipment_withUnfinishedRepair_shouldReject()
    {
        EamEquipment eq = importOne("EAM-CRUD-003", "IN_USE");
        insertRepair(eq.getAssetId(), "PENDING");
        assertThrows(ServiceException.class,
                () -> equipmentService.deleteEamEquipmentByIds(new Long[]{eq.getId()}));
        assertNotNull(equipmentMapper.selectById(eq.getId()));
    }

    @Test
    void deleteEquipment_withoutRepair_shouldSucceed()
    {
        EamEquipment eq = importOne("EAM-CRUD-004", "IN_USE");
        assertEquals(1, equipmentService.deleteEamEquipmentByIds(new Long[]{eq.getId()}));
        assertNull(equipmentMapper.selectById(eq.getId()));
    }

    @Test
    void deleteEquipment_withOpenMaintenance_shouldReject()
    {
        EamEquipment eq = importOne("EAM-CRUD-006", "IN_USE");
        // 计划中的保养任务：design §5.1 要求与未完结维修同样拦截删除
        EamMaintenanceTask task = new EamMaintenanceTask();
        task.setEquipId(eq.getId());
        task.setLevel("LEVEL_1");
        task.setPlanDate(LocalDate.now().plusDays(7));
        task.setExecutor("张工");
        taskService.insertEamMaintenanceTask(task);

        ServiceException error = assertThrows(ServiceException.class,
                () -> equipmentService.deleteEamEquipmentByIds(new Long[]{eq.getId()}));
        assertTrue(error.getMessage().contains("保养任务"), "实际：" + error.getMessage());
        assertNotNull(equipmentMapper.selectById(eq.getId()));
    }
}
