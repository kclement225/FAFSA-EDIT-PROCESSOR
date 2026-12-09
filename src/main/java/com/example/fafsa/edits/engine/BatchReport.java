package com.example.fafsa.edits.engine;

import java.util.List;
import java.util.Map;

/** Reports for a batch, in the same order as the submitted applications. */
public record BatchReport(int total, Map<OverallStatus, Long> countsByStatus, List<Item> items) {

    public record Item(int index, ValidationReport report) {}
}
