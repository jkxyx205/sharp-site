package com.rick.site.theme.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rick.common.http.exception.BizException;
import com.rick.site.tenant.entity.Tenant;
import com.rick.site.theme.model.ThemeManifest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 主题清单解析器(REQUIREMENTS.md §26.1)。
 *
 * <p>按 {@link ThemeResolver} 解析 {@code themeId},从 classpath
 * {@code templates/themes/{themeId}/meta/theme.json} 加载 {@link ThemeManifest},按主题缓存。
 *
 * <p>语种与默认语种一律取自主题,与租户无关;租户选定 {@code theme_id} 即等于选定语种集合。
 *
 * @author Rick.Xu
 */
@Component
public class ThemeManifestResolver {

    private static final Logger log = LoggerFactory.getLogger(ThemeManifestResolver.class);

    private final ThemeResolver themeResolver;
    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;
    private final ConcurrentMap<String, ThemeManifest> cache = new ConcurrentHashMap<>();

    public ThemeManifestResolver(ThemeResolver themeResolver, ObjectMapper objectMapper,
                                ResourceLoader resourceLoader) {
        this.themeResolver = themeResolver;
        this.objectMapper = objectMapper;
        this.resourceLoader = resourceLoader;
    }

    /** 解析租户当前主题的清单。 */
    public ThemeManifest resolve(Tenant tenant) {
        String themeId = themeResolver.resolveTheme(tenant);
        return resolveByThemeId(themeId);
    }

    /** 按主题 ID 取清单(缓存)。 */
    public ThemeManifest resolveByThemeId(String themeId) {
        return cache.computeIfAbsent(themeId, this::load);
    }

    /** 租户主题的默认语种(取代 {@code tenant.defaultLanguage})。 */
    public String defaultLocale(Tenant tenant) {
        return resolve(tenant).defaultLocale();
    }

    /**
     * 拼接租户主题模板视图名 {@code themes/{themeId}/{page}}(无 {@code .html} 后缀)。
     *
     * <p>供前台动态 Controller、{@code PreviewController}、{@link
     * com.rick.site.publish.service.StaticSiteGenerator} 共用,使首页/列表/详情等
     * 动态页与静态页({@link ThemePage#template()})一样遵从租户 {@code themeId},
     * 不再硬编码 {@code themes/modern/...}。
     */
    public String template(Tenant tenant, String page) {
        return "themes/" + themeResolver.resolveTheme(tenant) + "/" + page;
    }

    /** 租户主题的启用语种列表(取代平台固定列表,供后台/语言切换遍历)。 */
    public List<String> locales(Tenant tenant) {
        return resolve(tenant).locales();
    }

    /**
     * 主题是否存在指定 page 模板(类路径 {@code templates/themes/{themeId}/{page}.html})。
     *
     * <p>供前台 {@code /products/{slug}} 等动态路由优先渲染主题内的静态详情页
     * {@code product-{slug}}(硬编码内容,不走 DB);不存在则回退既有 DB 渲染。
     * 调用方需自行校验 slug 字符集,避免拼出越界路径。
     */
    public boolean templateExists(Tenant tenant, String page) {
        String themeId = themeResolver.resolveTheme(tenant);
        return resourceLoader.getResource(
                "classpath:templates/themes/" + themeId + "/" + page + ".html").exists();
    }

    /**
     * 扫描 classpath 下所有主题目录名(拥有 {@code meta/theme.json} 的目录),
     * 供后台「网站设置」主题下拉选择。按字母序返回;扫描失败返回空列表(不阻断渲染)。
     *
     * <p>用 classpath 通配符匹配每个主题清单文件 {@code themes/{themeId}/meta/theme.json},
     * 再取 {@code themes/} 与 {@code /meta/theme.json} 之间的段作为 themeId——
     * 既兼容文件系统与 jar,又能过滤掉无清单的残缺目录。
     */
    public List<String> listThemeIds() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver(resourceLoader)
                    .getResources("classpath*:templates/themes/*/meta/theme.json");
            String prefix = "templates/themes/";
            String suffix = "/meta/theme.json";
            List<String> ids = new ArrayList<>();
            for (Resource res : resources) {
                String path = res.getURL().toString();
                int start = path.indexOf(prefix);
                int end = path.indexOf(suffix, start);
                if (start < 0 || end < 0) {
                    continue;
                }
                ids.add(path.substring(start + prefix.length(), end));
            }
            Collections.sort(ids);
            return ids;
        } catch (IOException e) {
            log.warn("扫描主题目录失败", e);
            return List.of();
        }
    }

    private ThemeManifest load(String themeId) {
        Resource res = resourceLoader.getResource(
                "classpath:templates/themes/" + themeId + "/meta/theme.json");
        if (!res.exists()) {
            throw new BizException("主题清单缺失: themes/" + themeId + "/meta/theme.json");
        }
        try (InputStream in = res.getInputStream()) {
            return objectMapper.readValue(in, ThemeManifest.class);
        } catch (IOException e) {
            log.error("主题清单解析失败: themes/{}/meta/theme.json", themeId, e);
            throw new BizException("主题清单解析失败: themes/" + themeId + "/meta/theme.json");
        }
    }
}
