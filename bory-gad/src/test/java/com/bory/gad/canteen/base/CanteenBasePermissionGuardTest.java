package com.bory.gad.canteen.base;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.canteen.base.constants.CanteenAreaPermissions;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.constants.CanteenBusinessHistoryPermissions;
import com.bory.gad.canteen.base.constants.CanteenDishCategoryPermissions;
import com.bory.gad.canteen.base.constants.CanteenDishPermissions;
import com.bory.gad.canteen.base.constants.CanteenEligibilityRulePermissions;
import com.bory.gad.canteen.base.constants.CanteenEmployeeEligibilityPermissions;
import com.bory.gad.canteen.base.constants.CanteenMealPeriodPermissions;
import com.bory.gad.canteen.base.constants.CanteenMenuLinePermissions;
import com.bory.gad.canteen.base.constants.CanteenMenuPermissions;
import com.bory.gad.canteen.base.constants.CanteenPermissions;
import com.bory.gad.canteen.base.constants.CanteenServicePlanPermissions;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenArea;
import com.bory.gad.canteen.base.domain.CanteenBusinessHistory;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 7A 权限码、实体表名与状态流转矩阵契约守卫。 */
class CanteenBasePermissionGuardTest extends CanteenBaseGuardTestBase {

    @Test
    void permissionConstantsCover58ExactCodes() throws Exception {
        Map<Class<?>, Map<String, String>> expected = new LinkedHashMap<>();
        expected.put(CanteenPermissions.class, crudPermissions("canteen"));
        expected.put(CanteenAreaPermissions.class, crudPermissions("area"));
        expected.put(CanteenMealPeriodPermissions.class, crudPermissions("meal-period"));
        expected.put(CanteenDishCategoryPermissions.class, crudPermissions("dish-category"));
        expected.put(CanteenDishPermissions.class, crudPermissions("dish"));
        expected.put(CanteenMenuPermissions.class, menuPermissions());
        expected.put(CanteenMenuLinePermissions.class, crudPermissions("menu-line"));
        expected.put(CanteenServicePlanPermissions.class, servicePlanPermissions());
        expected.put(CanteenEligibilityRulePermissions.class, crudPermissions("eligibility-rule"));
        expected.put(CanteenEmployeeEligibilityPermissions.class, eligibilityPermissions());
        expected.put(CanteenBusinessHistoryPermissions.class, readOnlyPermissions("business-history"));

        Set<String> all = new HashSet<>();
        for (Map.Entry<Class<?>, Map<String, String>> entry : expected.entrySet()) {
            Map<String, String> actual = readStringConstants(entry.getKey());
            assertEquals(entry.getValue(), actual, entry.getKey().getSimpleName());
            assertTrue(all.addAll(actual.values()));
        }
        assertEquals(58, all.size());
    }

    @Test
    void entityTableNamesMatchElevenGadCanteenTables() {
        assertTableName(Canteen.class, "gad_canteen");
        assertTableName(CanteenArea.class, "gad_canteen_area");
        assertTableName(CanteenMealPeriod.class, "gad_canteen_meal_period");
        assertTableName(CanteenDishCategory.class, "gad_canteen_dish_category");
        assertTableName(CanteenDish.class, "gad_canteen_dish");
        assertTableName(CanteenMenu.class, "gad_canteen_menu");
        assertTableName(CanteenMenuLine.class, "gad_canteen_menu_line");
        assertTableName(CanteenServicePlan.class, "gad_canteen_service_plan");
        assertTableName(CanteenEligibilityRule.class, "gad_canteen_eligibility_rule");
        assertTableName(CanteenEmployeeEligibility.class, "gad_canteen_employee_eligibility");
        assertTableName(CanteenBusinessHistory.class, "gad_canteen_business_history");
    }

