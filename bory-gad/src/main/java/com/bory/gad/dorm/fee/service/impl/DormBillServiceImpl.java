package com.bory.gad.dorm.fee.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.dto.DormBillActionRequest;
import com.bory.gad.dorm.fee.dto.DormBillPaymentRequest;
import com.bory.gad.dorm.fee.dto.DormBillQuery;
import com.bory.gad.dorm.fee.dto.DormBillUpsertRequest;
import com.bory.gad.dorm.fee.mapper.DormBillLineMapper;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.fee.service.IDormBillService;
import com.bory.gad.dorm.fee.vo.DormBillVO;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 宿舍费用账单编排（gad_dormitory_bill）。
 *
 * <p>关键规则：
 * <ul>
 *   <li>账单号由发号规则 GAD_DORM_BILL 生成（GAD-DB + 6 位序列），拒绝手工指定；</li>
 *   <li>仅 CHECKED_IN/CHECKED_OUT 的入住分配允许建账（RESERVED/CANCELLED/TERMINATED 拒绝）；</li>
 *   <li>员工/楼栋/房间/床位快照以入住分配为主，请求显式传入时须与入住分配一致（防伪造）；</li>
 *   <li>账期 YYYY-MM；同公司同入住分配同账期唯一；同一入住分配的非 VOID 账单计费区间不得重叠（07.6）；</li>
 *   <li>金额：total ≥ 0，paid ≥ 0 且 ≤ total，outstanding = total - paid 服务端计算；</li>
 *   <li>状态机：DRAFT→CONFIRMED(确认人≠创建人、至少一条明细、总额=明细合计)→ISSUED→PARTIAL_PAID/PAID；
 *       DRAFT/CONFIRMED/ISSUED/PARTIAL_PAID 可作废→VOID；PAID 终态不可作废；已归集 SYNCED 须先冲销再作废。</li>
 * </ul>
 */
@Service
public class DormBillServiceImpl implements IDormBillService {

    private static final String BIZ = DormFeeConstants.BIZ_BILL;

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final DormBillTxService txService;

    private final DormBillMapper billMapper;

    private final DormBillLineMapper lineMapper;

