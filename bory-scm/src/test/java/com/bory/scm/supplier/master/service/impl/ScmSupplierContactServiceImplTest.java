package com.bory.scm.supplier.master.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierContact;
import com.bory.scm.supplier.master.domain.ScmSupplierContactType;
import com.bory.scm.supplier.master.domain.ScmSupplierContactTypeRel;
import com.bory.scm.supplier.master.domain.ScmSupplierContactVersion;
import com.bory.scm.supplier.master.dto.ScmSupplierContactDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactTypeMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactTypeRelMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactVersionMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.ContactRoleVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.ContactTypeVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.ContactVO;

class ScmSupplierContactServiceImplTest
{
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierContactMapper contactMapper;
    private ScmSupplierContactVersionMapper contactVersionMapper;
    private ScmSupplierContactTypeMapper contactTypeMapper;
    private ScmSupplierContactTypeRelMapper contactTypeRelMapper;
    private ScmNumberService numberService;
    private ScmSupplierContactServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplier.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierContact.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierContactType.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierContactTypeRel.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        contactMapper = mock(ScmSupplierContactMapper.class);
        contactVersionMapper = mock(ScmSupplierContactVersionMapper.class);
        contactTypeMapper = mock(ScmSupplierContactTypeMapper.class);
        contactTypeRelMapper = mock(ScmSupplierContactTypeRelMapper.class);
        numberService = mock(ScmNumberService.class);
        when(numberService.next(eq("SCM_CONTACT"), anyLong())).thenReturn("SCM-CON-000001");
        service = new ScmSupplierContactServiceImpl(supplierMapper, contactMapper, contactVersionMapper,
                contactTypeMapper, contactTypeRelMapper, numberService);
        when(supplierMapper.selectByIdForUpdate(5L)).thenReturn(supplier(5L));
        when(supplierMapper.selectById(5L)).thenReturn(supplier(5L));
    }

    @Test
    void createActiveContactWithRoleGeneratesNumberMasksResponseAndWritesVersion()
    {
        when(contactTypeMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(type(100L, "PURCHASE", "采购联系人", "ACTIVE")));
        when(contactTypeRelMapper.selectConflictingPrimaryForUpdate(eq(5L), eq(100L), anyLong())).thenReturn(null);
        when(contactVersionMapper.selectMaxVersionNo(anyLong())).thenReturn(0);

        List<ScmSupplierContact> insertedContacts = new ArrayList<>();
        when(contactMapper.insert(any(ScmSupplierContact.class))).thenAnswer(inv -> {
            insertedContacts.add(inv.getArgument(0));
            return 1;
        });
        List<ScmSupplierContactTypeRel> insertedRelations = new ArrayList<>();
        when(contactTypeRelMapper.insert(any(ScmSupplierContactTypeRel.class))).thenAnswer(inv -> {
            insertedRelations.add(inv.getArgument(0));
            return 1;
        });

        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, " 张三 ", null, "m", "13812348000", "021-12345678", "buyer@example.com",
                "采购经理", "采购部", "zh-CN", 1, "主联系人",
                List.of(new ScmSupplierContactDtos.ContactRoleSelection(100L, 1)), null);
        ContactVO vo = service.create(request, 99L);

        assertEquals(1, insertedContacts.size());
        ScmSupplierContact saved = insertedContacts.get(0);
        assertNotNull(saved.getId());
        assertEquals(5L, saved.getSupplierId());
        assertEquals("SCM-CON-000001", saved.getContactCode());
        assertEquals("张三", saved.getContactName());
        assertEquals("M", saved.getGenderCode());
        assertEquals(1, saved.getIsActive());
        assertNotNull(saved.getEffectiveAt());
        assertNull(saved.getExpireAt());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(numberService).next("SCM_CONTACT", saved.getId());

        assertEquals(1, insertedRelations.size());
        ScmSupplierContactTypeRel relation = insertedRelations.get(0);
        assertEquals(saved.getId(), relation.getContactId());
        assertEquals(5L, relation.getSupplierId());
        assertEquals(100L, relation.getContactTypeId());
        assertEquals(1, relation.getIsPrimary());
        assertEquals(1, relation.getIsCurrent());
        assertNotNull(relation.getId());
        assertNotNull(relation.getEffectiveAt());
        assertNull(relation.getExpireAt());

        assertEquals("138****8000", vo.mobile());
        assertEquals("bu***@example.com", vo.email());
        assertEquals(1, vo.isActive());
        assertEquals(1, vo.roles().size());
        ContactRoleVO role = vo.roles().get(0);
        assertEquals(100L, role.contactTypeId());
        assertEquals("PURCHASE", role.contactTypeCode());
        assertEquals("采购联系人", role.contactTypeName());
        assertEquals(1, role.isPrimary());

        ArgumentCaptor<ScmSupplierContactVersion> versionCaptor =
                ArgumentCaptor.forClass(ScmSupplierContactVersion.class);
        verify(contactVersionMapper).insert(versionCaptor.capture());
        ScmSupplierContactVersion version = versionCaptor.getValue();
        assertEquals(saved.getId(), version.getContactId());
        assertEquals(1, version.getVersionNo());
        assertEquals(1, version.getSnapshotSchemaVersion());
        assertEquals("新增联系人", version.getChangeReason());
        assertTrue(version.getContactSnapshot().contains("\"contactName\":\"张三\""));
        assertTrue(version.getContactSnapshot().contains("\"isPrimary\":1"));
        assertTrue(version.getSnapshotDigest().matches("[0-9a-f]{64}"));
    }

    @Test
    void createInactiveContactWithoutRolesSetsExpireAtImmediately()
    {
        when(contactMapper.insert(any(ScmSupplierContact.class))).thenReturn(1);
        when(contactVersionMapper.selectMaxVersionNo(anyLong())).thenReturn(0);

        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "停用联系人", null, null, null, null, null, null, null, null, 0, null, null, null);
        ContactVO vo = service.create(request, 99L);

        assertEquals(0, vo.isActive());
        assertNotNull(vo.effectiveAt());
        assertNotNull(vo.expireAt());
        assertTrue(vo.roles().isEmpty());
        verify(contactTypeRelMapper, never()).insert(any(ScmSupplierContactTypeRel.class));
        verify(contactVersionMapper).insert(any(ScmSupplierContactVersion.class));
    }

    @Test
    void createRejectsDuplicateRolesBeforePersisting()
    {
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "张三", null, null, null, null, null, null, null, null, 1, null,
                List.of(new ScmSupplierContactDtos.ContactRoleSelection(100L, 0),
                        new ScmSupplierContactDtos.ContactRoleSelection(100L, 1)), null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals("同一联系人的职责不能重复", e.getMessage());
        verify(contactMapper, never()).insert(any(ScmSupplierContact.class));
        verify(contactVersionMapper, never()).insert(any(ScmSupplierContactVersion.class));
    }

    @Test
    void createRejectsInactiveRoleTypeBeforePersisting()
    {
        when(contactTypeMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(type(101L, "FINANCE", "财务联系人", "INACTIVE")));
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "张三", null, null, null, null, null, null, null, null, 1, null,
                List.of(new ScmSupplierContactDtos.ContactRoleSelection(101L, 0)), null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals("联系人职责已停用：财务联系人", e.getMessage());
        verify(contactMapper, never()).insert(any(ScmSupplierContact.class));
    }

    @Test
    void createRejectsInactiveContactWithRoles()
    {
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "张三", null, null, null, null, null, null, null, null, 0, null,
                List.of(new ScmSupplierContactDtos.ContactRoleSelection(100L, 0)), null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals("失效联系人不能设置职责", e.getMessage());
        verify(contactMapper, never()).insert(any(ScmSupplierContact.class));
        verify(contactTypeMapper, never()).selectBatchIds(anyCollection());
    }

    @Test
    void createRejectsMissingSupplierWithNotFound()
    {
        when(supplierMapper.selectByIdForUpdate(404L)).thenReturn(null);
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                404L, "张三", null, null, null, null, null, null, null, null, 1, null, null, null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
        verify(contactMapper, never()).insert(any(ScmSupplierContact.class));
    }

    @Test
    void createMapsRelationUniqueConflictToBusinessConflict()
    {
        when(contactTypeMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(type(100L, "PURCHASE", "采购联系人", "ACTIVE")));
        when(contactMapper.insert(any(ScmSupplierContact.class))).thenReturn(1);
        when(contactTypeRelMapper.insert(any(ScmSupplierContactTypeRel.class)))
                .thenThrow(new org.springframework.dao.DuplicateKeyException("uk_contact_type"));
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "张三", null, null, null, null, null, null, null, null, 1, null,
                List.of(new ScmSupplierContactDtos.ContactRoleSelection(100L, 0)), null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("联系人编码或职责关系冲突，请刷新后重试", e.getMessage());
        verify(contactVersionMapper, never()).insert(any(ScmSupplierContactVersion.class));
    }

    @Test
    void updatePrimaryRoleDemotesConflictingContactWithHistoryAndVersions()
    {
        when(contactMapper.selectById(2L)).thenReturn(contact(2L, 5L, 1));
        ScmSupplierContact target = contact(2L, 5L, 1);
        target.setContactCode("SCM-CON-000002");
        when(contactMapper.selectByIdForUpdate(2L)).thenReturn(target);
        when(contactMapper.updateById(any(ScmSupplierContact.class))).thenReturn(1);
        when(contactTypeMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(type(100L, "PURCHASE", "采购联系人", "ACTIVE")));
        when(contactTypeRelMapper.selectConflictingPrimaryForUpdate(5L, 100L, 2L))
                .thenReturn(relation(77L, 5L, 1L, 100L, 1));
        when(contactTypeRelMapper.expireById(eq(77L), any())).thenReturn(1);
        List<ScmSupplierContactTypeRel> insertedRelations = new ArrayList<>();
        when(contactTypeRelMapper.insert(any(ScmSupplierContactTypeRel.class))).thenAnswer(inv -> {
            insertedRelations.add(inv.getArgument(0));
            return 1;
        });
        ScmSupplierContact oldPrimary = contact(1L, 5L, 1);
        oldPrimary.setContactCode("SCM-CON-000001");
        oldPrimary.setContactName("王五");
        when(contactMapper.selectById(1L)).thenReturn(oldPrimary);
        when(contactTypeRelMapper.selectList(any()))
                .thenReturn(List.of(relation(78L, 5L, 1L, 100L, 0)));
        when(contactVersionMapper.selectMaxVersionNo(1L)).thenReturn(2);
        when(contactVersionMapper.selectMaxVersionNo(2L)).thenReturn(0);

        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "李四", null, null, "13912348000", null, "li@example.com", null, null, null, 1, null,
                List.of(new ScmSupplierContactDtos.ContactRoleSelection(100L, 1)), "改为主联系人");
        ContactVO vo = service.update(2L, request, 99L);

        verify(contactTypeRelMapper).expireCurrentByContact(eq(2L), any(LocalDateTime.class));
        verify(contactTypeRelMapper).expireById(eq(77L), any(LocalDateTime.class));
        verify(contactMapper, times(1)).updateById(any(ScmSupplierContact.class));

        assertEquals(2, insertedRelations.size());
        ScmSupplierContactTypeRel demoted = insertedRelations.get(0);
        assertEquals(1L, demoted.getContactId());
        assertEquals(100L, demoted.getContactTypeId());
        assertEquals(0, demoted.getIsPrimary());
        assertEquals(1, demoted.getIsCurrent());
        assertNull(demoted.getExpireAt());
        assertNotNull(demoted.getId());
        ScmSupplierContactTypeRel promoted = insertedRelations.get(1);
        assertEquals(2L, promoted.getContactId());
        assertEquals(100L, promoted.getContactTypeId());
        assertEquals(1, promoted.getIsPrimary());
        assertEquals(1, promoted.getIsCurrent());

        ArgumentCaptor<ScmSupplierContactVersion> versionCaptor =
                ArgumentCaptor.forClass(ScmSupplierContactVersion.class);
        verify(contactVersionMapper, times(2)).insert(versionCaptor.capture());
        List<ScmSupplierContactVersion> versions = versionCaptor.getAllValues();
        ScmSupplierContactVersion demotionVersion = versions.get(0);
        assertEquals(1L, demotionVersion.getContactId());
        assertEquals(3, demotionVersion.getVersionNo());
        assertEquals("主要联系人变更，自动调整为非主要", demotionVersion.getChangeReason());
        assertTrue(demotionVersion.getContactSnapshot().contains("\"contactName\":\"王五\""));
        assertTrue(demotionVersion.getContactSnapshot().contains("\"isPrimary\":0"));
        ScmSupplierContactVersion targetVersion = versions.get(1);
        assertEquals(2L, targetVersion.getContactId());
        assertEquals(1, targetVersion.getVersionNo());
        assertEquals("改为主联系人", targetVersion.getChangeReason());
        assertTrue(targetVersion.getContactSnapshot().contains("\"isPrimary\":1"));

        assertEquals("139****8000", vo.mobile());
        assertEquals("l***@example.com", vo.email());
        assertEquals(1, vo.roles().size());
        assertEquals(1, vo.roles().get(0).isPrimary());
    }

    @Test
    void updateRejectsContactBelongingToAnotherSupplier()
    {
        when(contactMapper.selectById(2L)).thenReturn(contact(2L, 5L, 1));
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                6L, "李四", null, null, null, null, null, null, null, null, 1, null, null, null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.update(2L, request, 99L));
        assertEquals("联系人归属于其他供应商", e.getMessage());
        verify(supplierMapper, never()).selectByIdForUpdate(anyLong());
        verify(contactMapper, never()).selectByIdForUpdate(anyLong());
        verify(contactMapper, never()).updateById(any(ScmSupplierContact.class));
    }

    @Test
    void updateDeactivateReleasesRolesAndWritesNewVersion()
    {
        when(contactMapper.selectById(2L)).thenReturn(contact(2L, 5L, 1));
        ScmSupplierContact target = contact(2L, 5L, 1);
        target.setContactCode("SCM-CON-000002");
        when(contactMapper.selectByIdForUpdate(2L)).thenReturn(target);
        when(contactMapper.updateById(any(ScmSupplierContact.class))).thenReturn(1);
        when(contactTypeRelMapper.expireCurrentByContact(eq(2L), any())).thenReturn(1);
        when(contactVersionMapper.selectMaxVersionNo(2L)).thenReturn(1);

        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "李四", null, null, "13912348000", null, null, null, null, null, 0, null, null, null);
        ContactVO vo = service.update(2L, request, 99L);

        assertEquals(0, target.getIsActive());
        assertNotNull(target.getExpireAt());
        assertEquals(0, vo.isActive());
        assertNotNull(vo.expireAt());
        assertTrue(vo.roles().isEmpty());
        verify(contactTypeRelMapper).expireCurrentByContact(eq(2L), any(LocalDateTime.class));
        verify(contactTypeRelMapper, never()).insert(any(ScmSupplierContactTypeRel.class));
        ArgumentCaptor<ScmSupplierContactVersion> versionCaptor =
                ArgumentCaptor.forClass(ScmSupplierContactVersion.class);
        verify(contactVersionMapper).insert(versionCaptor.capture());
        assertEquals(2, versionCaptor.getValue().getVersionNo());
        assertEquals("修改联系人", versionCaptor.getValue().getChangeReason());
        assertTrue(versionCaptor.getValue().getContactSnapshot().contains("\"roles\":[]"));
    }

    @Test
    void updateRejectsDeactivatedContactWithRoles()
    {
        when(contactMapper.selectById(2L)).thenReturn(contact(2L, 5L, 1));
        when(contactMapper.selectByIdForUpdate(2L)).thenReturn(contact(2L, 5L, 1));
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "李四", null, null, null, null, null, null, null, null, 0, null,
                List.of(new ScmSupplierContactDtos.ContactRoleSelection(100L, 0)), null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.update(2L, request, 99L));
        assertEquals("失效联系人不能设置职责", e.getMessage());
        verify(contactMapper, never()).updateById(any(ScmSupplierContact.class));
        verify(contactTypeRelMapper, never()).expireCurrentByContact(anyLong(), any());
    }

    @Test
    void updateReactivationWithOmittedRolesStartsWithoutCurrentRoles()
    {
        ScmSupplierContact snapshot = contact(2L, 5L, 0);
        snapshot.setExpireAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(contactMapper.selectById(2L)).thenReturn(snapshot);
        ScmSupplierContact target = contact(2L, 5L, 0);
        target.setContactCode("SCM-CON-000002");
        target.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        target.setExpireAt(LocalDateTime.of(2026, 2, 1, 0, 0));
        when(contactMapper.selectByIdForUpdate(2L)).thenReturn(target);
        when(contactMapper.updateById(any(ScmSupplierContact.class))).thenReturn(1);
        when(contactVersionMapper.selectMaxVersionNo(2L)).thenReturn(3);

        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "李四", null, null, null, null, null, null, null, null, 1, null, null, null);
        LocalDateTime before = LocalDateTime.now();
        ContactVO vo = service.update(2L, request, 99L);

        assertEquals(1, target.getIsActive());
        assertNull(target.getExpireAt());
        assertTrue(target.getEffectiveAt().isAfter(before) || target.getEffectiveAt().isEqual(before));
        assertTrue(vo.roles().isEmpty());
        verify(contactTypeRelMapper, never()).expireCurrentByContact(anyLong(), any());
        verify(contactTypeRelMapper, never()).selectList(any());
        verify(contactVersionMapper).insert(any(ScmSupplierContactVersion.class));
    }

    @Test
    void updateMapsOptimisticMissingRowToConflict()
    {
        when(contactMapper.selectById(2L)).thenReturn(contact(2L, 5L, 1));
        when(contactMapper.selectByIdForUpdate(2L)).thenReturn(contact(2L, 5L, 1));
        when(contactMapper.updateById(any(ScmSupplierContact.class))).thenReturn(0);
        ScmSupplierContactDtos.SaveRequest request = new ScmSupplierContactDtos.SaveRequest(
                5L, "李四", null, null, null, null, null, null, null, null, 1, null, null, null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.update(2L, request, 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("联系人已被他人修改或删除，请刷新后重试", e.getMessage());
        verify(contactVersionMapper, never()).insert(any(ScmSupplierContactVersion.class));
    }

    @Test
    void listBySupplierMasksByDefaultAndUnmasksOnRequest()
    {
        ScmSupplierContact row = contact(7L, 5L, 1);
        row.setContactCode("SCM-CON-000007");
        row.setMobile("13812348000");
        row.setEmail("buyer@example.com");
        when(contactMapper.selectList(any())).thenReturn(List.of(row));
        when(contactTypeRelMapper.selectList(any()))
                .thenReturn(List.of(relation(1L, 5L, 7L, 100L, 1)));
        when(contactTypeMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(type(100L, "PURCHASE", "采购联系人", "ACTIVE")));

        List<ContactVO> masked = service.listBySupplier(5L, false);
        List<ContactVO> plain = service.listBySupplier(5L, true);

        assertEquals(1, masked.size());
        assertEquals("138****8000", masked.get(0).mobile());
        assertEquals("bu***@example.com", masked.get(0).email());
        assertEquals(1, masked.get(0).roles().size());
        assertEquals("PURCHASE", masked.get(0).roles().get(0).contactTypeCode());
        assertEquals("13812348000", plain.get(0).mobile());
        assertEquals("buyer@example.com", plain.get(0).email());
    }

    @Test
    void listBySupplierRejectsMissingSupplier()
    {
        when(supplierMapper.selectById(404L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.listBySupplier(404L, false));
        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
        verify(contactMapper, never()).selectList(any());
    }

    @Test
    void detailMasksAndRejectsMissingContact()
    {
        ScmSupplierContact row = contact(7L, 5L, 1);
        row.setMobile("13812348000");
        row.setEmail("buyer@example.com");
        when(contactMapper.selectById(7L)).thenReturn(row);
        when(contactTypeRelMapper.selectList(any())).thenReturn(List.of());
        when(contactMapper.selectById(404L)).thenReturn(null);

        ContactVO masked = service.detail(7L, false);
        ContactVO plain = service.detail(7L, true);
        assertEquals("138****8000", masked.mobile());
        assertEquals("bu***@example.com", masked.email());
        assertEquals("13812348000", plain.mobile());
        ServiceException missing = assertThrows(ServiceException.class, () -> service.detail(404L, false));
        assertEquals(HttpStatus.NOT_FOUND, missing.getCode());
    }

    @Test
    void listContactTypesFiltersAndValidatesStatus()
    {
        when(contactTypeMapper.selectList(any()))
                .thenReturn(List.of(type(100L, "PURCHASE", "采购联系人", "ACTIVE")));

        List<ContactTypeVO> rows = service.listContactTypes("active");
        assertEquals(1, rows.size());
        assertEquals("PURCHASE", rows.get(0).typeCode());

        ServiceException e = assertThrows(ServiceException.class, () -> service.listContactTypes("BAD"));
        assertEquals("联系人职责状态取值不合法：BAD", e.getMessage());
    }

    private static ScmSupplier supplier(Long id)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setSupplierName("供应商");
        return supplier;
    }

    private static ScmSupplierContact contact(Long id, Long supplierId, int active)
    {
        ScmSupplierContact contact = new ScmSupplierContact();
        contact.setId(id);
        contact.setSupplierId(supplierId);
        contact.setContactName("联系人" + id);
        contact.setIsActive(active);
        contact.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        contact.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        contact.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return contact;
    }

    private static ScmSupplierContactType type(Long id, String code, String name, String status)
    {
        ScmSupplierContactType type = new ScmSupplierContactType();
        type.setId(id);
        type.setTypeCode(code);
        type.setTypeName(name);
        type.setStatus(status);
        type.setSortOrder(1);
        return type;
    }

    private static ScmSupplierContactTypeRel relation(Long id, Long supplierId, Long contactId, Long typeId,
            int primary)
    {
        ScmSupplierContactTypeRel relation = new ScmSupplierContactTypeRel();
        relation.setId(id);
        relation.setSupplierId(supplierId);
        relation.setContactId(contactId);
        relation.setContactTypeId(typeId);
        relation.setIsPrimary(primary);
        relation.setIsCurrent(1);
        relation.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        relation.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return relation;
    }
}
