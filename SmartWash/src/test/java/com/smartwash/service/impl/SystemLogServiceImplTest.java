package com.smartwash.service.impl;

import com.smartwash.from.system_log.SystemLogQueryFrom;
import com.smartwash.vo.system_log.SystemLogPageVo;
import com.smartwash.vo.system_log.SystemLogVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SystemLogServiceImpl} 运行日志查询单测。
 *
 * <p>覆盖：日志行解析（含归因四元组）、级别/平台/渠道/关键字过滤、tail 截断、
 * 异常栈续行归并、历史分片文件读取、未来日期/无文件兜底、空归因字段。
 */
@DisplayName("SystemLogServiceImpl 运行日志查询")
class SystemLogServiceImplTest {

    @TempDir
    Path tempDir;

    private SystemLogServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SystemLogServiceImpl();
        ReflectionTestUtils.setField(service, "logDir", tempDir.toString());
    }

    private SystemLogQueryFrom query(String date) {
        SystemLogQueryFrom from = new SystemLogQueryFrom();
        from.setDate(date);
        from.setTail(100);
        return from;
    }

    private void writeTodayLog(String content) throws Exception {
        Files.writeString(tempDir.resolve("smartwash.log"), content, StandardCharsets.UTF_8);
    }

    private static final String SAMPLE =
            "2026-12-13 00:04:58.246 [main] [] [///] INFO  c.s.s.impl.MinioStorageServiceImpl - 桶策略已收窄\n"
            + "2026-12-13 00:04:58.247 [http-nio-8080-exec-1] [abc123def] [android/lite/1.2.3/wifi] "
            + "INFO  c.s.c.log.AccessLogFilter - 访问请求: GET /web/orders status=200 耗时=12ms userId=1 端别=user\n"
            + "2026-12-13 00:04:58.248 [http-nio-8080-exec-1] [abc123def] [android/lite/1.2.3/wifi] "
            + "ERROR c.s.s.impl.OrderServiceImpl - 订单创建失败\n"
            + "java.lang.IllegalStateException: 余额不足\n"
            + "    at com.smartwash.service.impl.OrderServiceImpl.create(OrderServiceImpl.java:88)\n"
            + "2026-12-13 00:04:58.249 [http-nio-8080-exec-2] [xyz789] [harmonyos/unknown/1.0.0/cellular] "
            + "WARN  c.s.c.log.AccessLogFilter - 访问请求: POST /auth/user/login status=200 耗时=8ms userId=anonymous 端别=public\n";

    @Test
    @DisplayName("无过滤：解析全部日志行，异常栈续行归并到消息体")
    void query_noFilter_parsesAllLinesAndAppendsStack() throws Exception {
        writeTodayLog(SAMPLE);

        SystemLogPageVo result = service.query(query(LocalDate.now().toString()));

        assertEquals(4, result.getRecords().size());
        assertEquals(4, result.getMatched());
        assertFalse(result.isTruncated());
        SystemLogVo error = result.getRecords().get(2);
        assertEquals("ERROR", error.getLevel());
        assertEquals("abc123def", error.getRequestId());
        assertEquals("android", error.getPlatform());
        assertEquals("lite", error.getAppChannel());
        assertEquals("1.2.3", error.getAppVersion());
        assertEquals("wifi", error.getNetworkType());
        assertTrue(error.getMessage().contains("订单创建失败"));
        assertTrue(error.getMessage().contains("java.lang.IllegalStateException: 余额不足"));
        assertTrue(error.getMessage().contains("OrderServiceImpl.create"));
    }

    @Test
    @DisplayName("空归因字段 [///] 解析为空串而非 null")
    void query_emptyAttributes_resolvesToEmptyStrings() throws Exception {
        writeTodayLog(SAMPLE);

        SystemLogVo first = service.query(query(LocalDate.now().toString())).getRecords().get(0);

        assertEquals("", first.getPlatform());
        assertEquals("", first.getAppChannel());
        assertEquals("", first.getAppVersion());
        assertEquals("", first.getNetworkType());
    }

    @Test
    @DisplayName("按级别/平台/渠道/关键字过滤")
    void query_withFilters_returnsOnlyMatched() throws Exception {
        writeTodayLog(SAMPLE);

        SystemLogQueryFrom levelQuery = query(LocalDate.now().toString());
        levelQuery.setLevel("error");
        assertEquals(1, service.query(levelQuery).getRecords().size());

        SystemLogQueryFrom platformQuery = query(LocalDate.now().toString());
        platformQuery.setPlatform("harmonyos");
        SystemLogPageVo platformResult = service.query(platformQuery);
        assertEquals(1, platformResult.getRecords().size());
        assertEquals("cellular", platformResult.getRecords().get(0).getNetworkType());

        SystemLogQueryFrom keywordQuery = query(LocalDate.now().toString());
        keywordQuery.setChannel("lite");
        keywordQuery.setKeyword("订单");
        SystemLogPageVo keywordResult = service.query(keywordQuery);
        assertEquals(1, keywordResult.getRecords().size());
        assertEquals("ERROR", keywordResult.getRecords().get(0).getLevel());
    }

    @Test
    @DisplayName("tail 截断：只保留最后 N 条，并标记 truncated")
    void query_tailLimit_keepsLastN() throws Exception {
        writeTodayLog(SAMPLE);

        SystemLogQueryFrom from = query(LocalDate.now().toString());
        from.setTail(2);
        SystemLogPageVo result = service.query(from);

        assertEquals(2, result.getRecords().size());
        assertEquals(4, result.getMatched());
        assertTrue(result.isTruncated());
        // 保留的是时间升序的最后两条
        assertEquals("WARN", result.getRecords().get(1).getLevel());
    }

    @Test
    @DisplayName("历史日期：读取 smartwash.yyyy-MM-dd.i.log 分片")
    void query_historicalDate_readsRolledFile() throws Exception {
        String date = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        Files.writeString(tempDir.resolve("smartwash." + date + ".0.log"),
                "2026-12-12 09:00:00.000 [main] [] [web/unknown/2.0.0/none] INFO  c.s.Hello - 历史日志\n",
                StandardCharsets.UTF_8);

        SystemLogPageVo result = service.query(query(date));

        assertEquals(1, result.getRecords().size());
        assertEquals("历史日志", result.getRecords().get(0).getMessage());
        assertTrue(result.getFile().contains("smartwash." + date + ".0.log"));
    }

    @Test
    @DisplayName("未来日期/无文件：返回空结果，不抛异常")
    void query_futureOrMissingFile_returnsEmpty() {
        SystemLogPageVo future = service.query(query(LocalDate.now().plusDays(1).toString()));
        assertTrue(future.getRecords().isEmpty());
        assertEquals(0, future.getMatched());

        SystemLogPageVo missing = service.query(query(LocalDate.now().toString()));
        assertTrue(missing.getRecords().isEmpty());
        assertEquals("", missing.getFile());
    }

    @Test
    @DisplayName("扫描行数上限：超限即停止并标记截断")
    void query_scanLimit_marksTruncated() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200_005; i++) {
            sb.append("2026-12-13 00:00:00.000 [main] [] [///] INFO  c.s.Hello - 行 ").append(i).append('\n');
        }
        writeTodayLog(sb.toString());

        SystemLogPageVo result = service.query(query(LocalDate.now().toString()));

        assertTrue(result.isTruncated());
        assertEquals(200_000, result.getScanned());
        assertEquals(100, result.getRecords().size());
    }
}