    @Test
    void statusTransitionMatricesProtectTerminalAndSystemMaintainedStates() {
        assertTrue(CanteenBaseConstants.canTransitActiveInactive("ACTIVE", "INACTIVE"));
        assertTrue(CanteenBaseConstants.canTransitActiveInactive("INACTIVE", "ACTIVE"));
        assertFalse(CanteenBaseConstants.canTransitActiveInactive("ACTIVE", "ACTIVE"));
        assertFalse(CanteenBaseConstants.canTransitActiveInactive("ACTIVE", "CLOSED"));

        assertTrue(CanteenBaseConstants.canTransitCanteenStatus("DRAFT", "ACTIVE"));
        assertTrue(CanteenBaseConstants.canTransitCanteenStatus("DRAFT", "CLOSED"));
        assertTrue(CanteenBaseConstants.canTransitCanteenStatus("ACTIVE", "SUSPENDED"));
        assertTrue(CanteenBaseConstants.canTransitCanteenStatus("SUSPENDED", "ACTIVE"));
        assertTrue(CanteenBaseConstants.canTransitCanteenStatus("SUSPENDED", "CLOSED"));
        assertFalse(CanteenBaseConstants.canTransitCanteenStatus("CLOSED", "ACTIVE"));
        assertFalse(CanteenBaseConstants.canTransitCanteenStatus("DRAFT", "SUSPENDED"));
        assertFalse(CanteenBaseConstants.canTransitCanteenStatus("ACTIVE", "DRAFT"));

        assertTrue(CanteenBaseConstants.canTransitMenuStatus("DRAFT", "PUBLISHED"));
        assertTrue(CanteenBaseConstants.canTransitMenuStatus("DRAFT", "CANCELLED"));
        assertTrue(CanteenBaseConstants.canTransitMenuStatus("PUBLISHED", "EXPIRED"));
        assertTrue(CanteenBaseConstants.canTransitMenuStatus("PUBLISHED", "CANCELLED"));
        assertFalse(CanteenBaseConstants.canTransitMenuStatus("EXPIRED", "DRAFT"));
        assertFalse(CanteenBaseConstants.canTransitMenuStatus("CANCELLED", "PUBLISHED"));
        assertFalse(CanteenBaseConstants.canTransitMenuStatus("DRAFT", "EXPIRED"));

        assertTrue(CanteenBaseConstants.canTransitLineStatus("PLANNED", "AVAILABLE"));
        assertTrue(CanteenBaseConstants.canTransitLineStatus("PLANNED", "CANCELLED"));
        assertTrue(CanteenBaseConstants.canTransitLineStatus("AVAILABLE", "SOLD_OUT"));
        assertFalse(CanteenBaseConstants.canTransitLineStatus("SOLD_OUT", "AVAILABLE"));
        assertFalse(CanteenBaseConstants.canTransitLineStatus("CANCELLED", "PLANNED"));
        assertFalse(CanteenBaseConstants.canTransitLineStatus("PLANNED", "SOLD_OUT"));

        assertTrue(CanteenBaseConstants.canTransitPlanStatus("PLANNED", "READY"));
        assertTrue(CanteenBaseConstants.canTransitPlanStatus("PLANNED", "CANCELLED"));
        assertTrue(CanteenBaseConstants.canTransitPlanStatus("READY", "SERVING"));
        assertTrue(CanteenBaseConstants.canTransitPlanStatus("SERVING", "COMPLETED"));
        assertTrue(CanteenBaseConstants.canTransitPlanStatus("SERVING", "CANCELLED"));
        assertFalse(CanteenBaseConstants.canTransitPlanStatus("COMPLETED", "CANCELLED"));
        assertFalse(CanteenBaseConstants.canTransitPlanStatus("CANCELLED", "PLANNED"));
        assertFalse(CanteenBaseConstants.canTransitPlanStatus("PLANNED", "SERVING"));

        assertTrue(CanteenBaseConstants.canTransitRuleStatus("DRAFT", "ACTIVE"));
        assertTrue(CanteenBaseConstants.canTransitRuleStatus("DRAFT", "INACTIVE"));
        assertTrue(CanteenBaseConstants.canTransitRuleStatus("ACTIVE", "INACTIVE"));
        assertTrue(CanteenBaseConstants.canTransitRuleStatus("INACTIVE", "ACTIVE"));
        assertFalse(CanteenBaseConstants.canTransitRuleStatus("INACTIVE", "DRAFT"));
        assertFalse(CanteenBaseConstants.canTransitRuleStatus("ACTIVE", "ACTIVE"));

        assertTrue(CanteenBaseConstants.canTransitEligibilityStatus("PENDING", "REVOKED"));
        assertTrue(CanteenBaseConstants.canTransitEligibilityStatus("ACTIVE", "SUSPENDED"));
        assertTrue(CanteenBaseConstants.canTransitEligibilityStatus("ACTIVE", "EXPIRED"));
        assertTrue(CanteenBaseConstants.canTransitEligibilityStatus("ACTIVE", "REVOKED"));
        assertTrue(CanteenBaseConstants.canTransitEligibilityStatus("SUSPENDED", "ACTIVE"));
        assertFalse(CanteenBaseConstants.canTransitEligibilityStatus("PENDING", "ACTIVE"));
        assertFalse(CanteenBaseConstants.canTransitEligibilityStatus("EXPIRED", "ACTIVE"));
        assertFalse(CanteenBaseConstants.canTransitEligibilityStatus("REVOKED", "ACTIVE"));
    }

