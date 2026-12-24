package com.bory.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * A-01 模块边界架构守护：按真实包名断言技术底座/公共模块不被业务反向依赖。
 *
 * <p>注意 bory-erp 的包名是 com.bory.{customer,inventory,purchase,sales}，
 * 不存在 com.bory.erp；bory-plm 是 com.bory.{pm,material}；bory-pmc 含 com.bory.outsource；
 * bory-fms 含 com.bory.exchange；bory-dataproc 含 com.bory.weaver。</p>
 */
class BoryArchitectureGuardTest
{
    /** 业务模块顶层包（对应 bory-crm/scm/erp/mes/pmc/qms/plm/gad/hrm/fms/dms） */
    private static final String[] BUSINESS_PACKAGES = {
            "com.bory.crm..",
            "com.bory.scm..",
            "com.bory.customer..",
            "com.bory.inventory..",
            "com.bory.purchase..",
            "com.bory.sales..",
            "com.bory.mes..",
            "com.bory.pmc..",
            "com.bory.outsource..",
            "com.bory.qms..",
            "com.bory.pm..",
            "com.bory.material..",
            "com.bory.gad..",
            "com.bory.hrm..",
            "com.bory.fms..",
            "com.bory.exchange..",
            "com.bory.dms.."
    };

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses()
    {
        classes = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.bory");
    }

    private static long countClassesIn(String packagePrefix)
    {
        String prefix = packagePrefix.endsWith("..")
                ? packagePrefix.substring(0, packagePrefix.length() - 2)
                : packagePrefix;
        return classes.stream()
                .filter(c -> c.getPackageName().equals(prefix) || c.getPackageName().startsWith(prefix + "."))
                .count();
    }

    private static void assertNoDependency(String subjectPackage, String[] forbiddenPackages, String reason)
    {
        assertTrue(countClassesIn(subjectPackage) > 0,
                "守卫失效：" + subjectPackage + " 未导入任何类，规则将空转通过");
        noClasses()
                .that().resideInAPackage(subjectPackage)
                .should().dependOnClassesThat().resideInAnyPackage(forbiddenPackages)
                .because(reason)
                .check(classes);
    }

    @Test
    void importedClassesCoverEveryGuardedModule()
    {
        for (String pkg : new String[] {
                "com.bory.common..", "com.bory.system..", "com.bory.framework..", "com.bory.quartz..",
                "com.bory.dataproc..", "com.bory.print..", "com.bory.dms..", "com.bory.crm..",
                "com.bory.scm.."})
        {
            assertTrue(countClassesIn(pkg) > 0, "包 " + pkg + " 未导入任何生产类");
        }
    }

    @Test
    void commonMustNotDependOnAnyOtherBoryModule()
    {
        assertNoDependency("com.bory.common..", new String[] {
                "com.bory.system..", "com.bory.framework..", "com.bory.quartz..",
                "com.bory.dataproc..", "com.bory.weaver..", "com.bory.print..",
                "com.bory.web..",
                "com.bory.crm..", "com.bory.scm..", "com.bory.customer..",
                "com.bory.inventory..", "com.bory.purchase..", "com.bory.sales..",
                "com.bory.mes..", "com.bory.pmc..", "com.bory.outsource..",
                "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..",
                "com.bory.exchange..", "com.bory.dms.."
        }, "bory-common 是公共底座，禁止反向依赖任何技术/业务模块");
    }

    @Test
    void systemMustNotDependOnBusinessModules()
    {
        assertNoDependency("com.bory.system..", new String[] {
                "com.bory.framework..", "com.bory.quartz..", "com.bory.dataproc..",
                "com.bory.weaver..", "com.bory.print..", "com.bory.web..",
                "com.bory.crm..", "com.bory.scm..", "com.bory.customer..",
                "com.bory.inventory..", "com.bory.purchase..", "com.bory.sales..",
                "com.bory.mes..", "com.bory.pmc..", "com.bory.outsource..",
                "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..",
                "com.bory.exchange..", "com.bory.dms.."
        }, "bory-system 只依赖 bory-common，禁止依赖框架/业务模块");
    }

    @Test
    void frameworkMustNotDependOnBusinessModules()
    {
        assertNoDependency("com.bory.framework..", new String[] {
                "com.bory.quartz..", "com.bory.dataproc..", "com.bory.weaver..",
                "com.bory.print..", "com.bory.web..",
                "com.bory.crm..", "com.bory.scm..", "com.bory.customer..",
                "com.bory.inventory..", "com.bory.purchase..", "com.bory.sales..",
                "com.bory.mes..", "com.bory.pmc..", "com.bory.outsource..",
                "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..",
                "com.bory.exchange..", "com.bory.dms.."
        }, "bory-framework 依赖 bory-system/bory-common，禁止依赖业务模块");
    }

