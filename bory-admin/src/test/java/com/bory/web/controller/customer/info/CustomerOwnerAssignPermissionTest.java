package com.bory.web.controller.customer.info;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.Method;

import com.bory.customer.domain.Customer;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

class CustomerOwnerAssignPermissionTest
{
    @Test
    void assignUsesCustomerInfoAssignPermission() throws Exception
    {
        Method method = CustomerOwnerController.class.getDeclaredMethod("assign", Customer.class);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);

        assertNotNull(preAuthorize);
        assertEquals("@ss.hasPermi('customer:info:assign')", preAuthorize.value());
    }
}
