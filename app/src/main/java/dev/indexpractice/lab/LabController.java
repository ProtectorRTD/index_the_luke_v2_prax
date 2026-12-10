package dev.indexpractice.lab;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * The lab panel: what each page asked the database, how expensive it was, and the plan of any statement.
 * It shows data, not diagnoses. Deciding what is wrong is your part.
 */
@Controller
public class LabController {
    private final TraceRecorder recorder;
    private final LabService lab;

    public LabController(TraceRecorder recorder, LabService lab) {
        this.recorder = recorder;
        this.lab = lab;
    }

    @GetMapping("/lab")
    public String requests(Model model) {
        model.addAttribute("traces", recorder.recent());
        return "lab/requests";
    }

    @PostMapping("/lab/clear")
    public String clear() {
        recorder.clear();
        return "redirect:/lab";
    }

    @GetMapping("/lab/requests/{id}")
    public String request(@PathVariable long id, Model model) {
        model.addAttribute("trace", trace(id));
        return "lab/request";
    }

    @GetMapping("/lab/requests/{id}/queries/{index}/plan")
    public String plan(@PathVariable long id, @PathVariable int index, Model model) {
        RequestTrace trace = trace(id);
        if (index < 0 || index >= trace.getQueries().size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        QueryRecord query = trace.getQueries().get(index);
        model.addAttribute("trace", trace);
        model.addAttribute("query", query);
        model.addAttribute("params", LabService.printable(query.params()));
        model.addAttribute("plan", lab.explain(query));
        return "lab/plan";
    }

    @GetMapping("/lab/statements")
    public String statements(Model model) {
        model.addAttribute("rows", lab.topStatements());
        return "lab/statements";
    }

    @PostMapping("/lab/statements/reset")
    public String resetStatements() {
        lab.resetStatements();
        return "redirect:/lab/statements";
    }

    @GetMapping("/lab/indexes")
    public String indexes(Model model) {
        model.addAttribute("indexes", lab.indexes());
        model.addAttribute("tables", lab.tables());
        return "lab/indexes";
    }

    private RequestTrace trace(long id) {
        return recorder.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
