package com.bory.gad.canteen.base.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenArea;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 员工餐厅基础档案公共支撑：枚举归一、字段校验、JSON 校验与快照装配。
 */
final class CanteenSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private CanteenSupport() {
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

    static String time(LocalTime value) {
        return value == null ? null : TIME.format(value);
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
            return CanteenBaseConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, CanteenBaseConstants.MAX_PAGE_SIZE);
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
        String trimmed = ValueFormats.trimToNull(rawReason, CanteenBaseConstants.REASON_MAX_LEN, "变更原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static BigDecimal optionalNotNegative(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        return ValueFormats.requireNotNegative(value, label);
    }

    static Integer optionalIntegerNotNegative(Integer value, String label) {
        if (value == null) {
            return null;
        }
        if (value < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value;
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
        if (trimmed.length() > CanteenBaseConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + CanteenBaseConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        assertJsonText(trimmed, fieldName);
        return trimmed;
    }

    static String requireJsonText(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        if (trimmed.length() > CanteenBaseConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + CanteenBaseConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        assertJsonText(trimmed, fieldName);
        return trimmed;
    }

    static String optionalJsonText(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > CanteenBaseConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + CanteenBaseConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        assertJsonText(trimmed, fieldName);
        return trimmed;
    }

    // ------------------------------------------------------------ 快照

    static String canteenSnapshot(Canteen canteen) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", canteen.getCompanyId());
        snapshot.put("canteenCode", canteen.getCanteenCode());
        snapshot.put("canteenName", canteen.getCanteenName());
        snapshot.put("locationId", canteen.getLocationId());
        snapshot.put("addressSnapshot", canteen.getAddressSnapshot());
        snapshot.put("contactPerson", canteen.getContactPerson());
        snapshot.put("contactMobile", canteen.getContactMobile());
        snapshot.put("capacity", canteen.getCapacity());
        snapshot.put("serviceMode", canteen.getServiceMode());
        snapshot.put("openingDate", date(canteen.getOpeningDate()));
        snapshot.put("closingDate", date(canteen.getClosingDate()));
        snapshot.put("status", canteen.getStatus());
        snapshot.put("remark", canteen.getRemark());
        return toJson(snapshot);
    }

    static String areaSnapshot(CanteenArea area) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", area.getCompanyId());
        snapshot.put("canteenId", area.getCanteenId());
        snapshot.put("areaCode", area.getAreaCode());
        snapshot.put("areaName", area.getAreaName());
        snapshot.put("areaType", area.getAreaType());
        snapshot.put("locationId", area.getLocationId());
        snapshot.put("seatingCapacity", area.getSeatingCapacity());
        snapshot.put("status", area.getStatus());
        snapshot.put("remark", area.getRemark());
        return toJson(snapshot);
    }

    static String mealPeriodSnapshot(CanteenMealPeriod period) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", period.getCompanyId());
        snapshot.put("canteenId", period.getCanteenId());
        snapshot.put("mealCode", period.getMealCode());
        snapshot.put("mealName", period.getMealName());
        snapshot.put("mealType", period.getMealType());
        snapshot.put("serviceStartTime", time(period.getServiceStartTime()));
        snapshot.put("serviceEndTime", time(period.getServiceEndTime()));
        snapshot.put("bookingRequired", period.getBookingRequired());
        snapshot.put("bookingCutoffMinutes", period.getBookingCutoffMinutes());
        snapshot.put("defaultPrice", decimal(period.getDefaultPrice()));
        snapshot.put("currencyCode", period.getCurrencyCode());
        snapshot.put("status", period.getStatus());
        snapshot.put("sortOrder", period.getSortOrder());
        return toJson(snapshot);
    }

