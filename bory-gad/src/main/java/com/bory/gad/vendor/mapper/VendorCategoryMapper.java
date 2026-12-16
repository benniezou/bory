package com.bory.gad.vendor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vendor.domain.VendorCategory;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 服务商分类 Mapper。
 *
 * <p>分类是业务主数据，查询一律带启用条件；停用分类不参与新建档案。
 *
 * <p>用注解 SQL 而不是 XML：仓库原本没有 src/main/resources，
 * 现有唯一的手写 SQL（OfficeSiteMapper.selectPurposeOptions）就是注解 + 拼接。
 * 主档那三条动态 SQL 单独走 XML（条件组合多，需要人工核对），两者并存是有意的。
 */
@Mapper
public interface VendorCategoryMapper extends BaseMapper<VendorCategory> {

    /**
     * 取「当前公司可用」的分类：本公司分类 + 集团级分类（company_id IS NULL），只取启用的。
     */
    @Select("SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE enabled = 1 "
            + "  AND del_flag = '0' "
            + "  AND (company_id = #{companyId} OR company_id IS NULL) "
            + "ORDER BY sort_order ASC, id ASC "
            + "LIMIT 500")
    List<VendorCategory> selectEnabledCategories(@Param("companyId") Long companyId);

    /**
     * 按编码取「当前公司可用的分类」：优先公司级，其次集团级（company_id IS NULL）。
     *
     * <p>del_flag 条件手写：自定义 @Select 不经过 MyBatis-Plus 的 @TableLogic 拦截。
     */
    @Select("SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE category_code = #{categoryCode} "
            + "  AND enabled = 1 "
            + "  AND del_flag = '0' "
            + "  AND (company_id = #{companyId} OR company_id IS NULL) "
            + "ORDER BY (company_id IS NULL) ASC, sort_order ASC, id ASC "
            + "LIMIT 1")
    VendorCategory selectEnabledByCode(@Param("companyId") Long companyId,
                                                   @Param("categoryCode") String categoryCode);

    /**
     * 按 ID 取分类，并限定「本公司或集团级」。
     */
    @Select("SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE id = #{categoryId} "
            + "  AND del_flag = '0' "
            + "  AND (company_id = #{companyId} OR company_id IS NULL) "
            + "LIMIT 1")
    VendorCategory selectUsableById(@Param("companyId") Long companyId,
                                                @Param("categoryId") Long categoryId);

    /**
     * 分类树节点：本公司分类 + 集团级分类，一次查全（GAD-BE-04.4.8.8）。
     *
     * <p>**一次查询、内存组装**：树服务不允许按节点逐条查父，那是典型 N+1，
     * 5 级 200 个节点会打出 200 次 SQL。
     *
     * <p>排序按层级→排序号→ID：父节点必定排在子节点之前，组装时不需要二次排序。
     * LIMIT 2000 是脏数据保护，不是业务上限。
     *
     * @param onlyEnabled true 只取启用分类（选分类的树）；false 取全部（管理树）
     */
    @Select("<script>"
            + "SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE del_flag = '0' "
            + "  AND (company_id = #{companyId} OR company_id IS NULL) "
            + "<if test='onlyEnabled'> AND enabled = 1 </if>"
            + "ORDER BY category_level ASC, sort_order ASC, id ASC "
            + "LIMIT 2000"
            + "</script>")
    List<VendorCategory> selectTreeNodes(@Param("companyId") Long companyId,
                                                     @Param("onlyEnabled") boolean onlyEnabled);

    /**
     * 按 ID 取「可见」分类：本公司或集团级，含停用（详情/管理视图要看得到停用记录）。
     */
    @Select("SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE id = #{categoryId} "
            + "  AND del_flag = '0' "
            + "  AND (company_id = #{companyId} OR company_id IS NULL) "
            + "LIMIT 1")
    VendorCategory selectVisibleById(@Param("companyId") Long companyId,
                                                 @Param("categoryId") Long categoryId);

    /** 子分类数量（不看启停）：删除保护的依据。 */
    @Select("SELECT COUNT(*) FROM gad_service_provider_category "
            + "WHERE parent_id = #{parentId} AND del_flag = '0'")
    long countChildren(@Param("parentId") Long parentId);

    /** 启用状态的子分类数量：停用保护的依据。 */
    @Select("SELECT COUNT(*) FROM gad_service_provider_category "
            + "WHERE parent_id = #{parentId} AND del_flag = '0' AND enabled = 1")
    long countEnabledChildren(@Param("parentId") Long parentId);

    /**
     * 仍引用该分类的有效服务商档案数量（未逻辑删除）。
     *
     * <p>状态不参与：暂停的服务商恢复后仍需要这个分类，
     * 只统计 ACTIVE 会让「先暂停再停用分类」变成绕过引用保护的捷径。
     */
    @Select("SELECT COUNT(*) FROM gad_service_provider "
            + "WHERE category_id = #{categoryId} AND del_flag = '0'")
    long countReferencedVendors(@Param("categoryId") Long categoryId);

