package vn.smokiestfox.next3;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class RankingTest {
    private final Instant now = Instant.parse("2026-12-08T16:30:00Z");

    @Test
    void respectsDateOnlyDeadlinesAndAvailableMinutes() {
        var today = task("Hạn hôm nay", 10, null);
        var tooLong = task("Việc dài", 40, null);
        var done = task("Việc đã xong", 10, now);
        var unknown = task("Chưa ước tính", null, null);
        var top = new Ranking().top(List.of(today, tooLong, done, unknown), now, 30);

        assertThat(top).extracting(result -> result.task().title())
                .containsExactly("Hạn hôm nay", "Chưa ước tính");
        assertThat(top.get(0).reasons()).containsExactly("DUE_WITHIN_24H", "FITS_AVAILABLE_TIME");
        assertThat(top.get(1).reasons()).contains("ESTIMATE_UNKNOWN");
        assertThat(new Ranking().top(List.of(today), now.plusSeconds(3600), null).get(0).reasons())
                .contains("OVERDUE");
    }

    private Work.Task task(String title, Integer minutes, Instant completedAt) {
        return new Work.Task(UUID.randomUUID(), title, Work.Source.LMS, "Asia/Ho_Chi_Minh",
                LocalDate.of(2026, 12, 8), null, Work.Priority.NORMAL, minutes, now, completedAt);
    }
}
