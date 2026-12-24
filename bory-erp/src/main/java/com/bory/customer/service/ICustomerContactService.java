package com.bory.customer.service;

import java.util.List;

import com.bory.customer.domain.CustomerContact;

/**
 * 客户联系人Service接口
 * <p>
 * 一个客户最多一个首要联系人：写入前把同客户其他联系人的 is_default 降级为 0，
 * 库端由生成列 uk_contact_default 兜底。删除为逻辑删除（del_flag 0/2）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface ICustomerContactService
{
    /**
     * 查询指定客户下的联系人列表（首要联系人在前）
     *
     * @param customerId 客户ID
     * @param unmask 是否返回手机号/邮箱明文，false 时默认脱敏
     * @return 联系人集合
     */
    List<CustomerContact> selectContactListByCustomerId(Long customerId, boolean unmask);

    /**
     * 根据ID查询联系人
     *
     * @param id 联系人主键ID
     * @param unmask 是否返回手机号/邮箱明文，false 时默认脱敏
     * @return 联系人信息，不存在时返回 null
     */
    CustomerContact selectContactById(Long id, boolean unmask);

    /**
     * 新增联系人：首要联系人自动降级同客户其他联系人
     *
     * @param contact 联系人信息
     * @return 受影响的行数
     */
    int insertContact(CustomerContact contact);

    /**
     * 修改联系人：归属客户不可变更
     *
     * @param contact 联系人信息
     * @return 受影响的行数
     */
    int updateContact(CustomerContact contact);

    /**
     * 批量删除联系人（逻辑删除）
     *
     * @param ids 需要删除的联系人主键ID数组
     * @return 受影响的行数
     */
    int deleteContactByIds(Long[] ids);
}
