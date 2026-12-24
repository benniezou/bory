package com.bory.scm.supplier.source.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceRelation;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos.RelationQuery;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos.RelationSaveRequest;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceRelationMapper;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.RelationVO;

class ScmSupplierSourceRelationServiceImplTest
{
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierSourceMapper sourceMapper;
    private ScmSupplierSourceRelationMapper relationMapper;
    private ScmSupplierSourceRelationServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplier.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSource.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSourceRelation.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        sourceMapper = mock(ScmSupplierSourceMapper.class);
        relationMapper = mock(ScmSupplierSourceRelationMapper.class);
        when(supplierMapper.selectByIdForUpdate(5L)).thenReturn(supplier(5L, "ACTIVE"));
        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "ACTIVE"));
        service = new ScmSupplierSourceRelationServiceImpl(supplierMapper, sourceMapper, relationMapper);
    }

    @Test
    void createPendingRelationStartsAtVersionOneAndPersistsCurrentRow()
    {
        List<ScmSupplierSourceRelation> inserted = new ArrayList<>();
        when(relationMapper.insert(any(ScmSupplierSourceRelation.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });
        LocalDateTime expireAt = LocalDateTime.of(2027, 12, 31, 0, 0);

        RelationVO vo = service.create(relRequest(5L, 7L, "authorized_distribution", null, null,
                null, null, null, expireAt, null), 99L);

        assertEquals(1, inserted.size());
        ScmSupplierSourceRelation saved = inserted.get(0);
        assertNotNull(saved.getId());
        assertEquals(5L, saved.getSupplierId());
        assertEquals(7L, saved.getSourceId());
        assertEquals("AUTHORIZED_DISTRIBUTION", saved.getRelationshipType());
        assertEquals("UNVERIFIED", saved.getVerificationStatus());
        assertEquals("PENDING", saved.getRelationshipStatus());
        assertEquals(1, saved.getIsCurrent());
        assertEquals(1, saved.getVersionNo());
        assertNotNull(saved.getEffectiveAt());
        assertEquals(expireAt, saved.getExpireAt());
        assertNotNull(saved.getCreatedAt());
        assertEquals("AUTHORIZED_DISTRIBUTION", vo.relationshipType());
        assertEquals(1, vo.versionNo());
    }

    @Test
    void createActiveRelationSucceedsWhenSupplierAndSourceAreActiveAndVerified()
    {
        RelationVO vo = service.create(relRequest(5L, 7L, "SELF_MANUFACTURING", null, null,
                "verified", "active", null, null, null), 99L);

        assertEquals("ACTIVE", vo.relationshipStatus());
        assertEquals("VERIFIED", vo.verificationStatus());
        assertEquals(1, vo.isCurrent());
    }

    @Test
    void createRejectsInvalidOperatorsAndReferences()
    {
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "OTHER", null, null, null, null, null, null, null), null))
                .getMessage());
        assertEquals("供应商ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(relRequest(null, 7L, "OTHER", null, null, null, null, null, null, null), 99L))
                .getMessage());
        assertEquals("生产来源主体ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, null, "OTHER", null, null, null, null, null, null, null), 99L))
                .getMessage());
        when(supplierMapper.selectByIdForUpdate(404L)).thenReturn(null);
        ServiceException missingSupplier = assertThrows(ServiceException.class,
                () -> service.create(relRequest(404L, 7L, "OTHER", null, null, null, null, null, null, null), 99L));
        assertEquals(HttpStatus.NOT_FOUND, missingSupplier.getCode());
        assertEquals("供应商不存在或已清理", missingSupplier.getMessage());
        when(sourceMapper.selectByIdForUpdate(404L)).thenReturn(null);
        ServiceException missingSource = assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 404L, "OTHER", null, null, null, null, null, null, null), 99L));
        assertEquals(HttpStatus.NOT_FOUND, missingSource.getCode());
        assertEquals("生产来源主体不存在", missingSource.getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void createRejectsTerminatedSupplierAndSource()
    {
        when(supplierMapper.selectByIdForUpdate(6L)).thenReturn(supplier(6L, "TERMINATED"));
        ServiceException supplierTerminated = assertThrows(ServiceException.class,
                () -> service.create(relRequest(6L, 7L, "OTHER", null, null, null, null, null, null, null), 99L));
        assertEquals("供应商已终止合作，不能建立生产来源关系", supplierTerminated.getMessage());

        when(sourceMapper.selectByIdForUpdate(8L)).thenReturn(source(8L, "VERIFIED", "TERMINATED"));
        ServiceException sourceTerminated = assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 8L, "OTHER", null, null, null, null, null, null, null), 99L));
        assertEquals("生产来源主体已终止合作，不能建立生产来源关系", sourceTerminated.getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void createRejectsInvalidTypeStatusAndCreateStatus()
    {
        assertEquals("合作关系类型取值不合法：BAD", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "BAD", null, null, null, null, null, null, null), 99L))
                .getMessage());
        assertEquals("关系状态取值不合法：BAD", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "OTHER", null, null, null, "BAD", null, null, null), 99L))
                .getMessage());
        assertEquals("新建生产来源关系状态只能是待生效或生效", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "OTHER", null, null, null, "TERMINATED", null, null, null), 99L))
                .getMessage());
    }

    @Test
    void createRejectsExpireAtNotAfterEffectiveAt()
    {
        LocalDateTime effective = LocalDateTime.of(2026, 12, 20, 10, 0);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "OTHER", null, null, null, null,
                        effective, effective, null), 99L));

        assertEquals("失效时间必须晚于生效时间", e.getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void createActiveRelationValidatesVerificationSupplierSourceAndProof()
    {
        assertEquals("关系验证通过后才能生效", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "SELF_MANUFACTURING", null, null,
                        "UNVERIFIED", "ACTIVE", null, null, null), 99L)).getMessage());

        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "PENDING", "ACTIVE"));
        assertEquals("生产来源主体未验证通过，不能生效供应关系", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "SELF_MANUFACTURING", null, null,
                        "VERIFIED", "ACTIVE", null, null, null), 99L)).getMessage());

        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "SUSPENDED"));
        assertEquals("生产来源主体合作未生效，不能生效供应关系", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "SELF_MANUFACTURING", null, null,
                        "VERIFIED", "ACTIVE", null, null, null), 99L)).getMessage());

        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "ACTIVE"));
        when(supplierMapper.selectByIdForUpdate(5L)).thenReturn(supplier(5L, "SUSPENDED"));
        assertEquals("供应商合作关系未生效，不能生效生产来源关系", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "SELF_MANUFACTURING", null, null,
                        "VERIFIED", "ACTIVE", null, null, null), 99L)).getMessage());

        when(supplierMapper.selectByIdForUpdate(5L)).thenReturn(supplier(5L, "ACTIVE"));
        assertEquals("授权经销关系生效必须填写授权编号和授权文件", assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "AUTHORIZED_DISTRIBUTION", "AUTH-1", null,
                        "VERIFIED", "ACTIVE", null, null, null), 99L)).getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void createRejectsDuplicateCurrentRelation()
    {
        when(relationMapper.selectList(any())).thenReturn(List.of(
                relation(30L, 5L, 7L, "SELF_MANUFACTURING", "ACTIVE", "VERIFIED", 1, 1)));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "SELF_MANUFACTURING", null, null,
                        null, null, null, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("当前已存在相同类型的有效生产来源关系", e.getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void createAfterTerminatedCurrentArchivesOldVersionAndContinuesVersionNumber()
    {
        ScmSupplierSourceRelation terminated = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "TERMINATED", "VERIFIED", 1, 2);
        when(relationMapper.selectList(any())).thenReturn(List.of(terminated));
        when(relationMapper.selectMaxVersionNo(5L, 7L, "SELF_MANUFACTURING")).thenReturn(2);
        when(relationMapper.expireCurrentById(eq(30L), any(LocalDateTime.class))).thenReturn(1);
        List<ScmSupplierSourceRelation> inserted = new ArrayList<>();
        when(relationMapper.insert(any(ScmSupplierSourceRelation.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        RelationVO vo = service.create(relRequest(5L, 7L, "SELF_MANUFACTURING", null, null,
                null, null, null, null, null), 99L);

        verify(relationMapper).expireCurrentById(eq(30L), any(LocalDateTime.class));
        assertEquals(1, inserted.size());
        assertEquals(3, inserted.get(0).getVersionNo());
        assertEquals(1, inserted.get(0).getIsCurrent());
        assertNotEquals(30L, inserted.get(0).getId());
        assertEquals(3, vo.versionNo());
    }

    @Test
    void createMapsDuplicateKeyToConflict()
    {
        when(relationMapper.insert(any(ScmSupplierSourceRelation.class)))
                .thenThrow(new DuplicateKeyException("uk_supplier_source_rel_current"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(relRequest(5L, 7L, "OTHER", null, null, null, null, null, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("生产来源关系版本或当前关系冲突，请刷新后重试", e.getMessage());
    }

    @Test
    void updateArchivesOldRowAndInsertsNextVersion()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 1);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);
        when(relationMapper.expireCurrentById(eq(30L), any(LocalDateTime.class))).thenReturn(1);
        List<ScmSupplierSourceRelation> inserted = new ArrayList<>();
        when(relationMapper.insert(any(ScmSupplierSourceRelation.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        RelationVO vo = service.update(30L, relRequest(null, null, null, null, null,
                null, "suspended", null, null, 1), 99L);

        verify(relationMapper).expireCurrentById(eq(30L), any(LocalDateTime.class));
        assertEquals(1, inserted.size());
        ScmSupplierSourceRelation saved = inserted.get(0);
        assertNotEquals(30L, saved.getId());
        assertEquals(5L, saved.getSupplierId());
        assertEquals(7L, saved.getSourceId());
        assertEquals("SELF_MANUFACTURING", saved.getRelationshipType());
        assertEquals("SUSPENDED", saved.getRelationshipStatus());
        assertEquals("VERIFIED", saved.getVerificationStatus());
        assertEquals(2, saved.getVersionNo());
        assertEquals(1, saved.getIsCurrent());
        assertNotNull(saved.getCreatedAt());
        assertEquals(2, vo.versionNo());
        assertEquals("SUSPENDED", vo.relationshipStatus());
    }

    @Test
    void updatePendingToActiveValidatesAndInsertsNewVersion()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "PENDING", "UNVERIFIED", 1, 1);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);
        when(relationMapper.expireCurrentById(eq(30L), any(LocalDateTime.class))).thenReturn(1);
        List<ScmSupplierSourceRelation> inserted = new ArrayList<>();
        when(relationMapper.insert(any(ScmSupplierSourceRelation.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        RelationVO vo = service.update(30L, relRequest(null, null, null, null, null,
                "verified", "active", null, null, 1), 99L);

        assertEquals("ACTIVE", inserted.get(0).getRelationshipStatus());
        assertEquals("VERIFIED", inserted.get(0).getVerificationStatus());
        assertEquals(2, inserted.get(0).getVersionNo());
        assertEquals(1, vo.isCurrent());
    }

    @Test
    void updateToTerminatedCreatesTerminalVersionAndArchivesOldRow()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 1);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);
        when(relationMapper.expireCurrentById(eq(30L), any(LocalDateTime.class))).thenReturn(1);
        List<ScmSupplierSourceRelation> inserted = new ArrayList<>();
        when(relationMapper.insert(any(ScmSupplierSourceRelation.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        RelationVO vo = service.update(30L, relRequest(null, null, null, null, null,
                null, "TERMINATED", null, null, 1), 99L);

        verify(relationMapper).expireCurrentById(eq(30L), any(LocalDateTime.class));
        ScmSupplierSourceRelation saved = inserted.get(0);
        assertEquals("TERMINATED", saved.getRelationshipStatus());
        assertEquals(1, saved.getIsCurrent());
        assertEquals(2, saved.getVersionNo());
        assertNotNull(saved.getExpireAt());
        assertEquals("TERMINATED", vo.relationshipStatus());
    }

    @Test
    void updateRejectsHistoricalRelationAndOwnershipChange()
    {
        ScmSupplierSourceRelation historical = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 0, 1);
        when(relationMapper.selectById(30L)).thenReturn(historical);

        ServiceException historicalError = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "SUSPENDED", null, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, historicalError.getCode());
        assertEquals("历史生产来源关系版本不允许修改", historicalError.getMessage());

        ScmSupplierSourceRelation current = relation(31L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 1);
        when(relationMapper.selectById(31L)).thenReturn(current);
        ServiceException ownership = assertThrows(ServiceException.class,
                () -> service.update(31L, relRequest(6L, null, null, null, null,
                        null, "SUSPENDED", null, null, 1), 99L));
        assertEquals("生产来源关系归属不可变更", ownership.getMessage());
        verify(relationMapper, never()).selectByIdForUpdate(any());
    }

    @Test
    void updateRejectsTerminalRelation()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "TERMINATED", "VERIFIED", 1, 2);
        when(relationMapper.selectById(30L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "TERMINATED", null, null, 2), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("已终止或失效的生产来源关系不允许修改", e.getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void updateRejectsMissingAndStaleVersion()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 2);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "SUSPENDED", null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());
        assertTrue(missing.getMessage().contains("请求缺少生产来源关系的版本号"));

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "SUSPENDED", null, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());
        assertEquals("生产来源关系已被他人修改，请刷新后重试", stale.getMessage());
    }

    @Test
    void updateRejectsInvalidStatusAndVerificationTransitions()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 1);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);

        ServiceException status = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "PENDING", null, null, 1), 99L));
        assertEquals("生产来源关系状态不允许从ACTIVE变更为PENDING", status.getMessage());

        ServiceException verification = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        "UNVERIFIED", null, null, null, 1), 99L));
        assertEquals("关系验证状态不允许从VERIFIED变更为UNVERIFIED", verification.getMessage());
        verify(relationMapper, never()).expireCurrentById(any(), any());
    }

    @Test
    void updateRejectsWhenSupplierOrSourceTerminatedUnlessTerminating()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 1);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);
        when(supplierMapper.selectByIdForUpdate(5L)).thenReturn(supplier(5L, "TERMINATED"));

        ServiceException supplierError = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "SUSPENDED", null, null, 1), 99L));
        assertEquals("供应商已终止合作，生产来源关系仅允许终止", supplierError.getMessage());

        when(supplierMapper.selectByIdForUpdate(5L)).thenReturn(supplier(5L, "ACTIVE"));
        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "TERMINATED"));
        ServiceException sourceError = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "SUSPENDED", null, null, 1), 99L));
        assertEquals("生产来源主体已终止合作，生产来源关系仅允许终止", sourceError.getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void updateActivationValidatesSourceAndAuthorizationProof()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "AUTHORIZED_DISTRIBUTION",
                "PENDING", "VERIFIED", 1, 1);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);
        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "SUSPENDED"));

        assertEquals("生产来源主体合作未生效，不能生效供应关系", assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, "AUTH-1", 88L,
                        null, "ACTIVE", null, null, 1), 99L)).getMessage());

        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "ACTIVE"));
        assertEquals("授权经销关系生效必须填写授权编号和授权文件", assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, "AUTH-1", null,
                        null, "ACTIVE", null, null, 1), 99L)).getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));
    }

    @Test
    void updateMapsConcurrentExpireFailureAndDuplicateKeyToConflict()
    {
        ScmSupplierSourceRelation existing = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 1);
        when(relationMapper.selectById(30L)).thenReturn(existing);
        when(relationMapper.selectByIdForUpdate(30L)).thenReturn(existing);
        when(relationMapper.expireCurrentById(eq(30L), any(LocalDateTime.class))).thenReturn(0);

        ServiceException expireFailed = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "SUSPENDED", null, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, expireFailed.getCode());
        assertEquals("生产来源关系已被他人修改，请刷新后重试", expireFailed.getMessage());
        verify(relationMapper, never()).insert(any(ScmSupplierSourceRelation.class));

        when(relationMapper.expireCurrentById(eq(30L), any(LocalDateTime.class))).thenReturn(1);
        when(relationMapper.insert(any(ScmSupplierSourceRelation.class)))
                .thenThrow(new DuplicateKeyException("uk_source_rel_version"));
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.update(30L, relRequest(null, null, null, null, null,
                        null, "SUSPENDED", null, null, 1), 99L));
        assertEquals("生产来源关系版本冲突，请刷新后重试", duplicate.getMessage());
    }

    @Test
    void listValidatesScopeAndFilters()
    {
        assertEquals("供应商ID或生产来源ID不能为空", assertThrows(ServiceException.class,
                () -> service.list(new RelationQuery())).getMessage());

        RelationQuery badType = new RelationQuery();
        badType.setSupplierId(5L);
        badType.setRelationshipType("BAD");
        assertEquals("合作关系类型取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.list(badType)).getMessage());

        RelationQuery badStatus = new RelationQuery();
        badStatus.setSourceId(7L);
        badStatus.setRelationshipStatus("BAD");
        assertEquals("关系状态取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.list(badStatus)).getMessage());

        RelationQuery badVerification = new RelationQuery();
        badVerification.setSourceId(7L);
        badVerification.setVerificationStatus("BAD");
        assertEquals("验证状态取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.list(badVerification)).getMessage());

        when(supplierMapper.selectById(404L)).thenReturn(null);
        RelationQuery missingSupplier = new RelationQuery();
        missingSupplier.setSupplierId(404L);
        ServiceException supplierNotFound = assertThrows(ServiceException.class, () -> service.list(missingSupplier));
        assertEquals(HttpStatus.NOT_FOUND, supplierNotFound.getCode());
        assertEquals("供应商不存在或已清理", supplierNotFound.getMessage());

        when(sourceMapper.selectById(404L)).thenReturn(null);
        RelationQuery missingSource = new RelationQuery();
        missingSource.setSourceId(404L);
        ServiceException sourceNotFound = assertThrows(ServiceException.class, () -> service.list(missingSource));
        assertEquals("生产来源主体不存在", sourceNotFound.getMessage());
        verify(relationMapper, never()).selectList(any());
    }

    @Test
    void listMapsCurrentAndHistoryRowsAndDetailHistoryValidateExistence()
    {
        when(supplierMapper.selectById(5L)).thenReturn(supplier(5L, "ACTIVE"));
        when(sourceMapper.selectById(7L)).thenReturn(source(7L, "VERIFIED", "ACTIVE"));
        ScmSupplierSourceRelation current = relation(30L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 1, 2);
        ScmSupplierSourceRelation history = relation(29L, 5L, 7L, "SELF_MANUFACTURING",
                "ACTIVE", "VERIFIED", 0, 1);
        when(relationMapper.selectList(any())).thenReturn(List.of(current, history));
        RelationQuery query = new RelationQuery();
        query.setSupplierId(5L);
        query.setSourceId(7L);
        query.setIncludeHistory(true);

        List<RelationVO> rows = service.list(query);
        assertEquals(2, rows.size());
        assertEquals(2, rows.get(0).versionNo());
        assertEquals(0, rows.get(1).isCurrent());

        when(relationMapper.selectById(30L)).thenReturn(current);
        assertEquals(30L, service.detail(30L).id());
        assertEquals(2, service.listHistory(30L).size());

        when(relationMapper.selectById(404L)).thenReturn(null);
        ServiceException notFound = assertThrows(ServiceException.class, () -> service.detail(404L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
        assertEquals("生产来源关系不存在", notFound.getMessage());
        assertThrows(ServiceException.class, () -> service.listHistory(404L));
    }

    @Test
    void listCurrentDefaultsToCurrentOnlyAndHistoryCanBeEmpty()
    {
        when(sourceMapper.selectById(7L)).thenReturn(source(7L, "VERIFIED", "ACTIVE"));
        when(relationMapper.selectList(any())).thenReturn(List.of());
        RelationQuery query = new RelationQuery();
        query.setSourceId(7L);
        query.setRelationshipType("self_manufacturing");
        query.setRelationshipStatus("active");
        query.setVerificationStatus("verified");
        query.setIncludeHistory(false);

        assertTrue(service.list(query).isEmpty());
        verify(relationMapper).selectList(any());
    }

    private static RelationSaveRequest relRequest(Long supplierId, Long sourceId, String type,
            String authNo, Long authFileId, String verificationStatus, String relationshipStatus,
            LocalDateTime effectiveAt, LocalDateTime expireAt, Integer versionNo)
    {
        return new RelationSaveRequest(supplierId, sourceId, type, authNo, authFileId,
                verificationStatus, relationshipStatus, effectiveAt, expireAt, versionNo);
    }

    private static ScmSupplier supplier(Long id, String cooperationStatus)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setSupplierCode("SCM-SP-202612-000001");
        supplier.setSupplierName("供应商");
        supplier.setCooperationStatus(cooperationStatus);
        supplier.setDeleted(0);
        return supplier;
    }

    private static ScmSupplierSource source(Long id, String verificationStatus, String cooperationStatus)
    {
        ScmSupplierSource source = new ScmSupplierSource();
        source.setId(id);
        source.setSourceCode("SCM-SRC-202612-000001");
        source.setSourceName("生产来源");
        source.setSourceType("THIRD_PARTY_MANUFACTURER");
        source.setVerificationStatus(verificationStatus);
        source.setCooperationStatus(cooperationStatus);
        source.setVersion(1);
        return source;
    }

    private static ScmSupplierSourceRelation relation(Long id, Long supplierId, Long sourceId,
            String type, String status, String verificationStatus, int isCurrent, int versionNo)
    {
        ScmSupplierSourceRelation relation = new ScmSupplierSourceRelation();
        relation.setId(id);
        relation.setSupplierId(supplierId);
        relation.setSourceId(sourceId);
        relation.setRelationshipType(type);
        relation.setVerificationStatus(verificationStatus);
        relation.setRelationshipStatus(status);
        relation.setEffectiveAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        relation.setExpireAt(isCurrent == 1 ? null : LocalDateTime.of(2026, 12, 21, 10, 0));
        relation.setIsCurrent(isCurrent);
        relation.setVersionNo(versionNo);
        relation.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return relation;
    }
}
