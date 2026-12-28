package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopMasterSummary;
import com.bory.common.esop.port.SopVersionView;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopApplicability;
import com.bory.mes.production.domain.MesEsopMatch;
import com.bory.mes.production.domain.MesEsopMatchItem;
import com.bory.mes.production.domain.MesEsopMatchItemRule;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.domain.dto.EsopMatchRequestDTO;
import com.bory.mes.production.domain.vo.EsopMatchResultVO;
import com.bory.mes.production.mapper.MesEsopApplicabilityMapper;
import com.bory.mes.production.mapper.MesEsopExecutionMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemRuleMapper;
import com.bory.mes.production.mapper.MesEsopMatchMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.service.IEsopMatchService;
import com.bory.mes.production.service.esop.EsopConstants;
import com.bory.mes.production.service.esop.EsopContextValidator;
import com.bory.mes.production.service.esop.EsopMatchContext;
import com.bory.mes.production.service.esop.EsopMatchResolver;
import com.bory.mes.production.service.esop.EsopRuleEvaluator;
import com.bory.mes.production.service.esop.EsopSnapshotService;
import com.bory.mes.production.service.esop.ResolvedSopVersion;

/**
 * ESOP 匹配实现（§8.1 全 11 步）。
 * <p>
 * 上下文来自报工九要素只读组装（铁律四：绝不回写报工/产量 B4）；SOP 内容经
 * {@code ObjectProvider<SopContentQueryPort>} 可选注入——端口缺失或引用悬空 = MISSING 语义，不阻断。
 * 首日兜底三情况（G02）：①无任何规则历史配置→EMPTY 指引配置；②有配置但当前无 ACTIVE 命中→
 * 历史配置 SOP 集合取当前有效版本作兜底候选（fallback_flag 正交标记）；③上下文不完整→
 * INCOMPLETE_CONTEXT 落库留痕。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class EsopMatchServiceImpl implements IEsopMatchService
{
    private final MesEsopMatchMapper matchMapper;
    private final MesEsopMatchItemMapper matchItemMapper;
    private final MesEsopMatchItemRuleMapper matchItemRuleMapper;
    private final MesEsopApplicabilityMapper applicabilityMapper;
    private final MesEsopExecutionMapper executionMapper;
    private final ProductionWorkReportMapper workReportMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final ObjectProvider<SopContentQueryPort> sopPortProvider;
    private final EsopContextValidator contextValidator;
    private final EsopRuleEvaluator ruleEvaluator;
    private final EsopMatchResolver matchResolver;
    private final EsopSnapshotService snapshotService;

    public EsopMatchServiceImpl(MesEsopMatchMapper matchMapper,
            MesEsopMatchItemMapper matchItemMapper,
            MesEsopMatchItemRuleMapper matchItemRuleMapper,
            MesEsopApplicabilityMapper applicabilityMapper,
            MesEsopExecutionMapper executionMapper,
            ProductionWorkReportMapper workReportMapper,
            ProductionOrderMapper productionOrderMapper,
            ObjectProvider<SopContentQueryPort> sopPortProvider,
            EsopContextValidator contextValidator,
            EsopRuleEvaluator ruleEvaluator,
            EsopMatchResolver matchResolver,
            EsopSnapshotService snapshotService)
    {
        this.matchMapper = matchMapper;
        this.matchItemMapper = matchItemMapper;
        this.matchItemRuleMapper = matchItemRuleMapper;
        this.applicabilityMapper = applicabilityMapper;
        this.executionMapper = executionMapper;
        this.workReportMapper = workReportMapper;
        this.productionOrderMapper = productionOrderMapper;
        this.sopPortProvider = sopPortProvider;
        this.contextValidator = contextValidator;
        this.ruleEvaluator = ruleEvaluator;
        this.matchResolver = matchResolver;
        this.snapshotService = snapshotService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EsopMatchResultVO execute(EsopMatchRequestDTO request)
    {
        if (request == null || isBlank(request.getRequestKey()))
        {
            throw new ServiceException("正式匹配必须携带调用方生成的 request_key（幂等键，§8.8）");
        }
        MesEsopMatch existing = selectByKey(request.getRequestKey());
        if (existing != null)
        {
            // 同键重放：返回既有落库结果，零写（Z06）
            return buildVo(existing, true);
        }
        return computeAndPersist(request, EsopConstants.REQUEST_FORMAL);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EsopMatchResultVO test(EsopMatchRequestDTO request)
    {
        if (request == null)
        {
            throw new ServiceException("匹配模拟请求不能为空");
        }
        // 模拟重算=新 request_key 新行（Z06）：忽略调用方键，服务端生成一次性 TEST 键
        EsopMatchRequestDTO copy = cloneRequest(request);
        copy.setRequestKey("TEST-" + UUID.randomUUID().toString().replace("-", ""));
        return computeAndPersist(copy, EsopConstants.REQUEST_TEST);
    }

    @Override
    public EsopMatchResultVO replay(Long matchId)
    {
        MesEsopMatch match = requireMatch(matchId);
        return buildVo(match, true);
    }

    @Override
    public EsopMatchResultVO detail(Long matchId)
    {
        return replay(matchId);
    }

    @Override
    public List<EsopMatchResultVO.CandidateVO> candidates(Long matchId)
    {
        return replay(matchId).getCandidates();
    }

    @Override
    public EsopMatchResultVO snapshot(Long matchId)
    {
        return replay(matchId);
    }

    /**
     * 匹配解释（只读）：按已落库快照重渲染逐维度结构化判定——dimensionResults 自
     * match_item_rule.rule_snapshot 的 evaluation 段回读，绝不重算、零写（Z06 恒等口径）；
     * 另按候选输出人读逐维行与逐维缺失说明，供解释面板直接消费。
     */
    @Override
    public EsopMatchResultVO explanation(Long matchId)
    {
        MesEsopMatch match = requireMatch(matchId);
        EsopMatchResultVO vo = buildVo(match, true);
        boolean anyDims = false;
        for (EsopMatchResultVO.CandidateVO cv : vo.getCandidates())
        {
            if (cv.getDimensionResults().isEmpty())
            {
                continue;
            }
            anyDims = true;
            StringBuilder sb = new StringBuilder("候选[").append(cv.getSopCode())
                    .append(cv.getVersionNo() == null ? "" : "#" + cv.getVersionNo())
                    .append("] 判定态=").append(cv.getCandidateStatus()).append("：");
            for (EsopMatchResultVO.DimensionResultVO d : cv.getDimensionResults())
            {
                sb.append(d.getDimension()).append('=').append(d.getMatchState())
                        .append('(').append(d.getDescription()).append(") ");
            }
            vo.getExplanations().add(sb.toString().trim());
        }
        if (!anyDims)
        {
            vo.getExplanations().add("该匹配快照未含逐维判定段（早于 dimensionResults 结构透出生成的记录），"
                    + "请以下方 matchReason 文本口径阅读");
        }
        return vo;
    }

    @Override
    public com.baomidou.mybatisplus.core.metadata.IPage<MesEsopMatch> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopMatch> page, MesEsopMatch query)
    {
        LambdaQueryWrapper<MesEsopMatch> w = new LambdaQueryWrapper<>();
        if (query != null)
        {
            w.eq(query.getReportId() != null, MesEsopMatch::getReportId, query.getReportId());
            w.eq(query.getOperationSeq() != null, MesEsopMatch::getOperationSeq, query.getOperationSeq());
            w.eq(query.getProductId() != null, MesEsopMatch::getProductId, query.getProductId());
            w.eq(!isBlank(query.getMatchStatus()), MesEsopMatch::getMatchStatus, query.getMatchStatus());
            w.eq(!isBlank(query.getMatchMode()), MesEsopMatch::getMatchMode, query.getMatchMode());
            w.eq(!isBlank(query.getRequestKey()), MesEsopMatch::getRequestKey, query.getRequestKey());
        }
        w.orderByDesc(MesEsopMatch::getId);
        return matchMapper.selectPage(page, w);
    }

    // ------------------------------------------------------------------ §8.1 主流程

    private EsopMatchResultVO computeAndPersist(EsopMatchRequestDTO request, String mode)
    {
        EsopMatchContext ctx = buildContext(request);
        MesEsopMatch match = new MesEsopMatch();
        match.setRequestKey(request.getRequestKey());
        match.setMatchMode(mode);
        match.setMatchRuleVersion(EsopConstants.MATCH_RULE_VERSION);
        match.setContextSource(ctx.getContextSource());
        match.setContextTime(ctx.getContextTime());
        match.setReportId(ctx.getReportId());
        match.setOperationSeq(ctx.getOperationSeq());
        match.setMoNo(ctx.getMoNo());
        match.setProductId(ctx.getProductId());
        match.setProductCode(ctx.getProductCode());
        match.setWorkstationSiteId(ctx.getWorkstationSiteId());
        match.setEquipmentCode(ctx.getEquipmentCode());
        match.setMoldId(ctx.getMoldId());
        match.setMoldUsageId(ctx.getMoldUsageId());
        match.setBomId(ctx.getBomId());
        match.setBomVersion(ctx.getBomVersion());
        match.setRoutingId(ctx.getRoutingId());
        match.setRoutingVersionId(ctx.getRoutingVersionId());
        match.setOperatorId(ctx.getOperatorId());
        String contextSnapshot = snapshotService.contextSnapshot(ctx);
        match.setContextSnapshot(contextSnapshot);
        match.setSnapshotHash(EsopSnapshotService.sha256Hex(contextSnapshot));
        match.setSnapshotSchemaVersion(EsopConstants.SNAPSHOT_SCHEMA_VERSION);
        match.setSnapshotTime(snapshotService.snapshotNow());

        List<String> missing = contextValidator.validate(ctx);
        if (!missing.isEmpty())
        {
            // G02 情况③：上下文不完整——落库留痕（INCOMPLETE_CONTEXT），不产出候选
            match.setMatchStatus(EsopConstants.MATCH_INCOMPLETE);
            match.setErrorCode(contextValidator.errorCode());
            match.setErrorMessage("上下文缺失: " + String.join("、", missing));
            match.setCandidateCount(0);
            match.setSelectedCount(0);
            match.setConflictCount(0);
            matchMapper.insert(match);
            return buildVo(match, false);
        }

        List<EsopMatchResolver.Hit> hits = new ArrayList<>();
        List<String> explanations = new ArrayList<>();
        // 指定规则行链版本重算（仅 TEST 生效）：候选集限定为该具体行，允许预演非 ACTIVE 行；
        // FORMAL 一律忽略该参数并给出解释（Z05 动作口径不可混）。
        Long pinnedRowId = EsopConstants.REQUEST_TEST.equals(mode) ? request.getApplicabilityRowId() : null;
        if (EsopConstants.REQUEST_FORMAL.equals(mode) && request.getApplicabilityRowId() != null)
        {
            explanations.add("指定规则版本（applicabilityRowId）仅 TEST 模拟重算生效，正式匹配忽略该参数（Z05/Z06）");
        }
        // 步骤4-7：硬过滤 C={s|P∧O∧R∧T}（SQL 预过滤 + 引擎逐维判定）
        List<MesEsopApplicability> candidates;
        if (pinnedRowId != null)
        {
            MesEsopApplicability pinned = applicabilityMapper.selectById(pinnedRowId);
            if (pinned == null)
            {
                explanations.add("指定规则行不存在或已删除: " + pinnedRowId + "（TEST 指定版本重算不回退全量候选）");
                candidates = List.of();
            }
            else
            {
                explanations.add("指定规则行链版本重算（仅 TEST，Z05）：" + pinned.getApplicabilityCode()
                        + "#v" + pinned.getVersionSeq() + " 状态=" + pinned.getRuleStatus());
                candidates = List.of(pinned);
            }
        }
        else
        {
            candidates = applicabilityMapper.selectMatchCandidates(
                    ctx.getProductId(), ctx.getOperationSeq(), ctx.getContextTime());
        }
        boolean portAvailable = sopPortProvider.getIfAvailable() != null;
        for (MesEsopApplicability rule : candidates)
        {
            EsopRuleEvaluator.RuleEvaluation evaluation = ruleEvaluator.evaluate(rule, ctx);
            if (!evaluation.isHit())
            {
                if (pinnedRowId != null)
                {
                    explanations.add("指定规则未命中：出局维度 " + String.join("、", evaluation.getRejectedDimensions()));
                }
                continue;
            }
            ResolvedSopVersion version = resolveVersion(rule, ctx.getContextTime());
            hits.add(new EsopMatchResolver.Hit(rule, evaluation, version, false));
        }

        // G02 首日兜底（情况①/②）：当前无 ACTIVE 命中时按历史配置兜底；指定版本重算不回退兜底
        if (pinnedRowId == null && hits.isEmpty())
        {
            List<Long> configuredSopIds = applicabilityMapper.selectConfiguredSopIds(
                    ctx.getProductId(), ctx.getOperationSeq());
            if (configuredSopIds.isEmpty())
            {
                explanations.add("该产品/工序从未配置适用规则（G02①）：请配置 ESOP 适用规则");
            }
            else
            {
                explanations.add("当前上下文无 ACTIVE 规则命中，按历史配置兜底（G02②，fallback 标记正交）");
                for (Long sopId : configuredSopIds)
                {
                    ResolvedSopVersion version = resolveVersionBySopId(sopId, ctx.getContextTime());
                    MesEsopApplicability pseudo = new MesEsopApplicability();
                    pseudo.setSopId(sopId);
                    pseudo.setRuleName("首日兜底（历史配置引用）");
                    pseudo.setPriority(0);
                    pseudo.setProductMatchMode(EsopConstants.MODE_ANY);
                    pseudo.setOperationMatchMode(EsopConstants.MODE_ANY);
                    EsopRuleEvaluator.RuleEvaluation pseudoEval =
                            EsopRuleEvaluator.RuleEvaluation.fallbackEvaluation();
                    hits.add(new EsopMatchResolver.Hit(pseudo, pseudoEval, version, true));
                }
            }
        }
        if (!portAvailable && !hits.isEmpty())
        {
            explanations.add("SOP 内容端口未装配：候选按 MISSING 处理（悬空不阻断，MISSING 不可开执行）");
        }

        EsopMatchResolver.Resolution resolution = matchResolver.resolve(hits, ctx.getContextTime());

        String matchStatus;
        if (resolution.getCandidates().isEmpty())
        {
            matchStatus = EsopConstants.MATCH_EMPTY;
        }
        else if (resolution.isHasSelected())
        {
            matchStatus = EsopConstants.MATCH_SUCCESS;
            if (resolution.isHasConflict())
            {
                explanations.add("同 SOP 多版本冲突（Y02）：首期 OBSERVE 不阻断（M13/Z03），并列呈现供裁定");
            }
        }
        else if (resolution.getConflictCount() > 0)
        {
            matchStatus = EsopConstants.MATCH_CONFLICT;
        }
        else
        {
            matchStatus = EsopConstants.MATCH_EMPTY;
        }
        // 安全关键缺失不得判豁免（硬规则，正交标记 + 解释）
        for (EsopMatchResolver.Candidate c : resolution.getCandidates())
        {
            if (c.isSafetyMandatoryFlag() && !EsopConstants.CANDIDATE_SELECTED.equals(c.getCandidateStatus()))
            {
                explanations.add("安全必需 SOP[" + c.getSopCode() + "]候选态为 " + c.getCandidateStatus()
                        + "：不得按豁免放行，请人工补版本或改派");
            }
        }

        match.setMatchStatus(matchStatus);
        match.setCandidateCount(resolution.getCandidates().size());
        match.setSelectedCount(resolution.getSelectedCount());
        match.setConflictCount(resolution.getConflictCount());
        matchMapper.insert(match);

        for (EsopMatchResolver.Candidate c : resolution.getCandidates())
        {
            MesEsopMatchItem item = new MesEsopMatchItem();
            item.setMatchId(match.getId());
            item.setSopId(c.getSopId());
            item.setSopVersionId(c.getSopVersionId());
            item.setSopCode(c.getSopCode() != null ? c.getSopCode() : "SOP-" + c.getSopId());
            item.setSopName(c.getSopName() != null ? c.getSopName() : "（悬空引用）");
            item.setVersionNo(c.getVersionNo());
            item.setCandidateStatus(c.getCandidateStatus());
            item.setFallbackFlag(c.isFallbackFlag() ? 1 : 0);
            item.setDuplicateMergedFlag(c.isDuplicateMergedFlag() ? 1 : 0);
            item.setSafetyMandatoryFlag(c.isSafetyMandatoryFlag() ? 1 : 0);
            item.setMatchedRuleCount(c.getMatchedRuleCount());
            item.setPrimaryApplicabilityId(c.getPrimaryRule() != null ? c.getPrimaryRule().getId() : null);
            item.setMatchReason(truncate(c.getMatchReason(), 1000));
            item.setSpecificityScore(c.getSpecificityScore());
            item.setSnapshotId(c.getSnapshotId());
            item.setContentHash(c.getContentHash());
            String versionSnapshot = snapshotService.versionSnapshot(toResolved(c));
            item.setVersionSnapshot(versionSnapshot);
            StringBuilder appSnap = new StringBuilder();
            for (EsopMatchResolver.Hit h : c.getHits())
            {
                appSnap.append(snapshotService.ruleSnapshot(h.getRule())).append('\n');
            }
            item.setApplicabilitySnapshot(appSnap.toString());
            item.setSnapshotHash(EsopSnapshotService.sha256Hex(versionSnapshot + "\n" + appSnap));
            item.setSnapshotSchemaVersion(EsopConstants.SNAPSHOT_SCHEMA_VERSION);
            item.setSnapshotTime(match.getSnapshotTime());
            matchItemMapper.insert(item);

            for (EsopMatchResolver.Hit h : c.getHits())
            {
                MesEsopMatchItemRule ref = new MesEsopMatchItemRule();
                ref.setMatchItemId(item.getId());
                ref.setApplicabilityId(h.getRule().getId());
                ref.setApplicabilityCode(h.getRule().getApplicabilityCode());
                ref.setIsPrimary(h.getRule() == c.getPrimaryRule() ? 1 : 0);
                ref.setRulePriority(h.getRule().getPriority());
                ref.setSpecificityScore(h.getEvaluation().getSpecificityScore());
                // rule_snapshot（LONGTEXT 既有列）附带逐维判定段：结构化 dimensionResults 落库、回放只读回算零依赖
                String ruleSnapshot = snapshotService.ruleSnapshot(h.getRule(), h.getEvaluation());
                ref.setRuleSnapshot(ruleSnapshot);
                ref.setSnapshotHash(EsopSnapshotService.sha256Hex(ruleSnapshot));
                ref.setSnapshotSchemaVersion(EsopConstants.SNAPSHOT_SCHEMA_VERSION);
                ref.setSnapshotTime(match.getSnapshotTime());
                matchItemRuleMapper.insert(ref);
            }
        }
        EsopMatchResultVO vo = buildVo(match, true);
        vo.getExplanations().addAll(0, explanations);
        return vo;
    }

    // ------------------------------------------------------------------

    private ResolvedSopVersion resolveVersion(MesEsopApplicability rule, LocalDateTime at)
    {
        if (rule.getSopId() == null)
        {
            return null;
        }
        if (rule.getSopVersionId() != null)
        {
            SopContentQueryPort port = sopPortProvider.getIfAvailable();
            if (port == null)
            {
                return masterOnly(port, rule.getSopId(), null);
            }
            SopVersionView view = port.findVersion(rule.getSopVersionId());
            return masterOnly(port, rule.getSopId(), view);
        }
        return resolveVersionBySopId(rule.getSopId(), at);
    }

    private ResolvedSopVersion resolveVersionBySopId(Long sopId, LocalDateTime at)
    {
        SopContentQueryPort port = sopPortProvider.getIfAvailable();
        SopVersionView view = port == null ? null : port.findCurrentEffectiveVersion(sopId, at);
        return masterOnly(port, sopId, view);
    }

    /** 主档摘要 + 版本视图 → ResolvedSopVersion（悬空=仅 sopId 的稀疏对象，resolver 判 MISSING） */
    private ResolvedSopVersion masterOnly(SopContentQueryPort port, Long sopId, SopVersionView view)
    {
        ResolvedSopVersion v = new ResolvedSopVersion();
        v.setSopId(sopId);
        if (port != null)
        {
            SopMasterSummary master = port.findMaster(sopId);
            if (master != null)
            {
                v.setSopCode(master.getSopCode());
                v.setSopName(master.getSopName());
                v.setSafetyFlag(master.getSafetyFlag() != null ? master.getSafetyFlag() : 0);
            }
        }
        if (view != null)
        {
            v.setVersionId(view.getVersionId());
            v.setVersionNo(view.getVersionNo());
            v.setVersionStatus(view.getVersionStatus());
            v.setVersionEffectiveTime(view.getEffectiveTime());
            v.setVersionExpireTime(view.getExpireTime());
            v.setSnapshotId(view.getSnapshotId());
            v.setContentHash(view.getContentHash());
        }
        return v;
    }

    private ResolvedSopVersion toResolved(EsopMatchResolver.Candidate c)
    {
        ResolvedSopVersion v = new ResolvedSopVersion();
        v.setSopId(c.getSopId());
        v.setSopCode(c.getSopCode());
        v.setSopName(c.getSopName());
        v.setVersionId(c.getSopVersionId());
        v.setVersionNo(c.getVersionNo());
        v.setSnapshotId(c.getSnapshotId());
        v.setContentHash(c.getContentHash());
        return v;
    }

    private EsopMatchContext buildContext(EsopMatchRequestDTO dto)
    {
        EsopMatchContext ctx = new EsopMatchContext();
        ctx.setMoId(dto.getMoId());
        ctx.setMoNo(dto.getMoNo());
        ctx.setProductId(dto.getProductId());
        ctx.setProductCode(dto.getProductCode());
        ctx.setOperationSeq(dto.getOperationSeq());
        ctx.setOperationName(dto.getOperationName());
        ctx.setWorkstationSiteId(dto.getWorkstationSiteId());
        ctx.setEquipmentCode(dto.getEquipmentCode());
        ctx.setEquipmentTypeCode(dto.getEquipmentTypeCode());
        ctx.setMoldId(dto.getMoldId());
        ctx.setMoldUsageId(dto.getMoldUsageId());
        ctx.setMoldTypeCode(dto.getMoldTypeCode());
        ctx.setBomId(dto.getBomId());
        ctx.setBomVersion(dto.getBomVersion());
        ctx.setOperatorId(dto.getOperatorId());
        ctx.setReportId(dto.getReportId());
        ctx.setContextTime(dto.getContextTime() != null ? dto.getContextTime() : LocalDateTime.now());

        if (dto.getReportId() != null)
        {
            // 报工单九要素只读取用（绝不回写，铁律四/B4）
            ProductionWorkReport report = workReportMapper.selectById(dto.getReportId());
            if (report == null)
            {
                throw new ServiceException("报工单不存在: " + dto.getReportId());
            }
            ctx.setMoId(ctx.getMoId() != null ? ctx.getMoId() : report.getMoId());
            ctx.setMoNo(!isBlank(ctx.getMoNo()) ? ctx.getMoNo() : report.getMoNo());
            ctx.setOperationSeq(ctx.getOperationSeq() != null ? ctx.getOperationSeq() : report.getOperationSeq());
            ctx.setOperationName(!isBlank(ctx.getOperationName()) ? ctx.getOperationName() : report.getOperationName());
            ctx.setWorkstationSiteId(ctx.getWorkstationSiteId() != null ? ctx.getWorkstationSiteId() : report.getWorkstationSiteId());
            ctx.setEquipmentCode(!isBlank(ctx.getEquipmentCode()) ? ctx.getEquipmentCode() : report.getEquipmentCode());
            ctx.setMoldId(ctx.getMoldId() != null ? ctx.getMoldId() : report.getMoldId());
            ctx.setMoldUsageId(ctx.getMoldUsageId() != null ? ctx.getMoldUsageId() : report.getMoldUsageId());
            ctx.setOperatorId(ctx.getOperatorId() != null ? ctx.getOperatorId() : report.getOperatorId());
            if (ctx.getContextTime() == null || dto.getContextTime() == null)
            {
                ctx.setContextTime(report.getReportTime() != null ? report.getReportTime() : LocalDateTime.now());
            }
            if (ctx.getMoId() != null)
            {
                ProductionOrder order = productionOrderMapper.selectById(ctx.getMoId());
                if (order != null)
                {
                    ctx.setProductId(ctx.getProductId() != null ? ctx.getProductId() : order.getProductId());
                    ctx.setProductCode(!isBlank(ctx.getProductCode()) ? ctx.getProductCode() : order.getProductCode());
                    ctx.setBomId(ctx.getBomId() != null ? ctx.getBomId() : order.getBomId());
                    ctx.setBomVersion(!isBlank(ctx.getBomVersion()) ? ctx.getBomVersion() : order.getBomVersion());
                }
            }
        }
        ctx.setContextSource(!isBlank(dto.getContextSource()) ? dto.getContextSource()
                : (dto.getReportId() != null ? EsopConstants.CONTEXT_ORDER_DESIGN : EsopConstants.CONTEXT_MANUAL));
        return ctx;
    }

    private EsopMatchRequestDTO cloneRequest(EsopMatchRequestDTO src)
    {
        EsopMatchRequestDTO c = new EsopMatchRequestDTO();
        c.setReportId(src.getReportId());
        c.setMoId(src.getMoId());
        c.setMoNo(src.getMoNo());
        c.setProductId(src.getProductId());
        c.setProductCode(src.getProductCode());
        c.setOperationSeq(src.getOperationSeq());
        c.setOperationName(src.getOperationName());
        c.setWorkstationSiteId(src.getWorkstationSiteId());
        c.setEquipmentCode(src.getEquipmentCode());
        c.setMoldId(src.getMoldId());
        c.setMoldUsageId(src.getMoldUsageId());
        c.setMoldTypeCode(src.getMoldTypeCode());
        c.setEquipmentTypeCode(src.getEquipmentTypeCode());
        c.setBomId(src.getBomId());
        c.setBomVersion(src.getBomVersion());
        c.setOperatorId(src.getOperatorId());
        c.setContextTime(src.getContextTime());
        c.setContextSource(src.getContextSource());
        c.setApplicabilityRowId(src.getApplicabilityRowId());
        return c;
    }

    private MesEsopMatch selectByKey(String requestKey)
    {
        return matchMapper.selectOne(new LambdaQueryWrapper<MesEsopMatch>()
                .eq(MesEsopMatch::getRequestKey, requestKey)
                .last("limit 1"));
    }

    private MesEsopMatch requireMatch(Long matchId)
    {
        MesEsopMatch match = matchId == null ? null : matchMapper.selectById(matchId);
        if (match == null)
        {
            throw new ServiceException("匹配记录不存在: " + matchId);
        }
        return match;
    }

    /** 统一从落库行重建返回（回放恒等=同函数同输入，Z06） */
    private EsopMatchResultVO buildVo(MesEsopMatch match, boolean withItems)
    {
        EsopMatchResultVO vo = new EsopMatchResultVO();
        vo.setMatchId(match.getId());
        vo.setMatchStatus(match.getMatchStatus());
        vo.setRequestKey(match.getRequestKey());
        vo.setMatchMode(match.getMatchMode());
        vo.setMatchRuleVersion(match.getMatchRuleVersion());
        vo.setContextSource(match.getContextSource());
        vo.setContextTime(match.getContextTime());
        vo.setInputSnapshot(match.getContextSnapshot());
        vo.setSnapshotHash(match.getSnapshotHash());
        vo.setSnapshotSchemaVersion(match.getSnapshotSchemaVersion());
        vo.setSnapshotTime(match.getSnapshotTime());
        vo.setCandidateCount(match.getCandidateCount());
        vo.setSelectedCount(match.getSelectedCount());
        vo.setConflictCount(match.getConflictCount());
        vo.setErrorCode(match.getErrorCode());
        vo.setErrorMessage(match.getErrorMessage());
        if (!withItems || match.getId() == null)
        {
            return vo;
        }
        List<MesEsopMatchItem> items = matchItemMapper.selectList(new LambdaQueryWrapper<MesEsopMatchItem>()
                .eq(MesEsopMatchItem::getMatchId, match.getId())
                .orderByAsc(MesEsopMatchItem::getId));
        for (MesEsopMatchItem item : items)
        {
            EsopMatchResultVO.CandidateVO cv = new EsopMatchResultVO.CandidateVO();
            cv.setMatchItemId(item.getId());
            cv.setSopId(item.getSopId());
            cv.setSopVersionId(item.getSopVersionId());
            cv.setSopCode(item.getSopCode());
            cv.setSopName(item.getSopName());
            cv.setVersionNo(item.getVersionNo());
            cv.setCandidateStatus(item.getCandidateStatus());
            cv.setFallbackFlag(intToBool(item.getFallbackFlag()));
            cv.setDuplicateMergedFlag(intToBool(item.getDuplicateMergedFlag()));
            cv.setSafetyMandatoryFlag(intToBool(item.getSafetyMandatoryFlag()));
            cv.setMatchedRuleCount(item.getMatchedRuleCount());
            cv.setMatchReason(item.getMatchReason());
            cv.setSpecificityScore(item.getSpecificityScore());
            cv.setPrimaryApplicabilityId(item.getPrimaryApplicabilityId());
            List<MesEsopMatchItemRule> refs = matchItemRuleMapper.selectList(
                    new LambdaQueryWrapper<MesEsopMatchItemRule>()
                            .eq(MesEsopMatchItemRule::getMatchItemId, item.getId())
                            .orderByAsc(MesEsopMatchItemRule::getId));
            for (MesEsopMatchItemRule ref : refs)
            {
                EsopMatchResultVO.RuleRefVO rv = new EsopMatchResultVO.RuleRefVO();
                rv.setApplicabilityId(ref.getApplicabilityId());
                rv.setApplicabilityCode(ref.getApplicabilityCode());
                rv.setPrimary(intToBool(ref.getIsPrimary()));
                rv.setRulePriority(ref.getRulePriority());
                List<EsopMatchResultVO.DimensionResultVO> dims =
                        toDimensionVos(snapshotService.parseEvaluationDimensions(ref.getRuleSnapshot()));
                rv.setDimensionResults(dims);
                cv.getHitRules().add(rv);
                if (Boolean.TRUE.equals(rv.getPrimary()))
                {
                    cv.setPrimaryApplicabilityCode(ref.getApplicabilityCode());
                    if (!dims.isEmpty())
                    {
                        cv.setDimensionResults(dims);
                    }
                }
                else if (cv.getDimensionResults().isEmpty() && !dims.isEmpty())
                {
                    // 主行缺段（历史行/兜底伪评估）时任一携带判定的命中规则回填候选级口径
                    cv.setDimensionResults(dims);
                }
            }
            vo.getCandidates().add(cv);
            if (EsopConstants.CANDIDATE_SELECTED.equals(item.getCandidateStatus()))
            {
                vo.getSelectedSops().add(cv);
            }
            else if (EsopConstants.CANDIDATE_VERSION_CONFLICT.equals(item.getCandidateStatus()))
            {
                vo.getConflicts().add(cv);
            }
        }
        return vo;
    }

    private static Boolean intToBool(Integer v)
    {
        return v != null && v != 0;
    }

    /** 快照 evaluation 段 → 结构化 DimensionResultVO 列表（null 值原样透出=缺失） */
    private static List<EsopMatchResultVO.DimensionResultVO> toDimensionVos(List<Map<String, Object>> dims)
    {
        List<EsopMatchResultVO.DimensionResultVO> out = new ArrayList<>();
        for (Map<String, Object> m : dims)
        {
            EsopMatchResultVO.DimensionResultVO d = new EsopMatchResultVO.DimensionResultVO();
            d.setDimension(strOf(m.get("dimension")));
            d.setInputValue(strOf(m.get("inputValue")));
            d.setRuleValue(strOf(m.get("ruleValue")));
            d.setMatchMode(strOf(m.get("matchMode")));
            d.setMatchState(strOf(m.get("matchState")));
            d.setDescription(strOf(m.get("note")));
            out.add(d);
        }
        return out;
    }

    private static String strOf(Object value)
    {
        return value == null ? null : String.valueOf(value);
    }

    private static String truncate(String value, int max)
    {
        if (value == null || value.length() <= max)
        {
            return value;
        }
        return value.substring(0, max);
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
