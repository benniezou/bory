package com.bory.system.service.impl;

import java.util.List;
import org.springframework.stereotype.Service;
import com.bory.system.domain.Post;
import com.bory.system.mapper.PostMapper;
import com.bory.system.service.IPostService;

/**
 * 用户岗位只读投影 服务层处理（岗位主档为 HRM hr_position）
 *
 * @author bory
 */
@Service
public class PostServiceImpl implements IPostService
{
    private final PostMapper postMapper;

    public PostServiceImpl(PostMapper postMapper)
    {
        this.postMapper = postMapper;
    }

    @Override
    public List<Post> selectPostAll()
    {
        return postMapper.selectPostAll();
    }

    @Override
    public List<Long> selectPostListByUserId(Long userId)
    {
        return postMapper.selectPostListByUserId(userId);
    }
}
