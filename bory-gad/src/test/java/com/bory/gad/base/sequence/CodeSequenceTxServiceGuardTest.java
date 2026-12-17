package com.bory.gad.base.sequence;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.sequence.constants.CodeSequenceConstants;
import com.bory.gad.base.sequence.domain.GadCodeSequence;
import com.bory.gad.base.sequence.mapper.GadCodeSequenceMapper;
import com.bory.gad.base.sequence.service.impl.CodeSequenceTxService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 编码流水写事务：新增先查重、修改/推进按 id + versionNo CAS，
 * 行锁读取缺失拒绝、步长/当前值校验、溢出保护、CAS 0 行抛冲突且不改内存实体。
 */
class CodeSequenceTxServiceGuardTest extends BaseGuardTestBase {

    private GadCodeSequenceMapper sequenceMapper;

    private CodeSequenceTxService txService;

    @BeforeAll
    static void initTables() {
        CodeSequenceTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        sequenceMapper = mock(GadCodeSequenceMapper.class);
        txService = new CodeSequenceTxService(sequenceMapper);
    }

    private GadCodeSequence row(String key, String scope) {
        GadCodeSequence row = new GadCodeSequence();
        row.setSequenceKey(key);
        row.setSequenceScope(scope);
        return row;
    }

    private GadCodeSequence advancingRow(long id, long currentValue, int step, int versionNo) {
        GadCodeSequence row = new GadCodeSequence();
        row.setId(id);
        row.setSequenceKey("INV");
        row.setSequenceScope(CodeSequenceConstants.SCOPE_GLOBAL);
        row.setCodePrefix("INV");
        row.setCurrentValue(currentValue);
        row.setStepValue(step);
        row.setVersionNo(versionNo);
        return row;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean hasParam(LambdaUpdateWrapper wrapper, Object value) {
        return wrapper.getParamNameValuePairs().values().stream()
                .anyMatch(v -> Objects.equals(v, value));
    }

    // ------------------------------------------------------------ create

    @Test
    void create_rejectsExistingScope() {
        when(sequenceMapper.selectByScope("INV", "GLOBAL")).thenReturn(new GadCodeSequence());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(row("INV", "GLOBAL")));

        assertTrue(ex.getMessage().contains("编码流水已存在"));
        assertTrue(ex.getMessage().contains("sequenceKey=INV"));
        verify(sequenceMapper, never()).insert(any(GadCodeSequence.class));
    }

    @Test
    void create_insertsAndReturnsGeneratedId() {
        GadCodeSequence row = row("INV", "GLOBAL");
        when(sequenceMapper.selectByScope("INV", "GLOBAL")).thenReturn(null);
        when(sequenceMapper.insert(any(GadCodeSequence.class))).thenAnswer(invocation -> {
            GadCodeSequence inserted = invocation.getArgument(0);
            inserted.setId(900L);
            return 1;
        });

        Long id = txService.create(row);

        assertEquals(900L, id);
        assertEquals(900L, row.getId());
        verify(sequenceMapper).insert(row);
    }

