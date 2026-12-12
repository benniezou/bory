package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectGateReview;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmPhaseGateDTO;
import com.bory.pm.domain.dto.PmPhaseSaveDTO;
import com.bory.pm.mapper.PmProjectGateReviewMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.service.IPmProjectPhaseService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDictTypeService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目阶段服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmProjectPhaseServiceImpl implements IPmProjectPhaseService
{
    /** 字典：阶段评审结果 */
    private static final String DICT_GATE_RESULT = "erp_pm_gate_result";

    /** 允许进入下一阶段的评审结果 */
    private static final Set<String> GATE_PASS_SET =
            Set.of(PmConstants.GATE_PASS, PmConstants.GATE_CONDITIONAL_PASS);

    private static final BigDecimal FULL_PROGRESS = new BigDecimal("100");

    private final PmProjectPhaseMapper phaseMapper;
    private final PmProjectGateReviewMapper gateReviewMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ISysDictTypeService dictTypeService;

    public PmProjectPhaseServiceImpl(PmProjectPhaseMapper phaseMapper,
                                     PmProjectGateReviewMapper gateReviewMapper,
                                     IPmProjectService projectService,
                                     BusinessNumberService businessNumberService,
                                     ISysDictTypeService dictTypeService)
    {
        this.phaseMapper = phaseMapper;
        this.gateReviewMapper = gateReviewMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.dictTypeService = dictTypeService;
    }

    @Override
    public IPage<PmProjectPhase> pagePhases(Page<PmProjectPhase> page, PmProjectPhase query)
    {
        LambdaQueryWrapper<PmProjectPhase> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectPhase::getProjectId, query.getProjectId())
                    .eq(query.getOwnerUserId() != null, PmProjectPhase::getOwnerUserId, query.getOwnerUserId())
                    .eq(StringUtils.hasText(query.getStatus()), PmProjectPhase::getStatus, query.getStatus())
                    .like(StringUtils.hasText(query.getPhaseCode()), PmProjectPhase::getPhaseCode, query.getPhaseCode())
                    .like(StringUtils.hasText(query.getPhaseName()), PmProjectPhase::getPhaseName, query.getPhaseName());
        }
        if (query != null && query.getProjectId() != null)
        {
            projectService.requireProjectReadAccess(query.getProjectId());
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmProjectPhase::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectPhase::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByAsc(PmProjectPhase::getPhaseOrder);
        return phaseMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectPhase getPhaseById(Long id)
    {
        return requirePhase(id);
    }

    @Override
    public List<PmProjectPhase> listProjectPhases(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectPhase> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectPhase::getProjectId, projectId)
                .orderByAsc(PmProjectPhase::getPhaseOrder);
        return phaseMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPhase(PmPhaseSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        if (!StringUtils.hasText(dto.getPhaseName()))
        {
            throw new ServiceException("阶段名称不能为空");
        }
        validatePlannedDates(dto.getPlannedStartDate(), dto.getPlannedEndDate());
        String phaseCode = StringUtils.hasText(dto.getPhaseCode())
                ? dto.getPhaseCode().trim()
                : businessNumberService.generate(PmConstants.NUMBER_PHASE, Map.of());
        Integer phaseOrder = dto.getPhaseOrder() == null ? nextPhaseOrder(dto.getProjectId()) : dto.getPhaseOrder();
        // Q116：gateResult 由评审记录单向回写，创建阶段时不存在任何评审记录，禁止直接带入
        if (StringUtils.hasText(dto.getGateResult()))
        {
            throw new ServiceException("阶段评审结果只能由阶段评审记录回写，不允许创建时直接设置");
        }
        Integer gateRequired = dto.getGateRequired() == null ? 0 : dto.getGateRequired();

        PmProjectPhase phase = new PmProjectPhase();
        phase.setProjectId(dto.getProjectId());
        phase.setPhaseCode(phaseCode);
        phase.setPhaseName(dto.getPhaseName());
        phase.setPhaseOrder(phaseOrder);
        phase.setStatus(PmConstants.PHASE_NOT_STARTED);
        phase.setPlannedStartDate(dto.getPlannedStartDate());
        phase.setPlannedEndDate(dto.getPlannedEndDate());
        phase.setOwnerUserId(dto.getOwnerUserId());
        phase.setProgressPercent(dto.getProgressPercent() == null ? BigDecimal.ZERO : dto.getProgressPercent());
        phase.setGateRequired(gateRequired);
        phase.setGateResult(null);
        phase.setGateRemark(dto.getGateRemark());
        phase.setCompletionCriteria(dto.getCompletionCriteria());
        phase.setAllowNextPhase(computeAllowNextPhase(gateRequired, null));
        phase.setRemark(dto.getRemark());
        try
        {
            phaseMapper.insert(phase);
        }
        catch (DuplicateKeyException e)
        {
            throw duplicatePhaseKey(e);
        }
        return phase.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePhase(PmPhaseSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("阶段ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "项目阶段");
        PmProjectPhase phase = requirePhase(dto.getId());
        projectService.requireEditableProject(phase.getProjectId());
        if (PmConstants.PHASE_COMPLETED.equals(phase.getStatus())
                || PmConstants.PHASE_CANCELLED.equals(phase.getStatus()))
        {
            throw new ServiceException("已完成或已取消的阶段不允许修改");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), phase.getProjectId()))
        {
            throw new ServiceException("阶段不允许跨项目移动");
        }
        if (StringUtils.hasText(dto.getPhaseCode())
                && !Objects.equals(dto.getPhaseCode().trim(), phase.getPhaseCode()))
        {
            phase.setPhaseCode(dto.getPhaseCode().trim());
        }
        if (StringUtils.hasText(dto.getPhaseName()))
        {
            phase.setPhaseName(dto.getPhaseName());
        }
        if (dto.getPhaseOrder() != null)
        {
            phase.setPhaseOrder(dto.getPhaseOrder());
        }
        if (dto.getPlannedStartDate() != null)
        {
            phase.setPlannedStartDate(dto.getPlannedStartDate());
        }
        if (dto.getPlannedEndDate() != null)
        {
            phase.setPlannedEndDate(dto.getPlannedEndDate());
        }
        validatePlannedDates(phase.getPlannedStartDate(), phase.getPlannedEndDate());
        if (dto.getOwnerUserId() != null)
        {
            phase.setOwnerUserId(dto.getOwnerUserId());
        }
        if (dto.getProgressPercent() != null)
        {
            validateProgress(dto.getProgressPercent());
            phase.setProgressPercent(dto.getProgressPercent());
        }
        if (dto.getGateRequired() != null)
        {
            phase.setGateRequired(dto.getGateRequired());
        }
        // Q116：gateResult 由评审记录单向回写，编辑阶段拒绝直接设置/清空/改写；
        // 表单整单回显与库内当前值一致时按无操作放行，不触碰 gate_result / allow_next_phase。
        if (dto.getGateResult() != null && !Objects.equals(dto.getGateResult(), phase.getGateResult()))
        {
            throw new ServiceException("阶段评审结果只能由阶段评审记录回写，不允许在阶段编辑中直接设置");
        }
        if (dto.getGateRemark() != null)
        {
            phase.setGateRemark(dto.getGateRemark());
        }
        if (dto.getCompletionCriteria() != null)
        {
            phase.setCompletionCriteria(dto.getCompletionCriteria());
        }
        if (dto.getRemark() != null)
        {
            phase.setRemark(dto.getRemark());
        }
        phase.setVersion(dto.getVersion());
        int rows;
        try
        {
            rows = phaseMapper.updateById(phase);
        }
        catch (DuplicateKeyException e)
        {
            throw duplicatePhaseKey(e);
        }
        OptimisticLockUtils.checkUpdated(rows, "项目阶段");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePhases(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的阶段");
        }
        for (Long id : ids)
        {
            PmProjectPhase phase = requirePhase(id);
            projectService.requireEditableProject(phase.getProjectId());
            if (!PmConstants.PHASE_NOT_STARTED.equals(phase.getStatus())
                    && !PmConstants.PHASE_CANCELLED.equals(phase.getStatus()))
            {
                throw new ServiceException("仅未开始或已取消的阶段允许删除：「" + phase.getPhaseName() + "」");
            }
        }
        for (Long id : ids)
        {
            phaseMapper.deleteById(id);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean startPhase(Long id)
    {
        PmProjectPhase phase = requirePhase(id);
        projectService.requireEditableProject(phase.getProjectId());
        if (!PmConstants.PHASE_NOT_STARTED.equals(phase.getStatus()))
        {
            throw new ServiceException("仅未开始的阶段可以开始");
        }
        phase.setStatus(PmConstants.PHASE_IN_PROGRESS);
        if (phase.getActualStartDate() == null)
        {
            phase.setActualStartDate(LocalDate.now());
        }
        int rows = phaseMapper.updateById(phase);
        OptimisticLockUtils.checkUpdated(rows, "项目阶段");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean completePhase(Long id)
    {
        PmProjectPhase phase = requirePhase(id);
        projectService.requireEditableProject(phase.getProjectId());
        if (PmConstants.PHASE_COMPLETED.equals(phase.getStatus()))
        {
            throw new ServiceException("阶段已完成");
        }
        if (PmConstants.PHASE_CANCELLED.equals(phase.getStatus()))
        {
            throw new ServiceException("阶段已取消，不能完成");
        }
        boolean gateRequired = phase.getGateRequired() == null || phase.getGateRequired() != 0;
        if (gateRequired)
        {
            // Q116：完成判据只认评审记录本身，不再采信 phase.gate_result（防旁路写入后凭字段放行）
            requirePassingGateReview(phase);
        }
        phase.setStatus(PmConstants.PHASE_COMPLETED);
        phase.setActualEndDate(LocalDate.now());
        phase.setProgressPercent(FULL_PROGRESS);
        int rows = phaseMapper.updateById(phase);
        OptimisticLockUtils.checkUpdated(rows, "项目阶段");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateGateResult(Long id, PmPhaseGateDTO dto)
    {
        // Q116：手工登记通道废止。gateResult 仅能经 submitReview 由评审记录单向回写，
        // 保留方法签名兼容既有端点调用，但一律拒绝并引导走 /pm/gate 评审提交。
        throw new ServiceException("阶段评审结果已改由评审记录单向回写，不支持直接登记，请通过阶段评审提交（POST /pm/gate）");
    }

    /* ================= 内部方法 ================= */

    private PmProjectPhase requirePhase(Long id)
    {
        PmProjectPhase phase = phaseMapper.selectById(id);
        if (phase == null)
        {
            throw new ServiceException("阶段不存在或已删除");
        }
        return phase;
    }

    private Integer nextPhaseOrder(Long projectId)
    {
        LambdaQueryWrapper<PmProjectPhase> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectPhase::getProjectId, projectId)
                .orderByDesc(PmProjectPhase::getPhaseOrder)
                .last("LIMIT 1");
        List<PmProjectPhase> last = phaseMapper.selectList(wrapper);
        if (last.isEmpty() || last.get(0).getPhaseOrder() == null)
        {
            return 1;
        }
        return last.get(0).getPhaseOrder() + 1;
    }

    /**
     * Q116 完成阶段评审守卫：取该阶段最近一条评审记录，要求评审结果为 PASS/CONDITIONAL_PASS，
     * 且评审人不得为当前操作者（防自评放行；代签在 submitReview 侧封堵）。
     * 最新记录为 FAIL 时以最新结论为准，早期通过记录不能翻案。
     */
    private void requirePassingGateReview(PmProjectPhase phase)
    {
        LambdaQueryWrapper<PmProjectGateReview> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectGateReview::getPhaseId, phase.getId())
                .orderByDesc(PmProjectGateReview::getReviewedAt)
                .orderByDesc(PmProjectGateReview::getId)
                .last("LIMIT 1");
        List<PmProjectGateReview> latest = gateReviewMapper.selectList(wrapper);
        if (latest.isEmpty() || latest.get(0) == null)
        {
            throw new ServiceException("阶段需要评审，但不存在阶段评审记录，不能完成");
        }
        PmProjectGateReview review = latest.get(0);
        if (!GATE_PASS_SET.contains(review.getReviewResult()))
        {
            throw new ServiceException("最近一次阶段评审结果不是 PASS/CONDITIONAL_PASS，不能完成阶段");
        }
        if (review.getReviewerUserId() == null)
        {
            throw new ServiceException("阶段评审记录缺少评审人，不能作为完成依据");
        }
        if (Objects.equals(review.getReviewerUserId(), SecurityUtils.getUserId()))
        {
            throw new ServiceException("阶段评审人不能与完成操作者为同一人");
        }
    }

    /**
     * 是否允许进入下一阶段：PASS/CONDITIONAL_PASS → 1；无需评审且尚未登记结果 → 1；其余 → 0。
     */
    private Integer computeAllowNextPhase(Integer gateRequired, String gateResult)
    {
        if (gateResult != null && GATE_PASS_SET.contains(gateResult))
        {
            return 1;
        }
        if (!StringUtils.hasText(gateResult) && Integer.valueOf(0).equals(gateRequired))
        {
            return 1;
        }
        return 0;
    }

    private void validatePlannedDates(LocalDate plannedStartDate, LocalDate plannedEndDate)
    {
        if (plannedStartDate != null && plannedEndDate != null
                && plannedEndDate.isBefore(plannedStartDate))
        {
            throw new ServiceException("计划结束日期不能早于计划开始日期");
        }
    }

    private void validateProgress(BigDecimal progressPercent)
    {
        if (progressPercent.signum() < 0 || progressPercent.compareTo(FULL_PROGRESS) > 0)
        {
            throw new ServiceException("阶段进度必须在 0-100 之间");
        }
    }

    /**
     * (project_id, phase_order) 与 (project_id, phase_code) 两个唯一键都映射成业务提示。
     */
    private ServiceException duplicatePhaseKey(DuplicateKeyException e)
    {
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.contains("phase_order") || message.contains("uk_pm_project_phase_proj_phase_order_active"))
        {
            return new ServiceException("阶段顺序已存在");
        }
        if (message.contains("phase_code") || message.contains("uk_pm_project_phase_proj_phase_code_active"))
        {
            return new ServiceException("阶段编码已存在");
        }
        return new ServiceException("阶段编码或阶段顺序已存在");
    }

    private String requireDictValue(String dictType, String value, String label)
    {
        if (!StringUtils.hasText(value))
        {
            throw new ServiceException(label + "不能为空");
        }
        List<SysDictData> dictData = dictTypeService.selectDictDataByType(dictType);
        if (dictData == null || dictData.isEmpty())
        {
            throw new ServiceException("字典 " + dictType + " 未配置，" + label + "无法校验");
        }
        boolean matched = dictData.stream()
                .anyMatch(item -> value.equals(item.getDictValue()));
        if (!matched)
        {
            throw new ServiceException(label + "不在字典 " + dictType + " 的取值范围内：" + value);
        }
        return value;
    }
}
