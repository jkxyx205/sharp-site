package com.rick.site.common.model;

/**
 * 具有 slug(URL 标识)的实体。
 *
 * <p>Product / Article / Video / Category 均按 slug 定位内容;Lombok {@code @Getter}
 * 生成的 {@code getSlug()} 即满足本接口,实体无需新增代码。
 * 供 {@code I18nEntityService} 按 slug 幂等 upsert 与展示解析使用。
 *
 * @author Rick.Xu
 */
public interface Slugged {

    String getSlug();
}
