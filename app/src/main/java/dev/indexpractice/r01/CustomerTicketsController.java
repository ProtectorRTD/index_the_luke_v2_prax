package dev.indexpractice.r01;

import java.util.List;
import java.util.Set;

import dev.indexpractice.r01.CustomerTicketsRepository.TicketRow;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

/** Release 1. The tickets tab of a customer: what is still open, pending, solved or closed. */
@Controller
public class CustomerTicketsController {
    static final Set<String> STATUSES = Set.of("open", "pending", "solved", "closed");

    private final CustomerTicketsRepository repository;

    public CustomerTicketsController(CustomerTicketsRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/customers/{id}/tickets")
    public String page(@PathVariable long id, @RequestParam(defaultValue = "open") String status, Model model) {
        model.addAttribute("customerId", id);
        model.addAttribute("status", check(status));
        model.addAttribute("tickets", repository.tickets(id, status));
        return "r01/tickets";
    }

    @GetMapping("/api/customers/{id}/tickets")
    @ResponseBody
    public List<TicketRow> api(@PathVariable long id, @RequestParam(defaultValue = "open") String status) {
        return repository.tickets(id, check(status));
    }

    private static String check(String status) {
        if (!STATUSES.contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown status " + status);
        }
        return status;
    }
}