    /**
     * 同归属范围下编码是否已存在。
     *
     * <p>用 `IFNULL(company_id, 0)` 比对而不是 `company_id = #{companyId}`：
     * 集团级 company_id 是 NULL，等值比较永远不成立，集团内重码就查不出来。
     * 与 DDL 的 `uk_gad_sp_category_scope_code(scope_key, category_code)` 同口径。
     *
     * <p><b>刻意不带 `del_flag = '0'`</b>：唯一索引不含删除标记，编码是永久占用
     * （软删后也不能复用）。若这里过滤掉已删行，应用层会说「没重复」，
     * 数据库随后抛 1062——用户看到的是「保存失败」，而不是「编码已被历史分类占用」。
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM gad_service_provider_category "
            + "WHERE category_code = #{categoryCode} "
            + "  AND IFNULL(company_id, 0) = IFNULL(#{companyId}, 0) "
            + "<if test='excludeId != null'> AND id &lt;&gt; #{excludeId} </if>"
            + "</script>")
    long countSameCode(@Param("companyId") Long companyId,
                       @Param("categoryCode") String categoryCode,
                       @Param("excludeId") Long excludeId);

    /**
     * 同父分类下名称是否重复（同归属范围内）。
     *
     * <p>`parent_id &lt;=&gt; #{parentId}` 是 MySQL 的 NULL 安全等值：
     * 根节点的 parent_id 是 NULL，用 `=` 会让「根层同名」永远查不到。
     *
     * <p><b>同样不带 `del_flag = '0'`</b>：`uk_gad_sp_category_parent_name` 不含删除标记，
     * 同级名称也是永久占用。名称比较走的是数据库生成列 `name_key`（LOWER(TRIM())），
     * 所以这里按原值 `category_name` 比会有极少数差异（如大小写），
     * 差异部分交给唯一索引兜底，应用层只负责给出可读提示。
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM gad_service_provider_category "
            + "WHERE category_name = #{categoryName} "
            + "  AND parent_id &lt;=&gt; #{parentId} "
            + "  AND IFNULL(company_id, 0) = IFNULL(#{companyId}, 0) "
            + "<if test='excludeId != null'> AND id &lt;&gt; #{excludeId} </if>"
            + "</script>")
    long countSiblingName(@Param("companyId") Long companyId,
                          @Param("parentId") Long parentId,
                          @Param("categoryName") String categoryName,
                          @Param("excludeId") Long excludeId);

    // ============================================================ 写路径（GAD-BE-04.4.8.9）

    /**
     * 按 ID 取并加行锁。所有写操作的第一步：不加锁的「先查后写」在并发下等于没校验。
     */
    @Select("SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE id = #{id} AND del_flag = '0' LIMIT 1 FOR UPDATE")
    VendorCategory selectForUpdate(@Param("id") Long id);

    /**
     * 服务商写入侧的引用校验：锁住分类行，确认「对本公司可用」。
     *
     * <p>不在这里判断 enabled：返回实体让调用方区分「不存在/无权」与「已停用」，
     * 报错文案才能说清是哪一种。锁的作用是让「校验通过 → 插入服务商」与
     * 「停用该分类」互斥，避免 CAT-036 的失效引用。
     */
    @Select("SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE id = #{categoryId} "
            + "  AND del_flag = '0' "
            + "  AND (company_id = #{companyId} OR company_id IS NULL) "
            + "LIMIT 1 FOR UPDATE")
    VendorCategory selectUsableForUpdate(@Param("companyId") Long companyId,
                                                     @Param("categoryId") Long categoryId);

    /**
     * 锁住整棵子树：移动时先锁后代再改路径，否则并发移动会让路径与父子关系错位。
     *
     * <p>按 id 排序加锁是死锁预防的一部分（不同事务以同一顺序取锁）。
     * LIMIT 2000 是异常保护：一棵正常的 5 级分类树不可能有 2000 个节点。
     */
    @Select("SELECT id, company_id, category_code, category_name, parent_id, category_path, category_level, sort_order, enabled, description, version_no, created_by, created_at, updated_by, updated_at, del_flag FROM gad_service_provider_category "
            + "WHERE del_flag = '0' "
            + "  AND category_path LIKE CONCAT(#{categoryPath}, '/%') "
            + "ORDER BY id "
            + "LIMIT 2000 FOR UPDATE")
    List<VendorCategory> selectDescendantsForUpdate(@Param("categoryPath") String categoryPath);

    /** 插入分类。生成列 scope_key / parent_owner_key / name_key 由数据库算出，绝不出现。 */
    @Insert("INSERT INTO gad_service_provider_category ("
            + "id, company_id, category_code, category_name, parent_id, "
            + "category_path, category_level, sort_order, enabled, description, "
            + "version_no, created_by, created_at, updated_by, updated_at, del_flag"
            + ") VALUES ("
            + "#{id}, #{companyId}, #{categoryCode}, #{categoryName}, #{parentId}, "
            + "#{categoryPath}, #{categoryLevel}, #{sortOrder}, #{enabled}, #{description}, "
            + "0, #{createdBy}, CURRENT_TIMESTAMP(3), #{createdBy}, CURRENT_TIMESTAMP(3), '0'"
            + ")")
    int insertCategory(VendorCategory entity);

