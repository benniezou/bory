package com.bory.gad.dorm.residence.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.domain.DormCheckinHandover;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormCheckoutItem;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.domain.DormTransfer;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 住宿业务公共支撑：枚举归一、校验、JSON 校验、快照装配、按主键升序加锁。
 */
final class DormResidenceSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private DormResidenceSupport() {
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
        return ValueFormats.dateTime(value);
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
            return DormResidenceConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, DormResidenceConstants.MAX_PAGE_SIZE);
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
        String trimmed = ValueFormats.trimToNull(rawReason, DormResidenceConstants.REASON_MAX_LEN, "原因");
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

    static Integer flag(Integer value, Integer defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value == DormResidenceConstants.FLAG_NO || value == DormResidenceConstants.FLAG_YES) {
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

    static String normalizeJsonOrNull(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > DormBaseConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + DormBaseConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        try {
            var node = MAPPER.readTree(trimmed);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
        return trimmed;
    }

    // ------------------------------------------------------------ 快照

    static String applicationSnapshot(DormApplication application) {
        return applicationSnapshot(application, application == null ? null : application.getStatus());
    }

    static String applicationSnapshot(DormApplication application, String statusOverride) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", application.getCompanyId());
        snapshot.put("applicationNo", application.getApplicationNo());
        snapshot.put("employeeId", application.getEmployeeId());
        snapshot.put("employeeName", application.getEmployeeName());
        snapshot.put("departmentId", application.getDepartmentId());
        snapshot.put("departmentName", application.getDepartmentName());
        snapshot.put("employeeType", application.getEmployeeType());
        snapshot.put("gender", application.getGender());
        snapshot.put("applicationType", application.getApplicationType());
        snapshot.put("requestedBuildingId", application.getRequestedBuildingId());
        snapshot.put("requestedRoomTypeId", application.getRequestedRoomTypeId());
        snapshot.put("requestedCheckinDate", date(application.getRequestedCheckinDate()));
        snapshot.put("requestedCheckoutDate", date(application.getRequestedCheckoutDate()));
        snapshot.put("applicationReason", application.getApplicationReason());
        snapshot.put("emergencyContact", application.getEmergencyContact());
        snapshot.put("emergencyMobile", application.getEmergencyMobile());
        snapshot.put("status", statusOverride);
        snapshot.put("submittedAt", dateTime(application.getSubmittedAt()));
        snapshot.put("confirmedBy", application.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(application.getConfirmedAt()));
        snapshot.put("confirmResult", application.getConfirmResult());
        snapshot.put("confirmComment", application.getConfirmComment());
        return toJson(snapshot);
    }

    static String applicationReviewSnapshot(DormApplicationReview review) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", review.getCompanyId());
        snapshot.put("applicationId", review.getApplicationId());
        snapshot.put("reviewResult", review.getReviewResult());
        snapshot.put("reviewerId", review.getReviewerId());
        snapshot.put("reviewComment", review.getReviewComment());
        snapshot.put("reviewedAt", dateTime(review.getReviewedAt()));
        return toJson(snapshot);
    }

    static String allocationSnapshot(DormAllocation allocation) {
        return allocationSnapshot(allocation, allocation == null ? null : allocation.getStatus());
    }

    static String allocationSnapshot(DormAllocation allocation, String statusOverride) {
        return allocationSnapshot(allocation, statusOverride, null, null, null);
    }

    static String allocationSnapshot(DormAllocation allocation, String statusOverride,
                                     Long buildingIdOverride, Long roomIdOverride, Long bedIdOverride) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", allocation.getCompanyId());
        snapshot.put("allocationNo", allocation.getAllocationNo());
        snapshot.put("applicationId", allocation.getApplicationId());
        snapshot.put("employeeId", allocation.getEmployeeId());
        snapshot.put("employeeName", allocation.getEmployeeName());
        snapshot.put("departmentId", allocation.getDepartmentId());
        snapshot.put("buildingId", buildingIdOverride != null ? buildingIdOverride : allocation.getBuildingId());
        snapshot.put("roomId", roomIdOverride != null ? roomIdOverride : allocation.getRoomId());
        snapshot.put("bedId", bedIdOverride != null ? bedIdOverride : allocation.getBedId());
        snapshot.put("plannedCheckinDate", date(allocation.getPlannedCheckinDate()));
        snapshot.put("plannedCheckoutDate", date(allocation.getPlannedCheckoutDate()));
        snapshot.put("actualCheckinAt", dateTime(allocation.getActualCheckinAt()));
        snapshot.put("actualCheckoutAt", dateTime(allocation.getActualCheckoutAt()));
        snapshot.put("allocationType", allocation.getAllocationType());
        snapshot.put("rentAmount", decimal(allocation.getRentAmount()));
        snapshot.put("serviceFeeAmount", decimal(allocation.getServiceFeeAmount()));
        snapshot.put("currencyCode", allocation.getCurrencyCode());
        snapshot.put("status", statusOverride);
        snapshot.put("allocatedBy", allocation.getAllocatedBy());
        snapshot.put("allocatedAt", dateTime(allocation.getAllocatedAt()));
        snapshot.put("confirmedBy", allocation.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(allocation.getConfirmedAt()));
        snapshot.put("remark", allocation.getRemark());
        return toJson(snapshot);
    }

    static String residentHistorySnapshot(DormResidentHistory history) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", history.getCompanyId());
        snapshot.put("allocationId", history.getAllocationId());
        snapshot.put("employeeId", history.getEmployeeId());
        snapshot.put("buildingId", history.getBuildingId());
        snapshot.put("roomId", history.getRoomId());
        snapshot.put("bedId", history.getBedId());
        snapshot.put("relationType", history.getRelationType());
        snapshot.put("effectiveFrom", dateTime(history.getEffectiveFrom()));
        snapshot.put("effectiveTo", dateTime(history.getEffectiveTo()));
        snapshot.put("changeReason", history.getChangeReason());
        snapshot.put("operatorId", history.getOperatorId());
        snapshot.put("operatedAt", dateTime(history.getOperatedAt()));
        return toJson(snapshot);
    }

    static String handoverSnapshot(DormCheckinHandover handover) {
        return handoverSnapshot(handover, handover == null ? null : handover.getEmployeeConfirmed(),
                handover == null ? null : handover.getEmployeeConfirmedAt(),
                handover == null ? null : handover.getReceivedBy());
    }

    static String handoverSnapshot(DormCheckinHandover handover, Integer employeeConfirmedOverride,
                                   LocalDateTime employeeConfirmedAtOverride, Long receivedByOverride) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", handover.getCompanyId());
        snapshot.put("handoverNo", handover.getHandoverNo());
        snapshot.put("allocationId", handover.getAllocationId());
        snapshot.put("employeeId", handover.getEmployeeId());
        snapshot.put("handoverAt", dateTime(handover.getHandoverAt()));
        snapshot.put("keyCount", handover.getKeyCount());
        snapshot.put("cardCount", handover.getCardCount());
        snapshot.put("facilitySnapshot", handover.getFacilitySnapshot());
        snapshot.put("roomCondition", handover.getRoomCondition());
        snapshot.put("employeeConfirmed", employeeConfirmedOverride);
        snapshot.put("employeeConfirmedAt", dateTime(employeeConfirmedAtOverride));
        snapshot.put("handedOverBy", handover.getHandedOverBy());
        snapshot.put("receivedBy", receivedByOverride);
        snapshot.put("remark", handover.getRemark());
        return toJson(snapshot);
    }

    static String transferSnapshot(DormTransfer transfer) {
        return transferSnapshot(transfer, transfer == null ? null : transfer.getStatus(), null, null);
    }

    static String transferSnapshot(DormTransfer transfer, String statusOverride, String confirmResultOverride,
                                   LocalDateTime completedAtOverride) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", transfer.getCompanyId());
        snapshot.put("transferNo", transfer.getTransferNo());
        snapshot.put("allocationId", transfer.getAllocationId());
        snapshot.put("employeeId", transfer.getEmployeeId());
        snapshot.put("sourceBuildingId", transfer.getSourceBuildingId());
        snapshot.put("sourceRoomId", transfer.getSourceRoomId());
        snapshot.put("sourceBedId", transfer.getSourceBedId());
        snapshot.put("targetBuildingId", transfer.getTargetBuildingId());
        snapshot.put("targetRoomId", transfer.getTargetRoomId());
        snapshot.put("targetBedId", transfer.getTargetBedId());
        snapshot.put("plannedTransferAt", dateTime(transfer.getPlannedTransferAt()));
        snapshot.put("transferReason", transfer.getTransferReason());
        snapshot.put("status", statusOverride);
        snapshot.put("confirmedBy", transfer.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(transfer.getConfirmedAt()));
        snapshot.put("confirmResult", confirmResultOverride != null ? confirmResultOverride : transfer.getConfirmResult());
        snapshot.put("confirmComment", transfer.getConfirmComment());
        snapshot.put("completedAt", dateTime(completedAtOverride != null ? completedAtOverride : transfer.getCompletedAt()));
        return toJson(snapshot);
    }

    static String checkoutSnapshot(DormCheckoutApplication checkout) {
        return checkoutSnapshot(checkout, checkout == null ? null : checkout.getStatus(), null);
    }

    static String checkoutSnapshot(DormCheckoutApplication checkout, String statusOverride,
                                   LocalDateTime actualCheckoutAtOverride) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", checkout.getCompanyId());
        snapshot.put("checkoutNo", checkout.getCheckoutNo());
        snapshot.put("allocationId", checkout.getAllocationId());
        snapshot.put("employeeId", checkout.getEmployeeId());
        snapshot.put("plannedCheckoutAt", dateTime(checkout.getPlannedCheckoutAt()));
        snapshot.put("checkoutReason", checkout.getCheckoutReason());
        snapshot.put("keyReturned", checkout.getKeyReturned());
        snapshot.put("cardReturned", checkout.getCardReturned());
        snapshot.put("belongingsRemoved", checkout.getBelongingsRemoved());
        snapshot.put("roomInspectionStatus", checkout.getRoomInspectionStatus());
        snapshot.put("damageDescription", checkout.getDamageDescription());
        snapshot.put("deductionAmount", decimal(checkout.getDeductionAmount()));
        snapshot.put("status", statusOverride);
        snapshot.put("confirmedBy", checkout.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(checkout.getConfirmedAt()));
        snapshot.put("confirmComment", checkout.getConfirmComment());
        snapshot.put("actualCheckoutAt", dateTime(actualCheckoutAtOverride != null
                ? actualCheckoutAtOverride : checkout.getActualCheckoutAt()));
        return toJson(snapshot);
    }

    static String checkoutItemSnapshot(DormCheckoutItem item) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("checkoutApplicationId", item.getCheckoutApplicationId());
        snapshot.put("itemType", item.getItemType());
        snapshot.put("itemName", item.getItemName());
        snapshot.put("expectedQuantity", decimal(item.getExpectedQuantity()));
        snapshot.put("actualQuantity", decimal(item.getActualQuantity()));
        snapshot.put("itemCondition", item.getItemCondition());
        snapshot.put("deductionAmount", decimal(item.getDeductionAmount()));
        snapshot.put("inspectionNote", item.getInspectionNote());
        snapshot.put("checkedBy", item.getCheckedBy());
        snapshot.put("checkedAt", dateTime(item.getCheckedAt()));
        return toJson(snapshot);
    }

    static DormCheckoutItem copyCheckoutItem(DormCheckoutItem source) {
        DormCheckoutItem copy = new DormCheckoutItem();
        copy.setId(source.getId());
        copy.setCheckoutApplicationId(source.getCheckoutApplicationId());
        copy.setItemType(source.getItemType());
        copy.setItemName(source.getItemName());
        copy.setExpectedQuantity(source.getExpectedQuantity());
        copy.setActualQuantity(source.getActualQuantity());
        copy.setItemCondition(source.getItemCondition());
        copy.setDeductionAmount(source.getDeductionAmount());
        copy.setInspectionNote(source.getInspectionNote());
        copy.setCheckedBy(source.getCheckedBy());
        copy.setCheckedAt(source.getCheckedAt());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }

    static DormTransfer copyTransfer(DormTransfer source) {
        DormTransfer copy = new DormTransfer();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setTransferNo(source.getTransferNo());
        copy.setAllocationId(source.getAllocationId());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setSourceBuildingId(source.getSourceBuildingId());
        copy.setSourceRoomId(source.getSourceRoomId());
        copy.setSourceBedId(source.getSourceBedId());
        copy.setTargetBuildingId(source.getTargetBuildingId());
        copy.setTargetRoomId(source.getTargetRoomId());
        copy.setTargetBedId(source.getTargetBedId());
        copy.setPlannedTransferAt(source.getPlannedTransferAt());
        copy.setTransferReason(source.getTransferReason());
        copy.setStatus(source.getStatus());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setConfirmResult(source.getConfirmResult());
        copy.setConfirmComment(source.getConfirmComment());
        copy.setCompletedAt(source.getCompletedAt());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormCheckoutApplication copyCheckout(DormCheckoutApplication source) {
        DormCheckoutApplication copy = new DormCheckoutApplication();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCheckoutNo(source.getCheckoutNo());
        copy.setAllocationId(source.getAllocationId());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setPlannedCheckoutAt(source.getPlannedCheckoutAt());
        copy.setCheckoutReason(source.getCheckoutReason());
        copy.setKeyReturned(source.getKeyReturned());
        copy.setCardReturned(source.getCardReturned());
        copy.setBelongingsRemoved(source.getBelongingsRemoved());
        copy.setRoomInspectionStatus(source.getRoomInspectionStatus());
        copy.setDamageDescription(source.getDamageDescription());
        copy.setDeductionAmount(source.getDeductionAmount());
        copy.setStatus(source.getStatus());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setConfirmComment(source.getConfirmComment());
        copy.setActualCheckoutAt(source.getActualCheckoutAt());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static void assertGenderCompatible(String employeeGender, String roomGenderPolicy) {
        if (!DormBaseConstants.GENDER_MALE.equals(roomGenderPolicy)
                && !DormBaseConstants.GENDER_FEMALE.equals(roomGenderPolicy)) {
            return;
        }
        if (employeeGender == null) {
            return;
        }
        if (!roomGenderPolicy.equals(employeeGender)) {
            throw new ServiceException("员工性别与目标房间性别策略不一致");
        }
    }

    static String checkoutItemsSnapshot(List<DormCheckoutItem> items) {
        List<Object> rows = new ArrayList<>();
        if (items != null) {
            for (DormCheckoutItem item : items) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("itemType", item.getItemType());
                row.put("itemName", item.getItemName());
                row.put("expectedQuantity", decimal(item.getExpectedQuantity()));
                row.put("actualQuantity", decimal(item.getActualQuantity()));
                row.put("itemCondition", item.getItemCondition());
                row.put("deductionAmount", decimal(item.getDeductionAmount()));
                row.put("inspectionNote", item.getInspectionNote());
                rows.add(row);
            }
        }
        return toJson(rows);
    }

    static String bedSnapshot(DormBed bed) {
        return bedSnapshot(bed, bed == null ? null : bed.getStatus());
    }

    static String bedSnapshot(DormBed bed, String statusOverride) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", bed.getCompanyId());
        snapshot.put("buildingId", bed.getBuildingId());
        snapshot.put("roomId", bed.getRoomId());
        snapshot.put("bedCode", bed.getBedCode());
        snapshot.put("bedName", bed.getBedName());
        snapshot.put("bedSequence", bed.getBedSequence());
        snapshot.put("monthlyRent", decimal(bed.getMonthlyRent()));
        snapshot.put("monthlyServiceFee", decimal(bed.getMonthlyServiceFee()));
        snapshot.put("status", statusOverride);
        snapshot.put("remark", bed.getRemark());
        return toJson(snapshot);
    }

    static String roomSnapshot(DormRoom room) {
        return roomSnapshot(room, room == null ? null : room.getCurrentOccupancy(),
                room == null ? null : room.getStatus());
    }

    static String roomSnapshot(DormRoom room, Integer occupancyOverride, String statusOverride) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", room.getCompanyId());
        snapshot.put("buildingId", room.getBuildingId());
        snapshot.put("floorId", room.getFloorId());
        snapshot.put("roomCode", room.getRoomCode());
        snapshot.put("roomName", room.getRoomName());
        snapshot.put("roomTypeId", room.getRoomTypeId());
        snapshot.put("locationId", room.getLocationId());
        snapshot.put("genderPolicy", room.getGenderPolicy());
        snapshot.put("capacity", room.getCapacity());
        snapshot.put("currentOccupancy", occupancyOverride);
        snapshot.put("roomArea", decimal(room.getRoomArea()));
        snapshot.put("monthlyRent", decimal(room.getMonthlyRent()));
        snapshot.put("monthlyServiceFee", decimal(room.getMonthlyServiceFee()));
        snapshot.put("facilities", room.getFacilities());
        snapshot.put("managerEmployeeId", room.getManagerEmployeeId());
        snapshot.put("status", statusOverride);
        snapshot.put("remark", room.getRemark());
        return toJson(snapshot);
    }

    // ------------------------------------------------------------ 加锁（房间、床位均按主键升序）

    static DormRoom lockRoom(DormRoomMapper roomMapper, Long companyId, Long roomId) {
        DormRoom room = roomMapper.lockById(roomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("房间不存在或无权访问");
        }
        return room;
    }

    static Map<Long, DormRoom> lockRooms(DormRoomMapper roomMapper, Long companyId, Collection<Long> roomIds) {
        Map<Long, DormRoom> locked = new LinkedHashMap<>();
        for (Long roomId : distinctSorted(roomIds)) {
            locked.put(roomId, lockRoom(roomMapper, companyId, roomId));
        }
        return locked;
    }

    static DormBed lockBed(DormBedMapper bedMapper, Long companyId, Long bedId) {
        DormBed bed = bedMapper.lockById(bedId);
        if (bed == null || !companyId.equals(bed.getCompanyId())) {
            throw new ServiceException("床位不存在或无权访问");
        }
        return bed;
    }

    static Map<Long, DormBed> lockBeds(DormBedMapper bedMapper, Long companyId, Collection<Long> bedIds) {
        Map<Long, DormBed> locked = new LinkedHashMap<>();
        for (Long bedId : distinctSorted(bedIds)) {
            locked.put(bedId, lockBed(bedMapper, companyId, bedId));
        }
        return locked;
    }

    static List<Long> distinctSorted(Collection<Long> ids) {
        TreeSet<Long> sorted = new TreeSet<>();
        if (ids != null) {
            for (Long id : ids) {
                if (id != null) {
                    sorted.add(id);
                }
            }
        }
        return new ArrayList<>(sorted);
    }

    // ------------------------------------------------------------ 房间容量/状态

    static boolean isRoomBlockedStatus(String status) {
        return DormBaseConstants.ROOM_STATUS_MAINTENANCE.equals(status)
                || DormBaseConstants.ROOM_STATUS_SUSPENDED.equals(status)
                || DormBaseConstants.ROOM_STATUS_CLOSED.equals(status);
    }

    static String resolveRoomStatusAfterOccupancy(String currentStatus, int newOccupancy, int capacity) {
        if (isRoomBlockedStatus(currentStatus)) {
            return currentStatus;
        }
        return newOccupancy >= capacity
                ? DormBaseConstants.ROOM_STATUS_FULL
                : DormBaseConstants.ROOM_STATUS_AVAILABLE;
    }

    // ------------------------------------------------------------ 退宿闭环守卫（07.6）

    static void assertCheckoutClosable(DormCheckoutApplication checkout) {
        if (!DormResidenceConstants.FLAG_YES.equals(checkout.getKeyReturned())) {
            throw new ServiceException("退宿尚未归还钥匙，不能完成退宿");
        }
        if (!DormResidenceConstants.FLAG_YES.equals(checkout.getCardReturned())) {
            throw new ServiceException("退宿尚未归还门禁卡，不能完成退宿");
        }
        if (!DormResidenceConstants.FLAG_YES.equals(checkout.getBelongingsRemoved())) {
            throw new ServiceException("退宿尚未清空个人物品，不能完成退宿");
        }
        String inspection = checkout.getRoomInspectionStatus();
        if (!DormResidenceConstants.INSPECTION_PASSED.equals(inspection)
                && !DormResidenceConstants.INSPECTION_WAIVED.equals(inspection)) {
            throw new ServiceException("房间检查状态为 " + inspection + "，不能完成退宿");
        }
    }
}
