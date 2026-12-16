package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.VisitorAppointment;
import com.bory.gad.visitor.domain.VisitorReception;
import com.bory.gad.visitor.domain.VisitorReceptionStaff;
import com.bory.gad.visitor.dto.ReceptionQuery;
import com.bory.gad.visitor.dto.ReceptionRequest;
import com.bory.gad.visitor.dto.ReceptionStaffInput;
import com.bory.gad.visitor.mapper.VisitorAppointmentMapper;
import com.bory.gad.visitor.mapper.VisitorReceptionMapper;
import com.bory.gad.visitor.mapper.VisitorReceptionStaffMapper;
import com.bory.gad.visitor.service.VisitorReceptionService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.ReceptionStaffVO;
import com.bory.gad.visitor.vo.ReceptionVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 访客接待安排读写编排（GAD-05 05.8）。
 *
 * <p>状态机：PLANNED/READY → IN_PROGRESS → COMPLETED；PLANNED/READY 可 CANCELLED。
 * 接待人员为从属明细：编辑时整组替换；接待单号由编码引擎发号（GAD-VR-XXXXXX）。
 */
@Service
public class VisitorReceptionServiceImpl implements VisitorReceptionService {

    private static final String BIZ = VisitorReception.NUMBER_BUSINESS_TYPE;

    private static final String IDEM_CREATE = "VISITOR_RECEPTION_CREATE";

    private static final String LABEL = "接待安排";

    private static final int PAGE_MAX_SIZE = 200;

    private final VisitorReceptionMapper receptionMapper;

    private final VisitorReceptionStaffMapper staffMapper;

