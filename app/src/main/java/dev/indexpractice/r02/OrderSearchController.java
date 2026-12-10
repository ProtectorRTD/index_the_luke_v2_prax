package dev.indexpractice.r02;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import dev.indexpractice.r02.OrderSearchRepository.OrderHit;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

/** Release 2. The orders screen: by number, by customer email, by status and period. */
@Controller
public class OrderSearchController {
    static final List<String> STATUSES = List.of("pending", "processing", "shipped", "delivered", "returned", "cancelled");

    private final OrderSearchRepository repository;

    public OrderSearchController(OrderSearchRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/orders")
    public String page(@RequestParam(required = false) String number,
                       @RequestParam(required = false) String email,
                       @RequestParam(required = false) String status,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       Model model) {
        List<OrderHit> hits = List.of();
        String shown = null;
        if (number != null && !number.isBlank()) {
            hits = repository.byNumber(cleanNumber(number));
            shown = "Order " + number.trim();
        } else if (email != null && !email.isBlank()) {
            hits = repository.byCustomerEmail(email.trim());
            shown = "Newest orders of " + email.trim();
        } else if (status != null && from != null && to != null) {
            StatusPage page = statusPage(checkStatus(status), from, to);
            hits = page.orders();
            model.addAttribute("count", page.count());
            shown = "Orders " + status + " from " + from + " to " + to;
        }
        model.addAttribute("statuses", STATUSES);
        model.addAttribute("number", number);
        model.addAttribute("email", email);
        model.addAttribute("status", status == null ? "pending" : status);
        model.addAttribute("from", from == null ? LocalDate.of(2025, 11, 1) : from);
        model.addAttribute("to", to == null ? LocalDate.of(2025, 11, 30) : to);
        model.addAttribute("hits", hits);
        model.addAttribute("shown", shown);
        return "r02/orders";
    }

    @GetMapping("/api/orders/by-number/{number}")
    @ResponseBody
    public List<OrderHit> byNumber(@PathVariable String number) {
        return repository.byNumber(cleanNumber(number));
    }

    @GetMapping("/api/orders/by-email")
    @ResponseBody
    public List<OrderHit> byEmail(@RequestParam String email) {
        return repository.byCustomerEmail(email.trim());
    }

    /** Both dates inclusive, as on the screen. */
    @GetMapping("/api/orders/by-status")
    @ResponseBody
    public StatusPage byStatus(@RequestParam String status,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statusPage(checkStatus(status), from, to);
    }

    @GetMapping("/api/customers/suggest")
    @ResponseBody
    public List<String> suggest(@RequestParam String q) {
        if (q.isBlank()) {
            return List.of();
        }
        return repository.suggestEmails(q.trim());
    }

    private StatusPage statusPage(String status, LocalDate from, LocalDate to) {
        OffsetDateTime start = startOf(from);
        OffsetDateTime end = startOf(to.plusDays(1));
        return new StatusPage(repository.count(status, start, end), repository.byStatusAndPeriod(status, start, end));
    }

    public record StatusPage(long count, List<OrderHit> orders) {
    }

    /** Email suggestions for the datalist on the orders screen. */
    @GetMapping("/orders/suggest")
    public String suggestFragment(@RequestParam(defaultValue = "") String email, Model model) {
        model.addAttribute("emails", email.isBlank() ? List.of() : repository.suggestEmails(email.trim()));
        return "r02/suggest";
    }

    /** "#830947", " 830947 " -> "830947" */
    static String cleanNumber(String number) {
        return number.trim().replaceFirst("^#", "");
    }

    private static String checkStatus(String status) {
        if (!Set.copyOf(STATUSES).contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown status " + status);
        }
        return status;
    }

    private static OffsetDateTime startOf(LocalDate day) {
        return day.atStartOfDay().atOffset(ZoneOffset.UTC);
    }
}
