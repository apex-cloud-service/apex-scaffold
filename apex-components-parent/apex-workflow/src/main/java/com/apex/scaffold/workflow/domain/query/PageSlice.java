package com.apex.scaffold.workflow.domain.query;

import java.util.List;

/**
 * 工作流只读查询的分页切片。
 *
 * <p>领域查询端口使用该载体返回当前页记录与总数，
 * 避免领域层依赖 MyBatis-Plus 的分页对象。</p>
 *
 * @param <T> 记录类型
 * @param records 当前页记录
 * @param total 满足条件的记录总数
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public record PageSlice<T>(List<T> records, long total) {

    /**
     * 规范化分页记录，避免下游处理 {@code null} 集合。
     *
     * @param records 当前页记录
     * @param total 满足条件的记录总数
     */
    public PageSlice {
        records = records == null ? List.of() : List.copyOf(records);
    }
}
