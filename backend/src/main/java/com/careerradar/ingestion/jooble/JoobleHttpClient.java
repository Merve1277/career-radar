package com.careerradar.ingestion.jooble;

import java.io.IOException;
import java.net.URI;
import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Stream;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.AbstractBufferingClientHttpRequest;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

/** Dedicated Spring client. Only the final transport receives the credential-bearing URI. */
final class JoobleHttpClient {
    private static final URI PRODUCTION_ORIGIN = URI.create("https://tr.jooble.org");
    private static final String REDACTED_PATH = "/api/redacted";
    private static final int MAX_RESPONSE_BYTES = 1_048_576;

    private final URI origin;
    private final JdkClientHttpRequestFactory transport;
    private final Clock clock;
    private final Duration readTimeout;
    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    static JoobleHttpClient production(Clock clock) {
        return new JoobleHttpClient(PRODUCTION_ORIGIN, Duration.ofSeconds(5),
                Duration.ofSeconds(20), clock);
    }

    // Package-private so tests can use an isolated loopback server. Production has a fixed origin.
    JoobleHttpClient(URI origin, Duration connectTimeout, Duration readTimeout, Clock clock) {
        this.origin = origin;
        this.clock = clock;
        this.readTimeout = readTimeout;
        HttpClient client = HttpClient.newBuilder().connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        this.transport = new JdkClientHttpRequestFactory(client);
        this.transport.setReadTimeout(readTimeout);
        this.transport.enableCompression(false);
    }

    static void validateCredential(String key) {
        if (key == null || key.isBlank()) {
            throw new JoobleException(JoobleError.CREDENTIALS_MISSING);
        }
        if (!key.matches("[A-Za-z0-9._~-]{1,256}") || key.equals(".") || key.equals("..")) {
            throw new JoobleException(JoobleError.CREDENTIALS_INVALID);
        }
        boolean unsafeLogging = Stream.of("jdk.httpclient.HttpClient.log", "jdk.internal.httpclient.debug",
                        "jdk.internal.httpclient.hpack.debug", "javax.net.debug")
                .map(System::getProperty)
                .anyMatch(value -> value != null && !value.isBlank() && !"false".equalsIgnoreCase(value));
        if (unsafeLogging) {
            throw new JoobleException(JoobleError.UNSAFE_HTTP_LOGGING);
        }
    }

    JoobleResponse search(JoobleRequest query, String key) {
        validateCredential(key);
        if (query.keywords().contains(key) || query.location().contains(key)) {
            throw new JoobleException(JoobleError.INVALID_QUERY);
        }
        URI safeUri = origin.resolve(REDACTED_PATH);
        RestClient client = RestClient.builder()
                .observationRegistry(ObservationRegistry.NOOP)
                .requestFactory((uri, method) -> {
                    if (!safeUri.equals(uri) || !HttpMethod.POST.equals(method)) {
                        throw new IOException("INVALID_REQUEST_TARGET");
                    }
                    return redactedRequest(safeUri, key);
                }).build();
        long started = System.nanoTime();
        try {
            return client.post().uri(safeUri).contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(mapper.writeValueAsBytes(query))
                    .exchangeForRequiredValue((request, response) -> decode(response, key, started));
        } catch (JoobleException controlled) {
            throw controlled;
        } catch (RuntimeException failure) {
            throw new JoobleException(isTimeout(failure) ? JoobleError.TIMEOUT : JoobleError.NETWORK_FAILURE);
        }
    }