    private final DormAllocationMapper allocationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormBillServiceImpl(DormBillTxService txService,
                               DormBillMapper billMapper,
                               DormBillLineMapper lineMapper,
                               DormAllocationMapper allocationMapper,
                               IdempotencyGuard idempotencyGuard,
                               CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.billMapper = billMapper;
        this.lineMapper = lineMapper;
        this.allocationMapper = allocationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<DormBillVO> page(DormBillQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormFeeSupport.requireCompany(query.getCompanyId());
        long pageNum = DormFeeSupport.pageNum(query.getPageNum());
        long pageSize = DormFeeSupport.pageSize(query.getPageSize());
        DormFeeSupport.checkOptionalId(query.getEmployeeId(), "员工ID");
        DormFeeSupport.checkOptionalId(query.getAllocationId(), "入住分配ID");
        DormFeeSupport.checkOptionalId(query.getBuildingId(), "楼栋ID");
        DormFeeSupport.checkOptionalId(query.getRoomId(), "房间ID");
        String billingPeriod = DormFeeSupport.optionalBillingPeriod(query.getBillingPeriod());
        String billStatus = StringUtils.hasText(query.getBillStatus())
                ? DormFeeSupport.normalizeOptionalOrNull(query.getBillStatus(),
                        DormFeeConstants.BILL_STATUSES, "账单状态") : null;
        String collectStatus = StringUtils.hasText(query.getGad10CollectStatus())
                ? DormFeeSupport.normalizeOptionalOrNull(query.getGad10CollectStatus(),
                        DormFeeConstants.COLLECT_STATUSES, "归集状态") : null;
        Page<DormBill> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormBill>lambdaQuery()
                .eq(DormBill::getCompanyId, companyId)
                .eq(query.getEmployeeId() != null, DormBill::getEmployeeId, query.getEmployeeId())
                .eq(query.getAllocationId() != null, DormBill::getAllocationId, query.getAllocationId())
                .eq(query.getBuildingId() != null, DormBill::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormBill::getRoomId, query.getRoomId())
                .eq(billingPeriod != null, DormBill::getBillingPeriod, billingPeriod)
                .eq(billStatus != null, DormBill::getBillStatus, billStatus)
                .eq(collectStatus != null, DormBill::getGad10CollectStatus, collectStatus);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormBill::getBillNo, keyword)
                    .or().like(DormBill::getEmployeeName, keyword));
        }
        wrapper.orderByDesc(DormBill::getCreatedAt).orderByDesc(DormBill::getId);
        IPage<DormBill> source = billMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormBillVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormBill> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormBillVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        Long billId = ValueFormats.requireId(id, "账单ID");
        return toVO(requireAccessible(resolvedCompanyId, billId));
    }

    // ------------------------------------------------------------ 新建（初始 DRAFT）

    @Override
    public String create(DormBillUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormFeeSupport.rejectManualNumber(request.getBillNo(), "账单编号");
        Long allocationId = ValueFormats.requireId(request.getAllocationId(), "入住分配ID");
        Fields fields = normalizeFields(request);
        fields.allocationId = allocationId;
        BigDecimal totalAmount = normalizeAmount(fields.totalAmount == null ? ZERO : fields.totalAmount, "账单总金额");
        BigDecimal paidAmount = normalizeAmount(fields.paidAmount == null ? ZERO : fields.paidAmount, "已支付金额");
        if (paidAmount.compareTo(totalAmount) > 0) {
            throw new ServiceException("已支付金额不能大于账单总金额");
        }
        fields.totalAmount = totalAmount;
        fields.paidAmount = paidAmount;
        fields.outstandingAmount = totalAmount.subtract(paidAmount).setScale(2, RoundingMode.HALF_UP);
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_BILL_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormFeeConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormAllocation allocation = requireAllocation(companyId, allocationId);
        if (allocation.getStatus() == null
                || !DormFeeConstants.BILLABLE_ALLOCATION_STATUSES.contains(allocation.getStatus())) {
            throw new ServiceException("仅已入住(CHECKED_IN)或已退宿(CHECKED_OUT)的入住分配允许创建账单，当前状态："
                    + allocation.getStatus());
        }
        Snapshot snapshot = resolveSnapshot(request, allocation);
        assertBillingPeriodUnique(companyId, allocationId, fields.billingPeriod, null);
        assertNoPeriodOverlap(companyId, allocationId, fields.billingStartDate, fields.billingEndDate, null);

        DormBill bill = new DormBill();
        bill.setCompanyId(companyId);
        bill.setEmployeeId(snapshot.employeeId);
        bill.setEmployeeName(snapshot.employeeName);
        bill.setAllocationId(allocationId);
        bill.setBuildingId(snapshot.buildingId);
        bill.setRoomId(snapshot.roomId);
        bill.setBedId(snapshot.bedId);
        applyFields(bill, fields);
        return String.valueOf(txService.create(bill, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 编辑主信息（仅 DRAFT；allocation_id 不可变）

    @Override
    public void update(Long id, DormBillUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long billId = ValueFormats.requireId(id, "账单ID");
        DormFeeSupport.rejectManualNumber(request.getBillNo(), "账单编号");
        Fields fields = normalizeFields(request);
        fields.allocationId = DormFeeSupport.optionalId(request.getAllocationId(), "入住分配ID");
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_BILL_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormFeeConstants.ACTION_UPDATE, companyId, billId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBill current = requireAccessible(companyId, billId);
        if (!DormFeeConstants.isBillEditable(current.getBillStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的账单可修改，当前状态：" + current.getBillStatus());
        }
        if (fields.allocationId != null && !fields.allocationId.equals(current.getAllocationId())) {
            throw new ServiceException("入住分配不允许修改");
        }
        assertSnapshotImmutable(current, request);
        if (!fields.currencyCode.equals(current.getCurrencyCode())) {
            Long lineCount = lineMapper.selectCount(Wrappers.<DormBillLine>lambdaQuery()
                    .eq(DormBillLine::getBillId, current.getId()));
            if (lineCount != null && lineCount > 0L) {
                throw new ServiceException("账单已存在费用明细，不允许修改币种");
            }
        }
        BigDecimal totalAmount = fields.totalAmount == null
                ? (current.getTotalAmount() == null ? ZERO : current.getTotalAmount())
                : normalizeAmount(fields.totalAmount, "账单总金额");
        BigDecimal paidAmount = fields.paidAmount == null
                ? (current.getPaidAmount() == null ? ZERO : current.getPaidAmount())
                : normalizeAmount(fields.paidAmount, "已支付金额");
        if (paidAmount.compareTo(totalAmount) > 0) {
            throw new ServiceException("已支付金额不能大于账单总金额");
        }
        fields.totalAmount = totalAmount;
        fields.paidAmount = paidAmount;
        fields.outstandingAmount = totalAmount.subtract(paidAmount).setScale(2, RoundingMode.HALF_UP);
        assertBillingPeriodUnique(companyId, current.getAllocationId(), fields.billingPeriod, current.getId());
        assertNoPeriodOverlap(companyId, current.getAllocationId(),
                fields.billingStartDate, fields.billingEndDate, current.getId());

        DormBill patch = DormFeeSupport.copyBill(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 确认（DRAFT→CONFIRMED）

    @Override
    public void confirm(Long companyId, Long id, DormBillActionRequest request, String rawKey) {
        DormBillActionRequest req = request == null ? new DormBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "账单ID");
        String reason = DormFeeSupport.reasonOrDefault(req.getReason(),
                DormFeeConstants.DEFAULT_BILL_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, DormFeeConstants.ACTION_CONFIRM,
                DormFeeSupport.str(resolvedCompanyId), DormFeeSupport.str(billId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBill current = requireAccessible(resolvedCompanyId, billId);
        if (!DormFeeConstants.BILL_STATUS_DRAFT.equals(current.getBillStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的账单可确认，当前状态：" + current.getBillStatus());
        }
        if (Objects.equals(operator.getOperatorId(), current.getCreatedBy())) {
            throw new ServiceException("确认人不能与账单创建人相同");
        }
        List<DormBillLine> lines = lineMapper.selectList(Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getBillId, current.getId())
                .orderByAsc(DormBillLine::getLineNo)
                .orderByAsc(DormBillLine::getId));
        if (lines == null || lines.isEmpty()) {
            throw new ServiceException("账单至少需要一条费用明细才能确认");
        }
        BigDecimal lineTotal = ZERO;
        for (DormBillLine line : lines) {
            if (line.getAmount() != null) {
                lineTotal = lineTotal.add(line.getAmount());
            }
        }
        lineTotal = lineTotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal billTotal = current.getTotalAmount() == null ? ZERO : current.getTotalAmount();
        if (lineTotal.compareTo(billTotal) != 0) {
            throw new ServiceException("账单总金额与费用明细合计金额不一致，请先维护明细");
        }
        txService.confirm(current, operator.getOperatorId(), reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 发布（CONFIRMED→ISSUED）

    @Override
    public void issue(Long companyId, Long id, DormBillActionRequest request, String rawKey) {
        DormBillActionRequest req = request == null ? new DormBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "账单ID");
        String reason = DormFeeSupport.reasonOrDefault(req.getReason(),
                DormFeeConstants.DEFAULT_BILL_ISSUE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, DormFeeConstants.ACTION_ISSUE,
                DormFeeSupport.str(resolvedCompanyId), DormFeeSupport.str(billId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBill current = requireAccessible(resolvedCompanyId, billId);
        if (!DormFeeConstants.BILL_STATUS_CONFIRMED.equals(current.getBillStatus())) {
            throw new ServiceException("仅已确认(CONFIRMED)状态的账单可发布，当前状态：" + current.getBillStatus());
        }
        txService.issue(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 登记收款（ISSUED/PARTIAL_PAID→PARTIAL_PAID/PAID）

    @Override
    public void recordPayment(Long companyId, Long id, DormBillPaymentRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "账单ID");
        BigDecimal paymentAmount = request.getPaymentAmount();
        if (paymentAmount == null) {
            throw new ServiceException("收款金额不能为空");
        }
        if (paymentAmount.compareTo(ZERO) <= 0) {
            throw new ServiceException("收款金额必须大于 0");
        }
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_BILL_PAYMENT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, DormFeeConstants.ACTION_PAYMENT,
                DormFeeSupport.str(resolvedCompanyId), DormFeeSupport.str(billId),
                DormFeeSupport.decimal(paymentAmount), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBill current = requireAccessible(resolvedCompanyId, billId);
        String status = current.getBillStatus();
        if (DormFeeConstants.BILL_STATUS_PAID.equals(status)) {
            throw new ServiceException("账单已支付(PAID)，不允许再登记收款");
        }
        if (DormFeeConstants.BILL_STATUS_VOID.equals(status)) {
            throw new ServiceException("账单已作废(VOID)，不允许登记收款");
        }
        if (status == null || !DormFeeConstants.PAYABLE_BILL_STATUSES.contains(status)) {
            throw new ServiceException("仅已发布(ISSUED)或部分收款(PARTIAL_PAID)状态的账单允许登记收款，当前状态："
                    + status);
        }
        BigDecimal totalAmount = current.getTotalAmount() == null ? ZERO : current.getTotalAmount();
        BigDecimal paidAmount = current.getPaidAmount() == null ? ZERO : current.getPaidAmount();
        BigDecimal rawNewPaid = paidAmount.add(paymentAmount);
        if (rawNewPaid.compareTo(totalAmount) > 0) {
            throw new ServiceException("累计收款金额(" + rawNewPaid.toPlainString()
                    + ")不能大于账单总金额(" + totalAmount.toPlainString() + ")");
        }
        BigDecimal newPaid = rawNewPaid.setScale(2, RoundingMode.HALF_UP);
        if (newPaid.compareTo(totalAmount) > 0) {
            newPaid = totalAmount.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal newOutstanding = totalAmount.subtract(newPaid).setScale(2, RoundingMode.HALF_UP);
        String targetStatus = newOutstanding.compareTo(ZERO) == 0
                ? DormFeeConstants.BILL_STATUS_PAID : DormFeeConstants.BILL_STATUS_PARTIAL_PAID;
        txService.recordPayment(current, newPaid, newOutstanding, targetStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 作废

    @Override
    public void voidBill(Long companyId, Long id, DormBillActionRequest request, String rawKey) {
        DormBillActionRequest req = request == null ? new DormBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "账单ID");
        String reason = DormFeeSupport.reasonOrDefault(req.getReason(),
                DormFeeConstants.DEFAULT_BILL_VOID_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, DormFeeConstants.ACTION_VOID,
                DormFeeSupport.str(resolvedCompanyId), DormFeeSupport.str(billId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBill current = requireAccessible(resolvedCompanyId, billId);
        String status = current.getBillStatus();
        if (DormFeeConstants.BILL_STATUS_VOID.equals(status)) {
            throw new ServiceException("账单已作废(VOID)，不允许重复作废");
        }
        if (DormFeeConstants.BILL_STATUS_PAID.equals(status)) {
            throw new ServiceException("已支付(PAID)的账单不允许作废");
        }
        if (DormFeeConstants.COLLECT_SYNCED.equals(current.getGad10CollectStatus())) {
            throw new ServiceException("账单费用已归集(GAD-10 SYNCED)，请先冲销归集后再作废");
        }
        if (status == null || !DormFeeConstants.VOIDABLE_BILL_STATUSES.contains(status)) {
            throw new ServiceException("当前账单状态不允许作废：" + status);
        }
        txService.voidBill(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：校验与归一

    private Fields normalizeFields(DormBillUpsertRequest request) {
        Fields fields = new Fields();
        fields.billingPeriod = DormFeeSupport.requireBillingPeriod(request.getBillingPeriod());
        fields.billingStartDate = request.getBillingStartDate();
        if (fields.billingStartDate == null) {
            throw new ServiceException("计费开始日期不能为空");
        }
        fields.billingEndDate = request.getBillingEndDate();
        if (fields.billingEndDate == null) {
            throw new ServiceException("计费结束日期不能为空");
        }
        if (fields.billingEndDate.isBefore(fields.billingStartDate)) {
            throw new ServiceException("计费结束日期不能早于计费开始日期");
        }
        fields.totalAmount = DormFeeSupport.optionalNotNegative(request.getTotalAmount(), "账单总金额");
        fields.paidAmount = DormFeeSupport.optionalNotNegative(request.getPaidAmount(), "已支付金额");
        fields.currencyCode = DormFeeSupport.requireCurrency(request.getCurrencyCode());
        fields.remark = DormFeeSupport.textOrNull(request.getRemark(),
                DormFeeConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static BigDecimal normalizeAmount(BigDecimal value, String label) {
        return DormFeeSupport.requireAmount(value, label).setScale(2, RoundingMode.HALF_UP);
    }

    private DormAllocation requireAllocation(Long companyId, Long allocationId) {
        DormAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("入住分配不存在或无权访问");
        }
        return allocation;
    }

    /** 快照以入住分配为主，请求显式传入的值必须与入住分配一致（防伪造）。 */
    private Snapshot resolveSnapshot(DormBillUpsertRequest request, DormAllocation allocation) {
        if (allocation.getEmployeeId() == null) {
            throw new ServiceException("入住分配缺少员工信息，无法创建账单");
        }
        String employeeName = DormFeeSupport.trimToNull(allocation.getEmployeeName());
        if (employeeName == null) {
            throw new ServiceException("入住分配缺少员工姓名，无法创建账单");
        }
        if (allocation.getBuildingId() == null || allocation.getRoomId() == null || allocation.getBedId() == null) {
            throw new ServiceException("入住分配缺少楼栋/房间/床位信息，无法创建账单");
        }
        if (request.getEmployeeId() != null && !request.getEmployeeId().equals(allocation.getEmployeeId())) {
            throw new ServiceException("员工ID与入住分配不一致，禁止手工指定");
        }
        String requestEmployeeName = DormFeeSupport.trimToNull(request.getEmployeeName());
        if (requestEmployeeName != null && !requestEmployeeName.equals(employeeName)) {
            throw new ServiceException("员工姓名与入住分配不一致，禁止手工指定");
        }
        if (request.getBuildingId() != null && !request.getBuildingId().equals(allocation.getBuildingId())) {
            throw new ServiceException("楼栋ID与入住分配不一致，禁止手工指定");
        }
        if (request.getRoomId() != null && !request.getRoomId().equals(allocation.getRoomId())) {
            throw new ServiceException("房间ID与入住分配不一致，禁止手工指定");
        }
        if (request.getBedId() != null && !request.getBedId().equals(allocation.getBedId())) {
            throw new ServiceException("床位ID与入住分配不一致，禁止手工指定");
        }
        Snapshot snapshot = new Snapshot();
        snapshot.employeeId = allocation.getEmployeeId();
        snapshot.employeeName = employeeName;
        snapshot.buildingId = allocation.getBuildingId();
        snapshot.roomId = allocation.getRoomId();
        snapshot.bedId = allocation.getBedId();
        return snapshot;
    }

    private void assertSnapshotImmutable(DormBill current, DormBillUpsertRequest request) {
        if (request.getEmployeeId() != null && !request.getEmployeeId().equals(current.getEmployeeId())) {
            throw new ServiceException("员工ID不允许修改");
        }
        String requestEmployeeName = DormFeeSupport.trimToNull(request.getEmployeeName());
        String currentName = DormFeeSupport.trimToNull(current.getEmployeeName());
        if (requestEmployeeName != null && !requestEmployeeName.equals(currentName)) {
            throw new ServiceException("员工姓名不允许修改");
        }
        if (request.getBuildingId() != null && !request.getBuildingId().equals(current.getBuildingId())) {
            throw new ServiceException("楼栋ID不允许修改");
        }
        if (request.getRoomId() != null && !request.getRoomId().equals(current.getRoomId())) {
            throw new ServiceException("房间ID不允许修改");
        }
        if (request.getBedId() != null && !request.getBedId().equals(current.getBedId())) {
            throw new ServiceException("床位ID不允许修改");
        }
    }

    private void assertBillingPeriodUnique(Long companyId, Long allocationId, String billingPeriod, Long excludeId) {
        Long count = billMapper.selectCount(Wrappers.<DormBill>lambdaQuery()
                .eq(DormBill::getCompanyId, companyId)
                .eq(DormBill::getAllocationId, allocationId)
                .eq(DormBill::getBillingPeriod, billingPeriod)
                .ne(excludeId != null, DormBill::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("同一入住分配在该账期已存在账单：" + billingPeriod);
        }
    }

    /** 07.6 计费区间重叠控制：同一公司+入住分配的非 VOID 账单 [start,end] 不得重叠。 */
    private void assertNoPeriodOverlap(Long companyId, Long allocationId, LocalDate newStart, LocalDate newEnd,
                                       Long excludeId) {
        Long count = billMapper.selectCount(Wrappers.<DormBill>lambdaQuery()
                .eq(DormBill::getCompanyId, companyId)
                .eq(DormBill::getAllocationId, allocationId)
                .ne(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_VOID)
                .le(DormBill::getBillingStartDate, newEnd)
                .ge(DormBill::getBillingEndDate, newStart)
                .ne(excludeId != null, DormBill::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("同一入住分配在所选计费期间存在重叠账单");
        }
    }

    private DormBill requireAccessible(Long companyId, Long id) {
        DormBill bill = billMapper.selectById(id);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("账单不存在或无权访问");
        }
        return bill;
    }

    private static void applyFields(DormBill bill, Fields fields) {
        bill.setBillingPeriod(fields.billingPeriod);
        bill.setBillingStartDate(fields.billingStartDate);
        bill.setBillingEndDate(fields.billingEndDate);
        bill.setTotalAmount(fields.totalAmount);
        bill.setPaidAmount(fields.paidAmount);
        bill.setOutstandingAmount(fields.outstandingAmount);
        bill.setCurrencyCode(fields.currencyCode);
        bill.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long billId, Fields fields, String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(DormFeeSupport.str(companyId));
        parts.add(DormFeeSupport.str(billId));
        parts.add(DormFeeSupport.str(fields.allocationId));
        parts.add(fields.billingPeriod);
        parts.add(DormFeeSupport.date(fields.billingStartDate));
        parts.add(DormFeeSupport.date(fields.billingEndDate));
        parts.add(DormFeeSupport.decimal(fields.totalAmount));
        parts.add(DormFeeSupport.decimal(fields.paidAmount));
        parts.add(fields.currencyCode);
        parts.add(fields.remark);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private DormBillVO toVO(DormBill entity) {
        DormBillVO vo = new DormBillVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setBillNo(entity.getBillNo());
        vo.setEmployeeId(ValueFormats.id(entity.getEmployeeId()));
        vo.setEmployeeName(entity.getEmployeeName());
        vo.setAllocationId(ValueFormats.id(entity.getAllocationId()));
        vo.setBuildingId(ValueFormats.id(entity.getBuildingId()));
        vo.setRoomId(ValueFormats.id(entity.getRoomId()));
        vo.setBedId(ValueFormats.id(entity.getBedId()));
        vo.setBillingPeriod(entity.getBillingPeriod());
        vo.setBillingStartDate(DormFeeSupport.date(entity.getBillingStartDate()));
        vo.setBillingEndDate(DormFeeSupport.date(entity.getBillingEndDate()));
        vo.setTotalAmount(ValueFormats.decimal(entity.getTotalAmount()));
        vo.setPaidAmount(ValueFormats.decimal(entity.getPaidAmount()));
        vo.setOutstandingAmount(ValueFormats.decimal(entity.getOutstandingAmount()));
        vo.setCurrencyCode(entity.getCurrencyCode());
        vo.setBillStatus(entity.getBillStatus());
        vo.setIssuedAt(ValueFormats.dateTime(entity.getIssuedAt()));
        vo.setConfirmedBy(ValueFormats.id(entity.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(entity.getConfirmedAt()));
        vo.setGad10CollectStatus(entity.getGad10CollectStatus());
        vo.setGad10ExpenseId(ValueFormats.id(entity.getGad10ExpenseId()));
        vo.setGad10SyncedAt(ValueFormats.dateTime(entity.getGad10SyncedAt()));
        vo.setRemark(entity.getRemark());
        vo.setCreatedBy(ValueFormats.id(entity.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long allocationId;
        private String billingPeriod;
        private LocalDate billingStartDate;
        private LocalDate billingEndDate;
        private BigDecimal totalAmount;
        private BigDecimal paidAmount;
        private BigDecimal outstandingAmount;
        private String currencyCode;
        private String remark;
    }

    private static final class Snapshot {
        private Long employeeId;
        private String employeeName;
        private Long buildingId;
        private Long roomId;
        private Long bedId;
    }
}
