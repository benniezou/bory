package com.bory.web.controller.customer.info;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.customer.service.ICustomerTagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户标签Controller
 * <p>
 * 标签字典由种子预置（本期不提供维护页面），这里只提供只读接口：
 * - 全部启用标签（GET /customer/tag/options，按排序号）
 * - 指定客户已绑定标签（GET /customer/tag/list?customerId=）
 * </p>
 * <p>
 * 绑定走主档接口 PUT /customer/info/{id}/tags（权限 customer:tag:edit），全量覆盖。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/customer/tag")
public class CustomerTagController extends BaseController
{
    @Autowired
    private ICustomerTagService tagService;

    /**
     * 查询全部启用标签（供客户标签选择使用）
     */
    @PreAuthorize("@ss.hasPermi('customer:tag:list')")
    @GetMapping("/options")
    public TableDataInfo options()
    {
        return getPlainTable(tagService.selectAllTags());
    }

    /**
     * 查询指定客户已绑定的标签
     */
    @PreAuthorize("@ss.hasPermi('customer:tag:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long customerId)
    {
        return getPlainTable(tagService.selectTagsByCustomerId(customerId));
    }
}
