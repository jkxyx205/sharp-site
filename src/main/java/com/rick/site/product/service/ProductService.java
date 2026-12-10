package com.rick.site.product.service;

import com.rick.site.catalog.service.CategoryService;
import com.rick.site.common.model.ResolvedContent;
import com.rick.site.common.service.I18nContentService;
import com.rick.site.i18n.service.I18nService;
import com.rick.site.page.service.HtmlSanitizer;
import com.rick.site.product.dao.ProductDAO;
import com.rick.site.product.dao.ProductI18nDAO;
import com.rick.site.product.entity.Product;
import com.rick.site.product.entity.ProductI18n;
import com.rick.site.translate.TranslationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 产品服务(TASK-0602 / 0603 / 0605)。
 *
 * <p>租户隔离、slug 幂等 upsert、(product_id, language) 幂等 upsert i18n、富文本清洗、
 * 翻译同步与展示解析(i18n 回退 + 分类信息)的公共逻辑见 {@link I18nContentService};
 * 本类仅提供产品差异:列表排序、翻译字段集与 {@code specificationJson} 空值兜底 "{}"。
 *
 * @author Rick.Xu
 */
@Service
@Validated
public class ProductService extends
        I18nContentService<ProductDAO, Product, ProductI18nDAO, ProductI18n, ProductService.ResolvedProduct> {

    public ProductService(ProductDAO baseDAO, ProductI18nDAO i18nDAO,
                          HtmlSanitizer sanitizer, I18nService i18nService,
                          CategoryService categoryService, TranslationService translationService) {
        super(baseDAO, i18nDAO, translationService, sanitizer, i18nService, categoryService);
    }

    public List<Product> listByTenant() {
        // tenant_id 由 SiteDatabaseConfig 统一追加;此处仅保留排序占位
        return baseDAO.select("1=1 ORDER BY sort, id", Map.of());
    }

    public List<Product> listEnabled() {
        return baseDAO.select("status = 1 ORDER BY sort, id", Map.of());
    }

    /** 后台按分类筛选(租户隔离由 SiteDatabaseConfig 统一追加)。 */
    public List<Product> listByCategory(Long categoryId) {
        return baseDAO.select("category_id = :categoryId ORDER BY sort, id",
                Map.of("categoryId", categoryId));
    }

    /** 幂等 upsert:按 slug 命中则更新,否则新增(公共流程见基类)。 */
    @Transactional(rollbackFor = Exception.class)
    public Product saveProduct(Product product) {
        return upsertBySlug(product);
    }

    /** 产品 i18n 特有兜底:specificationJson 空白时置合法空对象 "{}"。 */
    @Override
    protected void beforeI18nSave(ProductI18n row) {
        String spec = row.getSpecificationJson();
        row.setSpecificationJson((spec == null || spec.isBlank()) ? "{}" : spec);
    }

    // ---- 基类钩子 ----

    @Override
    protected String entityLabel() {
        return "产品";
    }

    @Override
    protected String ownerFkColumn() {
        return "product_id";
    }

    @Override
    protected String categoryType() {
        return "PRODUCT";
    }

    @Override
    protected ProductI18n newI18nRow() {
        return new ProductI18n();
    }

    @Override
    protected void assignOwner(ProductI18n row, Long productId) {
        row.setProductId(productId);
    }

    @Override
    protected List<Product> listVisible() {
        return listEnabled();
    }

    @Override
    protected Map<String, String> translationFields(ProductI18n source) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("name", source.getName());
        fields.put("subtitle", source.getSubtitle());
        fields.put("description", source.getDescription());
        fields.put("content", source.getContent());
        fields.put("specificationJson", source.getSpecificationJson());
        fields.put("seoTitle", source.getSeoTitle());
        fields.put("seoDescription", source.getSeoDescription());
        return fields;
    }

    @Override
    protected void applyTranslation(ProductI18n target, String language, Map<String, String> t) {
        target.setLanguage(language);
        target.setName(t.get("name"));
        target.setSubtitle(t.get("subtitle"));
        target.setDescription(t.get("description"));
        target.setContent(t.get("content"));
        target.setSpecificationJson(t.get("specificationJson"));
        target.setSeoTitle(t.get("seoTitle"));
        target.setSeoDescription(t.get("seoDescription"));
    }

    @Override
    protected ResolvedProduct newResolved(Product entity, ProductI18n i18nOrNull, String language,
                                          String categorySlug, String categoryName) {
        return new ResolvedProduct(entity, i18nOrNull, language, categorySlug, categoryName);
    }

    /** 展示结果:产品 + 命中语言 + i18n(可能为 null) + 分类 slug/name(所属 PRODUCT 分类,可能为 null)。 */
    public record ResolvedProduct(Product product, ProductI18n i18n, String language,
                                  String categorySlug, String categoryName)
            implements ResolvedContent<ProductI18n> {
    }
}
