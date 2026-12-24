package com.bory.gad.purchase.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 操作人显示名批量读取。
 *
 * <p>档案表只存 user_id，界面要显示姓名；批量查一次避免逐行 N+1。
 * 查不到（用户已删除）时返回集里没有该 id，前端按原始 ID 兜底显示。
 */
@Mapper
public interface SupplyUserMapper {

    @Select({"<script>",
            "SELECT user_id AS userId, nick_name AS nickName, user_name AS userName",
            "FROM sys_user WHERE del_flag = '0' AND user_id IN",
            "<foreach collection='userIds' item='uid' open='(' separator=',' close=')'>#{uid}</foreach>",
            "</script>"})
    List<Map<String, Object>> selectDisplayNames(@Param("userIds") Collection<Long> userIds);
}
