package com.bory.dataproc.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.domain.dto.TransformRequest;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Q126/SEC-004：dataproc 域核心写接口入参校验契约单测。
 * <p>
 * 控制器 add/edit 端点已补 @Valid（bory-admin dataproc 控制器），此处逐实体断言
 * 约束元数据确实生效——校验失败时给出中文业务提示（GlobalExceptionHandler 会映射为
 * code=400 的业务错误，见 bory-framework GlobalExceptionHandlerValidationMappingTest）。
 */
class DataprocWriteValidationContractTest
{
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp()
    {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown()
    {
        if (factory != null)
        {
            factory.close();
        }
    }

    private static Set<String> messages(Object bean)
    {
        return validator.validate(bean).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    private static void assertViolation(Object bean, String expectedMessage)
    {
        assertTrue(messages(bean).contains(expectedMessage),
                "期望违规提示 [" + expectedMessage + "]，实际: " + messages(bean));
    }

    private static void assertClean(Object bean)
    {
        assertEquals(0, validator.validate(bean).size(),
                "合法对象不应触发违规: " + messages(bean));
    }

    // ---------- AuthCorp ----------

    private static AuthCorp corp(String name, String corpId)
    {
        AuthCorp c = new AuthCorp();
        c.setCorpName(name);
        c.setCorpId(corpId);
        return c;
    }

    @Test
    @DisplayName("AuthCorp: 公司名称/企业标识为空 → 校验违规")
    void authCorpRequired()
    {
        assertViolation(corp(null, "cid"), "公司名称不能为空");
        assertViolation(corp("某某公司", ""), "三方平台企业标识不能为空");
        assertClean(corp("某某公司", "cid123"));
    }

    // ---------- AuthDefinition ----------

    private static AuthDefinition definition(String apiName, Long appId, String method)
    {
        AuthDefinition d = new AuthDefinition();
        d.setApiName(apiName);
        d.setAppId(appId);
        d.setRequestMethod(method);
        return d;
    }

    @Test
    @DisplayName("AuthDefinition: 名称/所属应用必填，请求方式限定枚举")
    void authDefinitionRequired()
    {
        assertViolation(definition(null, null, "GET"), "接口名称不能为空");
        assertViolation(definition("查询", null, "GET"), "所属应用不能为空");
        assertViolation(definition("查询", 1L, "FETCH"), "请求方式只支持 GET/POST/PUT/DELETE/PATCH");
        assertClean(definition("查询", 1L, "post"));
        // 级联：@Valid 在 List 类型参数上，子参数项违规同样上浮
        AuthDefinition withBadParam = definition("查询", 1L, "GET");
        withBadParam.setApiParamList(java.util.List.of(new AuthParam()));
        assertViolation(withBadParam, "参数名称不能为空");
    }

    // ---------- AuthParam ----------

    @Test
    @DisplayName("AuthParam: 参数名称必填")
    void authParamRequired()
    {
        AuthParam p = new AuthParam();
        assertViolation(p, "参数名称不能为空");
        p.setParamName("token");
        assertClean(p);
    }

    // ---------- AuthInfo ----------

    @Test
    @DisplayName("AuthInfo: 应用名称/应用Key必填，secret 不参与必填校验(编辑可不带)")
    void authInfoRequired()
    {
        AuthInfo a = new AuthInfo();
        assertViolation(a, "应用名称不能为空");
        assertViolation(a, "应用Key不能为空");
        a.setAppName("OA");
        a.setAppKey("key-1");
        assertClean(a);
    }

    // ---------- DispatchSource ----------

    private static DispatchSource source(String code, String name, Integer port, Integer poolMax)
    {
        DispatchSource s = new DispatchSource();
        s.setCode(code);
        s.setName(name);
        s.setPort(port);
        s.setPoolMaxSize(poolMax);
        return s;
    }

    @Test
    @DisplayName("DispatchSource: 编码/名称必填，端口与连接池范围受限")
    void dispatchSourceRequired()
    {
        assertViolation(source(null, "主库", 3306, 10), "数据源编码不能为空");
        assertViolation(source("master", null, 3306, 10), "数据源名称不能为空");
        assertViolation(source("master", "主库", 70000, 10), "端口号不能大于65535");
        assertViolation(source("master", "主库", 3306, 0), "最大连接数不能小于1");
        assertClean(source("master", "主库", 3306, 20));
    }

    // ---------- DispatchSourceTable ----------

    private static DispatchSourceTable table(Long sourceId, String code, String name, String direction)
    {
        DispatchSourceTable t = new DispatchSourceTable();
        t.setSourceId(sourceId);
        t.setCode(code);
        t.setName(name);
        t.setSyncDirection(direction);
        return t;
    }

    @Test
    @DisplayName("DispatchSourceTable: 数据源/模块/表名必填，同步方向限定 I/O/B")
    void dispatchSourceTableRequired()
    {
        assertViolation(table(null, "cust", "客户表", "I"), "数据源不能为空");
        assertViolation(table(1L, "", "客户表", "I"), "模块编码不能为空");
        assertViolation(table(1L, "cust", null, "I"), "表显示名称不能为空");
        assertViolation(table(1L, "cust", "客户表", "X"), "同步方向只支持 I(导入)/O(导出)/B(双向)");
        assertClean(table(1L, "cust", "客户表", "b"));
    }

    // ---------- DispatchSourceColumn ----------

    @Test
    @DisplayName("DispatchSourceColumn: 数据源表/源列名/显示名称必填")
    void dispatchSourceColumnRequired()
    {
        DispatchSourceColumn c = new DispatchSourceColumn();
        assertViolation(c, "数据源表不能为空");
        assertViolation(c, "源列名不能为空");
        assertViolation(c, "列显示名称不能为空");
        c.setTableId(1L);
        c.setCode("cust_no");
        c.setName("客户编号");
        assertClean(c);
    }

    // ---------- DispatchSqlTemplate / DispatchSqlView / DispatchStandard ----------

    @Test
    @DisplayName("DispatchSqlTemplate: 模板名称与SQL语句必填")
    void sqlTemplateRequired()
    {
        DispatchSqlTemplate t = new DispatchSqlTemplate();
        assertViolation(t, "模板名称不能为空");
        assertViolation(t, "SQL语句不能为空");
        t.setName("对账");
        t.setSqlContent("select 1");
        assertClean(t);
    }

    @Test
    @DisplayName("DispatchSqlView: 视图名称必填(SQL 允许草稿为空)")
    void sqlViewRequired()
    {
        DispatchSqlView v = new DispatchSqlView();
        assertViolation(v, "视图名称不能为空");
        v.setName("v_order");
        assertClean(v);
    }

    @Test
    @DisplayName("DispatchStandard: 标准项名称必填")
    void standardRequired()
    {
        DispatchStandard s = new DispatchStandard();
        assertViolation(s, "标准项名称不能为空");
        s.setName("客户主数据");
        assertClean(s);
    }

    // ---------- TransformRequest (preview 为只读试算，不新增强制约束) ----------

    @Test
    @DisplayName("TransformRequest: 向导未保存预览允许无 mappingId，无强制违规")
    void transformRequestNoHardConstraint()
    {
        assertClean(new TransformRequest());
    }
}
