package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopMasterSummary;
import com.bory.common.esop.port.SopVersionView;
import com.bory.mes.production.domain.MesEsopApplicability;
import com.bory.mes.production.domain.MesEsopMatch;
import com.bory.mes.production.domain.MesEsopMatchItem;
import com.bory.mes.production.domain.MesEsopMatchItemRule;
import com.bory.mes.production.domain.dto.EsopMatchRequestDTO;
import com.bory.mes.production.domain.vo.EsopMatchResultVO;
import com.bory.mes.production.mapper.MesEsopApplicabilityMapper;
import com.bory.mes.production.mapper.MesEsopExecutionMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemRuleMapper;
import com.bory.mes.production.mapper.MesEsopMatchMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.service.esop.EsopConstants;
import com.bory.mes.production.service.esop.EsopContextValidator;
import com.bory.mes.production.service.esop.EsopMatchContext;
import com.bory.mes.production.service.esop.EsopMatchResolver;
import com.bory.mes.production.service.esop.EsopRuleEvaluator;
import com.bory.mes.production.service.esop.EsopSnapshotService;

import org.apache.ibatis.builder.MapperBuilderAssistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * dimensionResults 结构化透出守卫：逐维判定随 evaluation 段落既有 rule_snapshot LONGTEXT 列
 * （不新建列）、回放/解释只读回算恒等零写、TEST 指定规则行链版本重算、FORMAL 忽略并提示。
 */
