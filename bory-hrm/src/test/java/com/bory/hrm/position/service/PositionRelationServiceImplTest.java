package com.bory.hrm.position.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.position.domain.Position;
import com.bory.hrm.position.domain.PositionRelation;
import com.bory.hrm.position.mapper.PositionMapper;
import com.bory.hrm.position.mapper.PositionRelationMapper;
import com.bory.hrm.position.service.impl.PositionRelationServiceImpl;
import com.bory.hrm.support.CompanyContext;

/**
 * HRM-R4-1 岗位上下级关系服务单测：
 * 覆盖按岗位查询、分页过滤、CRUD 校验（父子岗位合法性/日期先后/ACTIVE 不重叠与不成环/
 * 唯一键冲突翻译/update 冻结字段/审计留痕）及逻辑删除。
 */
@ExtendWith(MockitoExtension.class)
class PositionRelationServiceImplTest
{
    private static final LocalDate JAN_1 = LocalDate.of(2026, 1, 1);
    private static final LocalDate JUN_1 = LocalDate.of(2026, 6, 1);

    @Mock PositionRelationMapper relationMapper;
    @Mock PositionMapper positionMapper;
    @Mock CompanyContext companyContext;
    @InjectMocks PositionRelationServiceImpl relationService;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), PositionRelation.class);
    }

    private static Position position(long id, long companyId)
    {
        Position p = new Position();
        p.setId(id);
        p.setCompanyId(companyId);
        p.setStatus("ACTIVE");
        return p;
    }

    private static PositionRelation relation(Long id, Long parentId, Long childId,
                                             LocalDate start, LocalDate end, String status)
    {
        PositionRelation r = new PositionRelation();
        r.setId(id);
        r.setCompanyId(1L);
        r.setParentPositionId(parentId);
        r.setChildPositionId(childId);
        r.setRelationType("REPORT_TO");
        r.setEffectiveStartDate(start);
        r.setEffectiveEndDate(end);
        r.setStatus(status);
        return r;
    }

    private static PositionRelation candidate(Long parentId, Long childId, LocalDate start)
    {
        PositionRelation r = new PositionRelation();
        r.setParentPositionId(parentId);
        r.setChildPositionId(childId);
        r.setRelationType("REPORT_TO");
        r.setEffectiveStartDate(start);
        r.setStatus("ACTIVE");
        return r;
    }

    private void stubBothPositions()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(positionMapper.selectById(2L)).thenReturn(position(2L, 1L));
        when(positionMapper.selectById(1L)).thenReturn(position(1L, 1L));
    }

    // ---------- 按岗位查询 / 分页 / 详情 ----------

    @Test
    void listByPosition_whenIdNull_shouldRejectBeforeQuery()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.listByPosition(null));
        assertEquals("岗位ID不能为空", ex.getMessage());
        verifyNoInteractions(companyContext, positionMapper, relationMapper);
    }

    @Test
    void listByPosition_whenPositionMissing_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(positionMapper.selectById(2L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.listByPosition(2L));
        assertEquals("岗位不存在", ex.getMessage());
        verifyNoInteractions(relationMapper);
    }

    @Test
    void listByPosition_whenPositionCrossCompany_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(positionMapper.selectById(2L)).thenReturn(position(2L, 2L));

        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.listByPosition(2L));
        assertEquals("岗位不存在", ex.getMessage());
        verifyNoInteractions(relationMapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listByPosition_shouldQueryParentOrChildWithinCompany()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(positionMapper.selectById(2L)).thenReturn(position(2L, 1L));
        List<PositionRelation> rows = List.of(
                relation(100L, 2L, 1L, JAN_1, null, "ACTIVE"),
                relation(101L, 3L, 2L, JAN_1, null, "ACTIVE"));
        when(relationMapper.selectList(any())).thenReturn(rows);

        List<PositionRelation> result = relationService.listByPosition(2L);

        assertSame(rows, result);
        ArgumentCaptor<Wrapper<PositionRelation>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(relationMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("company_id"), sql);
        assertTrue(sql.contains("parent_position_id"), sql);
        assertTrue(sql.contains("child_position_id"), sql);
        assertTrue(sql.contains("effective_start_date"), sql);
        assertTrue(((AbstractWrapper<?, ?, ?>) captor.getValue()).getParamNameValuePairs().containsValue(1L), "应带公司参数");
        assertTrue(((AbstractWrapper<?, ?, ?>) captor.getValue()).getParamNameValuePairs().containsValue(2L), "应带岗位参数");
        verify(positionMapper).selectById(2L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectPage_shouldApplyCompanyAndOptionalFilters()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        Page<PositionRelation> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(relation(100L, 2L, 1L, JAN_1, null, "ACTIVE")));
        when(relationMapper.selectPage(any(Page.class), any())).thenReturn(result);

        PositionRelation query = new PositionRelation();
        query.setParentPositionId(2L);
        query.setChildPositionId(1L);
        query.setRelationType("REPORT_TO");
        query.setStatus("ACTIVE");

        Page<PositionRelation> page = relationService.selectPage(new Page<>(1, 10), query);

        assertSame(result, page);
        ArgumentCaptor<Wrapper<PositionRelation>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(relationMapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("company_id"), sql);
        assertTrue(sql.contains("parent_position_id"), sql);
        assertTrue(sql.contains("child_position_id"), sql);
        assertTrue(sql.contains("relation_type"), sql);
        assertTrue(sql.contains("status"), sql);
        assertTrue(sql.toLowerCase().contains("order by"), sql);
        assertTrue(sql.contains("effective_start_date"), sql);
        assertTrue(((AbstractWrapper<?, ?, ?>) captor.getValue()).getParamNameValuePairs().containsValue(1L));
        assertTrue(((AbstractWrapper<?, ?, ?>) captor.getValue()).getParamNameValuePairs().containsValue(2L));
        assertTrue(((AbstractWrapper<?, ?, ?>) captor.getValue()).getParamNameValuePairs().containsValue("REPORT_TO"));
        assertTrue(((AbstractWrapper<?, ?, ?>) captor.getValue()).getParamNameValuePairs().containsValue("ACTIVE"));
    }

    @Test
    void getInfo_whenExists_shouldReturn()
    {
        PositionRelation existing = relation(100L, 2L, 1L, JAN_1, null, "ACTIVE");
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(relationMapper.selectById(100L)).thenReturn(existing);

        assertSame(existing, relationService.getInfo(100L));
    }

    @Test
    void getInfo_whenMissingOrNullId_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(relationMapper.selectById(100L)).thenReturn(null);

        ServiceException missing = assertThrows(ServiceException.class, () -> relationService.getInfo(100L));
        assertEquals("岗位上下级关系不存在", missing.getMessage());

        ServiceException nullId = assertThrows(ServiceException.class, () -> relationService.getInfo(null));
        assertEquals("岗位上下级关系不存在", nullId.getMessage());
        verify(relationMapper, times(1)).selectById(100L);
    }

    @Test
    void getInfo_whenCrossCompany_shouldReject()
    {
        PositionRelation other = relation(100L, 2L, 1L, JAN_1, null, "ACTIVE");
        other.setCompanyId(2L);
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(relationMapper.selectById(100L)).thenReturn(other);

        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.getInfo(100L));
        assertEquals("岗位上下级关系不存在", ex.getMessage());
    }

    // ---------- 新增校验 ----------

    @Test
    void create_whenOperatorNull_shouldReject()
    {
        PositionRelation input = candidate(2L, 1L, JUN_1);

        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.create(input, null));
        assertEquals("操作人不能为空", ex.getMessage());
        verifyNoInteractions(companyContext, positionMapper, relationMapper);
    }

    @Test
    void create_whenParentOrChildMissing_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);

        ServiceException noParent = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(null, 1L, JUN_1), 9L));
        assertEquals("上级岗位和下级岗位不能为空", noParent.getMessage());

        ServiceException noChild = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(2L, null, JUN_1), 9L));
        assertEquals("上级岗位和下级岗位不能为空", noChild.getMessage());
        verifyNoInteractions(positionMapper, relationMapper);
    }

    @Test
    void create_whenSameParentAndChild_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(2L, 2L, JUN_1), 9L));
        assertEquals("上级岗位和下级岗位不能为同一岗位", ex.getMessage());
        verifyNoInteractions(positionMapper, relationMapper);
    }

    @Test
    void create_whenParentPositionMissing_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(positionMapper.selectById(2L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(2L, 1L, JUN_1), 9L));
        assertEquals("岗位不存在", ex.getMessage());
        verify(positionMapper, never()).selectById(1L);
        verify(relationMapper, never()).insert(any(PositionRelation.class));
    }

    @Test
    void create_whenChildPositionCrossCompany_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(positionMapper.selectById(2L)).thenReturn(position(2L, 1L));
        when(positionMapper.selectById(1L)).thenReturn(position(1L, 2L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(2L, 1L, JUN_1), 9L));
        assertEquals("岗位不存在", ex.getMessage());
        verify(relationMapper, never()).insert(any(PositionRelation.class));
    }

    @Test
    void create_whenStartMissingOrEndBeforeStart_shouldReject()
    {
        stubBothPositions();

        ServiceException noStart = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(2L, 1L, null), 9L));
        assertEquals("生效日期不能为空", noStart.getMessage());

        PositionRelation reversed = candidate(2L, 1L, JUN_1);
        reversed.setEffectiveEndDate(LocalDate.of(2026, 5, 31));
        ServiceException reversedEx = assertThrows(ServiceException.class,
                () -> relationService.create(reversed, 9L));
        assertEquals("失效日期早于生效日期", reversedEx.getMessage());

        verify(relationMapper, never()).selectList(any());
        verify(relationMapper, never()).insert(any(PositionRelation.class));
    }

    @Test
    void create_whenActivePeriodOverlaps_shouldReject()
    {
        stubBothPositions();
        PositionRelation existing = relation(5L, 2L, 1L, JAN_1, null, "ACTIVE");
        when(relationMapper.selectList(any())).thenReturn(List.of(existing));

        PositionRelation input = candidate(2L, 1L, JUN_1);
        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.create(input, 9L));

        assertTrue(ex.getMessage().contains("已存在"));
        verify(relationMapper, never()).insert(any(PositionRelation.class));
    }

    @Test
    void create_whenReportToFormsTwoNodeCycle_shouldReject()
    {
        stubBothPositions();
        PositionRelation existing = relation(5L, 1L, 2L, JAN_1, null, "ACTIVE");
        when(relationMapper.selectList(any())).thenReturn(List.of(existing));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(2L, 1L, JUN_1), 9L));

        assertTrue(ex.getMessage().contains("环"));
        verify(relationMapper, never()).insert(any(PositionRelation.class));
    }

    @Test
    void create_whenReportToFormsIndirectCycle_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(positionMapper.selectById(2L)).thenReturn(position(2L, 1L));
        when(positionMapper.selectById(3L)).thenReturn(position(3L, 1L));
        List<PositionRelation> active = List.of(
                relation(5L, 3L, 4L, JAN_1, null, "ACTIVE"),
                relation(6L, 4L, 2L, JAN_1, null, "ACTIVE"));
        when(relationMapper.selectList(any())).thenReturn(active);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> relationService.create(candidate(2L, 3L, JUN_1), 9L));

        assertTrue(ex.getMessage().contains("环"));
        verify(relationMapper, never()).insert(any(PositionRelation.class));
    }

    @Test
    void create_whenAdjacentHalfOpenPeriod_shouldInsert()
    {
        stubBothPositions();
        PositionRelation existing = relation(5L, 2L, 1L, JAN_1, JUN_1, "ACTIVE");
        when(relationMapper.selectList(any())).thenReturn(List.of(existing));

        PositionRelation input = candidate(2L, 1L, JUN_1);
        PositionRelation created = relationService.create(input, 9L);

        assertSame(input, created);
        ArgumentCaptor<PositionRelation> captor = ArgumentCaptor.forClass(PositionRelation.class);
        verify(relationMapper).insert(captor.capture());
        PositionRelation saved = captor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(2L, saved.getParentPositionId());
        assertEquals(1L, saved.getChildPositionId());
        assertEquals("REPORT_TO", saved.getRelationType());
        assertEquals(JUN_1, saved.getEffectiveStartDate());
        assertNull(saved.getEffectiveEndDate());
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals("9", saved.getCreateBy());
        assertEquals("9", saved.getUpdateBy());
    }

    @Test
    void create_whenInactive_shouldSkipActiveOverlapAndCycleChecks()
    {
        stubBothPositions();
        PositionRelation input = candidate(2L, 1L, JUN_1);
        input.setStatus("INACTIVE");
        input.setRelationType("  ");
        input.setRemark("memo");

        relationService.create(input, 9L);

        verify(relationMapper, never()).selectList(any());
        verify(relationMapper).insert(input);
        assertEquals("REPORT_TO", input.getRelationType());
        assertEquals("INACTIVE", input.getStatus());
        assertEquals(1L, input.getCompanyId());
        assertEquals("memo", input.getRemark());
        assertEquals("9", input.getCreateBy());
        assertEquals("9", input.getUpdateBy());
    }

    @Test
    void create_shouldApplyDefaultsAndAudit()
    {
        stubBothPositions();
        when(relationMapper.selectList(any())).thenReturn(List.of());
        PositionRelation input = candidate(2L, 1L, JUN_1);
        input.setId(999L);
        input.setRelationType("  ");
        input.setStatus(null);

        relationService.create(input, 9L);

        ArgumentCaptor<PositionRelation> captor = ArgumentCaptor.forClass(PositionRelation.class);
        verify(relationMapper).insert(captor.capture());
        PositionRelation saved = captor.getValue();
        assertNull(saved.getId(), "新增应清掉前端传入的 id");
        assertEquals(1L, saved.getCompanyId());
        assertEquals("REPORT_TO", saved.getRelationType());
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals("9", saved.getCreateBy());
        assertEquals("9", saved.getUpdateBy());
        assertNotNull(saved.getEffectiveStartDate());
    }

    @Test
    void create_whenDuplicateKey_shouldTranslateToServiceException()
    {
        stubBothPositions();
        when(relationMapper.selectList(any())).thenReturn(List.of());
        when(relationMapper.insert(any(PositionRelation.class)))
                .thenThrow(new DuplicateKeyException("uk_position_relation"));

        PositionRelation input = candidate(2L, 1L, JUN_1);
        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.create(input, 9L));

        assertTrue(ex.getMessage().contains("已存在"));
    }

    // ---------- 修改校验 ----------

    @Test
    void update_whenOperatorOrIdMissing_shouldReject()
    {
        ServiceException noOperator = assertThrows(ServiceException.class,
                () -> relationService.update(relation(100L, 2L, 1L, JAN_1, null, "ACTIVE"), null));
        assertEquals("操作人不能为空", noOperator.getMessage());

        ServiceException noId = assertThrows(ServiceException.class,
                () -> relationService.update(new PositionRelation(), 9L));
        assertEquals("岗位上下级关系ID不能为空", noId.getMessage());
        verifyNoInteractions(companyContext, positionMapper, relationMapper);
    }

    @Test
    void update_whenMissingOrCrossCompany_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        PositionRelation input = relation(100L, 2L, 1L, JAN_1, null, "ACTIVE");

        when(relationMapper.selectById(100L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> relationService.update(input, 9L));
        assertEquals("岗位上下级关系不存在", missing.getMessage());

        PositionRelation other = relation(100L, 2L, 1L, JAN_1, null, "INACTIVE");
        other.setCompanyId(2L);
        when(relationMapper.selectById(100L)).thenReturn(other);
        ServiceException cross = assertThrows(ServiceException.class, () -> relationService.update(input, 9L));
        assertEquals("岗位上下级关系不存在", cross.getMessage());

        verify(relationMapper, never()).updateById(any(PositionRelation.class));
    }

    @Test
    void update_whenEndBeforeStart_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        PositionRelation existing = relation(100L, 2L, 1L, JUN_1, null, "ACTIVE");
        when(relationMapper.selectById(100L)).thenReturn(existing);
        PositionRelation input = relation(100L, 2L, 1L, JAN_1, LocalDate.of(2026, 5, 31), "INACTIVE");

        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.update(input, 9L));
        assertEquals("失效日期早于生效日期", ex.getMessage());
        verify(relationMapper, never()).selectList(any());
        verify(relationMapper, never()).updateById(any(PositionRelation.class));
    }

    @Test
    void update_whenReactivateOverlaps_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        PositionRelation existing = relation(100L, 2L, 1L, JUN_1, LocalDate.of(2026, 12, 31), "INACTIVE");
        when(relationMapper.selectById(100L)).thenReturn(existing);
        PositionRelation conflict = relation(101L, 2L, 1L, JUN_1, null, "ACTIVE");
        when(relationMapper.selectList(any())).thenReturn(List.of(conflict));
        PositionRelation input = relation(100L, 2L, 1L, JAN_1, LocalDate.of(2026, 12, 31), "ACTIVE");

        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.update(input, 9L));
        assertTrue(ex.getMessage().contains("已存在"));
        verify(relationMapper, never()).updateById(any(PositionRelation.class));
    }

    @Test
    void update_whenReactivateFormsCycle_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        PositionRelation existing = relation(100L, 2L, 1L, JAN_1, null, "INACTIVE");
        when(relationMapper.selectById(100L)).thenReturn(existing);
        when(relationMapper.selectList(any())).thenReturn(List.of(
                existing,
                relation(201L, 1L, 3L, JAN_1, null, "ACTIVE"),
                relation(202L, 3L, 2L, JAN_1, null, "ACTIVE")));
        PositionRelation input = relation(100L, 2L, 1L, JAN_1, null, "ACTIVE");

        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.update(input, 9L));
        assertTrue(ex.getMessage().contains("环"));
        verify(relationMapper, never()).updateById(any(PositionRelation.class));
    }

    @Test
    void update_shouldFreezeIdentityAndUpdateEndStatusRemark()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        PositionRelation existing = relation(100L, 2L, 1L, JUN_1, LocalDate.of(2026, 12, 31), "ACTIVE");
        existing.setCreateBy("7");
        existing.setRemark("old");
        when(relationMapper.selectById(100L)).thenReturn(existing);
        // 自身也在 ACTIVE 列表中：验证重叠与成环校验按 id 排除自身
        PositionRelation unrelated = relation(201L, 3L, 4L, JAN_1, null, "ACTIVE");
        when(relationMapper.selectList(any())).thenReturn(List.of(existing, unrelated));

        // 入参试图篡改冻结字段（parent/child/relationType/start），并更新 end/status/remark
        PositionRelation input = new PositionRelation();
        input.setId(100L);
        input.setParentPositionId(9L);
        input.setChildPositionId(8L);
        input.setRelationType("OTHER");
        input.setEffectiveStartDate(LocalDate.of(2030, 1, 1));
        input.setEffectiveEndDate(LocalDate.of(2026, 9, 30));
        input.setStatus("ACTIVE");
        input.setRemark("shortened");

        PositionRelation updated = relationService.update(input, 9L);

        assertSame(existing, updated);
        ArgumentCaptor<PositionRelation> captor = ArgumentCaptor.forClass(PositionRelation.class);
        verify(relationMapper).updateById(captor.capture());
        PositionRelation saved = captor.getValue();
        assertEquals(100L, saved.getId());
        assertEquals(2L, saved.getParentPositionId(), "parentPositionId 应沿用库中原值");
        assertEquals(1L, saved.getChildPositionId(), "childPositionId 应沿用库中原值");
        assertEquals("REPORT_TO", saved.getRelationType(), "relationType 应沿用库中原值");
        assertEquals(JUN_1, saved.getEffectiveStartDate(), "effectiveStartDate 应沿用库中原值");
        assertEquals(LocalDate.of(2026, 9, 30), saved.getEffectiveEndDate());
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals("shortened", saved.getRemark());
        assertEquals("7", saved.getCreateBy());
        assertEquals("9", saved.getUpdateBy());
        assertNotNull(saved.getGmtModified());
    }

    // ---------- 删除 ----------

    @Test
    void remove_shouldLogicalDeleteWithAudit()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        PositionRelation existing = relation(100L, 2L, 1L, JAN_1, null, "ACTIVE");
        when(relationMapper.selectById(100L)).thenReturn(existing);

        relationService.remove(100L, 9L);

        ArgumentCaptor<PositionRelation> captor = ArgumentCaptor.forClass(PositionRelation.class);
        verify(relationMapper, times(1)).deleteById(captor.capture());
        PositionRelation del = captor.getValue();
        assertEquals(100L, del.getId());
        assertEquals("9", del.getUpdateBy());
        assertNotNull(del.getGmtModified());
    }

    @Test
    void remove_whenOperatorNull_shouldReject()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> relationService.remove(100L, null));
        assertEquals("操作人不能为空", ex.getMessage());
        verifyNoInteractions(companyContext, positionMapper, relationMapper);
    }

    @Test
    void remove_whenMissingOrCrossCompany_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(relationMapper.selectById(100L)).thenReturn(null);

        ServiceException missing = assertThrows(ServiceException.class, () -> relationService.remove(100L, 9L));
        assertEquals("岗位上下级关系不存在", missing.getMessage());

        PositionRelation other = relation(100L, 2L, 1L, JAN_1, null, "ACTIVE");
        other.setCompanyId(2L);
        when(relationMapper.selectById(100L)).thenReturn(other);
        ServiceException cross = assertThrows(ServiceException.class, () -> relationService.remove(100L, 9L));
        assertEquals("岗位上下级关系不存在", cross.getMessage());

        verify(relationMapper, never()).deleteById(any(PositionRelation.class));
    }
}
