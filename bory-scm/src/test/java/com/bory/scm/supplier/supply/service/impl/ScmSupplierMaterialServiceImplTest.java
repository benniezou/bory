package com.bory.scm.supplier.supply.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.springframework.dao.DuplicateKeyException;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.supply.domain.ScmSupplierMaterial;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialSaveRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialUpdateRequest;
import com.bory.scm.supplier.supply.mapper.ScmReferenceQueryMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierMaterialMapper;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.MaterialVO;

class ScmSupplierMaterialServiceImplTest
{
    private ScmSupplierMaterialMapper materialMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmReferenceQueryMapper referenceQueryMapper;
    private ScmNumberService numberService;
    private ScmSupplierMaterialServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierMaterial.class);
        materialMapper = mock(ScmSupplierMaterialMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        referenceQueryMapper = mock(ScmReferenceQueryMapper.class);
        numberService = mock(ScmNumberService.class);
        when(materialMapper.insert(any(ScmSupplierMaterial.class))).thenReturn(1);
        when(materialMapper.updateById(any(ScmSupplierMaterial.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_MATERIAL"), anyLong())).thenReturn("SCM-SM-202612-000001");
        when(referenceQueryMapper.countUsableMaterial(100L)).thenReturn(1);
        service = new ScmSupplierMaterialServiceImpl(materialMapper, supplierMapper, referenceQueryMapper,
                numberService);
    }

    @Test
    void createMaterialCreatesPendingCooperation()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, "APPROVED", "ACTIVE"));

        MaterialVO vo = service.createMaterial(new MaterialSaveRequest(10L, 100L, " supply ", " 战略物料 "), 99L);

        ArgumentCaptor<ScmSupplierMaterial> cap = ArgumentCaptor.forClass(ScmSupplierMaterial.class);
        verify(materialMapper).insert(cap.capture());
        ScmSupplierMaterial saved = cap.getValue();
        assertNotNull(saved.getId());
        assertEquals("SCM-SM-202612-000001", saved.getSupplierMaterialCode());
        assertEquals(10L, saved.getSupplierId());
        assertEquals(100L, saved.getMaterialId());
        assertEquals("SUPPLY", saved.getCooperationType());
        assertEquals("PENDING", saved.getCooperationStatus());
        assertNull(saved.getFirstCooperationAt());
        assertNull(saved.getLastCooperationAt());
        assertEquals("战略物料", saved.getRemark());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(numberService).next("SCM_SUPPLIER_MATERIAL", saved.getId());
        assertEquals("SCM-SM-202612-000001", vo.supplierMaterialCode());
        assertEquals("PENDING", vo.cooperationStatus());
    }

    @Test
    void createMaterialValidatesSupplierMaterialAndDuplicate()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, "DRAFT", "NOT_STARTED"));
        ServiceException admission = assertThrows(ServiceException.class,
                () -> service.createMaterial(new MaterialSaveRequest(10L, 100L, "SUPPLY", null), 99L));
        assertEquals("供应商准入未通过，不能建立物料合作关系", admission.getMessage());

        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, "APPROVED", "ACTIVE"));
        ServiceException materialType = assertThrows(ServiceException.class,
                () -> service.createMaterial(new MaterialSaveRequest(10L, 100L, "UNKNOWN", null), 99L));
        assertEquals("合作类型取值不合法：UNKNOWN", materialType.getMessage());

        when(referenceQueryMapper.countUsableMaterial(100L)).thenReturn(0);
        ServiceException material = assertThrows(ServiceException.class,
                () -> service.createMaterial(new MaterialSaveRequest(10L, 100L, "SUPPLY", null), 99L));
        assertEquals("物料不存在或已停用", material.getMessage());

        when(referenceQueryMapper.countUsableMaterial(100L)).thenReturn(1);
        when(materialMapper.insert(any(ScmSupplierMaterial.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.createMaterial(new MaterialSaveRequest(10L, 100L, "SUPPLY", null), 99L));
        assertEquals(HttpStatus.CONFLICT, duplicate.getCode());
        assertEquals("该供应商与物料已存在合作关系", duplicate.getMessage());
    }

    @Test
    void updateMaterialAllowsEditableFieldsAndRejectsTerminated()
    {
        ScmSupplierMaterial existing = material(5L, "PENDING");
        when(materialMapper.selectByIdForUpdate(5L)).thenReturn(existing);

        MaterialVO vo = service.updateMaterial(5L, new MaterialUpdateRequest(" outsourcing ", " 代工 "), 99L);

        ArgumentCaptor<ScmSupplierMaterial> cap = ArgumentCaptor.forClass(ScmSupplierMaterial.class);
        verify(materialMapper).updateById(cap.capture());
        assertEquals("OUTSOURCING", cap.getValue().getCooperationType());
        assertEquals("代工", cap.getValue().getRemark());
        assertNotNull(cap.getValue().getUpdatedAt());
        assertEquals("OUTSOURCING", vo.cooperationType());

        existing.setCooperationStatus("TERMINATED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateMaterial(5L, new MaterialUpdateRequest("SUPPLY", null), 99L));
        assertEquals("已终止的供应商物料合作关系不允许修改", ex.getMessage());
    }

    @Test
    void activateSuspendAndTerminateEnforceTransitions()
    {
        ScmSupplierMaterial pending = material(5L, "PENDING");
        when(materialMapper.selectByIdForUpdate(5L)).thenReturn(pending);
        LocalDateTime before = LocalDateTime.now();
        MaterialVO activated = service.activateMaterial(5L, 99L);
        ArgumentCaptor<ScmSupplierMaterial> cap = ArgumentCaptor.forClass(ScmSupplierMaterial.class);
        verify(materialMapper).updateById(cap.capture());
        assertEquals("ACTIVE", cap.getValue().getCooperationStatus());
        assertNotNull(cap.getValue().getFirstCooperationAt());
        assertNotNull(cap.getValue().getLastCooperationAt());
        assertEquals("ACTIVE", activated.cooperationStatus());
        assertNotNull(cap.getValue().getUpdatedAt());
        org.junit.jupiter.api.Assertions.assertFalse(cap.getValue().getUpdatedAt().isBefore(before));

        pending.setCooperationStatus("PENDING");
        ServiceException badSuspend = assertThrows(ServiceException.class,
                () -> service.suspendMaterial(5L, 99L));
        assertEquals("仅合作中的供应商物料关系允许暂停", badSuspend.getMessage());

        pending.setCooperationStatus("ACTIVE");
        MaterialVO suspended = service.suspendMaterial(5L, 99L);
        assertEquals("SUSPENDED", suspended.cooperationStatus());

        pending.setCooperationStatus("SUSPENDED");
        MaterialVO resumed = service.activateMaterial(5L, 99L);
        assertEquals("ACTIVE", resumed.cooperationStatus());

        pending.setCooperationStatus("ACTIVE");
        MaterialVO terminated = service.terminateMaterial(5L, 99L);
        assertEquals("TERMINATED", terminated.cooperationStatus());

        pending.setCooperationStatus("TERMINATED");
        ServiceException badActivate = assertThrows(ServiceException.class,
                () -> service.activateMaterial(5L, 99L));
        assertEquals("已终止的供应商物料合作关系不允许恢复", badActivate.getMessage());
    }

    private static ScmSupplier supplier(Long id, String admissionStatus, String cooperationStatus)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setDeleted(0);
        supplier.setAdmissionStatus(admissionStatus);
        supplier.setCooperationStatus(cooperationStatus);
        return supplier;
    }

    private static ScmSupplierMaterial material(Long id, String status)
    {
        ScmSupplierMaterial material = new ScmSupplierMaterial();
        material.setId(id);
        material.setSupplierId(10L);
        material.setMaterialId(100L);
        material.setCooperationType("SUPPLY");
        material.setCooperationStatus(status);
        material.setCreatedAt(LocalDateTime.now().minusDays(1));
        return material;
    }
}
