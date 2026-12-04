package com.bory.sales;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.customer.domain.Customer;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.domain.SalesOrderLine;
import com.bory.sales.mapper.SalesOrderMapper;
import com.bory.sales.service.ISalesOrderService;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.number.domain.SysNumberLog;
import com.bory.system.number.mapper.SysNumberLogMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 销售订单接入统一编码引擎的集成测试
 * <p>
 * 验证 {@link ISalesOrderService#createOrder} 已切换到 BusinessNumberService：
 * 单号格式保持 SO-yyyyMM-5位流水，生成日志可按 business_id 反查订单。
 * 客户/仓库/物料取开发库中已有的正常数据；测试方法级事务结束后整体回滚，不污染开发库。
 * 手工运行：
 * <pre>mvn test -pl bory-admin -Dtest=SalesOrderNumberIT</pre>
 * 依赖：MySQL（aerps）已执行 sql/number_engine 下 01~03 脚本，且库中存在正常客户/启用仓库/正常物料。
 *
 * @author bory
 */
@SpringBootTest
class SalesOrderNumberIT
{
    @Autowired
    private ISalesOrderService salesOrderService;

    @Autowired
    private SalesOrderMapper salesOrderMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private SysNumberLogMapper numberLogMapper;

    @Test
    @Transactional
    void createOrder_shouldGenerateSoNoByEngineAndLogBusinessId()
    {
        Customer customer = customerMapper.selectOne(Wrappers.<Customer>lambdaQuery()
                .eq(Customer::getStatus, "0").last("LIMIT 1"));
        Site site = siteMapper.selectOne(Wrappers.<Site>lambdaQuery()
                .eq(Site::getStatus, "ENABLED").last("LIMIT 1"));
        Material material = materialMapper.selectOne(Wrappers.<Material>lambdaQuery()
                .eq(Material::getStatus, "0").isNotNull(Material::getBaseUnitId).last("LIMIT 1"));
        assertNotNull(customer, "集成测试前置：开发库需存在正常状态客户");
        assertNotNull(site, "集成测试前置：开发库需存在启用状态仓库");
        assertNotNull(material, "集成测试前置：开发库需存在正常状态且已配计量单位的物料");

        SalesOrder order = new SalesOrder();
        order.setCustomerId(customer.getId());
        order.setWarehouseSiteId(site.getId());

        SalesOrderLine line = new SalesOrderLine();
        line.setMaterialId(material.getId());
        line.setOrderQty(new BigDecimal("1"));
        line.setUnitPriceExclTax(new BigDecimal("10.00"));
        order.setLines(List.of(line));

        Long id = salesOrderService.createOrder(order, "IT");

        assertNotNull(id, "创建销售订单应返回雪花主键");
        SalesOrder saved = salesOrderMapper.selectById(id);
        assertNotNull(saved, "销售订单应已落库");
        assertTrue(saved.getOrderNo().matches("^SO-\\d{6}-\\d{5}$"),
                "单号格式应为 SO-yyyyMM-5位流水，实际：" + saved.getOrderNo());

        SysNumberLog logRow = numberLogMapper.selectOne(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getBusinessType, "SALES_ORDER")
                .eq(SysNumberLog::getBusinessId, id));
        assertNotNull(logRow, "应由编码引擎写入生成日志并关联 business_id");
        assertEquals(saved.getOrderNo(), logRow.getBusinessCode(), "日志中的编码应与订单号一致");
        assertEquals("SALES_ORDER", logRow.getRuleCode(), "日志应记录实际使用的规则编码");
        assertNotNull(logRow.getRuleVersion(), "日志应记录规则版本");
    }
}
