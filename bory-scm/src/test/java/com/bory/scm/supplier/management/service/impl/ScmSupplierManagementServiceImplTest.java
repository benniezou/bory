package com.bory.scm.supplier.management.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevel;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevelChange;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTag;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTagRel;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.LevelChangeRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagAssignRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagCreateRequest;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementLevelChangeMapper;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementLevelMapper;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementTagMapper;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementTagRelMapper;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.LevelChangeVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.TagRelVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.TagVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;

class ScmSupplierManagementServiceImplTest
{
    private ScmSupplierManagementLevelMapper levelMapper;
    private ScmSupplierManagementTagMapper tagMapper;
    private ScmSupplierManagementTagRelMapper tagRelMapper;
    private ScmSupplierManagementLevelChangeMapper changeMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmNumberService numberService;
    private ScmSupplierManagementServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierManagementLevel.class);
        initTableInfo(ScmSupplierManagementTag.class);
        initTableInfo(ScmSupplierManagementTagRel.class);
        initTableInfo(ScmSupplierManagementLevelChange.class);
        levelMapper = mock(ScmSupplierManagementLevelMapper.class);
        tagMapper = mock(ScmSupplierManagementTagMapper.class);
        tagRelMapper = mock(ScmSupplierManagementTagRelMapper.class);
        changeMapper = mock(ScmSupplierManagementLevelChangeMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        numberService = mock(ScmNumberService.class);
        when(levelMapper.insert(any(ScmSupplierManagementLevel.class))).thenReturn(1);
        when(levelMapper.updateById(any(ScmSupplierManagementLevel.class))).thenReturn(1);
        when(tagMapper.insert(any(ScmSupplierManagementTag.class))).thenReturn(1);
        when(tagRelMapper.insert(any(ScmSupplierManagementTagRel.class))).thenReturn(1);
        when(tagRelMapper.updateById(any(ScmSupplierManagementTagRel.class))).thenReturn(1);
        when(changeMapper.insert(any(ScmSupplierManagementLevelChange.class))).thenReturn(1);
        when(changeMapper.updateById(any(ScmSupplierManagementLevelChange.class))).thenReturn(1);
        when(supplierMapper.updateById(any(ScmSupplier.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE"), anyLong()))
                .thenReturn("SCM-MLC-202612-000001");
        ScmSupplier supplier = supplier(10L, "KEY");
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier);
        service = new ScmSupplierManagementServiceImpl(levelMapper, tagMapper, tagRelMapper, changeMapper,
                supplierMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScmSupplier supplier(Long id, String level)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setDeleted(0);
        supplier.setManagementLevelCode(level);
        return supplier;
    }

    private static ScmSupplierManagementLevel currentLevel(Long supplierId, String level)
    {
        ScmSupplierManagementLevel current = new ScmSupplierManagementLevel();
        current.setId(20L);
        current.setSupplierId(supplierId);
        current.setManagementLevelCode(level);
        current.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        current.setUpdatedBy(1L);
        current.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return current;
    }

    private static ScmSupplierManagementTag activeTag(Long id)
    {
        ScmSupplierManagementTag tag = new ScmSupplierManagementTag();
        tag.setId(id);
        tag.setTagCode("OBSERVATION");
        tag.setTagName("观察供应商");
        tag.setTagCategory("OBSERVATION");
        tag.setStatus("ACTIVE");
        tag.setSortOrder(1);
        tag.setCreatedAt(LocalDateTime.now());
        return tag;
    }

    @Test
    void createTagAndAssignTagRejectDuplicateCurrentAndAllowReassignAfterEnd()
    {
        TagVO created = service.createTag(new TagCreateRequest("observation", "观察供应商", "OBSERVATION",
                "需要持续观察", null, null), 9L);
        ArgumentCaptor<ScmSupplierManagementTag> tagCap = ArgumentCaptor.forClass(
                ScmSupplierManagementTag.class);
        verify(tagMapper).insert(tagCap.capture());
        ScmSupplierManagementTag tag = tagCap.getValue();
        assertNotNull(tag.getId());
        assertEquals("OBSERVATION", tag.getTagCode());
        assertEquals("ACTIVE", tag.getStatus());
        assertEquals(1, tag.getSortOrder());
        assertNotNull(tag.getCreatedAt());
        assertEquals("OBSERVATION", created.tagCode());

        boolean[] tagLookup = { true };
        when(tagMapper.selectById(30L)).thenAnswer(inv -> tagLookup[0] ? activeTag(30L) : null);
        when(tagRelMapper.selectCurrentBySupplierAndTagForUpdate(10L, 30L)).thenReturn(null);
        TagAssignRequest assignRequest = new TagAssignRequest(10L, 30L, null, null, null, null, "首次标签");
        TagRelVO assigned = service.assignTag(assignRequest, 9L);
        ArgumentCaptor<ScmSupplierManagementTagRel> relCap = ArgumentCaptor.forClass(
                ScmSupplierManagementTagRel.class);
        verify(tagRelMapper).insert(relCap.capture());
        ScmSupplierManagementTagRel rel = relCap.getValue();
        assertNotNull(rel.getId());
        assertEquals(10L, rel.getSupplierId());
        assertEquals(30L, rel.getTagId());
        assertEquals(1, rel.getIsCurrent());
        assertEquals("MANUAL", rel.getSourceType());
        assertEquals(9L, rel.getAssignedBy());
        assertNotNull(rel.getAssignedAt());
        assertNotNull(rel.getEffectiveAt());
        assertEquals("OBSERVATION", assigned.tagCode());

        ScmSupplierManagementTagRel existing = new ScmSupplierManagementTagRel();
        existing.setId(41L);
        existing.setSupplierId(10L);
        existing.setTagId(30L);
        existing.setIsCurrent(1);
        when(tagRelMapper.selectCurrentBySupplierAndTagForUpdate(10L, 30L)).thenReturn(existing);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.assignTag(assignRequest, 9L));
        assertEquals("该供应商已存在相同的有效标签", duplicate.getMessage());

        ScmSupplierManagementTagRel toEnd = new ScmSupplierManagementTagRel();
        toEnd.setId(40L);
        toEnd.setSupplierId(10L);
        toEnd.setTagId(30L);
        toEnd.setIsCurrent(1);
        toEnd.setAssignedBy(9L);
        toEnd.setAssignedAt(LocalDateTime.now());
        when(tagRelMapper.selectByIdForUpdate(40L)).thenReturn(toEnd);
        TagRelVO ended = service.endTagRelation(40L, 9L);
        assertEquals(0, toEnd.getIsCurrent());
        assertNotNull(toEnd.getExpireAt());
        assertEquals(0, ended.isCurrent());
        verify(tagRelMapper).updateById(toEnd);

        ServiceException alreadyEnded = assertThrows(ServiceException.class,
                () -> service.endTagRelation(40L, 9L));
        assertEquals("标签关系已失效", alreadyEnded.getMessage());

        when(tagRelMapper.selectCurrentBySupplierAndTagForUpdate(10L, 30L)).thenReturn(null);
        service.assignTag(assignRequest, 9L);
        verify(tagRelMapper, org.mockito.Mockito.times(2))
                .insert(any(ScmSupplierManagementTagRel.class));
    }

    @Test
    void levelChangeRequiresApprovalForDowngradeAndAppliesOnApprove()
    {
        ScmSupplier supplier = supplier(10L, "KEY");
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier);
        ScmSupplierManagementLevel current = currentLevel(10L, "KEY");
        when(levelMapper.selectBySupplierIdForUpdate(10L)).thenReturn(current);

        LevelChangeVO created = service.createLevelChange(new LevelChangeRequest(10L, "NORMAL",
                "NORMAL", 80L, 70L, "绩效连续下降", null), 9L);

        ArgumentCaptor<ScmSupplierManagementLevelChange> changeCap = ArgumentCaptor.forClass(
                ScmSupplierManagementLevelChange.class);
        verify(changeMapper).insert(changeCap.capture());
        ScmSupplierManagementLevelChange change = changeCap.getValue();
        assertNotNull(change.getId());
        assertEquals("SCM-MLC-202612-000001", change.getChangeCode());
        assertEquals("KEY", change.getPreviousLevelCode());
        assertEquals("NORMAL", change.getProposedLevelCode());
        assertEquals("PENDING_APPROVAL", change.getChangeStatus());
        assertEquals(1, change.getApprovalRequired());
        assertEquals(9L, change.getApplicantId());
        assertNull(change.getEffectiveAt());
        assertEquals("KEY", current.getManagementLevelCode());
        verify(levelMapper, never()).updateById(any(ScmSupplierManagementLevel.class));
        assertEquals("PENDING_APPROVAL", created.changeStatus());

        ScmSupplierManagementLevelChange pending = new ScmSupplierManagementLevelChange();
        pending.setId(300L);
        pending.setSupplierId(10L);
        pending.setPreviousLevelCode("KEY");
        pending.setProposedLevelCode("NORMAL");
        pending.setChangeReason("绩效连续下降");
        pending.setChangeStatus("PENDING_APPROVAL");
        pending.setApprovalRequired(1);
        pending.setApplicantId(8L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(pending);
        when(levelMapper.selectBySupplierIdForUpdate(10L)).thenReturn(current);

        LevelChangeVO approved = service.approveLevelChange(300L, 9L);

        assertEquals("EFFECTIVE", pending.getChangeStatus());
        assertEquals(9L, pending.getReviewedBy());
        assertNotNull(pending.getReviewedAt());
        assertNotNull(pending.getEffectiveAt());
        assertEquals("NORMAL", current.getManagementLevelCode());
        assertEquals("KEY", current.getPreviousLevelCode());
        assertEquals(300L, current.getLevelChangeId());
        assertEquals(9L, current.getUpdatedBy());
        assertNotNull(current.getUpdatedAt());
        assertEquals("NORMAL", supplier.getManagementLevelCode());
        assertEquals(300L, supplier.getManagementLevelChangeId());
        assertNotNull(supplier.getManagementLevelUpdatedAt());
        verify(levelMapper).updateById(current);
        verify(supplierMapper).updateById(supplier);
        assertEquals("EFFECTIVE", approved.changeStatus());

        ScmSupplierManagementLevelChange rejected = new ScmSupplierManagementLevelChange();
        rejected.setId(301L);
        rejected.setSupplierId(10L);
        rejected.setPreviousLevelCode("KEY");
        rejected.setProposedLevelCode("NORMAL");
        rejected.setChangeStatus("PENDING_APPROVAL");
        rejected.setApprovalRequired(1);
        when(changeMapper.selectByIdForUpdate(301L)).thenReturn(rejected);
        service.rejectLevelChange(301L, 9L);
        assertEquals("REJECTED", rejected.getChangeStatus());
        assertEquals(9L, rejected.getReviewedBy());
        assertNotNull(rejected.getReviewedAt());
        assertNull(rejected.getEffectiveAt());
    }

    @Test
    void levelChangeAutoAppliesWhenApprovalNotRequiredAndRejectsInvalidTransition()
    {
        ScmSupplier supplier = supplier(10L, "NORMAL");
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier);
        ScmSupplierManagementLevel current = currentLevel(10L, "NORMAL");
        when(levelMapper.selectBySupplierIdForUpdate(10L)).thenReturn(current);
        when(changeMapper.insert(any(ScmSupplierManagementLevelChange.class))).thenReturn(1);

        LevelChangeVO result = service.createLevelChange(new LevelChangeRequest(10L, "KEY", "KEY",
                null, null, "战略合作升级", null), 9L);

        ArgumentCaptor<ScmSupplierManagementLevelChange> cap = ArgumentCaptor.forClass(
                ScmSupplierManagementLevelChange.class);
        verify(changeMapper).insert(cap.capture());
        ScmSupplierManagementLevelChange change = cap.getValue();
        assertEquals(0, change.getApprovalRequired());
        assertEquals("EFFECTIVE", change.getChangeStatus());
        assertNotNull(change.getEffectiveAt());
        assertNull(change.getReviewedBy());
        assertEquals("KEY", supplier.getManagementLevelCode());
        assertEquals(change.getId(), supplier.getManagementLevelChangeId());
        assertEquals("KEY", current.getManagementLevelCode());
        assertEquals(change.getId(), current.getLevelChangeId());
        assertEquals("EFFECTIVE", result.changeStatus());

        ServiceException invalid = assertThrows(ServiceException.class,
                () -> service.createLevelChange(new LevelChangeRequest(10L, "UNKNOWN", null, null,
                        null, "等级非法", null), 9L));
        assertEquals("管理等级取值不合法：UNKNOWN", invalid.getMessage());
    }
}