    private static Map<String, String> crudPermissions(String domain) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("LIST", "gad:canteen:" + domain + ":list");
        map.put("QUERY", "gad:canteen:" + domain + ":query");
        map.put("ADD", "gad:canteen:" + domain + ":add");
        map.put("EDIT", "gad:canteen:" + domain + ":edit");
        map.put("STATUS", "gad:canteen:" + domain + ":status");
        return map;
    }

    private static Map<String, String> readOnlyPermissions(String domain) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("LIST", "gad:canteen:" + domain + ":list");
        map.put("QUERY", "gad:canteen:" + domain + ":query");
        return map;
    }

    private static Map<String, String> menuPermissions() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("LIST", "gad:canteen:menu:list");
        map.put("QUERY", "gad:canteen:menu:query");
        map.put("ADD", "gad:canteen:menu:add");
        map.put("EDIT", "gad:canteen:menu:edit");
        map.put("PUBLISH", "gad:canteen:menu:publish");
        map.put("EXPIRE", "gad:canteen:menu:expire");
        map.put("CANCEL", "gad:canteen:menu:cancel");
        return map;
    }

    private static Map<String, String> servicePlanPermissions() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("LIST", "gad:canteen:service-plan:list");
        map.put("QUERY", "gad:canteen:service-plan:query");
        map.put("ADD", "gad:canteen:service-plan:add");
        map.put("EDIT", "gad:canteen:service-plan:edit");
        map.put("READY", "gad:canteen:service-plan:ready");
        map.put("SERVE", "gad:canteen:service-plan:serve");
        map.put("COMPLETE", "gad:canteen:service-plan:complete");
        map.put("CANCEL", "gad:canteen:service-plan:cancel");
        return map;
    }

    private static Map<String, String> eligibilityPermissions() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("LIST", "gad:canteen:employee-eligibility:list");
        map.put("QUERY", "gad:canteen:employee-eligibility:query");
        map.put("ADD", "gad:canteen:employee-eligibility:add");
        map.put("EDIT", "gad:canteen:employee-eligibility:edit");
        map.put("CONFIRM", "gad:canteen:employee-eligibility:confirm");
        map.put("STATUS", "gad:canteen:employee-eligibility:status");
        return map;
    }

    private static Map<String, String> readStringConstants(Class<?> type) throws Exception {
        Map<String, String> result = new HashMap<>();
        for (Field field : type.getDeclaredFields()) {
            if (field.isSynthetic() || !Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            field.setAccessible(true);
            result.put(field.getName(), String.valueOf(field.get(null)));
        }
        return result;
    }

    private static void assertTableName(Class<?> entityClass, String expected) {
        TableName tableName = entityClass.getAnnotation(TableName.class);
        assertNotNull(tableName, entityClass.getSimpleName());
        assertEquals(expected, tableName.value(), entityClass.getSimpleName());
    }
}
