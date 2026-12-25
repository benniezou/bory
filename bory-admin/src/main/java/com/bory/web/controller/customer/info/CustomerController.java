package com.bory.web.controller.customer.info;

import java.util.List;
import java.util.Map;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerChangeLog;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.service.ICustomerService;
import com.bory.customer.service.ICustomerTagService;
import com.bory.web.core.audit.SensitiveDataAudit;
import jakarta.servlet.http.HttpServletResponse;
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
 * 客户档案Controller
 * <p>
 * 提供客户主档的 RESTful API 接口，包括：
 * - 分页列表查询（GET /customer/info/list）
 * - 详情查询（GET /customer/info/{id}?unmask=，聚合联系人/地址/银行/负责人履历/标签/外部编码）
 * - 变更日志（GET /customer/info/{id}/logs，按操作时间倒序）
 * - 标签绑定（PUT /customer/info/{id}/tags，全量覆盖）
 * - 新增（POST /customer/info，客户编码由服务端发号）
 * - 修改（PUT /customer/info，编码不可变更）
 * - 状态修改（PUT /customer/info/changeStatus）
 * - 分配/回收（PUT /customer/info/transfer，归属为空即退回公海池）
 * - 删除（DELETE /customer/info/{ids}，级联清理联系人、地址簿、银行、负责人履历）
 * - 导出（POST /customer/info/export）
 * - 选择器（GET /customer/info/options、GET /customer/info/ownerOptions）
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/customer/info")
public class CustomerController extends BaseController
{
    @Autowired
    private ICustomerService customerService;

    @Autowired
    private ICustomerChangeLogService changeLogService;

    @Autowired
    private ICustomerTagService tagService;

    @Autowired
    private SensitiveDataAudit sensitiveDataAudit;

    /**
     * 查询客户列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('customer:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(Customer customer)
    {
        return getDataTable(customerService.selectCustomerPage(startPage(), customer));
    }

    /**
     * 导出客户列表为 Excel 文件
     */
    @PreAuthorize("@ss.hasPermi('customer:info:export')")
    @Log(title = "客户信息", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, Customer customer)
    {
        List<Customer> list = customerService.selectCustomerPage(startExport(), customer).getRecords();
        checkExportRows(list, "客户信息数据");
        ExcelUtil<Customer> util = new ExcelUtil<>(Customer.class);
        util.exportExcel(response, list, "客户信息数据");
    }

    /**
     * 获取客户详情（聚合联系人、地址、银行、负责人履历、标签、外部编码）
     *
     * @param unmask 1 表示返回联系人手机号/邮箱与地址收货电话明文，默认 0 掩码；银行账号始终只出末四位。
     *               明文另需独立权限 customer:info:unmask，且每次明文查看落操作审计。
     */
    @PreAuthorize("@ss.hasPermi('customer:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id, @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        // 普通查询权限只管看档案，不授予敏感明文；否则任何持 query 的账号可在 URL
        // 追加 ?unmask=1 并遍历 id 批量拉取联系人手机号/邮箱与地址电话
        if (plaintext && !SecurityUtils.hasPermi("customer:info:unmask"))
        {
            throw new ServiceException("无客户联系人及地址敏感信息明文查看权限", HttpStatus.FORBIDDEN);
        }
        Object detail = customerService.selectCustomerDetailById(id, plaintext);
        if (plaintext && detail != null)
        {
            sensitiveDataAudit.recordPlaintextView("客户敏感信息明文查看",
                    "com.bory.web.controller.customer.info.CustomerController.getInfo()",
                    Map.of("customerId", id, "fields",
                            List.of("contacts.mobile", "contacts.email", "addresses.receiverMobile")));
        }
        return success(detail);
    }

    /**
     * 查询客户变更审计日志（按操作时间倒序，最多 500 条）
     *
     * @param moduleType 模块过滤：MASTER/CONTACT/ADDRESS/BANK/OWNER/TAG，为空查全部
     */
    @PreAuthorize("@ss.hasPermi('customer:log:list')")
    @GetMapping("/{id}/logs")
    public AjaxResult logs(@PathVariable Long id,
                           @RequestParam(required = false) String moduleType)
    {
        List<CustomerChangeLog> logs = changeLogService.selectLogs(id, moduleType);
        return success(logs);
    }

    /**
     * 绑定客户标签（全量覆盖：提交空数组即清空）
     */
    @PreAuthorize("@ss.hasPermi('customer:tag:edit')")
    @Log(title = "客户标签", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/tags")
    public AjaxResult bindTags(@PathVariable Long id, @RequestBody List<Long> tagIds)
    {
        return success(tagService.bindTags(id, tagIds));
    }

    /**
     * 新增客户
     */
    @PreAuthorize("@ss.hasPermi('customer:info:add')")
    @Log(title = "客户信息", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@Valid @RequestBody Customer customer)
    {
        // 新增时直接指定归属等同分配，必须另持分配权限，避免 add 权限旁路分配与负责人履历
        if (customer.getOwnerUserId() != null && !SecurityUtils.hasPermi("customer:info:assign"))
        {
            throw new ServiceException("无客户分配权限，不能指定归属销售员", HttpStatus.FORBIDDEN);
        }
        return toAjax(customerService.insertCustomer(customer));
    }

    /**
     * 修改客户（支持部分字段更新，未提交字段保持原值）
     */
    @PreAuthorize("@ss.hasPermi('customer:info:edit')")
    @Log(title = "客户信息", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public AjaxResult edit(@Validated(Customer.PartialUpdate.class) @RequestBody Customer customer)
    {
        return toAjax(customerService.updateCustomer(customer));
    }

    /**
     * 修改客户状态（0正常 1冻结 2流失）
     */
    @PreAuthorize("@ss.hasPermi('customer:info:edit')")
    @Log(title = "客户信息", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/changeStatus")
    public AjaxResult changeStatus(@Validated({Customer.PartialUpdate.class, Customer.StatusChange.class}) @RequestBody Customer customer)
    {
        return toAjax(customerService.changeStatus(customer));
    }

    /**
     * 分配/回收客户：ownerUserId 为空表示退回公海池
     */
    @PreAuthorize("@ss.hasPermi('customer:info:assign')")
    @Log(title = "客户分配", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/transfer")
    public AjaxResult transfer(@Validated(Customer.PartialUpdate.class) @RequestBody Customer customer)
    {
        return toAjax(customerService.transferOwner(customer));
    }

    /**
     * 删除客户（级联清理联系人、地址簿）
     */
    @PreAuthorize("@ss.hasPermi('customer:info:remove')")
    @Log(title = "客户信息", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(customerService.deleteCustomerByIds(ids));
    }

    /**
     * 获取客户选择器列表（仅正常状态，供前端下拉使用）
     */
    @PreAuthorize("@ss.hasPermi('customer:info:list')")
    @GetMapping("/options")
    public AjaxResult options(Customer customer)
    {
        return success(customerService.selectCustomerOptions(customer));
    }

    /**
     * 获取归属销售员选择器列表（仅启用状态的系统用户）
     */
    @PreAuthorize("@ss.hasPermi('customer:info:list')")
    @GetMapping("/ownerOptions")
    public AjaxResult ownerOptions()
    {
        return success(customerService.selectOwnerOptions());
    }
}
