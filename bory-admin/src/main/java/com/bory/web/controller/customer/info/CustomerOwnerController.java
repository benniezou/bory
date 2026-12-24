package com.bory.web.controller.customer.info;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerOwner;
import com.bory.customer.service.ICustomerOwnerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户负责人Controller
 * <p>
 * 负责人模型为「公私海 + 履历」并存：
 * - 查询履历（GET /customer/owner/list?customerId=，按接任时间倒序）
 * - 移交/回收（PUT /customer/owner/assign，ownerUserId 为空表示退回公海池）
 * </p>
 * <p>
 * 移交时在同一事务内关闭当前履历、写入新履历并双写主档 owner_user_id / pool_status。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/customer/owner")
public class CustomerOwnerController extends BaseController
{
    @Autowired
    private ICustomerOwnerService ownerService;

    /**
     * 查询指定客户的负责人履历（不分页：单客户移交次数有限）
     */
    @PreAuthorize("@ss.hasPermi('customer:owner:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long customerId)
    {
        return getPlainTable(ownerService.selectOwnerHistory(customerId));
    }

    /**
     * 移交客户：body 传 id（客户ID）、ownerUserId、poolStatus、changeReason
     * <p>ownerUserId 为空表示退回公海池，此时 poolStatus 缺省按 0 处理。</p>
     */
    @PreAuthorize("@ss.hasPermi('customer:info:assign')")
    @Log(title = "客户负责人移交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/assign")
    public AjaxResult assign(@RequestBody Customer body)
    {
        return toAjax(ownerService.assignOwner(body.getId(), body.getOwnerUserId(),
                body.getPoolStatus(), body.getChangeReason()));
    }
}
