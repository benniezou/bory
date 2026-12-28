package com.bory.web.controller.customer.info;

import java.util.List;
import java.util.Map;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.service.ICustomerAddressService;
import com.bory.web.core.audit.SensitiveDataAudit;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户地址簿Controller
 * <p>
 * 提供客户地址簿的 RESTful API 接口，包括：
 * - 按客户查询地址列表（GET /customer/address/list?customerId=）
 * - 详情查询（GET /customer/address/{id}）
 * - 新增（POST /customer/address，设为默认时自动降级同类型其他默认地址）
 * - 修改（PUT /customer/address，归属客户不可变更）
 * - 删除（DELETE /customer/address/{ids}，逻辑删除）
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/customer/address")
public class CustomerAddressController extends BaseController
{
    @Autowired
    private ICustomerAddressService addressService;

    @Autowired
    private SensitiveDataAudit sensitiveDataAudit;

    /**
     * 查询指定客户的地址列表（不分页：单客户地址数量有限）
     *
     * @param unmask 1 表示返回收货电话明文，默认 0 掩码；明文另需独立权限
     *               customer:info:unmask，且每次明文查看落操作审计
     */
    @PreAuthorize("@ss.hasPermi('customer:address:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long customerId,
                              @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        TableDataInfo table = getPlainTable(addressService.selectAddressListByCustomerId(customerId, plaintext));
        if (plaintext)
        {
            sensitiveDataAudit.recordPlaintextView("客户地址明文查看",
                    "com.bory.web.controller.customer.info.CustomerAddressController.list()",
                    Map.of("customerId", customerId, "fields", List.of("receiverMobile")));
        }
        return table;
    }

    /**
     * 获取地址详情
     *
     * @param unmask 1 表示返回收货电话明文，默认 0 掩码
     */
    @PreAuthorize("@ss.hasPermi('customer:address:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id,
                              @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        CustomerAddress address = addressService.selectAddressById(id, plaintext);
        if (plaintext && address != null)
        {
            sensitiveDataAudit.recordPlaintextView("客户地址明文查看",
                    "com.bory.web.controller.customer.info.CustomerAddressController.getInfo()",
                    Map.of("addressId", id, "fields", List.of("receiverMobile")));
        }
        return success(address);
    }

    /** 明文收货电话必须持有独立权限点；list/query 只管看档案，不授予敏感明文 */
    private void requireUnmaskPermission(boolean plaintext)
    {
        if (plaintext && !SecurityUtils.hasPermi("customer:info:unmask"))
        {
            throw new ServiceException("无客户联系人及地址敏感信息明文查看权限", HttpStatus.FORBIDDEN);
        }
    }

    /**
     * 新增地址
     */
    @PreAuthorize("@ss.hasPermi('customer:address:add')")
    @Log(title = "客户地址", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@Valid @RequestBody CustomerAddress address)
    {
        return toAjax(addressService.insertAddress(address));
    }

    /**
     * 修改地址（支持部分字段更新，未提交字段保持原值）
     */
    @PreAuthorize("@ss.hasPermi('customer:address:edit')")
    @Log(title = "客户地址", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public AjaxResult edit(@Validated(CustomerAddress.PartialUpdate.class) @RequestBody CustomerAddress address)
    {
        return toAjax(addressService.updateAddress(address));
    }

    /**
     * 删除地址（逻辑删除，记审计日志）
     */
    @PreAuthorize("@ss.hasPermi('customer:address:remove')")
    @Log(title = "客户地址", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(addressService.deleteAddressByIds(ids));
    }
}
