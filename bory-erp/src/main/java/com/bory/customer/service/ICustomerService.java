package com.bory.customer.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.customer.domain.Customer;

/**
 * 客户主档Service接口
 * <p>
 * 客户编码由编码中心按 CUSTOMER 规则发号，不接受前端传入；
 * 归属销售员为空时客户回到公海池（pool_status = 0）；
 * 删除为逻辑删除，同一事务内物理清理联系人、地址簿。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface ICustomerService
{
    /**
     * 根据ID查询客户（不含联系人、地址）
     *
     * @param id 客户主键ID
     * @return 客户信息，不存在或已删除时返回 null
     */
    Customer selectCustomerById(Long id);

    /**
     * 根据ID查询客户详情（含联系人、地址、银行、负责人履历、标签、归属销售员姓名）
     *
     * @param id     客户主键ID
     * @param unmask 是否返回联系人手机号明文（银行账号永远只出末四位）
     * @return 客户详情，不存在或已删除时返回 null
     */
    Customer selectCustomerDetailById(Long id, boolean unmask);

    /**
     * 查询客户列表
     *
     * @param customer 查询条件（编码/名称/简称/信用代码/行业模糊，类型/分级/归属状态/状态精确）
     * @return 客户集合
     */
    List<Customer> selectCustomerList(Customer customer);

    /**
     * 分页查询客户列表，条件与 {@link #selectCustomerList(Customer)} 同源
     *
     * @param page     分页参数
     * @param customer 查询条件
     * @return 分页结果（记录已填充归属销售员姓名）
     */
    IPage<Customer> selectCustomerPage(Page<Customer> page, Customer customer);

    /**
     * 客户选择器：仅正常状态的客户，最多 200 条，供前端下拉使用
     *
     * @param customer 查询条件（编码/名称/简称模糊）
     * @return 只含 id / customerCode / customerName / shortName 的客户集合
     */
    List<Customer> selectCustomerOptions(Customer customer);

    /**
     * 归属销售员选择器：仅启用状态的系统用户，最多 500 条
     *
     * @return 只含 userId / userName / cnName 的用户集合
     */
    List<OwnerOption> selectOwnerOptions();

    /**
     * 新增客户：生成客户编码并写入创建人信息
     *
     * @param customer 客户信息
     * @return 受影响的行数
     */
    int insertCustomer(Customer customer);

    /**
     * 修改客户：编码与创建审计字段不可变更
     *
     * @param customer 客户信息
     * @return 受影响的行数
     */
    int updateCustomer(Customer customer);

    /**
     * 分配/回收客户：ownerUserId 为空表示退回公海池
     *
     * @param customer 包含 id 与 ownerUserId 的信息
     * @return 受影响的行数
     */
    int transferOwner(Customer customer);

    /**
     * 批量删除客户（逻辑删除，同一事务内物理删除联系人、地址簿）
     *
     * @param ids 需要删除的客户主键ID数组
     * @return 受影响的行数
     */
    int deleteCustomerByIds(Long[] ids);

    /**
     * 修改客户状态（0正常 1冻结 2流失）
     *
     * @param customer 包含 id 和 status 的客户信息
     * @return 受影响的行数
     */
    int changeStatus(Customer customer);

    /**
     * 归属销售员选项
     *
     * @param userId 用户ID
     * @param userName 登录账号
     * @param cnName 中文姓名
     */
    record OwnerOption(Long userId, String userName, String cnName)
    {
    }
}
