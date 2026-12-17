package com.bory.gad.meeting.room.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 会议室档案与配置公共支撑：枚举归一、标志位校验、JSON 校验序列化、快照装配与格式输出。
 */
final class MeetingRoomSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private MeetingRoomSupport() {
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

    static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        if (StringUtils.hasText(second)) {
            return second.trim();
        }
        return null;
    }

    static String date(LocalDate value) {
        return value == null ? null : DATE.format(value);
    }

    static String time(LocalTime value) {
        return value == null ? null : TIME.format(value);
    }

    static String dateTime(LocalDateTime value) {
        return ValueFormats.dateTime(value);
    }

    static String decimal(BigDecimal value) {
        return ValueFormats.decimal(value);
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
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

    static String normalizeScopeType(String value, Long companyId) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return companyId == null ? MeetingRoomConstants.SCOPE_GROUP : MeetingRoomConstants.SCOPE_COMPANY;
        }
        if (!MeetingRoomConstants.SCOPE_TYPES.contains(normalized)) {
            throw new ServiceException("分类归属范围不正确：" + normalized);
        }
        return normalized;
    }

    static int flag(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(label + "只能为 0 或 1");
        }
        return value;
    }

    static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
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
        try {
            var node = MAPPER.readTree(trimmed);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
            return trimmed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    // ------------------------------------------------------------ 会议室快照

    static MeetingRoom copyRoom(MeetingRoom source) {
        MeetingRoom copy = new MeetingRoom();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setRoomCode(source.getRoomCode());
        copy.setRoomName(source.getRoomName());
        copy.setRoomType(source.getRoomType());
        copy.setLocationId(source.getLocationId());
        copy.setBuildingName(source.getBuildingName());
        copy.setFloorName(source.getFloorName());
        copy.setRoomArea(source.getRoomArea());
        copy.setCapacity(source.getCapacity());
        copy.setMaxCapacity(source.getMaxCapacity());
        copy.setLayoutType(source.getLayoutType());
        copy.setOpenStatus(source.getOpenStatus());
        copy.setRoomStatus(source.getRoomStatus());
        copy.setManagerDeptId(source.getManagerDeptId());
        copy.setManagerEmployeeId(source.getManagerEmployeeId());
        copy.setDescription(source.getDescription());
        copy.setVersionNo(source.getVersionNo());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedBy(source.getUpdatedBy());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static String roomSnapshot(MeetingRoom room) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", room.getCompanyId());
        snapshot.put("roomCode", room.getRoomCode());
        snapshot.put("roomName", room.getRoomName());
        snapshot.put("roomType", room.getRoomType());
        snapshot.put("locationId", room.getLocationId());
        snapshot.put("buildingName", room.getBuildingName());
        snapshot.put("floorName", room.getFloorName());
        snapshot.put("roomArea", decimal(room.getRoomArea()));
        snapshot.put("capacity", room.getCapacity());
        snapshot.put("maxCapacity", room.getMaxCapacity());
        snapshot.put("layoutType", room.getLayoutType());
        snapshot.put("openStatus", room.getOpenStatus());
        snapshot.put("roomStatus", room.getRoomStatus());
        snapshot.put("managerDeptId", room.getManagerDeptId());
        snapshot.put("managerEmployeeId", room.getManagerEmployeeId());
        snapshot.put("description", room.getDescription());
        snapshot.put("versionNo", room.getVersionNo());
        return toJson(snapshot);
    }
}
