package com.bory.customer.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.customer.domain.Customer;

/**
 * 客户主档Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 逻辑删除走 del_flag（全局 0 存在 / 2 删除），由实体上的 @TableLogic 启用。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface CustomerMapper extends BaseMapper<Customer>
{
    /**
     * 分页查询。
     * <p>
     * 不覆盖 BaseMapper#selectPage：它的签名是泛型方法
     * {@code <P extends IPage<T>> P selectPage(P, Wrapper<T>)}，
     * 用固定 IPage 参数声明会因擦除后同名而无法编译。
     * 这里以独立方法名声明：分页拦截器看到 IPage 入参会改写数据 SQL 并自动回填 total，
     * 但 records 需要显式回填（selectList 的返回类型是 List，MP 不会自动写入 page）。
     * </p>
     */
    default IPage<Customer> selectCustomerPage(IPage<Customer> page, Wrapper<Customer> queryWrapper)
    {
        page.setRecords(selectList(page, queryWrapper));
        return page;
    }
}
