package com.bory.web.controller.production.esop;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import com.bory.sop.controller.SopStandardController;
import com.bory.web.controller.md.material.MaterialController;
import com.bory.web.controller.production.order.ProductionOrderController;
import com.bory.web.controller.site.SiteController;

/**
 * FE-02/FE-03 跨模块只读选择器权限契约守卫：
 * 仅持 ESOP 页面权限的角色可读物料选项、生产地点选择器与生产订单只读上下文；
 * 规则表单可读 SOP 主档/版本/详情；其他端点与写端点不得据此扩大授权。
 */
class EsopSelectorPermissionContractTest
{
    private static final String MATCH_QUERY = "mes:esop:match:query";
    private static final String RULE_LIST = "mes:esop:rule:list";
    private static final String REPLAY_QUERY = "mes:esop:replay:query";

    @Test
    void matchPageCanReadSelectorsAndOrderContext()
    {
        allows(MaterialController.class, "options", "material:info:list", MATCH_QUERY);
        allows(SiteController.class, "selectable", "site:info:list", MATCH_QUERY);
        allows(ProductionOrderController.class, "list", "production:order:list", MATCH_QUERY);
        allows(ProductionOrderController.class, "getInfo", "production:order:query", MATCH_QUERY);
    }

    @Test
    void rulePageCanReadSelectorsAndSopOptions()
    {
        allows(MaterialController.class, "options", "material:info:list", RULE_LIST);
        allows(SiteController.class, "selectable", "site:info:list", RULE_LIST);
        allows(SopStandardController.class, "list", "sop:standard:list", RULE_LIST);
        allows(SopStandardController.class, "versions", "sop:standard:list", RULE_LIST);
        allows(SopStandardController.class, "detail", "sop:standard:query", RULE_LIST, REPLAY_QUERY);
    }

    @Test
    void selectorAliasesDoNotExpandOtherEndpoints()
    {
        noEsopAlias(MaterialController.class,
                "list", "export", "importData", "importTemplate", "getInfo", "add", "edit",
                "changeStatus", "approve", "remove", "categoryOptions", "duplicates");
        noEsopAlias(SiteController.class,
                "tree", "meta", "domains", "selectableById", "references", "export", "importData",
                "importTemplate", "getInfo", "add", "edit", "move", "changeStatus", "remove",
                "listUsages", "saveUsages", "listLogs");
        noEsopAlias(ProductionOrderController.class,
                "trace", "stateLogs", "add", "edit", "remove", "release", "pick", "report",
                "complete", "cancel", "pause", "resume", "close", "workshopLoad");
    }

    @Test
    void ruleAliasDoesNotExpandOtherSopEndpoints()
    {
        noRuleAlias(SopStandardController.class,
                "add", "edit", "changeStatus", "createVersion", "versionDetail", "saveSteps",
                "saveMedias", "updateVersionAttrs", "submit", "review", "publish", "suspend",
                "resume", "retire", "content", "reviews");
    }

    private static PreAuthorize auth(Class<?> type, String methodName)
    {
        for (Method method : type.getDeclaredMethods())
        {
            if (method.getName().equals(methodName))
            {
                PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
                assertNotNull(preAuthorize, type.getSimpleName() + "#" + methodName + " 缺少 @PreAuthorize");
                return preAuthorize;
            }
        }
        throw new AssertionError(type.getSimpleName() + "#" + methodName + " 不存在");
    }

    private static void allows(Class<?> type, String methodName, String... perms)
    {
        String expr = auth(type, methodName).value();
        for (String perm : perms)
        {
            assertTrue(expr.contains("'" + perm + "'"),
                    type.getSimpleName() + "#" + methodName + " 缺少权限 " + perm + "，实际=" + expr);
        }
    }

    private static void noEsopAlias(Class<?> type, String... methodNames)
    {
        for (String methodName : methodNames)
        {
            String expr = auth(type, methodName).value();
            assertFalse(expr.contains("esop"),
                    type.getSimpleName() + "#" + methodName + " 不应获得 ESOP 别名，实际=" + expr);
        }
    }

    private static void noRuleAlias(Class<?> type, String... methodNames)
    {
        for (String methodName : methodNames)
        {
            String expr = auth(type, methodName).value();
            assertFalse(expr.contains("'" + RULE_LIST + "'"),
                    type.getSimpleName() + "#" + methodName + " 不应获得规则页别名，实际=" + expr);
        }
    }
}
