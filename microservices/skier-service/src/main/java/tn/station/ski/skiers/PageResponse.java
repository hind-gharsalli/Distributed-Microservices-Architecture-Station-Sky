package tn.station.ski.skiers;

import java.util.List;
import org.springframework.data.domain.Page;

record PageResponse<T>(List<T> items, int page, int size, long total) {
    static <T> PageResponse<T> from(Page<T> result) {
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(), result.getTotalElements());
    }
}