    // ------------------------------------------------------------ update

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void update_casConflictThrowsAndSuccessPassesIdAndVersion() {
        GadCodeSequence current = new GadCodeSequence();
        current.setId(100L);
        current.setVersionNo(2);
        GadCodeSequence patch = new GadCodeSequence();
        patch.setCodePrefix("NEW-");
        patch.setVersionNo(3);
        when(sequenceMapper.update(any(GadCodeSequence.class), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch));
        assertTrue(ex.getMessage().contains("编码流水已被他人修改或删除，请刷新后重试"));

        when(sequenceMapper.update(any(GadCodeSequence.class), any())).thenReturn(1);
        txService.update(current, patch);

        ArgumentCaptor<GadCodeSequence> patchCaptor = ArgumentCaptor.forClass(GadCodeSequence.class);
        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(sequenceMapper, times(2)).update(patchCaptor.capture(), wrapperCaptor.capture());
        assertEquals("NEW-", patchCaptor.getValue().getCodePrefix());
        assertEquals(3, patchCaptor.getValue().getVersionNo());
        LambdaUpdateWrapper wrapper = wrapperCaptor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("version_no"));
        assertTrue(hasParam(wrapper, 100L));
        assertTrue(hasParam(wrapper, 2));
    }

    // ------------------------------------------------------------ advance

    @Test
    void advance_rejectsMissingRow() {
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.advance("INV", "GLOBAL", operator));

        assertTrue(ex.getMessage().contains("编码流水不存在"));
        assertTrue(ex.getMessage().contains("sequenceKey=INV"));
        verify(sequenceMapper, never()).update(any(), any());
    }

    @Test
    void advance_rejectsNonPositiveStep() {
        GadCodeSequence zeroStep = advancingRow(100L, 10L, 0, 3);
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(zeroStep);
        ServiceException exZero = assertThrows(ServiceException.class,
                () -> txService.advance("INV", "GLOBAL", operator));
        assertTrue(exZero.getMessage().contains("编码流水递增步长必须大于 0"));

        GadCodeSequence nullStep = advancingRow(100L, 10L, 0, 3);
        nullStep.setStepValue(null);
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(nullStep);
        ServiceException exNull = assertThrows(ServiceException.class,
                () -> txService.advance("INV", "GLOBAL", operator));
        assertTrue(exNull.getMessage().contains("编码流水递增步长必须大于 0"));

        verify(sequenceMapper, never()).update(any(), any());
    }

    @Test
    void advance_rejectsNegativeCurrentValue() {
        GadCodeSequence negative = advancingRow(100L, -1L, 1, 3);
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(negative);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.advance("INV", "GLOBAL", operator));

        assertTrue(ex.getMessage().contains("编码流水当前值不能为负数"));
        verify(sequenceMapper, never()).update(any(), any());
    }

    @Test
    void advance_rejectsOverflow() {
        GadCodeSequence max = advancingRow(100L, Long.MAX_VALUE, 1, 3);
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(max);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.advance("INV", "GLOBAL", operator));
        assertTrue(ex.getMessage().contains("编码流水已达上限"));

        GadCodeSequence nearMax = advancingRow(100L, Long.MAX_VALUE - 1, 5, 3);
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(nearMax);
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> txService.advance("INV", "GLOBAL", operator));
        assertTrue(ex2.getMessage().contains("编码流水已达上限"));

        verify(sequenceMapper, never()).update(any(), any());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void advance_incrementsPersistsAndReturnsUpdatedRow() {
        GadCodeSequence current = advancingRow(100L, 10L, 5, 3);
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(current);
        when(sequenceMapper.update(any(GadCodeSequence.class), any())).thenReturn(1);

        GadCodeSequence updated = txService.advance("INV", "GLOBAL", operator);

        assertEquals(100L, updated.getId());
        assertEquals(15L, updated.getCurrentValue());
        assertEquals(4, updated.getVersionNo());
        assertEquals(2L, updated.getUpdatedBy());
        assertNotNull(updated.getUpdatedAt());

        ArgumentCaptor<GadCodeSequence> patchCaptor = ArgumentCaptor.forClass(GadCodeSequence.class);
        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(sequenceMapper).update(patchCaptor.capture(), wrapperCaptor.capture());
        GadCodeSequence patch = patchCaptor.getValue();
        assertEquals(15L, patch.getCurrentValue());
        assertEquals(4, patch.getVersionNo());
        assertEquals(2L, patch.getUpdatedBy());
        assertNotNull(patch.getUpdatedAt());
        LambdaUpdateWrapper wrapper = wrapperCaptor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("version_no"));
        assertTrue(hasParam(wrapper, 100L));
        assertTrue(hasParam(wrapper, 3));
    }

    @Test
    void advance_casConflictThrowsWithoutMutatingRow() {
        GadCodeSequence current = advancingRow(100L, 10L, 5, 3);
        when(sequenceMapper.selectByScopeForUpdate("INV", "GLOBAL")).thenReturn(current);
        when(sequenceMapper.update(any(GadCodeSequence.class), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.advance("INV", "GLOBAL", operator));

        assertTrue(ex.getMessage().contains("编码流水已被他人修改或删除"));
        assertEquals(10L, current.getCurrentValue());
        assertEquals(3, current.getVersionNo());
    }
}
