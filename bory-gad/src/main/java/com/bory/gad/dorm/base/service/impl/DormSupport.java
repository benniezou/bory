package com.bory.gad.dorm.base.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.domain.DormType;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 宿舍基础档案公共支撑：枚举归一、字段校验、JSON 校验与快照装配。
 */
final class DormSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private DormSupport() {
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

    static long pageNum(long pageNum) {
        return pageNum <= 0L ? 1L : pageNum;
    }

    static long pageSize(long pageSize) {
        if (pageSize <= 0L) {
            return DormBaseConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, DormBaseConstants.MAX_PAGE_SIZE);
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
        String trimmed = ValueFormats.trimToNull(rawReason, DormBaseConstants.CHANGE_REASON_MAX_LEN, "变更原因");
        return trimmed == null ? defaultReason : trimmed;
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

    // ------------------------------------------------------------ JSON

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    private static void assertJsonText(String text, String fieldName) {
        try {
            var node = MAPPER.readTree(text);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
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
        assertJsonText(trimmed, fieldName);
        return trimmed;
    }

    static String requireJsonText(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        if (trimmed.length() > DormBaseConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + DormBaseConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        assertJsonText(trimmed, fieldName);
        return trimmed;
    }

    static String optionalJsonText(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > DormBaseConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + DormBaseConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        assertJsonText(trimmed, fieldName);
        return trimmed;
    }

    // ------------------------------------------------------------ 快照

    static String typeSnapshot(DormType type) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", type.getCompanyId());
        snapshot.put("typeCode", type.getTypeCode());
        snapshot.put("typeName", type.getTypeName());
        snapshot.put("typeDescription", type.getTypeDescription());
        snapshot.put("genderPolicy", type.getGenderPolicy());
        snapshot.put("defaultCapacity", type.getDefaultCapacity());
        snapshot.put("applicableEmployeeType", type.getApplicableEmployeeType());
        snapshot.put("status", type.getStatus());
        snapshot.put("sortOrder", type.getSortOrder());
        return toJson(snapshot);
    }

    static String buildingSnapshot(DormBuilding building) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", building.getCompanyId());
        snapshot.put("buildingCode", building.getBuildingCode());
        snapshot.put("buildingName", building.getBuildingName());
        snapshot.put("buildingType", building.getBuildingType());
        snapshot.put("locationId", building.getLocationId());
        snapshot.put("addressSnapshot", building.getAddressSnapshot());
        snapshot.put("floorCount", building.getFloorCount());
        snapshot.put("roomCount", building.getRoomCount());
        snapshot.put("bedCount", building.getBedCount());
        snapshot.put("managerEmployeeId", building.getManagerEmployeeId());
        snapshot.put("contactMobile", building.getContactMobile());
        snapshot.put("openingDate", date(building.getOpeningDate()));
        snapshot.put("closingDate", date(building.getClosingDate()));
        snapshot.put("status", building.getStatus());
        snapshot.put("remark", building.getRemark());
        return toJson(snapshot);
    }

    static String floorSnapshot(DormFloor floor) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("buildingId", floor.getBuildingId());
        snapshot.put("floorCode", floor.getFloorCode());
        snapshot.put("floorName", floor.getFloorName());
        snapshot.put("floorNumber", floor.getFloorNumber());
        snapshot.put("roomCount", floor.getRoomCount());
        snapshot.put("status", floor.getStatus());
        snapshot.put("remark", floor.getRemark());
        return toJson(snapshot);
    }

    static String roomSnapshot(DormRoom room) {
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
        snapshot.put("currentOccupancy", room.getCurrentOccupancy());
        snapshot.put("roomArea", decimal(room.getRoomArea()));
        snapshot.put("monthlyRent", decimal(room.getMonthlyRent()));
        snapshot.put("monthlyServiceFee", decimal(room.getMonthlyServiceFee()));
        snapshot.put("facilities", room.getFacilities());
        snapshot.put("managerEmployeeId", room.getManagerEmployeeId());
        snapshot.put("status", room.getStatus());
        snapshot.put("remark", room.getRemark());
        return toJson(snapshot);
    }

