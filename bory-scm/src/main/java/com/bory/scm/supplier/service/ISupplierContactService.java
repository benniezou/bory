package com.bory.scm.supplier.service;

import java.util.List;

import com.bory.scm.supplier.domain.SupplierContact;

/**
 * 供应商联系人Service接口
 * <p>
 * 同一供应商只允许一个「启用的主要联系人」：写入前由服务层先降级其他主要联系人，
 * 库端 active_primary_supplier_id 唯一索引兜底并发场景。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
public interface ISupplierContactService
{
    /**
     * 查询指定供应商的联系人列表（主要联系人排前）
     *
     * @param supplierId 供应商主键ID
     * @param unmask     是否返回手机号/邮箱明文；false 时由服务层统一脱敏
     * @return 联系人集合
     */
    List<SupplierContact> selectContactListBySupplierId(Long supplierId, boolean unmask);

    /**
     * 根据ID查询联系人
     *
     * @param id     联系人主键ID
     * @param unmask 是否返回手机号/邮箱明文；false 时由服务层统一脱敏
     * @return 联系人信息，不存在或已删除时返回 null
     */
    SupplierContact selectContactById(Long id, boolean unmask);

    /**
     * 新增联系人
     *
     * @param contact 联系人信息
     * @return 受影响的行数
     */
    int insertContact(SupplierContact contact);

    /**
     * 修改联系人（归属供应商不可变更）
     *
     * @param contact 联系人信息
     * @return 受影响的行数
     */
    int updateContact(SupplierContact contact);

    /**
     * 批量删除联系人（逻辑删除）
     *
     * @param ids 需要删除的联系人主键ID数组
     * @return 受影响的行数
     */
    int deleteContactByIds(Long[] ids);
}