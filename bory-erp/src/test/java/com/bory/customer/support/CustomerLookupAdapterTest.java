package com.bory.customer.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.pm.service.CustomerLookup;
import com.bory.sales.crm.dto.SalesCrmCustomer;
import com.bory.sales.crm.mapper.SalesCrmMapper;
import org.junit.jupiter.api.Test;

class CustomerLookupAdapterTest
{
    @Test
    void findByIdReadsCrmCustomer()
    {
        SalesCrmMapper mapper = mock(SalesCrmMapper.class);
        SalesCrmCustomer customer = new SalesCrmCustomer();
        customer.setId(10L);
        customer.setCustomerCode("CRM-CU-001");
        customer.setCustomerName("华东客户");
        when(mapper.selectCustomerById(1L, 10L)).thenReturn(customer);
        CustomerLookupAdapter adapter = new CustomerLookupAdapter(mapper, 1L);

        CustomerLookup.CustomerSnapshot snapshot = adapter.findById(10L);

        assertEquals(10L, snapshot.id());
        assertEquals("CRM-CU-001", snapshot.customerCode());
        assertEquals("华东客户", snapshot.customerName());
    }

    @Test
    void findByIdHandlesNullAndMissingCustomer()
    {
        SalesCrmMapper mapper = mock(SalesCrmMapper.class);
        CustomerLookupAdapter adapter = new CustomerLookupAdapter(mapper, 1L);
        assertNull(adapter.findById(null));
        when(mapper.selectCustomerById(1L, 99L)).thenReturn(null);
        assertNull(adapter.findById(99L));
        verify(mapper, never()).selectCustomerById(1L, null);
    }
}
