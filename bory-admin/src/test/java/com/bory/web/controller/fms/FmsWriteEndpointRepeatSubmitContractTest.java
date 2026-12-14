package com.bory.web.controller.fms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Map;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.fms.domain.dto.ApInvoiceSaveRequest;
import com.bory.fms.domain.dto.ApPaymentSaveRequest;
import com.bory.fms.domain.dto.ApWriteoffRequest;
import com.bory.fms.domain.dto.ArInvoiceSaveRequest;
import com.bory.fms.domain.dto.ArReceiptSaveRequest;
import com.bory.fms.domain.dto.ArWriteoffRequest;
import com.bory.fms.domain.dto.CloseRequest;
import com.bory.fms.domain.dto.PeriodGenerateRequest;
import com.bory.fms.domain.dto.VoucherGenerateCommand;
import com.bory.fms.domain.dto.VoucherSaveRequest;
import com.bory.web.controller.fms.ap.FmApInvoiceController;
import com.bory.web.controller.fms.ap.FmApPaymentController;
import com.bory.web.controller.fms.ap.FmApWriteoffController;
import com.bory.web.controller.fms.ar.FmArInvoiceController;
import com.bory.web.controller.fms.ar.FmArReceiptController;
import com.bory.web.controller.fms.ar.FmArWriteoffController;
import com.bory.web.controller.fms.gl.FmBalanceController;
import com.bory.web.controller.fms.gl.FmCloseController;
import com.bory.web.controller.fms.gl.FmPeriodController;
import com.bory.web.controller.fms.gl.FmVoucherController;
import org.junit.jupiter.api.Test;

/**
 * BORY-12-0341（缓解项）：FMS 写端点（核销/反核销、单据状态流转、结账/过账等改状态或
 * 写子账的 POST/PUT）必须挂 {@link RepeatSubmit} 兜底；查询端点不挂。
 * 完整幂等（request_id 应用侧透传）待队列 Q152，本测试只锁注解契约。
 */
class FmsWriteEndpointRepeatSubmitContractTest
{
    /** 写端点清单：控制器 -> 方法名 + 参数类型 */
    private static final Object[][] WRITE_ENDPOINTS = {
            { FmArWriteoffController.class, "writeOff", ArWriteoffRequest.class },
            { FmArWriteoffController.class, "reverse", Long.class, Map.class },
            { FmApWriteoffController.class, "writeOff", ApWriteoffRequest.class },
            { FmApWriteoffController.class, "reverse", Long.class, Map.class },
            { FmArInvoiceController.class, "add", ArInvoiceSaveRequest.class },
            { FmArInvoiceController.class, "edit", ArInvoiceSaveRequest.class },
            { FmArInvoiceController.class, "review", Long.class },
            { FmArInvoiceController.class, "post", Long.class },
            { FmArInvoiceController.class, "reverse", Long.class, Map.class },
            { FmApInvoiceController.class, "add", ApInvoiceSaveRequest.class },
            { FmApInvoiceController.class, "edit", ApInvoiceSaveRequest.class },
            { FmApInvoiceController.class, "review", Long.class },
            { FmApInvoiceController.class, "post", Long.class },
            { FmApInvoiceController.class, "reverse", Long.class, Map.class },
            { FmArReceiptController.class, "add", ArReceiptSaveRequest.class },
            { FmArReceiptController.class, "edit", ArReceiptSaveRequest.class },
            { FmArReceiptController.class, "review", Long.class },
            { FmArReceiptController.class, "post", Long.class },
            { FmArReceiptController.class, "reverse", Long.class, Map.class },
            { FmApPaymentController.class, "add", ApPaymentSaveRequest.class },
            { FmApPaymentController.class, "edit", ApPaymentSaveRequest.class },
            { FmApPaymentController.class, "review", Long.class },
            { FmApPaymentController.class, "post", Long.class },
            { FmApPaymentController.class, "reverse", Long.class, Map.class },
            { FmVoucherController.class, "generate", VoucherGenerateCommand.class },
            { FmVoucherController.class, "add", VoucherSaveRequest.class },
            { FmVoucherController.class, "edit", VoucherSaveRequest.class },
            { FmVoucherController.class, "review", Long.class },
            { FmVoucherController.class, "unreview", Long.class },
            { FmVoucherController.class, "post", Long.class },
            { FmVoucherController.class, "reverse", Long.class, Map.class },
            { FmCloseController.class, "execute", CloseRequest.class },
            { FmCloseController.class, "carryForward", Long.class },
            { FmCloseController.class, "reopen", CloseRequest.class },
            { FmPeriodController.class, "generate", PeriodGenerateRequest.class },
            { FmBalanceController.class, "recalc", Long.class },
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
        assertNull(FmArInvoiceController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(FmApInvoiceController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(FmArReceiptController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(FmApPaymentController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(FmVoucherController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(FmCloseController.class.getMethod("precheck", Long.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(FmBalanceController.class.getMethod("list", Long.class, Long.class, String.class,
                boolean.class)
                .getAnnotation(RepeatSubmit.class));
    }
}
