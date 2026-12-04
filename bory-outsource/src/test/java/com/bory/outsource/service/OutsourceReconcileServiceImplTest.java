package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsCostRecord;
import com.bory.outsource.domain.OsReconcileStatement;
import com.bory.outsource.domain.dto.OsStatementGenerateDTO;
import com.bory.outsource.domain.dto.OsStatementInvoiceDTO;
import com.bory.outsource.domain.dto.OsStatementPayDTO;
import com.bory.outsource.domain.vo.OsStatementDetailVO;
import com.bory.outsource.mapper.OsCostRecordMapper;
import com.bory.outsource.mapper.OsReconcileStatementMapper;
import com.bory.outsource.service.impl.OutsourceReconcileServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/**
 * 月度对账服务单测：费用汇总、账期唯一、确认金额校验、开票与付款状态机、详情/分页。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceReconcileServiceImplTest
{
    private final List<OsCostRecord> unreconciled = new ArrayList<>();
    private final List<OsCostRecord> statementCosts = new ArrayList<>();
    private final List<OsReconcileStatement> inserted = new ArrayList<>();
    private final Map<Long, OsCostRecord> costUpdates = new LinkedHashMap<>();
    private boolean existingStatement;
    private boolean duplicateOnInsert;
    private boolean duplicateWrongKey;
    private Object pageWrapper;

    private Supplier supplier;
    private OsReconcileStatement statement;
    private OutsourceReconcileServiceImpl service;

    private static BigDecimal d(String value)
    {
        return new BigDecimal(value);
    }

    private static void assertAmount(String expected, BigDecimal actual)
    {
        assertEquals(0, d(expected).compareTo(actual), "期望 " + expected + " 实际 " + actual);
    }

    private static OsCostRecord cost(Long id, String feeType, String amount)
    {
        OsCostRecord record = new OsCostRecord();
        record.setId(id);
        record.setSupplierId(11L);
        record.setFeeType(feeType);
        record.setAmount(d(amount));
        record.setReconcileStatus("UNRECONCILED");
        return record;
    }

    private static OsCostRecord reconciledCost(Long id, String feeType, String amount)
    {
        OsCostRecord record = cost(id, feeType, amount);
        record.setReconcileNo("OSR-1");
        record.setReconcileStatus("RECONCILED");
        return record;
    }

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsReconcileStatement.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsCostRecord.class);

        supplier = new Supplier();
        supplier.setId(11L);
        supplier.setSupplierName("供应商A");

        statement = new OsReconcileStatement();
        statement.setId(801L);
        statement.setStatementNo("OSR-1");
        statement.setSupplierId(11L);
        statement.setSupplierName("供应商A");
        statement.setPeriod("2026-11");
        statement.setTotalAmount(d("150"));
        statement.setDeductAmount(d("20"));
        statement.setAdjustAmount(d("5"));
        statement.setPayableAmount(d("135"));
        statement.setPaidAmount(d("0"));
        statement.setStatementStatus("DRAFT");

        unreconciled.add(cost(901L, "PROCESSING_FEE", "100"));
        unreconciled.add(cost(902L, "PROCESSING_FEE", "50"));
        unreconciled.add(cost(903L, "MATERIAL_DEDUCT", "-20"));
        unreconciled.add(cost(904L, "ADJUSTMENT", "5"));

        for (OsCostRecord record : unreconciled)
        {
            statementCosts.add(reconciledCost(record.getId(), record.getFeeType(), record.getAmount().toPlainString()));
        }

        service = new OutsourceReconcileServiceImpl();
        OutsourceTestSupport.inject(service, "statementMapper", statementMapper());
        OutsourceTestSupport.inject(service, "costRecordMapper", costRecordMapper());
        OutsourceTestSupport.inject(service, "businessCodeService", businessCodeService());
        OutsourceTestSupport.inject(service, "supplierService", supplierService());
    }

    @Test
    @DisplayName("生成：按类型汇总加工费/扣款/调账并回写费用行")
    void generateStatementAggregatesFeesAndMarksReconciled()
    {
        OsStatementGenerateDTO dto = generateDto();

        Long id = service.generateStatement(dto, "tester");

        assertEquals(801L, id);
        assertEquals(1, inserted.size());
        OsReconcileStatement saved = inserted.get(0);
        assertEquals("OSR-9", saved.getStatementNo());
        assertEquals("供应商A", saved.getSupplierName());
        assertEquals("2026-11", saved.getPeriod());
        assertAmount("150", saved.getTotalAmount());
        assertAmount("20", saved.getDeductAmount());
        assertAmount("5", saved.getAdjustAmount());
        assertAmount("135", saved.getPayableAmount());
        assertAmount("0", saved.getPaidAmount());
        assertEquals("DRAFT", saved.getStatementStatus());
        assertEquals(4, costUpdates.size());
        for (OsCostRecord update : costUpdates.values())
        {
            assertEquals("RECONCILED", update.getReconcileStatus());
            assertEquals("OSR-9", update.getReconcileNo());
        }
    }

    @Test
    @DisplayName("生成：同供应商同账期已存在对账单时拒绝")
    void generateStatementRejectsDuplicatePeriod()
    {
        existingStatement = true;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generateStatement(generateDto(), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_DUPLICATE"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("生成：并发撞唯一键时转为业务重复错误")
    void generateStatementConvertsDuplicateKey()
    {
        duplicateOnInsert = true;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generateStatement(generateDto(), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_DUPLICATE"), ex.getMessage());
        assertEquals(0, costUpdates.size());
    }

    @Test
    @DisplayName("生成：账期格式或月份非法时拒绝")
    void generateStatementRejectsInvalidPeriod()
    {
        OsStatementGenerateDTO badFormat = generateDto();
        badFormat.setPeriod("202611");
        ServiceException formatEx = assertThrows(ServiceException.class,
                () -> service.generateStatement(badFormat, "tester"));
        assertTrue(formatEx.getMessage().contains("OS_STATEMENT_PERIOD_INVALID"), formatEx.getMessage());

        OsStatementGenerateDTO badMonth = generateDto();
        badMonth.setPeriod("2026-13");
        ServiceException monthEx = assertThrows(ServiceException.class,
                () -> service.generateStatement(badMonth, "tester"));
        assertTrue(monthEx.getMessage().contains("OS_STATEMENT_PERIOD_INVALID"), monthEx.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("生成：供应商不存在时拒绝")
    void generateStatementRejectsMissingSupplier()
    {
        supplier = null;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generateStatement(generateDto(), "tester"));

        assertTrue(ex.getMessage().contains("OS_SUPPLIER_NOT_FOUND"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("生成：账期内无未对账费用时拒绝")
    void generateStatementRejectsEmptyCosts()
    {
        unreconciled.clear();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generateStatement(generateDto(), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_COST_EMPTY"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("确认：重算金额一致时置 CONFIRMED 并记录操作人")
    void confirmStatementVerifiesAmountAndConfirms()
    {
        unreconciled.clear();

        service.confirmStatement(801L, "tester");

        assertEquals("CONFIRMED", statement.getStatementStatus());
        assertEquals("tester", statement.getConfirmedBy());
        assertNotNull(statement.getConfirmedTime());
    }

    @Test
    @DisplayName("确认：并入生成后新写入的账期费用并重算金额")
    void confirmStatementMergesResidualCosts()
    {
        unreconciled.clear();
        unreconciled.add(cost(905L, "ADJUSTMENT", "10"));

        service.confirmStatement(801L, "tester");

        assertEquals("CONFIRMED", statement.getStatementStatus());
        assertAmount("150", statement.getTotalAmount());
        assertAmount("20", statement.getDeductAmount());
        assertAmount("15", statement.getAdjustAmount());
        assertAmount("145", statement.getPayableAmount());
        assertTrue(statement.getRemark().contains("并入账期残留费用 1 笔"), statement.getRemark());
        assertTrue(statement.getRemark().contains("135→145"), statement.getRemark());
        assertEquals("RECONCILED", costUpdates.get(905L).getReconcileStatus());
        assertEquals("OSR-1", costUpdates.get(905L).getReconcileNo());
    }

    @Test
    @DisplayName("确认：单号未清但状态回退的费用行只修复状态不重复计入")
    void confirmStatementRepairsRegressedCostStatus()
    {
        unreconciled.clear();
        OsCostRecord regressed = cost(901L, "PROCESSING_FEE", "100");
        regressed.setReconcileNo("OSR-1");
        unreconciled.add(regressed);

        service.confirmStatement(801L, "tester");

        assertEquals("CONFIRMED", statement.getStatementStatus());
        assertAmount("135", statement.getPayableAmount());
        assertEquals("RECONCILED", costUpdates.get(901L).getReconcileStatus());
        assertEquals("OSR-1", costUpdates.get(901L).getReconcileNo());
        assertTrue(statement.getRemark() == null, "无新增并入时不应追加备注");
    }

    @Test
    @DisplayName("确认：并入留痕受 remark 列宽约束")
    void confirmStatementTruncatesMergedRemark()
    {
        StringBuilder longRemark = new StringBuilder();
        for (int i = 0; i < 500; i++)
        {
            longRemark.append('备');
        }
        statement.setRemark(longRemark.toString());
        unreconciled.clear();
        unreconciled.add(cost(905L, "ADJUSTMENT", "10"));

        service.confirmStatement(801L, "tester");

        assertEquals(500, statement.getRemark().length());
        assertTrue(statement.getRemark().endsWith("（tester）"), "必须保留追加留痕");
    }

    @Test
    @DisplayName("生成→确认：生成后费用回写一致即可确认")
    void generateThenConfirmSucceeds()
    {
        Long id = service.generateStatement(generateDto(), "tester");
        unreconciled.clear();

        service.confirmStatement(id, "tester");

        assertEquals("CONFIRMED", statement.getStatementStatus());
        assertEquals("OSR-9", statement.getStatementNo());
    }

    @Test
    @DisplayName("确认：费用换类不换总额时仍判定金额不一致")
    void confirmStatementRejectsReclassifiedAmounts()
    {
        statementCosts.clear();
        statementCosts.add(reconciledCost(901L, "PROCESSING_FEE", "100"));
        statementCosts.add(reconciledCost(902L, "ADJUSTMENT", "50"));
        statementCosts.add(reconciledCost(903L, "MATERIAL_DEDUCT", "-20"));
        statementCosts.add(reconciledCost(904L, "ADJUSTMENT", "5"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmStatement(801L, "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_AMOUNT_MISMATCH"), ex.getMessage());
        assertEquals("DRAFT", statement.getStatementStatus());
    }

    @Test
    @DisplayName("确认：落单金额与费用明细合计不一致时拒绝")
    void confirmStatementRejectsAmountMismatch()
    {
        statement.setPayableAmount(d("999"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmStatement(801L, "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_AMOUNT_MISMATCH"), ex.getMessage());
        assertEquals("DRAFT", statement.getStatementStatus());
    }

    @Test
    @DisplayName("确认：非草稿状态拒绝")
    void confirmStatementRejectsNonDraft()
    {
        statement.setStatementStatus("CONFIRMED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmStatement(801L, "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_STATUS_INVALID"), ex.getMessage());
    }

    @Test
    @DisplayName("确认：对账单不存在时拒绝")
    void confirmStatementRejectsMissing()
    {
        statement = null;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmStatement(801L, "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_NOT_FOUND"), ex.getMessage());
    }

    @Test
    @DisplayName("开票：CONFIRMED 登记发票号与日期后置 INVOICED")
    void invoiceStatementRegistersInvoiceAndMovesStatus()
    {
        statement.setStatementStatus("CONFIRMED");
        OsStatementInvoiceDTO dto = new OsStatementInvoiceDTO();
        dto.setInvoiceNo(" INV-9 ");
        dto.setInvoiceDate(LocalDate.of(2026, 12, 2));

        service.invoiceStatement(801L, dto, "tester");

        assertEquals("INVOICED", statement.getStatementStatus());
        assertEquals("INV-9", statement.getInvoiceNo());
        assertEquals(LocalDate.of(2026, 12, 2), statement.getInvoiceDate());
    }

    @Test
    @DisplayName("开票：非 CONFIRMED 状态拒绝")
    void invoiceStatementRejectsDraft()
    {
        OsStatementInvoiceDTO dto = new OsStatementInvoiceDTO();
        dto.setInvoiceNo("INV-9");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.invoiceStatement(801L, dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_STATUS_INVALID"), ex.getMessage());
        assertEquals("DRAFT", statement.getStatementStatus());
    }

    @Test
    @DisplayName("开票：发票号为空时拒绝")
    void invoiceStatementRequiresInvoiceNo()
    {
        statement.setStatementStatus("CONFIRMED");
        OsStatementInvoiceDTO dto = new OsStatementInvoiceDTO();
        dto.setInvoiceNo("  ");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.invoiceStatement(801L, dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_INVOICE_REQUIRED"), ex.getMessage());
        assertEquals("CONFIRMED", statement.getStatementStatus());
    }

    @Test
    @DisplayName("生成：应付金额非正时拒绝")
    void generateStatementRejectsNonPositivePayable()
    {
        unreconciled.clear();
        unreconciled.add(cost(901L, "PROCESSING_FEE", "100"));
        unreconciled.add(cost(902L, "MATERIAL_DEDUCT", "-200"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generateStatement(generateDto(), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_PAYABLE_INVALID"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("生成：非账期唯一键冲突必须显式失败")
    void generateStatementRethrowsNonPeriodDuplicateKey()
    {
        duplicateWrongKey = true;

        assertThrows(DuplicateKeyException.class, () -> service.generateStatement(generateDto(), "tester"));
        assertEquals(0, costUpdates.size());
    }

    @Test
    @DisplayName("付款：分次累计，未达应付置 PARTIAL_PAID，达额置 PAID")
    void payStatementAccumulatesPartialThenPaid()
    {
        statement.setStatementStatus("INVOICED");

        service.payStatement(801L, payDto("35"), "tester");
        assertEquals("PARTIAL_PAID", statement.getStatementStatus());
        assertAmount("35", statement.getPaidAmount());

        service.payStatement(801L, payDto("100"), "tester");
        assertEquals("PAID", statement.getStatementStatus());
        assertAmount("135", statement.getPaidAmount());
    }

    @Test
    @DisplayName("付款：超过 2 位小数拒绝，避免实付多于申请")
    void payStatementRejectsMoreThanTwoDecimals()
    {
        statement.setStatementStatus("INVOICED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.payStatement(801L, payDto("0.099"), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_PAY_INVALID"), ex.getMessage());
        assertEquals("INVOICED", statement.getStatementStatus());
        assertAmount("0", statement.getPaidAmount());
    }

    @Test
    @DisplayName("付款：累计超过应付时拒绝")
    void payStatementRejectsOverpay()
    {
        statement.setStatementStatus("INVOICED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.payStatement(801L, payDto("140"), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_PAY_EXCEED"), ex.getMessage());
        assertEquals("INVOICED", statement.getStatementStatus());
        assertAmount("0", statement.getPaidAmount());
    }

    @Test
    @DisplayName("付款：金额非正时拒绝")
    void payStatementRejectsNonPositiveAmount()
    {
        statement.setStatementStatus("INVOICED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.payStatement(801L, payDto("0"), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_PAY_INVALID"), ex.getMessage());
    }

    @Test
    @DisplayName("付款：草稿状态拒绝")
    void payStatementRejectsDraft()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.payStatement(801L, payDto("10"), "tester"));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_STATUS_INVALID"), ex.getMessage());
    }

    @Test
    @DisplayName("详情：返回主档与对账费用明细")
    void selectStatementDetailReturnsCosts()
    {
        OsStatementDetailVO vo = service.selectStatementDetail(801L);

        assertEquals("OSR-1", vo.getStatement().getStatementNo());
        assertEquals(4, vo.getCosts().size());
        assertEquals("OSR-1", vo.getCosts().get(0).getReconcileNo());
    }

    @Test
    @DisplayName("详情：对账单不存在时拒绝")
    void selectStatementDetailRejectsMissing()
    {
        statement = null;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.selectStatementDetail(801L));

        assertTrue(ex.getMessage().contains("OS_STATEMENT_NOT_FOUND"), ex.getMessage());
    }

    @Test
    @DisplayName("分页：按供应商/账期/状态过滤")
    void selectStatementPageAppliesFilters()
    {
        OsReconcileStatement query = new OsReconcileStatement();
        query.setSupplierId(11L);
        query.setPeriod("2026-11");
        query.setStatementStatus("DRAFT");

        service.selectStatementPage(new Page<>(1, 10), query);

        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) pageWrapper;
        String sqlSegment = wrapper.getSqlSegment();
        assertTrue(sqlSegment.contains("supplier_id ="), sqlSegment);
        assertTrue(sqlSegment.contains("period ="), sqlSegment);
        assertTrue(sqlSegment.contains("statement_status ="), sqlSegment);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(11L), "未按供应商过滤");
        assertTrue(wrapper.getParamNameValuePairs().containsValue("2026-11"), "未按账期过滤");
        assertTrue(wrapper.getParamNameValuePairs().containsValue("DRAFT"), "未按状态过滤");
    }

    private OsStatementGenerateDTO generateDto()
    {
        OsStatementGenerateDTO dto = new OsStatementGenerateDTO();
        dto.setSupplierId(11L);
        dto.setPeriod("2026-11");
        return dto;
    }

    private OsStatementPayDTO payDto(String amount)
    {
        OsStatementPayDTO dto = new OsStatementPayDTO();
        dto.setAmount(d(amount));
        return dto;
    }

    private OsReconcileStatementMapper statementMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectBySupplierPeriod".equals(method.getName()))
            {
                return existingStatement ? statement : null;
            }
            if ("selectBySupplierPeriodForUpdate".equals(method.getName()))
            {
                return duplicateOnInsert ? statement : null;
            }
            if ("selectByIdForUpdate".equals(method.getName()) || "selectById".equals(method.getName()))
            {
                return statement;
            }
            if ("insert".equals(method.getName()))
            {
                if (duplicateOnInsert || duplicateWrongKey)
                {
                    throw new DuplicateKeyException("uk_os_statement_supplier_period");
                }
                OsReconcileStatement insert = (OsReconcileStatement) args[0];
                if (insert.getId() == null)
                {
                    insert.setId(801L);
                }
                inserted.add(insert);
                statement = insert;
                return 1;
            }
            if ("updateById".equals(method.getName()))
            {
                applyStatementUpdate((OsReconcileStatement) args[0]);
                return 1;
            }
            if ("selectPage".equals(method.getName()))
            {
                pageWrapper = args[1];
                Page<OsReconcileStatement> page = (Page<OsReconcileStatement>) args[0];
                page.setRecords(List.of(statement));
                return page;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsReconcileStatementMapper.class, handler);
    }

    private void applyStatementUpdate(OsReconcileStatement update)
    {
        if (update.getStatementStatus() != null)
        {
            statement.setStatementStatus(update.getStatementStatus());
        }
        if (update.getInvoiceNo() != null)
        {
            statement.setInvoiceNo(update.getInvoiceNo());
        }
        if (update.getInvoiceDate() != null)
        {
            statement.setInvoiceDate(update.getInvoiceDate());
        }
        if (update.getPaidAmount() != null)
        {
            statement.setPaidAmount(update.getPaidAmount());
        }
        if (update.getConfirmedBy() != null)
        {
            statement.setConfirmedBy(update.getConfirmedBy());
        }
        if (update.getConfirmedTime() != null)
        {
            statement.setConfirmedTime(update.getConfirmedTime());
        }
    }

    private OsCostRecordMapper costRecordMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectUnreconciled".equals(method.getName()))
            {
                return new ArrayList<>(unreconciled);
            }
            if ("selectByReconcileNoForUpdate".equals(method.getName()))
            {
                assertEquals(statement.getStatementNo(), args[0], "确认必须按对账单号锁费用行");
                return new ArrayList<>(statementCosts);
            }
            if ("selectList".equals(method.getName()))
            {
                AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) args[0];
                assertTrue(wrapper.getSqlSegment().contains("reconcile_no"), wrapper.getSqlSegment());
                return new ArrayList<>(statementCosts);
            }
            if ("updateById".equals(method.getName()))
            {
                OsCostRecord update = (OsCostRecord) args[0];
                costUpdates.put(update.getId(), update);
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsCostRecordMapper.class, handler);
    }

    private IBusinessCodeService businessCodeService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("generate".equals(method.getName()))
            {
                return "OSR-9";
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IBusinessCodeService.class, handler);
    }

    private ISupplierService supplierService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectSupplierById".equals(method.getName()))
            {
                return supplier;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(ISupplierService.class, handler);
    }
}
