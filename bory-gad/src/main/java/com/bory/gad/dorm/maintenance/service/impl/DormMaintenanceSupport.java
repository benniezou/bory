package com.bory.gad.dorm.maintenance.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceConstants;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.domain.DormMaintenanceLine;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 宿舍维修公共支撑：枚举归一、金额/币种校验、实体拷贝与业务历史快照（Jackson 3）。
 */
final class DormMaintenanceSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private DormMaintenanceSupport() {
    }

    // ------------------------------------------------------------ 基础

    static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    static String upperOrNull(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }

    static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static String dateTime(LocalDateTime value) {
        return value == null ? null : DATE_TIME.format(value);
    }

    static String decimal(BigDecimal value) {
        return ValueFormats.decimal(value);
    }

    static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static Long resolveCompany(Long pathCompanyId, Long bodyCompanyId) {
        if (bodyCompanyId != null && pathCompanyId != null && !bodyCompanyId.equals(pathCompanyId)) {
            throw new ServiceException("请求体公司ID与路径公司ID不一致");
        }
        return requireCompany(pathCompanyId != null ? pathCompanyId : bodyCompanyId);
    }

    static long pageNum(long pageNum) {
        return pageNum <= 0L ? 1L : pageNum;
    }

    static long pageSize(long pageSize) {
        if (pageSize <= 0L) {
            return DormMaintenanceConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, DormMaintenanceConstants.MAX_PAGE_SIZE);
    }

    static void checkOptionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    static String normalizeRequired(String value, List<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static String normalizeOptionalOrNull(String value, List<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return null;
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static String reasonOrDefault(String rawReason, String defaultReason) {
        String trimmed = ValueFormats.trimToNull(rawReason, DormMaintenanceConstants.REASON_MAX_LEN, "原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static String rejectManualNumber(String value, String label) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException(label + "由系统生成，不允许手工指定");
        }
        return null;
    }

    static BigDecimal optionalNotNegative(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        return ValueFormats.requireNotNegative(value, label);
    }

    static int integerNotNegative(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value;
    }

    static String normalizeCurrency(String value) {
        return ValueFormats.trimToNull(upperOrNull(value), DormMaintenanceConstants.CURRENCY_MAX_LEN, "币种");
    }

    /**
     * 维修单费用币种一致性规则：只要存在预估费用或实际费用，就必须提供币种。
     */
    static void assertCurrencyForCosts(BigDecimal estimatedCost, BigDecimal actualCost, String currencyCode,
                                       String currencyLabel) {
        if ((estimatedCost != null || actualCost != null) && currencyCode == null) {
            throw new ServiceException("存在" + currencyLabel + "时必须填写币种");
        }
    }

    // ------------------------------------------------------------ JSON

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    // ------------------------------------------------------------ 快照

    static String maintenanceSnapshot(DormMaintenance maintenance) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", maintenance.getCompanyId());
        snapshot.put("maintenanceNo", maintenance.getMaintenanceNo());
        snapshot.put("buildingId", maintenance.getBuildingId());
        snapshot.put("roomId", maintenance.getRoomId());
        snapshot.put("facilityId", maintenance.getFacilityId());
        snapshot.put("applicantEmployeeId", maintenance.getApplicantEmployeeId());
        snapshot.put("applicantName", maintenance.getApplicantName());
        snapshot.put("maintenanceType", maintenance.getMaintenanceType());
        snapshot.put("priority", maintenance.getPriority());
        snapshot.put("problemDescription", maintenance.getProblemDescription());
        snapshot.put("reportedAt", dateTime(maintenance.getReportedAt()));
        snapshot.put("assignedTo", maintenance.getAssignedTo());
        snapshot.put("serviceProviderId", maintenance.getServiceProviderId());
        snapshot.put("plannedStartAt", dateTime(maintenance.getPlannedStartAt()));
        snapshot.put("actualStartAt", dateTime(maintenance.getActualStartAt()));
        snapshot.put("completedAt", dateTime(maintenance.getCompletedAt()));
        snapshot.put("maintenanceResult", maintenance.getMaintenanceResult());
        snapshot.put("estimatedCost", decimal(maintenance.getEstimatedCost()));
        snapshot.put("actualCost", decimal(maintenance.getActualCost()));
        snapshot.put("currencyCode", maintenance.getCurrencyCode());
        snapshot.put("status", maintenance.getStatus());
        snapshot.put("verifiedBy", maintenance.getVerifiedBy());
        snapshot.put("verifiedAt", dateTime(maintenance.getVerifiedAt()));
        snapshot.put("verificationResult", maintenance.getVerificationResult());
        snapshot.put("createdBy", maintenance.getCreatedBy());
        return toJson(snapshot);
    }

    static String lineSnapshot(DormMaintenanceLine line) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("maintenanceId", line.getMaintenanceId());
        snapshot.put("lineNo", line.getLineNo());
        snapshot.put("lineType", line.getLineType());
        snapshot.put("itemName", line.getItemName());
        snapshot.put("specification", line.getSpecification());
        snapshot.put("quantity", decimal(line.getQuantity()));
        snapshot.put("unitCode", line.getUnitCode());
        snapshot.put("unitPrice", decimal(line.getUnitPrice()));
        snapshot.put("amount", decimal(line.getAmount()));
        snapshot.put("currencyCode", line.getCurrencyCode());
        snapshot.put("supplierId", line.getSupplierId());
        snapshot.put("remark", line.getRemark());
        return toJson(snapshot);
    }

    static String lineListSnapshot(List<DormMaintenanceLine> lines) {
        List<Object> rows = new ArrayList<>();
        if (lines != null) {
            for (DormMaintenanceLine line : lines) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("lineNo", line.getLineNo());
                row.put("lineType", line.getLineType());
                row.put("itemName", line.getItemName());
                row.put("specification", line.getSpecification());
                row.put("quantity", decimal(line.getQuantity()));
                row.put("unitCode", line.getUnitCode());
                row.put("unitPrice", decimal(line.getUnitPrice()));
                row.put("amount", decimal(line.getAmount()));
                row.put("currencyCode", line.getCurrencyCode());
                row.put("supplierId", line.getSupplierId());
                row.put("remark", line.getRemark());
                rows.add(row);
            }
        }
        return toJson(rows);
    }

    static DormMaintenance copyMaintenance(DormMaintenance source) {
        DormMaintenance copy = new DormMaintenance();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setMaintenanceNo(source.getMaintenanceNo());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomId(source.getRoomId());
        copy.setFacilityId(source.getFacilityId());
        copy.setApplicantEmployeeId(source.getApplicantEmployeeId());
        copy.setApplicantName(source.getApplicantName());
        copy.setMaintenanceType(source.getMaintenanceType());
        copy.setPriority(source.getPriority());
        copy.setProblemDescription(source.getProblemDescription());
        copy.setReportedAt(source.getReportedAt());
        copy.setAssignedTo(source.getAssignedTo());
        copy.setServiceProviderId(source.getServiceProviderId());
        copy.setPlannedStartAt(source.getPlannedStartAt());
        copy.setActualStartAt(source.getActualStartAt());
        copy.setCompletedAt(source.getCompletedAt());
        copy.setMaintenanceResult(source.getMaintenanceResult());
        copy.setEstimatedCost(source.getEstimatedCost());
        copy.setActualCost(source.getActualCost());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setStatus(source.getStatus());
        copy.setVerifiedBy(source.getVerifiedBy());
        copy.setVerifiedAt(source.getVerifiedAt());
        copy.setVerificationResult(source.getVerificationResult());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormMaintenanceLine copyLine(DormMaintenanceLine source) {
        DormMaintenanceLine copy = new DormMaintenanceLine();
        copy.setId(source.getId());
        copy.setMaintenanceId(source.getMaintenanceId());
        copy.setLineNo(source.getLineNo());
        copy.setLineType(source.getLineType());
        copy.setItemName(source.getItemName());
        copy.setSpecification(source.getSpecification());
        copy.setQuantity(source.getQuantity());
        copy.setUnitCode(source.getUnitCode());
        copy.setUnitPrice(source.getUnitPrice());
        copy.setAmount(source.getAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setSupplierId(source.getSupplierId());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }
}
