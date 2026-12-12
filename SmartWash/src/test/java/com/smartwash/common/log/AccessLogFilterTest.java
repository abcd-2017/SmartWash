package com.smartwash.common.log;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartwash.common.client.ClientContext;
import com.smartwash.common.client.ClientContextHolder;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AccessLogFilter} 归因日志单测：验证访问日志行带端别，且端别/渠道/版本/网络随 MDC 输出。
 *
 * <p>用 logback {@link ListAppender} 捕获真实日志事件（含 MDC），不依赖文件系统，
 * 与 logback pattern 的字段口径一一对应。
 */
@DisplayName("AccessLogFilter 归因日志")
class AccessLogFilterTest {

    private AccessLogFilter filter;
    private ListAppender<ILoggingEvent> appender;
    private Logger filterLogger;

    @BeforeEach
    void setUp() {
        filter = new AccessLogFilter(new RequestLogProperties());
        filterLogger = (Logger) LoggerFactory.getLogger(AccessLogFilter.class);
        appender = new ListAppender<>();
        appender.start();
        filterLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        filterLogger.detachAppender(appender);
        ClientContextHolder.clear();
        MDC.clear();
    }

    @Test
    @DisplayName("访问日志行含端别，归因四元组随 MDC 输出")
    void doFilter_logsClientTypeAndMdcAttribution() throws Exception {
        ClientContextHolder.set(ClientContext.fromHeaders("android", "lite", "1.2.3", "wifi", "ua"));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/web/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            // 链路内不做事，仅验证过滤器 finally 打日志
        };

        filter.doFilter(request, response, chain);

        List<ILoggingEvent> events = appender.list;
        assertEquals(1, events.size(), "每次请求恰好一条访问日志");
        ILoggingEvent event = events.get(0);
        assertTrue(event.getFormattedMessage().contains("端别=public"), "未认证请求端别应为 public");
        assertEquals("android", event.getMDCPropertyMap().get("client_platform"));
        assertEquals("lite", event.getMDCPropertyMap().get("client_app_channel"));
        assertEquals("1.2.3", event.getMDCPropertyMap().get("client_app_version"));
        assertEquals("wifi", event.getMDCPropertyMap().get("client_network_type"));
    }
}
