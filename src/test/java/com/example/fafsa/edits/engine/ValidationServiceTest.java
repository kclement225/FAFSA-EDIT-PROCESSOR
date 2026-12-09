package com.example.fafsa.edits.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fafsa.edits.model.*;
import com.example.fafsa.edits.rules.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2025-06-01T00:00:00Z"), ZoneOffset.UTC);

    /** Fails when the state is "XX", otherwise passes. Enough to tell applications apart. */
    private static final EditRule STATE_RULE = new EditRule() {
        public String id() { return "T-1"; }
        public String name() { return "test"; }
        public Severity defaultSeverity() { return Severity.ERROR; }
        public RuleOutcome evaluate(Application a, RuleContext c) {
            return "XX".equals(a.stateOfResidence())
                    ? RuleOutcome.failed(new Violation("stateOfResidence", "bad", "fix"))
                    : RuleOutcome.passed();
        }
    };

    private final EditEngine engine = new EditEngine(List.of(STATE_RULE), new EditProperties(null), CLOCK);

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    private ValidationService service(int maxSize) {
        return new ValidationService(engine, new BatchProperties(maxSize), new ValidationMetrics(registry));
    }

    private static Application app(String state) {
        return new Application(null, null, null, null, null, null, state);
    }

    @Test
    void singleValidationDelegatesToEngine() {
        assertThat(service(10).validate(app("CA")).status()).isEqualTo(OverallStatus.VALID);
        assertThat(service(10).validate(app("XX")).status()).isEqualTo(OverallStatus.INVALID);
    }

    @Test
    void batchReturnsOneReportPerApplicationInInputOrder() {
        List<Application> apps = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            apps.add(app(i % 3 == 0 ? "XX" : "CA"));
        }
        BatchReport report = service(1000).validateBatch(apps);

        assertThat(report.total()).isEqualTo(500);
        assertThat(report.items()).hasSize(500);
        for (int i = 0; i < 500; i++) {
            assertThat(report.items().get(i).index()).isEqualTo(i);
            OverallStatus expected = i % 3 == 0 ? OverallStatus.INVALID : OverallStatus.VALID;
            assertThat(report.items().get(i).report().status()).isEqualTo(expected);
        }
    }

    @Test
    void batchCountsApplicationsByOverallStatus() {
        BatchReport report = service(10).validateBatch(List.of(app("CA"), app("XX"), app("XX")));
        assertThat(report.countsByStatus()).containsEntry(OverallStatus.VALID, 1L)
                .containsEntry(OverallStatus.INVALID, 2L)
                .containsEntry(OverallStatus.VALID_WITH_WARNINGS, 0L)
                .containsEntry(OverallStatus.INCOMPLETE, 0L);
    }

    @Test
    void batchAtExactlyTheLimitIsAccepted() {
        assertThat(service(2).validateBatch(List.of(app("CA"), app("CA"))).total()).isEqualTo(2);
    }

    @Test
    void emptyBatchIsRejected() {
        assertThatThrownBy(() -> service(10).validateBatch(List.of()))
                .isInstanceOf(InvalidBatchException.class).hasMessageContaining("at least one");
        assertThatThrownBy(() -> service(10).validateBatch(null)).isInstanceOf(InvalidBatchException.class);
    }

    @Test
    void oversizedBatchIsRejected() {
        assertThatThrownBy(() -> service(2).validateBatch(List.of(app("CA"), app("CA"), app("CA"))))
                .isInstanceOf(InvalidBatchException.class).hasMessageContaining("2");
    }

    @Test
    void nullElementIsRejectedWithItsIndex() {
        List<Application> apps = Arrays.asList(app("CA"), null);
        assertThatThrownBy(() -> service(10).validateBatch(apps))
                .isInstanceOf(InvalidBatchException.class).hasMessageContaining("index 1");
    }

    @Test
    void defaultMaxSizeIs1000() {
        assertThat(new BatchProperties(null).maxSize()).isEqualTo(1000);
    }

    @Test
    void nonPositiveMaxSizeIsRejected() {
        assertThatThrownBy(() -> new BatchProperties(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everyApplicationInABatchIsCounted() {
        service(10).validateBatch(List.of(app("CA"), app("XX"), app("XX")));
        assertThat(registry.counter("fafsa.validations", "status", "INVALID").count()).isEqualTo(2);
        assertThat(registry.counter("fafsa.validations", "status", "VALID").count()).isEqualTo(1);
    }
}
