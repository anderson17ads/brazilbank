package br.com.anderson17ads.brazilbank.adapters.inbound.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    private final Logger logger = (Logger) LoggerFactory.getLogger(RequestIdFilter.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        logs.start();
        logger.addAppender(logs);
        request = new MockHttpServletRequest("GET", "/accounts");
        request.setQueryString("page=0");
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(logs);
    }

    @Test
    void shouldCreateAnIdAndReturnItInTheResponseWhenCallerSendsNone() throws Exception {
        // when
        filter.doFilter(request, response, (req, res) -> { });

        // then
        String requestId = response.getHeader(RequestIdFilter.HEADER);
        assertThat(UUID.fromString(requestId)).isNotNull();
    }

    @Test
    void shouldKeepTheIdSentByTheCaller() throws Exception {
        // given
        request.addHeader(RequestIdFilter.HEADER, "gateway-123.abc_DEF");

        // when
        filter.doFilter(request, response, (req, res) -> { });

        // then
        assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("gateway-123.abc_DEF");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "forged\nERROR fake log line", "with spaces", "{\"json\":1}"})
    void shouldReplaceAnIdThatCouldForgeLogLines(String received) throws Exception {
        // given
        request.addHeader(RequestIdFilter.HEADER, received);

        // when
        filter.doFilter(request, response, (req, res) -> { });

        // then
        assertThat(response.getHeader(RequestIdFilter.HEADER)).isNotEqualTo(received);
        assertThat(UUID.fromString(response.getHeader(RequestIdFilter.HEADER))).isNotNull();
    }

    @Test
    void shouldReplaceAnIdThatIsTooLong() throws Exception {
        // given
        String tooLong = new String(new char[65]).replace('\0', 'a');
        request.addHeader(RequestIdFilter.HEADER, tooLong);

        // when
        filter.doFilter(request, response, (req, res) -> { });

        // then
        assertThat(response.getHeader(RequestIdFilter.HEADER)).isNotEqualTo(tooLong);
    }

    @Test
    void shouldMakeTheIdAvailableToEveryLogLineOfTheRequestAndRemoveItAfterwards() throws Exception {
        // given
        AtomicReference<String> duringRequest = new AtomicReference<>();
        FilterChain chain = (req, res) -> duringRequest.set(MDC.get(RequestIdFilter.MDC_KEY));

        // when
        filter.doFilter(request, response, chain);

        // then
        assertThat(duringRequest.get()).isEqualTo(response.getHeader(RequestIdFilter.HEADER));
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void shouldLogOneAccessLineWithoutTheQueryString() throws Exception {
        // given
        FilterChain chain = (req, res) -> ((MockHttpServletResponse) res).setStatus(404);

        // when
        filter.doFilter(request, response, chain);

        // then
        assertThat(logs.list).hasSize(1);
        ILoggingEvent line = logs.list.get(0);
        assertThat(line.getFormattedMessage())
                .startsWith("method=GET path=/accounts status=404 duration_ms=")
                .doesNotContain("page=0");
        assertThat(line.getMDCPropertyMap()).containsEntry(RequestIdFilter.MDC_KEY,
                response.getHeader(RequestIdFilter.HEADER));
    }

    @Test
    void shouldLogAndRemoveTheIdEvenWhenTheRequestFails() {
        // given
        FilterChain chain = (req, res) -> {
            throw new ServletException("boom");
        };

        // when / then
        assertThatThrownBy(() -> filter.doFilter(request, response, chain)).isInstanceOf(ServletException.class);
        assertThat(logs.list).hasSize(1);
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }
}
