package com.bory.web.controller.customer.contract;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.customer.contract.domain.CustomerContract;
import com.bory.customer.contract.domain.vo.CustomerContractImportVO;
import com.bory.customer.contract.service.ICustomerContractService;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.multipart.MultipartFile;

/**
 * 客户合约Controller
 * <p>
 * 草稿建合约 → 激活 → 销售订单行引用合约明细（ContractQuotaValidator 实时聚合 + 行锁防超卖）；
 * 合约单价是唯一价格基准，引用合约行的订单必须按合约价执行。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@RestController
@RequestMapping("/customer/contract")
public class CustomerContractController extends BaseController
{
    @Autowired
    private ICustomerContractService contractService;

    /**
     * 合约分页列表（查询前刷新过期状态）
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:list')")
    @GetMapping("/list")
    public TableDataInfo list(CustomerContract query)
    {
        return getDataTable(contractService.selectContractPage(startPage(), query));
    }

    /**
     * 客户当前有效合约行选项（剩余额度 > 0），供销售下单选择
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:query')")
    @GetMapping("/line-options")
    public AjaxResult lineOptions(@RequestParam Long customerId, @RequestParam(required = false) Long materialId)
    {
        return success(contractService.selectLineOptions(customerId, materialId));
    }

    /**
     * 合约详情（含明细与实时占用）
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(contractService.selectContractById(id));
    }

    /**
     * 新建草稿合约（合约号由编码中心 CUSTOMER_CONTRACT 发放）
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:add')")
    @Log(title = "客户合约", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@Validated @RequestBody CustomerContract contract)
    {
        return success(contractService.createContract(contract, getUsername()));
    }

    /**
     * 修改草稿合约（明细行重建）
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:edit')")
    @Log(title = "客户合约", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public AjaxResult edit(@Validated(CustomerContract.PartialUpdate.class) @RequestBody CustomerContract contract)
    {
        contractService.updateContract(contract, getUsername());
        return success();
    }

    /**
     * 导入客户合约（一份 Excel 一张合约，整单原子；失败返回逐行错误）
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:import')")
    @Log(title = "客户合约", businessType = BusinessType.IMPORT)
    @RepeatSubmit
    @PostMapping("/importData")
    public AjaxResult importData(MultipartFile file) throws Exception
    {
        ExcelUtil<CustomerContractImportVO> util = new ExcelUtil<>(CustomerContractImportVO.class);
        return success(contractService.importContract(util.importExcel(file.getInputStream()), getUsername()));
    }

    /**
     * 下载客户合约导入模板
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:import')")
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<CustomerContractImportVO> util = new ExcelUtil<>(CustomerContractImportVO.class);
        util.importTemplateExcel(response, "客户合约导入模板");
    }

    /**
     * 删除草稿合约
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:remove')")
    @Log(title = "客户合约", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        contractService.deleteContract(id, getUsername());
        return success();
    }

    /**
     * 激活合约（草稿 → 生效中）
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:activate')")
    @Log(title = "客户合约", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/activate/{id}")
    public AjaxResult activate(@PathVariable Long id)
    {
        contractService.activateContract(id, getUsername());
        return success();
    }

    /**
     * 终止合约（生效中/已到期 → 已终止）
     */
    @PreAuthorize("@ss.hasPermi('customer:contract:terminate')")
    @Log(title = "客户合约", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/terminate/{id}")
    public AjaxResult terminate(@PathVariable Long id)
    {
        contractService.terminateContract(id, getUsername());
        return success();
    }
}
