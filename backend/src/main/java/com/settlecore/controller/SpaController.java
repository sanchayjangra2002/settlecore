package com.settlecore.controller;
import org.springframework.stereotype.Controller; import org.springframework.web.bind.annotation.GetMapping;
/** Serves the built React dashboard (copied into static/ in Docker) for SPA routes. */
@Controller
public class SpaController {
  @GetMapping({"/checkout/**"})
  public String spa(){ return "forward:/index.html"; }
}