class EsopMatchExplanationGuardTest
{
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 28, 10, 0, 0);

    private MesEsopMatchMapper matchMapper;
    private MesEsopMatchItemMapper matchItemMapper;
    private MesEsopMatchItemRuleMapper matchItemRuleMapper;
    private MesEsopApplicabilityMapper applicabilityMapper;
    private ObjectProvider<SopContentQueryPort> portProvider;
    private SopContentQueryPort port;
    private EsopSnapshotService snapshotService;
    private EsopMatchServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp()
    {
        for (Class<?> c : List.of(MesEsopMatch.class, MesEsopMatchItem.class, MesEsopMatchItemRule.class,
                MesEsopApplicability.class))
        {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), c);
        }
        matchMapper = mock(MesEsopMatchMapper.class);
        matchItemMapper = mock(MesEsopMatchItemMapper.class);
        matchItemRuleMapper = mock(MesEsopMatchItemRuleMapper.class);
        applicabilityMapper = mock(MesEsopApplicabilityMapper.class);
        portProvider = mock(ObjectProvider.class);
        port = mock(SopContentQueryPort.class);
        snapshotService = new EsopSnapshotService();
        service = new EsopMatchServiceImpl(matchMapper, matchItemMapper, matchItemRuleMapper,
                applicabilityMapper, mock(MesEsopExecutionMapper.class),
                mock(ProductionWorkReportMapper.class), mock(ProductionOrderMapper.class),
                portProvider, new EsopContextValidator(), new EsopRuleEvaluator(),
                new EsopMatchResolver(), snapshotService);
        AtomicLong seq = new AtomicLong(9000);
        when(matchMapper.insert(any(MesEsopMatch.class))).thenAnswer(inv -> {
            inv.getArgument(0, MesEsopMatch.class).setId(seq.incrementAndGet());
            return 1;
        });
        when(matchItemMapper.insert(any(MesEsopMatchItem.class))).thenAnswer(inv -> {
            inv.getArgument(0, MesEsopMatchItem.class).setId(seq.incrementAndGet());
            return 1;
        });
        when(matchItemRuleMapper.insert(any(MesEsopMatchItemRule.class))).thenAnswer(inv -> {
            inv.getArgument(0, MesEsopMatchItemRule.class).setId(seq.incrementAndGet());
            return 1;
        });
    }

    private static EsopMatchRequestDTO baseRequest()
    {
        EsopMatchRequestDTO dto = new EsopMatchRequestDTO();
        dto.setRequestKey("RK-DIM-1");
        dto.setProductId(7L);
        dto.setOperationSeq(10);
        dto.setContextTime(NOW);
        dto.setContextSource(EsopConstants.CONTEXT_MANUAL);
        return dto;
    }

    private static MesEsopApplicability activeRule(long id, long sopId)
    {
        MesEsopApplicability r = new MesEsopApplicability();
        r.setId(id);
        r.setApplicabilityCode("ESOP-RULE-" + id);
        r.setVersionSeq(1);
        r.setRuleStatus(EsopConstants.RULE_ACTIVE);
        r.setSopId(sopId);
        r.setProductId(7L);
        r.setProductMatchMode(EsopConstants.MODE_EXACT);
        r.setOperationSeq(10);
        r.setOperationMatchMode(EsopConstants.MODE_EXACT);
        r.setProductSeriesMatchMode(EsopConstants.MODE_ANY);
        r.setProductCategoryMatchMode(EsopConstants.MODE_ANY);
        r.setBomMatchMode(EsopConstants.MODE_ANY);
        r.setRoutingMatchMode(EsopConstants.MODE_ANY);
        r.setEquipmentTypeMatchMode(EsopConstants.MODE_ANY);
        r.setEquipmentMatchMode(EsopConstants.MODE_ANY);
        r.setMoldTypeMatchMode(EsopConstants.MODE_ANY);
        r.setMoldMatchMode(EsopConstants.MODE_ANY);
        r.setWorkstationMatchMode(EsopConstants.MODE_ANY);
        r.setPriority(0);
        r.setEffectiveTime(NOW.minusDays(1));
        return r;
    }

    private void stubEffectiveVersion(long sopId, long versionId)
    {
        when(portProvider.getIfAvailable()).thenReturn(port);
        SopMasterSummary m = new SopMasterSummary();
        m.setSopId(sopId);
        m.setSopCode("SOP-" + sopId);
        m.setSopName("装配SOP");
        m.setSafetyFlag(0);
        when(port.findMaster(sopId)).thenReturn(m);
        SopVersionView v = new SopVersionView();
        v.setVersionId(versionId);
        v.setVersionNo("V2");
        v.setVersionStatus("EFFECTIVE");
        v.setEffectiveTime(NOW.minusDays(2));
        when(port.findCurrentEffectiveVersion(sopId, NOW)).thenReturn(v);
    }

    /** 落库链路：evaluation 段进 rule_snapshot（既有 LONGTEXT 列，不新建列），且哈希覆盖扩展段 */
    @Test
    void dimensionJudgesPersistIntoExistingRuleSnapshotColumn()
    {
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(7L, 10, NOW)).thenReturn(List.of(activeRule(1, 11)));
        stubEffectiveVersion(11, 21);
        service.execute(baseRequest());
        ArgumentCaptor<MesEsopMatchItemRule> cap = ArgumentCaptor.forClass(MesEsopMatchItemRule.class);
        verify(matchItemRuleMapper).insert(cap.capture());
        MesEsopMatchItemRule stored = cap.getValue();
        List<java.util.Map<String, Object>> dims = snapshotService.parseEvaluationDimensions(stored.getRuleSnapshot());
        assertEquals(12, dims.size());
        java.util.Map<String, Object> product = dims.get(0);
        assertEquals("product", product.get("dimension"));
        assertEquals("7", product.get("inputValue"));
        assertEquals("7", product.get("ruleValue"));
        assertEquals(EsopConstants.MODE_EXACT, product.get("matchMode"));
        assertEquals(EsopConstants.DIM_MATCH, product.get("matchState"));
        assertNotNull(product.get("note"));
        assertEquals(64, stored.getSnapshotHash().length());
        // 旧四段条件快照不被破坏：M12 还原键仍在
        assertTrue(stored.getRuleSnapshot().contains("\"conditions\""));
        assertTrue(stored.getRuleSnapshot().contains("\"interval\""));
    }

    /** 回放恒等：dimensionResults 自落库快照回读重建，不重算 */
    @Test
    void replayRebuildsStructuredDimensionResultsFromSnapshot()
    {
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(7L, 10, NOW)).thenReturn(List.of(activeRule(1, 11)));
        stubEffectiveVersion(11, 21);
        EsopMatchResultVO executed = service.execute(baseRequest());
        ArgumentCaptor<MesEsopMatch> matchCap = ArgumentCaptor.forClass(MesEsopMatch.class);
        verify(matchMapper).insert(matchCap.capture());
        ArgumentCaptor<MesEsopMatchItem> itemCap = ArgumentCaptor.forClass(MesEsopMatchItem.class);
        verify(matchItemMapper).insert(itemCap.capture());
        ArgumentCaptor<MesEsopMatchItemRule> refCap = ArgumentCaptor.forClass(MesEsopMatchItemRule.class);
        verify(matchItemRuleMapper).insert(refCap.capture());

        when(matchMapper.selectById(executed.getMatchId())).thenReturn(matchCap.getValue());
        when(matchItemMapper.selectList(any())).thenReturn(List.of(itemCap.getValue()));
        when(matchItemRuleMapper.selectList(any())).thenReturn(List.of(refCap.getValue()));
        EsopMatchResultVO replayed = service.replay(executed.getMatchId());
        EsopMatchResultVO.CandidateVO cv = replayed.getCandidates().get(0);
        assertEquals(12, cv.getDimensionResults().size());
        assertEquals("product", cv.getDimensionResults().get(0).getDimension());
        assertEquals(EsopConstants.DIM_MATCH, cv.getDimensionResults().get(0).getMatchState());
        assertEquals(12, cv.getHitRules().get(0).getDimensionResults().size());
        // 两次回放恒等（读回的是同一落库段）
        assertEquals(cv.getDimensionResults().get(0).getDescription(),
                service.replay(executed.getMatchId()).getCandidates().get(0)
                        .getDimensionResults().get(0).getDescription());
    }

    /** 解释端点：只读零写、逐维人读行渲染、无段历史行给出口径提示 */
    @Test
    void explanationRendersFromSnapshotReadOnly()
    {
        MesEsopMatch stored = new MesEsopMatch();
        stored.setId(888L);
        stored.setMatchStatus(EsopConstants.MATCH_SUCCESS);
        MesEsopMatchItem item = new MesEsopMatchItem();
        item.setId(889L);
        item.setMatchId(888L);
        item.setSopCode("SOP-11");
        item.setVersionNo("V2");
        item.setCandidateStatus(EsopConstants.CANDIDATE_SELECTED);
        item.setMatchReason("命中 1 条规则");
        MesEsopMatchItemRule ref = new MesEsopMatchItemRule();
        ref.setId(890L);
        ref.setMatchItemId(889L);
        ref.setApplicabilityId(1L);
        ref.setApplicabilityCode("ESOP-RULE-1");
        ref.setIsPrimary(1);
        EsopRuleEvaluator.RuleEvaluation evaluation = new EsopRuleEvaluator()
                .evaluate(activeRule(1, 11), ctxWithProductAndOp());
        ref.setRuleSnapshot(snapshotService.ruleSnapshot(activeRule(1, 11), evaluation));
        when(matchMapper.selectById(888L)).thenReturn(stored);
        when(matchItemMapper.selectList(any())).thenReturn(List.of(item));
        when(matchItemRuleMapper.selectList(any())).thenReturn(List.of(ref));

        EsopMatchResultVO vo = service.explanation(888L);
        assertEquals(12, vo.getCandidates().get(0).getDimensionResults().size());
        assertTrue(vo.getExplanations().stream()
                .anyMatch(e -> e.startsWith("候选[SOP-11#V2]") && e.contains("product=MATCH")));
        // 只读：解释全程零写、不查规则表现行数据
        verify(matchMapper, never()).insert(any(MesEsopMatch.class));
        verify(matchMapper, never()).updateById(any(MesEsopMatch.class));
        verify(matchItemMapper, never()).insert(any(MesEsopMatchItem.class));
        verify(matchItemRuleMapper, never()).insert(any(MesEsopMatchItemRule.class));
        verify(applicabilityMapper, never()).selectMatchCandidates(anyLong(), any(), any());
    }

    @Test
    void explanationOnLegacyRowWithoutEvaluationFallsBackToNotice()
    {
        MesEsopMatch stored = new MesEsopMatch();
        stored.setId(891L);
        stored.setMatchStatus(EsopConstants.MATCH_SUCCESS);
        MesEsopMatchItem item = new MesEsopMatchItem();
        item.setId(892L);
        item.setMatchId(891L);
        item.setSopCode("SOP-11");
        item.setCandidateStatus(EsopConstants.CANDIDATE_SELECTED);
        item.setMatchReason("命中 1 条规则（旧口径文本）");
        MesEsopMatchItemRule ref = new MesEsopMatchItemRule();
        ref.setId(893L);
        ref.setMatchItemId(892L);
        ref.setIsPrimary(1);
        ref.setRuleSnapshot(snapshotService.ruleSnapshot(activeRule(1, 11)));
        when(matchMapper.selectById(891L)).thenReturn(stored);
        when(matchItemMapper.selectList(any())).thenReturn(List.of(item));
        when(matchItemRuleMapper.selectList(any())).thenReturn(List.of(ref));
        EsopMatchResultVO vo = service.explanation(891L);
        assertTrue(vo.getCandidates().get(0).getDimensionResults().isEmpty());
        assertTrue(vo.getExplanations().stream().anyMatch(e -> e.contains("未含逐维判定段")));
    }

    /** TEST 指定规则行链版本：候选集限定该行（允许预演非 ACTIVE），不回退全量候选与兜底 */
    @Test
    void testModePinsSpecifiedRuleRowOnly()
    {
        EsopMatchRequestDTO dto = baseRequest();
        dto.setApplicabilityRowId(55L);
        MesEsopApplicability draftRow = activeRule(55, 11);
        draftRow.setRuleStatus(EsopConstants.RULE_DRAFT);
        when(applicabilityMapper.selectById(55L)).thenReturn(draftRow);
        stubEffectiveVersion(11, 21);
        EsopMatchResultVO vo = service.test(dto);
        assertEquals(EsopConstants.MATCH_SUCCESS, vo.getMatchStatus());
        assertTrue(vo.getExplanations().stream().anyMatch(e -> e.contains("指定规则行链版本重算（仅 TEST")));
        verify(applicabilityMapper, never()).selectMatchCandidates(anyLong(), any(), any());
        verify(applicabilityMapper, never()).selectConfiguredSopIds(anyLong(), any());
    }

    @Test
    void testModePinnedMissingRowStaysEmptyWithoutFallback()
    {
        EsopMatchRequestDTO dto = baseRequest();
        dto.setApplicabilityRowId(99L);
        when(applicabilityMapper.selectById(99L)).thenReturn(null);
        when(portProvider.getIfAvailable()).thenReturn(null);
        EsopMatchResultVO vo = service.test(dto);
        assertEquals(EsopConstants.MATCH_EMPTY, vo.getMatchStatus());
        assertTrue(vo.getExplanations().stream().anyMatch(e -> e.contains("指定规则行不存在")));
        verify(applicabilityMapper, never()).selectConfiguredSopIds(anyLong(), any());
    }

    /** FORMAL 忽略指定版本参数并给出解释（Z05 动作口径不可混） */
    @Test
    void formalIgnoresPinnedRowWithNotice()
    {
        EsopMatchRequestDTO dto = baseRequest();
        dto.setApplicabilityRowId(55L);
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(7L, 10, NOW)).thenReturn(List.of(activeRule(1, 11)));
        stubEffectiveVersion(11, 21);
        EsopMatchResultVO vo = service.execute(dto);
        assertEquals(EsopConstants.MATCH_SUCCESS, vo.getMatchStatus());
        assertTrue(vo.getExplanations().stream().anyMatch(e -> e.contains("正式匹配忽略该参数")));
        assertFalse(vo.getExplanations().stream().anyMatch(e -> e.contains("指定规则行链版本重算")));
        verify(applicabilityMapper, never()).selectById(55L);
    }

    /** FE-03 §七 契约端点：/candidates 返回全部候选（含未入选），只读零写、不重算 */
    @Test
    void candidatesEndpointReturnsAllCandidatesReadOnly()
    {
        MesEsopMatch stored = new MesEsopMatch();
        stored.setId(881L);
        stored.setMatchStatus(EsopConstants.MATCH_SUCCESS);
        stored.setCandidateCount(2);
        stored.setSelectedCount(1);
        MesEsopMatchItem selected = new MesEsopMatchItem();
        selected.setId(882L);
        selected.setMatchId(881L);
        selected.setSopCode("SOP-11");
        selected.setCandidateStatus(EsopConstants.CANDIDATE_SELECTED);
        MesEsopMatchItem missing = new MesEsopMatchItem();
        missing.setId(883L);
        missing.setMatchId(881L);
        missing.setSopCode("SOP-12");
        missing.setCandidateStatus(EsopConstants.CANDIDATE_MISSING);
        when(matchMapper.selectById(881L)).thenReturn(stored);
        when(matchItemMapper.selectList(any())).thenReturn(List.of(selected, missing));
        when(matchItemRuleMapper.selectList(any())).thenReturn(List.of());

        List<EsopMatchResultVO.CandidateVO> candidates = service.candidates(881L);
        assertEquals(2, candidates.size());
        assertEquals(List.of("SELECTED", "MISSING"),
                candidates.stream().map(EsopMatchResultVO.CandidateVO::getCandidateStatus).toList());
        verify(matchMapper, never()).insert(any(MesEsopMatch.class));
        verify(matchItemMapper, never()).insert(any(MesEsopMatchItem.class));
        verify(matchItemRuleMapper, never()).insert(any(MesEsopMatchItemRule.class));
        verify(applicabilityMapper, never()).selectMatchCandidates(anyLong(), any(), any());
    }

    /** FE-03 §七 契约端点：/snapshot 与 /replay 恒等（只读快照回放，不 join 现行规则） */
    @Test
    void snapshotEndpointReplaysIdenticallyReadOnly()
    {
        MesEsopMatch stored = new MesEsopMatch();
        stored.setId(884L);
        stored.setMatchStatus(EsopConstants.MATCH_SUCCESS);
        stored.setSnapshotHash("HASH-1");
        stored.setContextSnapshot("{\"productId\":7}");
        MesEsopMatchItem item = new MesEsopMatchItem();
        item.setId(885L);
        item.setMatchId(884L);
        item.setSopCode("SOP-11");
        item.setCandidateStatus(EsopConstants.CANDIDATE_SELECTED);
        when(matchMapper.selectById(884L)).thenReturn(stored);
        when(matchItemMapper.selectList(any())).thenReturn(List.of(item));
        when(matchItemRuleMapper.selectList(any())).thenReturn(List.of());

        EsopMatchResultVO snapshot = service.snapshot(884L);
        EsopMatchResultVO replay = service.replay(884L);
        assertEquals(snapshot.getMatchId(), replay.getMatchId());
        assertEquals("HASH-1", snapshot.getSnapshotHash());
        assertEquals(snapshot.getCandidates().size(), replay.getCandidates().size());
        verify(matchMapper, never()).insert(any(MesEsopMatch.class));
        verify(matchMapper, never()).updateById(any(MesEsopMatch.class));
        verify(applicabilityMapper, never()).selectMatchCandidates(anyLong(), any(), any());
    }

    private static EsopMatchContext ctxWithProductAndOp()
    {
        EsopMatchContext ctx = new EsopMatchContext();
        ctx.setProductId(7L);
        ctx.setOperationSeq(10);
        ctx.setContextTime(NOW);
        return ctx;
    }
}
