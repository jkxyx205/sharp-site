package com.rick.site.video.service;

import com.rick.site.catalog.service.CategoryService;
import com.rick.site.common.model.ResolvedContent;
import com.rick.site.common.service.I18nContentService;
import com.rick.site.i18n.service.I18nService;
import com.rick.site.page.service.HtmlSanitizer;
import com.rick.site.translate.TranslationService;
import com.rick.site.video.dao.VideoDAO;
import com.rick.site.video.dao.VideoI18nDAO;
import com.rick.site.video.entity.Video;
import com.rick.site.video.entity.VideoI18n;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 视频服务(后台 CRUD + 多语言 i18n;与 {@link com.rick.site.product.service.ProductService}
 * 同构,无规格 JSON 处理)。
 *
 * <p>租户隔离、slug 幂等 upsert、(video_id, language) 幂等 upsert i18n、富文本清洗、
 * 翻译同步与展示解析(i18n 回退 + 分类信息)的公共逻辑见 {@link I18nContentService};
 * 本类仅提供视频差异:列表排序与翻译字段集。
 *
 * @author Rick.Xu
 */
@Service
@Validated
public class VideoService extends
        I18nContentService<VideoDAO, Video, VideoI18nDAO, VideoI18n, VideoService.ResolvedVideo> {

    public VideoService(VideoDAO baseDAO, VideoI18nDAO i18nDAO, HtmlSanitizer sanitizer,
                        I18nService i18nService, CategoryService categoryService,
                        TranslationService translationService) {
        super(baseDAO, i18nDAO, translationService, sanitizer, i18nService, categoryService);
    }

    public List<Video> listByTenant() {
        // tenant_id 由 SiteDatabaseConfig 统一追加;此处仅保留排序占位
        return baseDAO.select("1=1 ORDER BY sort, id", Map.of());
    }

    public List<Video> listEnabled() {
        return baseDAO.select("status = 1 ORDER BY sort, id", Map.of());
    }

    /** 后台按分类筛选(租户隔离由 SiteDatabaseConfig 统一追加)。 */
    public List<Video> listByCategory(Long categoryId) {
        return baseDAO.select("category_id = :categoryId ORDER BY sort, id",
                Map.of("categoryId", categoryId));
    }

    /** 幂等 upsert:按 slug 命中则更新,否则新增(公共流程见基类)。 */
    @Transactional(rollbackFor = Exception.class)
    public Video saveVideo(Video video) {
        return upsertBySlug(video);
    }

    // ---- 基类钩子 ----

    @Override
    protected String entityLabel() {
        return "视频";
    }

    @Override
    protected String ownerFkColumn() {
        return "video_id";
    }

    @Override
    protected String categoryType() {
        return "VIDEO";
    }

    @Override
    protected VideoI18n newI18nRow() {
        return new VideoI18n();
    }

    @Override
    protected void assignOwner(VideoI18n row, Long videoId) {
        row.setVideoId(videoId);
    }

    @Override
    protected List<Video> listVisible() {
        return listEnabled();
    }

    @Override
    protected Map<String, String> translationFields(VideoI18n source) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("name", source.getName());
        fields.put("subtitle", source.getSubtitle());
        fields.put("description", source.getDescription());
        fields.put("content", source.getContent());
        fields.put("seoTitle", source.getSeoTitle());
        fields.put("seoDescription", source.getSeoDescription());
        return fields;
    }

    @Override
    protected void applyTranslation(VideoI18n target, String language, Map<String, String> t) {
        target.setLanguage(language);
        target.setName(t.get("name"));
        target.setSubtitle(t.get("subtitle"));
        target.setDescription(t.get("description"));
        target.setContent(t.get("content"));
        target.setSeoTitle(t.get("seoTitle"));
        target.setSeoDescription(t.get("seoDescription"));
    }

    @Override
    protected ResolvedVideo newResolved(Video entity, VideoI18n i18nOrNull, String language,
                                        String categorySlug, String categoryName) {
        return new ResolvedVideo(entity, i18nOrNull, language, categorySlug, categoryName);
    }

    /** 已解析视频(Video + 命中语种 i18n + 分类展示信息),供 {@link com.rick.site.video.dto.VideoView#from} 构建。 */
    public record ResolvedVideo(Video video, VideoI18n i18n, String language,
                                String categorySlug, String categoryName)
            implements ResolvedContent<VideoI18n> {
    }
}
