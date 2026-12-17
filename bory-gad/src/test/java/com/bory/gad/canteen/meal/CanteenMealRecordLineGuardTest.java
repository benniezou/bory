package com.bory.gad.canteen.meal;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealRecordLine;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineReplaceRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineRequest;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordLineMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.service.impl.CanteenMealRecordLineServiceImpl;
import com.bory.gad.canteen.meal.service.impl.CanteenMealRecordLineTxService;
import com.bory.gad.canteen.meal.vo.CanteenMealRecordLineVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 就餐明细守卫：自动行号、菜品快照、明细金额自洽、明细合计与主记录一致、仅 NORMAL 可维护。 */
class CanteenMealRecordLineGuardTest extends CanteenMealGuardTestBase {

    private CanteenMealRecordLineTxService txService;
    private CanteenMealRecordLineMapper lineMapper;
    private CanteenMealRecordMapper recordMapper;
    private CanteenDishMapper dishMapper;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private CanteenMealRecordLineServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMealRecordLineTxService.class);
        lineMapper = mock(CanteenMealRecordLineMapper.class);
        recordMapper = mock(CanteenMealRecordMapper.class);
        dishMapper = mock(CanteenDishMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenMealRecordLineServiceImpl(txService, lineMapper, recordMapper, dishMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(null);
        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "NORMAL"));
        when(dishMapper.selectById(40L)).thenReturn(dish(40L, 1L, "D001", "宫保鸡丁"));
        when(txService.add(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(800L);
    }

    private static CanteenDish dish(Long id, Long companyId, String code, String name) {
        CanteenDish dish = new CanteenDish();
        dish.setId(id);
        dish.setCompanyId(companyId);
        dish.setDishCode(code);
        dish.setDishName(name);
        return dish;
    }

    private static CanteenMealRecord record(Long id, Long companyId, String status) {
        CanteenMealRecord record = new CanteenMealRecord();
        record.setId(id);
        record.setCompanyId(companyId);
        record.setMealRecordNo("GAD-CMR000001");
        record.setCanteenId(10L);
        record.setMealPeriodId(2L);
        record.setEmployeeId(100L);
        record.setEmployeeName("张三");
        record.setDinerType("EMPLOYEE");
        record.setMealMethod("DINE_IN");
        record.setMealAt(LocalDateTime.of(2026, 12, 17, 12, 0, 0));
        record.setQuantity(new BigDecimal("1"));
        record.setGrossAmount(new BigDecimal("20.00"));
        record.setSubsidyAmount(new BigDecimal("5.00"));
        record.setPayableAmount(new BigDecimal("15.00"));
        record.setCurrencyCode("CNY");
        record.setRecordSource("MANUAL");
        record.setRecordStatus(status);
        record.setRecordedBy(8L);
        record.setRecordedAt(LocalDateTime.of(2026, 12, 17, 12, 1, 0));
        return record;
    }

    private static CanteenMealRecordLine line(Long id, Long recordId, Integer lineNo, String code,
                                              String name, String gross, String subsidy, String payable) {
        CanteenMealRecordLine line = new CanteenMealRecordLine();
        line.setId(id);
        line.setMealRecordId(recordId);
        line.setLineNo(lineNo);
        line.setDishId(40L);
        line.setDishCodeSnapshot(code);
        line.setDishNameSnapshot(name);
        line.setQuantity(new BigDecimal("1"));
        line.setUnitPrice(new BigDecimal("10.00"));
        line.setGrossAmount(new BigDecimal(gross));
        line.setSubsidyAmount(new BigDecimal(subsidy));
        line.setPayableAmount(new BigDecimal(payable));
        line.setCurrencyCode("CNY");
        return line;
    }

    private static CanteenMealRecordLineRequest lineRequest(String gross, String subsidy) {
        CanteenMealRecordLineRequest request = new CanteenMealRecordLineRequest();
        request.setDishId(40L);
        request.setQuantity(new BigDecimal("1"));
        request.setGrossAmount(new BigDecimal(gross));
        request.setSubsidyAmount(new BigDecimal(subsidy));
        return request;
    }

    @Test
    void add_autoAssignsLineNoAndPrefillsDishSnapshotAndDelegates() {
        CanteenMealRecord record = record(700L, 1L, "NORMAL");
        when(recordMapper.selectById(700L)).thenReturn(record);
        CanteenMealRecordLine existingLine = line(801L, 700L, 1, "D000", "米饭", "10.00", "2.50",
                "7.50");
        when(lineMapper.selectList(any())).thenReturn(List.of(existingLine));
        CanteenMealRecordLineRequest request = lineRequest("10", "2.5");

        String result = service.add(1L, 700L, request, "k");

        assertEquals("800", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenMealRecordLine> lineCaptor = ArgumentCaptor.forClass(CanteenMealRecordLine.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).add(same(record), lineCaptor.capture(), eq(List.of(existingLine)),
                beforeCaptor.capture(), eq(CanteenMealConstants.DEFAULT_CREATE_REASON), same(operator),
                eq("k"), any());
        CanteenMealRecordLine saved = lineCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(700L, saved.getMealRecordId());
        assertEquals(2, saved.getLineNo());
        assertEquals(40L, saved.getDishId());
        assertEquals("D001", saved.getDishCodeSnapshot());
        assertEquals("宫保鸡丁", saved.getDishNameSnapshot());
        assertEquals(new BigDecimal("1"), saved.getQuantity());
        assertEquals(new BigDecimal("0.00"), saved.getUnitPrice());
        assertEquals(new BigDecimal("10.00"), saved.getGrossAmount());
        assertEquals(new BigDecimal("2.50"), saved.getSubsidyAmount());
        assertEquals(new BigDecimal("7.50"), saved.getPayableAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertTrue(beforeCaptor.getValue().contains("\"lineCount\":1"));
        assertTrue(beforeCaptor.getValue().contains("\"dishNameSnapshot\":\"米饭\""));
    }

    @Test
    void add_usesExplicitLineNoAndAllowsSnapshotOnlyLine() {
        when(lineMapper.selectList(any())).thenReturn(List.of());
        CanteenMealRecordLineRequest request = lineRequest("20", "5");
        request.setLineNo(3);
        request.setDishId(null);
        request.setDishCodeSnapshot(" M-001 ");
        request.setDishNameSnapshot(" 套餐 ");
        request.setUnitPrice(new BigDecimal("20"));
        request.setCurrencyCode("cny");

        assertEquals("800", service.add(1L, 700L, request, "k"));

        ArgumentCaptor<CanteenMealRecordLine> lineCaptor = ArgumentCaptor.forClass(CanteenMealRecordLine.class);
        verify(txService).add(any(), lineCaptor.capture(), any(), any(), any(), any(), any(), any());
        CanteenMealRecordLine saved = lineCaptor.getValue();
        assertEquals(3, saved.getLineNo());
        assertNull(saved.getDishId());
        assertEquals("M-001", saved.getDishCodeSnapshot());
        assertEquals("套餐", saved.getDishNameSnapshot());
        assertEquals(new BigDecimal("20.00"), saved.getUnitPrice());
        assertEquals(new BigDecimal("20.00"), saved.getGrossAmount());
        assertEquals(new BigDecimal("5.00"), saved.getSubsidyAmount());
        assertEquals(new BigDecimal("15.00"), saved.getPayableAmount());
        verify(dishMapper, never()).selectById(any());
    }

    @Test
    void add_rejectsInvalidLineNoDuplicateLineNoAndMissingReferences() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, null, "k")).getMessage());
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class,
                        () -> service.add(null, 700L, lineRequest("20", "5"), "k")).getMessage());
        assertEquals("就餐记录ID不能为空",
                assertThrows(ServiceException.class,
                        () -> service.add(1L, null, lineRequest("20", "5"), "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(null);
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class,
                        () -> service.add(1L, 700L, lineRequest("20", "5"), "k")).getMessage());
        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "VOID"));
        assertEquals("仅正常状态就餐记录允许维护菜品明细",
                assertThrows(ServiceException.class,
                        () -> service.add(1L, 700L, lineRequest("20", "5"), "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "NORMAL"));
        CanteenMealRecordLineRequest zeroLineNo = lineRequest("20", "5");
        zeroLineNo.setLineNo(0);
        assertEquals("明细行号必须大于 0",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, zeroLineNo, "k")).getMessage());

        when(lineMapper.selectList(any())).thenReturn(List.of(line(801L, 700L, 1, "D000", "米饭",
                "20.00", "5.00", "15.00")));
        CanteenMealRecordLineRequest duplicateLineNo = lineRequest("20", "5");
        duplicateLineNo.setLineNo(1);
        assertEquals("明细行号已存在",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, duplicateLineNo, "k")).getMessage());
        verify(txService, never()).add(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void add_validatesLineFields() {
        CanteenMealRecordLineRequest noQuantity = lineRequest("20", "5");
        noQuantity.setQuantity(null);
        assertEquals("数量不能为空",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, noQuantity, "k")).getMessage());

        CanteenMealRecordLineRequest zeroQuantity = lineRequest("20", "5");
        zeroQuantity.setQuantity(BigDecimal.ZERO);
        assertEquals("数量必须大于 0",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, zeroQuantity, "k")).getMessage());

        CanteenMealRecordLineRequest badQuantity = lineRequest("20", "5");
        badQuantity.setQuantity(new BigDecimal("1.12345"));
        assertEquals("数量最多保留 4 位小数",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, badQuantity, "k")).getMessage());

        CanteenMealRecordLineRequest noGross = lineRequest("20", "5");
        noGross.setGrossAmount(null);
        assertEquals("明细金额不能为空",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, noGross, "k")).getMessage());

        CanteenMealRecordLineRequest negativeUnitPrice = lineRequest("20", "5");
        negativeUnitPrice.setUnitPrice(new BigDecimal("-1"));
        assertEquals("单价不能为负数",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, negativeUnitPrice, "k")).getMessage());

        CanteenMealRecordLineRequest subsidyOverGross = lineRequest("10", "11");
        assertEquals("明细补贴金额不得超过明细金额",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, subsidyOverGross, "k")).getMessage());

        CanteenMealRecordLineRequest badPayable = lineRequest("20", "5");
        badPayable.setPayableAmount(new BigDecimal("16"));
        assertEquals("明细原始金额必须等于补贴金额与应付金额之和",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, badPayable, "k")).getMessage());

        CanteenMealRecordLineRequest badCurrency = lineRequest("20", "5");
        badCurrency.setCurrencyCode("USD");
        assertEquals("明细币种必须与就餐记录一致",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, badCurrency, "k")).getMessage());

        CanteenMealRecordLineRequest badDishId = lineRequest("20", "5");
        badDishId.setDishId(0L);
        assertEquals("菜品ID格式不正确",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, badDishId, "k")).getMessage());

        when(dishMapper.selectById(40L)).thenReturn(null);
        assertEquals("菜品不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, lineRequest("20", "5"), "k")).getMessage());
        when(dishMapper.selectById(40L)).thenReturn(dish(40L, 9L, "D001", "宫保鸡丁"));
        assertEquals("菜品不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, lineRequest("20", "5"), "k")).getMessage());

        CanteenMealRecordLineRequest noName = lineRequest("20", "5");
        noName.setDishId(null);
        assertEquals("菜品名称快照不能为空",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, noName, "k")).getMessage());

        CanteenMealRecordLineRequest longName = lineRequest("20", "5");
        longName.setDishId(null);
        longName.setDishNameSnapshot("菜".repeat(129));
        assertEquals("菜品名称快照超长，最多 128 字符",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, longName, "k")).getMessage());

        verify(txService, never()).add(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void add_rejectsTotalsMismatch() {
        CanteenMealRecordLineRequest grossMismatch = lineRequest("10", "2.5");
        assertEquals("明细原始金额合计必须等于就餐记录原始金额",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, grossMismatch, "k")).getMessage());

        CanteenMealRecordLineRequest subsidyMismatch = lineRequest("20", "0");
        assertEquals("明细补贴金额合计必须等于就餐记录补贴金额",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, subsidyMismatch, "k")).getMessage());

        CanteenMealRecord inconsistent = record(700L, 1L, "NORMAL");
        inconsistent.setPayableAmount(new BigDecimal("14.00"));
        when(recordMapper.selectById(700L)).thenReturn(inconsistent);
        CanteenMealRecordLineRequest payableMismatch = lineRequest("20", "5");
        assertEquals("明细应付金额合计必须等于就餐记录应付金额",
                assertThrows(ServiceException.class, () -> service.add(1L, 700L, payableMismatch, "k")).getMessage());

        verify(txService, never()).add(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void add_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(800L);

        assertEquals("800", service.add(1L, 700L, lineRequest("20", "5"), "k"));

        verify(lineMapper, never()).selectList(any());
        verify(txService, never()).add(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_updatesLineAndBuildsSnapshots() {
        CanteenMealRecord record = record(700L, 1L, "NORMAL");
        when(recordMapper.selectById(700L)).thenReturn(record);
        CanteenMealRecordLine currentLine = line(801L, 700L, 1, "D000", "米饭", "20.00", "5.00", "15.00");
        currentLine.setCreatedAt(LocalDateTime.of(2026, 12, 17, 12, 5, 0));
        when(lineMapper.selectById(801L)).thenReturn(currentLine);
        when(lineMapper.selectList(any())).thenReturn(List.of(currentLine));
        CanteenMealRecordLineRequest request = new CanteenMealRecordLineRequest();
        request.setDishId(40L);
        request.setQuantity(new BigDecimal("2"));
        request.setUnitPrice(new BigDecimal("10"));
        request.setGrossAmount(new BigDecimal("20"));
        request.setSubsidyAmount(new BigDecimal("5"));

        service.update(1L, 801L, request, "k");

        ArgumentCaptor<CanteenMealRecordLine> patchCaptor = ArgumentCaptor.forClass(CanteenMealRecordLine.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(same(record), same(currentLine), patchCaptor.capture(),
                beforeCaptor.capture(), afterCaptor.capture(),
                eq(CanteenMealConstants.DEFAULT_UPDATE_REASON), same(operator), eq("k"), any());
        CanteenMealRecordLine patch = patchCaptor.getValue();
        assertEquals(801L, patch.getId());
        assertEquals(700L, patch.getMealRecordId());
        assertEquals(1, patch.getLineNo());
        assertEquals(40L, patch.getDishId());
        assertEquals("D001", patch.getDishCodeSnapshot());
        assertEquals("宫保鸡丁", patch.getDishNameSnapshot());
        assertEquals(new BigDecimal("2"), patch.getQuantity());
        assertEquals(new BigDecimal("10.00"), patch.getUnitPrice());
        assertEquals(new BigDecimal("20.00"), patch.getGrossAmount());
        assertEquals(new BigDecimal("5.00"), patch.getSubsidyAmount());
        assertEquals(new BigDecimal("15.00"), patch.getPayableAmount());
        assertEquals("CNY", patch.getCurrencyCode());
        assertEquals(LocalDateTime.of(2026, 12, 17, 12, 5, 0), patch.getCreatedAt());
        assertTrue(beforeCaptor.getValue().contains("\"dishNameSnapshot\":\"米饭\""));
        assertTrue(beforeCaptor.getValue().contains("\"quantity\":\"1\""));
        assertTrue(afterCaptor.getValue().contains("\"dishNameSnapshot\":\"宫保鸡丁\""));
        assertTrue(afterCaptor.getValue().contains("\"quantity\":\"2\""));
        assertTrue(afterCaptor.getValue().contains("\"lineCount\":1"));
    }

    @Test
    void update_rejectsMissingRecordNonNormalAndDuplicateLineNo() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.update(1L, 801L, null, "k")).getMessage());
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class,
                        () -> service.update(null, 801L, lineRequest("20", "5"), "k")).getMessage());
        assertEquals("就餐明细ID不能为空",
                assertThrows(ServiceException.class,
                        () -> service.update(1L, null, lineRequest("20", "5"), "k")).getMessage());

        when(lineMapper.selectById(801L)).thenReturn(null);
        assertEquals("就餐明细不存在或无权访问",
                assertThrows(ServiceException.class,
                        () -> service.update(1L, 801L, lineRequest("20", "5"), "k")).getMessage());

        CanteenMealRecordLine currentLine = line(801L, 700L, 1, "D000", "米饭", "20.00", "5.00", "15.00");
        when(lineMapper.selectById(801L)).thenReturn(currentLine);
        when(recordMapper.selectById(700L)).thenReturn(record(700L, 9L, "NORMAL"));
        assertEquals("就餐明细不存在或无权访问",
                assertThrows(ServiceException.class,
                        () -> service.update(1L, 801L, lineRequest("20", "5"), "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "VOID"));
        assertEquals("仅正常状态就餐记录允许维护菜品明细",
                assertThrows(ServiceException.class,
                        () -> service.update(1L, 801L, lineRequest("20", "5"), "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "NORMAL"));
        CanteenMealRecordLine otherLine = line(802L, 700L, 2, "D002", "青菜", "10.00", "2.50", "7.50");
        when(lineMapper.selectList(any())).thenReturn(List.of(currentLine, otherLine));
        CanteenMealRecordLineRequest duplicateLineNo = lineRequest("20", "5");
        duplicateLineNo.setLineNo(2);
        assertEquals("明细行号已存在",
                assertThrows(ServiceException.class,
                        () -> service.update(1L, 801L, duplicateLineNo, "k")).getMessage());

        verify(txService, never()).update(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_replaysIdempotentResult() {
        CanteenMealRecordLine currentLine = line(801L, 700L, 1, "D000", "米饭", "20.00", "5.00", "15.00");
        when(lineMapper.selectById(801L)).thenReturn(currentLine);
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(801L);

        service.update(1L, 801L, lineRequest("20", "5"), "k");

        verify(lineMapper, never()).selectList(any());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void replace_replacesLinesWithAutoLineNoAndDelegates() {
        CanteenMealRecord record = record(700L, 1L, "NORMAL");
        when(recordMapper.selectById(700L)).thenReturn(record);
        CanteenMealRecordLine oldLine = line(801L, 700L, 1, "D000", "米饭", "20.00", "5.00", "15.00");
        when(lineMapper.selectList(any())).thenReturn(List.of(oldLine));
        when(txService.replace(any(), anyList(), any(), any(), any(), any(), any())).thenReturn(2);
        CanteenMealRecordLineRequest auto = lineRequest("8", "2");
        CanteenMealRecordLineRequest explicit = lineRequest("12", "3");
        explicit.setLineNo(5);
        CanteenMealRecordLineReplaceRequest request = new CanteenMealRecordLineReplaceRequest();
        request.setCompanyId(1L);
        request.setMealRecordId(700L);
        request.setItems(List.of(auto, explicit));

        int result = service.replace(request, "k");

        assertEquals(2, result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CanteenMealRecordLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).replace(same(record), linesCaptor.capture(), beforeCaptor.capture(),
                eq(CanteenMealConstants.DEFAULT_REPLACE_REASON), same(operator), eq("k"), any());
        List<CanteenMealRecordLine> newLines = linesCaptor.getValue();
        assertEquals(2, newLines.size());
        assertEquals(6, newLines.get(0).getLineNo());
        assertEquals(5, newLines.get(1).getLineNo());
        assertEquals(700L, newLines.get(0).getMealRecordId());
        assertEquals("宫保鸡丁", newLines.get(0).getDishNameSnapshot());
        assertEquals(new BigDecimal("8.00"), newLines.get(0).getGrossAmount());
        assertEquals(new BigDecimal("2.00"), newLines.get(0).getSubsidyAmount());
        assertEquals(new BigDecimal("6.00"), newLines.get(0).getPayableAmount());
        assertEquals("CNY", newLines.get(0).getCurrencyCode());
        assertTrue(beforeCaptor.getValue().contains("\"lineCount\":1"));
        assertTrue(beforeCaptor.getValue().contains("\"lineNo\":1"));
    }

    @Test
    void replace_usesProvidedReasonAndRejectsInvalidInputs() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.replace(null, "k")).getMessage());

        CanteenMealRecordLineReplaceRequest noCompany = new CanteenMealRecordLineReplaceRequest();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.replace(noCompany, "k")).getMessage());

        CanteenMealRecordLineReplaceRequest noRecord = new CanteenMealRecordLineReplaceRequest();
        noRecord.setCompanyId(1L);
        assertEquals("就餐记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.replace(noRecord, "k")).getMessage());

        CanteenMealRecordLineReplaceRequest noItems = new CanteenMealRecordLineReplaceRequest();
        noItems.setCompanyId(1L);
        noItems.setMealRecordId(700L);
        assertEquals("明细行不能为空",
                assertThrows(ServiceException.class, () -> service.replace(noItems, "k")).getMessage());
        noItems.setItems(List.of());
        assertEquals("明细行不能为空",
                assertThrows(ServiceException.class, () -> service.replace(noItems, "k")).getMessage());
        noItems.setItems(java.util.Arrays.asList((CanteenMealRecordLineRequest) null));
        assertEquals("明细行不能为空",
                assertThrows(ServiceException.class, () -> service.replace(noItems, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "VOID"));
        CanteenMealRecordLineReplaceRequest validShape = new CanteenMealRecordLineReplaceRequest();
        validShape.setCompanyId(1L);
        validShape.setMealRecordId(700L);
        validShape.setItems(List.of(lineRequest("20", "5")));
        assertEquals("仅正常状态就餐记录允许维护菜品明细",
                assertThrows(ServiceException.class, () -> service.replace(validShape, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "NORMAL"));
        CanteenMealRecordLineRequest dupA = lineRequest("8", "2");
        dupA.setLineNo(1);
        CanteenMealRecordLineRequest dupB = lineRequest("12", "3");
        dupB.setLineNo(1);
        CanteenMealRecordLineReplaceRequest duplicateNos = new CanteenMealRecordLineReplaceRequest();
        duplicateNos.setCompanyId(1L);
        duplicateNos.setMealRecordId(700L);
        duplicateNos.setItems(List.of(dupA, dupB));
        assertEquals("明细行号已存在",
                assertThrows(ServiceException.class, () -> service.replace(duplicateNos, "k")).getMessage());

        CanteenMealRecordLineReplaceRequest totalsMismatch = new CanteenMealRecordLineReplaceRequest();
        totalsMismatch.setCompanyId(1L);
        totalsMismatch.setMealRecordId(700L);
        totalsMismatch.setItems(List.of(lineRequest("10", "2")));
        assertEquals("明细原始金额合计必须等于就餐记录原始金额",
                assertThrows(ServiceException.class, () -> service.replace(totalsMismatch, "k")).getMessage());

        CanteenMealRecordLineReplaceRequest reasoned = new CanteenMealRecordLineReplaceRequest();
        reasoned.setCompanyId(1L);
        reasoned.setMealRecordId(700L);
        reasoned.setReason("  ");
        reasoned.setChangeReason(" 拆分食材 ");
        reasoned.setItems(List.of(lineRequest("20", "5")));
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(txService.replace(any(), anyList(), any(), any(), any(), any(), any())).thenReturn(1);
        assertEquals(1, service.replace(reasoned, "k"));
        verify(txService).replace(any(), anyList(), any(), eq("拆分食材"), same(operator), eq("k"), any());
    }

    @Test
    void replace_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(3L);
        CanteenMealRecordLineReplaceRequest request = new CanteenMealRecordLineReplaceRequest();
        request.setCompanyId(1L);
        request.setMealRecordId(700L);
        request.setItems(List.of(lineRequest("20", "5")));

        assertEquals(3, service.replace(request, "k"));

        verify(txService, never()).replace(any(), anyList(), any(), any(), any(), any(), any());
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void pageAndDetail_guardAndConvert() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.page(null)).getMessage());
        CanteenMealRecordLineQuery noCompany = new CanteenMealRecordLineQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(noCompany)).getMessage());
        CanteenMealRecordLineQuery noRecord = new CanteenMealRecordLineQuery();
        noRecord.setCompanyId(1L);
        assertEquals("就餐记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.page(noRecord)).getMessage());
        CanteenMealRecordLineQuery inaccessible = new CanteenMealRecordLineQuery();
        inaccessible.setCompanyId(1L);
        inaccessible.setMealRecordId(700L);
        when(recordMapper.selectById(700L)).thenReturn(null);
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.page(inaccessible)).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "NORMAL"));
        CanteenMealRecordLineQuery query = new CanteenMealRecordLineQuery();
        query.setCompanyId(1L);
        query.setMealRecordId(700L);
        query.setDishId(40L);
        query.setKeyword(" 宫保 ");
        CanteenMealRecordLine row = line(801L, 700L, 1, "D001", "宫保鸡丁", "20.00", "5.00", "15.00");
        row.setCreatedAt(LocalDateTime.of(2026, 12, 17, 12, 5, 0));
        Page<CanteenMealRecordLine> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(lineMapper.selectPage(any(), any())).thenReturn(page);

        Page<?> result = (Page<?>) service.page(query);

        assertEquals(1L, result.getTotal());
        CanteenMealRecordLineVO vo = (CanteenMealRecordLineVO) result.getRecords().get(0);
        assertEquals("801", vo.getId());
        assertEquals("700", vo.getMealRecordId());
        assertEquals("1", vo.getLineNo());
        assertEquals("40", vo.getDishId());
        assertEquals("D001", vo.getDishCodeSnapshot());
        assertEquals("宫保鸡丁", vo.getDishNameSnapshot());
        assertEquals("1", vo.getQuantity());
        assertEquals("10.00", vo.getUnitPrice());
        assertEquals("20.00", vo.getGrossAmount());
        assertEquals("5.00", vo.getSubsidyAmount());
        assertEquals("15.00", vo.getPayableAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("2026-12-17 12:05:00", vo.getCreatedAt());

        when(lineMapper.selectPage(any(), any())).thenReturn(null);
        Page<?> empty = (Page<?>) service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());

        when(lineMapper.selectById(801L)).thenReturn(row);
        CanteenMealRecordLineVO detail = service.detail(1L, 801L);
        assertEquals("801", detail.getId());
        assertEquals("宫保鸡丁", detail.getDishNameSnapshot());

        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.detail(null, 801L)).getMessage());
        assertEquals("就餐明细ID不能为空",
                assertThrows(ServiceException.class, () -> service.detail(1L, null)).getMessage());
        when(lineMapper.selectById(801L)).thenReturn(null);
        assertEquals("就餐明细不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 801L)).getMessage());
        when(lineMapper.selectById(801L)).thenReturn(row);
        when(recordMapper.selectById(700L)).thenReturn(record(700L, 9L, "NORMAL"));
        assertEquals("就餐明细不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 801L)).getMessage());
    }
}
