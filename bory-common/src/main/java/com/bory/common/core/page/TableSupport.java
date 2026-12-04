package com.bory.common.core.page;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.ServletUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.html.EscapeUtil;

/**
 * 表格数据处理
 * 
 * @author bory
 */
public class TableSupport
{
    /**
     * 当前记录起始索引
     */
    public static final String PAGE_NUM = "pageNum";

    /**
     * 每页显示记录数
     */
    public static final String PAGE_SIZE = "pageSize";

    /**
     * 排序列
     */
    public static final String ORDER_BY_COLUMN = "orderByColumn";

    /**
     * 排序的方向 "desc" 或者 "asc".
     */
    public static final String IS_ASC = "isAsc";

    /**
     * 分页参数合理化
     */
    public static final String REASONABLE = "reasonable";

    /** 前端不传 pageNum 时的起始页 */
    private static final int DEFAULT_PAGE_NUM = 1;

    /** 前端不传 pageSize 时的每页行数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 回显入参的最大长度，超长串只截断展示 */
    private static final int ECHO_MAX_LENGTH = 50;

    /**
     * 封装分页对象
     */
    public static PageDomain getPageDomain()
    {
        PageDomain pageDomain = new PageDomain();
        pageDomain.setPageNum(strictInt(PAGE_NUM, ServletUtils.getParameter(PAGE_NUM), DEFAULT_PAGE_NUM));
        pageDomain.setPageSize(strictInt(PAGE_SIZE, ServletUtils.getParameter(PAGE_SIZE), DEFAULT_PAGE_SIZE));
        pageDomain.setOrderByColumn(ServletUtils.getParameter(ORDER_BY_COLUMN));
        pageDomain.setIsAsc(ServletUtils.getParameter(IS_ASC));
        pageDomain.setReasonable(ServletUtils.getParameterToBool(REASONABLE));
        return pageDomain;
    }

    public static PageDomain buildPageRequest()
    {
        return getPageDomain();
    }

    /**
     * 严格解析分页整数参数：不传用默认值，传了就必须是大于 0 的整数。
     *
     * 不能用 Convert.toInt：它对脏值静默回落默认值，pageNum=abc 会被当成第 1 页，
     * 于是「参数写错」和「查询成功」在前端看起来完全一样，前端传参 bug 就此被掩盖（DEF-008）。
     * 这里改成显式拒绝，并把参数名带进提示，让调用方知道该改哪个字段；
     * 回显值先截断再转义，避免超长入参或标签把错误提示撑变形。
     */
    static int strictInt(String name, String raw, int defaultValue)
    {
        // 纯空白串按「未传」处理：URL 上的 %20 不应被当成非法参数
        String value = StringUtils.isEmpty(raw) ? "" : raw.trim();
        if (StringUtils.isEmpty(value))
        {
            return defaultValue;
        }
        int parsed;
        try
        {
            parsed = Integer.parseInt(value);
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException(String.format("分页参数 [%s] 必须是整数，当前值：%s", name, echo(raw)),
                    HttpStatus.BAD_REQUEST);
        }
        if (parsed < 1)
        {
            throw new ServiceException(String.format("分页参数 [%s] 必须大于 0，当前值：%d", name, parsed),
                    HttpStatus.BAD_REQUEST);
        }
        return parsed;
    }

    /** 错误提示里回显调用方入参：截断长串并清除 HTML 标签 */
    private static String echo(String raw)
    {
        String clean = EscapeUtil.clean(raw);
        if (clean == null)
        {
            clean = "";
        }
        return clean.length() > ECHO_MAX_LENGTH ? clean.substring(0, ECHO_MAX_LENGTH) + "..." : clean;
    }
}
