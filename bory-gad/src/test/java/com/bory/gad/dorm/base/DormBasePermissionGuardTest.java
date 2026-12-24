package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.constants.DormBedPermissions;
import com.bory.gad.dorm.base.constants.DormBuildingPermissions;
import com.bory.gad.dorm.base.constants.DormBusinessHistoryPermissions;
import com.bory.gad.dorm.base.constants.DormFacilityPermissions;
import com.bory.gad.dorm.base.constants.DormFloorPermissions;
import com.bory.gad.dorm.base.constants.DormMasterHistoryPermissions;
import com.bory.gad.dorm.base.constants.DormRoomPermissions;
import com.bory.gad.dorm.base.constants.DormTypePermissions;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormBusinessHistory;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormMasterHistory;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 6A 权限码、行锁 SQL、实体表名与状态流转矩阵契约守卫。 */
class DormBasePermissionGuardTest extends DormBaseGuardTestBase {

    @Test
    void permissionConstantsCover34ExactCodes() throws Exception {
        Map<Class<?>, Map<String, String>> expected = new LinkedHashMap<>();
        expected.put(DormTypePermissions.class, crudPermissions("type"));
        expected.put(DormBuildingPermissions.class, crudPermissions("building"));
        expected.put(DormFloorPermissions.class, crudPermissions("floor"));
        expected.put(DormRoomPermissions.class, crudPermissions("room"));
        expected.put(DormBedPermissions.class, crudPermissions("bed"));
        expected.put(DormFacilityPermissions.class, crudPermissions("facility"));
        expected.put(DormMasterHistoryPermissions.class, readOnlyPermissions("master-history"));
        expected.put(DormBusinessHistoryPermissions.class, readOnlyPermissions("business-history"));

        Set<String> all = new HashSet<>();
        for (Map.Entry<Class<?>, Map<String, String>> entry : expected.entrySet()) {
            Map<String, String> actual = readStringConstants(entry.getKey());
            assertEquals(entry.getValue(), actual, entry.getKey().getSimpleName());
            assertTrue(all.addAll(actual.values()));
        }
        assertEquals(34, all.size());
    }

    @Test
    void mapperLockByIdUsesExactForUpdateSqlAndParam() throws Exception {
        Method bedLock = DormBedMapper.class.getMethod("lockById", Long.class);
        assertEquals(DormBed.class, bedLock.getReturnType());
        Select bedSelect = bedLock.getAnnotation(Select.class);
        assertNotNull(bedSelect);
        assertEquals("SELECT * FROM gad_dormitory_bed WHERE id = #{id} FOR UPDATE", bedSelect.value()[0]);
        assertEquals("id", paramName(bedLock));

        Method roomLock = DormRoomMapper.class.getMethod("lockById", Long.class);
        assertEquals(DormRoom.class, roomLock.getReturnType());
        Select roomSelect = roomLock.getAnnotation(Select.class);
        assertNotNull(roomSelect);
        assertEquals("SELECT * FROM gad_dormitory_room WHERE id = #{id} FOR UPDATE",
                roomSelect.value()[0]);
        assertEquals("id", paramName(roomLock));
    }

    @Test
    void entityTableNamesMatchEightGadDormitoryTables() {
        assertTableName(DormType.class, "gad_dormitory_type");
        assertTableName(DormBuilding.class, "gad_dormitory_building");
        assertTableName(DormFloor.class, "gad_dormitory_floor");
        assertTableName(DormRoom.class, "gad_dormitory_room");
        assertTableName(DormBed.class, "gad_dormitory_bed");
        assertTableName(DormFacility.class, "gad_dormitory_facility");
        assertTableName(DormMasterHistory.class, "gad_dormitory_master_history");
        assertTableName(DormBusinessHistory.class, "gad_dormitory_business_history");
    }

