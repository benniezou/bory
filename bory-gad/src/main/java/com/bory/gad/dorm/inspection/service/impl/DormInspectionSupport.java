package com.bory.gad.dorm.inspection.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.domain.DormRectification;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 宿舍检查/整改公共支撑：枚举归一、校验、JSON 校验、实体拷贝与业务历史快照（Jackson 3）。
 */
final class DormInspectionSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private DormInspectionSupport() {
    }

    // ------------------------------------------------------------ 基础

    static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    static String upperOrNull(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }

    static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        if (StringUtils.hasText(second)) {
            return second.trim();
        }
        return null;
    }

    static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static String date(LocalDate value) {
        return value == null ? null : DATE.format(value);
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
            return DormInspectionConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, DormInspectionConstants.MAX_PAGE_SIZE);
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

    static String reasonOrDefault(String reason, String changeReason, String defaultReason) {
        String trimmed = ValueFormats.trimToNull(firstNonBlank(reason, changeReason),
                DormInspectionConstants.REASON_MAX_LEN, "原因");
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

    static Integer flag(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value == DormInspectionConstants.FLAG_NO || value == DormInspectionConstants.FLAG_YES) {
            return value;
        }
        throw new ServiceException(label + "只能为 0 或 1");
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

    static String planSnapshot(DormInspectionPlan plan) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", plan.getCompanyId());
        snapshot.put("planNo", plan.getPlanNo());
        snapshot.put("planName", plan.getPlanName());
        snapshot.put("inspectionScope", plan.getInspectionScope());
        snapshot.put("buildingId", plan.getBuildingId());
        snapshot.put("floorId", plan.getFloorId());
        snapshot.put("roomId", plan.getRoomId());
        snapshot.put("inspectionType", plan.getInspectionType());
        snapshot.put("frequencyType", plan.getFrequencyType());
        snapshot.put("plannedStartDate", date(plan.getPlannedStartDate()));
        snapshot.put("plannedEndDate", date(plan.getPlannedEndDate()));
        snapshot.put("responsibleEmployeeId", plan.getResponsibleEmployeeId());
        snapshot.put("status", plan.getStatus());
        snapshot.put("remark", plan.getRemark());
        snapshot.put("createdBy", plan.getCreatedBy());
        return toJson(snapshot);
    }

    static String itemSnapshot(DormInspectionItem item) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("planId", item.getPlanId());
        snapshot.put("itemCode", item.getItemCode());
        snapshot.put("itemName", item.getItemName());
        snapshot.put("itemCategory", item.getItemCategory());
        snapshot.put("checkDescription", item.getCheckDescription());
        snapshot.put("scoringEnabled", item.getScoringEnabled());
        snapshot.put("maxScore", decimal(item.getMaxScore()));
        snapshot.put("requiredFlag", item.getRequiredFlag());
        snapshot.put("sortOrder", item.getSortOrder());
        snapshot.put("status", item.getStatus());
        return toJson(snapshot);
    }

    static String inspectionSnapshot(DormInspection inspection) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", inspection.getCompanyId());
        snapshot.put("inspectionNo", inspection.getInspectionNo());
        snapshot.put("planId", inspection.getPlanId());
        snapshot.put("buildingId", inspection.getBuildingId());
        snapshot.put("floorId", inspection.getFloorId());
        snapshot.put("roomId", inspection.getRoomId());
        snapshot.put("inspectionType", inspection.getInspectionType());
        snapshot.put("inspectionAt", dateTime(inspection.getInspectionAt()));
        snapshot.put("inspectorEmployeeId", inspection.getInspectorEmployeeId());
        snapshot.put("inspectedEmployeeId", inspection.getInspectedEmployeeId());
        snapshot.put("totalScore", decimal(inspection.getTotalScore()));
        snapshot.put("inspectionResult", inspection.getInspectionResult());
        snapshot.put("overallRemark", inspection.getOverallRemark());
        snapshot.put("verifiedBy", inspection.getVerifiedBy());
        snapshot.put("verifiedAt", dateTime(inspection.getVerifiedAt()));
        snapshot.put("status", inspection.getStatus());
        return toJson(snapshot);
    }

    static String resultSnapshot(DormInspectionResult result) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("inspectionId", result.getInspectionId());
        snapshot.put("inspectionItemId", result.getInspectionItemId());
        snapshot.put("itemNameSnapshot", result.getItemNameSnapshot());
        snapshot.put("resultValue", result.getResultValue());
        snapshot.put("score", decimal(result.getScore()));
        snapshot.put("findingDescription", result.getFindingDescription());
        snapshot.put("rectificationRequired", result.getRectificationRequired());
        return toJson(snapshot);
    }

    static String resultListSnapshot(List<DormInspectionResult> results) {
        List<Object> rows = new ArrayList<>();
        if (results != null) {
            for (DormInspectionResult result : results) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("inspectionItemId", result.getInspectionItemId());
                row.put("itemNameSnapshot", result.getItemNameSnapshot());
                row.put("resultValue", result.getResultValue());
                row.put("score", decimal(result.getScore()));
                row.put("findingDescription", result.getFindingDescription());
                row.put("rectificationRequired", result.getRectificationRequired());
                rows.add(row);
            }
        }
        return toJson(rows);
    }

    static String rectificationSnapshot(DormRectification rectification) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", rectification.getCompanyId());
        snapshot.put("rectificationNo", rectification.getRectificationNo());
        snapshot.put("inspectionId", rectification.getInspectionId());
        snapshot.put("inspectionResultId", rectification.getInspectionResultId());
        snapshot.put("buildingId", rectification.getBuildingId());
        snapshot.put("roomId", rectification.getRoomId());
        snapshot.put("issueDescription", rectification.getIssueDescription());
        snapshot.put("correctiveAction", rectification.getCorrectiveAction());
        snapshot.put("responsibleEmployeeId", rectification.getResponsibleEmployeeId());
        snapshot.put("dueDate", date(rectification.getDueDate()));
        snapshot.put("completedAt", dateTime(rectification.getCompletedAt()));
        snapshot.put("completionNote", rectification.getCompletionNote());
        snapshot.put("verifiedBy", rectification.getVerifiedBy());
        snapshot.put("verifiedAt", dateTime(rectification.getVerifiedAt()));
        snapshot.put("status", rectification.getStatus());
        return toJson(snapshot);
    }

    // ------------------------------------------------------------ 拷贝

    static DormInspectionPlan copyPlan(DormInspectionPlan source) {
        DormInspectionPlan copy = new DormInspectionPlan();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setPlanNo(source.getPlanNo());
        copy.setPlanName(source.getPlanName());
        copy.setInspectionScope(source.getInspectionScope());
        copy.setBuildingId(source.getBuildingId());
        copy.setFloorId(source.getFloorId());
        copy.setRoomId(source.getRoomId());
        copy.setInspectionType(source.getInspectionType());
        copy.setFrequencyType(source.getFrequencyType());
        copy.setPlannedStartDate(source.getPlannedStartDate());
        copy.setPlannedEndDate(source.getPlannedEndDate());
        copy.setResponsibleEmployeeId(source.getResponsibleEmployeeId());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormInspectionItem copyItem(DormInspectionItem source) {
        DormInspectionItem copy = new DormInspectionItem();
        copy.setId(source.getId());
        copy.setPlanId(source.getPlanId());
        copy.setItemCode(source.getItemCode());
        copy.setItemName(source.getItemName());
        copy.setItemCategory(source.getItemCategory());
        copy.setCheckDescription(source.getCheckDescription());
        copy.setScoringEnabled(source.getScoringEnabled());
        copy.setMaxScore(source.getMaxScore());
        copy.setRequiredFlag(source.getRequiredFlag());
        copy.setSortOrder(source.getSortOrder());
        copy.setStatus(source.getStatus());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormInspection copyInspection(DormInspection source) {
        DormInspection copy = new DormInspection();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setInspectionNo(source.getInspectionNo());
        copy.setPlanId(source.getPlanId());
        copy.setBuildingId(source.getBuildingId());
        copy.setFloorId(source.getFloorId());
        copy.setRoomId(source.getRoomId());
        copy.setInspectionType(source.getInspectionType());
        copy.setInspectionAt(source.getInspectionAt());
        copy.setInspectorEmployeeId(source.getInspectorEmployeeId());
        copy.setInspectedEmployeeId(source.getInspectedEmployeeId());
        copy.setTotalScore(source.getTotalScore());
        copy.setInspectionResult(source.getInspectionResult());
        copy.setOverallRemark(source.getOverallRemark());
        copy.setVerifiedBy(source.getVerifiedBy());
        copy.setVerifiedAt(source.getVerifiedAt());
        copy.setStatus(source.getStatus());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormInspectionResult copyResult(DormInspectionResult source) {
        DormInspectionResult copy = new DormInspectionResult();
        copy.setId(source.getId());
        copy.setInspectionId(source.getInspectionId());
        copy.setInspectionItemId(source.getInspectionItemId());
        copy.setItemNameSnapshot(source.getItemNameSnapshot());
        copy.setResultValue(source.getResultValue());
        copy.setScore(source.getScore());
        copy.setFindingDescription(source.getFindingDescription());
        copy.setRectificationRequired(source.getRectificationRequired());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }

    static DormRectification copyRectification(DormRectification source) {
        DormRectification copy = new DormRectification();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setRectificationNo(source.getRectificationNo());
        copy.setInspectionId(source.getInspectionId());
        copy.setInspectionResultId(source.getInspectionResultId());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomId(source.getRoomId());
        copy.setIssueDescription(source.getIssueDescription());
        copy.setCorrectiveAction(source.getCorrectiveAction());
        copy.setResponsibleEmployeeId(source.getResponsibleEmployeeId());
        copy.setDueDate(source.getDueDate());
        copy.setCompletedAt(source.getCompletedAt());
        copy.setCompletionNote(source.getCompletionNote());
        copy.setVerifiedBy(source.getVerifiedBy());
        copy.setVerifiedAt(source.getVerifiedAt());
        copy.setStatus(source.getStatus());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }
}
