package com.bory.mes.production.service.impl;

import java.time.format.DateTimeFormatter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.mes.production.domain.dto.ProdInspPlanSaveDTO;
import com.bory.mes.production.domain.ProdInspPlan;
import com.bory.mes.production.domain.ProdInspPlanHistory;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.mapper.ProdInspPlanHistoryMapper;
import com.bory.mes.production.mapper.ProdInspPlanMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.service.insp.ProdInspScheduleRules;
import com.bory.mes.production.service.IProdInspPlanService;
import com.bory.mes.production.service.IProdInspScheduleService;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.inspection.domain.InspectionPlan;
import com.bory.qms.inspection.domain.InspectionPlanItem;
import com.bory.qms.inspection.mapper.InspectionPlanItemMapper;
import com.bory.qms.inspection.mapper.InspectionPlanMapper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * 生产巡检计划服务实现
 * <p>
 * 保存流程：校验基础字段 → 回填巡检对象/检验标准快照 → 校验时间规则 → 落库 → 写历史快照。
 * 巡检对象快照以主档为准（工单取 moNo/产品，物料取编码/名称），避免前端传错；
 * 计划启用后立即生成未来 24 小时任务，防止「启用后要等下一分钟」的空窗。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class ProdInspPlanServiceImpl implements IProdInspPlanService
{
    /** 计划状态（字典 prod_insp_plan_status） */
    private static final String PLAN_DRAFT = "DRAFT";

    private static final String PLAN_ENABLED = "ENABLED";

    private static final String PLAN_DISABLED = "DISABLED";

    /** 巡检对象类型（V1 开放生产工单与物料） */
    private static final String TARGET_PROD_ORDER = "PROD_ORDER";

    private static final String TARGET_MATERIAL = "MATERIAL";

    /** 计划类型默认值 */
    private static final String PLAN_TYPE_PRODUCT = "PRODUCT";

    /** 默认值 */
    private static final String DEFAULT_EXEC_CONDITION = "CALENDAR";

    private static final String DEFAULT_ASSIGN_MODE = "USER";

    private static final String DEFAULT_OVERDUE_POLICY = "REMIND";

    private static final int DEFAULT_ALLOW_DELAY_MINUTES = 30;

    /** 历史变更动作 */
    private static final String CHANGE_CREATE = "CREATE";

    private static final String CHANGE_UPDATE = "UPDATE";

    private static final String CHANGE_ENABLE = "ENABLE";

    private static final String CHANGE_DISABLE = "DISABLE";

    /** 编码规则：巡检计划 */
    private static final String RULE_PLAN = "PROD_INSP_PLAN";

    /** 排程预览默认与最长窗口（小时） */
    private static final int DEFAULT_PREVIEW_HOURS = 24;

    private static final int MAX_PREVIEW_HOURS = 168;

    private static final DateTimeFormatter PREVIEW_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private ProdInspPlanMapper planMapper;

    @Autowired
    private ProdInspPlanHistoryMapper historyMapper;

    @Autowired
    private ProductionOrderMapper moMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private InspectionPlanMapper inspectionPlanMapper;

    @Autowired
    private InspectionPlanItemMapper inspectionPlanItemMapper;

    @Autowired
    private IProdInspScheduleService scheduleService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ISysUserService sysUserService;

    @Override
    public IPage<ProdInspPlan> selectPlanPage(Page<ProdInspPlan> page, ProdInspPlan query)
    {
        ProdInspPlan q = query == null ? new ProdInspPlan() : query;
        LambdaQueryWrapper<ProdInspPlan> wrapper = new LambdaQueryWrapper<ProdInspPlan>()
                .like(StringUtils.hasText(q.getPlanCode()), ProdInspPlan::getPlanCode, q.getPlanCode())
                .like(StringUtils.hasText(q.getPlanName()), ProdInspPlan::getPlanName, q.getPlanName())
                .like(StringUtils.hasText(q.getTargetCode()), ProdInspPlan::getTargetCode, q.getTargetCode())
                .like(StringUtils.hasText(q.getTargetName()), ProdInspPlan::getTargetName, q.getTargetName())
                .eq(StringUtils.hasText(q.getPlanType()), ProdInspPlan::getPlanType, q.getPlanType())
                .eq(StringUtils.hasText(q.getTargetType()), ProdInspPlan::getTargetType, q.getTargetType())
                .eq(StringUtils.hasText(q.getRuleType()), ProdInspPlan::getRuleType, q.getRuleType())
                .eq(StringUtils.hasText(q.getPlanStatus()), ProdInspPlan::getPlanStatus, q.getPlanStatus())
                .eq(q.getOwnerId() != null, ProdInspPlan::getOwnerId, q.getOwnerId())
                .orderByDesc(ProdInspPlan::getGmtCreate)
                .orderByDesc(ProdInspPlan::getId);
        return planMapper.selectPage(page, wrapper);
    }

    @Override
    public ProdInspPlan selectPlanById(Long id)
    {
        ProdInspPlan plan = id == null ? null : planMapper.selectById(id);
        if (plan == null)
        {
            throw new ServiceException("巡检计划不存在或已删除");
        }
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long savePlan(ProdInspPlanSaveDTO dto, String operator)
    {
        if (dto == null)
        {
            throw new ServiceException("巡检计划入参不能为空");
        }
        if (dto.getId() == null)
        {
            return createPlan(dto, operator);
        }
        return updatePlan(dto, operator);
    }

    /**
     * 新建计划：编码中心发号，DRAFT/ENABLED 二选一；启用时立即生成窗口任务。
     */
    private Long createPlan(ProdInspPlanSaveDTO dto, String operator)
    {
        ProdInspPlan plan = new ProdInspPlan();
        applyDto(plan, dto);
        plan.setPlanCode(businessCodeService.generate(RULE_PLAN));
        String status = PLAN_ENABLED.equals(dto.getPlanStatus()) ? PLAN_ENABLED : PLAN_DRAFT;
        plan.setPlanStatus(status);
        normalizeDefaults(plan);
        validatePlan(plan);
        plan.setDelFlag("0");
        plan.setCreateBy(operator);
        plan.setUpdateBy(operator);
        planMapper.insert(plan);
        writeHistory(plan.getId(), CHANGE_CREATE, operator);
        if (PLAN_ENABLED.equals(status))
        {
            generateWindowTasks(plan);
        }
        return plan.getId();
    }

    /**
     * 修改计划：不改编号；状态可显式切到 ENABLED/DISABLED，DRAFT 仅用于保持草稿。
     */
    private Long updatePlan(ProdInspPlanSaveDTO dto, String operator)
    {
        ProdInspPlan existing = selectPlanById(dto.getId());
        ProdInspPlan plan = new ProdInspPlan();
        plan.setId(existing.getId());
        applyDto(plan, dto);
        String targetStatus = resolveUpdateStatus(dto.getPlanStatus(), existing.getPlanStatus());
        plan.setPlanStatus(targetStatus);
        normalizeDefaults(plan);
        validatePlan(plan);
        plan.setUpdateBy(operator);
        planMapper.updateById(plan);
        clearNullableFields(plan, operator);

        boolean statusChanged = !targetStatus.equals(existing.getPlanStatus());
        String changeType = statusChanged
                ? (PLAN_ENABLED.equals(targetStatus) ? CHANGE_ENABLE : CHANGE_DISABLE)
                : CHANGE_UPDATE;
        writeHistory(plan.getId(), changeType, operator);
        if (PLAN_ENABLED.equals(targetStatus))
        {
            generateWindowTasks(planMapper.selectById(plan.getId()));
        }
        return plan.getId();
    }

    /**
     * 可空列清理：updateById 会跳过 null 字段，规则/对象切换后旧值必须显式清空，
     * 否则 INTERVAL 改 FIXED_TIME 后旧间隔、物料巡检残留旧工单号。
     */
    private void clearNullableFields(ProdInspPlan plan, String operator)
    {
        planMapper.update(null, new LambdaUpdateWrapper<ProdInspPlan>()
                .eq(ProdInspPlan::getId, plan.getId())
                .set(ProdInspPlan::getEffectiveEnd, plan.getEffectiveEnd())
                .set(ProdInspPlan::getRemark, plan.getRemark())
                .set(ProdInspPlan::getProdOrderId, plan.getProdOrderId())
                .set(ProdInspPlan::getProdOrderNo, plan.getProdOrderNo())
                .set(ProdInspPlan::getProcessId, plan.getProcessId())
                .set(ProdInspPlan::getProcessName, plan.getProcessName())
                .set(ProdInspPlan::getIntervalValue, plan.getIntervalValue())
                .set(ProdInspPlan::getIntervalUnit, plan.getIntervalUnit())
                .set(ProdInspPlan::getFixedTimes, plan.getFixedTimes())
                .set(ProdInspPlan::getShiftCodes, plan.getShiftCodes())
                .set(ProdInspPlan::getUpdateBy, operator)
                .set(ProdInspPlan::getGmtModified, new Date()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removePlanByIds(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的巡检计划");
        }
        for (Long id : ids)
        {
            ProdInspPlan plan = planMapper.selectById(id);
            if (plan == null)
            {
                continue;
            }
            if (PLAN_ENABLED.equals(plan.getPlanStatus()))
            {
                throw new ServiceException("计划[" + plan.getPlanCode() + "]启用中，请先停用再删除");
            }
            planMapper.deleteById(id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePlanStatus(Long id, String targetStatus, String operator)
    {
        if (!PLAN_ENABLED.equals(targetStatus) && !PLAN_DISABLED.equals(targetStatus))
        {
            throw new ServiceException("计划状态只能置为 ENABLED 或 DISABLED");
        }
        ProdInspPlan plan = selectPlanById(id);
        if (targetStatus.equals(plan.getPlanStatus()))
        {
            return;
        }
        if (PLAN_ENABLED.equals(targetStatus))
        {
            validatePlan(plan);
            Long itemCount = inspectionPlanItemMapper.selectCount(new LambdaQueryWrapper<InspectionPlanItem>()
                    .eq(InspectionPlanItem::getPlanId, plan.getBaselineId()));
            if (itemCount == null || itemCount == 0)
            {
                throw new ServiceException("检验方案未配置检验项目，无法启用计划");
            }
        }
        planMapper.update(null, new LambdaUpdateWrapper<ProdInspPlan>()
                .eq(ProdInspPlan::getId, id)
                .set(ProdInspPlan::getPlanStatus, targetStatus)
                .set(ProdInspPlan::getUpdateBy, operator)
                .set(ProdInspPlan::getGmtModified, new Date()));
        writeHistory(id, PLAN_ENABLED.equals(targetStatus) ? CHANGE_ENABLE : CHANGE_DISABLE, operator);
        if (PLAN_ENABLED.equals(targetStatus))
        {
            generateWindowTasks(planMapper.selectById(id));
        }
    }

    @Override
    public List<ProdInspPlanHistory> selectPlanHistory(Long planId)
    {
        if (planId == null)
        {
            throw new ServiceException("巡检计划ID不能为空");
        }
        return historyMapper.selectList(new LambdaQueryWrapper<ProdInspPlanHistory>()
                .eq(ProdInspPlanHistory::getPlanId, planId)
                .orderByDesc(ProdInspPlanHistory::getVersionNo));
    }

    @Override
    public List<String> previewScheduleTimes(Long id, Integer hours)
    {
        ProdInspPlan plan = selectPlanById(id);
        String ruleError = ProdInspScheduleRules.validate(plan);
        if (ruleError != null)
        {
            throw new ServiceException("时间规则不完整，无法预览：" + ruleError);
        }
        int windowHours = hours == null || hours < 1 ? DEFAULT_PREVIEW_HOURS : Math.min(hours, MAX_PREVIEW_HOURS);
        LocalDateTime from = LocalDateTime.now().withSecond(0).withNano(0);
        List<String> result = new ArrayList<>();
        for (LocalDateTime time : scheduleService.previewScheduleTimes(plan, from, from.plusHours(windowHours)))
        {
            result.add(time.format(PREVIEW_FORMAT));
        }
        return result;
    }

    /**
     * DTO → 实体字段搬运（不含状态与编码）。
     */
    private void applyDto(ProdInspPlan plan, ProdInspPlanSaveDTO dto)
    {
        plan.setPlanName(dto.getPlanName());
        plan.setPlanType(dto.getPlanType());
        plan.setTargetType(dto.getTargetType());
        plan.setTargetId(dto.getTargetId());
        plan.setTargetCode(dto.getTargetCode());
        plan.setTargetName(dto.getTargetName());
        plan.setMaterialId(dto.getMaterialId());
        plan.setMaterialCode(dto.getMaterialCode());
        plan.setMaterialName(dto.getMaterialName());
        plan.setProdOrderId(dto.getProdOrderId());
        plan.setProdOrderNo(dto.getProdOrderNo());
        plan.setProcessId(dto.getProcessId());
        plan.setProcessName(dto.getProcessName());
        plan.setBaselineId(dto.getBaselineId());
        plan.setRuleType(dto.getRuleType());
        plan.setIntervalValue(dto.getIntervalValue());
        plan.setIntervalUnit(dto.getIntervalUnit());
        plan.setFixedTimes(dto.getFixedTimes());
        plan.setShiftCodes(dto.getShiftCodes());
        plan.setExecCondition(dto.getExecCondition());
        plan.setFirstExecTime(dto.getFirstExecTime());
        plan.setEffectiveStart(dto.getEffectiveStart());
        plan.setEffectiveEnd(dto.getEffectiveEnd());
        plan.setAllowDelayMinutes(dto.getAllowDelayMinutes());
        plan.setAssignMode(dto.getAssignMode());
        plan.setOwnerId(dto.getOwnerId());
        plan.setOwnerName(dto.getOwnerName());
        plan.setOverduePolicy(dto.getOverduePolicy());
        plan.setRemark(dto.getRemark());
    }

    /**
     * 默认值补齐：对象/规则/负责人/生效日期等 NOT NULL 列必须有值。
     */
    private void normalizeDefaults(ProdInspPlan plan)
    {
        if (!StringUtils.hasText(plan.getPlanType()))
        {
            plan.setPlanType(PLAN_TYPE_PRODUCT);
        }
        if (!StringUtils.hasText(plan.getExecCondition()))
        {
            plan.setExecCondition(DEFAULT_EXEC_CONDITION);
        }
        if (!StringUtils.hasText(plan.getAssignMode()))
        {
            plan.setAssignMode(DEFAULT_ASSIGN_MODE);
        }
        if (!StringUtils.hasText(plan.getOverduePolicy()))
        {
            plan.setOverduePolicy(DEFAULT_OVERDUE_POLICY);
        }
        if (plan.getAllowDelayMinutes() == null || plan.getAllowDelayMinutes() < 0)
        {
            plan.setAllowDelayMinutes(DEFAULT_ALLOW_DELAY_MINUTES);
        }
        if (plan.getEffectiveStart() == null)
        {
            plan.setEffectiveStart(LocalDate.now());
        }
        if (plan.getFirstExecTime() == null)
        {
            plan.setFirstExecTime(LocalDateTime.now().withSecond(0).withNano(0));
        }
        if (plan.getFirstExecTime().toLocalDate().isBefore(plan.getEffectiveStart()))
        {
            plan.setFirstExecTime(plan.getEffectiveStart().atStartOfDay());
        }
    }

    /**
     * 基础校验 + 对象/标准快照回填 + 时间规则校验。
     */
    private void validatePlan(ProdInspPlan plan)
    {
        if (!StringUtils.hasText(plan.getPlanName()))
        {
            throw new ServiceException("计划名称不能为空");
        }
        if (!TARGET_PROD_ORDER.equals(plan.getTargetType()) && !TARGET_MATERIAL.equals(plan.getTargetType()))
        {
            throw new ServiceException("巡检对象类型只支持生产工单（PROD_ORDER）或物料（MATERIAL）");
        }
        if (plan.getTargetId() == null)
        {
            throw new ServiceException("巡检对象不能为空");
        }
        if (plan.getBaselineId() == null)
        {
            throw new ServiceException("检验方案不能为空");
        }
        resolveTarget(plan);
        resolveBaseline(plan);
        resolveOwner(plan);
        if (plan.getEffectiveEnd() != null && plan.getEffectiveEnd().isBefore(plan.getEffectiveStart()))
        {
            throw new ServiceException("生效结束日期不能早于生效开始日期");
        }
        String ruleError = ProdInspScheduleRules.validate(plan);
        if (ruleError != null)
        {
            throw new ServiceException(ruleError);
        }
    }

    /**
     * 巡检对象快照以主档为准：工单取工单号+产品，物料取编码+名称。
     */
    private void resolveTarget(ProdInspPlan plan)
    {
        if (TARGET_PROD_ORDER.equals(plan.getTargetType()))
        {
            ProductionOrder mo = moMapper.selectById(plan.getTargetId());
            if (mo == null)
            {
                throw new ServiceException("巡检对象生产工单不存在或已删除");
            }
            plan.setTargetCode(mo.getMoNo());
            plan.setTargetName(mo.getProductName());
            plan.setProdOrderId(mo.getId());
            plan.setProdOrderNo(mo.getMoNo());
            plan.setMaterialId(mo.getProductId());
            plan.setMaterialCode(mo.getProductCode());
            plan.setMaterialName(mo.getProductName());
            return;
        }
        Material material = materialMapper.selectById(plan.getTargetId());
        if (material == null)
        {
            throw new ServiceException("巡检对象物料不存在或已删除");
        }
        plan.setTargetCode(material.getMaterialCode());
        plan.setTargetName(material.getMaterialName());
        plan.setMaterialId(material.getId());
        plan.setMaterialCode(material.getMaterialCode());
        plan.setMaterialName(material.getMaterialName());
        // 物料巡检与工单无关，清掉入参里可能残留的工单引用
        plan.setProdOrderId(null);
        plan.setProdOrderNo(null);
    }

    /**
     * 检验方案必须存在、已发布且有检验项目，名称以方案主档为准。
     */
    private void resolveBaseline(ProdInspPlan plan)
    {
        InspectionPlan baseline = inspectionPlanMapper.selectById(plan.getBaselineId());
        if (baseline == null)
        {
            throw new ServiceException("检验方案不存在或已删除");
        }
        if (!QualityStatus.PlanStatus.PUBLISHED.equals(baseline.getStatus()))
        {
            throw new ServiceException("检验方案[" + baseline.getPlanName() + "]未发布或已停用，不能用于巡检");
        }
        Long itemCount = inspectionPlanItemMapper.selectCount(new LambdaQueryWrapper<InspectionPlanItem>()
                .eq(InspectionPlanItem::getPlanId, baseline.getId()));
        if (itemCount == null || itemCount == 0)
        {
            throw new ServiceException("检验方案[" + baseline.getPlanName() + "]未配置检验项目");
        }
        plan.setBaselineName(baseline.getPlanName());
    }

    /**
     * 负责人必须落快照：姓名缺失时按用户ID回查中文名。
     */
    private void resolveOwner(ProdInspPlan plan)
    {
        if (plan.getOwnerId() == null)
        {
            throw new ServiceException("计划负责人不能为空");
        }
        if (StringUtils.hasText(plan.getOwnerName()))
        {
            return;
        }
        SysUser user = sysUserService.selectUserById(plan.getOwnerId());
        if (user != null)
        {
            plan.setOwnerName(StringUtils.hasText(user.getCnName()) ? user.getCnName() : user.getUserName());
        }
        if (!StringUtils.hasText(plan.getOwnerName()))
        {
            plan.setOwnerName(String.valueOf(plan.getOwnerId()));
        }
    }

    /**
     * 编辑时状态归一：只接受 ENABLED/DISABLED/DRAFT；DRAFT 仅保持草稿计划。
     */
    private String resolveUpdateStatus(String requested, String current)
    {
        if (!StringUtils.hasText(requested))
        {
            return current;
        }
        if (PLAN_ENABLED.equals(requested) || PLAN_DISABLED.equals(requested))
        {
            return requested;
        }
        if (PLAN_DRAFT.equals(requested))
        {
            return PLAN_DRAFT.equals(current) ? PLAN_DRAFT : PLAN_DISABLED;
        }
        throw new ServiceException("不支持的计划状态: " + requested);
    }

    /**
     * 追加一版完整配置快照，版本号同计划内自增。
     */
    private void writeHistory(Long planId, String changeType, String operator)
    {
        ProdInspPlan snapshot = planMapper.selectById(planId);
        List<ProdInspPlanHistory> latest = historyMapper.selectList(new LambdaQueryWrapper<ProdInspPlanHistory>()
                .eq(ProdInspPlanHistory::getPlanId, planId)
                .orderByDesc(ProdInspPlanHistory::getVersionNo)
                .last("LIMIT 1"));
        int versionNo = latest.isEmpty() ? 1 : latest.get(0).getVersionNo() + 1;
        ProdInspPlanHistory history = new ProdInspPlanHistory();
        history.setPlanId(planId);
        history.setVersionNo(versionNo);
        history.setChangeType(changeType);
        history.setSnapshotJson(JSON.writeValueAsString(snapshot));
        history.setOperatorBy(operator);
        history.setCreateBy(operator);
        history.setUpdateBy(operator);
        historyMapper.insert(history);
    }

    /**
     * 立即补齐未来 24 小时任务，避免启用后到下一次定时扫描之间的空窗。
     */
    private void generateWindowTasks(ProdInspPlan plan)
    {
        if (plan == null)
        {
            return;
        }
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        scheduleService.generateTasksForPlan(plan, now, now.plusHours(IProdInspScheduleService.SCHEDULE_HORIZON_HOURS));
    }
}
