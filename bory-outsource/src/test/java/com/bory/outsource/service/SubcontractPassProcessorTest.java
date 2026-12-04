package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.InventoryBalance;
import com.bory.inv.domain.dto.QcTransitionCommand;
import com.bory.inv.domain.dto.QcTransitionLine;
import com.bory.inv.mapper.InventoryBalanceMapper;
import com.bory.inv.service.IInventoryPostingService;
import com.bory.outsource.domain.OsAlertLog;
import com.bory.outsource.domain.OsCostRecord;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.OsOrderOperation;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.OsReconcileStatement;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;
import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.dto.OutsideStockSegment;
import com.bory.outsource.mapper.OsAlertLogMapper;
import com.bory.outsource.mapper.OsCostRecordMapper;
import com.bory.outsource.mapper.OsMaterialIssueMapper;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import com.bory.outsource.mapper.OsOrderOperationMapper;
import com.bory.outsource.mapper.OsQcRecordMapper;
import com.bory.outsource.mapper.OsReceiptDetailMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.mapper.OsReconcileStatementMapper;
import com.bory.outsource.service.impl.SubcontractPassProcessorImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/**
 * 统一放行处理器单测：三路库存转换、倒冲口径（有效+报废）、进度/模次/费用回写、
 * 免检跳过库存转换、重复判定守卫。
 *
 * @author bory
 * @date 2026-12-02
 */
class SubcontractPassProcessorTest
{
    private final List<OsCostRecord> costs = new ArrayList<>();
    private final List<OsAlertLog> alerts = new ArrayList<>();
    private final List<QcTransitionCommand> transitions = new ArrayList<>();
    private final List<OutsideStockCommand> backflushes = new ArrayList<>();
    private final AtomicLong ids = new AtomicLong(9000);
    private final AtomicLong codes = new AtomicLong(0);
    private boolean failAlertInsert;
    private boolean alertPersistedBeforeConflict;
    private boolean failCostNoInsert;
    private int refreshCount;

    private OsReceipt receipt;
    private OsReceiptDetail receiptDetail;
    private OsQcRecord record;
    private OsQcRecord persistedRecord;
    private OsOrderDetail orderDetail;
    private OsOrderMaterial material;
    private OsOrderOperation operation;
    private OsMaterialIssue issue;
    private InventoryBalance pendingBalance;
    private OsOrderMold mold;
    private OsReconcileStatement closedStatement;
    private int balanceLookups;

    private SubcontractPassProcessorImpl processor;

    private static BigDecimal d(String value)
    {
        return new BigDecimal(value);
    }

    private static void assertQty(String expected, BigDecimal actual)
    {
        assertEquals(0, d(expected).compareTo(actual), "期望 " + expected + " 实际 " + actual);
    }

    @BeforeEach
    void setUp() throws Exception
    {
        // 纯单测无 MyBatis 上下文：注册列缓存，使生产代码的 LambdaQueryWrapper 可解析列名
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsCostRecord.class);

        receipt = new OsReceipt();
        receipt.setId(301L);
        receipt.setReceiptNo("OR-1");
        receipt.setOrderId(201L);
        receipt.setSupplierId(11L);
        receipt.setWarehouseId(7001L);
        receipt.setReceiptDate(LocalDate.of(2026, 12, 2));
        receipt.setReceiptStatus("CONFIRMED");

        receiptDetail = new OsReceiptDetail();
        receiptDetail.setId(302L);
        receiptDetail.setReceiptId(301L);
        receiptDetail.setLineNo(1);
        receiptDetail.setOrderDetailId(401L);
        receiptDetail.setMaterialId(9001L);
        receiptDetail.setMaterialCode("M-9001");
        receiptDetail.setMaterialName("外壳");
        receiptDetail.setSpecModel("A");
        receiptDetail.setUnitId(1L);
        receiptDetail.setUnitName("件");
        receiptDetail.setQty(d("100"));
        receiptDetail.setQualifiedQty(BigDecimal.ZERO);
        receiptDetail.setRejectedQty(BigDecimal.ZERO);
        receiptDetail.setScrapQty(BigDecimal.ZERO);
        receiptDetail.setLotNo("L1");
        receiptDetail.setLocationSiteId(7101L);
        receiptDetail.setBackflushStatus("PENDING");

