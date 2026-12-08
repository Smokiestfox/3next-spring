package vn.smokiestfox.next3;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
class WorkController {
    private final WorkService work;

    WorkController(WorkService work) {
        this.work = work;
    }

    @PostMapping("/captures")
    @ResponseStatus(CREATED)
    Work.Capture capture(@RequestHeader("X-Workspace") UUID workspace, @Valid @RequestBody Work.CaptureInput input) {
        return work.capture(workspace, input);
    }

    @PostMapping("/captures/{capture}/confirm")
    Work.Receipt confirm(@RequestHeader("X-Workspace") UUID workspace, @PathVariable UUID capture,
                         @Valid @RequestBody Work.Confirm input) {
        return work.confirm(workspace, capture, input);
    }

    @GetMapping("/tasks")
    List<Work.Task> tasks(@RequestHeader("X-Workspace") UUID workspace) {
        return work.tasks(workspace);
    }

    @GetMapping("/tasks/top")
    List<Work.Suggestion> top(@RequestHeader("X-Workspace") UUID workspace,
                              @RequestParam(required = false) @Min(1) @Max(720) Integer minutes) {
        return work.top(workspace, minutes);
    }

    @PutMapping("/tasks/{task}/completion")
    @ResponseStatus(NO_CONTENT)
    void complete(@RequestHeader("X-Workspace") UUID workspace, @PathVariable UUID task) {
        work.complete(workspace, task);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail businessError(ResponseStatusException error) {
        return error.getBody();
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HandlerMethodValidationException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(BAD_REQUEST)
    ProblemDetail invalidInput() {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, "Dữ liệu nhập không hợp lệ. Kiểm tra lại nội dung, ngày giờ và số phút.");
    }
}
