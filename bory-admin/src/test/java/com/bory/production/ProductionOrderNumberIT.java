package com.bory.production;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.production.domain.MrpPurchaseSuggestion;
import com.bory.production.domain.ProductionOrder;
import com.bory.production.domain.ProductionOrderMaterial;
import com.bory.production.domain.ProductionWorkReport;
import com.bory.production.domain.vo.MoReleaseResultVO;
import com.bory.production.mapper.ProductionOrderMapper;
import com.bory.production.service.IProductionOrderService;
import com.bory.system.number.domain.SysNumberLog;
import com.bory.system.number.mapper.SysNumberLogMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

/**
 * 生产工单接入统一编码引擎的集成测试
 * <p>
 * 验证 {@link IProductionOrderService} 的三条取号路径已切换到 BusinessNumberService：
 * 工单（MO）、报工单（RPT）、锁料缺口生成的 MRP 采购建议（MRP），
 * 单号格式与生成日志的 business_id 反查都保持可用。
 * 测试方法级事务结束后整体回滚，不污染开发库；手工运行：
 * <pre>mvn test -pl bory-admin -Dtest=ProductionOrderNumberIT</pre>
 * 依赖：MySQL（aerps）已执行 sql/number_engine 下 01~03 脚本。
 *
 * @author bory
 */
@SpringBootTest
class ProductionOrderNumberIT
{
    /** 产出物料（material.status = 0 且未删除），作为工单产出物料 */
    private static final Long PRODUCT_ID = 2126896019790001163L;

    /** 有库存的原材料（inv_balance.available_qty > 0），作为可锁料场景的用料 */
    private static final Long COMPONENT_WITH_STOCK_ID = 2126896019777417620L;

    /** 0060442（material.status = 0、未删除且无库存），用于触发锁料缺口建议 */
    private static final Long COMPONENT_NO_STOCK_ID = 2126896019760640068L;

    /** 厂区1（site.primary_usage = WAREHOUSE），下达锁料指定仓库 */
    private static final Long WAREHOUSE_SITE_ID = 9124L;

    private static final String OPERATOR = "it-tester";

    @Autowired
    private IProductionOrderService productionOrderService;

    @Autowired
    private ProductionOrderMapper moMapper;

    @Autowired
    private SysNumberLogMapper numberLogMapper;

    @BeforeEach
    void setUpSecurityContext()
    {
        SysUser user = new SysUser();
        user.setUserId(1L);
        LoginUser loginUser = new LoginUser(1L, 1L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void createMo_shouldGenerateMoNoByEngineAndLogBusinessId()
    {
        Long moId = productionOrderService.createMo(newMo(COMPONENT_WITH_STOCK_ID), OPERATOR);

        assertNotNull(moId, "创建生产工单应返回雪花主键");
        ProductionOrder saved = moMapper.selectById(moId);
        assertNotNull(saved, "生产工单应已落库");
        assertTrue(saved.getMoNo().matches("^MO-\\d{6}-\\d{5}$"),
                "工单号格式应为 MO-yyyyMM-5位流水，实际：" + saved.getMoNo());
        assertEquals("MANUAL", saved.getSourceType(), "手工建单来源类型应为 MANUAL");

        SysNumberLog logRow = numberLogBy("PRODUCTION_ORDER", moId);
        assertNotNull(logRow, "应由编码引擎写入生成日志并关联 business_id");
        assertEquals(saved.getMoNo(), logRow.getBusinessCode(), "日志中的编码应与工单号一致");
        assertEquals("PRODUCTION_ORDER", logRow.getRuleCode(), "日志应记录实际使用的规则编码");
        assertNotNull(logRow.getRuleVersion(), "日志应记录规则版本");
    }

    @Test
    @Transactional
    void reportWork_shouldGenerateReportNoByEngineAndLogBusinessId()
    {
        Long moId = productionOrderService.createMo(newMo(COMPONENT_WITH_STOCK_ID), OPERATOR);
        assertNotNull(moId);
        // 报工要求工单已下达；这里直接改状态，避免依赖锁料与库存准备
        ProductionOrder statusUpdate = new ProductionOrder();
        statusUpdate.setId(moId);
        statusUpdate.setMoStatus("RELEASED");
        statusUpdate.setUpdateBy(OPERATOR);
        moMapper.updateById(statusUpdate);

        ProductionWorkReport report = new ProductionWorkReport();
        report.setMoId(moId);
        report.setQualifiedQty(new BigDecimal("3"));
        report.setScrapQty(BigDecimal.ZERO);
        productionOrderService.reportWork(report, OPERATOR);

        assertNotNull(report.getId(), "报工单主键应由服务端预生成");
        assertTrue(report.getReportNo().matches("^RPT-\\d{6}-\\d{5}$"),
                "报工单号格式应为 RPT-yyyyMM-5位流水，实际：" + report.getReportNo());

        SysNumberLog logRow = numberLogBy("WORK_REPORT", report.getId());
        assertNotNull(logRow, "报工单应写入生成日志并关联 business_id");
        assertEquals(report.getReportNo(), logRow.getBusinessCode(), "日志中的编码应与报工单号一致");
        assertEquals("WORK_REPORT", logRow.getRuleCode(), "日志应记录实际使用的规则编码");
    }

    @Test
    @Transactional
    void releaseMo_shouldGenerateMrpSuggestionNoByEngineAndLogBusinessId()
    {
        Long moId = productionOrderService.createMo(newMo(COMPONENT_NO_STOCK_ID), OPERATOR);
        assertNotNull(moId);

        MoReleaseResultVO result = productionOrderService.releaseMo(moId, WAREHOUSE_SITE_ID, OPERATOR);

        assertFalse(result.getSuggestions().isEmpty(), "无库存用料下达后应生成 MRP 采购建议");
        MrpPurchaseSuggestion suggestion = result.getSuggestions().get(0);
        assertNotNull(suggestion.getId(), "建议单主键应由服务端预生成");
        assertTrue(suggestion.getSuggestionNo().matches("^MRP-\\d{6}-\\d{5}$"),
                "建议单号格式应为 MRP-yyyyMM-5位流水，实际：" + suggestion.getSuggestionNo());

        SysNumberLog logRow = numberLogBy("MRP_SUGGESTION", suggestion.getId());
        assertNotNull(logRow, "MRP 建议应写入生成日志并关联 business_id");
        assertEquals(suggestion.getSuggestionNo(), logRow.getBusinessCode(), "日志中的编码应与建议单号一致");
        assertEquals("MRP_SUGGESTION", logRow.getRuleCode(), "日志应记录实际使用的规则编码");
    }

    private SysNumberLog numberLogBy(String businessType, Long businessId)
    {
        return numberLogMapper.selectOne(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getBusinessType, businessType)
                .eq(SysNumberLog::getBusinessId, businessId));
    }

    private ProductionOrder newMo(Long componentMaterialId)
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setProductId(PRODUCT_ID);
        mo.setPlanQty(new BigDecimal("10"));
        mo.setPlanStartDate(LocalDate.now());
        mo.setPlanEndDate(LocalDate.now().plusDays(3));

        ProductionOrderMaterial line = new ProductionOrderMaterial();
        line.setMaterialId(componentMaterialId);
        line.setUnitUsageQty(new BigDecimal("1"));
        mo.setMaterials(new ArrayList<>(List.of(line)));
        return mo;
    }
}
