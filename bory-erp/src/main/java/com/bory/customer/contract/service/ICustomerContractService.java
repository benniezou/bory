package com.bory.customer.contract.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.customer.contract.domain.CustomerContract;
import com.bory.customer.contract.domain.vo.ContractLineOption;
import com.bory.customer.contract.domain.vo.CustomerContractImportResult;
import com.bory.customer.contract.domain.vo.CustomerContractImportVO;

/**
 * 客户合约 Service
 * <p>
 * 状态流转：DRAFT → ACTIVE（激活）→ TERMINATED（终止）；到期由查询前批量刷新为 EXPIRED。
 * 行级额度校验见 ContractQuotaValidator，销售下单时调用。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public interface ICustomerContractService
{
    /** 合约分页列表（查询前刷新过期状态） */
    IPage<CustomerContract> selectContractPage(Page<CustomerContract> page, CustomerContract query);

    /** 合约详情（含明细与实时占用） */
    CustomerContract selectContractById(Long id);

    /** 新建草稿合约（systemCode 由编码中心 CUSTOMER_CONTRACT 发放） */
    Long createContract(CustomerContract contract, String operator);

    /** 修改草稿合约（明细行物理删除后重建） */
    void updateContract(CustomerContract contract, String operator);

    /** 删除草稿合约 */
    void deleteContract(Long id, String operator);

    /** 激活合约（DRAFT → ACTIVE） */
    void activateContract(Long id, String operator);

    /** 终止合约（ACTIVE/EXPIRED → TERMINATED） */
    void terminateContract(Long id, String operator);

    /** 客户当前有效合约行选项（剩余额度 > 0），供销售下单选择 */
    List<ContractLineOption> selectLineOptions(Long customerId, Long materialId);

    /**
     * Excel 导入合约（一份文件一张合约，整单原子：任一行校验失败则不写入）
     *
     * @param rows     Excel 行（表头字段 + 明细行平铺）
     * @param operator 操作人
     * @return 导入结果；失败时 errors 含行号、料号与原因
     */
    CustomerContractImportResult importContract(List<CustomerContractImportVO> rows, String operator);
}