    @Test
    void statusTransitionMatricesProtectTerminalAndSystemMaintainedStates() {
        assertTrue(DormBaseConstants.canTransitActiveInactive("ACTIVE", "INACTIVE"));
        assertTrue(DormBaseConstants.canTransitActiveInactive("INACTIVE", "ACTIVE"));
        assertFalse(DormBaseConstants.canTransitActiveInactive("ACTIVE", "ACTIVE"));
        assertFalse(DormBaseConstants.canTransitActiveInactive("ACTIVE", "CLOSED"));

        assertTrue(DormBaseConstants.canTransitBuildingStatus("DRAFT", "ACTIVE"));
        assertTrue(DormBaseConstants.canTransitBuildingStatus("DRAFT", "CLOSED"));
        assertTrue(DormBaseConstants.canTransitBuildingStatus("ACTIVE", "SUSPENDED"));
        assertTrue(DormBaseConstants.canTransitBuildingStatus("SUSPENDED", "ACTIVE"));
        assertFalse(DormBaseConstants.canTransitBuildingStatus("CLOSED", "ACTIVE"));
        assertFalse(DormBaseConstants.canTransitBuildingStatus("DRAFT", "SUSPENDED"));

        assertTrue(DormBaseConstants.canTransitRoomStatus("AVAILABLE", "MAINTENANCE"));
        assertTrue(DormBaseConstants.canTransitRoomStatus("SUSPENDED", "CLOSED"));
        assertFalse(DormBaseConstants.canTransitRoomStatus("FULL", "AVAILABLE"));
        assertFalse(DormBaseConstants.canTransitRoomStatus("AVAILABLE", "FULL"));
        assertFalse(DormBaseConstants.canTransitRoomStatus("CLOSED", "AVAILABLE"));

        assertTrue(DormBaseConstants.canTransitBedStatus("AVAILABLE", "MAINTENANCE"));
        assertTrue(DormBaseConstants.canTransitBedStatus("MAINTENANCE", "SUSPENDED"));
        assertTrue(DormBaseConstants.canTransitBedStatus("SUSPENDED", "AVAILABLE"));
        assertFalse(DormBaseConstants.canTransitBedStatus("OCCUPIED", "AVAILABLE"));
        assertFalse(DormBaseConstants.canTransitBedStatus("RESERVED", "AVAILABLE"));
        assertFalse(DormBaseConstants.canTransitBedStatus("AVAILABLE", "OCCUPIED"));

        assertTrue(DormBaseConstants.canTransitFacilityStatus("NORMAL", "FAULTY"));
        assertTrue(DormBaseConstants.canTransitFacilityStatus("FAULTY", "MAINTENANCE"));
        assertTrue(DormBaseConstants.canTransitFacilityStatus("MAINTENANCE", "RETIRED"));
        assertFalse(DormBaseConstants.canTransitFacilityStatus("RETIRED", "NORMAL"));
    }

    private static Map<String, String> crudPermissions(String domain) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("LIST", "gad:dorm:" + domain + ":list");
        map.put("QUERY", "gad:dorm:" + domain + ":query");
        map.put("ADD", "gad:dorm:" + domain + ":add");
        map.put("EDIT", "gad:dorm:" + domain + ":edit");
        map.put("STATUS", "gad:dorm:" + domain + ":status");
        return map;
    }

    private static Map<String, String> readOnlyPermissions(String domain) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("LIST", "gad:dorm:" + domain + ":list");
        map.put("QUERY", "gad:dorm:" + domain + ":query");
        return map;
    }

    private static Map<String, String> readStringConstants(Class<?> type) throws Exception {
        Map<String, String> result = new HashMap<>();
        for (Field field : type.getDeclaredFields()) {
            if (field.isSynthetic() || !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            field.setAccessible(true);
            result.put(field.getName(), String.valueOf(field.get(null)));
        }
        return result;
    }

    private static String paramName(Method method) {
        Annotation[][] annotations = method.getParameterAnnotations();
        for (Annotation annotation : annotations[0]) {
            if (annotation instanceof Param param) {
                return param.value();
            }
        }
        return null;
    }

    private static void assertTableName(Class<?> entityClass, String expected) {
        TableName tableName = entityClass.getAnnotation(TableName.class);
        assertNotNull(tableName, entityClass.getSimpleName());
        assertEquals(expected, tableName.value(), entityClass.getSimpleName());
    }
}
