package com.bory.sop.service.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJson;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopReviewPolicy;
import com.bory.sop.domain.SopReviewPolicyStage;
import com.bory.sop.mapper.SopReviewPolicyMapper;
import com.bory.sop.mapper.SopReviewPolicyStageMapper;
import com.bory.sop.service.ISopReviewPolicyService;
import com.bory.sop.support.SopCanonicalContent;
import com.bory.sop.support.SopConstants;

/**
 * 审核策略服务实现（§5）：三层解析——① 分类×风险精确 ② 仅分类（风险通配）③ DEFAULT 兜底；
 * 三层都查不到拒绝提交（管理待办由通知侧承接）。DEFAULT 策略必须预置（G3 纪律，见 02 种子）。
 */
@Service
public class SopReviewPolicyServiceImpl implements ISopReviewPolicyService
{
    @Autowired
    private SopReviewPolicyMapper policyMapper;

    @Autowired
    private SopReviewPolicyStageMapper stageMapper;

    @Override
    public IPage<SopReviewPolicy> page(int pageNum, int pageSize)
    {
        Page<SopReviewPolicy> page = new Page<>(Math.max(pageNum, 1),
                Math.min(Math.max(pageSize, 1), SopConstants.MAX_PAGE_SIZE));
        return policyMapper.selectPage(page, Wrappers.<SopReviewPolicy>lambdaQuery()
                .orderByDesc(SopReviewPolicy::getId));
    }

