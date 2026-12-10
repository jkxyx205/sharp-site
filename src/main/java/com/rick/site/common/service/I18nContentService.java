package com.rick.site.common.service;

import com.rick.common.http.exception.BizException;
import com.rick.db.repository.EntityDAO;
import com.rick.db.repository.model.BaseEntity;
import com.rick.site.catalog.service.CategoryService;
import com.rick.site.catalog.service.CategoryService.ResolvedCategory;
import com.rick.site.catalog.service.CategoryView;
import com.rick.site.common.model.*;
import com.rick.site.i18n.service.I18nService;
import com.rick.site.page.service.HtmlSanitizer;
import com.rick.site.translate.TranslationService;

import java.util.*;

/**
 * 分类感知内容的展示解析基类(Template Method):在 {@link I18nEntityService} 之上,
 * 为 Product / Article / Video 收敛「详情/列表 + i18n 回退 + 分类展示信息」的同构逻辑。
 *
 * <p>多语言语义(与原各服务一致):
 * <ul>
 *   <li>详情 {@link #resolveForDisplay}:按当前语言取 i18n,缺失回退租户默认语言;</li>
 *   <li>列表 {@link #listForDisplay}:仅返回在指定语种已维护 i18n 的内容
 *       (不回退默认语种、不回退 slug),避免在 zh-CN 列表露出仅有 en-US 文案的条目;</li>
 *   <li>categorySlug/categoryName 来自内容所属分类(启用状态),分类缺失/停用时为 null。</li>
 * </ul>
 *
 * <p>富文本清洗:覆写 {@link #sanitizeI18n},对实现 {@link RichText} 的 i18n 行
 * 经 {@link HtmlSanitizer} 清洗 content(CLAUDE.md §9)。
 *
 * <p>子类钩子:{@link #categoryType}(PRODUCT/NEWS/VIDEO)、{@link #listVisible}(上架/已发布列表)、
 * {@link #newResolved}(组装子类自己的展示 record)。
 *
 * @param <D> 主实体 DAO
 * @param <E> 主实体(租户隔离 + slug + categoryId)
 * @param <J> i18n 行 DAO
 * @param <I> i18n 行实体
 * @param <R> 展示解析结果 record(子类嵌套类型,保持既有公开 API)
 * @author Rick.Xu
 */
public abstract class I18nContentService<
        D extends EntityDAO<E, Long>,
        E extends TenantBaseEntity<Long> & Slugged & Categorized,
        J extends EntityDAO<I, Long>,
        I extends BaseEntity<Long> & I18nRow,
        R extends ResolvedContent<I>>
        extends I18nEntityService<D, E, J, I> {

    private final HtmlSanitizer sanitizer;
    private final I18nService i18nService;
    private final CategoryService categoryService;

    protected I18nContentService(D baseDAO, J i18nDAO, TranslationService translationService,
                                 HtmlSanitizer sanitizer, I18nService i18nService,
                                 CategoryService categoryService) {
        super(baseDAO, i18nDAO, translationService);
        this.sanitizer = sanitizer;
        this.i18nService = i18nService;
        this.categoryService = categoryService;
    }

    // ---- 子类差异钩子 ----

    /** 内容所属分类的 type(如 PRODUCT/NEWS/VIDEO)。 */
    protected abstract String categoryType();

    /** 列表展示的数据源(上架/已发布,含排序);由子类一行委托既有公开列表方法。 */
    protected abstract List<E> listVisible();

    /** 组装子类的展示解析结果 record。 */
    protected abstract R newResolved(E entity, I i18nOrNull, String language,
                                     String categorySlug, String categoryName);

    // ---- 公共实现 ----

    /** 富文本 content 保存前经 HtmlSanitizer 清洗(仅对实现 RichText 的 i18n 行)。 */
    @Override
    protected void sanitizeI18n(I row) {
        if (row instanceof RichText rt) {
            rt.setContent(sanitizer.clean(rt.getContent()));
        }
    }

    /** 单条展示:按 slug 查实体 + i18n(缺失回退默认语言)+ 分类展示信息。 */
    public R resolveForDisplay(String slug, String language, String defaultLanguage) {
        E entity = findBySlug(slug)
                .orElseThrow(() -> new BizException(entityLabel() + "不存在: " + slug));
        return resolveOne(entity, language, defaultLanguage,
                resolvedCategoryById(language, defaultLanguage));
    }

    /**
     * 列表展示:仅返回在指定语种已维护 i18n 的内容(详见类注释「多语言语义」)。
     * 详情页仍走 {@link #resolveForDisplay},保留缺失回退默认语种的行为。
     */
    public List<R> listForDisplay(String language, String defaultLanguage) {
        Map<Long, ResolvedCategory> catById = resolvedCategoryById(language, defaultLanguage);
        List<R> out = new ArrayList<>();
        for (E entity : listVisible()) {
            R resolved = resolveOne(entity, language, defaultLanguage, catById);
            if (resolved.i18n() != null && language.equals(resolved.i18n().getLanguage())) {
                out.add(resolved);
            }
        }
        return out;
    }

    /**
     * 取启用分类的展示视图(slug + 已解析 i18n 名称),按 sort 排序。
     * 供内容页遍历所有分类、按分类分组展示(模板用 {@code cat.slug} 过滤全量内容)。
     */
    public List<CategoryView> listCategoryViews(String language, String defaultLanguage) {
        List<CategoryView> out = new ArrayList<>();
        for (ResolvedCategory rc : resolvedCategories(language, defaultLanguage)) {
            out.add(new CategoryView(rc.category().getSlug(),
                    rc.i18n() != null ? rc.i18n().getName() : null));
        }
        return out;
    }

    /** 单条解析:加载 i18n 映射 → 语种回退 → 分类展示信息 → 组装子类 record。 */
    private R resolveOne(E entity, String language, String defaultLanguage,
                         Map<Long, ResolvedCategory> catById) {
        Optional<I> resolved = i18nService.resolve(loadI18nMap(entity.getId()), language, defaultLanguage);
        String effectiveLanguage = resolved.map(I18nRow::getLanguage).orElse(defaultLanguage);
        CategoryInfo ci = categoryInfo(catById, entity.getCategoryId());
        return newResolved(entity, resolved.orElse(null), effectiveLanguage, ci.slug(), ci.name());
    }

    /** 取所有启用分类的 id→已解析(含 i18n 名称)映射,供内容解析 categorySlug/categoryName。 */
    private Map<Long, ResolvedCategory> resolvedCategoryById(String language, String defaultLanguage) {
        Map<Long, ResolvedCategory> map = new HashMap<>();
        for (ResolvedCategory rc : resolvedCategories(language, defaultLanguage)) {
            map.put(rc.category().getId(), rc);
        }
        return map;
    }

    private Iterable<ResolvedCategory> resolvedCategories(String language, String defaultLanguage) {
        return categoryService.resolveForDisplay(categoryType(), language, defaultLanguage).values();
    }

    /** 从已解析分类映射取 (slug, name);categoryId 为空或分类未启用 → (null, null)。 */
    private static CategoryInfo categoryInfo(Map<Long, ResolvedCategory> map, Long categoryId) {
        ResolvedCategory rc = categoryId == null ? null : map.get(categoryId);
        if (rc == null) {
            return new CategoryInfo(null, null);
        }
        return new CategoryInfo(rc.category().getSlug(),
                rc.i18n() != null ? rc.i18n().getName() : null);
    }

    /** 分类展示信息(slug + 已解析 i18n 名称)。 */
    private record CategoryInfo(String slug, String name) {
    }
}
