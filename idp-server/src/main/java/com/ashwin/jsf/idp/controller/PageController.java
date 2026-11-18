package com.ashwin.jsf.idp.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
    @GetMapping("/")
    String index() { return "redirect:/login.html"; }
    @GetMapping("/developer")
    String developer() { return "forward:/developer.html"; }
}
