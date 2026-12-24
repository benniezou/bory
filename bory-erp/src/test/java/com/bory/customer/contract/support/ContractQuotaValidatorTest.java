package com.bory.customer.contract.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import com.bory.common.exception.ServiceException;
import com.bory.sales.crm.dto.SalesCrmContract;
import com.bory.sales.crm.dto.SalesCrmContractLine;
import com.bory.sales.crm.mapper.SalesCrmMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContractQuotaValidatorTest
{
    private SalesCrmMapper mapper;
    private ContractQuotaValidator validator;

    @BeforeEach
    void setUp() throws Exception
    {
        mapper = mock(SalesCrmMapper.class);
        validator = new ContractQuotaValidator();
        setField(validator, "salesCrmMapper", mapper);
        setField(validator, "companyId", 1L);
    }

    @Test
    void lockAndCheckLocksCrmLineValidatesAndReturnsCrmContract()
    {
        SalesCrmContractLine line = line(7001L, 8001L, 30, 200L, "M-1", "100", "113", "0.13");
        SalesCrmContract contract = contract(8001L, "CT-001", 10L, "ACTIVE", 1,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(10));
        when(mapper.selectContractLineForUpdate(1L, 7001L)).thenReturn(line);
        when(mapper.selectContractById(1L, 8001L)).thenReturn(contract);
        when(mapper.sumOrderedQtyForUpdate(7001L)).thenReturn(new BigDecimal("20"));

        ContractQuotaValidator.QuotaCheck check = validator.lockAndCheck(7001L, 10L, 200L,
                new BigDecimal("5"));

        assertSame(line, check.line());
        assertSame(contract, check.contract());
        assertEquals("CT-001", check.contract().getSystemCode());
        verify(mapper).sumOrderedQtyForUpdate(7001L);
    }

    @Test
    void lockAndCheckRejectsMissingLineAndOverQuota()
    {
        when(mapper.selectContractLineForUpdate(1L, 1L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> validator.lockAndCheck(1L, 10L, 200L, BigDecimal.ONE));
        assertEquals("合约明细不存在或已删除，请刷新合约后重试", missing.getMessage());

        SalesCrmContractLine line = line(7001L, 8001L, 10, 200L, "M-1", "10", "100", "0.13");
        SalesCrmContract contract = contract(8001L, "CT-001", 10L, "ACTIVE", 0,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(10));
        when(mapper.selectContractLineForUpdate(1L, 7001L)).thenReturn(line);
        when(mapper.selectContractById(1L, 8001L)).thenReturn(contract);
        when(mapper.sumOrderedQtyForUpdate(7001L)).thenReturn(new BigDecimal("8"));

        ServiceException over = assertThrows(ServiceException.class,
                () -> validator.lockAndCheck(7001L, 10L, 200L, new BigDecimal("3")));
        assertEquals("合约【CT-001】物料【M-1】额度不足：约定数量 10，已占用 8，剩余 2，本次需要 3", over.getMessage());
    }

    @Test
    void lockAndCheckRejectsInactiveOrOutOfDateContract()
    {
        SalesCrmContractLine line = line(7001L, 8001L, 10, 200L, "M-1", "10", "100", "0.13");
        when(mapper.selectContractLineForUpdate(1L, 7001L)).thenReturn(line);
        when(mapper.selectContractById(1L, 8001L)).thenReturn(contract(8001L, "CT-001", 10L, "DRAFT", 0,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(10)));
        ServiceException draft = assertThrows(ServiceException.class,
                () -> validator.lockAndCheck(7001L, 10L, 200L, BigDecimal.ONE));
        assertEquals("合约【CT-001】合约未生效，不能引用下单", draft.getMessage());

        when(mapper.selectContractById(1L, 8001L)).thenReturn(contract(8001L, "CT-001", 10L, "ACTIVE", 0,
                LocalDate.now().minusDays(10), LocalDate.now().minusDays(1)));
        ServiceException expired = assertThrows(ServiceException.class,
                () -> validator.lockAndCheck(7001L, 10L, 200L, BigDecimal.ONE));
        assertEquals("合约【CT-001】不在有效期内（" + LocalDate.now().minusDays(10) + " ~ "
                + LocalDate.now().minusDays(1) + "），不能引用下单", expired.getMessage());
    }

    @Test
    void assertPriceMatchesRestoresTaxIncludedPriceFromLineTaxRate()
    {
        SalesCrmContractLine line = line(7001L, 8001L, 10, 200L, "M-1", "10", "113", "0.13");
        SalesCrmContract contract = contract(8001L, "CT-001", 10L, "ACTIVE", 1,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(10));
        ContractQuotaValidator.QuotaCheck check = new ContractQuotaValidator.QuotaCheck(contract, line);

        assertDoesNotThrow(() -> validator.assertPriceMatches(check, new BigDecimal("100"), 1));
        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> validator.assertPriceMatches(check, new BigDecimal("99"), 1));
        assertEquals("第 1 行单价与合约价不一致：合约未税单价 100（含税价 113），订单未税单价 99；引用合约行的订单必须按合约价执行",
                mismatch.getMessage());
    }

    @Test
    void lineNumberDisplaysLegacyTenStepAndNativeLineNo()
    {
        SalesCrmContract contract = contract(8001L, "CT-001", 10L, "ACTIVE", 0,
                LocalDate.now(), LocalDate.now().plusDays(1));
        ContractQuotaValidator.QuotaCheck legacy = new ContractQuotaValidator.QuotaCheck(contract,
                line(1L, 8001L, 30, 200L, "M-1", "1", "1", "0.13"));
        ContractQuotaValidator.QuotaCheck nativeLine = new ContractQuotaValidator.QuotaCheck(contract,
                line(2L, 8001L, 2, 200L, "M-1", "1", "1", "0.13"));

        ServiceException legacyError = assertThrows(ServiceException.class,
                () -> validator.assertMaterialMatches(legacy, 999L, 1));
        assertEquals("第 1 行物料与合约【CT-001】第 3 行物料不一致", legacyError.getMessage());
        ServiceException nativeError = assertThrows(ServiceException.class,
                () -> validator.assertMaterialMatches(nativeLine, 999L, 1));
        assertEquals("第 1 行物料与合约【CT-001】第 2 行物料不一致", nativeError.getMessage());
    }

    private static SalesCrmContractLine line(Long id, Long contractId, int lineNo, Long materialId, String code,
            String qty, String price, String taxRate)
    {
        SalesCrmContractLine line = new SalesCrmContractLine();
        line.setId(id);
        line.setContractId(contractId);
        line.setLineNo(lineNo);
        line.setMaterialId(materialId);
        line.setMaterialCode(code);
        line.setContractQty(new BigDecimal(qty));
        line.setContractPrice(new BigDecimal(price));
        line.setTaxRate(new BigDecimal(taxRate));
        return line;
    }

    private static SalesCrmContract contract(Long id, String systemCode, Long customerId, String status,
            Integer taxIncluded, LocalDate effectiveDate, LocalDate expiryDate)
    {
        SalesCrmContract contract = new SalesCrmContract();
        contract.setId(id);
        contract.setSystemCode(systemCode);
        contract.setCustomerId(customerId);
        contract.setContractStatus(status);
        contract.setTaxIncluded(taxIncluded);
        contract.setEffectiveDate(effectiveDate);
        contract.setExpiryDate(expiryDate);
        return contract;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
