package com.bory.sop.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Date;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopReview;
import com.bory.sop.domain.SopReviewPolicy;
import com.bory.sop.domain.SopReviewPolicyStage;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopReviewDecision;
import com.bory.sop.mapper.SopReviewMapper;
import com.bory.sop.mapper.SopReviewPolicyMapper;
import com.bory.sop.mapper.SopReviewPolicyStageMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.support.SopConstants;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 审核守卫测试（§5）：审核人≠提交人、多阶段顺序、末阶段通过写 approved_time、
 * 驳回回 DRAFT、策略三层解析与快照冻结、DEFAULT 保留字防护。
 */
class SopReviewGuardTest
{
    private static final String TWO_STAGE_SNAPSHOT = """
            {"policyId":"800","policyCode":"STD-2S","stageCount":2,"stages":[\
            {"stageNo":1,"stageCode":"CONTENT","reviewerRole":"sop_editor","mustAllPass":1,"allowSkip":0},\
            {"stageNo":2,"stageCode":"DEPT","reviewerRole":"dept_head","mustAllPass":1,"allowSkip":0}],\
            "snapshotTime":1735000000000}""";

    private SopReviewMapper reviewMapper;

    private SopVersionMapper versionMapper;

    private SopReviewServiceImpl reviewService;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopReview.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopVersion.class);
        reviewMapper = mock(SopReviewMapper.class);
        versionMapper = mock(SopVersionMapper.class);
        reviewService = new SopReviewServiceImpl();
        inject(reviewService, "reviewMapper", reviewMapper);
        inject(reviewService, "versionMapper", versionMapper);
    }

    @Test
    void reviewerMustNotBeSubmitter()
    {
        when(versionMapper.selectById(1L)).thenReturn(reviewingVersion(1L, 9L));
        when(reviewMapper.selectList(any())).thenReturn(List.of());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> reviewService.decide(1L, decision("APPROVED", "ok"), 9L, Set.of("sop_editor")));
        assertTrue(ex.getMessage().contains("提交人"));
    }

    @Test
    void outOfOrderStageApprovalRejected()
    {
        when(versionMapper.selectById(1L)).thenReturn(reviewingVersion(1L, 9L));
        // 本轮仅有占位行 + CONTENT 阶段已通过 → 当前阶段是 DEPT
        when(reviewMapper.selectList(any())).thenReturn(List.of(
                placeholder(), approved("CONTENT", 1)));
        // dept_head 审核人先审 DEPT 是合法顺序；sop_editor 想再审第 2 阶段不允许（阶段不匹配）
        assertThrows(ServiceException.class,
                () -> reviewService.decide(1L, decision("APPROVED", "再看一下"), 20L, Set.of("sop_editor")));
    }

    @Test
    void lastStageApprovalKeepsReviewingButStampsApprovedTime()
    {
        when(versionMapper.selectById(1L)).thenReturn(reviewingVersion(1L, 9L));
        when(reviewMapper.selectList(any())).thenReturn(List.of(
                placeholder(), approved("CONTENT", 1)));
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);

        reviewService.decide(1L, decision("APPROVED", "部门确认"), 20L, Set.of("dept_head"));

        verify(reviewMapper).insert(any(SopReview.class));
        ArgumentCaptor<SopVersion> patch = ArgumentCaptor.forClass(SopVersion.class);
        verify(versionMapper).updateById(patch.capture());
        // I3：审核通过不改变状态（发布是独立命令），仅盖章 approved_time
        assertEquals(null, patch.getValue().getVersionStatus());
        assertNotNull(patch.getValue().getApprovedTime());
    }

    @Test
    void rejectMovesVersionBackToDraft()
    {
        when(versionMapper.selectById(1L)).thenReturn(reviewingVersion(1L, 9L));
        when(reviewMapper.selectList(any())).thenReturn(List.of(placeholder()));
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);

        reviewService.decide(1L, decision("REJECTED", "参数上限错误"), 20L, Set.of("sop_editor"));

        ArgumentCaptor<SopVersion> patch = ArgumentCaptor.forClass(SopVersion.class);
        verify(versionMapper).updateById(patch.capture());
        assertEquals("DRAFT", patch.getValue().getVersionStatus());
    }

    @Test
    void rejectWithoutCommentRejected()
    {
        when(versionMapper.selectById(1L)).thenReturn(reviewingVersion(1L, 9L));
        when(reviewMapper.selectList(any())).thenReturn(List.of(placeholder()));
        assertThrows(ServiceException.class,
                () -> reviewService.decide(1L, decision("RETURNED", null), 20L, Set.of("sop_editor")));
    }

    @Test
    void duplicateDecisionBySameReviewerInSameStageRejected()
    {
        when(versionMapper.selectById(1L)).thenReturn(reviewingVersion(1L, 9L));
        // 同一轮同一阶段同一审核人已有结论（uk_sop_review_dedup 的应用层镜像）
        when(reviewMapper.selectList(any())).thenReturn(List.of(
                placeholder(), decided("CONTENT", 1, 20L, SopConstants.REVIEW_RETURNED, "参数存疑")));
        assertThrows(ServiceException.class,
                () -> reviewService.decide(1L, decision("APPROVED", "重复"), 20L, Set.of("sop_editor")));
    }

    // ---------------- 策略三层解析 + 快照冻结 ----------------

    @Test
    void policyResolutionFallsThroughThreeLayers()
    {
        SopReviewPolicyMapper policyMapper = mock(SopReviewPolicyMapper.class);
        SopReviewPolicyStageMapper stageMapper = mock(SopReviewPolicyStageMapper.class);
        SopReviewPolicyServiceImpl policyService = new SopReviewPolicyServiceImpl();
        inject(policyService, "policyMapper", policyMapper);
        inject(policyService, "stageMapper", stageMapper);

        SopMaster master = new SopMaster();
        master.setCategoryId(7L);
        master.setRiskLevel("HIGH");

        // ① 分类×风险命中
        SopReviewPolicy exact = new SopReviewPolicy();
        exact.setId(1L);
        when(policyMapper.selectOne(any(), anyBoolean())).thenReturn(exact);
        assertEquals(Long.valueOf(1L), policyService.resolveFor(master).getId());

        // ②/③ 前层 miss 后命中 DEFAULT
        when(policyMapper.selectOne(any(), anyBoolean())).thenReturn(null, null, defaultPolicy());
        assertEquals(SopConstants.POLICY_DEFAULT, policyService.resolveFor(master).getPolicyCode());

        // 三层全 miss → 拒绝提交（生成管理待办的口径由异常消息承载）
        when(policyMapper.selectOne(any(), anyBoolean())).thenReturn(null);
        assertThrows(ServiceException.class, () -> policyService.resolveFor(master));
    }

    @Test
    void snapshotJsonFreezesStageIdentityFields()
    {
        SopReviewPolicyStageMapper stageMapper = mock(SopReviewPolicyStageMapper.class);
        SopReviewPolicyServiceImpl policyService = new SopReviewPolicyServiceImpl();
        inject(policyService, "policyMapper", mock(SopReviewPolicyMapper.class));
        inject(policyService, "stageMapper", stageMapper);

        SopReviewPolicy policy = new SopReviewPolicy();
        policy.setId(800L);
        policy.setPolicyCode("STD-2S");
        policy.setStageCount(2);
        SopReviewPolicyStage s1 = stage(1, "CONTENT", "sop_editor");
        SopReviewPolicyStage s2 = stage(2, "DEPT", "dept_head");
        String json = policyService.buildSnapshotJson(policy, List.of(s2, s1));
        // 冻结内容含角色/顺序/跳过位，乱序入参也按 stageNo 排好
        assertTrue(json.indexOf("CONTENT") < json.indexOf("DEPT"));
        assertTrue(json.contains("sop_editor") && json.contains("dept_head"));
        assertTrue(json.contains("\"stageCount\":2"));
    }

    @Test
    void defaultCodeReservedAndStageCountMustMatch()
    {
        SopReviewPolicyMapper policyMapper = mock(SopReviewPolicyMapper.class);
        SopReviewPolicyServiceImpl policyService = new SopReviewPolicyServiceImpl();
        inject(policyService, "policyMapper", policyMapper);
        inject(policyService, "stageMapper", mock(SopReviewPolicyStageMapper.class));

        SopReviewPolicy def = new SopReviewPolicy();
        def.setPolicyCode(SopConstants.POLICY_DEFAULT);
        def.setStageCount(1);
        assertThrows(ServiceException.class,
                () -> policyService.save(def, List.of(stage(1, "CONTENT", "sop_editor")), 1L));

        SopReviewPolicy mismatch = new SopReviewPolicy();
        mismatch.setPolicyCode("X");
        mismatch.setStageCount(3);
        assertThrows(ServiceException.class,
                () -> policyService.save(mismatch, List.of(stage(1, "CONTENT", "sop_editor")), 1L));
    }

    // ---------------- fixtures ----------------

    private static SopReviewPolicy defaultPolicy()
    {
        SopReviewPolicy p = new SopReviewPolicy();
        p.setId(2L);
        p.setPolicyCode(SopConstants.POLICY_DEFAULT);
        return p;
    }

    private static SopReviewPolicyStage stage(int no, String code, String role)
    {
        SopReviewPolicyStage s = new SopReviewPolicyStage();
        s.setStageNo(no);
        s.setStageCode(code);
        s.setReviewerRole(role);
        s.setMustAllPass(1);
        s.setAllowSkip(0);
        return s;
    }

    private static SopVersion reviewingVersion(Long id, Long submittedBy)
    {
        SopVersion v = new SopVersion();
        v.setId(id);
        v.setSopId(50L);
        v.setVersionStatus("REVIEWING");
        v.setSubmittedBy(submittedBy);
        v.setContentHash("HASH");
        v.setVersion(0);
        return v;
    }

    private static SopReview placeholder()
    {
        SopReview r = new SopReview();
        r.setVersionId(1L);
        r.setReviewRound(1);
        r.setReviewOrder(0);
        r.setReviewStage("CONTENT");
        r.setReviewResult(SopConstants.SUBMITTED);
        r.setPolicySnapshot(TWO_STAGE_SNAPSHOT);
        r.setSnapshotId(900L);
        r.setPolicyId(800L);
        r.setReviewerId(9L);
        return r;
    }

    private static SopReview approved(String stage, int order)
    {
        return approved(stage, order, 20L);
    }

    private static SopReview approved(String stage, int order, Long reviewerId)
    {
        return decided(stage, order, reviewerId, SopConstants.REVIEW_APPROVED, "通过");
    }

    private static SopReview decided(String stage, int order, Long reviewerId, String result, String comment)
    {
        SopReview r = new SopReview();
        r.setVersionId(1L);
        r.setReviewRound(1);
        r.setReviewOrder(order);
        r.setReviewStage(stage);
        r.setReviewResult(result);
        r.setReviewComment(comment);
        r.setReviewerId(reviewerId);
        return r;
    }

    private static SopReviewDecision decision(String result, String comment)
    {
        SopReviewDecision d = new SopReviewDecision();
        d.setResult(result);
        d.setComment(comment);
        return d;
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
