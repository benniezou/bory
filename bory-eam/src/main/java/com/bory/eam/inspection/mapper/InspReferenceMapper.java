package com.bory.eam.inspection.mapper;

import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.dto.InspUploadFileRow;
import com.bory.eam.inspection.dto.InspUserRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 统一引擎外部只读适配查询（独立运行边界端口）：
 * 只读取既有地点主档 gad_site、设备档案 md_equipment 与统一上传登记 sys_upload_file，
 * 不写任何关联模块表，不引入物理外键。地点现行表名为 gad_site（20261220 前缀迁移后）。
 */
@Mapper
public interface InspReferenceMapper {

    @Select("SELECT id, site_code AS code, site_name AS name, status, parent_id AS locationId "
            + "FROM gad_site WHERE id = #{id} AND del_flag = '0' LIMIT 1")
    InspObjectRow selectSite(@Param("id") Long id);

    @Select("SELECT id, site_code AS code, site_name AS name, status "
            + "FROM gad_site WHERE id = #{id} AND del_flag = '0' LIMIT 1")
    InspObjectRow selectSiteDetail(@Param("id") Long id);

    @Select("SELECT id, equipment_code AS code, equipment_name AS name, equipment_status AS status, "
            + "workshop AS locationName, equipment_category AS category, workshop, equipment_model AS model "
            + "FROM md_equipment WHERE id = #{id} AND is_deleted = 0 LIMIT 1")
    InspObjectRow selectEquipment(@Param("id") Long id);

    @Select("SELECT id, site_code AS code, site_name AS name, status, address, manager_name AS managerName "
            + "FROM gad_site WHERE (site_code = #{code} OR qr_content = #{code}) AND del_flag = '0' LIMIT 2")
    List<InspObjectRow> selectSitesByCode(@Param("code") String code);

    @Select("SELECT id, equipment_code AS code, equipment_name AS name, equipment_status AS status, "
            + "workshop AS locationName, equipment_category AS category, equipment_model AS model, "
            + "asset_code AS assetCode, line_name AS lineName, responsible_person AS responsiblePerson "
            + "FROM md_equipment WHERE (equipment_code = #{code} OR asset_code = #{code}) AND is_deleted = 0 LIMIT 2")
    List<InspObjectRow> selectEquipmentsByCode(@Param("code") String code);

    @Select("SELECT id, site_name AS name FROM gad_site WHERE id = #{id} AND del_flag = '0' LIMIT 1")
    String selectSiteName(@Param("id") Long id);

    @Select("SELECT file_id AS fileId, resource_path AS resourcePath, original_name AS originalName, "
            + "business_type AS businessType FROM sys_upload_file WHERE file_id = #{fileId} LIMIT 1")
    InspUploadFileRow selectUploadFile(@Param("fileId") Long fileId);

    @Select("SELECT u.user_id AS id, u.user_name AS username, u.cn_name AS name, u.dept_id AS deptId, "
            + "d.dept_name AS deptName FROM sys_user u LEFT JOIN sys_dept d ON d.dept_id = u.dept_id "
            + "WHERE u.user_id = #{id} AND u.del_flag = '0' LIMIT 1")
    InspUserRow selectUser(@Param("id") Long id);
}