    private final VisitorAppointmentMapper appointmentMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorReceptionServiceImpl(VisitorReceptionMapper receptionMapper,
                                       VisitorReceptionStaffMapper staffMapper,
                                       VisitorAppointmentMapper appointmentMapper,
                                       CompanyScopeResolver companyScopeResolver,
                                       IdempotencyGuard idempotencyGuard,
                                       BusinessNumberGenerator numberGenerator,
                                       AuditTrail auditTrail,
                                       VisitorAuditSupport visitorAuditSupport) {
        this.receptionMapper = receptionMapper;
        this.staffMapper = staffMapper;
        this.appointmentMapper = appointmentMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------ 读

    @Override
    public IPage<ReceptionVO> page(ReceptionQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<VisitorReception> wrapper = Wrappers.<VisitorReception>lambdaQuery()
                .eq(VisitorReception::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), VisitorReception::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getReceptionType()), VisitorReception::getReceptionType,
                        trim(query.getReceptionType()))
                .eq(query.getReceptionEmployeeId() != null, VisitorReception::getReceptionEmployeeId,
                        query.getReceptionEmployeeId());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(VisitorReception::getReceptionNo, keyword)
                    .or().like(VisitorReception::getReceptionPlan, keyword));
        }
        if (StringUtils.hasText(query.getDateFrom())) {
            wrapper.ge(VisitorReception::getPlannedStartAt,
                    VisitorDateTimes.parse(query.getDateFrom(), "开始日期"));
        }
        if (StringUtils.hasText(query.getDateTo())) {
            String raw = query.getDateTo().trim();
            LocalDateTime parsed = VisitorDateTimes.parse(raw, "结束日期");
            if (raw.length() <= 10) {
                wrapper.lt(VisitorReception::getPlannedStartAt, parsed.plusDays(1));
            } else {
                wrapper.le(VisitorReception::getPlannedStartAt, parsed);
            }
        }
        wrapper.orderByDesc(VisitorReception::getCreatedAt).orderByDesc(VisitorReception::getId);
        IPage<VisitorReception> result = receptionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<ReceptionVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<ReceptionVO> records = new ArrayList<>();
        for (VisitorReception row : result.getRecords()) {
            records.add(toVO(row, null));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    public ReceptionVO detail(Long companyId, Long id) {
        requireReadScope(companyId);
        VisitorReception current = require(companyId, id);
        List<VisitorReceptionStaff> staff = staffMapper.selectList(Wrappers.<VisitorReceptionStaff>lambdaQuery()
                .eq(VisitorReceptionStaff::getCompanyId, companyId)
                .eq(VisitorReceptionStaff::getReceptionId, id)
                .orderByAsc(VisitorReceptionStaff::getId));
        List<ReceptionStaffVO> staffVos = new ArrayList<>();
        for (VisitorReceptionStaff row : staff) {
            staffVos.add(toStaffVO(row));
        }
        return toVO(current, staffVos);
    }

    // ------------------------------------------------------------ 写

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ReceptionRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long appointmentId = ValueFormats.requireId(request.getAppointmentId(), "来访单");
        Long receptionEmployeeId = ValueFormats.requireId(request.getReceptionEmployeeId(), "接待负责人");
        LocalDateTime plannedStartAt = VisitorDateTimes.require(request.getPlannedStartAt(), "计划接待开始时间");
        LocalDateTime plannedEndAt = VisitorDateTimes.parse(request.getPlannedEndAt(), "计划接待结束时间");
        assertPlannedPeriod(plannedStartAt, plannedEndAt);
        String receptionType = ValueFormats.trimToNull(request.getReceptionType(), 24, "接待类型");
        if (receptionType == null) {
            receptionType = VisitorReception.DEFAULT_RECEPTION_TYPE;
        }
        String receptionPlan = ValueFormats.trimToNull(request.getReceptionPlan(), 2000, "接待安排");
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");
        List<VisitorReceptionStaff> staff = buildStaff(companyId, request.getStaff());

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(appointmentId), str(receptionEmployeeId),
                VisitorDateTimes.format(plannedStartAt)));
        Long replay = idempotencyGuard.findReplayResult(IDEM_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        requireAppointment(companyId, appointmentId);

        LocalDateTime now = LocalDateTime.now();
        VisitorReception entity = new VisitorReception();
        entity.setCompanyId(companyId);
        entity.setReceptionNo(numberGenerator.next(BIZ, null));
        entity.setAppointmentId(appointmentId);
        entity.setReceptionType(receptionType);
        entity.setReceptionDeptId(request.getReceptionDeptId());
        entity.setReceptionEmployeeId(receptionEmployeeId);
        entity.setBackupEmployeeId(request.getBackupEmployeeId());
        entity.setPlannedStartAt(plannedStartAt);
        entity.setPlannedEndAt(plannedEndAt);
        entity.setReceptionLocationId(request.getReceptionLocationId());
        entity.setReceptionPlan(receptionPlan);
        entity.setStatus(VisitorReception.STATUS_PLANNED);
        entity.setRemark(remark);
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        receptionMapper.insert(entity);
        for (VisitorReceptionStaff row : staff) {
            row.setReceptionId(entity.getId());
            staffMapper.insert(row);
        }
        auditTrail.logStatus(companyId, BIZ, entity.getId(), StatusLog.DIM_BUSINESS, null,
                VisitorReception.STATUS_PLANNED, "CREATE", operator, null);
        visitorAuditSupport.logBusiness(companyId, BIZ, entity.getId(), "CREATE", null,
                snapshot(entity), null, operator);
        idempotencyGuard.record(IDEM_CREATE, key, fingerprint, entity.getId(), companyId,
                operator.getOperatorId());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ReceptionRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long id = ValueFormats.requireId(request.getId(), "接待安排");
        VisitorReception current = require(companyId, id);
        assertEditable(current.getStatus());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Long appointmentId = ValueFormats.requireId(request.getAppointmentId(), "来访单");
        Long receptionEmployeeId = ValueFormats.requireId(request.getReceptionEmployeeId(), "接待负责人");
        LocalDateTime plannedStartAt = VisitorDateTimes.require(request.getPlannedStartAt(), "计划接待开始时间");
        LocalDateTime plannedEndAt = VisitorDateTimes.parse(request.getPlannedEndAt(), "计划接待结束时间");
        assertPlannedPeriod(plannedStartAt, plannedEndAt);
        String receptionType = ValueFormats.trimToNull(request.getReceptionType(), 24, "接待类型");
        if (receptionType == null) {
            receptionType = VisitorReception.DEFAULT_RECEPTION_TYPE;
        }
        String receptionPlan = ValueFormats.trimToNull(request.getReceptionPlan(), 2000, "接待安排");
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");
        List<VisitorReceptionStaff> staff = buildStaff(companyId, request.getStaff());
        requireAppointment(companyId, appointmentId);

        LocalDateTime now = LocalDateTime.now();
        int rows = receptionMapper.update(null, Wrappers.<VisitorReception>lambdaUpdate()
                .eq(VisitorReception::getCompanyId, companyId)
                .eq(VisitorReception::getId, id)
                .eq(VisitorReception::getVersionNo, request.getVersion())
                .in(VisitorReception::getStatus, VisitorReception.STATUS_PLANNED, VisitorReception.STATUS_READY)
                .set(VisitorReception::getAppointmentId, appointmentId)
                .set(VisitorReception::getReceptionType, receptionType)
                .set(VisitorReception::getReceptionDeptId, request.getReceptionDeptId())
                .set(VisitorReception::getReceptionEmployeeId, receptionEmployeeId)
                .set(VisitorReception::getBackupEmployeeId, request.getBackupEmployeeId())
                .set(VisitorReception::getPlannedStartAt, plannedStartAt)
                .set(VisitorReception::getPlannedEndAt, plannedEndAt)
                .set(VisitorReception::getReceptionLocationId, request.getReceptionLocationId())
                .set(VisitorReception::getReceptionPlan, receptionPlan)
                .set(VisitorReception::getRemark, remark)
                .set(VisitorReception::getUpdatedBy, operator.getOperatorId())
                .set(VisitorReception::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        // 接待人员为纯从属明细（表无 del_flag）：全量替换
        staffMapper.delete(Wrappers.<VisitorReceptionStaff>lambdaQuery()
                .eq(VisitorReceptionStaff::getCompanyId, companyId)
                .eq(VisitorReceptionStaff::getReceptionId, id));
        for (VisitorReceptionStaff row : staff) {
            row.setReceptionId(id);
            staffMapper.insert(row);
        }
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", snapshot(current),
                snapshot(require(companyId, id)), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void start(Long companyId, Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorReception current = require(companyId, id);
        assertEditable(current.getStatus());
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = receptionMapper.update(null, Wrappers.<VisitorReception>lambdaUpdate()
                .eq(VisitorReception::getCompanyId, companyId)
                .eq(VisitorReception::getId, id)
                .eq(VisitorReception::getVersionNo, version)
                .in(VisitorReception::getStatus, VisitorReception.STATUS_PLANNED, VisitorReception.STATUS_READY)
                .set(VisitorReception::getStatus, VisitorReception.STATUS_IN_PROGRESS)
                .set(VisitorReception::getActualStartAt, now)
                .set(VisitorReception::getUpdatedBy, operator.getOperatorId())
                .set(VisitorReception::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, current.getStatus(),
                VisitorReception.STATUS_IN_PROGRESS, "START", operator, null);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", snapshot(current),
                snapshot(require(companyId, id)), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long companyId, Long id, Integer version, String result) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String receptionResult = ValueFormats.requireText(result, "接待结果", 2000);
        VisitorReception current = require(companyId, id);
        if (!VisitorReception.STATUS_IN_PROGRESS.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许完成接待");
        }
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = receptionMapper.update(null, Wrappers.<VisitorReception>lambdaUpdate()
                .eq(VisitorReception::getCompanyId, companyId)
                .eq(VisitorReception::getId, id)
                .eq(VisitorReception::getVersionNo, version)
                .eq(VisitorReception::getStatus, VisitorReception.STATUS_IN_PROGRESS)
                .set(VisitorReception::getStatus, VisitorReception.STATUS_COMPLETED)
                .set(VisitorReception::getActualEndAt, now)
                .set(VisitorReception::getReceptionResult, receptionResult)
                .set(VisitorReception::getUpdatedBy, operator.getOperatorId())
                .set(VisitorReception::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, current.getStatus(),
                VisitorReception.STATUS_COMPLETED, "COMPLETE", operator, null);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", snapshot(current),
                snapshot(require(companyId, id)), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String cancelReason = ValueFormats.requireText(reason, "取消原因", 500);
        VisitorReception current = require(companyId, id);
        assertEditable(current.getStatus());
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        String appended = current.getRemark() == null || current.getRemark().trim().isEmpty()
                ? "取消原因：" + cancelReason
                : current.getRemark() + "；取消原因：" + cancelReason;
        if (appended.length() > 500) {
            appended = appended.substring(0, 500);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = receptionMapper.update(null, Wrappers.<VisitorReception>lambdaUpdate()
                .eq(VisitorReception::getCompanyId, companyId)
                .eq(VisitorReception::getId, id)
                .eq(VisitorReception::getVersionNo, version)
                .in(VisitorReception::getStatus, VisitorReception.STATUS_PLANNED, VisitorReception.STATUS_READY)
                .set(VisitorReception::getStatus, VisitorReception.STATUS_CANCELLED)
                .set(VisitorReception::getRemark, appended)
                .set(VisitorReception::getUpdatedBy, operator.getOperatorId())
                .set(VisitorReception::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, current.getStatus(),
                VisitorReception.STATUS_CANCELLED, "CANCEL", operator, cancelReason);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "CANCEL", snapshot(current),
                snapshot(require(companyId, id)), cancelReason, operator);
    }

    // ------------------------------------------------------------ 内部

    private void requireReadScope(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
    }

    private VisitorReception require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或接待安排ID");
        }
        VisitorReception current = receptionMapper.selectOne(Wrappers.<VisitorReception>lambdaQuery()
                .eq(VisitorReception::getCompanyId, companyId)
                .eq(VisitorReception::getId, id));
        if (current == null) {
            throw new ServiceException("接待安排不存在或无权访问");
        }
        return current;
    }

    private void requireAppointment(Long companyId, Long appointmentId) {
        VisitorAppointment appointment = appointmentMapper.selectOne(Wrappers.<VisitorAppointment>lambdaQuery()
                .eq(VisitorAppointment::getCompanyId, companyId)
                .eq(VisitorAppointment::getId, appointmentId));
        if (appointment == null) {
            throw new ServiceException("来访单不存在或无权访问");
        }
    }

    private static void assertPlannedPeriod(LocalDateTime plannedStartAt, LocalDateTime plannedEndAt) {
        if (plannedEndAt != null && !plannedEndAt.isAfter(plannedStartAt)) {
            throw new ServiceException("计划接待结束时间必须晚于计划接待开始时间");
        }
    }

    private static void assertEditable(String status) {
        if (!VisitorReception.STATUS_PLANNED.equals(status) && !VisitorReception.STATUS_READY.equals(status)) {
            throw new ServiceException("当前状态不允许操作接待安排");
        }
    }

    private static List<VisitorReceptionStaff> buildStaff(Long companyId, List<ReceptionStaffInput> inputs) {
        List<VisitorReceptionStaff> rows = new ArrayList<>();
        if (inputs == null || inputs.isEmpty()) {
            return rows;
        }
        LocalDateTime now = LocalDateTime.now();
        Set<String> seen = new HashSet<>();
        int index = 1;
        for (ReceptionStaffInput input : inputs) {
            final int row = index++;
            if (input == null) {
                throw new ServiceException("第 " + row + " 行接待人员不能为空");
            }
            Long employeeId = ValueFormats.requireId(input.getEmployeeId(), "第 " + row + " 行员工");
            String staffRole = ValueFormats.trimToNull(input.getStaffRole(), 24, "第 " + row + " 行人员角色");
            if (staffRole == null) {
                staffRole = VisitorReceptionStaff.DEFAULT_STAFF_ROLE;
            }
            if (!seen.add(employeeId + "|" + staffRole)) {
                throw new ServiceException("第 " + row + " 行接待人员重复（同员工同角色）");
            }
            LocalDateTime startAt = VisitorDateTimes.parse(input.getStartAt(), "第 " + row + " 行参与开始时间");
            LocalDateTime endAt = VisitorDateTimes.parse(input.getEndAt(), "第 " + row + " 行参与结束时间");
            if (startAt != null && endAt != null && !endAt.isAfter(startAt)) {
                throw new ServiceException("第 " + row + " 行参与结束时间必须晚于参与开始时间");
            }
            String remark = ValueFormats.trimToNull(input.getRemark(), 500, "第 " + row + " 行备注");
            VisitorReceptionStaff entity = new VisitorReceptionStaff();
            entity.setCompanyId(companyId);
            entity.setEmployeeId(employeeId);
            entity.setStaffRole(staffRole);
            entity.setStartAt(startAt);
            entity.setEndAt(endAt);
            entity.setRemark(remark);
            entity.setCreatedAt(now);
            rows.add(entity);
        }
        return rows;
    }

    private static Map<String, Object> snapshot(VisitorReception e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(e.getId()));
        map.put("companyId", ValueFormats.id(e.getCompanyId()));
        map.put("receptionNo", e.getReceptionNo());
        map.put("appointmentId", ValueFormats.id(e.getAppointmentId()));
        map.put("receptionType", e.getReceptionType());
        map.put("receptionDeptId", ValueFormats.id(e.getReceptionDeptId()));
        map.put("receptionEmployeeId", ValueFormats.id(e.getReceptionEmployeeId()));
        map.put("backupEmployeeId", ValueFormats.id(e.getBackupEmployeeId()));
        map.put("plannedStartAt", ValueFormats.dateTime(e.getPlannedStartAt()));
        map.put("plannedEndAt", ValueFormats.dateTime(e.getPlannedEndAt()));
        map.put("receptionLocationId", ValueFormats.id(e.getReceptionLocationId()));
        map.put("receptionPlan", e.getReceptionPlan());
        map.put("status", e.getStatus());
        map.put("actualStartAt", ValueFormats.dateTime(e.getActualStartAt()));
        map.put("actualEndAt", ValueFormats.dateTime(e.getActualEndAt()));
        map.put("receptionResult", e.getReceptionResult());
        map.put("remark", e.getRemark());
        map.put("versionNo", e.getVersionNo());
        return map;
    }

    private static ReceptionVO toVO(VisitorReception e, List<ReceptionStaffVO> staff) {
        ReceptionVO vo = new ReceptionVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCompanyId(ValueFormats.id(e.getCompanyId()));
        vo.setReceptionNo(e.getReceptionNo());
        vo.setAppointmentId(ValueFormats.id(e.getAppointmentId()));
        vo.setReceptionType(e.getReceptionType());
        vo.setReceptionDeptId(ValueFormats.id(e.getReceptionDeptId()));
        vo.setReceptionEmployeeId(ValueFormats.id(e.getReceptionEmployeeId()));
        vo.setBackupEmployeeId(ValueFormats.id(e.getBackupEmployeeId()));
        vo.setPlannedStartAt(ValueFormats.dateTime(e.getPlannedStartAt()));
        vo.setPlannedEndAt(ValueFormats.dateTime(e.getPlannedEndAt()));
        vo.setReceptionLocationId(ValueFormats.id(e.getReceptionLocationId()));
        vo.setReceptionPlan(e.getReceptionPlan());
        vo.setStatus(e.getStatus());
        vo.setActualStartAt(ValueFormats.dateTime(e.getActualStartAt()));
        vo.setActualEndAt(ValueFormats.dateTime(e.getActualEndAt()));
        vo.setReceptionResult(e.getReceptionResult());
        vo.setRemark(e.getRemark());
        vo.setCreatedBy(ValueFormats.id(e.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(e.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(e.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(e.getUpdatedAt()));
        vo.setVersion(e.getVersionNo());
        vo.setStaff(staff);
        return vo;
    }

    private static ReceptionStaffVO toStaffVO(VisitorReceptionStaff e) {
        ReceptionStaffVO vo = new ReceptionStaffVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setReceptionId(ValueFormats.id(e.getReceptionId()));
        vo.setEmployeeId(ValueFormats.id(e.getEmployeeId()));
        vo.setStaffRole(e.getStaffRole());
        vo.setStartAt(ValueFormats.dateTime(e.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(e.getEndAt()));
        vo.setRemark(e.getRemark());
        return vo;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }
}
