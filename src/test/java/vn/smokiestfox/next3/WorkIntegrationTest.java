package vn.smokiestfox.next3;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.http.HttpStatus.*;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "NEXT3_INTEGRATION", matches = "true")
class WorkIntegrationTest {
    @Autowired WorkService work;

    @Test
    void concurrentConfirmationReturnsSameReceiptAndStoresEdits() throws Exception {
        UUID workspace = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        var capture = work.capture(workspace, new Work.CaptureInput("Nộp bài mai; Gửi slide",
                Work.Source.LMS, "Asia/Ho_Chi_Minh"));
        var edit = new Work.Edit(capture.drafts().get(0).id(), "Nộp báo cáo",
                LocalDate.of(2030, 1, 1), LocalTime.of(17, 0), Work.Priority.HIGH, 20);
        var selection = new Work.Confirm(List.of(edit));
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> confirm(ready, start, workspace, capture.id(), selection));
            var second = pool.submit(() -> confirm(ready, start, workspace, capture.id(), selection));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            pool.shutdownNow();
        }

        assertThat(work.tasks(workspace)).singleElement().satisfies(task -> {
            assertThat(task.title()).isEqualTo(edit.title());
            assertThat(task.dueDate()).isEqualTo(edit.dueDate());
            assertThat(task.dueTime()).isEqualTo(edit.dueTime());
            assertThat(task.minutes()).isEqualTo(20);
            assertThatThrownBy(() -> work.complete(stranger, task.id()))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            error -> assertThat(error.getStatusCode()).isEqualTo(NOT_FOUND));
            assertThat(work.top(workspace, 10)).isEmpty();
            work.complete(workspace, task.id());
            work.complete(workspace, task.id());
        });
        assertThat(work.top(workspace, null)).isEmpty();
        assertThat(work.tasks(stranger)).isEmpty();
        assertThatThrownBy(() -> work.confirm(stranger, capture.id(), selection))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(NOT_FOUND));

        var changed = new Work.Edit(edit.draftId(), "Tên khác", null, null, Work.Priority.HIGH, 20);
        assertThatThrownBy(() -> work.confirm(workspace, capture.id(), new Work.Confirm(List.of(changed))))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(CONFLICT));
    }

    private Work.Receipt confirm(CountDownLatch ready, CountDownLatch start, UUID workspace,
                                 UUID capture, Work.Confirm selection) throws InterruptedException {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Confirmation did not start");
        return work.confirm(workspace, capture, selection);
    }
}
