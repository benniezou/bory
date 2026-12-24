package com.bory.gad.vendor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vendor.domain.VendorAttachment;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 附件关联 Mapper。
 *
 * <p>{@link #deleteByVendorId} 是「整体替换」语义用的：
 * 修改附件时先删旧关联再插新关联。注意文件实体本身在文件服务里，
 * 这里删的只是绑定关系，不会删文件。
 */
@Mapper
public interface VendorAttachmentMapper extends BaseMapper<VendorAttachment> {

    @Select("SELECT id, service_provider_id, file_id, file_name_snapshot, file_category, file_description, sort_order, created_by, created_at FROM gad_service_provider_attachment "
            + "WHERE service_provider_id = #{providerId} "
            + "ORDER BY sort_order ASC, id ASC "
            + "LIMIT #{limit}")
    List<VendorAttachment> selectByVendorId(@Param("providerId") Long providerId,
                                                          @Param("limit") int limit);

    @Delete("DELETE FROM gad_service_provider_attachment "
            + "WHERE service_provider_id = #{providerId}")
    int deleteByVendorId(@Param("providerId") Long providerId);

    /**
     * 批量插入附件关联。调用方必须保证 items 非空。
     *
     * <p>file_category 由 DTO 显式提供（DDL 上是 NOT NULL），
     * file_name_snapshot 由文件服务返回，不接受客户端伪造。
     */
    @Insert("<script>"
            + "INSERT INTO gad_service_provider_attachment "
            + "(id, service_provider_id, file_id, file_name_snapshot, file_category, "
            + " file_description, sort_order, created_by, created_at) VALUES "
            + "<foreach collection='items' item='item' separator=','>"
            + "(#{item.id}, #{item.vendorId}, #{item.fileId}, "
            + " #{item.fileNameSnapshot}, #{item.fileCategory}, #{item.fileDescription}, "
            + " #{item.sortOrder}, #{item.createdBy}, #{item.createdAt})"
            + "</foreach>"
            + "</script>")
    int batchInsert(@Param("items") List<VendorAttachment> items);
}
