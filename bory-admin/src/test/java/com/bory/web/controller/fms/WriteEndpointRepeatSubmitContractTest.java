package com.bory.web.controller.fms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Map;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.fms.ap.domain.dto.ApInvoiceSaveRequest;
import com.bory.fms.ap.domain.dto.ApPaymentSaveRequest;
import com.bory.fms.ap.domain.dto.ApWriteoffRequest;
import com.bory.fms.ar.domain.dto.ArInvoiceSaveRequest;
import com.bory.fms.ar.domain.dto.ArReceiptSaveRequest;
import com.bory.fms.ar.domain.dto.ArWriteoffRequest;
import com.bory.fms.gl.domain.dto.CloseRequest;
import com.bory.fms.gl.domain.dto.PeriodGenerateRequest;
import com.bory.fms.gl.domain.dto.VoucherGenerateCommand;
import com.bory.fms.gl.domain.dto.VoucherSaveRequest;
import com.bory.web.controller.fms.ap.ApInvoiceController;
import com.bory.web.controller.fms.ap.ApPaymentController;
import com.bory.web.controller.fms.ap.ApWriteoffController;
import com.bory.web.controller.fms.ar.ArInvoiceController;
import com.bory.web.controller.fms.ar.ArReceiptController;
import com.bory.web.controller.fms.ar.ArWriteoffController;
import com.bory.web.controller.fms.gl.BalanceController;
import com.bory.web.controller.fms.gl.CloseController;
import com.bory.web.controller.fms.gl.PeriodController;
import com.bory.web.controller.fms.gl.VoucherController;
import org.junit.jupiter.api.Test;

/**
 * BORY-12-0341（缓解项）：FMS 写端点（核销/反核销、单据状态流转、结账/过账等改状态或
 * 写子账的 POST/PUT）必须挂 {@link RepeatSubmit} 兜底；查询端点不挂。
 * 完整幂等（request_id 应用侧透传）待队列 Q152，本测试只锁注解契约。
 */
class WriteEndpointRepeatSubmitContractTest
{
    /** 写端点清单：控制器 -> 方法名 + 参数类型 */
    private static final Object[][] WRITE_ENDPOINTS = {
            { ArWriteoffController.class, "writeOff", ArWriteoffRequest.class },
            { ArWriteoffController.class, "reverse", Long.class, Map.class },
            { ApWriteoffController.class, "writeOff", ApWriteoffRequest.class },
            { ApWriteoffController.class, "reverse", Long.class, Map.class },
            { ArInvoiceController.class, "add", ArInvoiceSaveRequest.class },
            { ArInvoiceController.class, "edit", ArInvoiceSaveRequest.class },
            { ArInvoiceController.class, "review", Long.class },
            { ArInvoiceController.class, "post", Long.class },
            { ArInvoiceController.class, "reverse", Long.class, Map.class },
            { ApInvoiceController.class, "add", ApInvoiceSaveRequest.class },
            { ApInvoiceController.class, "edit", ApInvoiceSaveRequest.class },
            { ApInvoiceController.class, "review", Long.class },
            { ApInvoiceController.class, "post", Long.class },
            { ApInvoiceController.class, "reverse", Long.class, Map.class },
            { ArReceiptController.class, "add", ArReceiptSaveRequest.class },
            { ArReceiptController.class, "edit", ArReceiptSaveRequest.class },
            { ArReceiptController.class, "review", Long.class },
            { ArReceiptController.class, "post", Long.class },
            { ArReceiptController.class, "reverse", Long.class, Map.class },
            { ApPaymentController.class, "add", ApPaymentSaveRequest.class },
            { ApPaymentController.class, "edit", ApPaymentSaveRequest.class },
            { ApPaymentController.class, "review", Long.class },
            { ApPaymentController.class, "post", Long.class },
            { ApPaymentController.class, "reverse", Long.class, Map.class },
            { VoucherController.class, "generate", VoucherGenerateCommand.class },
            { VoucherController.class, "add", VoucherSaveRequest.class },
            { VoucherController.class, "edit", VoucherSaveRequest.class },
            { VoucherController.class, "review", Long.class },
            { VoucherController.class, "unreview", Long.class },
            { VoucherController.class, "post", Long.class },
            { VoucherController.class, "reverse", Long.class, Map.class },
            { CloseController.class, "execute", CloseRequest.class },
            { CloseController.class, "carryForward", Long.class },
            { CloseController.class, "reopen", CloseRequest.class },
            { PeriodController.class, "generate", PeriodGenerateRequest.class },
            { BalanceController.class, "recalc", Long.class },
    };

    @Test
    void everyWriteEndpointGuardsRepeatSubmission() throws Exception
    {
        for (Object[] endpoint : WRITE_ENDPOINTS)
        {
            Class<?> controller = (Class<?>) endpoint[0];
            Class<?>[] paramTypes = new Class<?>[endpoint.length - 2];
            for (int i = 2; i < endpoint.length; i++)
            {
                paramTypes[i - 2] = (Class<?>) endpoint[i];
            }
            Method method = controller.getMethod((String) endpoint[1], paramTypes);
            RepeatSubmit repeatSubmit = method.getAnnotation(RepeatSubmit.class);
            assertNotNull(repeatSubmit,
                    controller.getSimpleName() + "." + endpoint[1] + " 须挂 @RepeatSubmit 防重复提交");
            assertEquals(5000, repeatSubmit.interval(),
                    controller.getSimpleName() + "." + endpoint[1] + " 拦截窗口应为 5000ms");
            assertTrue(repeatSubmit.message().contains("重复提交"),
                    controller.getSimpleName() + "." + endpoint[1] + " 提示语应含「重复提交」");
        }
    }

    @Test
    void readEndpointsNotAffected() throws Exception
    {
        assertNull(ArInvoiceController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(ApInvoiceController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(ArReceiptController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(ApPaymentController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(VoucherController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(CloseController.class.getMethod("precheck", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(BalanceController.class.getMethod("list", Long.class, Long.class, String.class,
                boolean.class)
                .getAnnotation(RepeatSubmit.class));
    }
}
