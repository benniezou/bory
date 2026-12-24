package com.bory.customer.service;

import java.util.List;

import com.bory.customer.domain.CustomerAddress;

/**
 * 客户地址簿Service接口
 * <p>
 * 同一客户同一地址类型最多一个默认地址：写入前把同客户同类型的其他默认地址降级为 0，
 * 库端由生成列 uk_address_default 兜底。删除为逻辑删除（del_flag 0/2）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface ICustomerAddressService
{
    /**
     * 查询指定客户下的地址列表（默认地址在前）
     *
     * @param customerId 客户ID
     * @param unmask 是否返回收货电话明文，false 时默认脱敏
     * @return 地址集合
     */
    List<CustomerAddress> selectAddressListByCustomerId(Long customerId, boolean unmask);

    /**
     * 根据ID查询地址
     *
     * @param id 地址主键ID
     * @param unmask 是否返回收货电话明文，false 时默认脱敏
     * @return 地址信息，不存在时返回 null
     */
    CustomerAddress selectAddressById(Long id, boolean unmask);

    /**
     * 新增地址：默认地址自动降级同客户同类型的其他默认地址
     *
     * @param address 地址信息
     * @return 受影响的行数
     */
    int insertAddress(CustomerAddress address);

    /**
     * 修改地址：归属客户不可变更
     *
     * @param address 地址信息
     * @return 受影响的行数
     */
    int updateAddress(CustomerAddress address);

    /**
     * 批量删除地址（逻辑删除）
     *
     * @param ids 需要删除的地址主键ID数组
     * @return 受影响的行数
     */
    int deleteAddressByIds(Long[] ids);
}
