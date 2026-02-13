package com.newsradar.app.dedup;

import java.util.ArrayList;
import java.util.List;

public interface DedupService {
    boolean isDuplicate(String value);

    boolean markIfNew(String value);

    default List<String> filterNew(List<String> values) {
        List<String> results = new ArrayList<>();
        if (values == null) {
            return results;
        }
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            if (markIfNew(value)) {
                results.add(value);
            }
        }
        return results;
    }
}
