package com.bory.qms.attachment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.attachment.domain.Attachment;
import org.apache.ibatis.annotations.Mapper;

/**
 * QMS附件与文件中心关联 Mapper，对应数据库表 qm_attachment
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface AttachmentMapper extends BaseMapper<Attachment>
{
}
