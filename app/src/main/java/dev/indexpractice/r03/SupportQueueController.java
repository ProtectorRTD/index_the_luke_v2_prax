package dev.indexpractice.r03;

import java.util.List;

import dev.indexpractice.r03.SupportQueueRepository.AgentLoad;
import dev.indexpractice.r03.SupportQueueRepository.QueueTicket;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;

/** Release 3. The support queue: unassigned tickets, each agent's queue, and the load per agent. */
@Controller
public class SupportQueueController {
    private final SupportQueueRepository repository;

    public SupportQueueController(SupportQueueRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/queue")
    public String queue(Model model) {
        UnassignedPage page = unassigned();
        model.addAttribute("count", page.count());
        model.addAttribute("tickets", page.tickets());
        model.addAttribute("agentId", null);
        return "r03/queue";
    }

    @GetMapping("/queue/agents/{id}")
    public String agent(@PathVariable int id, Model model) {
        model.addAttribute("agentId", id);
        model.addAttribute("tickets", repository.agentQueue(id));
        return "r03/queue";
    }

    @GetMapping("/queue/load")
    public String load(Model model) {
        model.addAttribute("load", repository.load());
        return "r03/load";
    }

    @GetMapping("/api/queue/unassigned")
    @ResponseBody
    public UnassignedPage unassigned() {
        return new UnassignedPage(repository.unassignedCount(), repository.unassigned());
    }

    @GetMapping("/api/agents/{id}/queue")
    @ResponseBody
    public List<QueueTicket> agentApi(@PathVariable int id) {
        return repository.agentQueue(id);
    }

    @GetMapping("/api/agents/load")
    @ResponseBody
    public List<AgentLoad> loadApi() {
        return repository.load();
    }

    public record UnassignedPage(long count, List<QueueTicket> tickets) {
    }
}
