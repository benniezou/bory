package com.bory.system.service;

import java.util.List;
import com.bory.system.domain.Post;

/**
 * 用户岗位只读投影 服务层
 *
 * @author bory
 */
public interface IPostService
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
}
