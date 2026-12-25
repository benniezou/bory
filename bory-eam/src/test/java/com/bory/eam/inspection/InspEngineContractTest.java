package com.bory.eam.inspection;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.exception.ServiceException;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.mapper.InspReferenceMapper;
import com.bory.eam.inspection.support.InspSupport;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 统一引擎表契约：35 张新表无 company_id，逻辑外键只读 gad_site/md_equipment/sys_upload_file。 */
class InspEngineContractTest {

    @Test
    void allEntitiesUseUnifiedTablePrefixesAndHaveNoCompanyId() throws Exception {
        List<Class<?>> entities = domainClasses();
        assertEquals(35, entities.size(), "统一引擎实体数量应与 35 表 DDL 一致");
        int inspCount = 0;
        int maintCount = 0;
        for (Class<?> entity : entities) {
            TableName table = entity.getAnnotation(TableName.class);
            assertNotNull(table, entity.getSimpleName() + " 缺少 @TableName");
            if (table.value().startsWith("insp_")) {
                inspCount++;
            } else if (table.value().startsWith("eam_maintenance_")) {
                maintCount++;
            } else {
                throw new AssertionError(entity.getSimpleName() + " 表名不在统一前缀内: " + table.value());
            }
            for (Field field : entity.getDeclaredFields()) {
                String name = field.getName().toLowerCase();
                assertFalse(name.contains("companyid"), entity.getSimpleName() + " 不应包含 companyId");
                assertFalse(name.contains("company_id"), entity.getSimpleName() + " 不应包含 company_id");
            }
        }
        assertEquals(24, inspCount, "insp_* 表数量");
        assertEquals(11, maintCount, "eam_maintenance_* 表数量");
    }

    @Test
    void referenceMapperReadsExistingLocationAndEquipmentColumnsOnly() throws Exception {
        String sql = "";
        for (Method method : InspReferenceMapper.class.getDeclaredMethods()) {
            Select select = method.getAnnotation(Select.class);
            if (select != null) {
                sql += String.join(" ", select.value()) + "\n";
            }
        }
        assertTrue(sql.contains("gad_site"));
        assertTrue(sql.contains("md_equipment"));
        assertTrue(sql.contains("equipment_model AS model"), "设备型号列应为 md_equipment.equipment_model");
        assertFalse(sql.contains("model_spec"), "md_equipment 不存在 model_spec 列");
        assertFalse(sql.toLowerCase().contains("company_id"), "只读适配不得引入 company_id");
        assertFalse(sql.toLowerCase().contains("insert ") || sql.toLowerCase().contains("update "),
                "跨模块适配必须只读");
    }

    @Test
    void overduePolicyOnlyAllowsKeepOpenInV10() {
        assertEquals(Set.of(InspConstants.OVERDUE_KEEP_OPEN), InspConstants.OVERDUE_POLICIES);
        InspSupport support = new InspSupport(new ObjectMapper());
        assertEquals(InspConstants.OVERDUE_KEEP_OPEN,
                support.normalizeEnum(null, InspConstants.OVERDUE_POLICIES, "逾期策略", InspConstants.OVERDUE_KEEP_OPEN));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> support.normalizeEnum(InspConstants.OVERDUE_CANCEL_ON_OVERDUE, InspConstants.OVERDUE_POLICIES,
                        "逾期策略", InspConstants.OVERDUE_KEEP_OPEN));
        assertTrue(ex.getMessage().contains("逾期策略"));
    }

    private List<Class<?>> domainClasses() throws Exception {
        List<Class<?>> classes = new ArrayList<>();
        classes.addAll(loadDomain("com/bory/eam/inspection/domain", "com.bory.eam.inspection.domain."));
        classes.addAll(loadDomain("com/bory/eam/maintenance/domain", "com.bory.eam.maintenance.domain."));
        return classes;
    }

    private List<Class<?>> loadDomain(String resourcePath, String packagePrefix) throws Exception {
        URL resource = InspReferenceMapper.class.getClassLoader().getResource(resourcePath);
        assertNotNull(resource, "无法定位包目录 " + resourcePath);
        File dir = new File(resource.toURI());
        File[] files = dir.listFiles((d, name) -> name.endsWith(".class") && !name.contains("$"));
        assertNotNull(files);
        List<Class<?>> classes = new ArrayList<>();
        for (File file : files) {
            String className = packagePrefix
                    + file.getName().substring(0, file.getName().length() - ".class".length());
            classes.add(Class.forName(className));
        }
        return classes;
    }
}
