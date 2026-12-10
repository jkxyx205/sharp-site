package com.rick.site.news.service;

import com.rick.site.catalog.service.CategoryService;
import com.rick.site.common.model.ResolvedContent;
import com.rick.site.common.service.I18nContentService;
import com.rick.site.i18n.service.I18nService;
import com.rick.site.news.dao.ArticleDAO;
import com.rick.site.news.dao.ArticleI18nDAO;
import com.rick.site.news.entity.Article;
import com.rick.site.news.entity.ArticleI18n;
import com.rick.site.page.service.HtmlSanitizer;
import com.rick.site.translate.TranslationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 新闻服务(TASK-0702 / 0703 / 0705)。
 *
 * <p>租户隔离、slug 幂等 upsert、(article_id, language) 幂等 upsert i18n、富文本清洗、
 * 翻译同步与展示解析(i18n 回退 + 分类信息)的公共逻辑见 {@link I18nContentService};
 * 本类仅提供新闻差异:按发布时间的列表排序与翻译字段集。
 * 新闻分类复用 {@code CategoryService}(type=NEWS),不在本服务重复实现。
 *
 * @author Rick.Xu
 */
@Service
@Validated
public class ArticleService extends
        I18nContentService<ArticleDAO, Article, ArticleI18nDAO, ArticleI18n, ArticleService.ResolvedArticle> {

    public ArticleService(ArticleDAO baseDAO, ArticleI18nDAO i18nDAO,
                          HtmlSanitizer sanitizer, I18nService i18nService,
                          CategoryService categoryService, TranslationService translationService) {
        super(baseDAO, i18nDAO, translationService, sanitizer, i18nService, categoryService);
    }

    public List<Article> listByTenant() {
        return baseDAO.select("1=1 ORDER BY sort, publish_time DESC NULLS LAST, id", Map.of());
    }

    public List<Article> listPublished() {
        return baseDAO.select("status = 1 ORDER BY publish_time DESC NULLS LAST, sort, id", Map.of());
    }

    /** 后台按分类筛选(租户隔离由 SiteDatabaseConfig 统一追加)。 */
    public List<Article> listByCategory(Long categoryId) {
        return baseDAO.select("category_id = :categoryId ORDER BY sort, publish_time DESC NULLS LAST, id",
                Map.of("categoryId", categoryId));
    }

    /** 幂等 upsert:按 slug 命中则更新,否则新增(公共流程见基类)。 */
    @Transactional(rollbackFor = Exception.class)
    public Article saveArticle(Article article) {
        return upsertBySlug(article);
    }

    // ---- 基类钩子 ----

    @Override
    protected String entityLabel() {
        return "新闻";
    }

    @Override
    protected String ownerFkColumn() {
        return "article_id";
    }

    @Override
    protected String categoryType() {
        return "NEWS";
    }

    @Override
    protected ArticleI18n newI18nRow() {
        return new ArticleI18n();
    }

    @Override
    protected void assignOwner(ArticleI18n row, Long articleId) {
        row.setArticleId(articleId);
    }

    @Override
    protected List<Article> listVisible() {
        return listPublished();
    }

    @Override
    protected Map<String, String> translationFields(ArticleI18n source) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("title", source.getTitle());
        fields.put("summary", source.getSummary());
        fields.put("content", source.getContent());
        fields.put("seoTitle", source.getSeoTitle());
        fields.put("seoDescription", source.getSeoDescription());
        return fields;
    }

    @Override
    protected void applyTranslation(ArticleI18n target, String language, Map<String, String> t) {
        target.setLanguage(language);
        target.setTitle(t.get("title"));
        target.setSummary(t.get("summary"));
        target.setContent(t.get("content"));
        target.setSeoTitle(t.get("seoTitle"));
        target.setSeoDescription(t.get("seoDescription"));
    }

    @Override
    protected ResolvedArticle newResolved(Article entity, ArticleI18n i18nOrNull, String language,
                                          String categorySlug, String categoryName) {
        return new ResolvedArticle(entity, i18nOrNull, language, categorySlug, categoryName);
    }

    /** 展示结果:文章 + 命中语言 + i18n(可能为 null) + 分类 slug/name(所属 NEWS 分类,可能为 null)。 */
    public record ResolvedArticle(Article article, ArticleI18n i18n, String language,
                                  String categorySlug, String categoryName)
            implements ResolvedContent<ArticleI18n> {
    }
}
