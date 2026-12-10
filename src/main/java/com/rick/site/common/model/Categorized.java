package com.rick.site.common.model;

/**
 * 归属某分类(category_id)的实体。
 *
 * <p>Product / Article / Video 均带 categoryId;Lombok {@code @Getter} 生成的
 * {@code getCategoryId()} 即满足本接口。供 {@code I18nContentService}
 * 解析分类展示信息(categorySlug/categoryName)使用。
 *
 * @author Rick.Xu
 */
public interface Categorized {

    Long getCategoryId();
}