    @Test
    void quartzMustNotDependOnBusinessModules()
    {
        assertNoDependency("com.bory.quartz..", new String[] {
                "com.bory.framework..", "com.bory.print..", "com.bory.web..",
                "com.bory.crm..", "com.bory.scm..", "com.bory.customer..",
                "com.bory.inventory..", "com.bory.purchase..", "com.bory.sales..",
                "com.bory.mes..", "com.bory.pmc..", "com.bory.outsource..",
                "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..",
                "com.bory.exchange..", "com.bory.dms.."
        }, "bory-quartz 只依赖 bory-common/bory-dataproc，禁止依赖业务模块");
    }

    @Test
    void dataprocMustNotDependOnBusinessModules()
    {
        assertNoDependency("com.bory.dataproc..", new String[] {
                "com.bory.framework..", "com.bory.quartz..", "com.bory.print..",
                "com.bory.web..",
                "com.bory.crm..", "com.bory.scm..", "com.bory.customer..",
                "com.bory.inventory..", "com.bory.purchase..", "com.bory.sales..",
                "com.bory.mes..", "com.bory.pmc..", "com.bory.outsource..",
                "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..",
                "com.bory.exchange..", "com.bory.dms.."
        }, "bory-dataproc 只依赖 bory-common/bory-system，禁止依赖业务模块");
    }

    @Test
    void printMustNotDependOnBusinessModules()
    {
        assertNoDependency("com.bory.print..", new String[] {
                "com.bory.framework..", "com.bory.quartz..", "com.bory.dataproc..",
                "com.bory.weaver..", "com.bory.web..",
                "com.bory.crm..", "com.bory.scm..", "com.bory.customer..",
                "com.bory.inventory..", "com.bory.purchase..", "com.bory.sales..",
                "com.bory.mes..", "com.bory.pmc..", "com.bory.outsource..",
                "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..",
                "com.bory.exchange..", "com.bory.dms.."
        }, "bory-print 只依赖 bory-common/bory-system，禁止依赖业务模块");
    }

    @Test
    void dmsMustNotDependOnBusinessModules()
    {
        assertNoDependency("com.bory.dms..", new String[] {
                "com.bory.framework..", "com.bory.system..", "com.bory.quartz..",
                "com.bory.dataproc..", "com.bory.weaver..", "com.bory.print..",
                "com.bory.web..",
                "com.bory.crm..", "com.bory.scm..", "com.bory.customer..",
                "com.bory.inventory..", "com.bory.purchase..", "com.bory.sales..",
                "com.bory.mes..", "com.bory.pmc..", "com.bory.outsource..",
                "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..",
                "com.bory.exchange.."
        }, "bory-dms 只依赖 bory-common，禁止依赖业务模块");
    }

    @Test
    void crmMustNotDependOnErpOrDownstreamBusinessModules()
    {
        assertNoDependency("com.bory.crm..", new String[] {
                "com.bory.customer..", "com.bory.inventory..", "com.bory.purchase..",
                "com.bory.sales..", "com.bory.scm..", "com.bory.mes..", "com.bory.pmc..",
                "com.bory.outsource..", "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.fms..", "com.bory.exchange..", "com.bory.print..",
                "com.bory.framework..", "com.bory.quartz..", "com.bory.dataproc..",
                "com.bory.weaver..", "com.bory.web.."
        }, "bory-crm 是销售上游，禁止依赖 ERP/SCM 及下游业务模块");
    }

    @Test
    void supplierBankCryptoPackageIsOnlyUsedByScmAndWebEntry()
    {
        assertTrue(countClassesIn("com.bory.scm.supplier.bank..") > 0,
                "包 com.bory.scm.supplier.bank.. 未导入任何类，规则将空转通过");
        noClasses()
                .that().resideOutsideOfPackages("com.bory.scm..", "com.bory.web..")
                .should().dependOnClassesThat().resideInAPackage("com.bory.scm.supplier.bank..")
                .because("供应商银行账号加解密仅限 SCM 域内部与 web 入口层使用，其它模块不得直接依赖")
                .check(classes);
    }

    @Test
    void scmMustNotDependOnCrmErpOrDownstreamBusinessModules()
    {
        assertNoDependency("com.bory.scm..", new String[] {
                "com.bory.crm..", "com.bory.customer..", "com.bory.inventory..",
                "com.bory.purchase..", "com.bory.sales..", "com.bory.mes..", "com.bory.pmc..",
                "com.bory.outsource..", "com.bory.qms..", "com.bory.pm..", "com.bory.material..",
                "com.bory.gad..", "com.bory.hrm..", "com.bory.fms..", "com.bory.exchange..",
                "com.bory.dms..", "com.bory.print..", "com.bory.framework..", "com.bory.quartz..",
                "com.bory.dataproc..", "com.bory.weaver..", "com.bory.web.."
        }, "bory-scm 是供应商上游，禁止依赖 CRM/ERP 及下游业务模块");
    }
}
