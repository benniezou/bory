package com.bory.gad.base.file.constants;

/**
 * GAD-01 公共附件关系常量（gad_file_relation，批次 01 公共基础表）。
 *
 * <p>同一业务对象同一文件同一版本唯一（company_id, business_domain, business_type, business_id,
 * file_id, file_version）；解绑仅置为 INACTIVE 保留痕迹，不物理删除。
 */
public final class FileConstants {

    private FileConstants() {
    }

    /** 业务类型 / 审计 business_type / 幂等 business_type。 */
    public static final String BIZ_TYPE = "GAD_FILE_RELATION";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_INACTIVE = "INACTIVE";

    public static final String ACTION_BIND = "BIND";

    public static final String ACTION_UNBIND = "UNBIND";
}
