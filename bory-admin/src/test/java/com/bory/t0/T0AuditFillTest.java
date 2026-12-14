package com.bory.t0;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.bory.framework.config.BoryMetaObjectHandler;
import com.bory.hrm.attendance.domain.HrShift;
import com.bory.hrm.attendance.mapper.HrShiftMapper;
import com.bory.hrm.common.domain.HrBaseEntity;
import com.bory.hrm.position.domain.HrJobLevel;
import com.bory.hrm.position.mapper.HrJobLevelMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.dao.DataAccessException;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T0-3 — 平台 {@link BoryMetaObjectHandler} 与 HRM BIGINT 审计列的真实交互。
 *
 * <p>这是 T1—T7 完全没有覆盖的一段：冒烟工程<b>故意不注册任何 MetaObjectHandler</b>
 * （见 HrmAuditFieldSmokeTest 的类注释），所以 T6 只能证明「没有填充器时列取 DB 默认值」，
 * 证明不了平台填充器上线后的行为。而平台 strictInsertFill 是按
 * {@code 字段类型精确匹配 + @TableField(fill=...)} 双重条件生效的，
 * 于是 HRM 实体分成了两类命运：</p>
 * <ul>
 *   <li>继承平台 {@link BaseEntity}：createBy 是 String 且标了 fill=INSERT，
 *       而 hr_* 表的 create_by 是 BIGINT → 无登录态时填 "system" → ERROR 1366。</li>
 *   <li>继承 {@link HrBaseEntity}：createBy 是 Long 且没有标 fill → 填充器直接跳过
 *       → 审计列由 DB 默认值/服务层显式赋值决定。</li>
 * </ul>
 */
class T0AuditFillTest extends T0PlatformTestSupport {

    /** 已登记入 BE-03.2.1.3.3 整改范围的实体：继承 BaseEntity 且 create_by 列为 BIGINT */
    private static final List<String> KNOWN_BIGINT_RISK_ENTITIES = List.of(
            "HrEmployee", "HrEmployeeAssignment", "HrEmployeeChange", "HrEmployeeContract",
            "HrEmployeeExtension", "HrEmployeeSkill", "HrEmployeeTeamAssignment", "HrEmployment",
            "HrJobLevel", "HrOrg", "HrOrgPosition", "HrPosition");

    @Autowired
    private HrJobLevelMapper hrJobLevelMapper;

    @BeforeAll
    void cleanBeforeRun() {
        purgeT0Rows();
    }

    @AfterAll
    void cleanAfterRun() {
        purgeT0Rows();
    }

    @Test
    @DisplayName("T0-3 平台填充器在无登录态下写入 'system'，落 BIGINT 审计列直接撞 1366")
    void platformHandlerWritesStringOperatorIntoBigintColumn() {
        HrJobLevel level = newLevel("T0_LVL_STRING_FILL");
        assertNull(level.getCreateBy(), "前置条件：createBy 必须留空，才轮到 MetaObjectHandler 兜底");

        DataAccessException ex = assertThrows(DataAccessException.class, () -> hrJobLevelMapper.insert(level),
                "按 T1—T7 的推定这里应当成功；真实平台上下文若也成功，说明填充器根本没挂上，需回查 T0-1");

        String trace = stackTraceText(ex);
        assertTrue(trace.contains("1366"),
                "期望 MySQL ERROR 1366（Incorrect integer value），实际异常链：\n" + trace);
        assertTrue(trace.contains("create_by"),
                "1366 应落在 create_by 列上，实际异常链：\n" + trace);
        // 填充发生在 SQL 之前：实体已被改成 'system'，这正是 HRM 服务层坚持 operatorId 必填的原因
        assertEquals(BoryMetaObjectHandler.SYSTEM_OPERATOR, level.getCreateBy(),
                "MetaObjectHandler 兜底填入的值不是系统操作人，口径已变化");
        System.out.println("[T0-3][EVID] BaseEntity 系实体 createBy 兜底值=" + level.getCreateBy()
                + " -> " + firstMeaningfulLine(trace));
    }

    @Test
    @DisplayName("T0-3 服务层显式写数字串操作人可落库（HRM 现行规避手段成立）")
    void numericStringOperatorPersistsIntoBigint() {
        HrJobLevel level = newLevel("T0_LVL_NUMERIC_OP");
        level.setCreateBy("10001");
        level.setUpdateBy("10001");

        assertEquals(1, hrJobLevelMapper.insert(level));
        assertNotNull(level.getId(), "雪花主键未回填：IdType.ASSIGN_ID 在真实上下文下失效");
        assertNotNull(level.getGmtCreate(), "create_time 未由填充器落值（BaseEntity.gmtCreate 映射 create_time）");

        Map<String, Object> row = queryRow("SELECT create_by, create_time FROM hr_job_level WHERE id = " + level.getId());
        assertNotNull(row);
        assertEquals(10001L, ((Number) row.get("create_by")).longValue(),
                "数字串 '10001' 应由 MySQL 隐式转为 BIGINT 10001 落库");
        assertNotNull(row.get("create_time"), "create_time 应非空（Java 侧填充或 DB 默认）");
        System.out.println("[T0-3][EVID] 数字串操作人 '10001' 落库=" + row
                + "（Java 侧 createBy 类型=" + level.getCreateBy().getClass().getSimpleName() + "）");
    }

