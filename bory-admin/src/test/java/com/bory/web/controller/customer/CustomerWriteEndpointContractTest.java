package com.bory.web.controller.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.web.controller.customer.contract.CustomerContractController;
import com.bory.web.controller.customer.info.CustomerAddressController;
import com.bory.web.controller.customer.info.CustomerBankController;
import com.bory.web.controller.customer.info.CustomerContactController;
import com.bory.web.controller.customer.info.CustomerController;
import com.bory.web.controller.customer.info.CustomerOwnerController;
import com.bory.web.controller.customer.info.CustomerTagController;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

/**
 * C-15/C-16（v35 CUS-003）：客户域写端点必须挂 {@code @RepeatSubmit} 兜底，读端点不得挂。
 * <p>
 * 反射扫描而非逐个点名，是为了让后续新增的 POST/PUT/DELETE 即使漏加注解也会让本用例变红；
 * 只读的导出/模板下载在 {@link #READ_SIDE_POSTS} 里显式点名，新增排除项必须写明理由。
 * </p>
 */
class CustomerWriteEndpointContractTest
{
    private static final List<Class<?>> CONTROLLERS = List.of(
            CustomerController.class,
            CustomerContractController.class,
            CustomerAddressController.class,
            CustomerBankController.class,
            CustomerContactController.class,
            CustomerOwnerController.class,
            CustomerTagController.class);

    /** 形式上是 POST 但只导出文件、不改状态的方法：控制器简名#方法名 */
    private static final Set<String> READ_SIDE_POSTS = Set.of(
            "CustomerController#export",
            "CustomerContractController#importTemplate");

    @Test
    void everyWriteEndpointGuardsRepeatSubmission()
    {
        int scanned = 0;
        for (Class<?> controller : CONTROLLERS)
        {
            for (Method method : controller.getDeclaredMethods())
            {
                boolean write = method.isAnnotationPresent(PostMapping.class)
                        || method.isAnnotationPresent(PutMapping.class)
                        || method.isAnnotationPresent(DeleteMapping.class);
                if (!write)
                {
                    continue;
                }
                scanned++;
                String name = controller.getSimpleName() + "#" + method.getName();
                if (READ_SIDE_POSTS.contains(name))
                {
                    continue;
                }
                RepeatSubmit repeatSubmit = method.getAnnotation(RepeatSubmit.class);
                assertNotNull(repeatSubmit, name + " 是写端点，须挂 @RepeatSubmit 防重复提交");
                assertEquals(5000, repeatSubmit.interval(), name + " 拦截窗口应为 5000ms");
                assertTrue(repeatSubmit.message().contains("重复提交"), name + " 提示语应含「重复提交」");
            }
        }
        assertTrue(scanned >= 20, "仅识别到 " + scanned + " 个写端点，采集范围异常，本用例将空转通过");
    }

    @Test
    void readEndpointsNotAffected()
    {
        for (Class<?> controller : CONTROLLERS)
        {
            for (Method method : controller.getDeclaredMethods())
            {
                if (method.isAnnotationPresent(GetMapping.class))
                {
                    assertNull(method.getAnnotation(RepeatSubmit.class),
                            controller.getSimpleName() + "#" + method.getName() + " 是查询端点，不应挂防重注解");
                }
            }
        }
    }

    /**
     * C-16：批量入参必须走服务端上限（{@code CustomerBatchGuard}），
     * 上限值本身是接口约定，改动须同步前端提示文案。
     */
    @Test
    void batchLimitIsDeclaredOnceAndBounded() throws Exception
    {
        Class<?> guard = Class.forName("com.bory.customer.support.CustomerBatchGuard");
        int max = guard.getField("MAX_BATCH_SIZE").getInt(null);
        assertTrue(max > 0 && max <= 500, "批量上限须为正数且不超过 500，当前 " + max);

        Method collectionCheck = guard.getMethod("assertWithinLimit", java.util.Collection.class);
        Method arrayCheck = guard.getMethod("assertWithinLimit", Object[].class);
        assertNotNull(collectionCheck);
        assertNotNull(arrayCheck);

        // 越界必须抛错（自证谓词，否则上限形同虚设）
        List<Long> oversized = new java.util.ArrayList<>();
        for (int i = 0; i <= max; i++)
        {
            oversized.add((long) i);
        }
        Exception thrown = null;
        try
        {
            collectionCheck.invoke(null, oversized);
        }
        catch (java.lang.reflect.InvocationTargetException e)
        {
            thrown = (Exception) e.getCause();
        }
        assertNotNull(thrown, "超出上限的集合必须被拒绝");
        assertTrue(thrown.getMessage().contains(String.valueOf(max)),
                "提示语应含上限值，实际：" + thrown.getMessage());

        // 边界内不得误伤
        oversized.remove(oversized.size() - 1);
        collectionCheck.invoke(null, oversized);
        assertEquals(max, oversized.size(), "边界样本应正好等于上限");
    }
}
