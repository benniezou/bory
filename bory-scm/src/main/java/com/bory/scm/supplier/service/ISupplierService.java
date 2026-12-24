package com.bory.scm.supplier.service;

import java.util.Collection;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.domain.Supplier;

/**
 * 供应商基本信息Service接口
 * <p>
 * 供应商编码由编码中心按 SUPPLIER 规则发号，不接受前端传入；
 * 删除为逻辑删除，同时级联软删联系人、银行账户。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
public interface ISupplierService
{
    /**
     * 根据ID查询供应商（不含联系人、银行账户）
     *
     * @param id 供应商主键ID
     * @return 供应商信息，不存在或已删除时返回 null
     */
    Supplier selectSupplierById(Long id);

    /**
     * 按ID批量查询供应商（不含联系人、银行账户）
     *
     * @param ids 供应商主键集合
     * @return 存在的供应商集合；空集合返回空列表
     */
    List<Supplier> selectSupplierByIds(Collection<Long> ids);

    /**
     * 根据ID查询供应商详情（含联系人、银行账户，账号只出末四位）
     *
     * @param id 供应商主键ID
     * @return 供应商详情，不存在或已删除时返回 null
     */
    Supplier selectSupplierDetailById(Long id, boolean unmask);

    /**
     * 查询供应商列表
     *
     * @param supplier 查询条件（编码/名称/简称/信用代码模糊，类型/等级/状态精确）
     * @return 供应商集合
     */
    List<Supplier> selectSupplierList(Supplier supplier);

    /**
     * 分页查询供应商列表，条件与 {@link #selectSupplierList(Supplier)} 同源
     *
     * @param page     分页参数
     * @param supplier 查询条件
     * @return 分页结果
     */
    IPage<Supplier> selectSupplierPage(Page<Supplier> page, Supplier supplier);

    /**
     * 供应商选择器：仅启用的供应商，最多 200 条，供前端下拉使用
     *
     * @param supplier 查询条件（编码/名称/简称模糊）
     * @return 只含 id / supplierCode / supplierName / shortName 的供应商集合
     */
    List<Supplier> selectSupplierOptions(Supplier supplier);

    /**
     * 新增供应商：生成供应商编码并写入创建人信息
     *
     * @param supplier 供应商信息
     * @return 受影响的行数
     */
    int insertSupplier(Supplier supplier);

    /**
     * 修改供应商：编码与创建审计字段不可变更
     *
     * @param supplier 供应商信息
     * @return 受影响的行数
     */
    int updateSupplier(Supplier supplier);

    /**
     * 批量删除供应商（逻辑删除，级联软删联系人、银行账户）
     *
     * @param ids 需要删除的供应商主键ID数组
     * @return 受影响的行数
     */
    int deleteSupplierByIds(Long[] ids);

    /**
     * 修改供应商状态
     *
     * @param supplier 包含 id 和 status 的供应商信息
     * @return 受影响的行数
     */
    int changeStatus(Supplier supplier);
}