package com.sau.sphazard.common.api;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageVO<T> {

    private long total;
    private List<T> rows;

    public static <T> PageVO<T> empty() {
        return new PageVO<>(0, Collections.emptyList());
    }

    public static <T> PageVO<T> of(long total, List<T> rows) {
        return new PageVO<>(total, rows);
    }
}
