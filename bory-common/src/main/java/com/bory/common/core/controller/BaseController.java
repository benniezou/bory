package com.bory.common.core.controller;

import java.beans.PropertyEditorSupport;
import java.util.Date;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.page.PageDomain;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.core.page.TableSupport;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.sql.SqlUtil;

/**
 * web层通用数据处理
 *
 * @author bory
 */
public class BaseController
{
    protected final Logger logger = LoggerFactory.getLogger(this.getClass());

    /**
     * 将前台传递过来的日期格式的字符串，自动转化为Date类型
     */
    @InitBinder
    public void initBinder(WebDataBinder binder)
    {
        // Date 类型转换
        binder.registerCustomEditor(Date.class, new PropertyEditorSupport()
        {
            @Override
            public void setAsText(String text)
            {
                setValue(DateUtils.parseDate(text));
            }
        });
    }

    /**
     * 按请求参数构造 MyBatis-Plus 的分页对象。
     *
     * 三处关键守卫：
     * ① 参数范围由 TableSupport.strictInt 把关：pageNum / pageSize 必须是大于 0 的整数，
     *    污值（pageNum=abc、pageNum=-1、pageSize=0）直接以 400 拒绝，不再静默回落默认值；
     *    这里只保留 null 兜底，防止调用方手工构造的 PageDomain 绕过校验。
     * ② pageSize 上限夹取（见 MAX_PAGE_SIZE），避免 {@code pageSize=1000000} 把分页接口退化成全表拉取；
     * ③ 排序先经 SqlUtil.escapeOrderBySql（正则白名单 + 长度上限）校验，再拆成 OrderItem；
     *    校验的是「列名 + 方向」整体串，不能只校验列名。
     *
     * 页码越界（current &gt; 总页数）不在这里处理：count 先于数据查询执行，
     * 夹回最后一页由 BoryPaginationInnerInterceptor.handlerOverflow 完成。
     */
    protected <T> Page<T> startPage()
    {
        PageDomain pageDomain = TableSupport.buildPageRequest();
        long current = pageDomain.getPageNum() == null ? 1L : pageDomain.getPageNum();
        long size = pageDomain.getPageSize() == null ? DEFAULT_PAGE_SIZE : pageDomain.getPageSize();
        if (size > MAX_PAGE_SIZE)
        {
            logger.warn("请求 pageSize={} 超过上限 {}，按上限执行", size, MAX_PAGE_SIZE);
            size = MAX_PAGE_SIZE;
        }
        Page<T> page = new Page<>(current, size);
        // 白名单校验放在这里，是为了让"排序参数非法"在进 SQL 之前就以 400/业务异常结束，
        // 而不是生成一条非法 ORDER BY 交给数据库报错。
        String orderBy = SqlUtil.escapeOrderBySql(pageDomain.getOrderBy());
        if (StringUtils.isNotEmpty(orderBy))
        {
            String[] parts = orderBy.trim().split("\\s+");
            boolean asc = parts.length < 2 || !"desc".equalsIgnoreCase(parts[1]);
            page.addOrder(asc ? OrderItem.asc(parts[0]) : OrderItem.desc(parts[0]));
        }
        return page;
    }

    /** 前端不传 pageSize 时的默认值 */
    private static final long DEFAULT_PAGE_SIZE = 10L;

    /** 单页行数硬上限：分页接口不许退化成全表拉取 */
    private static final long MAX_PAGE_SIZE = 500L;

    /** 单次导出的默认最大行数，可被 bory.export.max-rows 覆盖，理由见 setExportMaxRows */
    protected static final int MAX_EXPORT_ROWS = 50000;

    /** 当前生效的导出行数上限（默认 MAX_EXPORT_ROWS） */
    protected int exportMaxRows = MAX_EXPORT_ROWS;

    /**
     * 导出行数上限，允许按部署环境下调（日志表只增不删，业务表接了逻辑删除后历史行也一直在，
     * 全表导出会把整表读进堆内并把响应拖到网关超时）。
     * 留这个配置位还有一个硬理由：冒烟回归要验证"超限即中止"这条分支，
     * 而本机日志表只有一千行——不能为了测它造 5 万行数据。
     */
    @Value("${bory.export.max-rows:" + MAX_EXPORT_ROWS + "}")
    public void setExportMaxRows(int exportMaxRows)
    {
        this.exportMaxRows = exportMaxRows;
    }