    static String dishCategorySnapshot(CanteenDishCategory category) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", category.getCompanyId());
        snapshot.put("categoryCode", category.getCategoryCode());
        snapshot.put("categoryName", category.getCategoryName());
        snapshot.put("parentId", category.getParentId());
        snapshot.put("categoryPath", category.getCategoryPath());
        snapshot.put("sortOrder", category.getSortOrder());
        snapshot.put("status", category.getStatus());
        snapshot.put("remark", category.getRemark());
        return toJson(snapshot);
    }

    static String dishSnapshot(CanteenDish dish) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", dish.getCompanyId());
        snapshot.put("dishCode", dish.getDishCode());
        snapshot.put("dishName", dish.getDishName());
        snapshot.put("categoryId", dish.getCategoryId());
        snapshot.put("dishType", dish.getDishType());
        snapshot.put("specification", dish.getSpecification());
        snapshot.put("unitCode", dish.getUnitCode());
        snapshot.put("standardPrice", decimal(dish.getStandardPrice()));
        snapshot.put("costReference", decimal(dish.getCostReference()));
        snapshot.put("currencyCode", dish.getCurrencyCode());
        snapshot.put("allergenInfo", dish.getAllergenInfo());
        snapshot.put("nutritionInfo", dish.getNutritionInfo());
        snapshot.put("imageFileRelationId", dish.getImageFileRelationId());
        snapshot.put("status", dish.getStatus());
        snapshot.put("remark", dish.getRemark());
        return toJson(snapshot);
    }

    private static Map<String, Object> menuSnapshotMap(CanteenMenu menu) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", menu.getCompanyId());
        snapshot.put("canteenId", menu.getCanteenId());
        snapshot.put("menuCode", menu.getMenuCode());
        snapshot.put("menuName", menu.getMenuName());
        snapshot.put("menuType", menu.getMenuType());
        snapshot.put("effectiveFrom", date(menu.getEffectiveFrom()));
        snapshot.put("effectiveTo", date(menu.getEffectiveTo()));
        snapshot.put("status", menu.getStatus());
        snapshot.put("publishedBy", menu.getPublishedBy());
        snapshot.put("publishedAt", dateTime(menu.getPublishedAt()));
        snapshot.put("remark", menu.getRemark());
        return snapshot;
    }

    static String menuSnapshot(CanteenMenu menu) {
        return toJson(menuSnapshotMap(menu));
    }

    private static Map<String, Object> menuLineMap(CanteenMenuLine line) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("menuId", line.getMenuId());
        snapshot.put("canteenId", line.getCanteenId());
        snapshot.put("mealPeriodId", line.getMealPeriodId());
        snapshot.put("dishId", line.getDishId());
        snapshot.put("serviceDate", date(line.getServiceDate()));
        snapshot.put("plannedQuantity", decimal(line.getPlannedQuantity()));
        snapshot.put("salePrice", decimal(line.getSalePrice()));
        snapshot.put("currencyCode", line.getCurrencyCode());
        snapshot.put("availableQuantity", decimal(line.getAvailableQuantity()));
        snapshot.put("soldQuantity", decimal(line.getSoldQuantity()));
        snapshot.put("lineStatus", line.getLineStatus());
        snapshot.put("sortOrder", line.getSortOrder());
        snapshot.put("remark", line.getRemark());
        return snapshot;
    }

    static String menuLineSnapshot(CanteenMenuLine line) {
        return toJson(menuLineMap(line));
    }

    static String menuPublishSnapshot(CanteenMenu menu, List<CanteenMenuLine> lines) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("menu", menuSnapshotMap(menu));
        List<Map<String, Object>> lineSnapshots = new ArrayList<>();
        if (lines != null) {
            for (CanteenMenuLine line : lines) {
                lineSnapshots.add(menuLineMap(line));
            }
        }
        snapshot.put("lines", lineSnapshots);
        snapshot.put("lineCount", lineSnapshots.size());
        return toJson(snapshot);
    }

    static String servicePlanSnapshot(CanteenServicePlan plan) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", plan.getCompanyId());
        snapshot.put("canteenId", plan.getCanteenId());
        snapshot.put("planNo", plan.getPlanNo());
        snapshot.put("planName", plan.getPlanName());
        snapshot.put("serviceDate", date(plan.getServiceDate()));
        snapshot.put("mealPeriodId", plan.getMealPeriodId());
        snapshot.put("menuId", plan.getMenuId());
        snapshot.put("expectedPeople", plan.getExpectedPeople());
        snapshot.put("plannedPortions", decimal(plan.getPlannedPortions()));
        snapshot.put("actualPortions", decimal(plan.getActualPortions()));
        snapshot.put("serviceStatus", plan.getServiceStatus());
        snapshot.put("confirmedBy", plan.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(plan.getConfirmedAt()));
        snapshot.put("completedAt", dateTime(plan.getCompletedAt()));
        snapshot.put("remark", plan.getRemark());
        return toJson(snapshot);
    }

    static String eligibilityRuleSnapshot(CanteenEligibilityRule rule) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", rule.getCompanyId());
        snapshot.put("ruleCode", rule.getRuleCode());
        snapshot.put("ruleName", rule.getRuleName());
        snapshot.put("employeeType", rule.getEmployeeType());
        snapshot.put("departmentId", rule.getDepartmentId());
        snapshot.put("mealPeriodId", rule.getMealPeriodId());
        snapshot.put("canteenId", rule.getCanteenId());
        snapshot.put("dailyLimit", rule.getDailyLimit());
        snapshot.put("effectiveFrom", date(rule.getEffectiveFrom()));
        snapshot.put("effectiveTo", date(rule.getEffectiveTo()));
        snapshot.put("status", rule.getStatus());
        snapshot.put("remark", rule.getRemark());
        return toJson(snapshot);
    }

    static String employeeEligibilitySnapshot(CanteenEmployeeEligibility eligibility) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", eligibility.getCompanyId());
        snapshot.put("employeeId", eligibility.getEmployeeId());
        snapshot.put("employeeName", eligibility.getEmployeeName());
        snapshot.put("departmentId", eligibility.getDepartmentId());
        snapshot.put("departmentName", eligibility.getDepartmentName());
        snapshot.put("eligibilityRuleId", eligibility.getEligibilityRuleId());
        snapshot.put("canteenId", eligibility.getCanteenId());
        snapshot.put("mealPeriodId", eligibility.getMealPeriodId());
        snapshot.put("validFrom", date(eligibility.getValidFrom()));
        snapshot.put("validTo", date(eligibility.getValidTo()));
        snapshot.put("eligibilityStatus", eligibility.getEligibilityStatus());
        snapshot.put("sourceType", eligibility.getSourceType());
        snapshot.put("sourceReference", eligibility.getSourceReference());
        snapshot.put("confirmedBy", eligibility.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(eligibility.getConfirmedAt()));
        return toJson(snapshot);
    }

    // ------------------------------------------------------------ 副本（构建更新后的快照而保留原对象用于 CAS 条件）

    static Canteen copyCanteen(Canteen source) {
        Canteen copy = new Canteen();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCanteenCode(source.getCanteenCode());
        copy.setCanteenName(source.getCanteenName());
        copy.setLocationId(source.getLocationId());
        copy.setAddressSnapshot(source.getAddressSnapshot());
        copy.setContactPerson(source.getContactPerson());
        copy.setContactMobile(source.getContactMobile());
        copy.setCapacity(source.getCapacity());
        copy.setServiceMode(source.getServiceMode());
        copy.setOpeningDate(source.getOpeningDate());
        copy.setClosingDate(source.getClosingDate());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenArea copyArea(CanteenArea source) {
        CanteenArea copy = new CanteenArea();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCanteenId(source.getCanteenId());
        copy.setAreaCode(source.getAreaCode());
        copy.setAreaName(source.getAreaName());
        copy.setAreaType(source.getAreaType());
        copy.setLocationId(source.getLocationId());
        copy.setSeatingCapacity(source.getSeatingCapacity());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenMealPeriod copyMealPeriod(CanteenMealPeriod source) {
        CanteenMealPeriod copy = new CanteenMealPeriod();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCanteenId(source.getCanteenId());
        copy.setMealCode(source.getMealCode());
        copy.setMealName(source.getMealName());
        copy.setMealType(source.getMealType());
        copy.setServiceStartTime(source.getServiceStartTime());
        copy.setServiceEndTime(source.getServiceEndTime());
        copy.setBookingRequired(source.getBookingRequired());
        copy.setBookingCutoffMinutes(source.getBookingCutoffMinutes());
        copy.setDefaultPrice(source.getDefaultPrice());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setStatus(source.getStatus());
        copy.setSortOrder(source.getSortOrder());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenDishCategory copyDishCategory(CanteenDishCategory source) {
        CanteenDishCategory copy = new CanteenDishCategory();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCategoryCode(source.getCategoryCode());
        copy.setCategoryName(source.getCategoryName());
        copy.setParentId(source.getParentId());
        copy.setCategoryPath(source.getCategoryPath());
        copy.setSortOrder(source.getSortOrder());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenDish copyDish(CanteenDish source) {
        CanteenDish copy = new CanteenDish();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setDishCode(source.getDishCode());
        copy.setDishName(source.getDishName());
        copy.setCategoryId(source.getCategoryId());
        copy.setDishType(source.getDishType());
        copy.setSpecification(source.getSpecification());
        copy.setUnitCode(source.getUnitCode());
        copy.setStandardPrice(source.getStandardPrice());
        copy.setCostReference(source.getCostReference());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setAllergenInfo(source.getAllergenInfo());
        copy.setNutritionInfo(source.getNutritionInfo());
        copy.setImageFileRelationId(source.getImageFileRelationId());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenMenu copyMenu(CanteenMenu source) {
        CanteenMenu copy = new CanteenMenu();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCanteenId(source.getCanteenId());
        copy.setMenuCode(source.getMenuCode());
        copy.setMenuName(source.getMenuName());
        copy.setMenuType(source.getMenuType());
        copy.setEffectiveFrom(source.getEffectiveFrom());
        copy.setEffectiveTo(source.getEffectiveTo());
        copy.setStatus(source.getStatus());
        copy.setPublishedBy(source.getPublishedBy());
        copy.setPublishedAt(source.getPublishedAt());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenMenuLine copyMenuLine(CanteenMenuLine source) {
        CanteenMenuLine copy = new CanteenMenuLine();
        copy.setId(source.getId());
        copy.setMenuId(source.getMenuId());
        copy.setCanteenId(source.getCanteenId());
        copy.setMealPeriodId(source.getMealPeriodId());
        copy.setDishId(source.getDishId());
        copy.setServiceDate(source.getServiceDate());
        copy.setPlannedQuantity(source.getPlannedQuantity());
        copy.setSalePrice(source.getSalePrice());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setAvailableQuantity(source.getAvailableQuantity());
        copy.setSoldQuantity(source.getSoldQuantity());
        copy.setLineStatus(source.getLineStatus());
        copy.setSortOrder(source.getSortOrder());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenServicePlan copyServicePlan(CanteenServicePlan source) {
        CanteenServicePlan copy = new CanteenServicePlan();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCanteenId(source.getCanteenId());
        copy.setPlanNo(source.getPlanNo());
        copy.setPlanName(source.getPlanName());
        copy.setServiceDate(source.getServiceDate());
        copy.setMealPeriodId(source.getMealPeriodId());
        copy.setMenuId(source.getMenuId());
        copy.setExpectedPeople(source.getExpectedPeople());
        copy.setPlannedPortions(source.getPlannedPortions());
        copy.setActualPortions(source.getActualPortions());
        copy.setServiceStatus(source.getServiceStatus());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setCompletedAt(source.getCompletedAt());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenEligibilityRule copyEligibilityRule(CanteenEligibilityRule source) {
        CanteenEligibilityRule copy = new CanteenEligibilityRule();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setRuleCode(source.getRuleCode());
        copy.setRuleName(source.getRuleName());
        copy.setEmployeeType(source.getEmployeeType());
        copy.setDepartmentId(source.getDepartmentId());
        copy.setMealPeriodId(source.getMealPeriodId());
        copy.setCanteenId(source.getCanteenId());
        copy.setDailyLimit(source.getDailyLimit());
        copy.setEffectiveFrom(source.getEffectiveFrom());
        copy.setEffectiveTo(source.getEffectiveTo());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenEmployeeEligibility copyEmployeeEligibility(CanteenEmployeeEligibility source) {
        CanteenEmployeeEligibility copy = new CanteenEmployeeEligibility();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setEmployeeName(source.getEmployeeName());
        copy.setDepartmentId(source.getDepartmentId());
        copy.setDepartmentName(source.getDepartmentName());
        copy.setEligibilityRuleId(source.getEligibilityRuleId());
        copy.setCanteenId(source.getCanteenId());
        copy.setMealPeriodId(source.getMealPeriodId());
        copy.setValidFrom(source.getValidFrom());
        copy.setValidTo(source.getValidTo());
        copy.setEligibilityStatus(source.getEligibilityStatus());
        copy.setSourceType(source.getSourceType());
        copy.setSourceReference(source.getSourceReference());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }
}
