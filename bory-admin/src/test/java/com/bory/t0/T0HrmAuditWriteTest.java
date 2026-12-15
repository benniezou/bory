package com.bory.t0;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.common.core.domain.BaseEntity;
import com.bory.framework.config.BoryMetaObjectHandler;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.domain.HrEmployeeChange;
import com.bory.hrm.person.domain.HrEmployeeContract;
import com.bory.hrm.person.domain.HrEmployeeExtension;
import com.bory.hrm.person.domain.HrEmployeeSkill;
import com.bory.hrm.person.domain.HrEmployeeTeamAssignment;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.mapper.HrEmployeeAssignmentMapper;
import com.bory.hrm.person.mapper.HrEmployeeChangeMapper;
import com.bory.hrm.person.mapper.HrEmployeeContractMapper;
import com.bory.hrm.person.mapper.HrEmployeeExtensionMapper;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmployeeSkillMapper;
import com.bory.hrm.person.mapper.HrEmployeeTeamAssignmentMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.position.domain.HrJobLevel;
import com.bory.hrm.position.domain.HrOrgPosition;
import com.bory.hrm.position.domain.HrPosition;
import com.bory.hrm.position.mapper.HrJobLevelMapper;
import com.bory.hrm.position.mapper.HrOrgPositionMapper;
import com.bory.hrm.position.mapper.HrPositionMapper;

