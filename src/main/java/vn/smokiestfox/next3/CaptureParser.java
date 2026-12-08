package vn.smokiestfox.next3;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Component
class CaptureParser {
    private static final Pattern DATE = Pattern.compile(
            "(?<![\\p{L}\\d])(ngày mai|hôm nay|ngày kia|mai|\\d{4}-\\d{2}-\\d{2})(?![\\p{L}\\d])");
    private static final Pattern TIME = Pattern.compile(
            "(?<![\\p{L}\\d])(?:[01]?\\d|2[0-3])(?:[:h][0-5]\\d|h)(?![\\p{L}\\d])");

    List<Work.Draft> parse(String text, LocalDate today) {
        var lines = Arrays.stream(text.split("[;\\r\\n]+"))
                .map(String::strip)
                .filter(line -> !line.isBlank())
                .toList();
        if (lines.isEmpty() || lines.size() > 12 || lines.stream().anyMatch(line -> line.length() > 240)) {
            throw new ResponseStatusException(BAD_REQUEST, "Nhập 1–12 việc, tối đa 240 ký tự mỗi việc.");
        }
        return lines.stream().map(line -> parseLine(line, today)).toList();
    }

    private Work.Draft parseLine(String line, LocalDate today) {
        String lower = line.toLowerCase(Locale.ROOT);
        var dates = DATE.matcher(lower);
        if (!dates.find()) return new Work.Draft(UUID.randomUUID(), line, null, null);

        String matchedDate = dates.group();
        if (dates.find()) return new Work.Draft(UUID.randomUUID(), line, null, null);

        LocalDate date;
        try {
            date = switch (matchedDate) {
                case "hôm nay" -> today;
                case "mai", "ngày mai" -> today.plusDays(1);
                case "ngày kia" -> today.plusDays(2);
                default -> LocalDate.parse(matchedDate);
            };
        } catch (DateTimeException exception) {
            return new Work.Draft(UUID.randomUUID(), line, null, null);
        }

        var times = TIME.matcher(lower);
        LocalTime time = null;
        if (times.find()) {
            String value = times.group();
            if (!times.find()) {
                String[] parts = value.split("[:h]");
                time = LocalTime.of(Integer.parseInt(parts[0]), parts.length == 2 ? Integer.parseInt(parts[1]) : 0);
            }
        }
        return new Work.Draft(UUID.randomUUID(), line, date, time);
    }
}
