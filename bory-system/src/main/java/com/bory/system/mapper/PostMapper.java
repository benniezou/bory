package com.bory.system.mapper;

import java.util.List;
import com.bory.system.domain.Post;

/**
 * 用户岗位只读投影 数据层（数据源：HRM hr_position）
 *
 * @author bory
 */
public interface PostMapper
{
    /**
     * 查询所有岗位
     *
     * @return 岗位列表
     */
    public List<Post> selectPostAll();

    /**
     * 根据用户ID获取岗位选择框列表
     *
     * @param userId 用户ID
     * @return 选中岗位ID列表
     */
    public List<Long> selectPostListByUserId(Long userId);

    /**
     * 查询用户所属岗位组
     *
     * @param userName 用户名
     * @return 结果
     */
    public List<Post> selectPostsByUserName(String userName);
}