    @Test
    @DisplayName("T0-3 更新路径同样兜底 'system'（update_by 也是 BIGINT），不是只有插入受影响")
    void updatePathHitsTheSameColumnFamily() {
        HrJobLevel seed = newLevel("T0_LVL_UPDATE");
        seed.setCreateBy("10002");
        seed.setUpdateBy("10002");
        hrJobLevelMapper.insert(seed);

        HrJobLevel loaded = hrJobLevelMapper.selectById(seed.getId());
        assertNotNull(loaded, "按主键读不回来，说明逻辑删除口径或主键映射有问题");
        loaded.setLevelName("T0 改名触发更新");
        loaded.setUpdateBy(null);

        DataAccessException ex = assertThrows(DataAccessException.class, () -> hrJobLevelMapper.updateById(loaded),
                "update_by 标了 fill=INSERT_UPDATE，留空时同样会被兜底成 'system'");
        String trace = stackTraceText(ex);
        assertTrue(trace.contains("1366") && trace.contains("update_by"),
                "期望 update_by 上的 1366，实际异常链：\n" + trace);
        System.out.println("[T0-3][EVID] updateById 兜底值=" + loaded.getUpdateBy()
                + " -> " + firstMeaningfulLine(trace));
    }

    @Test
    @DisplayName("T0-3 继承 HrBaseEntity 的实体被填充器跳过（无 fill 声明），审计列走 DB 默认值")
    void hrBaseEntityBypassesPlatformFill() {
        HrShiftMapper hrShiftMapper = context.getBean(HrShiftMapper.class);
        HrShift shift = new HrShift();
        shift.setCompanyId(T0_COMPANY_ID);
        shift.setShiftCode("T0_SHIFT_AUDIT");
        shift.setShiftName("T0 审计口径班次");
        shift.setVersionNo(1);
        shift.setStatus("ACTIVE");

        assertEquals(1, hrShiftMapper.insert(shift));
        assertNull(shift.getCreateBy(),
                "HrBaseEntity.createBy 是 Long 且未标 fill，strictInsertFill 的类型精确匹配应当跳过它");

        Map<String, Object> row = queryRow("SELECT create_by, create_time, del_flag FROM hr_shift WHERE id = " + shift.getId());
        assertNotNull(row);
        assertNull(row.get("create_by"), "库里 create_by 应为 NULL：既没有平台兜底，服务层也没显式赋值");
        assertNotNull(row.get("create_time"), "create_time 应由 DDL 的 DEFAULT CURRENT_TIMESTAMP 兜住");
        System.out.println("[T0-3][EVID] HrShift(createBy=Long,无 fill) 落库结果=" + row);
        assertEquals("0", String.valueOf(row.get("del_flag")), "del_flag 应落 DDL 默认值 '0'");
    }

    @Test
    @DisplayName("T0-3 清单核对：继承 BaseEntity 且 create_by 为 BIGINT 的 HRM 实体恰为已登记的 12 个")
    void bigintAuditColumnRiskInventory() throws Exception {
        Map<String, String> numericTables = auditColumnsAreNumeric();

        List<String> risky = new ArrayList<>();
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(TableName.class));
        scanner.findCandidateComponents("com.bory.hrm").forEach(candidate -> {
            try {
                Class<?> entity = Class.forName(candidate.getBeanClassName());
                if (!BaseEntity.class.isAssignableFrom(entity) || HrBaseEntity.class.isAssignableFrom(entity)) {
                    return;
                }
                TableName tableName = entity.getAnnotation(TableName.class);
                String dataType = numericTables.get(tableName.value());
                if (dataType != null) {
                    risky.add(entity.getSimpleName());
                }
            } catch (ClassNotFoundException | NoClassDefFoundError ignored) {
                // 非实体类（接口/枚举）跳过，不影响清单口径
            }
        });

        assertEquals(KNOWN_BIGINT_RISK_ENTITIES.stream().sorted().toList(), risky.stream().sorted().toList(),
                "HRM 审计列风险实体清单发生变化（BE-03.2.1.3.3 的整改范围随之变化）。"
                        + "数字串口径的表：" + numericTables.keySet());
        System.out.println("[T0-3][EVID] create_by 为 BIGINT 的 hr_ 表=" + numericTables.size()
                + "，其中继承 BaseEntity(String createBy + fill) 的实体=" + risky.size() + " -> " + risky);
    }

    /** @return 表名 → create_by 列的数字类型（decimal/bigint/...），仅含 BIGINT 类审计列的表 */
    private Map<String, String> auditColumnsAreNumeric() throws Exception {
        Map<String, String> result = new TreeMap<>();
        String sql = "SELECT table_name, data_type FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND table_name LIKE 'hr\\_%' AND column_name = 'create_by' "
                + "AND data_type IN ('bigint','int','smallint','decimal','numeric')";
        try (Connection conn = requireDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(rs.getString(1), rs.getString(2));
            }
        }
        assertFalse(result.isEmpty(), "隔离库里没有查到 BIGINT 审计列的 hr_* 表，建库脚本可能没落位");
        return result;
    }

    private HrJobLevel newLevel(String code) {
        HrJobLevel level = new HrJobLevel();
        level.setCompanyId(T0_COMPANY_ID);
        level.setLevelCode(code);
        level.setLevelName("T0 职级 " + code);
        level.setLevelRank(1);
        level.setStatus("ACTIVE");
        return level;
    }
}
