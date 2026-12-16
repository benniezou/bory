package com.bory.web.controller.dataproc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.domain.AuthParam;
import com.bory.dataproc.domain.Dashboard;
import com.bory.dataproc.domain.DispatchFunction;
import com.bory.dataproc.domain.DispatchGroup;
import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.domain.DispatchSourceColumn;
import com.bory.dataproc.domain.DispatchSourceTable;
import com.bory.dataproc.domain.DispatchSqlTemplate;
import com.bory.dataproc.domain.DispatchSqlView;
import com.bory.dataproc.domain.DispatchStandard;
import com.bory.weaver.domain.WeaverApiToken;
import com.bory.web.controller.dataproc.auth.AuthCorpController;
import com.bory.web.controller.dataproc.auth.AuthDefinitionController;
import com.bory.web.controller.dataproc.auth.AuthInfoController;
import com.bory.web.controller.dataproc.auth.AuthParamController;
import com.bory.web.controller.dataproc.dashboard.DashboardController;
import com.bory.web.controller.dataproc.dispatch.DispatchFunctionController;
import com.bory.web.controller.dataproc.dispatch.DispatchGroupController;
import com.bory.web.controller.dataproc.dispatch.DispatchInfoController;
import com.bory.web.controller.dataproc.dispatch.DispatchSourceColumnController;
import com.bory.web.controller.dataproc.dispatch.DispatchSourceController;
import com.bory.web.controller.dataproc.dispatch.DispatchSourceTableController;
import com.bory.web.controller.dataproc.dispatch.DispatchStandardController;
import com.bory.web.controller.dataproc.sqldev.DispatchSqlTemplateController;
import com.bory.web.controller.dataproc.sqldev.DispatchSqlViewController;
import com.bory.web.controller.dataproc.weaver.WeaverApiTokenController;

import jakarta.validation.Valid;

/**
 * Q126/SEC-004：dataproc 域核心写接口 @Valid 绑定契约测试。
 * <p>
 * 逐控制器断言 add/edit 的 @RequestBody 形参带 @Valid（校验失败由
 * GlobalExceptionHandler 统一映射 code=400）；testConnection 例外——连接试算
 * 允许在未保存、编码/名称为空时调用，不得挂 bean 校验（JDBC 安全由服务层 JdbcUrlGuard 兜底）。
 */
class DataprocWriteEndpointValidBindingTest
{
    private static void assertValidOn(Class<?> controller, String method, Class<?> bodyType) throws Exception
    {
        Method m = controller.getMethod(method, bodyType);
        assertNotNull(m, controller.getSimpleName() + "." + method + " 不存在");
        boolean found = false;
        for (Parameter p : m.getParameters())
        {
            if (p.getType() == bodyType && p.isAnnotationPresent(Valid.class))
            {
                found = true;
            }
        }
        assertTrue(found, controller.getSimpleName() + "." + method + " 的 @RequestBody 应挂 @Valid");
    }

    @Test
    @DisplayName("Auth 系列 add/edit 挂 @Valid")
    void authControllers() throws Exception
    {
        assertValidOn(AuthCorpController.class, "add", AuthCorp.class);
        assertValidOn(AuthCorpController.class, "edit", AuthCorp.class);
        assertValidOn(AuthDefinitionController.class, "add", AuthDefinition.class);
        assertValidOn(AuthDefinitionController.class, "edit", AuthDefinition.class);
        assertValidOn(AuthInfoController.class, "add", AuthInfo.class);
        assertValidOn(AuthInfoController.class, "edit", AuthInfo.class);
        assertValidOn(AuthParamController.class, "add", AuthParam.class);
        assertValidOn(AuthParamController.class, "edit", AuthParam.class);
    }

    @Test
    @DisplayName("Dispatch 数据源/表/列 add/edit 挂 @Valid")
    void dispatchSourceControllers() throws Exception
    {
        assertValidOn(DispatchSourceController.class, "add", DispatchSource.class);
        assertValidOn(DispatchSourceController.class, "edit", DispatchSource.class);
        assertValidOn(DispatchSourceTableController.class, "add", DispatchSourceTable.class);
        assertValidOn(DispatchSourceTableController.class, "edit", DispatchSourceTable.class);
        assertValidOn(DispatchSourceColumnController.class, "add", DispatchSourceColumn.class);
        assertValidOn(DispatchSourceColumnController.class, "edit", DispatchSourceColumn.class);
    }

    @Test
    @DisplayName("SQL 模板/视图/标准 add/edit 挂 @Valid")
    void dispatchSqlControllers() throws Exception
    {
        assertValidOn(DispatchSqlTemplateController.class, "add", DispatchSqlTemplate.class);
        assertValidOn(DispatchSqlTemplateController.class, "edit", DispatchSqlTemplate.class);
        assertValidOn(DispatchSqlViewController.class, "add", DispatchSqlView.class);
        assertValidOn(DispatchSqlViewController.class, "edit", DispatchSqlView.class);
        assertValidOn(DispatchStandardController.class, "add", DispatchStandard.class);
        assertValidOn(DispatchStandardController.class, "edit", DispatchStandard.class);
    }

    @Test
    @DisplayName("既有 @Valid 端点不回退（防回归）")
    void previouslyCoveredEndpointsKeepValid() throws Exception
    {
        assertValidOn(DashboardController.class, "add", Dashboard.class);
        assertValidOn(DashboardController.class, "edit", Dashboard.class);
        assertValidOn(DispatchInfoController.class, "add", DispatchInfo.class);
        assertValidOn(DispatchInfoController.class, "edit", DispatchInfo.class);
        assertValidOn(DispatchFunctionController.class, "add", DispatchFunction.class);
        assertValidOn(DispatchFunctionController.class, "edit", DispatchFunction.class);
        assertValidOn(DispatchGroupController.class, "add", DispatchGroup.class);
        assertValidOn(DispatchGroupController.class, "edit", DispatchGroup.class);
        assertValidOn(WeaverApiTokenController.class, "add", WeaverApiToken.class);
        assertValidOn(WeaverApiTokenController.class, "edit", WeaverApiToken.class);
    }

    @Test
    @DisplayName("testConnection 不挂 bean @Valid：支持未保存实体试算，安全约束在服务层")
    void testConnectionStaysUnvalidated() throws Exception
    {
        Method m = DispatchSourceController.class.getMethod("testConnection", DispatchSource.class);
        for (Parameter p : m.getParameters())
        {
            assertFalse(p.isAnnotationPresent(Valid.class),
                    "testConnection 挂 @Valid 会阻断保存前的连接试算");
        }
    }
}
