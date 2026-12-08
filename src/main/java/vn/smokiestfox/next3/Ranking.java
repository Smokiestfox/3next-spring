package vn.smokiestfox.next3;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
class Ranking {
    private record Ranked(Work.Task task, int score, Instant cutoff, List<String> reasons) {}

    List<Work.Suggestion> top(List<Work.Task> tasks, Instant now, Integer budget) {
        return tasks.stream()
                .filter(task -> task.completedAt() == null)
                .filter(task -> budget == null || task.minutes() == null || task.minutes() <= budget)
                .map(task -> rank(task, now, budget))
                .sorted(Comparator.comparingInt(Ranked::score).reversed()
                        .thenComparing(Ranked::cutoff)
                        .thenComparing(value -> value.task().createdAt())
                        .thenComparing(value -> value.task().id()))
                .limit(3)
                .map(value -> new Work.Suggestion(value.task(), value.reasons()))
                .toList();
    }

    private Ranked rank(Work.Task task, Instant now, Integer budget) {
        List<String> reasons = new ArrayList<>();
        int score = 0;
        Instant cutoff = cutoff(task);
        if (!cutoff.isAfter(now)) {
            score += 100;
            reasons.add("OVERDUE");
        } else if (!cutoff.isAfter(now.plus(Duration.ofHours(24)))) {
            score += 60;
            reasons.add("DUE_WITHIN_24H");
        } else if (!cutoff.isAfter(now.plus(Duration.ofDays(3)))) {
            score += 30;
            reasons.add("DUE_WITHIN_3_DAYS");
        }
        if (task.priority() == Work.Priority.HIGH) {
            score += 20;
            reasons.add("HIGH_PRIORITY");
        } else if (task.priority() == Work.Priority.NORMAL) {
            score += 10;
        }
        if (budget != null) {
            if (task.minutes() != null) {
                score += 5;
                reasons.add("FITS_AVAILABLE_TIME");
            } else {
                reasons.add("ESTIMATE_UNKNOWN");
            }
        }
        if (reasons.isEmpty()) reasons.add(task.dueDate() == null ? "NO_DEADLINE" : "UPCOMING");
        return new Ranked(task, score, cutoff, List.copyOf(reasons));
    }

    private Instant cutoff(Work.Task task) {
        if (task.dueDate() == null) return Instant.MAX;
        ZoneId zone = ZoneId.of(task.zone());
        if (task.dueTime() == null) return task.dueDate().plusDays(1).atStartOfDay(zone).toInstant();
        return task.dueDate().atTime(task.dueTime()).atZone(zone).toInstant();
    }
}
