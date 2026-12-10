package com.rick.site.catalog.service;

/**
 * 分类展示视图(slug + 已解析 i18n 名称),用于产品/新闻/视频页按分类遍历分组。
 *
 * <p>模板经 {@code cat.slug} / {@code cat.name} 访问;三类内容服务共用同一类型
 * (原为各 Service 内重复定义的同构 record,现收敛于此)。
 *
 * @author Rick.Xu
 */
public record CategoryView(String slug, String name) {
}
