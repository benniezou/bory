package com.bory.purchase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.service.IPurchaseOrderService;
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
 * 采购订单接入统一编码引擎的集成测试
 * <p>
 * 验证 {@link IPurchaseOrderService#createOrder} 已切换到 BusinessNumberService：
 * 单号格式保持 PO-yyyyMM-5位流水，生成日志可按 business_id 反查订单。
 * 测试方法级事务结束后整体回滚，不污染开发库；手工运行：
 * <pre>mvn test -pl bory-admin -Dtest=PurchaseOrderNumberIT</pre>
 * 依赖：MySQL（aerps）已执行 sql/number_engine 下 01~03 脚本。
 *
 * @author bory
 */
@SpringBootTest
class PurchaseOrderNumberIT
{
    @Autowired
    private IPurchaseOrderService purchaseOrderService;

    @Autowired
    private PurchaseOrderMapper purchaseOrderMapper;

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
    void createOrder_shouldGeneratePoNoByEngineAndLogBusinessId()
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierId(1L);
        order.setOrderDate(LocalDate.now());
        order.setDeliveryDate(LocalDate.now().plusDays(7));

        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setMaterialId(1L);
        // unit_id 列非空且无默认值；取开发库中已有的计量单位ID占位（无外键约束）
        item.setUnitId(2126895581367791669L);
        item.setOrderQty(new BigDecimal("2"));
        item.setUnitPrice(new BigDecimal("10.00"));
        order.setItems(List.of(item));

        Long id = purchaseOrderService.createOrder(order);

        assertNotNull(id, "创建采购订单应返回雪花主键");
        PurchaseOrder saved = purchaseOrderMapper.selectById(id);
        assertNotNull(saved, "采购订单应已落库");
        assertTrue(saved.getPoNo().matches("^PO-\\d{6}-\\d{5}$"),
                "单号格式应为 PO-yyyyMM-5位流水，实际：" + saved.getPoNo());

        SysNumberLog logRow = numberLogMapper.selectOne(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getBusinessType, "PURCHASE_ORDER")
                .eq(SysNumberLog::getBusinessId, id));
        assertNotNull(logRow, "应由编码引擎写入生成日志并关联 business_id");
        assertEquals(saved.getPoNo(), logRow.getBusinessCode(), "日志中的编码应与订单号一致");
        assertEquals("PURCHASE_ORDER", logRow.getRuleCode(), "日志应记录实际使用的规则编码");
        assertNotNull(logRow.getRuleVersion(), "日志应记录规则版本");
    }
}
