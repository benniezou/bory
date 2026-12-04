package com.bory.purchase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.purchase.mapper.PurchaseRequisitionItemMapper;
import com.bory.purchase.mapper.PurchaseRequisitionMapper;
import com.bory.purchase.service.IPurchaseRequisitionService;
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
 * 采购申请接入统一编码引擎的集成测试
 * <p>
 * 验证 {@link IPurchaseRequisitionService#insertRequisition} 已切换到 BusinessNumberService：
 * 申请单号保持 PR-yyyyMM-5位流水，生成日志可按 business_id 反查申请单。
 * 测试方法级事务结束后整体回滚，不污染开发库；手工运行：
 * <pre>mvn test -pl bory-admin -Dtest=PurchaseRequisitionNumberIT</pre>
 * 依赖：MySQL（aerps）已执行 sql/number_engine 下 01~03 脚本。
 *
 * @author bory
 */
@SpringBootTest
class PurchaseRequisitionNumberIT
{
    /** 物料（material.status = 0 且未删除），作为申请明细 */
    private static final Long MATERIAL_ID = 2126896019760640068L;

    /** 计量单位（sys_dict_data dict_code），申请明细单位列非空 */
    private static final Long UNIT_ID = 2126895581367791669L;

    @Autowired
    private IPurchaseRequisitionService requisitionService;

    @Autowired
    private PurchaseRequisitionMapper requisitionMapper;

    @Autowired
    private PurchaseRequisitionItemMapper requisitionItemMapper;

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
    void insertRequisition_shouldGeneratePrNoByEngineAndLogBusinessId()
    {
        PurchaseRequisition requisition = new PurchaseRequisition();
        PurchaseRequisitionItem item = new PurchaseRequisitionItem();
        item.setMaterialId(MATERIAL_ID);
        item.setUnitId(UNIT_ID);
        item.setApplyQty(new BigDecimal("5"));
        requisition.setItems(new ArrayList<>(List.of(item)));

        requisitionService.insertRequisition(requisition);

        assertNotNull(requisition.getId(), "创建采购申请应返回雪花主键");
        assertTrue(requisition.getPrNo().matches("^PR-\\d{6}-\\d{5}$"),
                "申请单号格式应为 PR-yyyyMM-5位流水，实际：" + requisition.getPrNo());
        assertEquals("1", requisition.getSourceType(), "未指定来源时应默认为手工申请（1）");

        PurchaseRequisition saved = requisitionMapper.selectById(requisition.getId());
        assertNotNull(saved, "采购申请应已落库");
        assertEquals(requisition.getPrNo(), saved.getPrNo(), "落库单号应与取号结果一致");

        List<PurchaseRequisitionItem> savedItems = requisitionItemMapper.selectList(
                Wrappers.<PurchaseRequisitionItem>lambdaQuery()
                        .eq(PurchaseRequisitionItem::getPrId, requisition.getId()));
        assertEquals(1, savedItems.size(), "申请明细应随表头一并落库");

        SysNumberLog logRow = numberLogMapper.selectOne(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getBusinessType, "PURCHASE_REQUISITION")
                .eq(SysNumberLog::getBusinessId, requisition.getId()));
        assertNotNull(logRow, "应由编码引擎写入生成日志并关联 business_id");
        assertEquals(saved.getPrNo(), logRow.getBusinessCode(), "日志中的编码应与申请单号一致");
        assertEquals("PURCHASE_REQUISITION", logRow.getRuleCode(), "日志应记录实际使用的规则编码");
        assertNotNull(logRow.getRuleVersion(), "日志应记录规则版本");
    }
}
