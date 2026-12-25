package com.bory.eam.maintenance;

import com.bory.common.exception.ServiceException;
import com.bory.eam.base.EamInspGuardTestBase;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.eam.inspection.InspTestSupport;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.maintenance.domain.EamMaintenanceHistory;
import com.bory.eam.maintenance.domain.EamMaintenanceLabor;
import com.bory.eam.maintenance.domain.EamMaintenanceMaterial;
import com.bory.eam.maintenance.domain.EamMaintenancePlan;
import com.bory.eam.maintenance.domain.EamMaintenancePlanEquipment;
import com.bory.eam.maintenance.domain.EamMaintenanceRecord;
import com.bory.eam.maintenance.domain.EamMaintenanceStandard;
import com.bory.eam.maintenance.domain.EamMaintenanceStandardItem;
import com.bory.eam.maintenance.domain.EamMaintTask;
import com.bory.eam.maintenance.domain.EamMaintenanceTaskItem;
import com.bory.eam.maintenance.dto.EamTaskCompleteRequest;
import com.bory.eam.inspection.dto.InspActionRequest;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.maintenance.mapper.EamMaintenanceFileMapper;
import com.bory.eam.maintenance.mapper.EamMaintenanceHistoryMapper;
import com.bory.eam.maintenance.mapper.EamMaintenanceLaborMapper;
import com.bory.eam.maintenance.mapper.EamMaintenanceMaterialMapper;
import com.bory.eam.maintenance.mapper.EamMaintenancePlanEquipmentMapper;
import com.bory.eam.maintenance.mapper.EamMaintenancePlanMapper;
import com.bory.eam.maintenance.mapper.EamMaintenanceRecordMapper;
import com.bory.eam.maintenance.mapper.EamMaintenanceStandardItemMapper;
import com.bory.eam.maintenance.mapper.EamMaintenanceStandardMapper;
import com.bory.eam.maintenance.mapper.EamMaintenanceTaskItemMapper;
import com.bory.eam.maintenance.mapper.EamMaintTaskMapper;
import com.bory.eam.inspection.mapper.InspItemMapper;
import com.bory.eam.inspection.mapper.InspTaskMapper;
import com.bory.eam.inspection.mapper.InspTemplateMapper;
import com.bory.eam.maintenance.service.EamMaintenanceService;
import com.bory.eam.maintenance.service.EamMaintenanceTxService;
import com.bory.eam.inspection.service.InspLibraryService;
import com.bory.eam.inspection.service.InspRectificationService;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspRuleEvaluator;
import com.bory.eam.inspection.support.InspSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EamMaintenanceServiceGuardTest extends EamInspGuardTestBase {

    private static final Long TASK_ID = 800L;
    private static final Long ITEM_ID = 210L;

    private EamMaintenanceStandardMapper standardMapper;
    private EamMaintenanceStandardItemMapper standardItemMapper;
    private EamMaintenancePlanMapper planMapper;
    private EamMaintenancePlanEquipmentMapper planEquipmentMapper;
    private EamMaintTaskMapper taskMapper;
    private EamMaintenanceTaskItemMapper taskItemMapper;
    private EamMaintenanceMaterialMapper materialMapper;
    private EamMaintenanceLaborMapper laborMapper;
    private EamMaintenanceRecordMapper recordMapper;
    private EamMaintenanceHistoryMapper historyMapper;
    private EamMaintenanceFileMapper fileMapper;
    private InspRectificationService rectificationService;
    private EamMaintenanceTxService txService;
    private InspObjectPort objectPort;
    private EamMaintenanceService service;

    @BeforeAll
    static void initTableInfo() {
        InspTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        standardMapper = mock(EamMaintenanceStandardMapper.class);
        standardItemMapper = mock(EamMaintenanceStandardItemMapper.class);
        planMapper = mock(EamMaintenancePlanMapper.class);
        planEquipmentMapper = mock(EamMaintenancePlanEquipmentMapper.class);
        taskMapper = mock(EamMaintTaskMapper.class);
        taskItemMapper = mock(EamMaintenanceTaskItemMapper.class);
        materialMapper = mock(EamMaintenanceMaterialMapper.class);
        laborMapper = mock(EamMaintenanceLaborMapper.class);
        recordMapper = mock(EamMaintenanceRecordMapper.class);
        historyMapper = mock(EamMaintenanceHistoryMapper.class);
        fileMapper = mock(EamMaintenanceFileMapper.class);
        rectificationService = mock(InspRectificationService.class);
        txService = mock(EamMaintenanceTxService.class);
        objectPort = mock(InspObjectPort.class);
        InspSupport support = new InspSupport(new ObjectMapper());
        service = new EamMaintenanceService(standardMapper, standardItemMapper, planMapper,
                planEquipmentMapper, taskMapper, taskItemMapper, materialMapper, laborMapper,
                recordMapper, historyMapper, fileMapper, mock(InspItemMapper.class),
                mock(InspTemplateMapper.class), mock(InspTaskMapper.class),
                mock(InspLibraryService.class), rectificationService, txService, objectPort,
                new InspRuleEvaluator(support), support, mock(BusinessNumberGenerator.class));
        when(taskMapper.update(isNull(), any())).thenReturn(1);
        when(recordMapper.insert(any(EamMaintenanceRecord.class))).thenAnswer(inv -> {
            EamMaintenanceRecord record = inv.getArgument(0);
            record.setId(900L);
            return 1;
        });
    }

    @Test
    void completeTaskRejectsPendingRequiredItem() {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(InspConstants.TASK_IN_PROGRESS));
        EamMaintenanceTaskItem item = taskItem(InspConstants.ITEM_PENDING);
        item.setIsRequired(1);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.completeTask(TASK_ID, new EamTaskCompleteRequest()));
        assertEquals("必做项目未完成：滤芯", ex.getMessage());
        verify(recordMapper, never()).insert(any(EamMaintenanceRecord.class));
    }

    @Test
    void completeTaskRejectsPassWhenAnyItemFailed() {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(InspConstants.TASK_IN_PROGRESS));
        EamMaintenanceTaskItem item = taskItem(InspConstants.ITEM_FAILED);
        item.setIsRequired(0);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        EamTaskCompleteRequest request = new EamTaskCompleteRequest();
        request.setResultStatus(InspConstants.RECORD_PASS);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.completeTask(TASK_ID, request));
        assertEquals("存在异常项目，完工结果不能为 PASS", ex.getMessage());
        verify(taskMapper, never()).update(isNull(), any());
    }

    @Test
    void completeTaskRequiresFollowUpEvidence() {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(InspConstants.TASK_IN_PROGRESS));
        when(taskItemMapper.selectList(any())).thenReturn(List.of());
        EamTaskCompleteRequest request = new EamTaskCompleteRequest();
        request.setFollowUpRequired(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.completeTask(TASK_ID, request));
        assertEquals("需后续整改时必须填写保养发现或整改说明", ex.getMessage());
    }

    @Test
    void completeTaskWithFollowUpDowngradesPassToConditionalAndCreatesRectification() {
        EamMaintTask task = task(InspConstants.TASK_IN_PROGRESS);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        EamMaintenanceTaskItem item = taskItem(InspConstants.ITEM_COMPLETED);
        item.setIsRequired(0);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        when(materialMapper.selectList(any())).thenReturn(List.of());
        when(laborMapper.selectList(any())).thenReturn(List.of());
        when(rectificationService.createMaintenanceFollowUp(any(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenReturn(77L);
        EamMaintenanceStandard standard = new EamMaintenanceStandard();
        standard.setId(40L);
        standard.setStandardCode("STD-01");
        standard.setStandardName("日常保养");
        standard.setStatus("ACTIVE");
        when(standardMapper.selectById(40L)).thenReturn(standard);
        EamTaskCompleteRequest request = new EamTaskCompleteRequest();
        request.setFollowUpRequired(1);
        request.setFindings("轴承异响");
        request.setWorkSummary("完成日常保养");

        EamMaintenanceRecord record = service.completeTask(TASK_ID, request);

        assertEquals(InspConstants.RECORD_CONDITIONAL, record.getResultStatus());
        assertEquals(77L, record.getFollowUpRectificationId());
        assertEquals(0, new BigDecimal("0").compareTo(record.getTotalCost()));
        verify(materialMapper).selectList(any());
        verify(laborMapper).selectList(any());
        verify(historyMapper).insert(any(EamMaintenanceHistory.class));
        verify(recordMapper).updateById(any(EamMaintenanceRecord.class));
        verify(taskMapper).update(isNull(), any());
    }

    @Test
    void acceptTaskRejectsSelfAcceptance() {
        EamMaintTask task = task(InspConstants.TASK_PENDING_ACCEPTANCE);
        task.setAssignedUserId(2L);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.acceptTask(TASK_ID, new InspActionRequest()));
        assertEquals("保养工单验收人不能为执行人本人", ex.getMessage());
        verify(taskMapper, never()).update(isNull(), any());
    }

    @Test
    void acceptTaskSucceedsForAnotherOperator() {
        setOperator(9L);
        EamMaintTask task = task(InspConstants.TASK_PENDING_ACCEPTANCE);
        task.setAssignedUserId(2L);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(recordMapper.selectOne(any())).thenReturn(null);

        service.acceptTask(TASK_ID, new InspActionRequest());

        verify(taskMapper).update(isNull(), any());
    }

    @Test
    void saveTaskItemRejectsReadOnlyItem() {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(InspConstants.TASK_IN_PROGRESS));
        EamMaintenanceTaskItem item = taskItem(InspConstants.ITEM_PENDING);
        item.setCollectionStrategySnapshot(InspConstants.COLLECTION_READ_ONLY);
        when(taskItemMapper.selectById(ITEM_ID)).thenReturn(item);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveTaskItem(TASK_ID, ITEM_ID, new InspActionRequest()));
        assertEquals("该项目为只读采集项，不能手工录入", ex.getMessage());
        verify(taskItemMapper, never()).update(isNull(), any());
    }

    @Test
    void saveTaskItemRequiresPhotoWhenConfigured() {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(InspConstants.TASK_IN_PROGRESS));
        EamMaintenanceTaskItem item = taskItem(InspConstants.ITEM_PENDING);
        item.setCollectionStrategySnapshot(InspConstants.COLLECTION_EDITABLE);
        item.setRequirePhoto(1);
        item.setVersion(0);
        when(taskItemMapper.selectById(ITEM_ID)).thenReturn(item);
        when(fileMapper.selectCount(any())).thenReturn(0L);
        InspActionRequest request = new InspActionRequest();
        request.setResultStatus("PASS");
        request.setExecutionResult("{\"value\":\"ok\"}");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveTaskItem(TASK_ID, ITEM_ID, request));
        assertEquals("项目[滤芯]要求上传照片", ex.getMessage());
        verify(taskItemMapper, never()).update(isNull(), any());
    }

    @Test
    void addMaterialIssuedRequiresInventoryTransactionReference() {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(InspConstants.TASK_PENDING));
        InspActionRequest request = new InspActionRequest();
        request.setMaterialId(500L);
        request.setQuantity(new BigDecimal("2"));
        request.setUnit("个");
        request.setIssueStatus("ISSUED");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.addMaterial(TASK_ID, request));
        assertEquals("已发料物料必须关联库存流水ID", ex.getMessage());
        verify(materialMapper, never()).insert(any(EamMaintenanceMaterial.class));
    }

    @Test
    void addLaborValidatesEmployeeIdentity() {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(InspConstants.TASK_PENDING));
        InspActionRequest request = new InspActionRequest();
        request.setEmployeeId(9L);
        request.setEmployeeName(" ");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.addLabor(TASK_ID, request));
        assertEquals("员工姓名不能为空", ex.getMessage());
        verify(laborMapper, never()).insert(any(EamMaintenanceLabor.class));
    }

    @Test
    void changePlanStatusRequiresActiveStandardAndEnabledEquipment() {
        EamMaintenancePlan plan = new EamMaintenancePlan();
        plan.setId(70L);
        plan.setStatus(InspConstants.PLAN_DRAFT);
        plan.setStandardId(40L);
        when(planMapper.selectById(70L)).thenReturn(plan);
        EamMaintenanceStandard standard = new EamMaintenanceStandard();
        standard.setId(40L);
        standard.setStatus("DRAFT");
        when(standardMapper.selectById(40L)).thenReturn(standard);

        ServiceException inactive = assertThrows(ServiceException.class,
                () -> service.changePlanStatus(70L, InspConstants.PLAN_ACTIVE, null));
        assertEquals("保养标准未启用，不能启用计划", inactive.getMessage());

        standard.setStatus("ACTIVE");
        when(planEquipmentMapper.selectCount(any())).thenReturn(0L);
        ServiceException noEquipment = assertThrows(ServiceException.class,
                () -> service.changePlanStatus(70L, InspConstants.PLAN_ACTIVE, null));
        assertEquals("计划至少需要一台启用的设备", noEquipment.getMessage());
        verify(planMapper, never()).update(isNull(), any());
    }

    @Test
    void replacePlanEquipmentsRejectsDuplicateEquipment() {
        EamMaintenancePlan plan = new EamMaintenancePlan();
        plan.setId(70L);
        plan.setStatus(InspConstants.PLAN_DRAFT);
        plan.setStartDate(LocalDate.of(2026, 12, 20));
        plan.setTriggerMode(InspConstants.TRIGGER_MANUAL);
        when(planMapper.selectById(70L)).thenReturn(plan);
        when(planEquipmentMapper.selectList(any())).thenReturn(List.of());
        InspObjectRow row = new InspObjectRow();
        row.setId(11L);
        row.setCode("EQ-11");
        row.setName("冲床");
        when(objectPort.requireObject(InspConstants.OBJECT_EQUIPMENT, 11L)).thenReturn(row);
        EamMaintenancePlanEquipment first = new EamMaintenancePlanEquipment();
        first.setEquipmentId(11L);
        EamMaintenancePlanEquipment second = new EamMaintenancePlanEquipment();
        second.setEquipmentId(11L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replacePlanEquipments(70L, List.of(first, second)));
        assertEquals("计划设备重复: 11", ex.getMessage());
        verify(planEquipmentMapper).insert(any(EamMaintenancePlanEquipment.class));
        verify(objectPort, org.mockito.Mockito.times(1))
                .requireObject(eq(InspConstants.OBJECT_EQUIPMENT), eq(11L));
    }

    @Test
    void replaceStandardItemsRejectsActiveStandard() {
        EamMaintenanceStandard standard = new EamMaintenanceStandard();
        standard.setId(40L);
        standard.setStatus("ACTIVE");
        when(standardMapper.selectById(40L)).thenReturn(standard);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceStandardItems(40L, List.of(new EamMaintenanceStandardItem())));
        assertEquals("启用中的保养标准不可修改项目", ex.getMessage());
        verify(standardItemMapper, never()).insert(any(EamMaintenanceStandardItem.class));
    }

    private EamMaintTask task(String status) {
        EamMaintTask task = new EamMaintTask();
        task.setId(TASK_ID);
        task.setTaskCode("MT-800");
        task.setTaskStatus(status);
        task.setEquipmentId(20L);
        task.setEquipmentNameSnapshot("冲床");
        task.setStandardId(40L);
        task.setMaintenanceType(InspConstants.MAINT_TYPE_ROUTINE);
        task.setAssignedUserId(2L);
        task.setRequireShutdown(0);
        return task;
    }

    private EamMaintenanceTaskItem taskItem(String itemStatus) {
        EamMaintenanceTaskItem item = new EamMaintenanceTaskItem();
        item.setId(ITEM_ID);
        item.setMaintenanceTaskId(TASK_ID);
        item.setItemCodeSnapshot("MAINT-01");
        item.setItemNameSnapshot("滤芯");
        item.setCollectionStrategySnapshot(InspConstants.COLLECTION_EDITABLE);
        item.setIsRequired(0);
        item.setRequirePhoto(0);
        item.setItemStatus(itemStatus);
        item.setVersion(0);
        return item;
    }
}
