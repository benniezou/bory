package com.bory.mes.production.service.esop;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.mes.production.domain.MesEsopApplicability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 归并/四态/冲突 OBSERVE 矩阵 + 左闭右开边界（§8.1 步骤6-8，M07/M08/M13/Y02/Y11）。
 */
class EsopMatchResolverGuardTest
{
    private final EsopMatchResolver resolver = new EsopMatchResolver();

    private static final LocalDateTime T = LocalDateTime.of(2026, 12, 28, 10, 0, 0);

    private static MesEsopApplicability rule(long id, long sopId, int priority)
    {
        MesEsopApplicability r = new MesEsopApplicability();
        r.setId(id);
        r.setApplicabilityCode("ESOP-RULE-" + id);
        r.setVersionSeq(1);
        r.setSopId(sopId);
        r.setPriority(priority);
        r.setEffectiveTime(T.minusDays(1));
        return r;
    }

    private static EsopMatchResolver.Hit hit(MesEsopApplicability r, ResolvedSopVersion v, boolean fallback)
    {
        return new EsopMatchResolver.Hit(r, EsopRuleEvaluator.RuleEvaluation.fallbackEvaluation(), v, fallback);
    }

    private static ResolvedSopVersion version(long versionId, String no, String status,
            LocalDateTime eff, LocalDateTime exp, Integer safetyFlag)
    {
        ResolvedSopVersion v = new ResolvedSopVersion();
        v.setVersionId(versionId);
        v.setVersionNo(no);
        v.setVersionStatus(status);
        v.setVersionEffectiveTime(eff);
        v.setVersionExpireTime(exp);
        v.setSafetyFlag(safetyFlag);
        v.setSopCode("SOP-V" + versionId);
        return v;
    }

    @Test
    void sameSopSameVersionMergesToOneCandidate()
    {
        ResolvedSopVersion v = version(21, "V3", "EFFECTIVE", T.minusDays(2), null, 0);
        EsopMatchResolver.Resolution res = resolver.resolve(List.of(
                hit(rule(1, 11, 0), v, false),
                hit(rule(2, 11, 5), v, false)), T);
        assertEquals(1, res.getCandidates().size());
        EsopMatchResolver.Candidate c = res.getCandidates().get(0);
        assertEquals(EsopConstants.CANDIDATE_SELECTED, c.getCandidateStatus());
        assertTrue(c.isDuplicateMergedFlag());
        assertEquals(2, c.getMatchedRuleCount());
        // 主命中规则：priority 高者胜出（精确维度数相同场景）
        assertEquals(2L, c.getPrimaryRule().getId());
        assertEquals(1, res.getSelectedCount());
        assertFalse(res.isHasConflict());
    }

    @Test
    void sameSopDifferentVersionsBecomesConflictObserve()
    {
        EsopMatchResolver.Resolution res = resolver.resolve(List.of(
                hit(rule(1, 11, 0), version(21, "V1", "EFFECTIVE", T.minusDays(9), null, 0), false),
                hit(rule(2, 11, 0), version(22, "V2", "EFFECTIVE", T.minusDays(2), null, 0), false)), T);
        assertEquals(2, res.getCandidates().size());
        assertEquals(2, res.getConflictCount());
        assertEquals(0, res.getSelectedCount());
        for (EsopMatchResolver.Candidate c : res.getCandidates())
        {
            assertEquals(EsopConstants.CANDIDATE_VERSION_CONFLICT, c.getCandidateStatus());
            // 首期 OBSERVE：两版都保留、只提示不阻断（M13/D13）
            assertTrue(c.getMatchReason().contains("OBSERVE"));
        }
    }

    @Test
    void differentSopsBothSelectedNotConflict()
    {
        EsopMatchResolver.Resolution res = resolver.resolve(List.of(
                hit(rule(1, 11, 0), version(21, "V1", "EFFECTIVE", null, null, 0), false),
                hit(rule(2, 12, 0), version(31, "V1", "EFFECTIVE", null, null, 1), false)), T);
        assertEquals(2, res.getSelectedCount());
        assertEquals(0, res.getConflictCount());
        // 安全必需为独立正交标记，不参与四态
        assertTrue(res.getCandidates().stream().anyMatch(EsopMatchResolver.Candidate::isSafetyMandatoryFlag));
    }

    @Test
    void nullVersionIsMissingDanglingNotBlocking()
    {
        EsopMatchResolver.Resolution res = resolver.resolve(List.of(
                hit(rule(1, 11, 0), null, false)), T);
        assertEquals(EsopConstants.CANDIDATE_MISSING, res.getCandidates().get(0).getCandidateStatus());
        assertEquals(0, res.getSelectedCount());
    }

    @Test
    void nonEffectiveVersionRejectedDualInsurance()
    {
        EsopMatchResolver.Resolution res = resolver.resolve(List.of(
                hit(rule(1, 11, 0), version(21, "V1", "DEPRECATED", null, null, 0), false)), T);
        assertEquals(EsopConstants.CANDIDATE_REJECTED, res.getCandidates().get(0).getCandidateStatus());
        assertTrue(res.getCandidates().get(0).getMatchReason().contains("双保险"));
    }

    @Test
    void versionIntervalIsLeftClosedRightOpen()
    {
        // 下边界闭：t == effective → 覆盖
        EsopMatchResolver.Resolution closed = resolver.resolve(List.of(
                hit(rule(1, 11, 0), version(21, "V1", "EFFECTIVE", T, T.plusDays(1), 0), false)), T);
        assertEquals(EsopConstants.CANDIDATE_SELECTED, closed.getCandidates().get(0).getCandidateStatus());
        // 上边界开：t == expire → 不覆盖（Y11/M10）
        EsopMatchResolver.Resolution opened = resolver.resolve(List.of(
                hit(rule(1, 11, 0), version(21, "V1", "EFFECTIVE", T.minusDays(1), T, 0), false)), T);
        assertEquals(EsopConstants.CANDIDATE_REJECTED, opened.getCandidates().get(0).getCandidateStatus());
    }

    @Test
    void fallbackFlagIsOrthogonalAndReasoned()
    {
        EsopMatchResolver.Resolution res = resolver.resolve(List.of(
                hit(rule(1, 11, 0), version(21, "V1", "EFFECTIVE", null, null, 0), true)), T);
        EsopMatchResolver.Candidate c = res.getCandidates().get(0);
        assertTrue(c.isFallbackFlag());
        assertEquals(EsopConstants.CANDIDATE_SELECTED, c.getCandidateStatus());
        assertTrue(c.getMatchReason().contains("兜底"));
    }
}
