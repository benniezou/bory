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
import com.bory.common.exception.ServiceException;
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
import com.bory.mes.production.service.esop.EsopMatchResolver;
import com.bory.mes.production.service.esop.EsopRuleEvaluator;
import com.bory.mes.production.service.esop.EsopSnapshotService;

import org.apache.ibatis.builder.MapperBuilderAssistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 匹配服务守卫：request_key 幂等（同键重放零写 Z06）、回放快照恒等（只读不重算）、
 * 首日兜底三情况（G02）、安全缺失不得豁免、正式落库三件套。
 */
class EsopMatchServiceGuardTest
{
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 28, 10, 0, 0);

    private MesEsopMatchMapper matchMapper;
    private MesEsopMatchItemMapper matchItemMapper;
    private MesEsopMatchItemRuleMapper matchItemRuleMapper;
    private MesEsopApplicabilityMapper applicabilityMapper;
    private ObjectProvider<SopContentQueryPort> portProvider;
    private SopContentQueryPort port;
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
        service = new EsopMatchServiceImpl(matchMapper, matchItemMapper, matchItemRuleMapper,
                applicabilityMapper, mock(MesEsopExecutionMapper.class),
                mock(ProductionWorkReportMapper.class), mock(ProductionOrderMapper.class),
                portProvider, new EsopContextValidator(), new EsopRuleEvaluator(),
                new EsopMatchResolver(), new EsopSnapshotService());
        // 落库 id 回填模拟（真实环境由雪花 + MP 完成）
        AtomicLong seq = new AtomicLong(9000);
        when(matchMapper.insert(any(MesEsopMatch.class))).thenAnswer(inv -> {
            inv.getArgument(0, MesEsopMatch.class).setId(seq.incrementAndGet());
            return 1;
        });
        when(matchItemMapper.insert(any(MesEsopMatchItem.class))).thenAnswer(inv -> {
            inv.getArgument(0, MesEsopMatchItem.class).setId(seq.incrementAndGet());
            return 1;
        });
        when(matchItemRuleMapper.insert(any(MesEsopMatchItemRule.class))).thenReturn(1);
    }

    private static EsopMatchRequestDTO baseRequest()
    {
        EsopMatchRequestDTO dto = new EsopMatchRequestDTO();
        dto.setRequestKey("RK-FORMAL-1");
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

    private void stubEffectiveVersion(long sopId, long versionId, int safetyFlag)
    {
        when(portProvider.getIfAvailable()).thenReturn(port);
        SopMasterSummary m = new SopMasterSummary();
        m.setSopId(sopId);
        m.setSopCode("SOP-" + sopId);
        m.setSopName("装配SOP");
        m.setSafetyFlag(safetyFlag);
        when(port.findMaster(sopId)).thenReturn(m);
        SopVersionView v = new SopVersionView();
        v.setVersionId(versionId);
        v.setVersionNo("V2");
        v.setVersionStatus("EFFECTIVE");
        v.setEffectiveTime(NOW.minusDays(2));
        v.setExpireTime(null);
        when(port.findCurrentEffectiveVersion(sopId, NOW)).thenReturn(v);
    }

    @Test
    void formalExecutePersistsChainWithSnapshots()
    {
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(7L, 10, NOW)).thenReturn(List.of(activeRule(1, 11)));
        stubEffectiveVersion(11, 21, 0);
        EsopMatchResultVO vo = service.execute(baseRequest());
        assertEquals(EsopConstants.MATCH_SUCCESS, vo.getMatchStatus());
        assertNotNull(vo.getMatchId());
        ArgumentCaptor<MesEsopMatch> matchCap = ArgumentCaptor.forClass(MesEsopMatch.class);
        verify(matchMapper).insert(matchCap.capture());
        MesEsopMatch stored = matchCap.getValue();
        assertEquals(EsopConstants.REQUEST_FORMAL, stored.getMatchMode());
        assertEquals(EsopConstants.MATCH_RULE_VERSION, stored.getMatchRuleVersion());
        assertNotNull(stored.getContextSnapshot());
        assertEquals(64, stored.getSnapshotHash().length());
        assertEquals(EsopConstants.SNAPSHOT_SCHEMA_VERSION, stored.getSnapshotSchemaVersion());
        ArgumentCaptor<MesEsopMatchItem> itemCap = ArgumentCaptor.forClass(MesEsopMatchItem.class);
        verify(matchItemMapper).insert(itemCap.capture());
        assertEquals(EsopConstants.CANDIDATE_SELECTED, itemCap.getValue().getCandidateStatus());
        assertNotNull(itemCap.getValue().getVersionSnapshot());
        verify(matchItemRuleMapper).insert(any(MesEsopMatchItemRule.class));
    }

    @Test
    void sameRequestKeyReplayIsIdempotentZeroWrites()
    {
        MesEsopMatch stored = new MesEsopMatch();
        stored.setId(555L);
        stored.setRequestKey("RK-FORMAL-1");
        stored.setMatchMode(EsopConstants.REQUEST_FORMAL);
        stored.setMatchStatus(EsopConstants.MATCH_SUCCESS);
        stored.setContextSnapshot("{\"frozen\":true}");
        stored.setSnapshotHash("H".repeat(64));
        stored.setSnapshotSchemaVersion(EsopConstants.SNAPSHOT_SCHEMA_VERSION);
        when(matchMapper.selectOne(any())).thenReturn(stored);
        EsopMatchResultVO vo = service.execute(baseRequest());
        assertEquals(555L, vo.getMatchId());
        assertEquals("{\"frozen\":true}", vo.getInputSnapshot());
        // 同键重放零写
        verify(matchMapper, never()).insert(any(MesEsopMatch.class));
        verify(matchItemMapper, never()).insert(any(MesEsopMatchItem.class));
        verify(matchItemRuleMapper, never()).insert(any(MesEsopMatchItemRule.class));
    }

    @Test
    void formalWithoutRequestKeyRejected()
    {
        EsopMatchRequestDTO dto = baseRequest();
        dto.setRequestKey(null);
        assertThrows(ServiceException.class, () -> service.execute(dto));
    }

    @Test
    void replayReturnsStoredSnapshotIdentityReadOnly()
    {
        MesEsopMatch stored = new MesEsopMatch();
        stored.setId(777L);
        stored.setMatchStatus(EsopConstants.MATCH_CONFLICT);
        stored.setContextSnapshot("SNAP-RAW");
        stored.setSnapshotHash("A".repeat(64));
        stored.setSnapshotSchemaVersion(EsopConstants.SNAPSHOT_SCHEMA_VERSION);
        when(matchMapper.selectById(777L)).thenReturn(stored);
        when(matchItemMapper.selectList(any())).thenReturn(List.of());
        EsopMatchResultVO first = service.replay(777L);
        EsopMatchResultVO second = service.replay(777L);
        // 回放恒等：两次返回的快照三件套完全一致，且全程零写、不重算
        assertEquals(first.getInputSnapshot(), second.getInputSnapshot());
        assertEquals(first.getSnapshotHash(), second.getSnapshotHash());
        assertEquals("SNAP-RAW", second.getInputSnapshot());
        assertEquals(EsopConstants.MATCH_CONFLICT, second.getMatchStatus());
        verify(matchMapper, never()).insert(any(MesEsopMatch.class));
        verify(matchMapper, never()).updateById(any(MesEsopMatch.class));
        verify(applicabilityMapper, never()).selectMatchCandidates(anyLong(), any(), any());
    }

    @Test
    void fallbackCase1NeverConfiguredEmpty()
    {
        EsopMatchRequestDTO dto = baseRequest();
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(any(), any(), any())).thenReturn(List.of());
        when(applicabilityMapper.selectConfiguredSopIds(any(), any())).thenReturn(List.of());
        when(portProvider.getIfAvailable()).thenReturn(null);
        EsopMatchResultVO vo = service.execute(dto);
        assertEquals(EsopConstants.MATCH_EMPTY, vo.getMatchStatus());
        assertTrue(vo.getExplanations().stream().anyMatch(e -> e.contains("从未配置")));
    }

    @Test
    void fallbackCase2HistoryConfiguredEntersAsFallbackSelected()
    {
        EsopMatchRequestDTO dto = baseRequest();
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(any(), any(), any())).thenReturn(List.of());
        when(applicabilityMapper.selectConfiguredSopIds(7L, 10)).thenReturn(List.of(11L));
        stubEffectiveVersion(11, 21, 0);
        EsopMatchResultVO vo = service.execute(dto);
        assertEquals(EsopConstants.MATCH_SUCCESS, vo.getMatchStatus());
        ArgumentCaptor<MesEsopMatchItem> cap = ArgumentCaptor.forClass(MesEsopMatchItem.class);
        verify(matchItemMapper).insert(cap.capture());
        assertEquals(EsopConstants.CANDIDATE_SELECTED, cap.getValue().getCandidateStatus());
        assertEquals(1, cap.getValue().getFallbackFlag());
        assertTrue(vo.getExplanations().stream().anyMatch(e -> e.contains("兜底")));
    }

    @Test
    void fallbackCase3IncompleteContextPersisted()
    {
        EsopMatchRequestDTO dto = baseRequest();
        dto.setProductId(null);
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(any(), any(), any())).thenReturn(List.of());
        EsopMatchResultVO vo = service.execute(dto);
        assertEquals(EsopConstants.MATCH_INCOMPLETE, vo.getMatchStatus());
        assertEquals("CONTEXT_REQUIRED_MISSING", vo.getErrorCode());
        // 缺 productId 不得解释成 ANY（INCOMPLETE_CONTEXT 落库留痕）
        ArgumentCaptor<MesEsopMatch> cap = ArgumentCaptor.forClass(MesEsopMatch.class);
        verify(matchMapper).insert(cap.capture());
        assertTrue(cap.getValue().getErrorMessage().contains("productId"));
        verify(matchItemMapper, never()).insert(any(MesEsopMatchItem.class));
    }

    @Test
    void safetyMissingCandidateNotExempted()
    {
        EsopMatchRequestDTO dto = baseRequest();
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(7L, 10, NOW)).thenReturn(List.of(activeRule(1, 11)));
        // 端口在但无有效版本 → MISSING；主档 safetyFlag=1 → 安全必需
        when(portProvider.getIfAvailable()).thenReturn(port);
        SopMasterSummary m = new SopMasterSummary();
        m.setSopId(11L);
        m.setSopCode("SOP-11");
        m.setSopName("安全SOP");
        m.setSafetyFlag(1);
        when(port.findMaster(11L)).thenReturn(m);
        when(port.findCurrentEffectiveVersion(11L, NOW)).thenReturn(null);
        EsopMatchResultVO vo = service.execute(dto);
        ArgumentCaptor<MesEsopMatchItem> cap = ArgumentCaptor.forClass(MesEsopMatchItem.class);
        verify(matchItemMapper).insert(cap.capture());
        assertEquals(EsopConstants.CANDIDATE_MISSING, cap.getValue().getCandidateStatus());
        assertEquals(1, cap.getValue().getSafetyMandatoryFlag());
        assertEquals(EsopConstants.MATCH_EMPTY, vo.getMatchStatus());
        // 安全类缺失不得判豁免：解释必须显式给出现场指令
        assertTrue(vo.getExplanations().stream().anyMatch(e -> e.contains("不得按豁免放行")));
    }

    @Test
    void testModeAlwaysUsesFreshKeyAndPersistsAudit()
    {
        EsopMatchRequestDTO dto = baseRequest();
        when(matchMapper.selectOne(any())).thenReturn(null);
        when(applicabilityMapper.selectMatchCandidates(any(), any(), any())).thenReturn(List.of());
        when(applicabilityMapper.selectConfiguredSopIds(any(), any())).thenReturn(List.of());
        when(portProvider.getIfAvailable()).thenReturn(null);
        EsopMatchResultVO vo = service.test(dto);
        ArgumentCaptor<MesEsopMatch> cap = ArgumentCaptor.forClass(MesEsopMatch.class);
        verify(matchMapper).insert(cap.capture());
        assertTrue(cap.getValue().getRequestKey().startsWith("TEST-"));
        assertEquals(EsopConstants.REQUEST_TEST, cap.getValue().getMatchMode());
        assertEquals(EsopConstants.MATCH_EMPTY, vo.getMatchStatus());
    }
}