    private AbstractBufferingClientHttpRequest redactedRequest(URI safeUri, String key) {
        return new AbstractBufferingClientHttpRequest() {
            @Override
            public URI getURI() {
                return safeUri;
            }

            @Override
            public HttpMethod getMethod() {
                return HttpMethod.POST;
            }

            @Override
            protected ClientHttpResponse executeInternal(HttpHeaders headers, byte[] body) throws IOException {
                validateCredential(key);
                try {
                    var actual = transport.createRequest(origin.resolve("/api/" + key), HttpMethod.POST);
                    actual.getHeaders().putAll(headers);
                    actual.getBody().write(body);
                    return actual.execute();
                } catch (IOException | RuntimeException failure) {
                    // Do not pass the transport exception or its cause to Spring or logs.
                    if (isTimeout(failure)) {
                        throw new SocketTimeoutException("JOOBLE_TIMEOUT");
                    }
                    throw new IOException("JOOBLE_TRANSPORT_FAILURE");
                }
            }
        };
    }

    private JoobleResponse decode(ClientHttpResponse response, String key, long started) throws IOException {
        int status = response.getStatusCode().value();
        if (status == 401 || status == 403) {
            throw new JoobleException(JoobleError.ACCESS_DENIED);
        }
        if (status == 429) {
            throw new JoobleException(JoobleError.RATE_LIMITED,
                    retryAt(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)));
        }
        if (status >= 500 && status <= 599) {
            throw new JoobleException(JoobleError.UPSTREAM_UNAVAILABLE);
        }
        if (status != 200) {
            throw new JoobleException(JoobleError.UPSTREAM_REJECTED);
        }
        try {
            MediaType contentType = response.getHeaders().getContentType();
            if (contentType == null || !MediaType.APPLICATION_JSON.isCompatibleWith(contentType)
                    || response.getHeaders().getContentLength() > MAX_RESPONSE_BYTES) {
                throw new JoobleException(JoobleError.INVALID_RESPONSE);
            }
            byte[] bytes = response.getBody().readNBytes(MAX_RESPONSE_BYTES + 1);
            if (readDeadlineElapsed(started)) {
                throw new JoobleException(JoobleError.TIMEOUT);
            }
            if (bytes.length > MAX_RESPONSE_BYTES || new String(bytes, StandardCharsets.UTF_8).contains(key)) {
                throw new JoobleException(JoobleError.INVALID_RESPONSE);
            }
            JoobleResponse decoded = mapper.readValue(bytes, JoobleResponse.class);
            if (decoded == null || decoded.jobs() == null || decoded.jobs().stream()
                    .anyMatch(job -> job == null || containsKey(job, key))) {
                throw new JoobleException(JoobleError.INVALID_RESPONSE);
            }
            return decoded;
        } catch (JoobleException controlled) {
            throw controlled;
        } catch (RuntimeException malformed) {
            throw new JoobleException(JoobleError.INVALID_RESPONSE);
        } catch (IOException failure) {
            throw new JoobleException(isTimeout(failure) || readDeadlineElapsed(started)
                    ? JoobleError.TIMEOUT : JoobleError.NETWORK_FAILURE);
        }
    }

    private boolean readDeadlineElapsed(long started) {
        return System.nanoTime() - started >= readTimeout.toNanos();
    }

    private boolean containsKey(JoobleJobDto job, String key) {
        return Stream.of(job.title(), job.company(), job.location(), job.link(), job.source(),
                        job.type(), job.salary(), job.snippet(), job.updated())
                .anyMatch(value -> value != null && value.contains(key));
    }

    private Instant retryAt(String retryAfter) {
        Instant now = clock.instant();
        Instant reset = now.atOffset(ZoneOffset.UTC).toLocalDate().plusDays(1)
                .atStartOfDay().toInstant(ZoneOffset.UTC);
        if (retryAfter == null || retryAfter.isBlank()) {
            return reset;
        }
        try {
            Instant instructed = retryAfter.matches("[0-9]+")
                    ? now.plusSeconds(Long.parseLong(retryAfter))
                    : ZonedDateTime.parse(retryAfter, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            return instructed.isAfter(reset) ? instructed : reset;
        } catch (RuntimeException invalidHeader) {
            return reset;
        }
    }

    private boolean isTimeout(Throwable failure) {
        for (int depth = 0; failure != null && depth < 10; depth++, failure = failure.getCause()) {
            if (failure instanceof HttpTimeoutException || failure instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