    /**
     * 改名称/排序/说明。编码与归属不在这里（一改就是另一个分类）。
     *
     * <p>0 行 = 版本冲突 / 已删除 / 无权，调用方统一按冲突提示刷新。
     */
    @Update("UPDATE gad_service_provider_category "
            + "SET category_name = #{entity.categoryName}, "
            + "    sort_order    = #{entity.sortOrder}, "
            + "    description   = #{entity.description}, "
            + "    version_no    = version_no + 1, "
            + "    updated_by    = #{entity.updatedBy}, "
            + "    updated_at    = CURRENT_TIMESTAMP(3) "
            + "WHERE id = #{entity.id} "
            + "  AND version_no = #{expectedVersion} "
            + "  AND del_flag = '0'")
    int updateCategoryWithVersion(@Param("entity") VendorCategory entity,
                                  @Param("expectedVersion") Integer expectedVersion);

    /** 移动自身：parent_id + 路径 + 层级三个字段必须一起改，只改一个是脏数据。 */
    @Update("UPDATE gad_service_provider_category "
            + "SET parent_id      = #{parentId}, "
            + "    category_path  = #{categoryPath}, "
            + "    category_level = #{categoryLevel}, "
            + "    version_no     = version_no + 1, "
            + "    updated_by     = #{operatorId}, "
            + "    updated_at     = CURRENT_TIMESTAMP(3) "
            + "WHERE id = #{id} "
            + "  AND version_no = #{expectedVersion} "
            + "  AND del_flag = '0'")
    int moveCategoryWithVersion(@Param("id") Long id,
                                @Param("parentId") Long parentId,
                                @Param("categoryPath") String categoryPath,
                                @Param("categoryLevel") Integer categoryLevel,
                                @Param("expectedVersion") Integer expectedVersion,
                                @Param("operatorId") Long operatorId);

    /**
     * 整棵子树重写路径与层级。
     *
     * <p>`SUBSTRING(category_path, CHAR_LENGTH(oldPrefix) + 1)` 保留路径尾部，
     * 不能在 Java 里逐节点算——那是 N 次 UPDATE，中途失败会留下半新半旧的树。
     *
     * <p>WHERE 用 `LIKE CONCAT(oldPrefix, '/%')` 而不是 `LIKE oldPrefix%`：
     * 后者会把 `/1/10` 误当成 `/1/1` 的后代。
     */
    @Update("UPDATE gad_service_provider_category "
            + "SET category_path  = CONCAT(#{newPrefix}, SUBSTRING(category_path, CHAR_LENGTH(#{oldPrefix}) + 1)), "
            + "    category_level = category_level + #{levelDiff}, "
            + "    version_no     = version_no + 1, "
            + "    updated_by     = #{operatorId}, "
            + "    updated_at     = CURRENT_TIMESTAMP(3) "
            + "WHERE del_flag = '0' "
            + "  AND category_path LIKE CONCAT(#{oldPrefix}, '/%')")
    int updateDescendantPaths(@Param("oldPrefix") String oldPrefix,
                              @Param("newPrefix") String newPrefix,
                              @Param("levelDiff") Integer levelDiff,
                              @Param("operatorId") Long operatorId);

    /** 启停用：`enabled <> #{enabled}` 保证重复提交返回 0 行而不是把版本号白刷一次。 */
    @Update("UPDATE gad_service_provider_category "
            + "SET enabled    = #{enabled}, "
            + "    version_no = version_no + 1, "
            + "    updated_by = #{operatorId}, "
            + "    updated_at = CURRENT_TIMESTAMP(3) "
            + "WHERE id = #{id} "
            + "  AND enabled <> #{enabled} "
            + "  AND version_no = #{expectedVersion} "
            + "  AND del_flag = '0'")
    int updateStatusWithVersion(@Param("id") Long id,
                                @Param("enabled") Integer enabled,
                                @Param("expectedVersion") Integer expectedVersion,
                                @Param("operatorId") Long operatorId);

    /** 逻辑删除：del_flag '0' → '2'，不做物理删除（历史与引用快照要能回指）。 */
    @Update("UPDATE gad_service_provider_category "
            + "SET del_flag   = '2', "
            + "    version_no = version_no + 1, "
            + "    updated_by = #{operatorId}, "
            + "    updated_at = CURRENT_TIMESTAMP(3) "
            + "WHERE id = #{id} "
            + "  AND version_no = #{expectedVersion} "
            + "  AND del_flag = '0'")
    int logicalDeleteWithVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId);

    /**
     * 历史引用总数：**含已逻辑删除的服务商档案**。
     *
     * <p>删除分类比停用更严格：停用只需没有「在用」档案，删除要求没有任何历史引用，
     * 否则历史详情里 `category_id` 会指向一条不存在的分类。
     */
    @Select("SELECT COUNT(*) FROM gad_service_provider "
            + "WHERE category_id = #{categoryId}")
    long countAllReferencedVendors(@Param("categoryId") Long categoryId);
}
