package dev.indexpractice.lab;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Opens a trace for every shop request. The lab panel and static files are not traced. */
@Component
public class TraceFilter extends OncePerRequestFilter {
    private final TraceRecorder recorder;

    public TraceFilter(TraceRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/lab") || path.startsWith("/static") || path.endsWith(".js")
                || path.endsWith(".css") || path.endsWith(".ico") || path.startsWith("/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String uri = request.getRequestURI() + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
        RequestTrace trace = recorder.start(request.getMethod(), uri);
        long started = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            recorder.finish(trace, (System.nanoTime() - started) / 1_000_000, response.getStatus());
        }
    }
}
