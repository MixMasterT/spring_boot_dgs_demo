package com.example.shows.security;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * After login, Spring Security redirects to "/". Through the web app's dev server
 * (localhost:5173) the browser never reaches this: Vite serves the React app at "/".
 * Directly on the API (localhost:8080) there's no web app, so send to GraphiQL.
 */
@Controller
public class RootController {

    @GetMapping("/")
    public String root() {
        return "redirect:/graphiql";
    }
}
