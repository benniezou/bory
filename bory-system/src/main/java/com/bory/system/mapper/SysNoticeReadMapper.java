package com.bory.system.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysNotice;
import com.bory.system.domain.SysNoticeRead;

/**
 * 公告已读记录 数据层
 *
 * @author bory
 */
public interface SysNoticeReadMapper extends BaseMapper<SysNoticeRead>
{
    /**
     * 新增已读记录（忽略重复）
     *
     * @param noticeRead 已读记录
     * @return 结果
     */
    public int insertNoticeRead(SysNoticeRead noticeRead);

    /**
     * 查询某用户未读公告数量
     *
     * @param userId 用户ID
     * @return 未读数量
     */
    public int selectUnreadCount(@Param("userId") Long userId);

    /**
     * 查询某用户是否已读某公告
     *
     * @param noticeId 公告ID
     * @param userId   用户ID
     * @return 已读记录数（0未读 1已读）
     */
    public int selectIsRead(@Param("noticeId") Long noticeId, @Param("userId") Long userId);

    /**
     * 批量标记已读
     *
     * @param userId    用户ID
     * @param noticeIds 公告ID数组
     * @return 结果
     */
    public int insertNoticeReadBatch(@Param("userId") Long userId, @Param("noticeIds") Long[] noticeIds);

    /**
     * 查询带已读状态的公告列表（SQL层限制条数，一次查询完成）
     *
     * @param userId 用户ID
     * @param limit  最多返回条数
     * @return 带 isRead 标记的公告列表
     */
    public List<SysNotice> selectNoticeListWithReadStatus(@Param("userId") Long userId, @Param("limit") int limit);

    /**
     * 查询已阅读某公告的用户列表
     *
     * @param noticeId 公告ID
     * @param searchValue 搜索值
     * @param companyId 公司ID（hr_org 查询按公司隔离）
     * @return 已读用户列表
     */
    public List<Map<String, Object>> selectReadUsersByNoticeId(@Param("noticeId") Long noticeId, @Param("searchValue") String searchValue,
                                                                 @Param("companyId") Long companyId);

    /**
     * 分页查询已阅读某公告的用户列表
     * <p>
     * page 必须是**第一个**参数：MP 的分页拦截器只在方法签名里出现 IPage 时才改写 SQL，
     * 少了它这条就是全表查询且不报错。
     * 两个查询参数都要带 @Param：多参数方法会被打包成 ParamMap，
     * XML 里的裸名解析不到，test 条件还会静默恒假（闸门 R27）。
     * selectReadUsersByNoticeId 保留给不分页的调用方用。
     *
     * @param page        分页参数
     * @param noticeId    公告ID
     * @param searchValue 搜索值
     * @param companyId 公司ID（hr_org 查询按公司隔离）
     * @return 已读用户列表
     */
    public List<Map<String, Object>> selectReadUsersPage(IPage<Map<String, Object>> page, @Param("noticeId") Long noticeId, @Param("searchValue") String searchValue,
                                                           @Param("companyId") Long companyId);

    /**
     * 公告删除时清理对应已读记录
     *
     * @param noticeIds 公告ID数组
     * @return 结果
     */
    public int deleteByNoticeIds(@Param("noticeIds") Long[] noticeIds);
}
