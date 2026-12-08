package vn.smokiestfox.next3;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
class WorkService {
    private final JdbcTemplate db;
    private final Clock clock;
    private final CaptureParser parser;
    private final Ranking ranking;

    WorkService(JdbcTemplate db, Clock clock, CaptureParser parser, Ranking ranking) {
        this.db = db;
        this.clock = clock;
        this.parser = parser;
        this.ranking = ranking;
    }

    @Transactional
    Work.Capture capture(UUID workspace, Work.CaptureInput input) {
        ZoneId zone;
        try {
            zone = ZoneId.of(input.zone());
        } catch (DateTimeException exception) {
            throw new ResponseStatusException(BAD_REQUEST, "Múi giờ không hợp lệ.");
        }
        Instant now = clock.instant();
        var drafts = parser.parse(input.text(), now.atZone(zone).toLocalDate());
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO captures (id, workspace_id, raw_text, source, zone_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, workspace, input.text().strip(), input.source().name(), zone.getId(), utc(now));
        for (int index = 0; index < drafts.size(); index++) {
            var draft = drafts.get(index);
            db.update("""
                    INSERT INTO drafts (id, capture_id, position, title, due_date, due_time)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, draft.id(), id, index, draft.title(), draft.dueDate(), draft.dueTime());
        }
        return new Work.Capture(id, drafts);
    }

    @Transactional
    Work.Receipt confirm(UUID workspace, UUID capture, Work.Confirm request) {
        var items = request.items().stream().map(WorkService::normalize)
                .sorted(Comparator.comparing(Work.Edit::draftId)).toList();
        String hash = hash(items);
        // Row lock serializes concurrent confirms for this capture across app instances.
        var existing = db.query("""
                SELECT confirmed_hash FROM captures WHERE id = ? AND workspace_id = ? FOR UPDATE
                """, (row, index) -> row.getString(1), capture, workspace);
        if (existing.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy bản ghi.");
        if (existing.get(0) != null) {
            if (!existing.get(0).equals(hash)) {
                throw new ResponseStatusException(CONFLICT, "Bản ghi đã được xác nhận với nội dung khác.");
            }
            return receipt(capture);
        }

        var draftIds = db.queryForList("SELECT id FROM drafts WHERE capture_id = ?", UUID.class, capture);
        var selected = items.stream().map(Work.Edit::draftId).toList();
        if (new HashSet<>(selected).size() != selected.size() || !draftIds.containsAll(selected)) {
            throw new ResponseStatusException(BAD_REQUEST, "Danh sách bản nháp không hợp lệ.");
        }
        var created = utc(clock.instant());
        for (var item : items) {
            db.update("""
                    INSERT INTO tasks (id, workspace_id, capture_id, draft_id, title,
                        due_date, due_time, priority, minutes, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), workspace, capture, item.draftId(), item.title(),
                    item.dueDate(), item.dueTime(), item.priority().name(), item.minutes(), created);
        }
        db.update("UPDATE captures SET confirmed_hash = ? WHERE id = ?", hash, capture);
        return receipt(capture);
    }

    List<Work.Task> tasks(UUID workspace) {
        return db.query("""
                SELECT t.*, c.source, c.zone_id FROM tasks t JOIN captures c ON c.id = t.capture_id
                WHERE t.workspace_id = ? ORDER BY t.created_at DESC, t.id
                """, WorkService::readTask, workspace);
    }

    List<Work.Suggestion> top(UUID workspace, Integer minutes) {
        return ranking.top(tasks(workspace), clock.instant(), minutes);
    }

    @Transactional
    void complete(UUID workspace, UUID task) {
        int changed = db.update("""
                UPDATE tasks SET completed_at = COALESCE(completed_at, ?)
                WHERE id = ? AND workspace_id = ?
                """, utc(clock.instant()), task, workspace);
        if (changed == 0) throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy công việc.");
    }

    private Work.Receipt receipt(UUID capture) {
        return new Work.Receipt(db.queryForList("""
                SELECT t.id FROM tasks t JOIN drafts d ON t.draft_id = d.id
                WHERE t.capture_id = ? ORDER BY d.position
                """, UUID.class, capture));
    }

    private static Work.Edit normalize(Work.Edit item) {
        LocalDate date = item.dueDate();
        if ((date == null && item.dueTime() != null)
                || (date != null && (date.getYear() < 1 || date.getYear() > 9999))) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày hoặc giờ hạn nộp không hợp lệ.");
        }
        return new Work.Edit(item.draftId(), item.title().strip(), date, item.dueTime(), item.priority(), item.minutes());
    }

    private static String hash(List<Work.Edit> items) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            for (var item : items) {
                for (Object field : new Object[] {item.draftId(), item.title(), item.dueDate(),
                                                 item.dueTime(), item.priority(), item.minutes()}) {
                    byte[] bytes = Objects.toString(field, "").getBytes(StandardCharsets.UTF_8);
                    digest.update(Integer.toString(bytes.length).getBytes(StandardCharsets.US_ASCII));
                    digest.update((byte) ':');
                    digest.update(bytes);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Work.Task readTask(ResultSet row, int index) throws SQLException {
        var completed = row.getObject("completed_at", OffsetDateTime.class);
        return new Work.Task(row.getObject("id", UUID.class), row.getString("title"),
                Work.Source.valueOf(row.getString("source")), row.getString("zone_id"),
                row.getObject("due_date", LocalDate.class), row.getObject("due_time", LocalTime.class),
                Work.Priority.valueOf(row.getString("priority")), row.getObject("minutes", Integer.class),
                row.getObject("created_at", OffsetDateTime.class).toInstant(),
                completed == null ? null : completed.toInstant());
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
