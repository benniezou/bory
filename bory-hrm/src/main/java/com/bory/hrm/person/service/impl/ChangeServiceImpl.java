package com.bory.hrm.person.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.domain.HrEmployeeChange;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmPersonDtos.ChangeSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeAssignmentMapper;
import com.bory.hrm.person.mapper.HrEmployeeChangeMapper;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.IChangeService;
import com.bory.hrm.support.HrmCompanyContext;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 人事异动服务实现（spec §4.2，审批/执行双轨 + JSON 快照）。
 * <p>
 * 双轨口径：create 落 DRAFT + PENDING；approve 以条件更新
 * DRAFT/PENDING → APPROVED（rows!=1 即拒绝）；execute 仅 APPROVED + PENDING/FAILED 可执行
 * （FAILED 可重试，C1）。并发控制（I1）：execute 入口 selectByIdForUpdate（company_id 守卫 +
 * FOR UPDATE 行锁）串行化并发执行；markExecuted 带 execute_status ∈ {PENDING, FAILED} 的 CAS，
 * rows!=1 即并发方已推进状态并抛错回滚本次全部写入。
 * 执行顺序（关键正确性）：<b>先全部校验、后写库</b>——
 * ① 解析 after_snapshot.assignment（orgId/positionId/assignmentType/startDate 必填，
 *    startDate 必须等于生效日）→ ② 组织存在 + ACTIVE + 本公司（与直建任职同口径，I3）→
 * ③ change.employmentId 非空且用工关系 ACTIVE 且员工匹配 →
 * ④ PRIMARY 时同期无其他 ACTIVE 主职（半开区间重叠，排除即将关闭的当前主职）→
 * ⑤ closePrimary（旧主职 end_date=生效日前一天；四参含 company_id，rows!=1 即拒绝，I2）→
 * ⑥ 回写 before_snapshot（旧任职 JSON 或 NULL）→ ⑦ 插入新任职（change_id 关联、审计 createBy）。
 * TERMINATION：按 employmentId（空则按 employeeId 查 ACTIVE）定位 ACTIVE 用工关系，
 * 稀疏条件更新 SET end_date=生效日（WHERE id+company_id+status='ACTIVE'），rows!=1 即拒绝，不物理删除。
 * OTHER：仅记录快照。
 * 失败口径：业务异常（ServiceException）→ markExecuted(FAILED, 消息截断≤500, operatorId)
 * 并正常返回，FAILED 可重试；DB 级异常（DuplicateKey/DataAccess）不捕获——整体回滚、
 * 状态停留 PENDING、可重试（Ruling X 五参 markExecuted，WHERE 含 company_id）。
 * 快照序列化（Ruling C）：静态 tools.jackson.databind.ObjectMapper（Jackson 3，与
 * OrganizationServiceImpl 同口径：java.time 已内建、时区固定 GMT+8、无需注入），
 * 序列化/解析失败一律包 ServiceException（消息含「快照」）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class ChangeServiceImpl implements IChangeService
{
    /** 异动类型白名单（与 DDL 注释同口径） */
    private static final Set<String> CHANGE_TYPES = Set.of(
            "TRANSFER", "PROMOTION", "DEMOTION", "TERMINATION", "OTHER");

    /** 快照 assignment 节点任职类型白名单（与 DDL ck_assignment_type 同口径） */
    private static final Set<String> ASSIGNMENT_TYPES = Set.of("PRIMARY", "PART_TIME", "TEMPORARY");

    private static final String TYPE_PRIMARY = "PRIMARY";

    private static final String APPROVAL_APPROVED = "APPROVED";

    private static final String EXECUTE_PENDING = "PENDING";

    private static final String EXECUTE_EXECUTED = "EXECUTED";

    private static final String EXECUTE_FAILED = "FAILED";

    private static final String STATUS_ACTIVE = "ACTIVE";

    /** execute_remark 列宽（VARCHAR(500)），失败消息落库前截断 */
    private static final int EXECUTE_REMARK_MAX = 500;

    /**
     * 审计快照序列化器（Ruling C：与 T4 OrganizationServiceImpl 同口径）。
     * 冻结实体含 LocalDate；Jackson 3 的 java.time 支持已内建于 databind（3.x 无
     * findAndRegisterModules()），普通 ObjectMapper 即可序列化 LocalDate。
     * 时区固定 GMT+8（BORY 时间口径为北京时间），避免快照里出现 UTC 日期。
     * 静态常量：快照只写不改，不随请求状态变化，无需注入（单测无需 mock）。
     */
    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .defaultTimeZone(TimeZone.getTimeZone("GMT+8"))
            .build();

    private final HrEmployeeChangeMapper changeMapper;

    private final HrEmployeeAssignmentMapper assignmentMapper;

    private final HrEmploymentMapper employmentMapper;

    private final HrEmployeeMapper employeeMapper;

    private final HrOrgMapper orgMapper;

    private final HrmCompanyContext companyContext;

    public ChangeServiceImpl(HrEmployeeChangeMapper changeMapper,
                             HrEmployeeAssignmentMapper assignmentMapper,
                             HrEmploymentMapper employmentMapper,
                             HrEmployeeMapper employeeMapper,
                             HrOrgMapper orgMapper,
                             HrmCompanyContext companyContext)
    {
        this.changeMapper = changeMapper;
        this.assignmentMapper = assignmentMapper;
        this.employmentMapper = employmentMapper;
        this.employeeMapper = employeeMapper;
        this.orgMapper = orgMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrEmployeeChange> selectPage(Page<HrEmployeeChange> page, HrEmployeeChange query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeChange q = query == null ? new HrEmployeeChange() : query;
        LambdaQueryWrapper<HrEmployeeChange> wrapper = Wrappers.<HrEmployeeChange>lambdaQuery()
                .eq(HrEmployeeChange::getCompanyId, companyId)
                .eq(q.getEmployeeId() != null, HrEmployeeChange::getEmployeeId, q.getEmployeeId())
                .eq(StringUtils.hasText(q.getChangeType()), HrEmployeeChange::getChangeType, q.getChangeType())
                .eq(StringUtils.hasText(q.getApprovalStatus()),
                        HrEmployeeChange::getApprovalStatus, q.getApprovalStatus())
                .eq(StringUtils.hasText(q.getExecuteStatus()),
                        HrEmployeeChange::getExecuteStatus, q.getExecuteStatus())
                .orderByDesc(HrEmployeeChange::getId);
        return changeMapper.selectPage(page, wrapper);
    }

    @Override
    public HrEmployeeChange getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeChange change = id == null ? null : changeMapper.selectById(id);
        if (change == null || (change.getCompanyId() != null && !companyId.equals(change.getCompanyId())))
        {
            throw new ServiceException("异动单不存在");
        }
        return change;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeChange create(ChangeSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 1. 员工必须存在且本公司
        HrEmployee employee = dto.getEmployeeId() == null ? null : employeeMapper.selectById(dto.getEmployeeId());
        if (employee == null
                || (employee.getCompanyId() != null && !companyId.equals(employee.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        // 2. 类型白名单 + 生效日期必填（跨模块调用面不依赖 DTO @NotBlank/@NotNull）
        if (!CHANGE_TYPES.contains(dto.getChangeType()))
        {
            throw new ServiceException("异动类型非法（仅支持 TRANSFER/PROMOTION/DEMOTION/TERMINATION/OTHER）");
        }
        if (dto.getEffectiveDate() == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        // 4. after_snapshot 若提供必须是合法 JSON 文本（库列为 json 类型，避免写入时才报 3140）
        if (StringUtils.hasText(dto.getAfterSnapshot()))
        {
            try
            {
                MAPPER.readTree(dto.getAfterSnapshot());
            }
            catch (Exception e)
            {
                throw new ServiceException("异动快照不是合法的 JSON：" + e.getMessage());
            }
        }
        // 5. 落库：DRAFT + PENDING（change_no 服务端生成 "CH"+雪花ID）
        HrEmployeeChange change = new HrEmployeeChange();
        change.setCompanyId(companyId);
        change.setChangeNo("CH" + IdWorker.getId());
        change.setEmployeeId(dto.getEmployeeId());
        change.setEmploymentId(dto.getEmploymentId());
        change.setChangeType(dto.getChangeType());
        change.setEffectiveDate(dto.getEffectiveDate());
        change.setReason(dto.getReason());
        change.setAfterSnapshot(dto.getAfterSnapshot());
        change.setApprovalStatus("DRAFT");
        change.setExecuteStatus(EXECUTE_PENDING);
        change.setCreateBy(operator);
        change.setUpdateBy(operator);
        try
        {
            changeMapper.insert(change);
        }
        catch (DuplicateKeyException e)
        {
            // uk_change_no(company_id, change_no) 唯一冲突（极端雪花回拨）
            throw new ServiceException("异动编号已存在，请重试");
        }
        return change;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long changeId, Long operatorId)
    {
        requireOperator(operatorId);
        if (changeId == null)
        {
            throw new ServiceException("异动单不存在");
        }
        Long companyId = companyContext.getCompanyId();
        // 条件更新 DRAFT/PENDING → APPROVED（company_id 守卫跨公司单据），rows!=1 即拒绝
        int rows = changeMapper.approve(changeId, companyId, operatorId);
        if (rows != 1)
        {
            throw new ServiceException("异动单当前状态不可审批");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void execute(Long changeId, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 入口行锁（I1）：company_id 守卫 + FOR UPDATE，并发执行（双击/重试）串行化，
        // 后到请求阻塞至首请求提交后再读，被下方状态预检拒绝
        HrEmployeeChange change = changeId == null
                ? null : changeMapper.selectByIdForUpdate(changeId, companyId);
        if (change == null || !companyId.equals(change.getCompanyId()))
        {
            throw new ServiceException("异动单不存在");
        }
        // 预检在 try 之外：审批/执行状态不允许时直接抛错（不落 FAILED）
        if (!APPROVAL_APPROVED.equals(change.getApprovalStatus()))
        {
            throw new ServiceException("异动单未审批通过，禁止执行");
        }
        // 可重试口径（C1）：PENDING 与 FAILED 均放行；EXECUTED 才拒绝
        if (!EXECUTE_PENDING.equals(change.getExecuteStatus())
                && !EXECUTE_FAILED.equals(change.getExecuteStatus()))
        {
            throw new ServiceException("异动单已执行或执行中");
        }
        String changeType = change.getChangeType();
        if (changeType == null)
        {
            throw new ServiceException("未知异动类型");
        }
        try
        {
            switch (changeType)
            {
                case "TRANSFER", "PROMOTION", "DEMOTION" ->
                        executeAssignmentChange(companyId, change, operator, operatorId);
                case "TERMINATION" -> executeTermination(companyId, change, operator);
                case "OTHER" -> { /* 仅记录快照 */ }
                default -> throw new ServiceException("未知异动类型");
            }
        }
        catch (ServiceException ex)
        {
            // 业务失败可重试：置 FAILED + 截断后的原因；DB 级异常不在此捕获（整体回滚）
            int failedRows = changeMapper.markExecuted(
                    changeId, companyId, EXECUTE_FAILED, truncateRemark(ex.getMessage()), operatorId);
            if (failedRows != 1)
            {
                // CAS（PENDING/FAILED）未命中：并发方已推进状态，抛错回滚本次全部写入
                throw new ServiceException("异动单已执行或执行中");
            }
            return;
        }
        // CAS（PENDING/FAILED → EXECUTED）：0 行即并发方已抢先执行，抛错回滚本次全部写入（I1）
        if (changeMapper.markExecuted(changeId, companyId, EXECUTE_EXECUTED, null, operatorId) != 1)
        {
            throw new ServiceException("异动单已执行或执行中");
        }
    }

    /**
     * 任职类异动执行：先全部校验、后写库。
     * 校验阶段不触达任何写语句，保证校验失败时库内无部分写入。
     */
    private void executeAssignmentChange(Long companyId, HrEmployeeChange change, String operator, Long operatorId)
    {
        Long employeeId = change.getEmployeeId();
        if (employeeId == null)
        {
            throw new ServiceException("异动单缺少员工信息");
        }
        LocalDate effectiveDate = change.getEffectiveDate();
        if (effectiveDate == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        // 1. 解析 after_snapshot（assignment 节点；orgId/positionId/assignmentType/startDate 必填）
        JsonNode assignmentNode = parseAssignmentNode(change.getAfterSnapshot());
        Long orgId = readRequiredLong(assignmentNode, "orgId");
        Long positionId = readRequiredLong(assignmentNode, "positionId");
        String assignmentType = readRequiredText(assignmentNode, "assignmentType");
        if (!ASSIGNMENT_TYPES.contains(assignmentType))
        {
            throw new ServiceException("异动快照任职类型非法（仅支持 PRIMARY/PART_TIME/TEMPORARY）");
        }
        // startDate 必填且必须等于生效日（I6：防新区间早于旧主职结束日/晚于生效日产生重叠或空档）
        LocalDate startDate = readRequiredDate(assignmentNode, "startDate");
        if (!startDate.equals(effectiveDate))
        {
            throw new ServiceException("异动快照起始日期必须等于生效日期");
        }
        // 2. 组织：存在 + ACTIVE + 本公司（与直建任职 create 同口径，I3）
        HrOrg org = orgMapper.selectById(orgId);
        if (org == null || !STATUS_ACTIVE.equals(org.getStatus())
                || (org.getCompanyId() != null && !companyId.equals(org.getCompanyId())))
        {
            throw new ServiceException("组织不存在或已停用");
        }
        // 3. 用工关系：非空 + 存在 + 本公司 + ACTIVE + 员工匹配
        Long employmentId = change.getEmploymentId();
        if (employmentId == null)
        {
            throw new ServiceException("异动单未关联用工关系");
        }
        HrEmployment employment = employmentMapper.selectById(employmentId);
        if (employment == null
                || (employment.getCompanyId() != null && !companyId.equals(employment.getCompanyId()))
                || !STATUS_ACTIVE.equals(employment.getEmploymentStatus())
                || !Objects.equals(employment.getEmployeeId(), employeeId))
        {
            throw new ServiceException("异动关联的用工关系不存在或已结束");
        }
        // 4. 当前 ACTIVE 主职（将被关闭）与同期重叠校验（排除该行，检测「其他」主职）
        HrEmployeeAssignment currentPrimary = assignmentMapper.selectActivePrimary(companyId, employeeId);
        if (TYPE_PRIMARY.equals(assignmentType))
        {
            Long excludeId = currentPrimary == null ? null : currentPrimary.getId();
            if (assignmentMapper.countPrimaryOverlap(companyId, employeeId, startDate, null, excludeId) > 0)
            {
                throw new ServiceException("该员工同期已存在主要任职");
            }
        }
        // 5. 写库阶段：关闭旧主职 → 回写 before_snapshot → 插入新任职（change_id 关联）
        if (currentPrimary != null)
        {
            String beforeSnapshot = toSnapshotJson(currentPrimary);
            // 四参含 company_id 守卫，rows!=1（被并发关闭/删除）即拒绝（I2）
            int closedRows = assignmentMapper.closePrimary(
                    currentPrimary.getId(), companyId, effectiveDate.minusDays(1), operatorId);
            if (closedRows != 1)
            {
                throw new ServiceException("关闭原主职失败");
            }
            HrEmployeeChange patch = new HrEmployeeChange();
            patch.setId(change.getId());
            patch.setBeforeSnapshot(beforeSnapshot);
            patch.setUpdateBy(operator);
            patch.setGmtModified(new Date());
            changeMapper.updateById(patch);
        }
        HrEmployeeAssignment assignment = new HrEmployeeAssignment();
        assignment.setCompanyId(companyId);
        assignment.setEmployeeId(employeeId);
        assignment.setEmploymentId(employmentId);
        assignment.setOrgId(orgId);
        assignment.setPositionId(positionId);
        assignment.setAssignmentType(assignmentType);
        assignment.setStartDate(startDate);
        assignment.setAssignmentStatus(STATUS_ACTIVE);
        assignment.setChangeId(change.getId());
        assignment.setCreateBy(operator);
        assignment.setUpdateBy(operator);
        assignmentMapper.insert(assignment);
    }

    /**
     * 终止类异动：定位 ACTIVE 用工关系（employmentId 优先，空则按 employeeId 查 ACTIVE），
     * 稀疏条件更新 SET end_date=生效日（WHERE id+company_id+status='ACTIVE'），
     * rows!=1 → 「未找到生效中的用工关系」；不物理删除。
     */
    private void executeTermination(Long companyId, HrEmployeeChange change, String operator)
    {
        LocalDate effectiveDate = change.getEffectiveDate();
        if (effectiveDate == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        HrEmployment employment;
        if (change.getEmploymentId() != null)
        {
            employment = employmentMapper.selectById(change.getEmploymentId());
            if (employment != null && change.getEmployeeId() != null
                    && !Objects.equals(employment.getEmployeeId(), change.getEmployeeId()))
            {
                employment = null;
            }
        }
        else
        {
            employment = findActiveEmployment(companyId, change.getEmployeeId());
        }
        if (employment == null
                || (employment.getCompanyId() != null && !companyId.equals(employment.getCompanyId()))
                || !STATUS_ACTIVE.equals(employment.getEmploymentStatus()))
        {
            throw new ServiceException("未找到生效中的用工关系");
        }
        // 稀疏条件更新（同 T8 fix 轮惯例）：冻结列不进 SET，状态以 WHERE 条件守护
        HrEmployment patch = new HrEmployment();
        patch.setEndDate(effectiveDate);
        patch.setUpdateBy(operator);
        patch.setGmtModified(new Date());
        int rows = employmentMapper.update(patch, Wrappers.<HrEmployment>lambdaUpdate()
                .eq(HrEmployment::getId, employment.getId())
                .eq(HrEmployment::getCompanyId, companyId)
                .eq(HrEmployment::getEmploymentStatus, STATUS_ACTIVE));
        if (rows != 1)
        {
            throw new ServiceException("未找到生效中的用工关系");
        }
    }

    /** 按员工查 ACTIVE 用工关系（start_date 最新一条），供 TERMINATION 未指定 employmentId 时定位。 */
    private HrEmployment findActiveEmployment(Long companyId, Long employeeId)
    {
        if (employeeId == null)
        {
            return null;
        }
        List<HrEmployment> list = employmentMapper.selectList(Wrappers.<HrEmployment>lambdaQuery()
                .eq(HrEmployment::getCompanyId, companyId)
                .eq(HrEmployment::getEmployeeId, employeeId)
                .eq(HrEmployment::getEmploymentStatus, STATUS_ACTIVE)
                .orderByDesc(HrEmployment::getStartDate)
                .last("LIMIT 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    /** 解析快照并取 assignment 节点；缺失/非法一律业务异常（消息含「快照」）。 */
    private static JsonNode parseAssignmentNode(String afterSnapshot)
    {
        if (!StringUtils.hasText(afterSnapshot))
        {
            throw new ServiceException("异动快照缺失，无法执行");
        }
        JsonNode root;
        try
        {
            root = MAPPER.readTree(afterSnapshot);
        }
        catch (Exception e)
        {
            throw new ServiceException("异动快照解析失败：" + e.getMessage());
        }
        JsonNode assignment = root == null ? null : root.get("assignment");
        if (assignment == null || assignment.isNull() || !assignment.isObject())
        {
            throw new ServiceException("异动快照缺少 assignment 节点");
        }
        return assignment;
    }

    /** 快照必填数字字段（兼容数字/数字串），缺失或非正数一律业务异常。 */
    private static Long readRequiredLong(JsonNode node, String field)
    {
        JsonNode value = node.get(field);
        if (value == null || value.isNull())
        {
            throw new ServiceException("异动快照缺少字段：" + field);
        }
        long parsed;
        if (value.isIntegralNumber())
        {
            parsed = value.asLong();
        }
        else
        {
            String text = value.isTextual() ? value.textValue() : null;
            if (text == null || text.isBlank())
            {
                throw new ServiceException("异动快照字段非法：" + field);
            }
            try
            {
                parsed = Long.parseLong(text.trim());
            }
            catch (NumberFormatException e)
            {
                throw new ServiceException("异动快照字段非法：" + field);
            }
        }
        if (parsed <= 0)
        {
            throw new ServiceException("异动快照字段非法：" + field);
        }
        return parsed;
    }

    /** 快照必填文本字段。 */
    private static String readRequiredText(JsonNode node, String field)
    {
        JsonNode value = node.get(field);
        String text = value == null || value.isNull() ? null : value.textValue();
        if (text == null || text.isBlank())
        {
            throw new ServiceException("异动快照缺少字段：" + field);
        }
        return text.trim();
    }

    /** 快照必填日期字段（ISO yyyy-MM-dd，如 2027-01-01），缺失/非法一律业务异常（消息含「快照」）。 */
    private static LocalDate readRequiredDate(JsonNode node, String field)
    {
        JsonNode value = node.get(field);
        String text = value == null || value.isNull() ? null : value.textValue();
        if (text == null || text.isBlank())
        {
            throw new ServiceException("异动快照缺少起始日期");
        }
        try
        {
            return LocalDate.parse(text.trim());
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException("异动快照日期格式非法：" + field);
        }
    }

    /** 实体快照序列化：失败即业务异常（快照属执行事务的一部分，不能静默丢）。 */
    private static String toSnapshotJson(HrEmployeeAssignment assignment)
    {
        try
        {
            return MAPPER.writeValueAsString(assignment);
        }
        catch (Exception e)
        {
            throw new ServiceException("异动快照序列化失败：" + e.getMessage());
        }
    }

    /** execute_remark VARCHAR(500)：超长截断，避免业务失败转状态回写时再撞 1406。 */
    private static String truncateRemark(String message)
    {
        if (message == null)
        {
            return null;
        }
        return message.length() <= EXECUTE_REMARK_MAX ? message : message.substring(0, EXECUTE_REMARK_MAX);
    }

    /**
     * 操作人必填：operatorId 为空时若放任 BoryMetaObjectHandler 兜底，
     * 会向 hr_* 的 BIGINT 审计列写账号名（如 'admin'），触发 MySQL 1366。
     */
    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        return String.valueOf(operatorId);
    }
}
