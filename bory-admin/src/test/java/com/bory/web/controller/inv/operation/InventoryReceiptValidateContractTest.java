package com.bory.web.controller.inv.operation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;

import com.bory.common.core.domain.AjaxResult;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.domain.vo.ReceiptValidationResultVO;
import com.bory.inventory.service.IStockReceiptService;
import jakarta.validation.Valid;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 预检接口契约（BORY-12-0121）：/inv/receipt/validate 不挂 bean @Valid，
 * 缺字段时仍由服务层聚合返回 errors/warnings；add/edit 保留写入前快速拦截。
 */
class InventoryReceiptValidateContractTest
{
    @Test
    void validateEndpointDoesNotBindBeanValidation() throws Exception
    {
        Method validate = InventoryReceiptController.class.getMethod("validate", StockReceipt.class);

        assertFalse(hasValidAnnotation(validate), "预检接口挂 @Valid 会把聚合 errors/warnings 短路成单条消息");
    }

    @Test
    void writeEndpointsKeepBeanValidation() throws Exception
    {
        assertTrue(hasValidAnnotation(InventoryReceiptController.class.getMethod("add", StockReceipt.class)),
                "add 应保留 @Valid 写入前拦截");
        assertTrue(hasValidAnnotation(InventoryReceiptController.class.getMethod("edit", StockReceipt.class)),
                "edit 应保留 @Valid 写入前拦截");
    }

    @Test
    void validateDelegatesAndReturnsStructuredResultUnchanged()
    {
        IStockReceiptService service = mock(IStockReceiptService.class);
        InventoryReceiptController controller = new InventoryReceiptController();
        ReflectionTestUtils.setField(controller, "stockReceiptService", service);
        StockReceipt receipt = new StockReceipt();
        ReceiptValidationResultVO result = new ReceiptValidationResultVO();
        result.getErrors().add("入库类型不能为空");
        result.getWarnings().add("未填写供应商");
        when(service.validateReceipt(receipt)).thenReturn(result);

        AjaxResult response = controller.validate(receipt);

        verify(service).validateReceipt(receipt);
        assertSame(result, response.get(AjaxResult.DATA_TAG));
    }

    private static boolean hasValidAnnotation(Method method)
    {
        for (Parameter parameter : method.getParameters())
        {
            if (Arrays.stream(parameter.getAnnotations()).anyMatch(a -> a instanceof Valid))
            {
                return true;
            }
        }
        return false;
    }
}
