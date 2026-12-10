package dev.indexpractice.r00;

import java.util.List;

import dev.indexpractice.r00.CustomerRepository.Customer;
import dev.indexpractice.r00.CustomerRepository.OrderRow;
import dev.indexpractice.r00.CustomerRepository.Spending;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

/** Release 0. The customer page: profile, spending, newest orders. */
@Controller
public class CustomerPageController {
    private final CustomerRepository customers;

    public CustomerPageController(CustomerRepository customers) {
        this.customers = customers;
    }

    @GetMapping("/customers")
    public String open(@RequestParam(required = false) Long id) {
        return id == null ? "redirect:/" : "redirect:/customers/" + id;
    }

    @GetMapping("/customers/{id}")
    public String page(@PathVariable long id, Model model) {
        model.addAttribute("page", load(id));
        return "r00/customer";
    }

    /** The same data as JSON. The lab checker compares these answers before and after your fixes. */
    @GetMapping("/api/customers/{id}")
    @ResponseBody
    public CustomerPage api(@PathVariable long id) {
        return load(id);
    }

    private CustomerPage load(long id) {
        Customer customer = customers.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No customer " + id));
        return new CustomerPage(customer, customers.deliveredSpending(id), customers.recentOrders(id));
    }

    public record CustomerPage(Customer customer, Spending spending, List<OrderRow> recentOrders) {
    }
}
