package vn.smokiestfox.next3;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

final class Work {
    private Work() {}

    enum Source { ZALO, LMS, EMAIL, CLASS, OTHER }
    enum Priority { HIGH, NORMAL, LOW }

    record CaptureInput(@NotBlank @Size(max = 2000) String text,
                        @NotNull Source source, @NotBlank @Size(max = 80) String zone) {}
    record Draft(UUID id, String title, LocalDate dueDate, LocalTime dueTime) {}
    record Capture(UUID id, List<Draft> drafts) {}
    record Edit(@NotNull UUID draftId, @NotBlank @Size(max = 240) String title,
                LocalDate dueDate, LocalTime dueTime, @NotNull Priority priority,
                @Min(1) @Max(720) Integer minutes) {}
    record Confirm(@NotEmpty @Size(max = 12) List<@NotNull @Valid Edit> items) {}
    record Receipt(List<UUID> taskIds) {}
    record Task(UUID id, String title, Source source, String zone, LocalDate dueDate,
                LocalTime dueTime, Priority priority, Integer minutes,
                Instant createdAt, Instant completedAt) {}
    record Suggestion(Task task, List<String> reasons) {}
}
