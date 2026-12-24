package com.bory.framework.plugin;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;

/**
 * 本项目的 MP 分页拦截器：页码越界时夹回**最后一页**。
 *
 * 不能直接用父类：父类的 overflow 是拦截器级开关且 handlerOverflow 写死回第一页
 * （setCurrent(1)）；不开 overflow 则越界时**根本不发数据查询**，响应变成「空列表 + total=N」。
 * 本仓列表接口约定「越界回最后一页」：前端筛选后 pageNum 常残留越界值，
 * 用户预期是停在最后一页。这是可被察觉的行为差异，所以覆盖方法而不是配开关。
 *
 * 越界判断发生在 count 之后、数据查询之前，改 current 不会重跑 count。
 *
 * @author bory
 */
public class BoryPaginationInnerInterceptor extends PaginationInnerInterceptor
{
    public BoryPaginationInnerInterceptor(DbType dbType)
    {
        super(dbType);
        // 打开父类的溢出处理开关，归到第几页由下面的覆盖决定
        setOverflow(true);
    }

    @Override
    protected void handlerOverflow(IPage<?> page)
    {
        long pages = page.getPages();
        page.setCurrent(pages > 0 ? pages : 1L);
    }
}