    /**
     * 导出前置分页：只取 exportMaxRows + 1 行。
     * 多取的那 1 行是探针，用来区分「正好到上限」（可以导）和「超过上限」（必须拦），
     * 否则两者在 list.size() == 50000 上无法分辨。searchCount=false 关掉 COUNT(*)：
     * 导出不需要总数，而对大表 count 一次比取数更贵。
     */
    protected <T> Page<T> startExport()
    {
        Page<T> page = new Page<>(1L, exportMaxRows + 1L);
        page.setSearchCount(false);
        return page;
    }

    /**
     * 校验带上限查询的结果行数，超限抛业务异常。
     *
     * 为什么是"中止"而不是"截断 + 提示"：前端 download() 走 blob 分支时只能拿到响应体
     *（utils/request.ts 的响应拦截器对 blob 直接回传 res.data，而该文件属禁改清单），
     * 响应头里的"仅导出最近 N 行"前端读不到。所以把超限做成一次明确的失败：
     * ServiceException 经 GlobalExceptionHandler 转成 code=500 的 JSON 体，
     * blobValidate 判出不是 blob 后把 msg 弹成错误提示，用户能看到原因和下一步怎么办。
     */
    protected void checkExportRows(List<?> list, String sheetName)
    {
        if (list != null && list.size() > exportMaxRows)
        {
            throw new ServiceException(String.format("「%s」数据量超过单次导出上限 %d 行，请按日期或条件缩小范围后分批导出",
                    sheetName, exportMaxRows));
        }
    }

    /**
     * 响应请求分页数据（新：total 来自分页拦截器算出的那条 count）。
     */
    protected TableDataInfo getDataTable(IPage<?> page)
    {
        TableDataInfo rspData = new TableDataInfo();
        rspData.setCode(HttpStatus.SUCCESS);
        rspData.setMsg("查询成功");
        rspData.setRows(page.getRecords());
        rspData.setTotal(page.getTotal());
        return rspData;
    }

    /**
     * 不分页的表格响应：数据本来就在内存里（在线用户来自 Redis），没有 total 可问。
     *
     * 单独起名而不是复用 getDataTable(List)，是为了让"这条列表不分页"这件事写在调用点上——
     * 迁移结束后 List 版本会被删除，届时仍走 List 的调用会编译失败，而不是悄悄留一个 total=行数的分页接口。
     */
    protected TableDataInfo getPlainTable(List<?> list)
    {
        TableDataInfo rspData = new TableDataInfo();
        rspData.setCode(HttpStatus.SUCCESS);
        rspData.setMsg("查询成功");
        rspData.setRows(list);
        rspData.setTotal(list == null ? 0 : list.size());
        return rspData;
    }

    /**
     * 返回成功
     */
    public AjaxResult success()
    {
        return AjaxResult.success();
    }

    /**
     * 返回失败消息
     */
    public AjaxResult error()
    {
        return AjaxResult.error();
    }

    /**
     * 返回成功消息
     */
    public AjaxResult success(String message)
    {
        return AjaxResult.success(message);
    }

    /**
     * 返回成功消息
     */
    public AjaxResult success(Object data)
    {
        return AjaxResult.success(data);
    }

    /**
     * 返回失败消息
     */
    public AjaxResult error(String message)
    {
        return AjaxResult.error(message);
    }

    /**
     * 返回警告消息
     */
    public AjaxResult warn(String message)
    {
        return AjaxResult.warn(message);
    }

    /**
     * 响应返回结果
     *
     * @param rows 影响行数
     * @return 操作结果
     */
    protected AjaxResult toAjax(int rows)
    {
        return rows > 0 ? AjaxResult.success() : AjaxResult.error();
    }

    /**
     * 响应返回结果
     *
     * @param result 结果
     * @return 操作结果
     */
    protected AjaxResult toAjax(boolean result)
    {
        return result ? success() : error();
    }

    /**
     * 页面跳转
     */
    public String redirect(String url)
    {
        return StringUtils.format("redirect:{}", url);
    }

    /**
     * 获取用户缓存信息
     */
    public LoginUser getLoginUser()
    {
        return SecurityUtils.getLoginUser();
    }

    /**
     * 获取登录用户id
     */
    public Long getUserId()
    {
        return getLoginUser().getUserId();
    }

    /**
     * 获取登录部门id
     */
    public Long getDeptId()
    {
        return getLoginUser().getDeptId();
    }

    /**
     * 获取登录用户名
     */
    public String getUsername()
    {
        return getLoginUser().getUsername();
    }
}
