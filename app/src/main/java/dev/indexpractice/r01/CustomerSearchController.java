package dev.indexpractice.r01;

import java.util.List;

import dev.indexpractice.r01.CustomerSearchRepository.CustomerHit;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

/** Release 1. Customer search: by email, by phone, by name, by name within a country. */
@Controller
public class CustomerSearchController {
    private final CustomerSearchRepository repository;

    public CustomerSearchController(CustomerSearchRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/search/customers")
    public String page(@RequestParam(required = false) String email,
                       @RequestParam(required = false) String phone,
                       @RequestParam(required = false) String lastName,
                       @RequestParam(required = false) String firstName,
                       @RequestParam(required = false) String country,
                       Model model) {
        SearchForm form = SearchForm.of(email, phone, lastName, firstName, country);
        model.addAttribute("form", form);
        model.addAttribute("hits", form.isEmpty() ? List.of() : repository.search(form));
        model.addAttribute("searched", !form.isEmpty());
        return "r01/search";
    }

    @GetMapping("/api/customers/search")
    @ResponseBody
    public List<CustomerHit> api(@RequestParam(required = false) String email,
                                 @RequestParam(required = false) String phone,
                                 @RequestParam(required = false) String lastName,
                                 @RequestParam(required = false) String firstName,
                                 @RequestParam(required = false) String country) {
        SearchForm form = SearchForm.of(email, phone, lastName, firstName, country);
        if (form.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fill in at least one field");
        }
        return repository.search(form);
    }
}
