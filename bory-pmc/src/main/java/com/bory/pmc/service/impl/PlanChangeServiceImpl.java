package com.bory.pmc.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.pmc.domain.ChangeLine;
import com.bory.pmc.domain.ChangeOrder;
import com.bory.pmc.domain.DemandLine;
import com.bory.pmc.domain.MpsDemandRel;
import com.bory.pmc.domain.MpsLine;
import com.bory.pmc.domain.MpsPlan;
import com.bory.pmc.domain.SchedulePlan;
import com.bory.pmc.domain.ScheduleTask;
import com.bory.pmc.domain.dto.ChangeSaveRequest;
import com.bory.pmc.domain.vo.CalendarVO;
import com.bory.pmc.domain.vo.ChangeApplyResultVO;
import com.bory.pmc.domain.vo.ChangeLineVO;
import com.bory.pmc.domain.vo.ChangeOrderVO;
import com.bory.pmc.mapper.ChangeLineMapper;
import com.bory.pmc.mapper.ChangeOrderMapper;
import com.bory.pmc.mapper.DemandLineMapper;
import com.bory.pmc.mapper.MpsDemandRelMapper;
import com.bory.pmc.mapper.MpsLineMapper;
import com.bory.pmc.mapper.MpsPlanMapper;
import com.bory.pmc.mapper.SchedulePlanMapper;
import com.bory.pmc.mapper.ScheduleSourceMapper;
import com.bory.pmc.mapper.ScheduleTaskMapper;
import com.bory.pmc.service.IPlanChangeService;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.IDeleteLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * PMC 计划变更服务实现。
 * <p>
 * <b>为什么变更要走审核后才生效</b>：已审核 MPS 行是排程的输入、已排程任务是对外交期承诺的载体，
 * 直接改数量/日期会牵动产能占用、pegging 与承诺，且下游（齐套、监控）都在读这些字段。
 * 所以字段级修改必须落成变更单，第二人审核确认后统一写回，old/new 快照即审计链。
 * </p>
 * <p>
 * <b>生效策略：逐行留痕 + 头汇总，已成功行不回滚</b>。两个候选里没选「整单一个事务」，理由：
 * 变更单的行是按字段独立成立的事实（改日期、改数量可分别成功/失败），整单事务下
 * 「行 20 因目标值被旁路改过而失败」会把行 10 已成功的写回一起回滚，操作者无从判断
 * 目标对象当前到底是什么状态，且回滚生产写操作本身有连锁风险（工单/齐套可能已读走新值）。
 * 逐行留痕把每行的成功/失败与原因固化在 pmc_change_line（applied_flag/apply_time/apply_result），
 * 头 effect_status=FAILED 只是「还有行没生效」的汇总标记，重试时只补失败行、已生效行跳过，天然幂等。
 * 代价是单行「写回目标 + 写痕迹」是两条语句而非同一事务：写回后痕迹写失败属极小概率窗口，
 * 后果（下轮生效报"目标值已变化"）可人工按快照修复，不掩盖为整单回滚更安全。
 * </p>
 * <p>
 * <b>取消类（change_type=CANCEL）是整体动作，不走字段逐行写回</b>：单据不填字段明细，
 * 生效时在单事务里执行目标对象的状态迁移——MPS 行 APPROVED/SCHEDULED → CLOSED
 * （级联取消 PENDING 排程任务、删除 pegging 挂钩并把受影响需求行按剩余覆盖量回落到
 * OPEN/PARTIAL/PLANNED）；排程任务 PENDING → CANCELLED（其 MPS 行不再被其他任务占用时
 * 复位 SCHEDULED → APPROVED 供重排）。已建单/已下达的对象一律拒绝，工单处理属生产侧。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class PlanChangeServiceImpl implements IPlanChangeService
{
    private static final Logger log = LoggerFactory.getLogger(PlanChangeServiceImpl.class);

    /** 被变更对象类型：MPS 明细行 */
    private static final String BIZ_MPS_LINE = "MPS_LINE";

    /** 被变更对象类型：排程任务 */
    private static final String BIZ_SCHEDULE_TASK = "SCHEDULE_TASK";

    /** 审核状态 */
    private static final String AUDIT_DRAFT = "DRAFT";
    private static final String AUDIT_PENDING = "PENDING";
    private static final String AUDIT_APPROVED = "APPROVED";
    private static final String AUDIT_REJECTED = "REJECTED";

    /** 生效状态 */
    private static final String EFFECT_PENDING = "PENDING";
    private static final String EFFECT_APPLIED = "APPLIED";
    private static final String EFFECT_FAILED = "FAILED";

    /** 变更类型字典（erp_pmc_change_type）合法取值 */
    private static final String CHANGE_CANCEL = "CANCEL";

    private static final Set<String> CHANGE_TYPES = Set.of("MPS", "SCHEDULE", "QTY", "DATE", CHANGE_CANCEL);

    /** MPS 行状态（字典 erp_pmc_mps_line_status） */
    private static final String LINE_CLOSED = "CLOSED";
    private static final String LINE_APPROVED = "APPROVED";
    private static final String LINE_SCHEDULED = "SCHEDULED";

    /** 排程任务状态（字典 erp_pmc_schedule_task_status） */
    private static final String TASK_PENDING = "PENDING";
    private static final String TASK_CANCELLED = "CANCELLED";

    /** 任务已进执行的集合：计划侧不再允许取消，须先处理生产工单 */
    private static final Set<String> TASK_EXECUTION_STATUSES =
            Set.of("ORDERED", "RELEASED", "IN_PROGRESS", "COMPLETED");

    /** 需求行状态（字典 erp_pmc_demand_line_status） */
    private static final String DEMAND_LINE_OPEN = "OPEN";
    private static final String DEMAND_LINE_PARTIAL = "PARTIAL";
    private static final String DEMAND_LINE_PLANNED = "PLANNED";
    private static final String DEMAND_LINE_CLOSED = "CLOSED";

    /** 编码中心规则：变更单号 */
    private static final String RULE_CHANGE = "PMC_CHANGE";

    /** 变更原因/备注列宽 */
    private static final int REASON_LIMIT = 500;

    /** 生效结果（行）/生效说明（头）截断宽度 */
    private static final int RESULT_LIMIT = 500;
    private static final int MESSAGE_LIMIT = 1000;

    /** 批量 IN 单批上限 */
    private static final int IN_BATCH = 500;

    @Autowired
    private ChangeOrderMapper changeOrderMapper;

    @Autowired
    private ChangeLineMapper changeLineMapper;

    @Autowired
    private MpsLineMapper mpsLineMapper;

    @Autowired
    private ScheduleTaskMapper scheduleTaskMapper;

    @Autowired
    private MpsPlanMapper mpsPlanMapper;

    @Autowired
    private SchedulePlanMapper schedulePlanMapper;

    @Autowired
    private ScheduleSourceMapper scheduleSourceMapper;

    @Autowired
    private IDeleteLogService deleteLogService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private MpsDemandRelMapper relMapper;

    @Autowired
    private DemandLineMapper demandLineMapper;

    /** 取消类单据是整体动作（关行 + 级联任务 + pegging 释放），必须在单事务里执行 */
    private final TransactionTemplate txTemplate;

    public PlanChangeServiceImpl(PlatformTransactionManager transactionManager)
    {
        this.txTemplate = new TransactionTemplate(transactionManager);
    }

    // ==================== 字段白名单常量表 ====================

    /** bizType -> (fieldName -> 元数据)，服务端唯一权威清单，/fields 与保存校验共用 */
    private static final Map<String, Map<String, ChangeFieldMeta>> WHITELIST = buildWhitelist();

    /** bizType -> 显式排除字段（系统维护列，/fields 返回排除原因） */
    private static final Map<String, List<ChangeFieldMeta>> EXCLUDED = buildExcluded();

    private static Map<String, Map<String, ChangeFieldMeta>> buildWhitelist()
    {
        Map<String, Map<String, ChangeFieldMeta>> map = new LinkedHashMap<>();
        Map<String, ChangeFieldMeta> mps = new LinkedHashMap<>();
        mps.put("planQty", meta("planQty", "计划生产数量", "DECIMAL", true,
                "≥ 0，最多 6 位小数；行状态为 SCHEDULED/ORDERED 时不允许改（数量调整请走排程切片）"));
        mps.put("requiredDate", meta("requiredDate", "需求交期", "DATE", true,
                "日期 yyyy-MM-dd"));
        mps.put("remark", meta("remark", "备注", "STRING", false, "≤ 500 字；传空串表示清空"));
        map.put(BIZ_MPS_LINE, mps);

        Map<String, ChangeFieldMeta> task = new LinkedHashMap<>();
        task.put("scheduleQty", meta("scheduleQty", "排程数量", "DECIMAL", true,
                "> 0，最多 6 位小数；生效后按新量落库，不自动重算工期（重算属排程编辑动作）"));
        task.put("planStartDate", meta("planStartDate", "计划开工日期", "DATE", true,
                "日期 yyyy-MM-dd；不得晚于计划完工日期"));
        task.put("planEndDate", meta("planEndDate", "计划完工日期", "DATE", true,
                "日期 yyyy-MM-dd；必须 ≥ 计划开工日期（含同单改开工日的组合）"));
        task.put("workshopSiteId", meta("workshopSiteId", "车间/产线", "LONG", true,
                "site.id（primary_usage=PRODUCTION 且未删除）；生效时同步刷新编码/名称快照"));
        task.put("priority", meta("priority", "优先级", "INTEGER", true, "1-9，1 最高"));
        task.put("remark", meta("remark", "备注", "STRING", false, "≤ 500 字；传空串表示清空"));
        map.put(BIZ_SCHEDULE_TASK, task);
        return map;
    }

    /**
     * 显式排除清单：状态、单号、主键、productionOrderId、sequenceNo 等由系统/动作接口维护，
     * 变更单携带这些字段一律报错；排除原因随 /fields 返回，供前端做提示文案。
     */
    private static Map<String, List<ChangeFieldMeta>> buildExcluded()
    {
        Map<String, List<ChangeFieldMeta>> map = new LinkedHashMap<>();
        map.put(BIZ_MPS_LINE, List.of(
                meta("lineStatus", "行状态", "EXCLUDED", false, "状态推进走审核/排程回写等动作接口，不随变更单改"),
                meta("id / planId / lineNo", "主键与归属", "EXCLUDED", false, "系统生成，变更单不指向新对象"),
                meta("planNo", "计划单号", "EXCLUDED", false, "编码中心发号，系统维护"),
                meta("grossDemandQty / supplyQty / netQty", "运算快照", "EXCLUDED", false,
                        "净需求运算时点快照，重算生成，不允许人工覆盖"),
                meta("materialId / materialCode / materialName / specModel / baseUnitId / baseUom", "物料快照",
                        "EXCLUDED", false, "由运算从主数据回填，人工改会造成快照漂移"),
                meta("periodStart / periodEnd", "期间边界", "EXCLUDED", false, "由计划期间口径决定")));
        map.put(BIZ_SCHEDULE_TASK, List.of(
                meta("taskStatus", "任务状态", "EXCLUDED", false, "建单/下达/完工回写，不随变更单改"),
                meta("productionOrderId / productionOrderNo", "生产工单", "EXCLUDED", false,
                        "由排程建单动作回写；已建单任务的数量/日期改动须在生产工单侧做"),
                meta("sequenceNo", "同日顺序号", "EXCLUDED", false, "排程服务按同日同线重排，人工指定会冲突"),
                meta("id / planId / lineNo / mpsLineId", "主键与归属", "EXCLUDED", false, "系统生成，变更单不指向新对象"),
                meta("workshopSiteCode / workshopSiteName", "车间快照列", "EXCLUDED", false,
                        "改 workshopSiteId 时服务端自动刷新"),
                meta("materialId / materialCode / materialName / specModel / baseUnitId / baseUom", "物料快照",
                        "EXCLUDED", false, "由排程从主数据回填，人工改会造成快照漂移")));
        return map;
    }

    private static ChangeFieldMeta meta(String name, String label, String type, boolean required, String range)
    {
        ChangeFieldMeta m = new ChangeFieldMeta();
        m.setFieldName(name);
        m.setFieldLabel(label);
        m.setValueType(type);
        m.setRequired(required);
        m.setValueRange(range);
        return m;
    }

    // ==================== 查询 ====================

    @Override
    public List<ChangeFieldGroup> selectChangeableFields()
    {
        List<ChangeFieldGroup> groups = new ArrayList<>();
        for (Map.Entry<String, Map<String, ChangeFieldMeta>> entry : WHITELIST.entrySet())
        {
            ChangeFieldGroup group = new ChangeFieldGroup();
            group.setBizType(entry.getKey());
            group.setBizLabel(BIZ_MPS_LINE.equals(entry.getKey()) ? "MPS计划明细行" : "排程任务");
            // 返回拷贝：常量表是静态对象，防止被下游（或序列化调试）意外改写
            for (ChangeFieldMeta m : entry.getValue().values())
            {
                group.getFields().add(copyMeta(m));
            }
            for (ChangeFieldMeta m : EXCLUDED.getOrDefault(entry.getKey(), List.of()))
            {
                group.getExcludedFields().add(copyMeta(m));
            }
            groups.add(group);
        }
        return groups;
    }

    private static ChangeFieldMeta copyMeta(ChangeFieldMeta src)
    {
        ChangeFieldMeta m = new ChangeFieldMeta();
        m.setFieldName(src.getFieldName());
        m.setFieldLabel(src.getFieldLabel());
        m.setValueType(src.getValueType());
        m.setRequired(src.getRequired());
        m.setValueRange(src.getValueRange());
        return m;
    }

    @Override
    public IPage<ChangeOrderVO> selectOrderPage(Page<ChangeOrder> page, ChangeOrder query)
    {
        ChangeOrder q = query == null ? new ChangeOrder() : query;
        LambdaQueryWrapper<ChangeOrder> wrapper = new LambdaQueryWrapper<ChangeOrder>()
                .like(StringUtils.hasText(q.getChangeNo()), ChangeOrder::getChangeNo, q.getChangeNo())
                .eq(StringUtils.hasText(q.getChangeType()), ChangeOrder::getChangeType, q.getChangeType())
                .eq(StringUtils.hasText(q.getSourceDocType()), ChangeOrder::getSourceDocType,
                        q.getSourceDocType())
                .eq(StringUtils.hasText(q.getAuditStatus()), ChangeOrder::getAuditStatus, q.getAuditStatus())
                .eq(StringUtils.hasText(q.getEffectStatus()), ChangeOrder::getEffectStatus, q.getEffectStatus())
                .like(StringUtils.hasText(q.getSourceDocNo()), ChangeOrder::getSourceDocNo, q.getSourceDocNo())
                .orderByDesc(ChangeOrder::getId);
        IPage<ChangeOrder> pageResult = changeOrderMapper.selectPage(page, wrapper);
        Page<ChangeOrderVO> voPage =
                new Page<>(pageResult.getCurrent(), pageResult.getSize(), pageResult.getTotal());
        List<ChangeOrderVO> records = new ArrayList<>();
        for (ChangeOrder order : pageResult.getRecords())
        {
            records.add(toVo(order, false));
        }
        backfillLineCounts(records);
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public ChangeOrderVO selectOrderById(Long id)
    {
        ChangeOrder order = requireOrder(id);
        ChangeOrderVO vo = toVo(order, true);
        vo.setLines(toLineVoList(selectLines(id)));
        backfillLineCounts(List.of(vo));
        return vo;
    }

    /** 行数一次聚合回填整页（每批 500，无 N+1） */
    private void backfillLineCounts(List<ChangeOrderVO> records)
    {
        if (records.isEmpty())
        {
            return;
        }
        List<Long> ids = records.stream().map(ChangeOrderVO::getId).toList();
        Map<Long, Integer> counts = new HashMap<>();
        for (List<Long> chunk : partition(ids, IN_BATCH))
        {
            for (ChangeOrderVO stat : changeLineMapper.selectLineCounts(chunk))
            {
                counts.put(stat.getId(), stat.getLineCount());
            }
        }
        for (ChangeOrderVO vo : records)
        {
            vo.setLineCount(counts.getOrDefault(vo.getId(), 0));
        }
    }

    // ==================== 保存 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeOrderVO createOrder(ChangeSaveRequest request, String operator)
    {
        if (request == null)
        {
            throw new ServiceException("变更单信息不能为空");
        }
        ValidatedOrder validated = validateRequest(request);
        TargetSnapshot target = validated.target;

        ChangeOrder entity = new ChangeOrder();
        entity.setChangeNo(businessCodeService.generate(RULE_CHANGE));
        entity.setChangeType(request.getChangeType().trim());
        entity.setSourceDocType(target.bizType);
        entity.setSourceDocId(target.bizId);
        entity.setSourceDocNo(target.bizNo);
        entity.setChangeReason(request.getChangeReason().trim());
        entity.setAuditStatus(AUDIT_DRAFT);
        entity.setEffectStatus(EFFECT_PENDING);
        entity.setRemark(trimOrNull(request.getRemark()));
        changeOrderMapper.insert(entity);

        for (ValidatedLine line : validated.lines)
        {
            changeLineMapper.insert(line.toEntity(entity.getId(), operator));
        }
        return toVo(entity, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOrder(ChangeSaveRequest request, String operator)
    {
        if (request == null || request.getId() == null)
        {
            throw new ServiceException("变更单ID不能为空");
        }
        ChangeOrder current = requireOrder(request.getId());
        requireDraft(current);
        ValidatedOrder validated = validateRequest(request);
        TargetSnapshot target = validated.target;

        // 目标对象可换（仍是 DRAFT 草稿）：头快照随之整体重写
        ChangeOrder patch = new ChangeOrder();
        patch.setId(current.getId());
        patch.setChangeType(request.getChangeType().trim());
        patch.setSourceDocType(target.bizType);
        patch.setSourceDocId(target.bizId);
        patch.setSourceDocNo(target.bizNo);
        patch.setChangeReason(request.getChangeReason().trim());
        patch.setRemark(trimOrNull(request.getRemark()));
        patch.setUpdateBy(operator);
        changeOrderMapper.updateById(patch);

        // 行整体替换并重编行号（10 步进）：增量 diff 复杂度不值当，草稿行本就要重新快照 old 值
        changeLineMapper.delete(new LambdaQueryWrapper<ChangeLine>()
                .eq(ChangeLine::getChangeId, current.getId()));
        for (ValidatedLine line : validated.lines)
        {
            changeLineMapper.insert(line.toEntity(current.getId(), operator));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOrders(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的变更单");
        }
        for (List<Long> chunk : partition(List.of(ids), IN_BATCH))
        {
            List<ChangeOrder> orders = changeOrderMapper
                    .selectList(new LambdaQueryWrapper<ChangeOrder>().in(ChangeOrder::getId, chunk));
            if (orders.size() != chunk.size())
            {
                throw new ServiceException("变更单不存在或已删除");
            }
            for (ChangeOrder order : orders)
            {
                requireDraft(order);
                Map<String, Object> snapshot = new LinkedHashMap<>();
                snapshot.put("id", order.getId());
                snapshot.put("changeNo", order.getChangeNo());
                snapshot.put("changeType", order.getChangeType());
                snapshot.put("sourceDocType", order.getSourceDocType());
                snapshot.put("sourceDocNo", order.getSourceDocNo());
                snapshot.put("changeReason", order.getChangeReason());
                snapshot.put("auditStatus", order.getAuditStatus());
                snapshot.put("effectStatus", order.getEffectStatus());
                deleteLogService.record("PMC", "CHANGE_ORDER", order.getId(), order.getChangeNo(),
                        snapshot, null, operator);
            }
            // 头表有 del_flag 逻辑删；行表是审计记录无 del_flag，随草稿物理清理
            changeLineMapper.delete(new LambdaQueryWrapper<ChangeLine>()
                    .in(ChangeLine::getChangeId, chunk));
            // 删除前清理同变更号的历史删除行，避免 uk_pmc_change_no 二次软删 1062
            changeOrderMapper.purgeDeletedChangeKeys(chunk);
            changeOrderMapper.deleteByIds(chunk);
        }
    }

    // ==================== 提交 / 审核 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id, String operator)
    {
        ChangeOrder order = requireOrder(id);
        requireDraft(order);
        List<ChangeLine> lines = selectLines(id);
        if (CHANGE_CANCEL.equals(order.getChangeType()))
        {
            if (!lines.isEmpty())
            {
                throw new ServiceException("取消类变更单不应包含字段明细，请删除后重新提交");
            }
            // 提交时点重新校验：草稿放置期间目标对象可能已被推进（被排程/已建单）
            requireCancelable(order.getSourceDocType(),
                    loadTarget(order.getSourceDocType(), order.getSourceDocId()));
        }
        else
        {
            if (lines.isEmpty())
            {
                throw new ServiceException("变更单没有明细行，不能提交");
            }
            // 提交时点重新校验：草稿放置期间目标对象状态可能已被推进（被排程/已建单）
            for (ChangeLine line : lines)
            {
                Object target = loadTarget(line.getBizType(), line.getBizId());
                ChangeFieldMeta field = requireFieldMeta(line.getBizType(), line.getFieldName());
                requireStatusChangeable(line.getBizType(), target, field);
            }
        }
        ChangeOrder patch = new ChangeOrder();
        patch.setId(order.getId());
        patch.setAuditStatus(AUDIT_PENDING);
        patch.setApplyBy(operator);
        patch.setApplyTime(LocalDateTime.now());
        patch.setUpdateBy(operator);
        changeOrderMapper.updateById(patch);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, ChangeSaveRequest.AuditRequest request, String operator)
    {
        ChangeOrder order = requireOrder(id);
        if (!AUDIT_PENDING.equals(order.getAuditStatus()))
        {
            throw new ServiceException("仅待审核的变更单可审核，当前状态 " + order.getAuditStatus()
                    + (AUDIT_APPROVED.equals(order.getAuditStatus()) ? "（重复审核被拒绝）" : ""));
        }
        if (request == null || request.getApproved() == null)
        {
            throw new ServiceException("审核结论（approved）不能为空");
        }
        ChangeOrder patch = new ChangeOrder();
        patch.setId(order.getId());
        patch.setAuditBy(operator);
        patch.setAuditTime(LocalDateTime.now());
        patch.setAuditRemark(trimOrNull(request.getAuditRemark()));
        patch.setUpdateBy(operator);
        if (request.getApproved())
        {
            patch.setAuditStatus(AUDIT_APPROVED);
            patch.setEffectStatus(EFFECT_PENDING);
        }
        else
        {
            // 驳回：记录意见。effect_status 维持 PENDING（列非空且无独立"不适用"值），
            // 可生效性一律以 audit_status=APPROVED 为准，REJECTED 单在生效入口即被拒
            patch.setAuditStatus(AUDIT_REJECTED);
        }
        changeOrderMapper.updateById(patch);
    }

    // ==================== 生效 ====================

    /**
     * 生效执行。刻意<b>不</b>开整单事务（见类注释「逐行留痕」策略）：
     * 每行「写回目标 + 回写痕迹」独立提交，任一失败不回滚已成功行，重试只补失败行。
     * 除整方法外本类写操作均带 @Transactional。
     */
    @Override
    public ChangeApplyResultVO apply(Long id, String operator)
    {
        ChangeOrder order = requireOrder(id);
        if (!AUDIT_APPROVED.equals(order.getAuditStatus()))
        {
            throw new ServiceException("变更单未审核通过（当前审核状态 " + order.getAuditStatus() + "），不能生效");
        }
        if (EFFECT_APPLIED.equals(order.getEffectStatus()))
        {
            throw new ServiceException("变更单【" + order.getChangeNo() + "】已生效，请勿重复操作");
        }
        if (CHANGE_CANCEL.equals(order.getChangeType()))
        {
            return applyCancelOrder(order, operator);
        }
        List<ChangeLine> lines = selectLines(id);
        if (lines.isEmpty())
        {
            throw new ServiceException("变更单没有明细行，无法生效");
        }

        ChangeApplyResultVO result = new ChangeApplyResultVO();
        result.setChangeId(order.getId());
        result.setChangeNo(order.getChangeNo());
        int applied = 0;
        int failed = 0;
        List<String> failures = new ArrayList<>();
        // 行号升序 = 业务序：先改开工日再改完工日时，后续行读到的是前一行写回后的新值
        for (ChangeLine line : lines)
        {
            ChangeApplyResultVO.LineResult lr = new ChangeApplyResultVO.LineResult();
            lr.setLineNo(line.getLineNo());
            lr.setFieldName(line.getFieldName());
            lr.setFieldLabel(line.getFieldLabel());
            if (Boolean.TRUE.equals(line.getAppliedFlag()))
            {
                lr.setAppliedFlag(true);
                lr.setApplyResult(StringUtils.hasText(line.getApplyResult()) ? line.getApplyResult() : "此前已生效");
                result.getLines().add(lr);
                applied++;
                continue;
            }
            String reason = applyLine(line, operator);
            lr.setAppliedFlag(reason == null);
            lr.setApplyResult(reason == null ? "已写回目标对象" : reason);
            result.getLines().add(lr);
            if (reason == null)
            {
                applied++;
            }
            else
            {
                failed++;
                failures.add("行" + line.getLineNo() + " " + line.getFieldName() + "：" + reason);
            }
        }

        String summary;
        String effectStatus;
        if (failed == 0)
        {
            effectStatus = EFFECT_APPLIED;
            summary = "全部 " + applied + " 行已生效";
        }
        else
        {
            effectStatus = EFFECT_FAILED;
            summary = "成功 " + applied + " 行，失败 " + failed + " 行：" + String.join("；", failures);
        }
        summary = truncate(summary, MESSAGE_LIMIT);
        markEffect(order, effectStatus, summary, operator);

        result.setTotalLines(lines.size());
        result.setAppliedCount(applied);
        result.setFailedCount(failed);
        result.setEffectStatus(effectStatus);
        result.setEffectMessage(summary);
        return result;
    }

    /** 头表回写生效状态/说明（普通单与取消单共用） */
    private void markEffect(ChangeOrder order, String effectStatus, String summary, String operator)
    {
        ChangeOrder patch = new ChangeOrder();
        patch.setId(order.getId());
        patch.setEffectStatus(effectStatus);
        patch.setEffectMessage(summary);
        patch.setUpdateBy(operator);
        if (EFFECT_APPLIED.equals(effectStatus))
        {
            patch.setEffectTime(LocalDateTime.now());
        }
        changeOrderMapper.updateById(patch);
    }

    // ==================== 取消生效（整体动作，单事务） ====================

    /**
     * 取消类单据的生效：目标对象状态迁移 + 级联清理在同一事务里完成，失败整体回滚。
     * 与字段写回不同，取消是不可拆分的动作（关行与释放 pegging 只做一半会让计划与需求覆盖量互相矛盾）。
     */
    private ChangeApplyResultVO applyCancelOrder(ChangeOrder order, String operator)
    {
        ChangeApplyResultVO result = new ChangeApplyResultVO();
        result.setChangeId(order.getId());
        result.setChangeNo(order.getChangeNo());
        result.setTotalLines(1);

        ChangeApplyResultVO.LineResult lr = new ChangeApplyResultVO.LineResult();
        lr.setLineNo(10);
        lr.setFieldName("cancel");
        lr.setFieldLabel("取消动作");

        String summary;
        String effectStatus;
        try
        {
            String detail = txTemplate.execute(status -> cancelWholeOrder(order, operator));
            lr.setAppliedFlag(true);
            lr.setApplyResult(detail);
            result.setAppliedCount(1);
            result.setFailedCount(0);
            effectStatus = EFFECT_APPLIED;
            summary = detail;
        }
        catch (ServiceException e)
        {
            log.warn("取消类变更单生效失败，回写失败状态：changeId={}, changeNo={}, sourceDocType={}, sourceDocId={}",
                    order.getId(), order.getChangeNo(), order.getSourceDocType(), order.getSourceDocId(), e);
            lr.setAppliedFlag(false);
            lr.setApplyResult(e.getMessage());
            result.setAppliedCount(0);
            result.setFailedCount(1);
            effectStatus = EFFECT_FAILED;
            summary = "取消失败：" + e.getMessage();
        }
        catch (Exception e)
        {
            log.error("取消类变更单生效异常，回写失败状态：changeId={}, changeNo={}, sourceDocType={}, sourceDocId={}",
                    order.getId(), order.getChangeNo(), order.getSourceDocType(), order.getSourceDocId(), e);
            lr.setAppliedFlag(false);
            lr.setApplyResult("取消执行异常：" + e.getMessage());
            result.setAppliedCount(0);
            result.setFailedCount(1);
            effectStatus = EFFECT_FAILED;
            summary = "取消执行异常：" + e.getMessage();
        }
        result.getLines().add(lr);
        summary = truncate(summary, MESSAGE_LIMIT);
        markEffect(order, effectStatus, summary, operator);
        result.setEffectStatus(effectStatus);
        result.setEffectMessage(summary);
        return result;
    }

    private String cancelWholeOrder(ChangeOrder order, String operator)
    {
        Object target = loadTarget(order.getSourceDocType(), order.getSourceDocId());
        requireCancelable(order.getSourceDocType(), target);
        if (BIZ_MPS_LINE.equals(order.getSourceDocType()))
        {
            return cancelMpsLine((MpsLine) target, operator);
        }
        return cancelScheduleTask((ScheduleTask) target, operator);
    }

    /** MPS 行取消：级联取消待建单任务 → 关行 → 删 pegging 并按剩余覆盖量回落需求行状态 */
    private String cancelMpsLine(MpsLine line, String operator)
    {
        Long lineId = line.getId();
        String fromStatus = line.getLineStatus();

        List<ScheduleTask> tasks = scheduleTaskMapper.selectList(new LambdaQueryWrapper<ScheduleTask>()
                .eq(ScheduleTask::getMpsLineId, lineId));
        List<Long> executing = new ArrayList<>();
        List<Long> cancellable = new ArrayList<>();
        for (ScheduleTask task : tasks)
        {
            if (TASK_EXECUTION_STATUSES.contains(task.getTaskStatus()))
            {
                executing.add(task.getId());
            }
            else if (TASK_PENDING.equals(task.getTaskStatus()))
            {
                cancellable.add(task.getId());
            }
        }
        if (!executing.isEmpty())
        {
            throw new ServiceException("MPS 行存在已建单/已下达的排程任务（" + executing.size()
                    + " 个），请先在生产侧处理对应工单");
        }
        int cancelledTasks = 0;
        if (!cancellable.isEmpty())
        {
            ScheduleTask patch = new ScheduleTask();
            patch.setUpdateBy(operator);
            cancelledTasks = scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                    .in(ScheduleTask::getId, cancellable)
                    .eq(ScheduleTask::getTaskStatus, TASK_PENDING)
                    .set(ScheduleTask::getTaskStatus, TASK_CANCELLED));
        }

        // 行状态唯一写入点走同一条带 from 守卫的语句（排程切片与取消共用）
        int closed = scheduleTaskMapper.updateMpsLineStatus(List.of(lineId), fromStatus, LINE_CLOSED, operator);
        if (closed != 1)
        {
            throw new ServiceException("MPS 行状态已被他处推进（当前不是 " + fromStatus + "），请刷新后重试");
        }

        String demandNote = "无需求挂钩";
        List<MpsDemandRel> rels = relMapper.selectList(new LambdaQueryWrapper<MpsDemandRel>()
                .eq(MpsDemandRel::getMpsLineId, lineId));
        if (!rels.isEmpty())
        {
            List<Long> demandLineIds = rels.stream().map(MpsDemandRel::getDemandLineId)
                    .distinct().toList();
            relMapper.delete(new LambdaQueryWrapper<MpsDemandRel>()
                    .eq(MpsDemandRel::getMpsLineId, lineId));
            demandNote = releaseDemandLines(demandLineIds, operator);
        }
        return "取消生效：MPS 行 L" + line.getLineNo() + " " + fromStatus + "→CLOSED，取消排程任务 "
                + cancelledTasks + " 个，" + demandNote;
    }

    /**
     * 删挂钩后的需求行状态回落：按跨计划剩余覆盖量与需求量重算，CLOSED 行不动。
     * 返回给操作者看的汇总文案。
     */
    private String releaseDemandLines(List<Long> demandLineIds, String operator)
    {
        Map<Long, BigDecimal> covered = new HashMap<>();
        for (List<Long> batch : partition(demandLineIds, IN_BATCH))
        {
            for (MpsDemandRel sum : relMapper.sumAllocatedQtyByDemandLineIds(batch))
            {
                covered.put(sum.getDemandLineId(), sum.getAllocatedQty());
            }
        }
        Map<String, List<Long>> byStatus = new LinkedHashMap<>();
        for (List<Long> batch : partition(demandLineIds, IN_BATCH))
        {
            for (DemandLine demandLine : demandLineMapper.selectBatchIds(batch))
            {
                if (DEMAND_LINE_CLOSED.equals(demandLine.getLineStatus()))
                {
                    continue;
                }
                BigDecimal remaining = covered.getOrDefault(demandLine.getId(), BigDecimal.ZERO);
                BigDecimal demandQty = demandLine.getDemandQty() == null
                        ? BigDecimal.ZERO : demandLine.getDemandQty();
                String targetStatus;
                if (remaining.signum() <= 0)
                {
                    targetStatus = DEMAND_LINE_OPEN;
                }
                else if (remaining.compareTo(demandQty) >= 0)
                {
                    targetStatus = DEMAND_LINE_PLANNED;
                }
                else
                {
                    targetStatus = DEMAND_LINE_PARTIAL;
                }
                if (!targetStatus.equals(demandLine.getLineStatus()))
                {
                    byStatus.computeIfAbsent(targetStatus, k -> new ArrayList<>()).add(demandLine.getId());
                }
            }
        }
        int updated = 0;
        for (Map.Entry<String, List<Long>> entry : byStatus.entrySet())
        {
            for (List<Long> batch : partition(entry.getValue(), IN_BATCH))
            {
                updated += relMapper.resetDemandLineStatus(batch, entry.getKey(), operator);
            }
        }
        StringBuilder note = new StringBuilder("释放需求挂钩 ").append(demandLineIds.size()).append(" 行");
        if (updated == 0)
        {
            note.append("（覆盖量未变，无需回落）");
        }
        else
        {
            note.append("（状态回落 ").append(updated).append(" 行）");
        }
        return note.toString();
    }

    /** 排程任务取消：PENDING → CANCELLED；其 MPS 行不再被其他任务占用时复位 SCHEDULED → APPROVED */
    private String cancelScheduleTask(ScheduleTask task, String operator)
    {
        ScheduleTask patch = new ScheduleTask();
        patch.setUpdateBy(operator);
        int updated = scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                .eq(ScheduleTask::getId, task.getId())
                .eq(ScheduleTask::getTaskStatus, TASK_PENDING)
                .set(ScheduleTask::getTaskStatus, TASK_CANCELLED));
        if (updated != 1)
        {
            throw new ServiceException("排程任务状态已被他处推进，请刷新后重试");
        }
        String lineNote = "任务未关联 MPS 行";
        if (task.getMpsLineId() != null)
        {
            Long remaining = scheduleTaskMapper.selectCount(new LambdaQueryWrapper<ScheduleTask>()
                    .eq(ScheduleTask::getMpsLineId, task.getMpsLineId())
                    .ne(ScheduleTask::getTaskStatus, TASK_CANCELLED));
            if (remaining != null && remaining == 0)
            {
                int reset = scheduleTaskMapper.updateMpsLineStatus(List.of(task.getMpsLineId()),
                        LINE_SCHEDULED, LINE_APPROVED, operator);
                lineNote = reset == 1
                        ? "MPS 行已复位 SCHEDULED→APPROVED，可重新排程"
                        : "MPS 行当前不是已排程状态，未复位";
            }
            else
            {
                lineNote = "MPS 行仍被其他任务占用（" + remaining + " 个），保持已排程";
            }
        }
        return "取消生效：排程任务 L" + task.getLineNo() + " PENDING→CANCELLED；" + lineNote;
    }

    /** 单行写回；成功返回 null，失败返回原因（同时把痕迹回写 pmc_change_line） */
    private String applyLine(ChangeLine line, String operator)
    {
        String reason;
        try
        {
            reason = doApplyLine(line, operator);
        }
        catch (ServiceException e)
        {
            log.warn("计划变更行写回失败：changeId={}, lineId={}, lineNo={}, bizType={}, bizId={}, fieldName={}",
                    line.getChangeId(), line.getId(), line.getLineNo(), line.getBizType(), line.getBizId(),
                    line.getFieldName(), e);
            reason = e.getMessage();
        }
        catch (Exception e)
        {
            log.error("计划变更行写回异常：changeId={}, lineId={}, lineNo={}, bizType={}, bizId={}, fieldName={}",
                    line.getChangeId(), line.getId(), line.getLineNo(), line.getBizType(), line.getBizId(),
                    line.getFieldName(), e);
            reason = "写回异常：" + e.getMessage();
        }
        ChangeLine trace = new ChangeLine();
        trace.setAppliedFlag(reason == null);
        trace.setApplyTime(LocalDateTime.now());
        trace.setApplyResult(truncate(reason == null
                ? "已生效：" + line.getOldValue() + " → " + line.getNewValue()
                : reason, RESULT_LIMIT));
        changeLineMapper.update(trace, new LambdaQueryWrapper<ChangeLine>()
                .eq(ChangeLine::getId, line.getId()));
        return reason;
    }

    private String doApplyLine(ChangeLine line, String operator)
    {
        ChangeFieldMeta field = requireFieldMeta(line.getBizType(), line.getFieldName());
        Object target = loadTarget(line.getBizType(), line.getBizId());

        // 乐观核对：生效前目标当前值必须仍等于申请时快照，否则说明有人绕过变更单直接改过
        String currentText = currentText(line.getBizType(), target, field);
        if (!sameText(field, line.getOldValue(), currentText))
        {
            throw new ServiceException("目标值已变化，请撤回重填（申请快照 " + nullToDash(line.getOldValue())
                    + "，当前 " + nullToDash(currentText) + "）");
        }
        requireStatusChangeable(line.getBizType(), target, field);
        validateAtApply(line, field, target);

        switch (line.getBizType() + "." + line.getFieldName())
        {
            case "MPS_LINE.planQty" -> {
                BigDecimal qty = decimal(line.getNewValue());
                MpsLine patch = new MpsLine();
                patch.setUpdateBy(operator);
                mpsLineMapper.update(patch, new LambdaUpdateWrapper<MpsLine>()
                        .eq(MpsLine::getId, line.getBizId()).set(MpsLine::getPlanQty, qty));
            }
            case "MPS_LINE.requiredDate" -> {
                LocalDate date = LocalDate.parse(line.getNewValue());
                MpsLine patch = new MpsLine();
                patch.setUpdateBy(operator);
                mpsLineMapper.update(patch, new LambdaUpdateWrapper<MpsLine>()
                        .eq(MpsLine::getId, line.getBizId()).set(MpsLine::getRequiredDate, date));
            }
            case "MPS_LINE.remark" -> {
                MpsLine patch = new MpsLine();
                patch.setUpdateBy(operator);
                mpsLineMapper.update(patch, new LambdaUpdateWrapper<MpsLine>()
                        .eq(MpsLine::getId, line.getBizId()).set(MpsLine::getRemark, line.getNewValue()));
            }
            case "SCHEDULE_TASK.scheduleQty" -> {
                BigDecimal qty = decimal(line.getNewValue());
                ScheduleTask patch = new ScheduleTask();
                patch.setUpdateBy(operator);
                scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                        .eq(ScheduleTask::getId, line.getBizId()).set(ScheduleTask::getScheduleQty, qty));
            }
            case "SCHEDULE_TASK.planStartDate" -> {
                LocalDate date = LocalDate.parse(line.getNewValue());
                ScheduleTask patch = new ScheduleTask();
                patch.setUpdateBy(operator);
                scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                        .eq(ScheduleTask::getId, line.getBizId()).set(ScheduleTask::getPlanStartDate, date));
            }
            case "SCHEDULE_TASK.planEndDate" -> {
                LocalDate date = LocalDate.parse(line.getNewValue());
                ScheduleTask patch = new ScheduleTask();
                patch.setUpdateBy(operator);
                scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                        .eq(ScheduleTask::getId, line.getBizId()).set(ScheduleTask::getPlanEndDate, date));
            }
            case "SCHEDULE_TASK.workshopSiteId" -> {
                Long siteId = Long.parseLong(line.getNewValue());
                CalendarVO.WorkshopOption site = requireSite(siteId);
                // 编码/名称快照随 id 一起刷新，否则列表与实况漂移
                ScheduleTask patch = new ScheduleTask();
                patch.setWorkshopSiteCode(site.getSiteCode());
                patch.setWorkshopSiteName(site.getSiteName());
                patch.setUpdateBy(operator);
                scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                        .eq(ScheduleTask::getId, line.getBizId())
                        .set(ScheduleTask::getWorkshopSiteId, site.getSiteId()));
            }
            case "SCHEDULE_TASK.priority" -> {
                Integer priority = Integer.parseInt(line.getNewValue());
                ScheduleTask patch = new ScheduleTask();
                patch.setUpdateBy(operator);
                scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                        .eq(ScheduleTask::getId, line.getBizId()).set(ScheduleTask::getPriority, priority));
            }
            case "SCHEDULE_TASK.remark" -> {
                ScheduleTask patch = new ScheduleTask();
                patch.setUpdateBy(operator);
                scheduleTaskMapper.update(patch, new LambdaUpdateWrapper<ScheduleTask>()
                        .eq(ScheduleTask::getId, line.getBizId()).set(ScheduleTask::getRemark,
                                line.getNewValue()));
            }
            default -> throw new ServiceException("字段未接入生效分派：" + line.getFieldName());
        }
        return null;
    }

    /**
     * 生效点的行级校验：范围（防快照表被直接改过）+ 日期跨字段一致性。
     * 日期一致性对「同行」与「另一头」都查：另一头可能已在本单前序行生效或被旁路改过，
     * 一律以刚重读的当前值为基准。
     */
    private void validateAtApply(ChangeLine line, ChangeFieldMeta field, Object target)
    {
        switch (line.getBizType() + "." + line.getFieldName())
        {
            case "MPS_LINE.planQty" -> {
                if (decimal(line.getNewValue()).signum() < 0)
                {
                    throw new ServiceException("计划生产数量不能为负数");
                }
            }
            case "SCHEDULE_TASK.scheduleQty" -> {
                if (decimal(line.getNewValue()).signum() <= 0)
                {
                    throw new ServiceException("排程数量必须大于 0");
                }
            }
            case "SCHEDULE_TASK.priority" -> {
                int p = Integer.parseInt(line.getNewValue());
                if (p < 1 || p > 9)
                {
                    throw new ServiceException("优先级必须为 1-9");
                }
            }
            case "SCHEDULE_TASK.workshopSiteId" -> requireSite(Long.parseLong(line.getNewValue()));
            case "SCHEDULE_TASK.planStartDate" -> {
                ScheduleTask task = (ScheduleTask) target;
                LocalDate start = LocalDate.parse(line.getNewValue());
                if (task.getPlanEndDate() != null && start.isAfter(task.getPlanEndDate()))
                {
                    throw new ServiceException("计划开工日期 " + start + " 晚于当前完工日期 "
                            + task.getPlanEndDate() + "，请在同一变更单内一并变更完工日期");
                }
            }
            case "SCHEDULE_TASK.planEndDate" -> {
                ScheduleTask task = (ScheduleTask) target;
                LocalDate end = LocalDate.parse(line.getNewValue());
                if (task.getPlanStartDate() != null && end.isBefore(task.getPlanStartDate()))
                {
                    throw new ServiceException("计划完工日期必须 ≥ 计划开工日期 " + task.getPlanStartDate());
                }
            }
            default ->
            {
                // requiredDate/remark 无额外范围
            }
        }
    }

    // ==================== 行校验与快照 ====================

    /** 规范化后的待落库行（行号在整单校验通过后按 10 步进统一重编） */
    private static class ValidatedLine
    {
        private TargetSnapshot target;
        private Integer lineNo;
        private String fieldName;
        private String fieldLabel;
        private String oldValue;
        private String newValue;

        private ChangeLine toEntity(Long changeId, String operator)
        {
            ChangeLine entity = new ChangeLine();
            entity.setChangeId(changeId);
            entity.setLineNo(lineNo);
            entity.setBizType(target.bizType);
            entity.setBizId(target.bizId);
            entity.setBizNo(target.bizNo);
            entity.setFieldName(fieldName);
            entity.setFieldLabel(fieldLabel);
            entity.setOldValue(oldValue);
            entity.setNewValue(newValue);
            entity.setAppliedFlag(false);
            entity.setCreateBy(operator);
            entity.setCreateTime(LocalDateTime.now());
            return entity;
        }
    }

    /** 目标对象快照（类型/ID/单号），头表 source_doc_* 与行表 biz_* 共用 */
    private static class TargetSnapshot
    {
        private String bizType;
        private Long bizId;
        private String bizNo;
        private Object entity;
    }

    /** 整单校验结果：头级目标快照 + 规范化行（取消类没有字段行，lines 为空） */
    private static class ValidatedOrder
    {
        private TargetSnapshot target;
        private List<ValidatedLine> lines;
    }

    /**
     * 校验整单入参并生成规范化结果（含 old 值快照）。
     * 同一目标对象（bizType+bizId）：整单锁定一个对象，头行快照一致，生效重读不会跨对象错乱。
     * 取消类单据不填字段明细，只做目标对象快照与可取消性守卫。
     */
    private ValidatedOrder validateRequest(ChangeSaveRequest request)
    {
        if (!StringUtils.hasText(request.getBizType()) || request.getBizId() == null)
        {
            throw new ServiceException("被变更对象类型与ID不能为空");
        }
        Map<String, ChangeFieldMeta> allowed = WHITELIST.get(request.getBizType().trim());
        if (allowed == null)
        {
            throw new ServiceException("不支持的被变更对象类型：" + request.getBizType() + "，允许 MPS_LINE/SCHEDULE_TASK");
        }
        boolean cancel = CHANGE_CANCEL.equals(trimOrNull(request.getChangeType()));
        if (!CHANGE_TYPES.contains(trimOrNull(request.getChangeType())))
        {
            throw new ServiceException("变更类型不合法（字典 erp_pmc_change_type：MPS/SCHEDULE/QTY/DATE/CANCEL）");
        }
        if (!StringUtils.hasText(request.getChangeReason()))
        {
            throw new ServiceException("变更原因不能为空");
        }
        if (request.getChangeReason().trim().length() > REASON_LIMIT)
        {
            throw new ServiceException("变更原因不能超过 " + REASON_LIMIT + " 字");
        }
        if (trimOrNull(request.getRemark()) != null && request.getRemark().trim().length() > REASON_LIMIT)
        {
            throw new ServiceException("备注不能超过 " + REASON_LIMIT + " 字");
        }

        ValidatedOrder result = new ValidatedOrder();
        result.target = snapshotTarget(request.getBizType().trim(), request.getBizId());
        if (cancel)
        {
            if (request.getLines() != null && !request.getLines().isEmpty())
            {
                throw new ServiceException("取消类变更单不填写字段明细，生效时整体取消目标对象");
            }
            requireCancelable(result.target.bizType, result.target.entity);
            result.lines = List.of();
            return result;
        }

        if (request.getLines() == null || request.getLines().isEmpty())
        {
            throw new ServiceException("至少添加一行变更明细");
        }
        if (request.getLines().size() > allowed.size())
        {
            throw new ServiceException("明细行数超过该对象可变更字段数，同一字段不能重复变更");
        }

        List<ValidatedLine> lines = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        for (ChangeSaveRequest.Line in : request.getLines())
        {
            if (in == null || !StringUtils.hasText(in.getFieldName()))
            {
                throw new ServiceException("明细行字段名不能为空");
            }
            String fieldName = in.getFieldName().trim();
            ChangeFieldMeta field = allowed.get(fieldName);
            if (field == null)
            {
                throw new ServiceException("字段 " + fieldName + " 不在变更白名单内（状态/单号/ID/工单/序号等由系统维护，"
                        + "可变更字段见 /pmc/change/fields）");
            }
            if (!seen.add(fieldName))
            {
                throw new ServiceException("同一字段重复变更：" + fieldName);
            }
            ValidatedLine line = new ValidatedLine();
            line.target = result.target;
            line.fieldName = fieldName;
            line.fieldLabel = field.getFieldLabel();
            line.oldValue = currentText(result.target.bizType, result.target.entity, field);
            line.newValue = normalizeValue(result.target.bizType, field, in.getNewValue(), line.oldValue);
            lines.add(line);
        }
        // 日期跨字段（新值 vs 新值/当前值组合）必须在整单层面校验
        validateDatePair(lines, result.target.entity);
        // 目标对象当前状态是否允许该字段被变更（显式守卫，不靠前端）
        for (ValidatedLine line : lines)
        {
            requireStatusChangeable(result.target.bizType, result.target.entity,
                    allowed.get(line.fieldName));
        }
        // 行号统一按 10 步进重编（入参顺序即业务展示顺序，前端传什么行号都不信）
        int lineNo = 10;
        for (ValidatedLine line : lines)
        {
            line.lineNo = lineNo;
            lineNo += 10;
        }
        result.lines = lines;
        return result;
    }

    private TargetSnapshot snapshotTarget(String bizType, Long bizId)
    {
        TargetSnapshot snap = new TargetSnapshot();
        snap.bizType = bizType;
        snap.bizId = bizId;
        snap.entity = loadTarget(bizType, bizId);
        if (BIZ_MPS_LINE.equals(bizType))
        {
            MpsLine ml = (MpsLine) snap.entity;
            MpsPlan plan = ml.getPlanId() == null ? null : mpsPlanMapper.selectById(ml.getPlanId());
            snap.bizNo = truncate((plan == null ? "MPS" : plan.getPlanNo()) + "-L" + ml.getLineNo(), 64);
        }
        else
        {
            ScheduleTask t = (ScheduleTask) snap.entity;
            SchedulePlan plan = t.getPlanId() == null ? null : schedulePlanMapper.selectById(t.getPlanId());
            snap.bizNo = truncate((plan == null ? "SCH" : plan.getPlanNo()) + "-L" + t.getLineNo(), 64);
        }
        return snap;
    }

    /** planEndDate ≥ 生效开工日（本单改开工日取新值，否则取当前值）；同单开工日也校验对侧 */
    private void validateDatePair(List<ValidatedLine> lines, Object target)
    {
        if (!(target instanceof ScheduleTask task))
        {
            return;
        }
        LocalDate newStart = null;
        LocalDate newEnd = null;
        for (ValidatedLine line : lines)
        {
            if ("planStartDate".equals(line.fieldName))
            {
                newStart = LocalDate.parse(line.newValue);
            }
            if ("planEndDate".equals(line.fieldName))
            {
                newEnd = LocalDate.parse(line.newValue);
            }
        }
        LocalDate effectiveStart = newStart != null ? newStart : task.getPlanStartDate();
        LocalDate effectiveEnd = newEnd != null ? newEnd : task.getPlanEndDate();
        if (effectiveStart != null && effectiveEnd != null && effectiveEnd.isBefore(effectiveStart))
        {
            throw new ServiceException("计划完工日期 " + effectiveEnd + " 早于计划开工日期 " + effectiveStart);
        }
    }

    /**
     * 按字段元数据解析并规范化新值（DECIMAL→scale6 plain；DATE→ISO；LONG/INTEGER→十进制；STRING 原样）。
     * 校验失败抛中文提示；old==new 直接拒绝（空变更行无审计意义，且生效必然空转）。
     * 日期跨字段一致性不在这里做（需要整单上下文），见 {@code validateDatePair}。
     */
    private String normalizeValue(String bizType, ChangeFieldMeta field, String raw, String oldValue)
    {
        String name = field.getFieldName();
        if (raw == null)
        {
            throw new ServiceException(field.getFieldLabel() + "的新值不能为空");
        }
        String text = raw.trim();
        switch (field.getValueType())
        {
            case "DECIMAL": {
                BigDecimal v;
                try
                {
                    v = new BigDecimal(text);
                }
                catch (NumberFormatException e)
                {
                    throw new ServiceException(field.getFieldLabel() + "无法解析为数字：" + text);
                }
                if (v.stripTrailingZeros().scale() > 6)
                {
                    throw new ServiceException(field.getFieldLabel() + "最多保留 6 位小数");
                }
                v = v.setScale(6, RoundingMode.HALF_UP);
                if ("planQty".equals(name) && v.signum() < 0)
                {
                    throw new ServiceException("计划生产数量不能为负数");
                }
                if ("scheduleQty".equals(name) && v.signum() <= 0)
                {
                    throw new ServiceException("排程数量必须大于 0");
                }
                return requireChanged(name, field, v.toPlainString(), oldValue);
            }
            case "DATE": {
                LocalDate d;
                try
                {
                    d = LocalDate.parse(text);
                }
                catch (Exception e)
                {
                    throw new ServiceException(field.getFieldLabel() + "不是合法日期（yyyy-MM-dd）：" + text);
                }
                return requireChanged(name, field, d.toString(), oldValue);
            }
            case "INTEGER": {
                int v;
                try
                {
                    v = Integer.parseInt(text);
                }
                catch (NumberFormatException e)
                {
                    throw new ServiceException(field.getFieldLabel() + "无法解析为整数：" + text);
                }
                if ("priority".equals(name) && (v < 1 || v > 9))
                {
                    throw new ServiceException("优先级必须为 1-9");
                }
                return requireChanged(name, field, String.valueOf(v), oldValue);
            }
            case "LONG": {
                long v;
                try
                {
                    v = Long.parseLong(text);
                }
                catch (NumberFormatException e)
                {
                    throw new ServiceException(field.getFieldLabel() + "无法解析为ID：" + text);
                }
                requireSite(v);
                return requireChanged(name, field, String.valueOf(v), oldValue);
            }
            default: {
                // STRING（remark）：允许空串=清空，null 已在上面拒绝
                if (text.length() > REASON_LIMIT)
                {
                    throw new ServiceException(field.getFieldLabel() + "不能超过 " + REASON_LIMIT + " 字");
                }
                return requireChanged(name, field, text, oldValue);
            }
        }
    }

    private String requireChanged(String name, ChangeFieldMeta field, String normalized, String oldValue)
    {
        if (java.util.Objects.equals(normalized, oldValue))
        {
            throw new ServiceException(field.getFieldLabel() + "的新值与当前值相同，无需变更");
        }
        return normalized;
    }

    // ==================== 守卫 ====================

    /**
     * 取消类单据的目标对象可取消性（建单/提交/生效三处共用）：
     * MPS 行草稿应直接删行、已关闭终态、已建工单须生产侧处理；
     * 排程任务只有待建单可取消，进执行后取消属生产侧动作。
     */
    private void requireCancelable(String bizType, Object target)
    {
        if (BIZ_MPS_LINE.equals(bizType))
        {
            MpsLine line = (MpsLine) target;
            String status = line.getLineStatus();
            if ("DRAFT".equals(status))
            {
                throw new ServiceException("MPS 行 " + line.getLineNo() + " 仍是草稿，请直接在计划中删除，无需变更单");
            }
            if (LINE_CLOSED.equals(status))
            {
                throw new ServiceException("MPS 行 " + line.getLineNo() + " 已关闭，不能重复取消");
            }
            if ("ORDERED".equals(status))
            {
                throw new ServiceException("MPS 行 " + line.getLineNo()
                        + " 已建生产工单，请先在生产侧处理工单再取消");
            }
            return;
        }
        ScheduleTask task = (ScheduleTask) target;
        String status = task.getTaskStatus();
        if (TASK_CANCELLED.equals(status))
        {
            throw new ServiceException("排程任务已取消，不能重复取消");
        }
        if (!TASK_PENDING.equals(status))
        {
            throw new ServiceException("排程任务已建单/已下达（状态 " + status + "），取消须在生产工单侧处理");
        }
    }

    /**
     * 状态守卫（显式校验，防绕过前端）：
     * MPS 行 DRAFT 应走计划编辑、CLOSED 终态；SCHEDULED/ORDERED 行改 planQty 拒绝（要改数量走排程）。
     * 排程任务 CANCELLED 终态；ORDERED/RELEASED/IN_PROGRESS/COMPLETED 已建单进执行，
     * 数量/日期/车间改动须在生产工单侧做，变更单只允许 remark。
     */
    private void requireStatusChangeable(String bizType, Object target, ChangeFieldMeta field)
    {
        String name = field.getFieldName();
        if (BIZ_MPS_LINE.equals(bizType))
        {
            MpsLine line = (MpsLine) target;
            String status = line.getLineStatus();
            if ("DRAFT".equals(status))
            {
                throw new ServiceException("MPS 行 " + line.getLineNo() + " 仍是草稿，请直接编辑计划行，无需变更单");
            }
            if ("CLOSED".equals(status))
            {
                throw new ServiceException("MPS 行 " + line.getLineNo() + " 已关闭，不允许变更");
            }
            if (("SCHEDULED".equals(status) || "ORDERED".equals(status)) && "planQty".equals(name))
            {
                throw new ServiceException("MPS 行已排程/已建单（状态 " + status
                        + "），不允许变更计划数量，数量调整请走排程切片");
            }
        }
        else
        {
            ScheduleTask task = (ScheduleTask) target;
            String status = task.getTaskStatus();
            if ("CANCELLED".equals(status))
            {
                throw new ServiceException("排程任务已取消，不允许变更");
            }
            Set<String> beyondOrdered = Set.of("ORDERED", "RELEASED", "IN_PROGRESS", "COMPLETED");
            if (beyondOrdered.contains(status) && !"remark".equals(name))
            {
                throw new ServiceException("排程任务已建单/已下达（状态 " + status
                        + "），数量/日期/车间改动须在生产工单侧进行，变更单仅允许修改备注");
            }
        }
    }

    // ==================== 目标对象读写工具 ====================

    private Object loadTarget(String bizType, Long bizId)
    {
        if (BIZ_MPS_LINE.equals(bizType))
        {
            MpsLine line = mpsLineMapper.selectById(bizId);
            if (line == null)
            {
                throw new ServiceException("MPS 明细行不存在或已删除：" + bizId);
            }
            return line;
        }
        ScheduleTask task = scheduleTaskMapper.selectById(bizId);
        if (task == null)
        {
            throw new ServiceException("排程任务不存在或已删除：" + bizId);
        }
        return task;
    }

    /** 读目标对象当前值并规范化成与 old_value/new_value 同口径的文本（null 归一空串） */
    private String currentText(String bizType, Object target, ChangeFieldMeta field)
    {
        if (BIZ_MPS_LINE.equals(bizType))
        {
            MpsLine line = (MpsLine) target;
            return switch (field.getFieldName())
            {
                case "planQty" -> line.getPlanQty() == null ? "" : line.getPlanQty().setScale(6, RoundingMode.HALF_UP).toPlainString();
                case "requiredDate" -> line.getRequiredDate() == null ? "" : line.getRequiredDate().toString();
                default -> line.getRemark() == null ? "" : line.getRemark();
            };
        }
        ScheduleTask task = (ScheduleTask) target;
        return switch (field.getFieldName())
        {
            case "scheduleQty" -> task.getScheduleQty() == null ? "" : task.getScheduleQty().setScale(6, RoundingMode.HALF_UP).toPlainString();
            case "planStartDate" -> task.getPlanStartDate() == null ? "" : task.getPlanStartDate().toString();
            case "planEndDate" -> task.getPlanEndDate() == null ? "" : task.getPlanEndDate().toString();
            case "workshopSiteId" -> task.getWorkshopSiteId() == null ? "" : String.valueOf(task.getWorkshopSiteId());
            case "priority" -> task.getPriority() == null ? "" : String.valueOf(task.getPriority());
            default -> task.getRemark() == null ? "" : task.getRemark();
        };
    }

    /** 快照比对：DECIMAL 用 compareTo（忽略尾零），其余文本相等 */
    private boolean sameText(ChangeFieldMeta field, String stored, String current)
    {
        if ("DECIMAL".equals(field.getValueType()))
        {
            if (!StringUtils.hasText(stored) || !StringUtils.hasText(current))
            {
                return java.util.Objects.equals(stored, current);
            }
            return decimal(stored).compareTo(decimal(current)) == 0;
        }
        return java.util.Objects.equals(stored, current);
    }

    private CalendarVO.WorkshopOption requireSite(Long siteId)
    {
        List<CalendarVO.WorkshopOption> sites =
                scheduleSourceMapper.selectSitesByIds(List.of(siteId));
        CalendarVO.WorkshopOption site = sites.stream().findFirst().orElse(null);
        if (site == null || !"PRODUCTION".equals(site.getPrimaryUsage()))
        {
            throw new ServiceException("目标车间不存在、已删除或非生产用途：" + siteId);
        }
        return site;
    }

    private ChangeFieldMeta requireFieldMeta(String bizType, String fieldName)
    {
        ChangeFieldMeta field =
                bizType == null ? null : WHITELIST.getOrDefault(bizType, Map.of()).get(fieldName);
        if (field == null)
        {
            throw new ServiceException("字段不在变更白名单：" + fieldName);
        }
        return field;
    }

    // ==================== 通用工具 ====================

    private List<ChangeLine> selectLines(Long changeId)
    {
        return changeLineMapper.selectList(new LambdaQueryWrapper<ChangeLine>()
                .eq(ChangeLine::getChangeId, changeId)
                .orderByAsc(ChangeLine::getLineNo));
    }

    private ChangeOrder requireOrder(Long id)
    {
        ChangeOrder order = id == null ? null : changeOrderMapper.selectById(id);
        if (order == null)
        {
            throw new ServiceException("变更单不存在或已删除");
        }
        return order;
    }

    private void requireDraft(ChangeOrder order)
    {
        if (!AUDIT_DRAFT.equals(order.getAuditStatus()))
        {
            throw new ServiceException("变更单【" + order.getChangeNo() + "】已提交（状态 "
                    + order.getAuditStatus() + "），草稿之外不可编辑或删除");
        }
    }

    private static BigDecimal decimal(String text)
    {
        try
        {
            return new BigDecimal(text).setScale(6, RoundingMode.HALF_UP);
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException("数值无法解析：" + text);
        }
    }

    private ChangeOrderVO toVo(ChangeOrder order, boolean withLines)
    {
        ChangeOrderVO vo = new ChangeOrderVO();
        vo.setId(order.getId());
        vo.setChangeNo(order.getChangeNo());
        vo.setChangeType(order.getChangeType());
        vo.setSourceDocType(order.getSourceDocType());
        vo.setSourceDocId(order.getSourceDocId());
        vo.setSourceDocNo(order.getSourceDocNo());
        vo.setChangeReason(order.getChangeReason());
        vo.setApplyBy(order.getApplyBy());
        vo.setApplyTime(order.getApplyTime());
        vo.setAuditStatus(order.getAuditStatus());
        vo.setAuditBy(order.getAuditBy());
        vo.setAuditTime(order.getAuditTime());
        vo.setAuditRemark(order.getAuditRemark());
        vo.setEffectStatus(order.getEffectStatus());
        vo.setEffectTime(order.getEffectTime());
        vo.setEffectMessage(order.getEffectMessage());
        vo.setRemark(order.getRemark());
        vo.setCreateBy(order.getCreateBy());
        vo.setGmtCreate(toLocal(order.getGmtCreate()));
        vo.setGmtModified(toLocal(order.getGmtModified()));
        return vo;
    }

    private List<ChangeLineVO> toLineVoList(List<ChangeLine> lines)
    {
        List<ChangeLineVO> vos = new ArrayList<>();
        for (ChangeLine line : lines)
        {
            ChangeLineVO vo = new ChangeLineVO();
            vo.setId(line.getId());
            vo.setChangeId(line.getChangeId());
            vo.setLineNo(line.getLineNo());
            vo.setBizType(line.getBizType());
            vo.setBizId(line.getBizId());
            vo.setBizNo(line.getBizNo());
            vo.setFieldName(line.getFieldName());
            vo.setFieldLabel(line.getFieldLabel());
            vo.setOldValue(line.getOldValue());
            vo.setNewValue(line.getNewValue());
            vo.setAppliedFlag(line.getAppliedFlag());
            vo.setApplyTime(line.getApplyTime());
            vo.setApplyResult(line.getApplyResult());
            vo.setCreateBy(line.getCreateBy());
            vo.setCreateTime(line.getCreateTime());
            vos.add(vo);
        }
        return vos;
    }

    private static LocalDateTime toLocal(java.util.Date date)
    {
        return date == null ? null
                : LocalDateTime.ofInstant(date.toInstant(), java.time.ZoneId.systemDefault());
    }

    private static String trimOrNull(String text)
    {
        return StringUtils.hasText(text) ? text.trim() : null;
    }

    private static String nullToDash(String text)
    {
        return StringUtils.hasText(text) ? text : "-";
    }

    private static String truncate(String text, int limit)
    {
        return text != null && text.length() > limit ? text.substring(0, limit) : text;
    }

    private static <T> List<List<T>> partition(List<T> list, int size)
    {
        List<List<T>> chunks = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size)
        {
            chunks.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return chunks;
    }
}