        record = new OsQcRecord();
        record.setId(601L);
        record.setQcNo("OR-1-QC1");
        record.setReceiptId(301L);
        record.setReceiptDetailId(302L);
        record.setOrderId(201L);
        record.setOrderDetailId(401L);
        record.setMaterialId(9001L);
        record.setMaterialCode("M-9001");
        record.setMaterialName("外壳");
        record.setInspectionQty(d("100"));
        record.setQualifiedQty(BigDecimal.ZERO);
        record.setRejectedQty(BigDecimal.ZERO);
        record.setScrapQty(BigDecimal.ZERO);
        record.setQcResult("PENDING");

        orderDetail = new OsOrderDetail();
        orderDetail.setId(401L);
        orderDetail.setOrderId(201L);
        orderDetail.setLineNo(1);
        orderDetail.setMaterialId(9001L);
        orderDetail.setPlanQty(d("100"));
        orderDetail.setReceivedQty(d("100"));
        orderDetail.setQualifiedQty(BigDecimal.ZERO);
        orderDetail.setRejectedQty(BigDecimal.ZERO);
        orderDetail.setScrapQty(BigDecimal.ZERO);
        orderDetail.setUnitPrice(d("10"));
        orderDetail.setTaxRate(d("0.13"));

        material = new OsOrderMaterial();
        material.setId(501L);
        material.setOrderId(201L);
        material.setOrderDetailId(401L);
        material.setLineNo(1);
        material.setSupplyMode("COMPANY");
        material.setMaterialId(9002L);
        material.setMaterialCode("M-9002");
        material.setMaterialName("粒子");
        material.setUnitId(2L);
        material.setUnitName("kg");
        material.setPerQty(d("2"));
        material.setLossRate(d("0.03"));
        material.setIssuedQty(d("300"));
        material.setConsumedQty(BigDecimal.ZERO);
        material.setScrapQty(BigDecimal.ZERO);
        material.setUnitCost(d("5"));

        operation = new OsOrderOperation();
        operation.setId(1201L);
        operation.setOrderId(201L);
        operation.setOrderDetailId(401L);
        operation.setPlanQty(d("100"));
        operation.setCompletedQty(BigDecimal.ZERO);

        issue = new OsMaterialIssue();
        issue.setId(701L);
        issue.setOrderId(201L);
        issue.setSupplierId(11L);
        issue.setOutWarehouseId(7002L);
        issue.setIssueStatus("CONFIRMED");

        pendingBalance = new InventoryBalance();
        pendingBalance.setId(8001L);
        pendingBalance.setMaterialId(9001L);
        pendingBalance.setWarehouseSiteId(7001L);
        pendingBalance.setLocationSiteId(7101L);
        pendingBalance.setLotNo("L1");
        pendingBalance.setStockStatus("IQC_PENDING");
        pendingBalance.setOnHandQty(d("100"));

        mold = new OsOrderMold();
        mold.setId(901L);
        mold.setOrderId(201L);
        mold.setOrderDetailId(401L);
        mold.setAssetCode("MOLD-01");
        mold.setMoldOwner("COMPANY");
        mold.setCavityCount(32);
        mold.setLifeShots(100);
        mold.setAccumulatedShots(96);
        mold.setMoldStatus("AT_SUPPLIER");

