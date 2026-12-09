package com.example.fafsa.edits.engine;

import com.example.fafsa.edits.model.Application;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/**
 * Entry point for validation. Single validations delegate to the engine. Batches are validated in
 * parallel on the common fork-join pool. This is safe because the engine and rules are stateless.
 * Results keep the input order.
 */
@Service
public class ValidationService {

    private final EditEngine engine;
    private final BatchProperties batchProperties;
    private final ValidationMetrics metrics;

    public ValidationService(EditEngine engine, BatchProperties batchProperties, ValidationMetrics metrics) {
        this.engine = engine;
        this.batchProperties = batchProperties;
        this.metrics = metrics;
    }

    public ValidationReport validate(Application application) {
        return metrics.time(() -> engine.validate(application));
    }

    public BatchReport validateBatch(List<Application> applications) {
        checkBatch(applications);
        List<BatchReport.Item> items = IntStream.range(0, applications.size())
                .parallel()
                .mapToObj(i -> new BatchReport.Item(i, validate(applications.get(i))))
                .toList();
        return new BatchReport(items.size(), countByStatus(items), items);
    }

    private void checkBatch(List<Application> applications) {
        if (applications == null || applications.isEmpty()) {
            throw new InvalidBatchException("Batch must contain at least one application.");
        }
        int max = batchProperties.maxSize();
        if (applications.size() > max) {
            throw new InvalidBatchException("Batch exceeds the maximum of " + max + " applications.");
        }
        for (int i = 0; i < applications.size(); i++) {
            if (applications.get(i) == null) {
                throw new InvalidBatchException("Batch contains a null application at index " + i + ".");
            }
        }
    }

    private static Map<OverallStatus, Long> countByStatus(List<BatchReport.Item> items) {
        Map<OverallStatus, Long> counts = new EnumMap<>(OverallStatus.class);
        for (OverallStatus s : OverallStatus.values()) {
            counts.put(s, 0L);
        }
        items.forEach(i -> counts.merge(i.report().status(), 1L, Long::sum));
        return counts;
    }
}
