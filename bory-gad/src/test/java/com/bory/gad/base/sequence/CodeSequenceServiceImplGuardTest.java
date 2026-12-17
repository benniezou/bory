package com.bory.gad.base.sequence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.sequence.constants.CodeSequenceConstants;
import com.bory.gad.base.sequence.domain.GadCodeSequence;
import com.bory.gad.base.sequence.dto.CodeSequenceCreateRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceNextRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceQuery;
import com.bory.gad.base.sequence.dto.CodeSequenceUpdateRequest;
import com.bory.gad.base.sequence.mapper.GadCodeSequenceMapper;
import com.bory.gad.base.sequence.service.impl.CodeSequenceServiceImpl;
import com.bory.gad.base.sequence.service.impl.CodeSequenceTxService;
import com.bory.gad.base.sequence.vo.CodeSequenceNextVO;
import com.bory.gad.base.sequence.vo.CodeSequenceVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 编码流水服务编排：范围与公司守卫、字段校验与默认值、CAS 版本校验、
 * 生成编码拼接规则（前缀 + 十进制当前值，不补零不回收）、分页归一与缺失拒绝。
 */
class CodeSequenceServiceImplGuardTest extends BaseGuardTestBase {

    private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 17, 10, 0, 0);

    private CodeSequenceTxService txService;

    private GadCodeSequenceMapper sequenceMapper;

    private CompanyScopeResolver companyScopeResolver;

    private CodeSequenceServiceImpl service;

    @BeforeAll
    static void initTables() {
        CodeSequenceTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(CodeSequenceTxService.class);
        sequenceMapper = mock(GadCodeSequenceMapper.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CodeSequenceServiceImpl(txService, sequenceMapper, companyScopeResolver);
    }

    private CodeSequenceCreateRequest createRequest() {
        CodeSequenceCreateRequest request = new CodeSequenceCreateRequest();
        request.setSequenceKey("INV");
        request.setCodePrefix("INV-");
        return request;
    }

    private GadCodeSequence sequenceRow(long id, int versionNo) {
        GadCodeSequence row = new GadCodeSequence();
        row.setId(id);
        row.setSequenceKey("INV");
        row.setSequenceScope(CodeSequenceConstants.SCOPE_COMPANY);
        row.setCompanyId(3L);
        row.setCodePrefix("INV-");
        row.setCurrentValue(25L);
        row.setStepValue(1);
        row.setVersionNo(versionNo);
        row.setCreatedBy(5L);
        row.setCreatedAt(BASE_TIME);
        row.setUpdatedBy(5L);
        row.setUpdatedAt(BASE_TIME);
        return row;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_rejectsNullRequestAndMissingKey() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        CodeSequenceCreateRequest blank = createRequest();
        blank.setSequenceKey("   ");
        ServiceException exBlank = assertThrows(ServiceException.class, () -> service.create(blank));
        assertTrue(exBlank.getMessage().contains("流水类型编码不能为空"));

        CodeSequenceCreateRequest tooLong = createRequest();
        tooLong.setSequenceKey("K".repeat(81));
        ServiceException exLong = assertThrows(ServiceException.class, () -> service.create(tooLong));
        assertTrue(exLong.getMessage().contains("流水类型编码超长"));

        verifyNoInteractions(txService);
    }

    @Test
    void create_rejectsUnknownScope() {
        CodeSequenceCreateRequest request = createRequest();
        request.setSequenceScope("REGION");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request));

        assertTrue(ex.getMessage().contains("流水范围不正确"));
        verifyNoInteractions(txService);
    }

    @Test
    void create_rejectsGlobalScopeWithCompanyId() {
        CodeSequenceCreateRequest implicitGlobal = createRequest();
        implicitGlobal.setCompanyId(1L);
        ServiceException ex1 = assertThrows(ServiceException.class,
                () -> service.create(implicitGlobal));
        assertTrue(ex1.getMessage().contains("集团级流水不能指定公司ID"));

        CodeSequenceCreateRequest explicitGlobal = createRequest();
        explicitGlobal.setSequenceScope(" global ");
        explicitGlobal.setCompanyId(1L);
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.create(explicitGlobal));
        assertTrue(ex2.getMessage().contains("集团级流水不能指定公司ID"));

        verifyNoInteractions(companyScopeResolver);
        verifyNoInteractions(txService);
    }

    @Test
    void create_companyScopeRequiresCompanyId() {
        CodeSequenceCreateRequest missing = createRequest();
        missing.setSequenceScope("COMPANY");
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.create(missing));
        assertTrue(exMissing.getMessage().contains("公司ID不能为空"));

        CodeSequenceCreateRequest zero = createRequest();
        zero.setSequenceScope("COMPANY");
        zero.setCompanyId(0L);
        ServiceException exZero = assertThrows(ServiceException.class, () -> service.create(zero));
        assertTrue(exZero.getMessage().contains("公司ID不能为空"));

        verifyNoInteractions(companyScopeResolver);
        verifyNoInteractions(txService);
    }

    @Test
    void create_companyScopeCallsAssertWritableAndPersistsCompanyId() {
        CodeSequenceCreateRequest request = createRequest();
        request.setSequenceKey("  ORD  ");
        request.setSequenceScope("company");
        request.setCompanyId(3L);
        request.setCodePrefix("  C-  ");
        request.setStepValue(5);
        request.setCurrentValue(10L);
        when(txService.create(any(GadCodeSequence.class))).thenReturn(900L);

        CodeSequenceVO vo = service.create(request);

        verify(companyScopeResolver).assertWritable(2L, 3L);
        ArgumentCaptor<GadCodeSequence> rowCaptor = ArgumentCaptor.forClass(GadCodeSequence.class);
        verify(txService).create(rowCaptor.capture());
        GadCodeSequence row = rowCaptor.getValue();
        assertEquals("ORD", row.getSequenceKey());
        assertEquals(CodeSequenceConstants.SCOPE_COMPANY, row.getSequenceScope());
        assertEquals(3L, row.getCompanyId());
        assertEquals("C-", row.getCodePrefix());
        assertEquals(5, row.getStepValue());
        assertEquals(10L, row.getCurrentValue());
        assertEquals(0, row.getVersionNo());
        assertEquals(2L, row.getCreatedBy());
        assertEquals(2L, row.getUpdatedBy());
        assertNotNull(row.getCreatedAt());
        assertNotNull(row.getUpdatedAt());

        assertEquals("900", vo.getId());
        assertEquals("ORD", vo.getSequenceKey());
        assertEquals(CodeSequenceConstants.SCOPE_COMPANY, vo.getSequenceScope());
        assertEquals("3", vo.getCompanyId());
        assertEquals("C-", vo.getCodePrefix());
        assertEquals(10L, vo.getCurrentValue());
        assertEquals(5, vo.getStepValue());
        assertEquals(0, vo.getVersionNo());
        assertEquals("2", vo.getCreatedBy());
        assertEquals("2", vo.getUpdatedBy());
        assertNotNull(vo.getCreatedAt());
        assertNotNull(vo.getUpdatedAt());
    }

    @Test
    void create_globalDefaultsStepCurrentAndVersion() {
        CodeSequenceCreateRequest request = createRequest();
        request.setSequenceKey("  INV  ");
        request.setSequenceScope(" global ");
        request.setCodePrefix("  INV-  ");
        when(txService.create(any(GadCodeSequence.class))).thenReturn(901L);

        CodeSequenceVO vo = service.create(request);

        ArgumentCaptor<GadCodeSequence> rowCaptor = ArgumentCaptor.forClass(GadCodeSequence.class);
        verify(txService).create(rowCaptor.capture());
        GadCodeSequence row = rowCaptor.getValue();
        assertEquals("INV", row.getSequenceKey());
        assertEquals(CodeSequenceConstants.SCOPE_GLOBAL, row.getSequenceScope());
        assertNull(row.getCompanyId());
        assertEquals("INV-", row.getCodePrefix());
        assertEquals(1, row.getStepValue());
        assertEquals(0L, row.getCurrentValue());
        assertEquals(0, row.getVersionNo());
        assertEquals(2L, row.getCreatedBy());
        assertEquals(2L, row.getUpdatedBy());
        verifyNoInteractions(companyScopeResolver);

        assertEquals("901", vo.getId());
        assertNull(vo.getCompanyId());
        assertEquals(CodeSequenceConstants.SCOPE_GLOBAL, vo.getSequenceScope());
        assertEquals("INV-", vo.getCodePrefix());
        assertEquals(0L, vo.getCurrentValue());
        assertEquals(1, vo.getStepValue());
        assertEquals(0, vo.getVersionNo());
    }

    @Test
    void create_rejectsBlankPrefixAndInvalidStepAndNegativeCurrent() {
        CodeSequenceCreateRequest blankPrefix = createRequest();
        blankPrefix.setCodePrefix("  ");
        ServiceException exPrefix = assertThrows(ServiceException.class,
                () -> service.create(blankPrefix));
        assertTrue(exPrefix.getMessage().contains("编码前缀不能为空"));

        CodeSequenceCreateRequest longPrefix = createRequest();
        longPrefix.setCodePrefix("P".repeat(41));
        ServiceException exLong = assertThrows(ServiceException.class, () -> service.create(longPrefix));
        assertTrue(exLong.getMessage().contains("编码前缀超长"));

        CodeSequenceCreateRequest zeroStep = createRequest();
        zeroStep.setStepValue(0);
        ServiceException exStep = assertThrows(ServiceException.class, () -> service.create(zeroStep));
        assertTrue(exStep.getMessage().contains("递增步长必须大于 0"));

        CodeSequenceCreateRequest negativeCurrent = createRequest();
        negativeCurrent.setCurrentValue(-1L);
        ServiceException exCurrent = assertThrows(ServiceException.class,
                () -> service.create(negativeCurrent));
        assertTrue(exCurrent.getMessage().contains("当前流水值不能为负数"));

        verifyNoInteractions(txService);
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(txService.create(any(GadCodeSequence.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest()));

        assertTrue(ex.getMessage().contains("编码流水已存在"));
        assertTrue(ex.getMessage().contains("sequenceKey=INV"));
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsMissingIdOrRequestAndMissingRecord() {
        CodeSequenceUpdateRequest request = new CodeSequenceUpdateRequest();
        request.setCodePrefix("INV-");
        request.setStepValue(1);
        request.setVersionNo(2);

        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(null, request));
        assertTrue(exId.getMessage().contains("缺少编码流水ID"));

        ServiceException exReq = assertThrows(ServiceException.class, () -> service.update(100L, null));
        assertTrue(exReq.getMessage().contains("请求体不能为空"));

        when(sequenceMapper.selectById(100L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.update(100L, request));
        assertTrue(exMissing.getMessage().contains("编码流水不存在"));

        verifyNoInteractions(txService);
    }

    @Test
    void update_requiresVersionAndRejectsStaleVersion() {
        when(sequenceMapper.selectById(100L)).thenReturn(sequenceRow(100L, 2));
        CodeSequenceUpdateRequest noVersion = new CodeSequenceUpdateRequest();
        noVersion.setCodePrefix("NEW-");
        noVersion.setStepValue(1);

        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.update(100L, noVersion));
        assertTrue(exMissing.getMessage().contains("请求缺少编码流水的版本号，请刷新页面后重试"));

        CodeSequenceUpdateRequest stale = new CodeSequenceUpdateRequest();
        stale.setCodePrefix("NEW-");
        stale.setStepValue(1);
        stale.setVersionNo(1);
        ServiceException exStale = assertThrows(ServiceException.class,
                () -> service.update(100L, stale));
        assertTrue(exStale.getMessage().contains("编码流水已被修改，请刷新后重试"));

        verifyNoInteractions(txService);
    }

    @Test
    void update_rejectsInvalidPrefixAndStep() {
        when(sequenceMapper.selectById(100L)).thenReturn(sequenceRow(100L, 2));

        CodeSequenceUpdateRequest blankPrefix = new CodeSequenceUpdateRequest();
        blankPrefix.setCodePrefix("  ");
        blankPrefix.setStepValue(1);
        blankPrefix.setVersionNo(2);
        ServiceException exPrefix = assertThrows(ServiceException.class,
                () -> service.update(100L, blankPrefix));
        assertTrue(exPrefix.getMessage().contains("编码前缀不能为空"));

        CodeSequenceUpdateRequest longPrefix = new CodeSequenceUpdateRequest();
        longPrefix.setCodePrefix("P".repeat(41));
        longPrefix.setStepValue(1);
        longPrefix.setVersionNo(2);
        ServiceException exLong = assertThrows(ServiceException.class,
                () -> service.update(100L, longPrefix));
        assertTrue(exLong.getMessage().contains("编码前缀超长"));

        CodeSequenceUpdateRequest nullStep = new CodeSequenceUpdateRequest();
        nullStep.setCodePrefix("NEW-");
        nullStep.setVersionNo(2);
        ServiceException exNullStep = assertThrows(ServiceException.class,
                () -> service.update(100L, nullStep));
        assertTrue(exNullStep.getMessage().contains("递增步长必须大于 0"));

        CodeSequenceUpdateRequest zeroStep = new CodeSequenceUpdateRequest();
        zeroStep.setCodePrefix("NEW-");
        zeroStep.setStepValue(0);
        zeroStep.setVersionNo(2);
        ServiceException exZeroStep = assertThrows(ServiceException.class,
                () -> service.update(100L, zeroStep));
        assertTrue(exZeroStep.getMessage().contains("递增步长必须大于 0"));

        verifyNoInteractions(txService);
    }

    @Test
    void update_successIncrementsVersionAndKeepsImmutableFields() {
        when(sequenceMapper.selectById(100L)).thenReturn(sequenceRow(100L, 2));
        CodeSequenceUpdateRequest request = new CodeSequenceUpdateRequest();
        request.setCodePrefix("  NEW-  ");
        request.setStepValue(5);
        request.setVersionNo(2);

        CodeSequenceVO vo = service.update(100L, request);

        ArgumentCaptor<GadCodeSequence> currentCaptor = ArgumentCaptor.forClass(GadCodeSequence.class);
        ArgumentCaptor<GadCodeSequence> patchCaptor = ArgumentCaptor.forClass(GadCodeSequence.class);
        verify(txService).update(currentCaptor.capture(), patchCaptor.capture());
        assertEquals(100L, currentCaptor.getValue().getId());
        GadCodeSequence patch = patchCaptor.getValue();
        assertEquals("NEW-", patch.getCodePrefix());
        assertEquals(5, patch.getStepValue());
        assertEquals(3, patch.getVersionNo());
        assertEquals(2L, patch.getUpdatedBy());
        assertNotNull(patch.getUpdatedAt());

        assertEquals("100", vo.getId());
        assertEquals("INV", vo.getSequenceKey());
        assertEquals(CodeSequenceConstants.SCOPE_COMPANY, vo.getSequenceScope());
        assertEquals("3", vo.getCompanyId());
        assertEquals("NEW-", vo.getCodePrefix());
        assertEquals(25L, vo.getCurrentValue());
        assertEquals(5, vo.getStepValue());
        assertEquals(3, vo.getVersionNo());
        assertEquals("5", vo.getCreatedBy());
        assertEquals("2026-12-17 10:00:00", vo.getCreatedAt());
        assertEquals("2", vo.getUpdatedBy());
        assertNotNull(vo.getUpdatedAt());
    }

    @Test
    void update_translatesDuplicateKeyException() {
        when(sequenceMapper.selectById(100L)).thenReturn(sequenceRow(100L, 2));
        CodeSequenceUpdateRequest request = new CodeSequenceUpdateRequest();
        request.setCodePrefix("NEW-");
        request.setStepValue(2);
        request.setVersionNo(2);
        doThrow(new DuplicateKeyException("dup")).when(txService)
                .update(any(GadCodeSequence.class), any(GadCodeSequence.class));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(100L, request));

        assertTrue(ex.getMessage().contains("编码流水已存在"));
    }

    // ------------------------------------------------------------ next

    @Test
    void next_rejectsInvalidRequest() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.next(null));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        CodeSequenceNextRequest blank = new CodeSequenceNextRequest();
        blank.setSequenceKey("  ");
        ServiceException exBlank = assertThrows(ServiceException.class, () -> service.next(blank));
        assertTrue(exBlank.getMessage().contains("流水类型编码不能为空"));

        CodeSequenceNextRequest longKey = new CodeSequenceNextRequest();
        longKey.setSequenceKey("K".repeat(81));
        ServiceException exLong = assertThrows(ServiceException.class, () -> service.next(longKey));
        assertTrue(exLong.getMessage().contains("流水类型编码超长"));

        CodeSequenceNextRequest badScope = new CodeSequenceNextRequest();
        badScope.setSequenceKey("INV");
        badScope.setSequenceScope("REGION");
        ServiceException exScope = assertThrows(ServiceException.class, () -> service.next(badScope));
        assertTrue(exScope.getMessage().contains("流水范围不正确"));

        verifyNoInteractions(txService);
    }

    @Test
    void next_globalSuccessBuildsCodeFromPrefixAndValue() {
        CodeSequenceNextRequest request = new CodeSequenceNextRequest();
        request.setSequenceKey("  INV  ");
        GadCodeSequence updated = new GadCodeSequence();
        updated.setId(100L);
        updated.setSequenceKey("INV");
        updated.setSequenceScope(CodeSequenceConstants.SCOPE_GLOBAL);
        updated.setCompanyId(null);
        updated.setCodePrefix("INV");
        updated.setCurrentValue(42L);
        updated.setStepValue(1);
        updated.setVersionNo(6);
        updated.setUpdatedAt(BASE_TIME);
        when(txService.advance("INV", CodeSequenceConstants.SCOPE_GLOBAL, operator)).thenReturn(updated);

        CodeSequenceNextVO vo = service.next(request);

        assertEquals("INV", vo.getSequenceKey());
        assertEquals(CodeSequenceConstants.SCOPE_GLOBAL, vo.getSequenceScope());
        assertNull(vo.getCompanyId());
        assertEquals("INV", vo.getCodePrefix());
        assertEquals(42L, vo.getCurrentValue());
        assertEquals(1, vo.getStepValue());
        assertEquals(6, vo.getVersionNo());
        assertEquals("INV42", vo.getCode());
        assertEquals("2026-12-17 10:00:00", vo.getUpdatedAt());
        verifyNoInteractions(companyScopeResolver);
    }

    @Test
    void next_companyScopeUppercasedAndPropagatesMissingError() {
        CodeSequenceNextRequest request = new CodeSequenceNextRequest();
        request.setSequenceKey("INV");
        request.setSequenceScope("company");
        when(txService.advance("INV", CodeSequenceConstants.SCOPE_COMPANY, operator))
                .thenThrow(new ServiceException("编码流水不存在：sequenceKey=INV，sequenceScope=COMPANY"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.next(request));

        assertTrue(ex.getMessage().contains("编码流水不存在"));
        verify(txService).advance("INV", CodeSequenceConstants.SCOPE_COMPANY, operator);
        verifyNoInteractions(companyScopeResolver);
    }

    @Test
    void next_throwsWhenTxReturnsNull() {
        CodeSequenceNextRequest request = new CodeSequenceNextRequest();
        request.setSequenceKey("INV");
        when(txService.advance("INV", CodeSequenceConstants.SCOPE_GLOBAL, operator)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.next(request));

        assertTrue(ex.getMessage().contains("编码流水不存在"));
    }

    // ------------------------------------------------------------ page / detail

    @Test
    void page_defaultsPaginationWhenQueryNullOrNonPositive() {
        when(sequenceMapper.selectPage(any(), any())).thenReturn(null);

        IPage<CodeSequenceVO> nullResult = service.page(null);
        assertEquals(0L, nullResult.getTotal());
        assertTrue(nullResult.getRecords().isEmpty());

        CodeSequenceQuery query = new CodeSequenceQuery();
        query.setPageNum(0);
        query.setPageSize(0);
        IPage<CodeSequenceVO> zeroResult = service.page(query);
        assertEquals(0L, zeroResult.getTotal());

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        verify(sequenceMapper, times(2)).selectPage(pageCaptor.capture(), any());
        Page last = pageCaptor.getValue();
        assertEquals(1L, last.getCurrent());
        assertEquals(10L, last.getSize());
    }

    @Test
    void page_capsPageSizeAndAppliesFilters() {
        CodeSequenceQuery query = new CodeSequenceQuery();
        query.setPageNum(2);
        query.setPageSize(500);
        query.setSequenceKey(" INV ");
        query.setSequenceScope(" company ");
        query.setCompanyId(3L);
        Page<GadCodeSequence> source = new Page<>(2, 200, 1);
        GadCodeSequence row = sequenceRow(100L, 4);
        source.setRecords(List.of(row));
        when(sequenceMapper.selectPage(any(), any())).thenReturn(source);

        IPage<CodeSequenceVO> result = service.page(query);

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(sequenceMapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertEquals(2L, pageCaptor.getValue().getCurrent());
        assertEquals(200L, pageCaptor.getValue().getSize());
        LambdaQueryWrapper wrapper = wrapperCaptor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("sequence_key"));
        assertTrue(sql.contains("sequence_scope"));
        assertTrue(sql.contains("company_id"));
        assertTrue(wrapper.getParamNameValuePairs().values().stream()
                .anyMatch(v -> String.valueOf(v).contains("INV")));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("COMPANY"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(3L));

        assertEquals(1, result.getRecords().size());
        CodeSequenceVO vo = result.getRecords().get(0);
        assertEquals("100", vo.getId());
        assertEquals("3", vo.getCompanyId());
        assertEquals("INV-", vo.getCodePrefix());
        assertEquals(25L, vo.getCurrentValue());
        assertEquals(4, vo.getVersionNo());
    }

    @Test
    void page_rejectsUnknownScope() {
        CodeSequenceQuery query = new CodeSequenceQuery();
        query.setSequenceScope("REGION");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("流水范围不正确"));
        verify(sequenceMapper, never()).selectPage(any(), any());
    }

    @Test
    void detail_rejectsMissingIdAndNotFound() {
        ServiceException exId = assertThrows(ServiceException.class, () -> service.detail(null));
        assertTrue(exId.getMessage().contains("缺少编码流水ID"));

        when(sequenceMapper.selectById(100L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.detail(100L));
        assertTrue(exMissing.getMessage().contains("编码流水不存在"));
    }

    @Test
    void detail_mapsExistingRowToVo() {
        GadCodeSequence row = sequenceRow(100L, 4);
        row.setCompanyId(null);
        when(sequenceMapper.selectById(100L)).thenReturn(row);

        CodeSequenceVO vo = service.detail(100L);

        assertEquals("100", vo.getId());
        assertEquals("INV", vo.getSequenceKey());
        assertEquals(CodeSequenceConstants.SCOPE_COMPANY, vo.getSequenceScope());
        assertNull(vo.getCompanyId());
        assertEquals("INV-", vo.getCodePrefix());
        assertEquals(25L, vo.getCurrentValue());
        assertEquals(1, vo.getStepValue());
        assertEquals(4, vo.getVersionNo());
        assertEquals("5", vo.getCreatedBy());
        assertEquals("2026-12-17 10:00:00", vo.getCreatedAt());
        assertEquals("5", vo.getUpdatedBy());
        assertEquals("2026-12-17 10:00:00", vo.getUpdatedAt());
    }
}