    static String bedSnapshot(DormBed bed) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", bed.getCompanyId());
        snapshot.put("buildingId", bed.getBuildingId());
        snapshot.put("roomId", bed.getRoomId());
        snapshot.put("bedCode", bed.getBedCode());
        snapshot.put("bedName", bed.getBedName());
        snapshot.put("bedSequence", bed.getBedSequence());
        snapshot.put("monthlyRent", decimal(bed.getMonthlyRent()));
        snapshot.put("monthlyServiceFee", decimal(bed.getMonthlyServiceFee()));
        snapshot.put("status", bed.getStatus());
        snapshot.put("remark", bed.getRemark());
        return toJson(snapshot);
    }

    static String facilitySnapshot(DormFacility facility) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", facility.getCompanyId());
        snapshot.put("facilityCode", facility.getFacilityCode());
        snapshot.put("facilityName", facility.getFacilityName());
        snapshot.put("facilityType", facility.getFacilityType());
        snapshot.put("buildingId", facility.getBuildingId());
        snapshot.put("roomId", facility.getRoomId());
        snapshot.put("locationId", facility.getLocationId());
        snapshot.put("resourceId", facility.getResourceId());
        snapshot.put("assetId", facility.getAssetId());
        snapshot.put("quantity", decimal(facility.getQuantity()));
        snapshot.put("purchaseDate", date(facility.getPurchaseDate()));
        snapshot.put("warrantyExpiry", date(facility.getWarrantyExpiry()));
        snapshot.put("facilityStatus", facility.getFacilityStatus());
        snapshot.put("remark", facility.getRemark());
        return toJson(snapshot);
    }

    // ------------------------------------------------------------ 副本（构建更新后的快照而保留原对象用于 CAS 条件）

    static DormBuilding copyBuilding(DormBuilding source) {
        DormBuilding copy = new DormBuilding();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setBuildingCode(source.getBuildingCode());
        copy.setBuildingName(source.getBuildingName());
        copy.setBuildingType(source.getBuildingType());
        copy.setLocationId(source.getLocationId());
        copy.setAddressSnapshot(source.getAddressSnapshot());
        copy.setFloorCount(source.getFloorCount());
        copy.setRoomCount(source.getRoomCount());
        copy.setBedCount(source.getBedCount());
        copy.setManagerEmployeeId(source.getManagerEmployeeId());
        copy.setContactMobile(source.getContactMobile());
        copy.setOpeningDate(source.getOpeningDate());
        copy.setClosingDate(source.getClosingDate());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormFloor copyFloor(DormFloor source) {
        DormFloor copy = new DormFloor();
        copy.setId(source.getId());
        copy.setBuildingId(source.getBuildingId());
        copy.setFloorCode(source.getFloorCode());
        copy.setFloorName(source.getFloorName());
        copy.setFloorNumber(source.getFloorNumber());
        copy.setRoomCount(source.getRoomCount());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormRoom copyRoom(DormRoom source) {
        DormRoom copy = new DormRoom();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setBuildingId(source.getBuildingId());
        copy.setFloorId(source.getFloorId());
        copy.setRoomCode(source.getRoomCode());
        copy.setRoomName(source.getRoomName());
        copy.setRoomTypeId(source.getRoomTypeId());
        copy.setLocationId(source.getLocationId());
        copy.setGenderPolicy(source.getGenderPolicy());
        copy.setCapacity(source.getCapacity());
        copy.setCurrentOccupancy(source.getCurrentOccupancy());
        copy.setRoomArea(source.getRoomArea());
        copy.setMonthlyRent(source.getMonthlyRent());
        copy.setMonthlyServiceFee(source.getMonthlyServiceFee());
        copy.setFacilities(source.getFacilities());
        copy.setManagerEmployeeId(source.getManagerEmployeeId());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormBed copyBed(DormBed source) {
        DormBed copy = new DormBed();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomId(source.getRoomId());
        copy.setBedCode(source.getBedCode());
        copy.setBedName(source.getBedName());
        copy.setBedSequence(source.getBedSequence());
        copy.setMonthlyRent(source.getMonthlyRent());
        copy.setMonthlyServiceFee(source.getMonthlyServiceFee());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormFacility copyFacility(DormFacility source) {
        DormFacility copy = new DormFacility();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setFacilityCode(source.getFacilityCode());
        copy.setFacilityName(source.getFacilityName());
        copy.setFacilityType(source.getFacilityType());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomId(source.getRoomId());
        copy.setLocationId(source.getLocationId());
        copy.setResourceId(source.getResourceId());
        copy.setAssetId(source.getAssetId());
        copy.setQuantity(source.getQuantity());
        copy.setPurchaseDate(source.getPurchaseDate());
        copy.setWarrantyExpiry(source.getWarrantyExpiry());
        copy.setFacilityStatus(source.getFacilityStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }
}