        processor = buildProcessor();
    }

    private SubcontractPassProcessorImpl buildProcessor() throws Exception
    {
        SubcontractPassProcessorImpl impl = new SubcontractPassProcessorImpl();
        OutsourceTestSupport.inject(impl, "qcRecordMapper", qcRecordMapper());
        OutsourceTestSupport.inject(impl, "receiptMapper", receiptMapper());
        OutsourceTestSupport.inject(impl, "receiptDetailMapper", receiptDetailMapper());
        OutsourceTestSupport.inject(impl, "orderMapper", orderMapper());
        OutsourceTestSupport.inject(impl, "orderDetailMapper", orderDetailMapper());
        OutsourceTestSupport.inject(impl, "orderOperationMapper", orderOperationMapper());
        OutsourceTestSupport.inject(impl, "orderMaterialMapper", orderMaterialMapper());
        OutsourceTestSupport.inject(impl, "moldMapper", moldMapper());
        OutsourceTestSupport.inject(impl, "alertLogMapper", alertLogMapper());
        OutsourceTestSupport.inject(impl, "costRecordMapper", costRecordMapper());
        OutsourceTestSupport.inject(impl, "statementMapper", statementMapper());
        OutsourceTestSupport.inject(impl, "issueMapper", issueMapper());
        OutsourceTestSupport.inject(impl, "balanceMapper", balanceMapper());
        OutsourceTestSupport.inject(impl, "inventoryPostingService", postingService());
        OutsourceTestSupport.inject(impl, "outsideStockService", outsideStockService());
        OutsourceTestSupport.inject(impl, "businessCodeService", businessCodeService());
        OutsourceTestSupport.inject(impl, "orderService", orderService());
        return impl;
    }

    private OsQcJudgeDTO dto(String qualified, String rejected, String dispose, String duty)
    {
        OsQcJudgeDTO dto = new OsQcJudgeDTO();
        dto.setQualifiedQty(d(qualified));
        dto.setRejectedQty(d(rejected));
        dto.setDisposeMethod(dispose);
        dto.setDutyParty(duty);
        return dto;
    }

    private OsQcJudgeDTO autoDto()
    {
        OsQcJudgeDTO dto = new OsQcJudgeDTO();
        dto.setQualifiedQty(d("100"));
        dto.setRejectedQty(BigDecimal.ZERO);
        return dto;
    }

    @Test
    @DisplayName("费用归属账期已确认对账时拒绝放行")
    void rejectsReleaseWhenPeriodReconciled()
    {
        OsReconcileStatement statement = new OsReconcileStatement();
        statement.setStatementStatus("CONFIRMED");
        closedStatement = statement;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> processor.release(record, dto("80", "20", "REWORK", null), "tester"));

        assertTrue(ex.getMessage().contains("OS_COST_PERIOD_CLOSED"), ex.getMessage());
        assertEquals(0, costs.size());
    }

    @Test
    @DisplayName("返修：不良进入冻结，倒冲只算有效入库")
    void reworkKeepsRejectedAsHold() throws Exception
    {
        processor.release(record, dto("80", "20", "REWORK", null), "tester");

        assertNotNull(persistedRecord);

        assertEquals(1, transitions.size());
        QcTransitionCommand command = transitions.get(0);
        assertEquals(2, command.getLines().size());
        assertEquals("OR-1-QC1", command.getInspNo());
        assertEquals("RELEASE", command.getEventKey());
        assertEquals(601L, command.getInspId());
        QcTransitionLine available = command.getLines().get(0);
        assertEquals("IQC_PENDING", available.getFromStatus());
        assertEquals("AVAILABLE", available.getToStatus());
        assertQty("80", available.getQty());
        QcTransitionLine hold = command.getLines().get(1);
        assertEquals("HOLD", hold.getToStatus());
        assertQty("20", hold.getQty());

        assertEquals(1, backflushes.size());
        OutsideStockCommand backflush = backflushes.get(0);
        assertEquals("BACKFLUSH_OUT", backflush.getTxnType());
        assertEquals("QC", backflush.getBizType());
        assertEquals("OR-1-QC1", backflush.getBizNo());
        assertEquals(501L, backflush.getDocLineId());
        assertEquals(7002L, backflush.getWarehouseSiteId());
        assertEquals(11L, backflush.getSupplierId());
        assertEquals(9002L, backflush.getMaterialId());
        assertQty("164.8", backflush.getQty());
        assertQty("164.8", material.getConsumedQty());
        assertQty("0", material.getScrapQty());

        assertEquals(1, costs.size());
        OsCostRecord fee = costs.get(0);
        assertEquals("PROCESSING_FEE", fee.getFeeType());
        assertEquals("COMPANY", fee.getDutyParty());
        assertQty("80", fee.getQty());
        assertQty("800.00", fee.getAmount());
        assertQty("707.96", fee.getUntaxedAmount());
        assertEquals("UNRECONCILED", fee.getReconcileStatus());
        assertEquals(LocalDate.of(2026, 12, 2), fee.getBizDate());

        assertQty("80", receiptDetail.getQualifiedQty());
        assertQty("20", receiptDetail.getRejectedQty());
        assertQty("0", receiptDetail.getScrapQty());
        assertEquals("DONE", receiptDetail.getBackflushStatus());
        assertQty("80", orderDetail.getQualifiedQty());
        assertQty("20", orderDetail.getRejectedQty());

        assertEquals("PARTIAL", persistedRecord.getQcResult());
        assertEquals("COMPANY", persistedRecord.getDutyParty());
        assertQty("80", persistedRecord.getQualifiedQty());
        assertQty("20", persistedRecord.getRejectedQty());
        assertQty("0", persistedRecord.getScrapQty());
        assertNotNull(persistedRecord.getInspectTime());
        assertEquals("tester", persistedRecord.getInspectBy());
        assertEquals(1, refreshCount);
        assertEquals(1, balanceLookups);
    }

    @Test
    @DisplayName("让步接收：不良进入有效入库，倒冲与加工费按全量")
    void concessionStocksAllAndChargesAll() throws Exception
    {
        processor.release(record, dto("80", "20", "CONCESSION", "COMPANY"), "tester");

        assertEquals(1, transitions.size());
        assertEquals(1, transitions.get(0).getLines().size());
        QcTransitionLine line = transitions.get(0).getLines().get(0);
        assertEquals("AVAILABLE", line.getToStatus());
        assertQty("100", line.getQty());

        assertQty("206", backflushes.get(0).getQty());
        assertQty("206", material.getConsumedQty());
        assertEquals(1, costs.size());
        assertQty("100", costs.get(0).getQty());
        assertQty("1000.00", costs.get(0).getAmount());
        assertEquals("PARTIAL", persistedRecord.getQcResult());
        assertQty("100", persistedRecord.getQualifiedQty());
        assertQty("20", persistedRecord.getRejectedQty());
        assertQty("0", persistedRecord.getScrapQty());
        assertQty("100", receiptDetail.getQualifiedQty());
    }

    @Test
    @DisplayName("判废+供应商责任：转移报废、倒冲全量、生成负向材料扣款")
    void scrapWithSupplierDutyDeductsMaterialCost() throws Exception
    {
        processor.release(record, dto("80", "20", "SCRAP", "SUPPLIER"), "tester");

        assertEquals(1, transitions.size());
        assertEquals(2, transitions.get(0).getLines().size());
        assertEquals("AVAILABLE", transitions.get(0).getLines().get(0).getToStatus());
        assertEquals("SCRAP", transitions.get(0).getLines().get(1).getToStatus());
        assertQty("20", transitions.get(0).getLines().get(1).getQty());

        assertQty("206", material.getConsumedQty());
        assertQty("41.2", material.getScrapQty());

        assertEquals(2, costs.size());
        OsCostRecord fee = findCost("PROCESSING_FEE");
        assertEquals("SUPPLIER", fee.getDutyParty());
        assertQty("80", fee.getQty());
        assertQty("800.00", fee.getAmount());
        OsCostRecord deduct = findCost("MATERIAL_DEDUCT");
        assertQty("20", deduct.getQty());
        assertQty("-206.00", deduct.getAmount());
        assertQty("-206.00", deduct.getUntaxedAmount());
        assertEquals("SUPPLIER", deduct.getDutyParty());

        assertEquals("PARTIAL", persistedRecord.getQcResult());
        assertEquals("SCRAP", persistedRecord.getDisposeMethod());
        assertEquals("SUPPLIER", persistedRecord.getDutyParty());
        assertQty("80", persistedRecord.getQualifiedQty());
        assertQty("20", persistedRecord.getRejectedQty());
        assertQty("20", persistedRecord.getScrapQty());
        assertQty("20", receiptDetail.getScrapQty());
        assertQty("20", orderDetail.getScrapQty());
    }

    @Test
    @DisplayName("判废+企业责任：加工费含报废量、不生成扣款")
    void scrapWithCompanyDutyPaysScrapFee() throws Exception
    {
        processor.release(record, dto("80", "20", "SCRAP", "COMPANY"), "tester");

        assertEquals(1, costs.size());
        OsCostRecord fee = costs.get(0);
        assertEquals("PROCESSING_FEE", fee.getFeeType());
        assertQty("100", fee.getQty());
        assertQty("1000.00", fee.getAmount());
        assertQty("206", material.getConsumedQty());
        assertEquals("PARTIAL", persistedRecord.getQcResult());
    }

    @Test
    @DisplayName("免检自动放行：跳过库存转换，直接倒冲/费用/模次")
    void autoReleaseSkipsStockTransition() throws Exception
    {
        record.setQcResult("NOT_REQUIRED");

        processor.release(record, autoDto(), "tester");

        assertEquals(0, transitions.size());
        assertEquals(0, balanceLookups);
        assertQty("206", backflushes.get(0).getQty());
        assertEquals(1, costs.size());
        assertQty("1000.00", costs.get(0).getAmount());
        assertEquals("NOT_REQUIRED", persistedRecord.getQcResult());
        assertNotNull(persistedRecord.getInspectTime());
        assertQty("100", persistedRecord.getQualifiedQty());
        assertQty("100", receiptDetail.getQualifiedQty());
        assertEquals(1, refreshCount);
    }

    @Test
    @DisplayName("模具模次：96+ceil(100/32)=100 达寿命生成 MOLD_LIFE 预警")
    void moldLifeAlertGeneratedWhenAccumulatedReachesLife() throws Exception
    {
        processor.release(record, autoDto(), "tester");

        assertEquals(100, mold.getAccumulatedShots());
        assertEquals(1, alerts.size());
        OsAlertLog alert = alerts.get(0);
        assertEquals("MOLD_LIFE", alert.getAlertType());
        assertEquals("ERROR", alert.getAlertLevel());
        assertEquals("201:MOLD_LIFE:901", alert.getAlertKey());
        assertEquals(201L, alert.getOrderId());
        assertEquals(401L, alert.getOrderDetailId());
        assertEquals(11L, alert.getSupplierId());
        assertEquals("UNHANDLED", alert.getHandleStatus());
        assertNotNull(alert.getAlertNo());
    }

    @Test
    @DisplayName("重复放行：已判定记录直接拒绝，不产生二次倒冲与费用")
    void secondReleaseIsRejected() throws Exception
    {
        record.setQcResult("NOT_REQUIRED");
        processor.release(record, autoDto(), "tester");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> processor.release(record, autoDto(), "tester"));
        assertTrue(ex.getMessage().contains("OS_QC_ALREADY_JUDGED"));
        assertEquals(1, backflushes.size());
        assertEquals(1, costs.size());
    }

    @Test
    @DisplayName("费用幂等：同收货明细同费型已存在时回查跳过，不阻断放行")
    void duplicateProcessingFeeIsSkipped() throws Exception
    {
        OsCostRecord existing = new OsCostRecord();
        existing.setId(8888L);
        existing.setReceiptDetailId(302L);
        existing.setFeeType("PROCESSING_FEE");
        existing.setAmount(d("800.00"));
        costs.add(existing);
        record.setQcResult("NOT_REQUIRED");

        processor.release(record, autoDto(), "tester");

        assertEquals(1, costs.size());
        assertEquals(1, backflushes.size());
        assertNotNull(persistedRecord);
    }

    @Test
    @DisplayName("模具预警去重：已存在同 alertKey 时不再插入")
    void moldLifeAlertDeduplicated() throws Exception
    {
        OsAlertLog existing = new OsAlertLog();
        existing.setId(7777L);
        existing.setAlertKey("201:MOLD_LIFE:901");
        existing.setAlertType("MOLD_LIFE");
        alerts.add(existing);
        record.setQcResult("NOT_REQUIRED");

        processor.release(record, autoDto(), "tester");

        assertEquals(1, alerts.size());
        assertEquals(100, mold.getAccumulatedShots());
    }

    @Test
    @DisplayName("模具预警并发冲突：另一事务已落同 alertKey 时不阻断放行")
    void moldLifeAlertConcurrentInsertIsTolerated() throws Exception
    {
        failAlertInsert = true;
        alertPersistedBeforeConflict = true;
        record.setQcResult("NOT_REQUIRED");

        processor.release(record, autoDto(), "tester");

        assertEquals(1, alerts.size());
        assertEquals("201:MOLD_LIFE:901", alerts.get(0).getAlertKey());
        assertEquals(100, mold.getAccumulatedShots());
    }

    @Test
    @DisplayName("模具预警编号撞号：alert_no 冲突必须显式失败")
    void moldLifeAlertNoCollisionFails() throws Exception
    {
        failAlertInsert = true;
        alertPersistedBeforeConflict = false;
        record.setQcResult("NOT_REQUIRED");

        assertThrows(DuplicateKeyException.class, () -> processor.release(record, autoDto(), "tester"));
        assertEquals(0, alerts.size());
    }

    @Test
    @DisplayName("加工费编号撞号：回查不存在时重抛，不静默丢应付")
    void processingFeeCostNoCollisionFails() throws Exception
    {
        failCostNoInsert = true;
        record.setQcResult("NOT_REQUIRED");

        assertThrows(DuplicateKeyException.class, () -> processor.release(record, autoDto(), "tester"));
        assertEquals(0, costs.size());
        assertEquals(1, backflushes.size());
    }

    private OsCostRecord findCost(String feeType)
    {
        for (OsCostRecord cost : costs)
        {
            if (feeType.equals(cost.getFeeType()))
            {
                return cost;
            }
        }
        throw new AssertionError("未生成费用类型：" + feeType);
    }

    private OsQcRecordMapper qcRecordMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("updateById".equals(method.getName()))
            {
                // 模拟落库：保存快照，避免断言读的是生产代码就地修改的同一对象
                OsQcRecord source = (OsQcRecord) args[0];
                OsQcRecord copy = new OsQcRecord();
                copy.setId(source.getId());
                copy.setQcResult(source.getQcResult());
                copy.setQualifiedQty(source.getQualifiedQty());
                copy.setRejectedQty(source.getRejectedQty());
                copy.setScrapQty(source.getScrapQty());
                copy.setDutyParty(source.getDutyParty());
                copy.setDisposeMethod(source.getDisposeMethod());
                copy.setInspectBy(source.getInspectBy());
                copy.setInspectTime(source.getInspectTime());
                persistedRecord = copy;
                return 1;
            }
            if ("selectByIdForUpdate".equals(method.getName()) || "selectById".equals(method.getName()))
            {
                return record;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsQcRecordMapper.class, handler);
    }

    private OsOrderMapper orderMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectByIdForUpdate".equals(method.getName()))
            {
                OsOrder order = new OsOrder();
                order.setId((Long) args[0]);
                order.setOrderStatus("IN_PROGRESS");
                return order;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMapper.class, handler);
    }

    private OsReceiptMapper receiptMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectById".equals(method.getName()) || "selectByIdForUpdate".equals(method.getName()))
            {
                return receipt;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsReceiptMapper.class, handler);
    }

    private OsReceiptDetailMapper receiptDetailMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectById".equals(method.getName()))
            {
                return receiptDetail;
            }
            if ("updateById".equals(method.getName()))
            {
                OsReceiptDetail update = (OsReceiptDetail) args[0];
                if (update.getQualifiedQty() != null)
                {
                    receiptDetail.setQualifiedQty(update.getQualifiedQty());
                }
                if (update.getRejectedQty() != null)
                {
                    receiptDetail.setRejectedQty(update.getRejectedQty());
                }
                if (update.getScrapQty() != null)
                {
                    receiptDetail.setScrapQty(update.getScrapQty());
                }
                if (update.getBackflushStatus() != null)
                {
                    receiptDetail.setBackflushStatus(update.getBackflushStatus());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsReceiptDetailMapper.class, handler);
    }

    private OsOrderDetailMapper orderDetailMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectById".equals(method.getName()))
            {
                return orderDetail;
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderDetail update = (OsOrderDetail) args[0];
                if (update.getQualifiedQty() != null)
                {
                    orderDetail.setQualifiedQty(update.getQualifiedQty());
                }
                if (update.getRejectedQty() != null)
                {
                    orderDetail.setRejectedQty(update.getRejectedQty());
                }
                if (update.getScrapQty() != null)
                {
                    orderDetail.setScrapQty(update.getScrapQty());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderDetailMapper.class, handler);
    }

    private OsOrderOperationMapper orderOperationMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectById".equals(method.getName()))
            {
                return operation;
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderOperation update = (OsOrderOperation) args[0];
                if (update.getCompletedQty() != null)
                {
                    operation.setCompletedQty(update.getCompletedQty());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderOperationMapper.class, handler);
    }

    private OsOrderMaterialMapper orderMaterialMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return List.of(material);
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderMaterial update = (OsOrderMaterial) args[0];
                if (update.getConsumedQty() != null)
                {
                    material.setConsumedQty(update.getConsumedQty());
                }
                if (update.getScrapQty() != null)
                {
                    material.setScrapQty(update.getScrapQty());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMaterialMapper.class, handler);
    }

    private OsOrderMoldMapper moldMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return List.of(mold);
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderMold update = (OsOrderMold) args[0];
                if (update.getAccumulatedShots() != null)
                {
                    mold.setAccumulatedShots(update.getAccumulatedShots());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMoldMapper.class, handler);
    }

    private OsAlertLogMapper alertLogMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectByAlertKey".equals(method.getName()))
            {
                for (OsAlertLog alert : alerts)
                {
                    if (alert.getAlertKey().equals(args[0]))
                    {
                        return alert;
                    }
                }
                return null;
            }
            if ("insert".equals(method.getName()))
            {
                OsAlertLog alert = (OsAlertLog) args[0];
                if (failAlertInsert)
                {
                    if (alertPersistedBeforeConflict)
                    {
                        // 模拟并发事务已先插入同 alertKey 的记录
                        alert.setId(ids.incrementAndGet());
                        alerts.add(alert);
                    }
                    throw new DuplicateKeyException("uk_os_alert_key");
                }
                alert.setId(ids.incrementAndGet());
                alerts.add(alert);
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsAlertLogMapper.class, handler);
    }

    private OsReconcileStatementMapper statementMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectBySupplierPeriodForUpdate".equals(method.getName()))
            {
                assertEquals(Long.valueOf(11L), args[0], "必须按收货供应商校验关账");
                assertEquals("2026-12", args[1], "必须按收货日期所在账期校验关账");
                return closedStatement;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsReconcileStatementMapper.class, handler);
    }

    private OsCostRecordMapper costRecordMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("insert".equals(method.getName()))
            {
                OsCostRecord cost = (OsCostRecord) args[0];
                if (failCostNoInsert)
                {
                    // 模拟 cost_no 撞号：唯一键冲突与业务幂等键无关
                    throw new DuplicateKeyException("uk_os_cost_no");
                }
                for (OsCostRecord existing : costs)
                {
                    if (existing.getReceiptDetailId().equals(cost.getReceiptDetailId())
                            && existing.getFeeType().equals(cost.getFeeType()))
                    {
                        throw new DuplicateKeyException("uk_os_cost_receipt_fee");
                    }
                }
                cost.setId(ids.incrementAndGet());
                costs.add(cost);
                return 1;
            }
            if ("selectOne".equals(method.getName()))
            {
                // 按生产代码拼装的 wrapper 实际参数回查，让费用类型/明细条件写错时可被用例发现
                Object[] values = wrapperParams(args[0]).values().toArray();
                for (OsCostRecord existing : costs)
                {
                    if (containsValue(values, existing.getReceiptDetailId())
                            && containsValue(values, existing.getFeeType()))
                    {
                        return existing;
                    }
                }
                return null;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsCostRecordMapper.class, handler);
    }

    private static Map<String, Object> wrapperParams(Object wrapper)
    {
        com.baomidou.mybatisplus.core.conditions.AbstractWrapper<?, ?, ?> abstractWrapper =
                (com.baomidou.mybatisplus.core.conditions.AbstractWrapper<?, ?, ?>) wrapper;
        // 列名在 getSqlSegment() 时解析（需 TableInfo 缓存）；参数在 eq() 时已绑定到 paramNameValuePairs
        String sqlSegment = abstractWrapper.getSqlSegment();
        assertTrue(sqlSegment.contains("receipt_detail_id =") && sqlSegment.contains("fee_type ="),
                "费用回查列绑定不符合 (receipt_detail_id, fee_type)：" + sqlSegment);
        return abstractWrapper.getParamNameValuePairs();
    }

    private static boolean containsValue(Object[] values, Object target)
    {
        for (Object value : values)
        {
            if (target.equals(value))
            {
                return true;
            }
        }
        return false;
    }

    private OsMaterialIssueMapper issueMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return List.of(issue);
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsMaterialIssueMapper.class, handler);
    }

    private InventoryBalanceMapper balanceMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                balanceLookups++;
                return List.of(pendingBalance);
            }
            return null;
        };
        return OutsourceTestSupport.proxy(InventoryBalanceMapper.class, handler);
    }

    private IInventoryPostingService postingService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("postQcStatusTransition".equals(method.getName()))
            {
                QcTransitionCommand command = (QcTransitionCommand) args[0];
                transitions.add(command);
                return command.getLines().size();
            }
            return 0;
        };
        return OutsourceTestSupport.proxy(IInventoryPostingService.class, handler);
    }

    private OutsideStockDomainService outsideStockService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("deductFifo".equals(method.getName()))
            {
                OutsideStockCommand command = (OutsideStockCommand) args[0];
                backflushes.add(command);
                return List.of(new OutsideStockSegment(1L, "", 0L, command.getQty(), d("5")));
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OutsideStockDomainService.class, handler);
    }

    private com.bory.system.service.IBusinessCodeService businessCodeService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("generate".equals(method.getName()))
            {
                return args[0] + "-" + codes.incrementAndGet();
            }
            return null;
        };
        return OutsourceTestSupport.proxy(com.bory.system.service.IBusinessCodeService.class, handler);
    }

    private IOutsourceOrderService orderService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("refreshOrderStatus".equals(method.getName()))
            {
                refreshCount++;
                return null;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IOutsourceOrderService.class, handler);
    }
}
