package com.bory.sales.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.customer.contract.domain.vo.ContractLineOption;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.sales.crm.dto.SalesCrmAddress;
import com.bory.sales.crm.dto.SalesCrmContact;
import com.bory.sales.crm.dto.SalesCrmCustomer;
import com.bory.sales.crm.mapper.SalesCrmMapper;
import com.bory.sales.domain.vo.SalesOrderImportResult;
import com.bory.sales.domain.vo.SalesOrderImportVO;
import com.bory.system.service.IConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SalesOrderServiceImplCrmTest
{
    private SalesCrmMapper salesCrmMapper;
    private SiteMapper siteMapper;
    private MaterialMapper materialMapper;
    private IConfigService sysConfigService;
    private SalesOrderServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        salesCrmMapper = mock(SalesCrmMapper.class);
        siteMapper = mock(SiteMapper.class);
        materialMapper = mock(MaterialMapper.class);
        sysConfigService = mock(IConfigService.class);
        service = new SalesOrderServiceImpl();
        setField(service, "salesCrmMapper", salesCrmMapper);
        setField(service, "siteMapper", siteMapper);
        setField(service, "materialMapper", materialMapper);
        setField(service, "sysConfigService", sysConfigService);
        setField(service, "companyId", 1L);
    }

    @Test
    void customerDefaultsReadCrmCustomerDefaultShippingAddressAndPrimaryContact()
    {
        SalesCrmCustomer customer = customer(10L, "CRM-CU-001", "华东客户", "0");
        customer.setCurrency("USD");
        customer.setTaxRate(new BigDecimal("13.00"));
        customer.setPaymentTerm("NET30");
        customer.setCreditLimit(new BigDecimal("50000"));
        customer.setDefaultWarehouseSiteId(88L);
        Site site = new Site();
        site.setId(88L);
        site.setSiteName("华东仓");
        site.setStatus("ENABLED");
        SalesCrmAddress address = new SalesCrmAddress();
        address.setId(701L);
        address.setReceiverName("张三");
        address.setReceiverMobile("13800000000");
        address.setProvince("上海市");
        address.setCity("上海市");
        address.setDistrict("浦东新区");
        address.setDetailAddress("张江路 1 号");
        SalesCrmContact contact = new SalesCrmContact();
        contact.setId(801L);
        contact.setContactName("李四");
        contact.setMobile("13900000000");
        when(salesCrmMapper.selectCustomerById(1L, 10L)).thenReturn(customer);
        when(siteMapper.selectById(88L)).thenReturn(site);
        when(salesCrmMapper.selectDefaultShippingAddress(1L, 10L)).thenReturn(address);
        when(salesCrmMapper.selectPrimaryContact(1L, 10L)).thenReturn(contact);

        Map<String, Object> data = service.selectCustomerDefaults(10L);

        assertEquals("10", data.get("customerId"));
        assertEquals("CRM-CU-001", data.get("customerCode"));
        assertEquals("USD", data.get("currency"));
        assertEquals(new BigDecimal("13.00"), data.get("taxRate"));
        assertEquals("NET30", data.get("paymentTerm"));
        assertEquals(new BigDecimal("50000"), data.get("creditLimit"));
        assertEquals("88", data.get("defaultWarehouseSiteId"));
        assertEquals("华东仓", data.get("defaultWarehouseName"));
        assertEquals("701", data.get("addressId"));
        assertEquals("张三", data.get("receiverName"));
        assertEquals("13800000000", data.get("receiverPhone"));
        assertEquals("上海市上海市浦东新区张江路 1 号", data.get("shippingAddress"));
        assertEquals("801", data.get("contactId"));
        assertEquals("李四", data.get("contactName"));
        assertEquals("13900000000", data.get("contactPhone"));
        verify(salesCrmMapper).selectCustomerById(1L, 10L);
        verify(salesCrmMapper).selectDefaultShippingAddress(1L, 10L);
        verify(salesCrmMapper).selectPrimaryContact(1L, 10L);
    }

    @Test
    void customerDefaultsRejectInactiveCrmCustomer()
    {
        when(salesCrmMapper.selectCustomerById(1L, 10L)).thenReturn(customer(10L, "CRM-CU-001", "停用客户", "1"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.selectCustomerDefaults(10L));

        assertEquals("客户【停用客户】当前状态不允许下单（仅正常状态可销售）", e.getMessage());
        assertNull(e.getCause());
    }

    @Test
    void importOrderUsesCrmCustomerByCodeAndCrmLineOptions()
    {
        SalesCrmCustomer customer = customer(10L, "C001", "华东客户", "0");
        when(salesCrmMapper.selectCustomerByCode(1L, "C001")).thenReturn(customer);
        Site site = new Site();
        site.setId(88L);
        site.setSiteCode("WH01");
        site.setSiteName("华东仓");
        site.setStatus("ENABLED");
        when(siteMapper.selectList(any())).thenReturn(List.of(site));
        Material material = mock(Material.class);
        when(material.getId()).thenReturn(300L);
        when(material.getMaterialCode()).thenReturn("M001");
        when(material.getStatus()).thenReturn("0");
        when(materialMapper.selectList(any())).thenReturn(List.of(material));
        when(sysConfigService.selectConfigByKey("sales.import.contract.mode")).thenReturn("STRICT");
        ContractLineOption forbidden = new ContractLineOption();
        forbidden.setId(9001L);
        forbidden.setContractId(8001L);
        forbidden.setSystemCode("CT-001");
        forbidden.setLineNo(10);
        forbidden.setMaterialId(300L);
        forbidden.setMaterialCode("M001");
        forbidden.setContractQty(new BigDecimal("10"));
        forbidden.setContractPrice(new BigDecimal("113"));
        forbidden.setIsTaxIncluded("1");
        forbidden.setTaxRate(new BigDecimal("13"));
        forbidden.setImportForbidden("1");
        when(salesCrmMapper.selectActiveLineOptions(1L, 10L, null)).thenReturn(List.of(forbidden));
        when(salesCrmMapper.sumOrderedQtyReadOnly(9001L)).thenReturn(BigDecimal.ZERO);

        SalesOrderImportVO row = new SalesOrderImportVO();
        row.setCustomerCode("C001");
        row.setWarehouseCode("WH01");
        row.setMaterialCode("M001");
        row.setOrderQty(BigDecimal.ONE);
        row.setUnitPriceExclTax(new BigDecimal("113"));
        SalesOrderImportResult result = service.importOrder(List.of(row), "tester");

        assertFalse(result.isSuccess());
        assertTrue(result.getErrors().stream()
                .anyMatch(error -> "该物料在有效合约中已禁止导入，不能下单".equals(error.reason())));
        verify(salesCrmMapper).selectActiveLineOptions(1L, 10L, null);
        verify(salesCrmMapper).sumOrderedQtyReadOnly(9001L);
        verify(sysConfigService).selectConfigByKey(eq("sales.import.contract.mode"));
    }

    private static SalesCrmCustomer customer(Long id, String code, String name, String status)
    {
        SalesCrmCustomer customer = new SalesCrmCustomer();
        customer.setId(id);
        customer.setCustomerCode(code);
        customer.setCustomerName(name);
        customer.setStatus(status);
        return customer;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
