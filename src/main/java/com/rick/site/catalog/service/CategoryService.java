package com.rick.site.catalog.service;

import com.rick.site.catalog.dao.CategoryDAO;
import com.rick.site.catalog.dao.CategoryI18nDAO;
import com.rick.site.catalog.entity.Category;
import com.rick.site.catalog.entity.CategoryI18n;
import com.rick.site.common.service.I18nEntityService;
import com.rick.site.common.util.Queries;
import com.rick.site.i18n.service.I18nService;
import com.rick.site.translate.TranslationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 分类服务(TASK-0601),PRODUCT / NEWS / VIDEO 共用,type 区分。
 *
 * <p>租户隔离、(category_id, language) 幂等 upsert i18n、翻译同步与逻辑删除的公共逻辑
 * 见 {@link I18nEntityService};本类提供分类差异:按 (type, slug) 幂等 upsert 主实体
 * (覆写 {@link #findForUpsert})、按 type 的列表查询与展示解析。
 *
 * @author Rick.Xu
 */
@Service
@Validated
public class CategoryService extends
        I18nEntityService<CategoryDAO, Category, CategoryI18nDAO, CategoryI18n> {

    private final I18nService i18nService;

    public CategoryService(CategoryDAO baseDAO, CategoryI18nDAO i18nDAO, I18nService i18nService,
                           TranslationService translationService) {
        super(baseDAO, i18nDAO, translationService);
        this.i18nService = i18nService;
    }

    public List<Category> listByType(String type) {
        return baseDAO.select("type = :type ORDER BY sort, id", Map.of("type", type));
    }

    public List<Category> listEnabled(String type) {
        return baseDAO.select("type = :type AND status = 1 ORDER BY sort, id", Map.of("type", type));
    }

    /** 租户内按 (type, slug) 查分类(slug 仅在 type 内唯一)。 */
    public Optional<Category> findBySlug(String type, String slug) {
        List<Category> found = baseDAO.select(
                "type = :type AND slug = :slug",
                Map.of("type", type, "slug", slug));
        return Queries.firstOrEmpty(found);
    }

    /** 幂等 upsert:按 (type, slug) 命中则更新,否则新增(公共流程见基类)。 */
    @Transactional(rollbackFor = Exception.class)
    public Category saveCategory(Category category) {
        return upsertBySlug(category);
    }

    /** 展示:按 type 取启用分类(排序),每条取当前语言 i18n(缺失回退默认),按 slug 索引。 */
    public Map<String, ResolvedCategory> resolveForDisplay(String type,
                                                            String language, String defaultLanguage) {
        Map<String, ResolvedCategory> map = new LinkedHashMap<>();
        for (Category category : listEnabled(type)) {
            Map<String, CategoryI18n> byLanguage = loadI18nMap(category.getId());
            Optional<CategoryI18n> resolved = i18nService.resolve(byLanguage, language, defaultLanguage);
            String effectiveLanguage = resolved.map(CategoryI18n::getLanguage).orElse(defaultLanguage);
            map.put(category.getSlug(), new ResolvedCategory(category, resolved.orElse(null), effectiveLanguage));
        }
        return map;
    }

    // ---- 基类钩子 ----

    @Override
    protected String entityLabel() {
        return "分类";
    }

    @Override
    protected String ownerFkColumn() {
        return "category_id";
    }

    /** 分类 slug 仅在 type 内唯一,upsert 查重须带 type。 */
    @Override
    protected Optional<Category> findForUpsert(Category entity) {
        return findBySlug(entity.getType(), entity.getSlug());
    }

    @Override
    protected CategoryI18n newI18nRow() {
        return new CategoryI18n();
    }

    @Override
    protected void assignOwner(CategoryI18n row, Long categoryId) {
        row.setCategoryId(categoryId);
    }

    @Override
    protected Map<String, String> translationFields(CategoryI18n source) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("name", source.getName());
        fields.put("description", source.getDescription());
        return fields;
    }

    @Override
    protected void applyTranslation(CategoryI18n target, String language, Map<String, String> t) {
        target.setLanguage(language);
        target.setName(t.get("name"));
        target.setDescription(t.get("description"));
    }

    /** 展示结果:分类 + 命中语言 + i18n(可能为 null)。 */
    public record ResolvedCategory(Category category, CategoryI18n i18n, String language) {
    }
}
