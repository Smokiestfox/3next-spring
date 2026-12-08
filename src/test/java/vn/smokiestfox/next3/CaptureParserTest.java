package vn.smokiestfox.next3;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class CaptureParserTest {
    @Test
    void parsesVietnameseDatesAndKeepsAmbiguousDeadlinesEmpty() {
        var results = new CaptureParser().parse("""
                Nộp báo cáo ngày mai 17h; đọc bài ngày kia
                Gửi slide hôm nay hoặc mai
                """, LocalDate.of(2026, 12, 8));
        assertThat(results).hasSize(3);
        assertThat(results.get(0).dueDate()).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(results.get(0).dueTime()).isEqualTo(LocalTime.of(17, 0));
        assertThat(results.get(1).dueDate()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(results.get(1).dueTime()).isNull();
        assertThat(results.get(2).dueDate()).isNull();
    }
}
