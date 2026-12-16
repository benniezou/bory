package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.common.support.CompanyScope;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.mapper.SupplyDashboardMapper;
import com.bory.gad.purchase.service.SupplyDashboardService;
import com.bory.gad.purchase.vo.SupplyDashboardAmountVO;
import com.bory.gad.purchase.vo.SupplyDashboardTodoVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 采购看板聚合查询。
 *
 * <p>看板没有自己的存储，全部实时算：一是避免快照与单据不一致，二是权限过滤必须发生在
 * 计数之前，否则「无权查看的单据」会以计数形式泄露存在性。
 */
@Service
public class SupplyDashboardServiceImpl implements SupplyDashboardService {

    private static final Pattern PERIOD = Pattern.compile("\\d{6}");

    private final SupplyDashboardMapper dashboardMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public SupplyDashboardServiceImpl(SupplyDashboardMapper dashboardMapper,
                                      CompanyScopeResolver companyScopeResolver) {
        this.dashboardMapper = dashboardMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public SupplyDashboardTodoVO todos(Long companyId) {
        OperatorContext operator = OperatorContext.current();
        List<Long> scope = writableScope(operator.getOperatorId(), companyId);
        SupplyDashboardTodoVO vo = new SupplyDashboardTodoVO();
        vo.setCompanyId(ValueFormats.id(companyId));
        vo.setDataTime(ValueFormats.dateTime(LocalDateTime.now()));

        if (allowed(vo, SupplyPermissions.ITEM_CONFIRM, "itemConfirm")) {
            vo.setPendingConfirmItemCount(dashboardMapper.countPendingConfirmItem(scope));
        }
        if (allowed(vo, SupplyPermissions.REQUISITION_REVIEW, "requisitionReview")) {
            vo.setPendingReviewRequestCount(dashboardMapper.countPendingReviewRequest(scope));
        }
        if (allowed(vo, SupplyPermissions.TASK_ASSIGN, "taskAssign")) {
            vo.setUnassignedTaskCount(dashboardMapper.countUnassignedTask(scope));
        }
        if (allowed(vo, SupplyPermissions.TASK_QUERY, "taskQuery")) {
            vo.setInProgressTaskCount(dashboardMapper.countInProgressTask(scope, null));
            vo.setMyInProgressTaskCount(dashboardMapper.countInProgressTask(scope, operator.getOperatorId()));
        }
        if (allowed(vo, SupplyPermissions.EXECUTION_CONFIRM, "executionConfirm")) {
            // 确认人不得是经办人，计数同样排除自己经办的单子，否则待办数点进去是空的
            vo.setPendingConfirmExecutionCount(
                    dashboardMapper.countPendingConfirmExecution(scope, operator.getOperatorId()));
        }
        if (allowed(vo, SupplyPermissions.ACCEPTANCE_REVIEW, "acceptanceReview")) {
            vo.setPendingAcceptanceCount(dashboardMapper.countPendingAcceptance(scope));
        }
        if (allowed(vo, SupplyPermissions.STOCK_INBOUND, "stockInbound")) {
            vo.setPendingInboundCount(dashboardMapper.countPendingInbound(scope));
        }
        if (allowed(vo, SupplyPermissions.STOCK_CONFIRM, "stockConfirm")) {
            vo.setPendingInboundReviewCount(
                    dashboardMapper.countPendingInboundReview(scope, operator.getOperatorId()));
        }
        if (allowed(vo, SupplyPermissions.EXCEPTION_QUERY, "exceptionQuery")) {
            vo.setOpenExceptionCount(dashboardMapper.countOpenException(scope, null));
            vo.setMyOpenExceptionCount(dashboardMapper.countOpenException(scope, operator.getOperatorId()));
        }
        if (allowed(vo, SupplyPermissions.LEDGER_RECONCILE, "ledgerReconcile")) {
            vo.setOpenReconciliationDiffCount(dashboardMapper.countOpenReconciliationDiff(scope, null));
            vo.setEscalatedReconciliationDiffCount(dashboardMapper.countEscalatedReconciliationDiff(scope));
        }
        if (allowed(vo, SupplyPermissions.CLOSE_LIST, "closeList")) {
            vo.setOpenMonthCloseCount(dashboardMapper.countOpenMonthClose(scope));
        }
        return vo;
    }

    @Override
    public List<SupplyDashboardAmountVO> periodAmounts(Long companyId, String periodKey) {
        OperatorContext operator = OperatorContext.current();
        if (!SecurityUtils.hasPermi(SupplyPermissions.LEDGER_LIST)) {
            throw new ServiceException("无权查看采购金额汇总");
        }
        List<Long> scope = writableScope(operator.getOperatorId(), companyId);
        String period = normalizePeriod(periodKey);
        List<Map<String, Object>> rows = dashboardMapper.selectPeriodAmounts(scope, period);
        return rows.stream().map(this::toAmountVO).collect(java.util.stream.Collectors.toList());
    }

    private boolean allowed(SupplyDashboardTodoVO vo, String permission, String code) {
        if (SecurityUtils.hasPermi(permission)) {
            return true;
        }
        vo.getDeniedCodes().add(code);
        return false;
    }

    private List<Long> writableScope(Long operatorId, Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        CompanyScope scope = companyScopeResolver.resolve(operatorId, companyId);
        return scope.getAllowedCompanyIds();
    }

    private String normalizePeriod(String periodKey) {
        String trimmed = periodKey == null ? null : periodKey.trim();
        if (!StringUtils.hasText(trimmed)) {
            return null;
        }
        if (!PERIOD.matcher(trimmed).matches()) {
            throw new ServiceException("期间格式应为 yyyyMM");
        }
        return trimmed;
    }

    private SupplyDashboardAmountVO toAmountVO(Map<String, Object> row) {
        SupplyDashboardAmountVO vo = new SupplyDashboardAmountVO();
        Object currency = row.get("currencyCode");
        vo.setCurrencyCode(currency == null ? null : currency.toString());
        vo.setProcurementAmount(decimal(row.get("procurementAmount")));
        vo.setAcceptanceAmount(decimal(row.get("acceptanceAmount")));
        vo.setInvoiceAmount(decimal(row.get("invoiceAmount")));
        vo.setPaymentAmount(decimal(row.get("paymentAmount")));
        vo.setLedgerRows(longOf(row.get("executionRows")));
        vo.setInvoiceRows(longOf(row.get("invoiceRows")));
        vo.setPaymentRows(longOf(row.get("paymentRows")));
        return vo;
    }

    private static String decimal(Object value) {
        return value == null ? null : new BigDecimal(value.toString()).toPlainString();
    }

    private static Long longOf(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }
}
