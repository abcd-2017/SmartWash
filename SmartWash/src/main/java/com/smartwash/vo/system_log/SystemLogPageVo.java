package com.smartwash.vo.system_log;

import lombok.Data;

import java.util.List;

/**
 * 运行日志查询结果。
 */
@Data
public class SystemLogPageVo {

    /** 实际读取的文件名清单（历史按天可能多个分片），无文件时为空串 */
    private String file;

    /** 查询日期（yyyy-MM-dd） */
    private String date;

    /** 匹配过滤条件的总条数（受单次扫描上限约束，超限时为下限值） */
    private long matched;

    /** 实际扫描行数 */
    private long scanned;

    /** 结果是否被截断（扫描超限，或匹配数超过 tail 只保留最后 tail 条） */
    private boolean truncated;

    /** 日志记录（时间升序，最多 tail 条） */
    private List<SystemLogVo> records;
}
