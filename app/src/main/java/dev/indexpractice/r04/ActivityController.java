package dev.indexpractice.r04;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import dev.indexpractice.r04.ActivityRepository.Event;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

/** Release 4. A user's activity: last purchases, a timeline; and daily numbers for the whole site. */
@Controller
public class ActivityController {
    private static final LocalDate DEFAULT_DAY = LocalDate.of(2025, 6, 2);

    private final ActivityRepository repository;

    public ActivityController(ActivityRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/activity/users/{id}")
    public String user(@PathVariable long id,
                       @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
                       Model model) {
        LocalDate start = from != null ? from : DEFAULT_DAY;
        LocalDate end = to != null ? to : start.plusDays(6);
        model.addAttribute("userId", id);
        model.addAttribute("from", start);
        model.addAttribute("to", end);
        model.addAttribute("purchases", repository.lastPurchases(id));
        model.addAttribute("timeline", timelineApi(id, start, end));
        return "r04/user";
    }

    @GetMapping("/activity/daily")
    public String daily(@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate date,
                        Model model) {
        LocalDate day = date != null ? date : DEFAULT_DAY;
        model.addAttribute("date", day);
        model.addAttribute("daily", dailyApi(day));
        return "r04/daily";
    }

    @GetMapping("/api/users/{id}/purchases")
    @ResponseBody
    public List<Event> purchasesApi(@PathVariable long id) {
        return repository.lastPurchases(id);
    }

    /** Both dates are inclusive. */
    @GetMapping("/api/users/{id}/events")
    @ResponseBody
    public List<Event> timelineApi(@PathVariable long id,
                                   @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
                                   @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
        if (to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "to is before from");
        }
        return repository.timeline(id, start(from), start(to.plusDays(1)));
    }

    @GetMapping("/api/activity/daily")
    @ResponseBody
    public DailyPage dailyApi(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date) {
        ActivityRepository.Daily d = repository.daily(start(date), start(date.plusDays(1)));
        return new DailyPage(date, d.events(), d.users());
    }

    private static OffsetDateTime start(LocalDate day) {
        return day.atStartOfDay().atOffset(ZoneOffset.UTC);
    }

    public record DailyPage(LocalDate date, long events, long users) {
    }
}
