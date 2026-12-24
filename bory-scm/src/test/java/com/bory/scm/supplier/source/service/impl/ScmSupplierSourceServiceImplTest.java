package com.bory.scm.supplier.source.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.SupplierRegistrationCipher;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceVersion;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceVersionMapper;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SourceVO;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SourceVersionVO;

class ScmSupplierSourceServiceImplTest
{
    private ScmSupplierSourceMapper sourceMapper;
    private ScmSupplierSourceVersionMapper versionMapper;
    private ScmNumberService numberService;
    private SupplierRegistrationCipher registrationCipher;
    private ScmSupplierSourceServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSource.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSourceVersion.class);
        sourceMapper = mock(ScmSupplierSourceMapper.class);
        versionMapper = mock(ScmSupplierSourceVersionMapper.class);
        numberService = mock(ScmNumberService.class);
        registrationCipher = mock(SupplierRegistrationCipher.class);
        when(numberService.next(eq("SCM_SUPPLIER_SOURCE"), anyLong())).thenReturn("SCM-SRC-202612-000001");
        when(registrationCipher.encrypt("91310000X")).thenReturn("ENC");
        when(registrationCipher.hash("91310000X")).thenReturn("HASH");
        service = new ScmSupplierSourceServiceImpl(sourceMapper, versionMapper, numberService, registrationCipher);
    }

    @Test
    void createSourceGeneratesNumberEncryptsRegistrationAndWritesInitialSnapshot()
    {
        List<ScmSupplierSource> inserted = new ArrayList<>();
        when(sourceMapper.insert(any(ScmSupplierSource.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        SourceVO vo = service.create(request(" 昆山制造基地 ", "third_party_manufacturer", "cn",
                "91310000X", "张三", "江苏省昆山市", null, null, null, null), 99L);

        assertEquals(1, inserted.size());
        ScmSupplierSource saved = inserted.get(0);
        assertNotNull(saved.getId());
        assertEquals("SCM-SRC-202612-000001", saved.getSourceCode());
        assertEquals("昆山制造基地", saved.getSourceName());
        assertEquals("THIRD_PARTY_MANUFACTURER", saved.getSourceType());
        assertEquals("CN", saved.getRegistrationCountryCode());
        assertEquals("ENC", saved.getRegistrationNoEncrypted());
        assertEquals("HASH", saved.getRegistrationNoHash());
        assertEquals("UNVERIFIED", saved.getVerificationStatus());
        assertEquals("PENDING", saved.getCooperationStatus());
        assertEquals(1, saved.getVersion());
        assertNotNull(saved.getCurrentVersionId());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(numberService).next("SCM_SUPPLIER_SOURCE", saved.getId());
        verify(registrationCipher).encrypt("91310000X");
        verify(registrationCipher).hash("91310000X");

        assertTrue(vo.hasRegistrationNo());
        assertEquals("SCM-SRC-202612-000001", vo.sourceCode());
        assertEquals(1, vo.version());

        ArgumentCaptor<ScmSupplierSourceVersion> captor = ArgumentCaptor.forClass(ScmSupplierSourceVersion.class);
        verify(versionMapper).insert(captor.capture());
        ScmSupplierSourceVersion version = captor.getValue();
        assertEquals(saved.getCurrentVersionId(), version.getId());
        assertEquals(saved.getId(), version.getSourceId());
        assertEquals(1, version.getVersionNo());
        assertEquals(1, version.getSnapshotSchemaVersion());
        assertEquals("新增生产来源主体", version.getChangeReason());
        assertTrue(version.getSourceSnapshot().contains("\"sourceName\":\"昆山制造基地\""));
        assertTrue(version.getSourceSnapshot().contains("\"hasRegistrationNo\":true"));
        assertFalse(version.getSourceSnapshot().contains("91310000X"));
        assertFalse(version.getSourceSnapshot().contains("ENC"));
        assertTrue(version.getSnapshotDigest().matches("[0-9a-f]{64}"));
    }

    @Test
    void createDraftSourceWithoutRegistrationSucceeds()
    {
        SourceVO vo = service.create(request("上海基地", "AUTHORIZED_MANUFACTURER", null, null,
                null, null, null, null, null, null), 99L);

        assertFalse(vo.hasRegistrationNo());
        assertEquals("UNVERIFIED", vo.verificationStatus());
        assertEquals("PENDING", vo.cooperationStatus());
        verify(registrationCipher, never()).encrypt(any());
        verify(registrationCipher, never()).hash(any());
    }

    @Test
    void createRejectsCountryWithoutRegistrationNo()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", "CN", null, null, null, null, null, null, null), 99L));

        assertEquals("填写注册国家/地区时必须同时填写注册编号", e.getMessage());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
        verify(numberService, never()).next(any(), anyLong());
    }

    @Test
    void createRejectsRegistrationNoWithoutCountry()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", null, "91310000X", null, null, null, null, null, null), 99L));

        assertEquals("填写注册编号时必须同时填写注册国家/地区", e.getMessage());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
        verify(registrationCipher, never()).encrypt(any());
    }

    @Test
    void createRejectsCountryCodeNotTwoChars()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", "CHN", "91310000X", null, null, null, null, null, null), 99L));

        assertEquals("注册国家/地区代码必须为2位", e.getMessage());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
    }

    @Test
    void createRejectsDuplicateRegistration()
    {
        when(sourceMapper.selectCount(any())).thenReturn(1L);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("重复基地", "OTHER", "CN", "91310000X", null, null, null, null, null, null), 99L));

        assertEquals("该注册编号已存在对应生产来源主体，请勿重复建档", e.getMessage());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
    }

    @Test
    void createRejectsInvalidSourceType()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "BAD", null, null, null, null, null, null, null, null), 99L));

        assertEquals("生产来源类型取值不合法：BAD", e.getMessage());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
    }

    @Test
    void createRejectsBlankSourceName()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("  ", "OTHER", null, null, null, null, null, null, null, null), 99L));

        assertEquals("生产来源主体名称不能为空", e.getMessage());
    }

    @Test
    void createRejectsInvalidCreateCooperationStatus()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", null, null, null, null, null, "SUSPENDED", null, null), 99L));

        assertEquals("新建生产来源主体合作状态只能是待合作或生效", e.getMessage());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
    }

    @Test
    void createActiveSourceRequiresVerifiedStatusAndCompleteRegistration()
    {
        ServiceException notVerified = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", "CN", "91310000X", null, null, "UNVERIFIED",
                        "ACTIVE", null, null), 99L));
        assertEquals("生产来源主体启用前必须完成验证", notVerified.getMessage());

        ServiceException incomplete = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", null, null, null, null, "VERIFIED",
                        "ACTIVE", null, null), 99L));
        assertEquals("启用生产来源主体必须填写注册国家/地区和注册编号", incomplete.getMessage());
        verify(numberService, never()).next(any(), anyLong());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
    }

    @Test
    void createActiveSourceSucceedsWhenVerifiedAndRegistrationProvided()
    {
        SourceVO vo = service.create(request("基地", "OTHER", "CN", "91310000X", null, null,
                "verified", "active", null, null), 99L);

        assertEquals("ACTIVE", vo.cooperationStatus());
        assertEquals("VERIFIED", vo.verificationStatus());
        assertTrue(vo.hasRegistrationNo());
    }

    @Test
    void createRejectsMissingOperator()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", null, null, null, null, null, null, null, null), null));

        assertEquals("操作人不能为空", e.getMessage());
        verify(sourceMapper, never()).insert(any(ScmSupplierSource.class));
    }

    @Test
    void createMapsDuplicateKeyToConflict()
    {
        when(sourceMapper.insert(any(ScmSupplierSource.class)))
                .thenThrow(new DuplicateKeyException("uk_source_code"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("基地", "OTHER", "CN", "91310000X", null, null,
                        null, null, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("生产来源主体编码或注册编号冲突，请刷新后重试", e.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSourceVersion.class));
    }

    @Test
    void updateSourceIncrementsVersionAndRecordsSnapshot()
    {
        ScmSupplierSource existing = source(10L, "PENDING", "UNVERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(sourceMapper.updateById(any(ScmSupplierSource.class))).thenReturn(1);
        Long oldVersionId = existing.getCurrentVersionId();

        SourceVO vo = service.update(10L, request(" 苏州基地 ", "AUTHORIZED_MANUFACTURER", "cn",
                null, "李四", "苏州工业园区", "verified", "active", 1, "审核通过"), 99L);

        assertEquals("苏州基地", existing.getSourceName());
        assertEquals("AUTHORIZED_MANUFACTURER", existing.getSourceType());
        assertEquals("VERIFIED", existing.getVerificationStatus());
        assertEquals("ACTIVE", existing.getCooperationStatus());
        assertEquals("李四", existing.getLegalRepresentative());
        assertEquals(2, existing.getVersion());
        assertNotNull(existing.getCurrentVersionId());
        assertNotEquals(oldVersionId, existing.getCurrentVersionId());
        assertNotNull(existing.getUpdatedAt());
        assertEquals("HASH", existing.getRegistrationNoHash());
        assertEquals("ENC", existing.getRegistrationNoEncrypted());
        verify(registrationCipher, never()).encrypt(any());
        assertEquals(2, vo.version());

        ArgumentCaptor<ScmSupplierSourceVersion> captor = ArgumentCaptor.forClass(ScmSupplierSourceVersion.class);
        verify(versionMapper).insert(captor.capture());
        ScmSupplierSourceVersion version = captor.getValue();
        assertEquals(existing.getCurrentVersionId(), version.getId());
        assertEquals(2, version.getVersionNo());
        assertEquals("审核通过", version.getChangeReason());
        assertTrue(version.getSourceSnapshot().contains("\"version\":2"));
        assertTrue(version.getSourceSnapshot().contains("\"cooperationStatus\":\"ACTIVE\""));
        assertTrue(version.getSourceSnapshot().contains("\"hasRegistrationNo\":true"));
    }

    @Test
    void updateClearsRegistrationWhenBlankNumberProvided()
    {
        ScmSupplierSource existing = source(10L, "PENDING", "UNVERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(sourceMapper.updateById(any(ScmSupplierSource.class))).thenReturn(1);

        SourceVO vo = service.update(10L, request("基地", "OTHER", null, "   ", null, null,
                null, null, 1, null), 99L);

        assertFalse(vo.hasRegistrationNo());
        assertNull(existing.getRegistrationCountryCode());
        assertNull(existing.getRegistrationNoHash());
        assertNull(existing.getRegistrationNoEncrypted());
        verify(registrationCipher, never()).encrypt(any());
    }

    @Test
    void updateRecalculatesRegistrationWhenNumberChanged()
    {
        ScmSupplierSource existing = source(10L, "PENDING", "UNVERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(sourceMapper.updateById(any(ScmSupplierSource.class))).thenReturn(1);
        when(registrationCipher.encrypt("NEW-NO")).thenReturn("NEW-ENC");
        when(registrationCipher.hash("NEW-NO")).thenReturn("NEW-HASH");

        service.update(10L, request("基地", "OTHER", "US", "NEW-NO", null, null,
                null, null, 1, null), 99L);

        assertEquals("US", existing.getRegistrationCountryCode());
        assertEquals("NEW-ENC", existing.getRegistrationNoEncrypted());
        assertEquals("NEW-HASH", existing.getRegistrationNoHash());
        verify(registrationCipher).encrypt("NEW-NO");
        verify(registrationCipher).hash("NEW-NO");
    }

    @Test
    void updateRejectsDuplicateRegistration()
    {
        ScmSupplierSource existing = source(10L, "PENDING", "UNVERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(sourceMapper.selectCount(any())).thenReturn(1L);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", "CN", "NEW-NO", null, null,
                        null, null, 1, null), 99L));

        assertEquals("该注册编号已存在对应生产来源主体，请勿重复建档", e.getMessage());
        verify(sourceMapper, never()).updateById(any(ScmSupplierSource.class));
    }

    @Test
    void updateRejectsTerminatedSource()
    {
        ScmSupplierSource existing = source(10L, "TERMINATED", "VERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", null, null, null, null,
                        null, null, 1, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("已终止的生产来源主体不允许修改", e.getMessage());
        verify(sourceMapper, never()).updateById(any(ScmSupplierSource.class));
    }

    @Test
    void updateRejectsMissingAndStaleVersion()
    {
        ScmSupplierSource existing = source(10L, "PENDING", "UNVERIFIED", 2, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", null, null, null, null,
                        null, null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());
        assertTrue(missing.getMessage().contains("请求缺少生产来源主体的版本号"));

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", null, null, null, null,
                        null, null, 1, null), 99L));
        assertEquals("生产来源主体已被他人修改，请刷新后重试", stale.getMessage());
        verify(sourceMapper, never()).updateById(any(ScmSupplierSource.class));
    }

    @Test
    void updateRejectsInvalidStatusTransitions()
    {
        ScmSupplierSource existing = source(10L, "ACTIVE", "VERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException status = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", "CN", null, null, null,
                        null, "PENDING", 1, null), 99L));
        assertEquals("生产来源主体合作状态不允许从ACTIVE变更为PENDING", status.getMessage());

        ServiceException verification = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", "CN", null, null, null,
                        "UNVERIFIED", null, 1, null), 99L));
        assertEquals("生产来源主体验证状态不允许从VERIFIED变更为UNVERIFIED", verification.getMessage());
        verify(sourceMapper, never()).updateById(any(ScmSupplierSource.class));
    }

    @Test
    void updateActiveSourceRequiresVerifiedStatusAndRegistration()
    {
        ScmSupplierSource existing = source(10L, "PENDING", "UNVERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", "CN", null, null, null,
                        null, "ACTIVE", 1, null), 99L));

        assertEquals("生产来源主体启用前必须完成验证", e.getMessage());
        verify(sourceMapper, never()).updateById(any(ScmSupplierSource.class));
    }

    @Test
    void updateMapsZeroRowsAndDuplicateKeyToConflict()
    {
        ScmSupplierSource existing = source(10L, "PENDING", "UNVERIFIED", 1, true);
        when(sourceMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(sourceMapper.updateById(any(ScmSupplierSource.class))).thenReturn(0);

        ServiceException zero = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", "CN", null, null, null,
                        null, null, 1, null), 99L));
        assertEquals("生产来源主体已被他人修改或删除，请刷新后重试", zero.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSourceVersion.class));

        when(sourceMapper.updateById(any(ScmSupplierSource.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException dup = assertThrows(ServiceException.class,
                () -> service.update(10L, request("基地", "OTHER", "CN", null, null, null,
                        null, null, 1, null), 99L));
        assertEquals(HttpStatus.CONFLICT, dup.getCode());
        assertEquals("生产来源主体编码或注册编号冲突，请刷新后重试", dup.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSourceVersion.class));
    }

    @Test
    void pageValidatesFilters()
    {
        ScmSupplierSourceDtos.Query illegalType = new ScmSupplierSourceDtos.Query();
        illegalType.setSourceType("BAD");
        assertEquals("生产来源类型取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), illegalType)).getMessage());

        ScmSupplierSourceDtos.Query illegalVerification = new ScmSupplierSourceDtos.Query();
        illegalVerification.setVerificationStatus("BAD");
        assertEquals("验证状态取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), illegalVerification)).getMessage());

        ScmSupplierSourceDtos.Query illegalCooperation = new ScmSupplierSourceDtos.Query();
        illegalCooperation.setCooperationStatus("BAD");
        assertEquals("合作状态取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), illegalCooperation)).getMessage());
        verify(sourceMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageMapsSources()
    {
        ScmSupplierSource source = source(10L, "ACTIVE", "VERIFIED", 2, true);
        Page<ScmSupplierSource> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(source));
        when(sourceMapper.selectPage(any(), any())).thenReturn(result);
        ScmSupplierSourceDtos.Query query = new ScmSupplierSourceDtos.Query();
        query.setKeyword(" 昆山 ");
        query.setSourceType("third_party_manufacturer");
        query.setVerificationStatus("verified");
        query.setCooperationStatus("active");

        var page = service.page(new Page<>(1, 10), query);

        assertEquals(1, page.getTotal());
        assertEquals(10L, page.getRecords().get(0).id());
        assertTrue(page.getRecords().get(0).hasRegistrationNo());
    }

    @Test
    void detailAndVersionsRequireExistingSource()
    {
        when(sourceMapper.selectById(404L)).thenReturn(null);
        ServiceException notFound = assertThrows(ServiceException.class, () -> service.detail(404L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
        assertEquals("生产来源主体不存在", notFound.getMessage());
        assertThrows(ServiceException.class, () -> service.listVersions(404L));

        when(sourceMapper.selectById(10L)).thenReturn(source(10L, "ACTIVE", "VERIFIED", 2, true));
        when(versionMapper.selectList(any())).thenReturn(List.of(
                version(301L, 10L, 2, "修改"), version(300L, 10L, 1, "新增")));

        assertEquals(10L, service.detail(10L).id());
        List<SourceVersionVO> versions = service.listVersions(10L);
        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).versionNo());
        assertEquals(1, versions.get(1).versionNo());
    }

    private static ScmSupplierSourceDtos.SaveRequest request(String sourceName, String sourceType,
            String country, String registrationNo, String legalRep, String address,
            String verificationStatus, String cooperationStatus, Integer version, String changeReason)
    {
        return new ScmSupplierSourceDtos.SaveRequest(sourceName, sourceType, country, registrationNo,
                legalRep, address, verificationStatus, cooperationStatus, version, changeReason);
    }

    private static ScmSupplierSource source(Long id, String cooperationStatus, String verificationStatus,
            int version, boolean withRegistration)
    {
        ScmSupplierSource source = new ScmSupplierSource();
        source.setId(id);
        source.setSourceCode("SCM-SRC-202612-000001");
        source.setSourceName("旧基地");
        source.setSourceType("THIRD_PARTY_MANUFACTURER");
        source.setRegistrationCountryCode(withRegistration ? "CN" : null);
        source.setRegistrationNoEncrypted(withRegistration ? "ENC" : null);
        source.setRegistrationNoHash(withRegistration ? "HASH" : null);
        source.setLegalRepresentative("张三");
        source.setRegisteredAddress("旧地址");
        source.setVerificationStatus(verificationStatus);
        source.setCooperationStatus(cooperationStatus);
        source.setVersion(version);
        source.setCurrentVersionId(100L + version);
        source.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        source.setUpdatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return source;
    }

    private static ScmSupplierSourceVersion version(Long id, Long sourceId, int versionNo, String reason)
    {
        ScmSupplierSourceVersion version = new ScmSupplierSourceVersion();
        version.setId(id);
        version.setSourceId(sourceId);
        version.setVersionNo(versionNo);
        version.setChangeReason(reason);
        version.setSourceSnapshot("{\"source\":{}}");
        version.setSnapshotSchemaVersion(1);
        version.setSnapshotDigest("a".repeat(64));
        version.setEffectiveAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        version.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return version;
    }
}