import org.springframework.dao.DataAccessException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BE-03.2.1.3.3 D② — 把 Ruling L「HRM 写路径必须显式传数字串操作人」变成逐表可执行门禁。
 *
 * <p>T0-3 只在 {@code hr_job_level} 一张表上证明过：平台 {@link BoryMetaObjectHandler} 无登录态兜底
 * {@code 'system'}，落 BIGINT 审计列撞 MySQL 1366；而数字串 {@code '10001'} 由 MySQL 隐式转 BIGINT 落库。
 * 但 Ruling L 是靠 ServiceImpl 里手写 {@code requireOperator(...)} + {@code applyCreateAudit(...)} 维持的约定，
 * 约定漏掉一张表就是一次线上 1366。本用例把 T0-3 锁定的 12 个 {@code BaseEntity} 系实体逐个跑完
 * <b>插入 → 更新 → 删除</b> 全链路，让「漏传操作人」在任何一张表上都必须显式失败，
 * 而不是等到业务上线才被发现。</p>
 *
 * <p>每张表一个动态用例，5 段断言：</p>
 * <ol>
 *   <li>操作人留空 → insert 抛 1366 且落在 {@code create_by}（证明填充器确实挂上了、缺陷确实还在）</li>
 *   <li>显式数字串 → insert 成功、雪花主键回填、库里 {@code create_by} 落的是 BIGINT 数字</li>
 *   <li>{@code updateBy} 置空 → updateById 抛 1366 且落在 {@code update_by}（更新路径同命运）</li>
 *   <li>{@code updateBy} 数字串 → updateById 成功且库里 {@code update_by} 换值</li>
 *   <li>deleteById 语义：有 {@code @TableLogic} 的落 {@code del_flag='2'} 且 selectById 读不回；
 *       无 {@code @TableLogic} 的（skill / team_assignment / change）为物理删除</li>
 * </ol>
 *
 * <p>造数只填 DDL 里 NOT NULL 且无默认值的业务列，其余交给 DB 默认值；关联 id 全部落在
 * {@link #T0_COMPANY_ID} 命名空间内，{@code @BeforeAll}/{@code @AfterAll} 按 companyId 物理清空，
 * 绝不触碰 aerps。</p>
 */
class T0HrmAuditWriteTest extends T0PlatformTestSupport {

    /** 服务层现行口径：操作人写成人数字串，MySQL 隐式转 BIGINT 才落得进去 */
    private static final String NUMERIC_OPERATOR = "10001";
    /** 更新段换成另一个数字串，确保 SET 真的带上了新值而不是沿用插入值 */
    private static final String NUMERIC_OPERATOR_2 = "10002";

    private static final long EMPLOYEE_ID = 9901214801L;
    private static final long EMPLOYMENT_ID = 9901214802L;
    private static final long ORG_ID = 9901214803L;
    private static final long POSITION_ID = 9901214804L;
    private static final long TEAM_ID = 9901214805L;

    private static final List<String> T0_TABLES = List.of(
            "hr_employee", "hr_employee_assignment", "hr_employee_change", "hr_employee_contract",
            "hr_employee_extension", "hr_employee_skill", "hr_employee_team_assignment", "hr_employment",
            "hr_org", "hr_org_position", "hr_job_level", "hr_position");

    /**
     * @param logicalDelete 实体是否声明 {@code @TableLogic}——决定 deleteById 是 UPDATE 还是 DELETE
     */
    private record WriteCase(String table, boolean logicalDelete,
            BaseMapper<Object> mapper, Supplier<Object> factory) {
    }

    @BeforeAll
    void cleanStaleRows() {
        purgeTables(T0_TABLES);
    }

    @AfterAll
    void cleanT0Rows() {
        purgeTables(T0_TABLES);
    }

    @TestFactory
    @DisplayName("T0-4 12 个 BaseEntity 系 HRM 实体逐表复现：漏传操作人必撞 1366，数字串可全链路落库")
    List<DynamicTest> auditWriteLifecyclePerTable() {
        return writeCases().stream()
                .map(this::lifecycleTest)
                .toList();
    }

    private DynamicTest lifecycleTest(WriteCase c) {
        return DynamicTest.dynamicTest(
                c.table() + (c.logicalDelete() ? "（逻辑删除）" : "（物理删除）"),
                () -> runLifecycle(c));
    }

    private void runLifecycle(WriteCase c) {
        // ① 漏传操作人：填充器兜底 'system' → create_by 上 1366
        Object withoutOperator = c.factory().get();
        DataAccessException insertError = assertThrows(DataAccessException.class,
                () -> c.mapper().insert(withoutOperator),
                c.table() + " 漏传操作人竟然插入成功：填充器未生效或 create_by 已不是 BIGINT，Ruling L 的前提变了");
        String insertTrace = stackTraceText(insertError);
        assertTrue(insertTrace.contains("1366") && insertTrace.contains("create_by"),
                c.table() + " 期望 create_by 上的 1366，实际异常链：\n" + insertTrace);
        assertEquals(BoryMetaObjectHandler.SYSTEM_OPERATOR, ((BaseEntity) withoutOperator).getCreateBy(),
                c.table() + " 兜底值不是系统操作人，填充口径已变化");

        // ② 显式数字串操作人：插入成功，库里是 BIGINT
        Object entity = c.factory().get();
        BaseEntity bean = (BaseEntity) entity;
        bean.setCreateBy(NUMERIC_OPERATOR);
        bean.setUpdateBy(NUMERIC_OPERATOR);
        assertEquals(1, c.mapper().insert(entity), c.table() + " 数字串操作人应能插入");
        Long id = idOf(entity);
        assertNotNull(id, c.table() + " 雪花主键未回填：IdType.ASSIGN_ID 在真实上下文下失效");
        Map<String, Object> inserted = queryRow("SELECT create_by, update_by, create_time, update_time FROM "
                + c.table() + " WHERE id = " + id);
        assertNotNull(inserted, c.table() + " 插入后按主键读不回");
        assertEquals(Long.parseLong(NUMERIC_OPERATOR), number(inserted.get("create_by")),
                c.table() + " create_by 应落 BIGINT " + NUMERIC_OPERATOR);
        assertNotNull(inserted.get("create_time"), c.table() + " create_time 既没由填充器也没由 DB 默认值兜住");
        assertNotNull(inserted.get("update_time"), c.table() + " update_time 未落值");

        // ③ 更新路径同样漏不掉：updateBy 置空 → 1366 落在 update_by
        Object loaded = c.mapper().selectById(id);
        assertNotNull(loaded, c.table() + " selectById 读不回刚插入的行");
        BaseEntity loadedBean = (BaseEntity) loaded;
        assertEquals(NUMERIC_OPERATOR, loadedBean.getCreateBy(),
                c.table() + " BIGINT 读回 String createBy 的口径变了");
        loadedBean.setUpdateBy(null);
        DataAccessException updateError = assertThrows(DataAccessException.class,
                () -> c.mapper().updateById(loaded),
                c.table() + " updateBy 置空竟然更新成功：update_by 未标 fill 或列类型已改");
        String updateTrace = stackTraceText(updateError);
        assertTrue(updateTrace.contains("1366") && updateTrace.contains("update_by"),
                c.table() + " 期望 update_by 上的 1366，实际异常链：\n" + updateTrace);

        // ④ 数字串更新：SET 带上新值
        loadedBean.setUpdateBy(NUMERIC_OPERATOR_2);
        assertEquals(1, c.mapper().updateById(loaded), c.table() + " 数字串操作人应能更新");
        Map<String, Object> updated = queryRow("SELECT update_by FROM " + c.table() + " WHERE id = " + id);
        assertNotNull(updated);
        assertEquals(Long.parseLong(NUMERIC_OPERATOR_2), number(updated.get("update_by")),
                c.table() + " update_by 未写入新操作人");

        // ⑤ 删除语义：有 @TableLogic 落 del_flag='2'，没有则物理删
        assertEquals(1, c.mapper().deleteById(loaded), c.table() + " deleteById 影响行数异常");
        Map<String, Object> afterDelete = queryRow(c.logicalDelete()
                ? "SELECT del_flag FROM " + c.table() + " WHERE id = " + id
                : "SELECT id FROM " + c.table() + " WHERE id = " + id);
        if (c.logicalDelete()) {
            assertNotNull(afterDelete, c.table() + " 声明了 @TableLogic 却被物理删除");
            assertEquals("2", String.valueOf(afterDelete.get("del_flag")),
                    c.table() + " 逻辑删除值应为 BORY 口径 '2'");
            assertNull(c.mapper().selectById(id), c.table() + " 逻辑删除后 selectById 仍能读回：@TableLogic 未生效");
        } else {
            assertNull(afterDelete, c.table() + " 未声明 @TableLogic，deleteById 应为物理删除");
        }

        System.out.println("[T0-4][EVID] " + c.table() + " 漏操作人 -> " + firstMeaningfulLine(insertTrace)
                + "；数字串 create_by=" + inserted.get("create_by") + " id=" + id
                + "；漏 updateBy -> " + firstMeaningfulLine(updateTrace)
                + "；update_by=" + updated.get("update_by")
                + "；删除=" + (c.logicalDelete() ? "del_flag " + afterDelete.get("del_flag") : "物理行已消失"));
    }

    /** 12 个 T0-3 清单实体：只填 DDL 中 NOT NULL 且无默认值的业务列，删除口径按实体是否声明 @TableLogic */
    private List<WriteCase> writeCases() {
        LocalDate today = LocalDate.of(2026, 1, 5);
        return List.of(
                new WriteCase("hr_employee", true,
                        asObjectMapper(context.getBean(HrEmployeeMapper.class)), () -> {
                            HrEmployee e = new HrEmployee();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setEmployeeNo("T0_AW_EMP001");
                            e.setPersonCategory("EMPLOYEE");
                            e.setEmployeeName("T0 审计写用例员工");
                            return e;
                        }),
                new WriteCase("hr_employee_assignment", true,
                        asObjectMapper(context.getBean(HrEmployeeAssignmentMapper.class)), () -> {
                            HrEmployeeAssignment e = new HrEmployeeAssignment();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setEmployeeId(EMPLOYEE_ID);
                            e.setEmploymentId(EMPLOYMENT_ID);
                            e.setOrgId(ORG_ID);
                            e.setStartDate(today);
                            return e;
                        }),
                new WriteCase("hr_employee_change", false,
                        asObjectMapper(context.getBean(HrEmployeeChangeMapper.class)), () -> {
                            HrEmployeeChange e = new HrEmployeeChange();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setChangeNo("T0_AW_CHG001");
                            e.setEmployeeId(EMPLOYEE_ID);
                            e.setChangeType("TRANSFER");
                            e.setEffectiveDate(today);
                            return e;
                        }),
                new WriteCase("hr_employee_contract", true,
                        asObjectMapper(context.getBean(HrEmployeeContractMapper.class)), () -> {
                            HrEmployeeContract e = new HrEmployeeContract();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setContractNo("T0_AW_CTR001");
                            e.setEmployeeId(EMPLOYEE_ID);
                            e.setEmploymentId(EMPLOYMENT_ID);
                            e.setContractType("LABOR");
                            e.setSigningPartyType("COMPANY");
                            e.setStartDate(today);
                            return e;
                        }),
                new WriteCase("hr_employee_extension", true,
                        asObjectMapper(context.getBean(HrEmployeeExtensionMapper.class)), () -> {
                            HrEmployeeExtension e = new HrEmployeeExtension();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setEmployeeId(EMPLOYEE_ID);
                            return e;
                        }),
                new WriteCase("hr_employee_skill", false,
                        asObjectMapper(context.getBean(HrEmployeeSkillMapper.class)), () -> {
                            HrEmployeeSkill e = new HrEmployeeSkill();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setEmployeeId(EMPLOYEE_ID);
                            e.setSkillCode("T0_AW_SKILL");
                            e.setSkillName("T0 审计写用例技能");
                            return e;
                        }),
                new WriteCase("hr_employee_team_assignment", false,
                        asObjectMapper(context.getBean(HrEmployeeTeamAssignmentMapper.class)), () -> {
                            HrEmployeeTeamAssignment e = new HrEmployeeTeamAssignment();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setEmployeeId(EMPLOYEE_ID);
                            e.setEmploymentId(EMPLOYMENT_ID);
                            e.setProductionTeamId(TEAM_ID);
                            e.setStartDate(today);
                            return e;
                        }),
                new WriteCase("hr_employment", true,
                        asObjectMapper(context.getBean(HrEmploymentMapper.class)), () -> {
                            HrEmployment e = new HrEmployment();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setEmployeeId(EMPLOYEE_ID);
                            e.setEmploymentNo("T0_AW_EMP00101");
                            e.setEmploymentType("LABOR_CONTRACT");
                            e.setSourceType("DIRECT");
                            e.setStartDate(today);
                            e.setSettlementPartyType("PERSON");
                            e.setSettlementPartyId(EMPLOYEE_ID);
                            return e;
                        }),
                new WriteCase("hr_org", true,
                        asObjectMapper(context.getBean(HrOrgMapper.class)), () -> {
                            HrOrg e = new HrOrg();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setOrgCode("T0_AW_ORG");
                            e.setOrgName("T0 审计写用例组织");
                            e.setOrgType("DEPARTMENT");
                            e.setEffectiveStart(today);
                            return e;
                        }),
                new WriteCase("hr_org_position", true,
                        asObjectMapper(context.getBean(HrOrgPositionMapper.class)), () -> {
                            HrOrgPosition e = new HrOrgPosition();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setOrgId(ORG_ID);
                            e.setPositionId(POSITION_ID);
                            e.setEffectiveStart(today);
                            return e;
                        }),
                new WriteCase("hr_job_level", true,
                        asObjectMapper(context.getBean(HrJobLevelMapper.class)), () -> {
                            HrJobLevel e = new HrJobLevel();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setLevelCode("T0_AW_LVL");
                            e.setLevelName("T0 审计写用例职级");
                            return e;
                        }),
                new WriteCase("hr_position", true,
                        asObjectMapper(context.getBean(HrPositionMapper.class)), () -> {
                            HrPosition e = new HrPosition();
                            e.setCompanyId(T0_COMPANY_ID);
                            e.setPositionCode("T0_AW_POS");
                            e.setPositionName("T0 审计写用例岗位");
                            return e;
                        }));
    }

    private static long number(Object value) {
        assertNotNull(value, "审计列取到 NULL，未按 BIGINT 落值");
        return ((Number) value).longValue();
    }

    /** 泛型擦除后按 Object 走 BaseMapper，避免 12 份同构样板；运行时语句仍由各自 mapper 接口解析 */
    @SuppressWarnings("unchecked")
    private static BaseMapper<Object> asObjectMapper(BaseMapper<?> mapper) {
        return (BaseMapper<Object>) mapper;
    }

    private static Long idOf(Object entity) {
        try {
            return (Long) entity.getClass().getMethod("getId").invoke(entity);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(entity.getClass().getSimpleName() + " 缺少 getId()", e);
        }
    }

}