    @Override
    public List<SopReviewPolicyStage> listStages(Long policyId)
    {
        return stageMapper.selectList(Wrappers.<SopReviewPolicyStage>lambdaQuery()
                .eq(SopReviewPolicyStage::getPolicyId, policyId)
                .orderByAsc(SopReviewPolicyStage::getStageNo));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(SopReviewPolicy policy, List<SopReviewPolicyStage> stages, Long operatorId)
    {
        validate(policy, stages);
        policy.setId(null);
        if (policy.getStatus() == null || policy.getStatus().isBlank())
        {
            policy.setStatus(SopConstants.ENABLED);
        }
        if (SopConstants.POLICY_DEFAULT.equals(policy.getPolicyCode()))
        {
            throw new ServiceException("DEFAULT 编码为兜底策略保留字，不允许新建");
        }
        policyMapper.insert(policy);
        insertStages(policy.getId(), stages);
        return policy.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SopReviewPolicy policy, List<SopReviewPolicyStage> stages, Long operatorId)
    {
        SopReviewPolicy current = policyMapper.selectById(policy.getId());
        if (current == null)
        {
            throw new ServiceException("审核策略不存在: " + policy.getId());
        }
        validate(policy, stages);
        policyMapper.updateById(policy);
        stageMapper.delete(Wrappers.<SopReviewPolicyStage>lambdaQuery()
                .eq(SopReviewPolicyStage::getPolicyId, policy.getId()));
        insertStages(policy.getId(), stages);
    }

    @Override
    public SopReviewPolicy resolveFor(SopMaster master)
    {
        // ① 分类 × 风险 精确匹配
        SopReviewPolicy hit = findEnabled(Wrappers.<SopReviewPolicy>lambdaQuery()
                .eq(SopReviewPolicy::getCategoryId, master.getCategoryId())
                .eq(SopReviewPolicy::getRiskLevel, master.getRiskLevel()));
        // ② 仅分类匹配（风险通配）
        if (hit == null)
        {
            hit = findEnabled(Wrappers.<SopReviewPolicy>lambdaQuery()
                    .eq(SopReviewPolicy::getCategoryId, master.getCategoryId())
                    .isNull(SopReviewPolicy::getRiskLevel));
        }
        // ③ DEFAULT 兜底
        if (hit == null)
        {
            hit = findEnabled(Wrappers.<SopReviewPolicy>lambdaQuery()
                    .isNull(SopReviewPolicy::getCategoryId)
                    .isNull(SopReviewPolicy::getRiskLevel)
                    .eq(SopReviewPolicy::getPolicyCode, SopConstants.POLICY_DEFAULT));
        }
        if (hit == null)
        {
            throw new ServiceException("未解析到审核策略（分类/风险/DEFAULT 三层均缺失），"
                    + "拒绝提交审核并应生成管理待办：categoryId=" + master.getCategoryId()
                    + ", riskLevel=" + master.getRiskLevel());
        }
        return hit;
    }

    @Override
    public String buildSnapshotJson(SopReviewPolicy policy, List<SopReviewPolicyStage> stages)
    {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("policyId", policy.getId() == null ? null : String.valueOf(policy.getId()));
        root.put("policyCode", policy.getPolicyCode());
        root.put("stageCount", policy.getStageCount());
        List<Map<String, Object>> stageNodes = new ArrayList<>();
        stages.stream().sorted(Comparator.comparing(SopReviewPolicyStage::getStageNo)).forEach(s ->
        {
            Map<String, Object> n = new LinkedHashMap<>();
            n.put("stageNo", s.getStageNo());
            n.put("stageCode", s.getStageCode());
            n.put("stageName", s.getStageName());
            n.put("reviewerRole", s.getReviewerRole());
            n.put("reviewerUserId", s.getReviewerUserId() == null ? null : String.valueOf(s.getReviewerUserId()));
            n.put("mustAllPass", s.getMustAllPass());
            n.put("allowSkip", s.getAllowSkip());
            stageNodes.add(n);
        });
        root.put("stages", stageNodes);
        root.put("snapshotTime", SopCanonicalContent.epoch(new Date()));
        return BoryJson.codec().toJson(root);
    }

    private void validate(SopReviewPolicy policy, List<SopReviewPolicyStage> stages)
    {
        if (policy.getPolicyCode() == null || policy.getPolicyCode().isBlank())
        {
            throw new ServiceException("策略编码不能为空");
        }
        int stageRows = stages == null ? 0 : stages.size();
        if (policy.getStageCount() == null || policy.getStageCount() != stageRows)
        {
            throw new ServiceException("stage_count 必须与阶段子表行数一致（规格 §3.1.7 应用校验）");
        }
        if (stageRows == 0)
        {
            throw new ServiceException("策略至少需要一个审核阶段");
        }
        Long dup = policyMapper.selectCount(Wrappers.<SopReviewPolicy>lambdaQuery()
                .eq(SopReviewPolicy::getPolicyCode, policy.getPolicyCode())
                .ne(policy.getId() != null, SopReviewPolicy::getId, policy.getId()));
        if (dup != null && dup > 0)
        {
            throw new ServiceException("策略编码已存在: " + policy.getPolicyCode());
        }
    }

    private void insertStages(Long policyId, List<SopReviewPolicyStage> stages)
    {
        int expect = 1;
        for (SopReviewPolicyStage stage : stages)
        {
            if (stage.getStageNo() == null || stage.getStageNo() != expect)
            {
                throw new ServiceException("阶段序号必须从 1 连续递增（uk policy_id+stage_no）");
            }
            stage.setId(null);
            stage.setPolicyId(policyId);
            if (stage.getMustAllPass() == null)
            {
                stage.setMustAllPass(1);
            }
            if (stage.getAllowSkip() == null)
            {
                stage.setAllowSkip(0);
            }
            stageMapper.insert(stage);
            expect++;
        }
    }

    private SopReviewPolicy findEnabled(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SopReviewPolicy> w)
    {
        w.eq(SopReviewPolicy::getStatus, SopConstants.ENABLED);
        w.and(q -> q.isNull(SopReviewPolicy::getEffectiveTime).or().le(SopReviewPolicy::getEffectiveTime, new Date()));
        w.orderByDesc(SopReviewPolicy::getEffectiveTime).last("LIMIT 1");
        return policyMapper.selectOne(w, false);
    }
}
