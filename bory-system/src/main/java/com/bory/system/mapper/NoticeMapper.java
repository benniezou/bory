package com.bory.system.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.Notice;

/**
 * 通知公告表 数据层
 * 
 * @author bory
 */
public interface NoticeMapper extends BaseMapper<Notice>
{
    /**
     * 查询公告信息
     * 
     * @param noticeId 公告ID
     * @return 公告信息
     */
    public Notice selectNoticeById(Long noticeId);

    /**
     * 查询公告列表
     * 
     * @param notice 公告信息
     * @return 公告集合
     */
    public List<Notice> selectNoticeList(Notice notice);

    /**
     * 分页查询公告列表
     * <p>
     * page 必须是**第一个**参数：MP 的分页拦截器只在方法签名里出现 IPage 时才改写 SQL，
     * 少了它这条就是全表查询且不报错。
     * 查询对象要加 @Param：多参数方法会被打包成 ParamMap，
     * XML 里的裸属性名（#{noticeTitle}）解析不到，且 test 条件会静默恒假（闸门 R27）。
     * selectNoticeList 保留给不分页的调用方用（文档 §5.3 步骤 5）。
     */
    public List<Notice> selectNoticePage(IPage<Notice> page, @Param("notice") Notice notice);

    /**
     * 新增公告
     * 
     * @param notice 公告信息
     * @return 结果
     */
    public int insertNotice(Notice notice);

    /**
     * 修改公告
     * 
     * @param notice 公告信息
     * @return 结果
     */
    public int updateNotice(Notice notice);

    /**
     * 批量删除公告
     * 
     * @param noticeId 公告ID
     * @return 结果
     */
    public int deleteNoticeById(Long noticeId);

    /**
     * 批量删除公告信息
     * 
     * @param noticeIds 需要删除的公告ID
     * @return 结果
     */
    public int deleteNoticeByIds(Long[] noticeIds);
}
