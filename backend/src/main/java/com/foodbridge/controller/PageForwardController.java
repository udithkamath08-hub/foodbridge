package com.foodbridge.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Serves the organized frontend/pages/*.html views cleanly at "/" and
 * supports both "/pages/<name>.html" and "/<name>.html" routes.
 */
@Controller
public class PageForwardController {

    @GetMapping("/")
    public String home() {
        return "forward:/pages/index.html";
    }

    @GetMapping("/{page:[a-zA-Z0-9-]+}.html")
    public String forwardRootHtml(@PathVariable String page) {
        return "forward:/pages/" + page + ".html";
    }
}
