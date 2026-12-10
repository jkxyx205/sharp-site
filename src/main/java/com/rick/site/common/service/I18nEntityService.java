package com.rick.site.common.service;

import com.rick.common.http.exception.BizException;
import com.rick.db.plugin.BaseServiceImpl;
import com.rick.db.repository.EntityDAO;
import com.rick.db.repository.model.BaseEntity;
import com.rick.site.common.model.I18nRow;
import com.rick.site.common.model.Slugged;
import com.rick.site.common.model.TenantBaseEntity;
import com.rick.site.common.util.Queries;
import com.rick.site.tenant.context.TenantContext;
import com.rick.site.translate.TranslationService;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 「实体 + i18n 行」类服务的公共基类(Template Method)。
 *
 * <p>Product / Article / Video / Category 四套服务的同构逻辑收敛于此:
 * <ul>
 *   <li>按 slug 幂等 upsert 主实体(tenant_id 取自 {@link TenantContext},不信任前端);</li>
 *   <li>按 (owner_fk, language) 幂等 upsert i18n 行;</li>
 *   <li>覆盖式翻译同步 {@link #syncToLanguages}(逐语种调 {@link TranslationService} 后走 saveI18n);</li>
 *   <li>逻辑删除前校验归属(selectById 已按租户隔离,跨租户查不到);</li>
 *   <li>language→row 映射 {@link #loadI18nMap}。</li>
 * </ul>
 *
 * <p>子类通过钩子提供差异:实体称谓({@link #entityLabel})、i18n 外键列
 * ({@link #ownerFkColumn})、行构造与归属赋值({@link #newI18nRow} / {@link #assignOwner})、
 * 翻译字段映射({@link #translationFields} / {@link #applyTranslation});
 * upsert 查重默认按 slug({@link #findForUpsert},Category 覆写为 (type, slug)),
 * 保存前回调({@link #beforeI18nSave},Product 用于 specificationJson 兜底)。
 *
 * <p>事务语义与原各服务一致:{@code saveI18n}/{@code syncToLanguages}/{@code delete}
 * 为外部入口,在本类标注 {@code @Transactional};子类对外暴露的保存入口
 * (如 {@code saveProduct})自带 {@code @Transactional} 并委托 {@link #upsertBySlug}。
 *
 * @param <D> 主实体 DAO
 * @param <E> 主实体(租户隔离 + slug)
 * @param <J> i18n 行 DAO
 * @param <I> i18n 行实体
 * @author Rick.Xu
 */
public abstract class I18nEntityService<
        D extends EntityDAO<E, Long>,
        E extends TenantBaseEntity<Long> & Slugged,
        J extends EntityDAO<I, Long>,
        I extends BaseEntity<Long> & I18nRow>
        extends BaseServiceImpl<D, E, Long> {

    protected final J i18nDAO;
    protected final TranslationService translationService;

    protected I18nEntityService(D baseDAO, J i18nDAO, TranslationService translationService) {
        super(baseDAO);
        this.i18nDAO = i18nDAO;
        this.translationService = translationService;
    }

    // ---- 子类差异钩子 ----

    /** 实体中文称谓,用于「XX不存在」异常文案(如 产品/新闻/视频/分类)。 */
    protected abstract String entityLabel();

    /** i18n 表指向主实体的外键列名(如 product_id);子类常量,无注入风险。 */
    protected abstract String ownerFkColumn();

    /** 构造一个空 i18n 行(翻译同步写入目标语种时使用)。 */
    protected abstract I newI18nRow();

    /** 把 i18n 行挂到主实体(如 {@code row.setProductId(ownerId)})。 */
    protected abstract void assignOwner(I row, Long ownerId);

    /** 源语种 i18n 行中待翻译的字段(字段名→原文),顺序即送译顺序。 */
    protected abstract Map<String, String> translationFields(I source);

    /** 把译文写回目标行(含 language);字段集与 {@link #translationFields} 对应。 */
    protected abstract void applyTranslation(I target, String language, Map<String, String> translated);

    /** upsert 查重:默认租户内按 slug;Category 覆写为按 (type, slug)。 */
    protected Optional<E> findForUpsert(E entity) {
        return findBySlug(entity.getSlug());
    }

    /** i18n 行入库前回调(在富文本清洗之后);默认无操作。 */
    protected void beforeI18nSave(I row) {
    }

    // ---- 公共实现 ----

    /** 租户内按 slug 查主实体(slug 唯一的内容适用;Category 的 slug 需带 type,勿直接用)。 */
    public Optional<E> findBySlug(String slug) {
        return Queries.firstOrEmpty(baseDAO.select("slug = :slug", Map.of("slug", slug)));
    }

    /**
     * 幂等 upsert 主实体:tenant_id 取上下文(不信任前端),按 {@link #findForUpsert}
     * 命中则更新,否则新增。事务由子类的对外保存入口(如 saveProduct)标注。
     */
    protected E upsertBySlug(E entity) {
        entity.setTenantId(TenantContext.requireTenantId());
        findForUpsert(entity).ifPresent(existing -> entity.setId(existing.getId()));
        return baseDAO.insertOrUpdate(entity);
    }

    /** 幂等 upsert i18n 行:校验归属 → 挂外键 → 富文本清洗(子类覆写)→ 回调 → 按语种命中更新。 */
    @Transactional(rollbackFor = Exception.class)
    public I saveI18n(Long ownerId, I i18n) {
        requireOwned(ownerId);
        assignOwner(i18n, ownerId);
        sanitizeI18n(i18n);
        beforeI18nSave(i18n);
        findByLanguage(ownerId, i18n.getLanguage()).ifPresent(existing -> i18n.setId(existing.getId()));
        return i18nDAO.insertOrUpdate(i18n);
    }

    /** i18n 行入库前清洗;默认无操作,内容型服务(I18nContentService)覆写为 HtmlSanitizer 清洗。 */
    protected void sanitizeI18n(I row) {
    }

    /**
     * 把 {@code source} 语种文案翻译并覆盖写入 {@code targetLangs} 各语种的 i18n 行(覆盖式同步)。
     *
     * <p>逐语种调用 {@link TranslationService#translate},再用 {@link #saveI18n} 写入
     * (复用幂等 upsert 与清洗)。某目标语种翻译失败即抛出;源语种行在请求线程已独立提交,不受影响。
     *
     * @param ownerId     已保存的主实体主键
     * @param source      刚保存的源语种 i18n(取 language 与文案字段)
     * @param targetLangs 需同步的目标语种列表(不含源语种)
     */
    @Transactional(rollbackFor = Exception.class)
    public void syncToLanguages(Long ownerId, I source, List<String> targetLangs) {
        String sourceLang = source.getLanguage();
        Map<String, String> sourceFields = translationFields(source);
        for (String lang : targetLangs) {
            Map<String, String> translated = translationService.translate(sourceFields, sourceLang, lang);
            I row = newI18nRow();
            applyTranslation(row, lang, translated);
            saveI18n(ownerId, row);
        }
    }

    /** 逻辑删除:校验归属(跨租户查不到)后置 is_deleted。 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireOwned(id);
        baseDAO.deleteById(id);
    }

    /** 某主实体的全部语种 i18n(language → row),用于后台表单按语种取值与展示解析。 */
    public Map<String, I> loadI18nMap(Long ownerId) {
        Map<String, I> map = new LinkedHashMap<>();
        for (I row : i18nDAO.select(ownerFkColumn() + " = :ownerId", Map.of("ownerId", ownerId))) {
            map.put(row.getLanguage(), row);
        }
        return map;
    }

    /** 按 (主实体, 语种) 查 i18n 行。 */
    public Optional<I> findByLanguage(Long ownerId, String language) {
        return Queries.firstOrEmpty(i18nDAO.select(
                ownerFkColumn() + " = :ownerId AND language = :language",
                Map.of("ownerId", ownerId, "language", language)));
    }

    /** 加载主实体;selectById 已按 TenantContext 隔离(跨租户查不到),无需再手动比对 tenantId。 */
    protected E requireOwned(Long id) {
        return baseDAO.selectById(id)
                .orElseThrow(() -> new BizException(entityLabel() + "不存在: id=" + id));
    }
}
